package com.example.engine

import android.webkit.CookieManager
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import com.example.data.BrowserSettings
import java.io.ByteArrayInputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Native Chromium WebView plumbing for:
 * 1. Strict per-host cookie blocking (CookieManager expiration + DOM guard strictly on blocked hosts).
 * 2. ServiceWorker subresource ad/tracker filtering via [ServiceWorkerController].
 *
 * Intentionally injects zero Web API polyfills, stubs, or HTML proxies so websites run against
 * the real, unmodified Chromium engine at full native speed.
 */
object WebPlatformBridge {

    private val blockedCookieHosts = ConcurrentHashMap.newKeySet<String>()
    private val swClientInstalled = AtomicBoolean(false)

    private fun normalizeHost(host: String?): String {
        return host?.trim()?.lowercase(Locale.ROOT).orEmpty().removePrefix("www.")
    }

    fun isCookieBlockedForHost(host: String?): Boolean {
        if (blockedCookieHosts.isEmpty()) return false
        val h = normalizeHost(host)
        if (h.isBlank()) return false
        if (h in blockedCookieHosts) return true
        return blockedCookieHosts.any { blocked -> h == blocked || h.endsWith(".$blocked") }
    }

    fun setHostCookieBlocked(host: String?, url: String?, blocked: Boolean) {
        val h = normalizeHost(host)
        if (h.isBlank()) return
        if (blocked) {
            blockedCookieHosts.add(h)
            expireCookiesForHost(h, url)
        } else {
            blockedCookieHosts.remove(h)
        }
    }

    fun clearAllBlockedHosts() {
        blockedCookieHosts.clear()
    }

    /**
     * Actively expires every cookie accessible through Android's CookieManager for the given host
     * across root, www, and scheme variants so turning off cookies takes effect immediately.
     */
    fun expireCookiesForHost(host: String, url: String? = null) {
        runCatching {
            val cm = CookieManager.getInstance()
            val cleanHost = normalizeHost(host)
            val targets = buildSet {
                if (!url.isNullOrBlank()) add(url)
                add("https://$cleanHost")
                add("https://www.$cleanHost")
                add("http://$cleanHost")
                add("http://www.$cleanHost")
            }
            targets.forEach { target ->
                val rawCookies = cm.getCookie(target).orEmpty()
                if (rawCookies.isNotBlank()) {
                    rawCookies.split(';').forEach { pair ->
                        val name = pair.substringBefore('=').trim()
                        if (name.isNotBlank()) {
                            cm.setCookie(target, "$name=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/")
                            cm.setCookie(target, "$name=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=.$cleanHost")
                            cm.setCookie(target, "$name=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=$cleanHost")
                        }
                    }
                }
            }
            cm.flush()
        }
    }

    /**
     * Enforces cookie blocking inside the DOM runtime strictly when the user turns cookies OFF
     * for a specific site, so scripts cannot read/write document.cookie and see cookieEnabled === false.
     */
    const val COOKIE_BLOCK_JS = """
        (function(){
          if (window.__mobcobCookieBlocked) return;
          window.__mobcobCookieBlocked = true;
          try {
            Object.defineProperty(document, 'cookie', {
              configurable: true,
              get: function(){ return ''; },
              set: function(){ return ''; }
            });
          } catch(e){}
          try {
            Object.defineProperty(navigator, 'cookieEnabled', {
              configurable: true,
              get: function(){ return false; }
            });
          } catch(e){}
        })();
    """

    /**
     * Installs a lightweight ServiceWorker request interceptor once per process so background SW
     * fetches respect AdBlocker rules without adding latency when ad/tracker blocking is disabled.
     */
    fun ensureServiceWorkerClient(settingsProvider: () -> BrowserSettings) {
        if (!swClientInstalled.compareAndSet(false, true)) return
        runCatching {
            val controller = ServiceWorkerController.getInstance()
            val swSettings = controller.serviceWorkerWebSettings
            swSettings.allowContentAccess = true
            swSettings.allowFileAccess = false
            swSettings.blockNetworkLoads = false
            swSettings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
            controller.setServiceWorkerClient(object : ServiceWorkerClient() {
                override fun shouldInterceptRequest(request: WebResourceRequest?): WebResourceResponse? {
                    if (request == null || request.isForMainFrame) return null
                    val cfg = settingsProvider()
                    if (!cfg.adBlockerEnabled && !cfg.trackerShield) return null
                    val uri = request.url ?: return null
                    val host = uri.host ?: return null
                    val path = uri.path.orEmpty()
                    if (AdBlocker.shouldBlock(host, path, cfg.adBlockerEnabled, cfg.trackerShield)) {
                        val mime = AdBlocker.blockedResponseMime(path)
                        val body = when (mime) {
                            "application/javascript" -> BLOCKED_JS_BYTES
                            "application/json" -> BLOCKED_JSON_BYTES
                            else -> EMPTY_BYTES
                        }
                        return WebResourceResponse(
                            mime,
                            "utf-8",
                            200,
                            "OK",
                            BLOCKED_HEADERS,
                            ByteArrayInputStream(body)
                        )
                    }
                    return null
                }
            })
        }
    }

    internal val BLOCKED_JS_BYTES = "/* blocked */".toByteArray()
    internal val BLOCKED_JSON_BYTES = "{}".toByteArray()
    internal val EMPTY_BYTES = ByteArray(0)
    internal val BLOCKED_HEADERS = mapOf(
        "Access-Control-Allow-Origin" to "*",
        "Cross-Origin-Resource-Policy" to "cross-origin"
    )
}
