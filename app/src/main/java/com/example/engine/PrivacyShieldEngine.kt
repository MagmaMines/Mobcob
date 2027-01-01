package com.example.engine

import android.net.Uri
import com.example.data.BrowserSettings
import com.example.data.PrivacyPreset
import java.util.Locale
import kotlin.random.Random

/**
 * Unified 6-layer browser privacy engine matching mainstream hardened browsers
 * (Chrome, Brave, Firefox, Mullvad) without breaking everyday websites:
 *
 * 1. Tracking & Ad Defense: native Gecko ETP, GPC signal, query param stripping, cookie purging
 * 2. Fingerprinting Resistance: native Gecko fingerprinting protection, opt-in farbling, hardware shield, letterboxing
 * 3. Network Masking: native Gecko HTTP/SOCKS5 proxy prefs (Tor/Orbot) & LNA blocking
 * 4. State Partitioning: Multi-Account Containers via official GeckoSession contextId & Total Cookie Protection
 * 5. Storage/Session/Permissions: Private screenshot guard (FLAG_SECURE) & forgetful browsing
 * 6. Zero Telemetry: no outbound vendor analytics or crash beacons
 */
object PrivacyShieldEngine {

    private val sessionSeed: Int = Random.nextInt(1, 29)

    fun sessionFarblingSeed(): Int = sessionSeed

    private val BOUNCE_TRACKER_HOSTS = hashSetOf(
        "l.facebook.com", "lm.facebook.com", "l.instagram.com", "t.co",
        "click.linksynergy.com", "www.anrdoezrs.net", "www.dpbolvw.net",
        "www.jdoqocy.com", "www.kqzyfj.com", "www.tkqlhce.com",
        "ojrq.net", "goto.target.com", "go.redirectingat.com",
        "go.skimresources.com", "prf.hn", "shareasale.com",
        "track.flexlinkspro.com", "clickserve.dartsearch.net"
    )

