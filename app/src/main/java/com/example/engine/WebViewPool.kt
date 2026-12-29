package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import com.example.data.BrowserSettings
import com.example.data.BrowserTab
import com.example.data.SiteCertificateInfo
import java.io.File

/**
 * Manages live WebView instances with configurable worker pool size and automatic
 * resource guard eviction to prevent OOM crashes under heavy multi-tab usage.
 */
class WebViewPool(
    private var maxLiveViews: Int = 4
) {
    private val pool = LinkedHashMap<String, WebView>(8, 0.75f, true)

    fun activeCount(): Int = pool.size

    fun setMaxLiveViews(limit: Int) {
        maxLiveViews = limit.coerceIn(2, 8)
    }

    fun getOrCreate(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        settingsProvider: () -> BrowserSettings,
        callbacks: MobcobWebViewFactory.WebCallbacks
    ): WebView {
        pool[tabId]?.let { return it }
        trimIfNeeded(excludeId = tabId)
        val created = MobcobWebViewFactory.createWebView(
            context = context,
            tabId = tabId,
            isPrivate = isPrivate,
            isDesktop = isDesktop,
            settingsProvider = settingsProvider,
            callbacks = callbacks
        )
        pool[tabId] = created
        return created
    }

    fun get(tabId: String): WebView? = pool[tabId]

    fun applySettingsAll(
        settings: BrowserSettings,
        tabs: List<BrowserTab>,
        activeTabId: String? = null,
        accentHex: String = "#2563EB"
    ) {
        setMaxLiveViews(settings.maxLiveWorkers)
        val tabMap = tabs.associateBy { it.id }
        pool.forEach { (id, view) ->
            val tab = tabMap[id]
            MobcobWebViewFactory.applySettings(
                webView = view,
                settings = settings,
                isPrivate = tab?.isPrivate == true,
                isDesktop = tab?.isDesktopMode == true,
                siteJsAllowed = tab?.siteJsAllowed,
                siteCookiesAllowed = tab?.siteCookiesAllowed
            )
            if (view.settings.javaScriptEnabled && view.url?.startsWith("http") == true) {
                view.evaluateJavascript(
                    if (settings.oledDarkMode) MobcobWebViewFactory.OLED_DARK_APPLY_JS
                    else MobcobWebViewFactory.OLED_DARK_REMOVE_JS,
                    null
                )
                view.evaluateJavascript(MobcobWebViewFactory.buildWebPolishJs(accentHex), null)
                view.evaluateJavascript(MobcobWebViewFactory.WEB_UI_ENHANCE_BRIDGE_JS, null)
                view.evaluateJavascript(
                    "window.__mobcobLinkPanelEnabled = ${settings.linkClickPanelEnabled};",
                    null
                )
            }
        }
        if (settings.resourceGuardEnabled && tabs.isNotEmpty()) {
            val keepId = activeTabId ?: tabs.maxByOrNull { it.lastUpdated }?.id.orEmpty()
            trimIfNeeded(excludeId = keepId)
        }
    }

    fun getCertificateInfo(tabId: String, url: String): SiteCertificateInfo {
        return MobcobWebViewFactory.readCertificateInfo(pool[tabId], url)
    }

    fun captureThumbnail(tabId: String): Bitmap? {
        val view = pool[tabId] ?: return null
        if (view.width <= 0 || view.height <= 0) return null
        return runCatching {
            val scale = 0.22f
            val bmpW = (view.width * scale).toInt().coerceIn(110, 320)
            val bmpH = (view.height * scale).toInt().coerceIn(150, 480)
            val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.scale(bmpW.toFloat() / view.width, bmpH.toFloat() / view.height)
            view.draw(canvas)
            bitmap
        }.getOrNull()
    }

    fun saveWebArchive(tabId: String, targetFile: File, onComplete: (String?) -> Unit) {
        val view = pool[tabId]
        if (view == null) {
            onComplete(null)
            return
        }
        targetFile.parentFile?.mkdirs()
        view.saveWebArchive(targetFile.absolutePath, false) { savedPath ->
            onComplete(savedPath)
        }
    }

    fun remove(tabId: String) {
        pool.remove(tabId)?.let { destroyWebView(it) }
    }

    fun clearAll() {
        val all = pool.values.toList()
        pool.clear()
        all.forEach { destroyWebView(it) }
    }

    fun clearCookies() {
        val cm = CookieManager.getInstance()
        cm.removeAllCookies(null)
        cm.flush()
    }

    fun clearCacheAndFormData() {
        pool.values.forEach { view ->
            runCatching {
                view.clearCache(true)
                view.clearFormData()
            }
        }
    }

    fun clearWebStorage() {
        WebStorage.getInstance().deleteAllData()
    }

    fun clearSiteStorage(origin: String) {
        runCatching { WebStorage.getInstance().deleteOrigin(origin) }
        val cm = CookieManager.getInstance()
        cm.flush()
    }

    private fun trimIfNeeded(excludeId: String) {
        while (pool.size >= maxLiveViews) {
            val oldestKey = pool.keys.firstOrNull { it != excludeId } ?: break
            pool.remove(oldestKey)?.let { destroyWebView(it) }
        }
    }

    private fun destroyWebView(view: WebView) {
        runCatching {
            view.stopLoading()
            (view.parent as? android.view.ViewGroup)?.removeView(view)
            view.clearHistory()
            view.destroy()
        }
    }

    fun pauseAll(keepMediaAlive: Boolean = false) {
        if (keepMediaAlive) return
        pool.values.forEach { runCatching { it.onPause() } }
    }

    fun resumeActive(tabId: String?) {
        tabId?.let { pool[it]?.let { view -> runCatching { view.onResume() } } }
    }

    fun findNext(tabId: String, forward: Boolean) {
        pool[tabId]?.findNext(forward)
    }

    fun clearMatches(tabId: String) {
        pool[tabId]?.clearMatches()
    }

    fun runDiagnostics(tabId: String?, context: Context, onResult: (String) -> Unit) {
        val existing = tabId?.let { pool[it] }
        if (existing != null) {
            val prevJs = existing.settings.javaScriptEnabled
            existing.settings.javaScriptEnabled = true
            existing.evaluateJavascript(MobcobWebViewFactory.DIAGNOSTICS_JS) { json ->
                existing.settings.javaScriptEnabled = prevJs
                onResult(json ?: "[]")
            }
        } else {
            val probe = WebView(context)
            probe.settings.javaScriptEnabled = true
            probe.settings.domStorageEnabled = true
            probe.settings.setGeolocationEnabled(true)
            probe.visibility = View.GONE
            probe.evaluateJavascript(MobcobWebViewFactory.DIAGNOSTICS_JS) { json ->
                onResult(json ?: "[]")
                probe.destroy()
            }
        }
    }

    fun extractPythonScripts(tabId: String, onResult: (String) -> Unit) {
        val view = pool[tabId]
        if (view == null) {
            onResult("")
            return
        }
        view.evaluateJavascript(MobcobWebViewFactory.EXTRACT_PYTHON_SCRIPTS_JS) { raw ->
            val clean = if (raw != null && raw != "null") {
                runCatching { org.json.JSONTokener(raw).nextValue().toString() }.getOrDefault("")
            } else {
                ""
            }
            onResult(clean)
        }
    }

    fun extractReaderArticle(tabId: String, onResult: (com.example.data.ReaderArticle?) -> Unit) {
        val view = pool[tabId]
        if (view == null) {
            onResult(null)
            return
        }
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) {
            view.settings.javaScriptEnabled = true
        }
        view.evaluateJavascript(MobcobWebViewFactory.EXTRACT_READER_ARTICLE_JS) { raw ->
            if (!prevJs) {
                view.settings.javaScriptEnabled = false
            }
            if (raw.isNullOrBlank() || raw == "null") {
                onResult(null)
                return@evaluateJavascript
            }
            val parsed = runCatching {
                val unwrapped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                    org.json.JSONTokener(raw).nextValue().toString()
                } else raw
                val obj = org.json.JSONObject(unwrapped)
                val arr = obj.optJSONArray("paragraphs")
                val paragraphs = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val text = arr.optString(i).trim()
                            if (text.isNotEmpty()) add(text)
                        }
                    }
                }
                com.example.data.ReaderArticle(
                    title = obj.optString("title").ifBlank { view.title ?: "Article" },
                    byline = obj.optString("byline"),
                    url = obj.optString("url").ifBlank { view.url.orEmpty() },
                    paragraphs = paragraphs
                )
            }.getOrNull()
            onResult(parsed)
        }
    }

    fun extractPageSpeechText(tabId: String, onResult: (title: String, url: String, text: String) -> Unit) {
        val view = pool[tabId]
        if (view == null) {
            onResult("", "", "")
            return
        }
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.EXTRACT_PAGE_SPEECH_JS) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            if (raw.isNullOrBlank() || raw == "null") {
                onResult(view.title ?: "Page", view.url.orEmpty(), "")
                return@evaluateJavascript
            }
            val parsed = runCatching {
                val unwrapped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                    org.json.JSONTokener(raw).nextValue().toString()
                } else raw
                val obj = org.json.JSONObject(unwrapped)
                Triple(
                    obj.optString("title").ifBlank { view.title ?: "Page" },
                    obj.optString("url").ifBlank { view.url.orEmpty() },
                    obj.optString("text")
                )
            }.getOrDefault(Triple(view.title ?: "Page", view.url.orEmpty(), ""))
            onResult(parsed.first, parsed.second, parsed.third)
        }
    }

    fun inspectDom(tabId: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("[]")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.INSPECT_DOM_JS) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            onResult(raw ?: "[]")
        }
    }

    fun inspectStorage(tabId: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("[]")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.INSPECT_STORAGE_JS) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            onResult(raw ?: "[]")
        }
    }

    fun inspectPerf(tabId: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("{}")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.INSPECT_PERF_JS) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            onResult(raw ?: "{}")
        }
    }

    fun evaluateJs(tabId: String, expression: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("No active webpage tab")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        val wrapped = "(function(){ try { var r = eval(${org.json.JSONObject.quote(expression)}); return r === undefined ? 'undefined' : (typeof r === 'object' ? JSON.stringify(r) : String(r)); } catch(e){ return 'Error: ' + e.message; } })()"
        view.evaluateJavascript(wrapped) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            val clean = if (!raw.isNullOrBlank() && raw != "null") {
                runCatching { org.json.JSONTokener(raw).nextValue().toString() }.getOrDefault(raw)
            } else {
                "null"
            }
            onResult(clean)
        }
    }

    fun highlightDomSelector(tabId: String, selector: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("No webpage open")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.buildHighlightSelectorJs(selector)) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            val clean = runCatching { org.json.JSONTokener(raw ?: "\"\"").nextValue().toString() }.getOrDefault("Done")
            onResult(clean)
        }
    }

    fun setStorageKey(tabId: String, scope: String, key: String, value: String, onDone: () -> Unit) {
        val view = pool[tabId] ?: return onDone()
        val kq = org.json.JSONObject.quote(key)
        val vq = org.json.JSONObject.quote(value)
        val js = when (scope) {
            "SESSION" -> "try{sessionStorage.setItem($kq,$vq);}catch(e){}"
            "COOKIE" -> "try{document.cookie=$kq+'='+encodeURIComponent($vq)+';path=/';}catch(e){}"
            else -> "try{localStorage.setItem($kq,$vq);}catch(e){}"
        }
        view.evaluateJavascript(js) { onDone() }
    }

    fun deleteStorageKey(tabId: String, scope: String, key: String, onDone: () -> Unit) {
        val view = pool[tabId] ?: return onDone()
        val kq = org.json.JSONObject.quote(key)
        val js = when (scope) {
            "SESSION" -> "try{sessionStorage.removeItem($kq);}catch(e){}"
            "COOKIE" -> "try{document.cookie=$kq+'=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/';}catch(e){}"
            else -> "try{localStorage.removeItem($kq);}catch(e){}"
        }
        view.evaluateJavascript(js) { onDone() }
    }

    fun controlVideo(tabId: String, action: String, value: Float = 0f, onResult: (String) -> Unit = {}) {
        val view = pool[tabId] ?: return onResult("NO_VIDEO")
        val prevJs = view.settings.javaScriptEnabled
        if (!prevJs) view.settings.javaScriptEnabled = true
        view.evaluateJavascript(MobcobWebViewFactory.buildVideoControlJs(action, value)) { raw ->
            if (!prevJs) view.settings.javaScriptEnabled = false
            val clean = runCatching { org.json.JSONTokener(raw ?: "\"\"").nextValue().toString() }.getOrDefault("OK")
            onResult(clean)
        }
    }

    fun clickElementBySelector(tabId: String, selector: String, onResult: (Boolean) -> Unit = {}) {
        val view = pool[tabId] ?: return onResult(false)
        if (selector.isBlank()) return onResult(false)
        val sq = org.json.JSONObject.quote(selector)
        val js = """
            (function(){
              try {
                var el = document.querySelector($sq);
                if (!el) return 'MISSING';
                if (el.hasAttribute && el.hasAttribute('data-mobcob-tap')) {
                  el.removeAttribute('data-mobcob-tap');
                }
                window.__mobcobBypassClick = true;
                if (el.focus) el.focus();
                el.click();
                setTimeout(function(){ window.__mobcobBypassClick = false; }, 450);
                return 'OK';
              } catch(e) {
                window.__mobcobBypassClick = false;
                return 'ERR';
              }
            })();
        """.trimIndent()
        view.evaluateJavascript(js) { raw ->
            onResult(raw?.contains("OK") == true)
        }
    }

    fun printActivePage(context: Context, tabId: String, jobName: String): Boolean {
        val view = pool[tabId] ?: return false
        return runCatching {
            val pm = context.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager ?: return false
            val safeJob = jobName.ifBlank { "Mobcob Page" }.take(60)
            val adapter = view.createPrintDocumentAdapter(safeJob)
            pm.print(safeJob, adapter, android.print.PrintAttributes.Builder().build())
            true
        }.getOrDefault(false)
    }

    fun detectActiveMedia(tabId: String, onResult: (String) -> Unit) {
        val view = pool[tabId] ?: return onResult("{\"hasMedia\":false}")
        if (!view.settings.javaScriptEnabled || view.url?.startsWith("http") != true) {
            return onResult("{\"hasMedia\":false}")
        }
        view.evaluateJavascript(MobcobWebViewFactory.DETECT_ACTIVE_MEDIA_JS) { raw ->
            onResult(raw ?: "{\"hasMedia\":false}")
        }
    }

    fun controlMedia(tabId: String, action: String, value: Float = 0f, onResult: (String) -> Unit = {}) {
        val view = pool[tabId] ?: return onResult("NO_MEDIA")
        if (!view.settings.javaScriptEnabled) return onResult("NO_JS")
        view.evaluateJavascript(MobcobWebViewFactory.buildMediaControlJs(action, value)) { raw ->
            val clean = runCatching { org.json.JSONTokener(raw ?: "\"\"").nextValue().toString() }.getOrDefault("OK")
            onResult(clean)
        }
    }

    fun setPageMuted(tabId: String, muted: Boolean, onDone: () -> Unit = {}) {
        val view = pool[tabId] ?: return onDone()
        if (!view.settings.javaScriptEnabled) return onDone()
        view.evaluateJavascript(MobcobWebViewFactory.buildSetPageMuteJs(muted)) { onDone() }
    }

    fun scrollPage(tabId: String, toBottom: Boolean) {
        val view = pool[tabId] ?: return
        if (!view.settings.javaScriptEnabled) return
        view.evaluateJavascript(MobcobWebViewFactory.buildScrollJs(toBottom), null)
    }

    fun selectOption(tabId: String, token: String, index: Int) {
        val view = pool[tabId] ?: return
        if (!view.settings.javaScriptEnabled) return
        view.evaluateJavascript(MobcobWebViewFactory.buildSelectOptionJs(token, index), null)
    }

    fun clearSelectToken(tabId: String, token: String) {
        val view = pool[tabId] ?: return
        if (!view.settings.javaScriptEnabled) return
        view.evaluateJavascript(MobcobWebViewFactory.buildClearSelectTokenJs(token), null)
    }

    fun performInputAction(tabId: String, action: String, text: String = "") {
        val view = pool[tabId] ?: return
        if (!view.settings.javaScriptEnabled) return
        view.evaluateJavascript(MobcobWebViewFactory.buildInputActionJs(action, text), null)
    }
}