    fun isKnownBounceTrackerHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase(Locale.ROOT)?.removePrefix("www.") ?: return false
        if (h.isBlank()) return false
        return h in BOUNCE_TRACKER_HOSTS || BOUNCE_TRACKER_HOSTS.any { h.endsWith(".$it") }
    }

    /**
     * Blocks public websites from probing private RFC1918 LAN / loopback addresses (192.168.x.x,
     * 10.x.x.x, 172.16-31.x.x, 127.0.0.1, localhost), while keeping direct local dev pages working.
     */
    fun isLocalNetworkSubresourceBlocked(pageUrl: String?, requestUrl: String?): Boolean {
        if (pageUrl.isNullOrBlank() || requestUrl.isNullOrBlank()) return false
        if (UrlHelper.isInternalUrl(pageUrl)) return false
        if (UrlHelper.isLocalhostUrl(pageUrl)) return false
        val reqScheme = runCatching { Uri.parse(requestUrl).scheme?.lowercase(Locale.ROOT) }.getOrNull()
        if (reqScheme != "http" && reqScheme != "https" && reqScheme != "ws" && reqScheme != "wss") {
            return false
        }
        return UrlHelper.isLocalhostUrl(requestUrl)
    }

    fun applyPreset(current: BrowserSettings, preset: PrivacyPreset): BrowserSettings = when (preset) {
        PrivacyPreset.STANDARD -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = false,
            blockHardwareApis = false,
            letterboxingEnabled = false,
            blockAutoplay = true,
            wipeCookiesOnExit = false
        )
        PrivacyPreset.STRICT -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = true,
            blockHardwareApis = true,
            letterboxingEnabled = false,
            blockAutoplay = true,
            blockPopups = true,
            fingerprintShield = true
        )
        PrivacyPreset.LOCKDOWN -> current.copy(
            privacyPreset = preset.id,
            adBlockerEnabled = true,
            trackerShield = true,
            thirdPartyCookies = false,
            httpsOnlyMode = true,
            doNotTrack = true,
            stripTrackingOnNavigate = true,
            stripTrackingOnCopy = true,
            trimReferrerHeader = true,
            webrtcPrivacyMode = true,
            blockLocalNetworkAccess = true,
            blockPrivateScreenshots = true,
            bounceTrackingMitigation = true,
            farblingEnabled = true,
            blockHardwareApis = true,
            letterboxingEnabled = true,
            blockAutoplay = true,
            blockPopups = true,
            fingerprintShield = true,
            wipeCookiesOnExit = true
        )
    }

    fun applyProxyOverride(proxyRule: String) {
        GeckoEngineInfo.applyProxyOverride(proxyRule)
    }

    fun isProxyOverrideSupported(): Boolean = GeckoEngineInfo.isProxyOverrideSupported()

    /**
     * Builds a lightweight, targeted document-start script strictly for protections enabled by
     * the user. Returns null when no JS hooks are needed so pages run at 100% native Blink speed.
     */
    fun buildDocumentStartShieldJs(settings: BrowserSettings, isSandboxed: Boolean): String? {
        if (isSandboxed) return null // Sandbox uses dedicated full quarantine script.
        val parts = mutableListOf<String>()

        if (settings.trackerShield) {
            parts += """
                try {
                  if (!('globalPrivacyControl' in navigator)) {
                    Object.defineProperty(navigator, 'globalPrivacyControl', { get: function(){ return true; }, configurable: true });
                  }
                } catch(e){}
            """.trimIndent()
        }

        if (settings.trimReferrerHeader) {
            parts += """
                try {
                  var rm = document.querySelector('meta[name="referrer"]');
                  if (!rm && document.head) {
                    rm = document.createElement('meta');
                    rm.name = 'referrer';
                    rm.content = 'strict-origin-when-cross-origin';
                    document.head.appendChild(rm);
                  }
                } catch(e){}
            """.trimIndent()
        }

        if (settings.webrtcPrivacyMode) {
            parts += """
                try {
                  var OrigPC = window.RTCPeerConnection || window.webkitRTCPeerConnection;
                  if (OrigPC && !OrigPC.__mobcobWrapped) {
                    var Wrapped = function(cfg, c) {
                      var safeCfg = cfg ? Object.assign({}, cfg) : {};
                      if (!safeCfg.iceTransportPolicy) safeCfg.iceTransportPolicy = 'relay';
                      return new OrigPC(safeCfg, c);
                    };
                    Wrapped.prototype = OrigPC.prototype;
                    if (Object.setPrototypeOf) Object.setPrototypeOf(Wrapped, OrigPC);
                    Wrapped.__mobcobWrapped = true;
                    window.RTCPeerConnection = Wrapped;
                  }
                } catch(e){}
            """.trimIndent()
        }

        if (settings.farblingEnabled) {
            val delta = sessionSeed
            parts += """
                try {
                  var seed = $delta;
                  var origGetData = CanvasRenderingContext2D.prototype.getImageData;
                  CanvasRenderingContext2D.prototype.getImageData = function(x,y,w,h){
                    var img = origGetData.call(this,x,y,w,h);
                    var d = img.data;
                    if (d.length >= 16) {
                      d[0] = (d[0] ^ (seed & 1)) & 255;
                      d[5] = (d[5] ^ ((seed >> 1) & 1)) & 255;
                    }
                    return img;
                  };
                  var origCh = AudioBuffer.prototype.getChannelData;
                  AudioBuffer.prototype.getChannelData = function(ch){
                    var arr = origCh.call(this, ch);
                    if (arr.length > 8 && !arr.__mobcobF) {
                      arr[0] = arr[0] + (seed * 1e-7);
                      Object.defineProperty(arr, '__mobcobF', { value: true });
                    }
                    return arr;
                  };
                } catch(e){}
            """.trimIndent()
        }

        if (settings.blockHardwareApis) {
            parts += """
                try {
                  Object.defineProperty(navigator, 'deviceMemory', { get: function(){ return 4; }, configurable: true });
                  Object.defineProperty(navigator, 'hardwareConcurrency', { get: function(){ return 4; }, configurable: true });
                  if (navigator.getBattery) navigator.getBattery = function(){ return Promise.reject(new DOMException('Blocked by Privacy Shield','NotAllowedError')); };
                  if (navigator.getGamepads) navigator.getGamepads = function(){ return []; };
                } catch(e){}
            """.trimIndent()
        }

        if (settings.letterboxingEnabled) {
            parts += """
                try {
                  document.addEventListener('DOMContentLoaded', function(){
                    if (document.getElementById('__mobcob_lb')) return;
                    var st = document.createElement('style');
                    st.id = '__mobcob_lb';
                    st.textContent = 'html { background: #1e293b !important; } body { margin: 0 auto !important; max-width: 100vw !important; padding-left: 8px !important; padding-right: 8px !important; box-sizing: border-box !important; }';
                    (document.head || document.documentElement).appendChild(st);
                  }, { once: true });
                } catch(e){}
            """.trimIndent()
        }

        if (parts.isEmpty()) return null
        return "(function(){ if(window.__mobcobShieldV2) return; window.__mobcobShieldV2=true;\n${parts.joinToString("\n")}\n})();"
    }
}
