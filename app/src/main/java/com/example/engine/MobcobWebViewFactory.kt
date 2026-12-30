package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.http.SslCertificate
import android.os.Build
import android.os.Message
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerController
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.data.ApiDiagnosticItem
import com.example.data.BrowserSettings
import com.example.data.ContextPanelTarget
import com.example.data.ContextTargetKind
import com.example.data.JsPolicy
import com.example.data.PageErrorKind
import com.example.data.PageErrorState
import com.example.data.SiteCertificateInfo
import com.example.data.WebApiDiagnosticsReport
import com.example.data.WindowInterfaceEntry
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Locale

object MobcobWebViewFactory {

    private var cachedDesktopUa: String? = null
    private var cachedMobileUa: String? = null
    private val bgColorCache = java.util.WeakHashMap<WebView, Int>()
    private val grayscaleCache = java.util.WeakHashMap<WebView, Boolean>()
    private val cookieStateCache = java.util.WeakHashMap<WebView, Pair<Boolean, Boolean>>()
    private var lastSwCacheMode: Int = Int.MIN_VALUE

    data class FileChooserRequest(
        val acceptTypes: Array<String>,
        val allowMultiple: Boolean,
        val captureEnabled: Boolean
    )

    private fun extractChromeVersion(context: Context): String {
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        val match = Regex("Chrome/([0-9.]+)").find(defaultUa)
        return match?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "131.0.0.0"
    }

    private fun buildChromeDesktopUserAgent(context: Context): String {
        cachedDesktopUa?.let { return it }
        val ver = extractChromeVersion(context)
        val ua = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$ver Safari/537.36"
        cachedDesktopUa = ua
        return ua
    }

    fun chromeMobileUserAgent(context: Context): String = buildChromeMobileUserAgent(context)

    private fun buildChromeMobileUserAgent(context: Context): String {
        cachedMobileUa?.let { return it }
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        // Strip the '; wv' WebView token & 'Version/4.0 ' so sites serve full Chrome mobile UI
        val cleaned = if (defaultUa.isNotBlank()) {
            defaultUa
                .replace("; wv)", ")")
                .replace("; wv;", ";")
                .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        } else {
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
        cachedMobileUa = cleaned
        return cleaned
    }

    fun normalizeWebUrl(raw: String?, basePageUrl: String?): String {
        val candidate = raw?.trim().orEmpty()
        if (candidate.isBlank()) return ""
        if (candidate.startsWith("//")) {
            val baseScheme = runCatching { Uri.parse(basePageUrl).scheme }.getOrNull()
                ?.takeIf { it == "http" || it == "https" } ?: "https"
            return "$baseScheme:$candidate"
        }
        if (candidate.startsWith("http://", true) ||
            candidate.startsWith("https://", true) ||
            candidate.startsWith("data:", true) ||
            candidate.startsWith("blob:", true)
        ) {
            return candidate
        }
        if (!basePageUrl.isNullOrBlank()) {
            return runCatching { java.net.URL(java.net.URL(basePageUrl), candidate).toString() }
                .getOrDefault(candidate)
        }
        return candidate
    }

    private fun buildHitTestJs(
        normX: Float,
        normY: Float,
        preferImage: Boolean,
        nativeImgSrc: String,
        nativeLinkHref: String
    ): String = """
        (function(){
          function esc(v){
            try { return (window.CSS && CSS.escape) ? CSS.escape(v) : String(v).replace(/[^a-zA-Z0-9_-]/g,'\\$&'); }
            catch(e){ return ''; }
          }
          function selOf(el){
            if (!el || !el.tagName) return '';
            var s = el.tagName.toLowerCase();
            if (el.id) { var eid = esc(el.id); if (eid) return s + '#' + eid; }
            if (el.className && typeof el.className === 'string') {
              var cls = el.className.trim().split(/\s+/).filter(function(c){ return c && c.indexOf(':')===-1 && c.indexOf('[')===-1; }).slice(0,2).map(esc).filter(Boolean);
              if (cls.length) s += '.' + cls.join('.');
            }
            return s;
          }
          function absUrl(u){
            if (!u) return '';
            try { return new URL(u, location.href).href; } catch(e) { return u; }
          }
          try {
            var vx = Math.max(0, Math.min(window.innerWidth - 1, ($normX) * window.innerWidth));
            var vy = Math.max(0, Math.min(window.innerHeight - 1, ($normY) * window.innerHeight));
            var el = document.elementFromPoint(vx, vy);
            if (!el) return JSON.stringify({});
            var link = el.closest ? el.closest('a[href]') : null;
            var video = el.tagName === 'VIDEO' ? el : (el.closest ? el.closest('video') : null);
            var audio = el.tagName === 'AUDIO' ? el : (el.closest ? el.closest('audio') : null);
            var directImg = null;
            if (el.tagName === 'IMG') {
              directImg = el;
            } else if (el.closest && el.closest('picture')) {
              directImg = el.closest('picture').querySelector('img');
            } else if ($preferImage) {
              if (link) directImg = link.querySelector('img');
              if (!directImg && el.closest && el.closest('figure')) directImg = el.closest('figure').querySelector('img');
            }
            var pUrl = location.href || '';
            var pTitle = document.title || '';
            var nImg = ${JSONObject.quote(nativeImgSrc)};
            var nLink = ${JSONObject.quote(nativeLinkHref)};

            if (video) {
              var vSrc = video.currentSrc || video.src || '';
              if (!vSrc) {
                var srcNode = video.querySelector('source[src]');
                if (srcNode) vSrc = srcNode.src;
              }
              vSrc = absUrl(vSrc);
              var isBlob = vSrc.indexOf('blob:') === 0 || !vSrc;
              return JSON.stringify({ kind: 'VIDEO', url: vSrc || pUrl, linkUrl: absUrl(link ? link.href : nLink), text: video.title || pTitle || 'Video', protectedStream: isBlob, selector: selOf(video), tag: video.tagName.toLowerCase(), pageUrl: pUrl, pageTitle: pTitle });
            }
            if (audio) {
              var aSrc = absUrl(audio.currentSrc || audio.src || '');
              return JSON.stringify({ kind: 'AUDIO', url: aSrc || pUrl, linkUrl: absUrl(link ? link.href : nLink), text: audio.title || 'Audio', protectedStream: aSrc.indexOf('blob:') === 0, selector: selOf(audio), tag: audio.tagName.toLowerCase(), pageUrl: pUrl, pageTitle: pTitle });
            }
            var imgSrc = directImg ? absUrl(directImg.currentSrc || directImg.src || '') : absUrl(nImg);
            var resolvedLink = absUrl((link && link.href) ? link.href : nLink);
            if ($preferImage && imgSrc) {
              var imgLabel = (directImg && directImg.alt) ? directImg.alt : (link ? (link.innerText || link.getAttribute('aria-label') || '').trim().slice(0, 120) : '');
              return JSON.stringify({ kind: 'IMAGE', url: imgSrc, linkUrl: resolvedLink, text: imgLabel, protectedStream: imgSrc.indexOf('blob:') === 0 || imgSrc.indexOf('data:') === 0, selector: directImg ? selOf(directImg) : 'img', tag: 'img', pageUrl: pUrl, pageTitle: pTitle });
            }
            if (directImg && imgSrc) {
              return JSON.stringify({ kind: 'IMAGE', url: imgSrc, linkUrl: resolvedLink, text: directImg.alt || (link ? (link.innerText || '').trim().slice(0, 120) : ''), protectedStream: imgSrc.indexOf('blob:') === 0 || imgSrc.indexOf('data:') === 0, selector: selOf(directImg), tag: 'img', pageUrl: pUrl, pageTitle: pTitle });
            }
            if (resolvedLink) {
              var lText = link ? (link.innerText || link.textContent || link.getAttribute('aria-label') || '').trim().slice(0, 140) : '';
              return JSON.stringify({ kind: 'LINK', url: resolvedLink, linkUrl: resolvedLink, text: lText, protectedStream: false, selector: link ? selOf(link) : 'a', tag: 'a', pageUrl: pUrl, pageTitle: pTitle });
            }
            return JSON.stringify({});
          } catch(e) {
            return JSON.stringify({});
          }
        })();
    """.trimIndent()

    fun buildBlobFetchJs(blobUrl: String, fileName: String, mimeType: String): String {
        val uq = JSONObject.quote(blobUrl)
        val nq = JSONObject.quote(fileName)
        val mq = JSONObject.quote(mimeType)
        return """
            (function(){
              try {
                fetch($uq).then(function(r){ return r.blob(); }).then(function(b){
                  var reader = new FileReader();
                  reader.onloadend = function(){
                    if (window.MobcobDownloadBridge && window.MobcobDownloadBridge.onBlobData) {
                      window.MobcobDownloadBridge.onBlobData(String(reader.result || ''), $nq, b.type || $mq || '');
                    }
                  };
                  reader.readAsDataURL(b);
                }).catch(function(){
                  if (window.MobcobDownloadBridge && window.MobcobDownloadBridge.onBlobData) {
                    window.MobcobDownloadBridge.onBlobData('', $nq, $mq || '');
                  }
                });
              } catch(e) {
                if (window.MobcobDownloadBridge && window.MobcobDownloadBridge.onBlobData) {
                  window.MobcobDownloadBridge.onBlobData('', $nq, $mq || '');
                }
              }
            })();
        """.trimIndent()
    }

    // Websites render with 100% native Chrome CSS, scrollbars, and form controls without browser overrides.

    const val DIAGNOSTICS_JS = """
        (function(){
          function has(fn){ try { return !!fn(); } catch(e){ return false; } }
          function gl(v){ try { var c=document.createElement('canvas'); return !!c.getContext(v); } catch(e){ return false; } }
          function storageOk(k){ try { return !!window[k]; } catch(e){ return false; } }
          var specs = [
            // Core & DOM (20)
            ['DOM Level 4','DOM',function(){ return typeof Document==='function' && typeof Element==='function'; }],
            ['Shadow DOM','DOM',function(){ return typeof ShadowRoot==='function' && !!Element.prototype.attachShadow; }],
            ['Custom Elements','DOM',function(){ return !!window.customElements; }],
            ['HTML Templates','DOM',function(){ return 'content' in document.createElement('template'); }],
            ['HTML Dialog','DOM',function(){ return typeof HTMLDialogElement==='function'; }],
            ['Popover API','DOM',function(){ return 'popover' in HTMLElement.prototype; }],
            ['DOMParser','DOM',function(){ return typeof DOMParser==='function'; }],
            ['XMLSerializer','DOM',function(){ return typeof XMLSerializer==='function'; }],
            ['Range & Selection','DOM',function(){ return typeof Range==='function' && !!window.getSelection; }],
            ['TreeWalker','DOM',function(){ return typeof TreeWalker==='function'; }],
            ['XPath','DOM',function(){ return typeof XPathEvaluator==='function'; }],
            ['Sanitizer / TrustedTypes','Security',function(){ return !!window.trustedTypes || !!window.Sanitizer; }],
            ['MutationObserver','Observers',function(){ return typeof MutationObserver==='function'; }],
            ['IntersectionObserver','Observers',function(){ return typeof IntersectionObserver==='function'; }],
            ['ResizeObserver','Observers',function(){ return typeof ResizeObserver==='function'; }],
            ['PerformanceObserver','Observers',function(){ return typeof PerformanceObserver==='function'; }],
            ['ReportingObserver','Observers',function(){ return typeof ReportingObserver==='function'; }],
            ['View Transitions','Display',function(){ return typeof document.startViewTransition==='function'; }],
            ['CSS Houdini Paint','Display',function(){ return !!(window.CSS && CSS.paintWorklet); }],
            ['CSS Typed OM','Display',function(){ return !!(window.CSS && CSS.number); }],
            // Networking & Messaging (18)
            ['Fetch API','Network',function(){ return typeof fetch==='function'; }],
            ['Request / Response / Headers','Network',function(){ return typeof Request==='function' && typeof Response==='function'; }],
            ['AbortController','Network',function(){ return typeof AbortController==='function'; }],
            ['XMLHttpRequest','Network',function(){ return typeof XMLHttpRequest==='function'; }],
            ['WebSockets','Network',function(){ return typeof WebSocket==='function'; }],
            ['Server-Sent Events','Network',function(){ return typeof EventSource==='function'; }],
            ['WebTransport','Network',function(){ return typeof WebTransport==='function'; }],
            ['Beacon API','Network',function(){ return typeof navigator.sendBeacon==='function'; }],
            ['Streams API','Network',function(){ return typeof ReadableStream==='function' && typeof WritableStream==='function'; }],
            ['TransformStream','Network',function(){ return typeof TransformStream==='function'; }],
            ['Compression Streams','Network',function(){ return typeof CompressionStream==='function'; }],
            ['URL & URLSearchParams','Network',function(){ return typeof URL==='function' && typeof URLSearchParams==='function'; }],
            ['URLPattern','Network',function(){ return typeof URLPattern==='function'; }],
            ['FormData','Network',function(){ return typeof FormData==='function'; }],
            ['BroadcastChannel','Messaging',function(){ return typeof BroadcastChannel==='function'; }],
            ['MessageChannel','Messaging',function(){ return typeof MessageChannel==='function'; }],
            ['Channel Messaging','Messaging',function(){ return typeof MessagePort==='function'; }],
            ['Network Information','Network',function(){ return !!(navigator.connection); }],
            // Storage & Offline (14)
            ['LocalStorage','Storage',function(){ return storageOk('localStorage'); }],
            ['SessionStorage','Storage',function(){ return storageOk('sessionStorage'); }],
            ['IndexedDB','Storage',function(){ return typeof indexedDB!=='undefined'; }],
            ['Cache API','Offline',function(){ return 'caches' in window; }],
            ['Service Workers','Offline',function(){ return 'serviceWorker' in navigator; }],
            ['Background Sync','Offline',function(){ return typeof SyncManager==='function'; }],
            ['Periodic Sync','Offline',function(){ return typeof PeriodicSyncManager==='function'; }],
            ['StorageManager','Storage',function(){ return !!(navigator.storage && navigator.storage.estimate); }],
            ['Origin Private FS (OPFS)','Storage',function(){ return !!(navigator.storage && navigator.storage.getDirectory); }],
            ['File & Blob API','Storage',function(){ return typeof File==='function' && typeof Blob==='function'; }],
            ['FileReader','Storage',function(){ return typeof FileReader==='function'; }],
            ['File System Access','Storage',function(){ return typeof window.showOpenFilePicker==='function'; }],
            ['Cookie Store API','Storage',function(){ return !!window.cookieStore; }],
            ['WebSQL (Legacy)','Storage',function(){ return typeof window.openDatabase==='function'; }],
            // Compute, Workers & JS (22)
            ['WebAssembly (WASM)','Compute',function(){ return typeof WebAssembly==='object' && typeof WebAssembly.instantiate==='function'; }],
            ['WASM Streaming','Compute',function(){ return typeof WebAssembly==='object' && typeof WebAssembly.compileStreaming==='function'; }],
            ['Web Workers','Compute',function(){ return typeof Worker==='function'; }],
            ['Shared Workers','Compute',function(){ return typeof SharedWorker==='function'; }],
            ['SharedArrayBuffer','Compute',function(){ return typeof SharedArrayBuffer!=='undefined'; }],
            ['Atomics','Compute',function(){ return typeof Atomics==='object'; }],
            ['Cross-Origin Isolated','Security',function(){ return !!window.crossOriginIsolated; }],
            ['Web Locks API','Concurrency',function(){ return !!navigator.locks; }],
            ['Scheduler API','Compute',function(){ return !!window.scheduler; }],
            ['requestIdleCallback','Performance',function(){ return typeof requestIdleCallback==='function'; }],
            ['requestAnimationFrame','Performance',function(){ return typeof requestAnimationFrame==='function'; }],
            ['queueMicrotask','Compute',function(){ return typeof queueMicrotask==='function'; }],
            ['structuredClone','Compute',function(){ return typeof structuredClone==='function'; }],
            ['TextEncoder / Decoder','Compute',function(){ return typeof TextEncoder==='function' && typeof TextDecoder==='function'; }],
            ['TextEncoderStream','Compute',function(){ return typeof TextEncoderStream==='function'; }],
            ['BigInt / BigInt64Array','JS Core',function(){ return typeof BigInt==='function' && typeof BigInt64Array==='function'; }],
            ['WeakRef / Finalization','JS Core',function(){ return typeof WeakRef==='function'; }],
            ['Proxy / Reflect','JS Core',function(){ return typeof Proxy==='function' && typeof Reflect==='object'; }],
            ['Intl (i18n / Polish)','Localization',function(){ return typeof Intl==='object' && 'ą ć ę ł ń ó ś ź ż'.length===17; }],
            ['Temporal API','JS Core',function(){ return typeof Temporal==='object'; }],
            ['Math / Float16Array','JS Core',function(){ return typeof Math==='object' && typeof Float16Array==='function'; }],
            ['DataView / ArrayBuffer','JS Core',function(){ return typeof DataView==='function' && typeof ArrayBuffer==='function'; }],
            // Media, Audio & RTC (20)
            ['WebRTC (RTCPeerConnection)','Media & RTC',function(){ return typeof RTCPeerConnection==='function'; }],
            ['RTCDataChannel','Media & RTC',function(){ return typeof RTCDataChannel==='function'; }],
            ['MediaDevices (Cam/Mic)','Media & RTC',function(){ return !!(navigator.mediaDevices && navigator.mediaDevices.getUserMedia); }],
            ['Screen Capture','Media & RTC',function(){ return !!(navigator.mediaDevices && navigator.mediaDevices.getDisplayMedia); }],
            ['Web Audio (AudioContext)','Media & Audio',function(){ return typeof (window.AudioContext || window.webkitAudioContext)==='function'; }],
            ['AudioWorklet','Media & Audio',function(){ return typeof AudioWorkletNode==='function'; }],
            ['OfflineAudioContext','Media & Audio',function(){ return typeof OfflineAudioContext==='function'; }],
            ['MediaRecorder','Media & Audio',function(){ return typeof MediaRecorder==='function'; }],
            ['Media Source (MSE)','Media & Audio',function(){ return typeof MediaSource==='function'; }],
            ['Encrypted Media (EME)','Media & Audio',function(){ return typeof navigator.requestMediaKeySystemAccess==='function'; }],
            ['Media Session API','Media & Audio',function(){ return !!navigator.mediaSession; }],
            ['Media Capabilities','Media & Audio',function(){ return !!navigator.mediaCapabilities; }],
            ['WebCodecs (Video/Audio)','Media & Audio',function(){ return typeof VideoDecoder==='function' && typeof AudioDecoder==='function'; }],
            ['Speech Synthesis (TTS)','Speech',function(){ return 'speechSynthesis' in window; }],
            ['Speech Recognition','Speech',function(){ return !!(window.SpeechRecognition || window.webkitSpeechRecognition); }],
            ['WebVTT / TextTrack','Media & Audio',function(){ return typeof VTTCue==='function'; }],
            ['HTML5 Audio','Media & Audio',function(){ return typeof HTMLAudioElement==='function'; }],
            ['HTML5 Video','Media & Audio',function(){ return typeof HTMLVideoElement==='function'; }],
            ['Picture-in-Picture','Display',function(){ return 'pictureInPictureEnabled' in document; }],
            ['ImageCapture','Media & Audio',function(){ return typeof ImageCapture==='function'; }],
            // Graphics & Canvas (14)
            ['Canvas 2D','Graphics',function(){ return gl('2d'); }],
            ['OffscreenCanvas','Graphics',function(){ return typeof OffscreenCanvas==='function'; }],
            ['WebGL 1.0','Graphics',function(){ return gl('webgl'); }],
            ['WebGL 2.0','Graphics',function(){ return gl('webgl2'); }],
            ['WebGPU','Graphics',function(){ return !!navigator.gpu; }],
            ['SVG DOM','Graphics',function(){ return typeof SVGElement==='function'; }],
            ['Path2D','Graphics',function(){ return typeof Path2D==='function'; }],
            ['ImageBitmap','Graphics',function(){ return typeof createImageBitmap==='function'; }],
            ['ImageDecoder','Graphics',function(){ return typeof ImageDecoder==='function'; }],
            ['DOMMatrix / DOMPoint','Graphics',function(){ return typeof DOMMatrix==='function' && typeof DOMPoint==='function'; }],
            ['Web Animations (WAAPI)','Graphics',function(){ return typeof Animation==='function' && !!Element.prototype.animate; }],
            ['Font Loading API','Display',function(){ return !!document.fonts; }],
            ['Canvas Filter','Graphics',function(){ return 'filter' in document.createElement('canvas').getContext('2d'); }],
            ['EyeDropper API','Graphics',function(){ return typeof EyeDropper==='function'; }],
            // Security & Auth (12)
            ['Web Crypto (SubtleCrypto)','Security',function(){ return !!(window.crypto && window.crypto.subtle); }],
            ['Crypto randomUUID','Security',function(){ return !!(window.crypto && window.crypto.randomUUID); }],
            ['WebAuthn / Credentials','Security',function(){ return !!navigator.credentials && typeof PublicKeyCredential==='function'; }],
            ['Permissions API','Security',function(){ return !!navigator.permissions; }],
            ['Content Security Policy','Security',function(){ return typeof SecurityPolicyViolationEvent==='function'; }],
            ['Federated Credentials','Security',function(){ return typeof IdentityCredential==='function'; }],
            ['Payment Request','Commerce',function(){ return typeof PaymentRequest==='function'; }],
            ['Digital Credentials','Security',function(){ return typeof DigitalCredential==='function'; }],
            ['Subresource Integrity','Security',function(){ return 'integrity' in document.createElement('script'); }],
            ['CORP / SameSite','Security',function(){ return typeof window.isSecureContext==='boolean'; }],
            ['Navigation API','Navigation',function(){ return !!window.navigation; }],
            ['History API','Navigation',function(){ return !!window.history && typeof history.pushState==='function'; }],
            // Device, Display & Hardware (28)
            ['Fullscreen API','Display',function(){ return !!(document.fullscreenEnabled || document.webkitFullscreenEnabled); }],
            ['Screen Orientation','Display',function(){ return !!(screen && screen.orientation); }],
            ['Visual Viewport','Display',function(){ return !!window.visualViewport; }],
            ['Screen Wake Lock','Device',function(){ return !!navigator.wakeLock; }],
            ['Clipboard API','Device',function(){ return !!navigator.clipboard; }],
            ['Geolocation API','Device',function(){ return 'geolocation' in navigator; }],
            ['Notifications API','Device',function(){ return 'Notification' in window; }],
            ['Push API','Device',function(){ return typeof PushManager==='function'; }],
            ['Vibration API','Device',function(){ return typeof navigator.vibrate==='function'; }],
            ['Battery Status','Device',function(){ return typeof navigator.getBattery==='function'; }],
            ['Gamepad API','Hardware',function(){ return typeof navigator.getGamepads==='function'; }],
            ['Web Bluetooth','Hardware',function(){ return !!navigator.bluetooth; }],
            ['WebUSB','Hardware',function(){ return !!navigator.usb; }],
            ['WebHID','Hardware',function(){ return !!navigator.hid; }],
            ['Web Serial','Hardware',function(){ return !!navigator.serial; }],
            ['Web MIDI','Hardware',function(){ return typeof navigator.requestMIDIAccess==='function'; }],
            ['Web NFC','Hardware',function(){ return typeof NDEFReader==='function'; }],
            ['WebXR (AR/VR)','Hardware',function(){ return !!navigator.xr; }],
            ['DeviceMotion','Sensors',function(){ return 'DeviceMotionEvent' in window; }],
            ['DeviceOrientation','Sensors',function(){ return 'DeviceOrientationEvent' in window; }],
            ['Accelerometer','Sensors',function(){ return typeof Accelerometer==='function'; }],
            ['Gyroscope','Sensors',function(){ return typeof Gyroscope==='function'; }],
            ['AmbientLightSensor','Sensors',function(){ return typeof AmbientLightSensor==='function'; }],
            ['Pointer Events','Input',function(){ return typeof PointerEvent==='function'; }],
            ['Touch Events','Input',function(){ return 'ontouchstart' in window || navigator.maxTouchPoints > 0; }],
            ['Pointer Lock','Input',function(){ return !!document.exitPointerLock; }],
            ['Web Share API','Device',function(){ return typeof navigator.share==='function'; }],
            ['Badging API','Device',function(){ return typeof navigator.setAppBadge==='function'; }],
            // Performance, Diagnostics & UI (14)
            ['Navigation Timing','Performance',function(){ return typeof PerformanceNavigationTiming==='function'; }],
            ['Resource Timing','Performance',function(){ return typeof PerformanceResourceTiming==='function'; }],
            ['User Timing (mark/measure)','Performance',function(){ return !!(performance && performance.mark); }],
            ['Paint Timing','Performance',function(){ return typeof PerformancePaintTiming==='function'; }],
            ['Long Tasks API','Performance',function(){ return typeof PerformanceLongTaskTiming==='function'; }],
            ['Memory API','Performance',function(){ return !!(performance && performance.memory); }],
            ['Beacon / Page Visibility','Performance',function(){ return 'visibilityState' in document; }],
            ['WebVitals / LCP','Performance',function(){ return typeof LargestContentfulPaint==='function'; }],
            ['Event Timing','Performance',function(){ return typeof PerformanceEventTiming==='function'; }],
            ['Drag & Drop API','Input',function(){ return typeof DataTransfer==='function'; }],
            ['Selection API','Input',function(){ return typeof Selection==='function'; }],
            ['Input Events','Input',function(){ return typeof InputEvent==='function'; }],
            ['Keyboard API','Input',function(){ return !!navigator.keyboard; }],
            ['Compute Pressure','Performance',function(){ return typeof PressureObserver==='function'; }]
          ];
          var items = specs.map(function(s){
            var ok = has(s[2]);
            var detail = ok ? 'Native Chromium engine' : 'Unavailable in Android WebView';
            if (!ok && (s[0] === 'SharedArrayBuffer' || s[0] === 'Cross-Origin Isolated')) {
              detail = !window.isSecureContext
                ? 'Requires HTTPS secure context'
                : 'Blocked by Android WebView (Chromium #40914606) — use Open in Browser';
            } else if (!ok && (s[0] === 'Web Bluetooth' || s[0] === 'WebUSB' || s[0] === 'WebHID' || s[0] === 'Web Serial' || s[0] === 'Web NFC')) {
              detail = 'Not exposed by Android WebView';
            } else if (!ok && (s[0] === 'Battery Status' || s[0] === 'Web Share API' || s[0] === 'Vibration API')) {
              detail = 'OS / WebView gated';
            }
            return { name: s[0], category: s[1], ok: ok, detail: detail };
          });
          function catOf(n){
            if (/^(HTML|DOM|Document|Element|Node|Shadow|CustomElement|CharacterData|Text|Comment|Range|Selection|TreeWalker|XPath|CSS|StyleSheet)/.test(n)) return 'DOM & HTML';
            if (/^(SVG|Canvas|WebGL|GPU|Path2D|Image|OffscreenCanvas|FontFace|VideoFrame|DOMMatrix|DOMPoint|DOMRect)/.test(n)) return 'Graphics';
            if (/^(Audio|Media|RTC|Speech|VTT|SourceBuffer|Track|MIDI|StereoPanner|Oscillator|Gain|Biquad|Analyser)/.test(n)) return 'Media & Audio';
            if (/^(Fetch|Request|Response|Headers|WebSocket|WebTransport|EventSource|URL|XMLHttp|FormData|Abort|Readable|Writable|Transform|Compression|Decompression)/.test(n)) return 'Network';
            if (/^(IDB|Cache|Storage|File|Blob|Directory|Cookie|SyncManager|ServiceWorker)/.test(n)) return 'Storage';
            if (/^(Crypto|Subtle|Credential|PublicKey|Authenticator|Payment|Trusted|SecurityPolicy|Identity)/.test(n)) return 'Security';
            if (/^(Bluetooth|USB|HID|Serial|NFC|XR|Gamepad|Accelerometer|Gyroscope|Magnetometer|Sensor|Geolocation|WakeLock|Battery|Vibration)/.test(n)) return 'Hardware';
            if (/^(Worker|SharedWorker|WebAssembly|Atomics|SharedArrayBuffer|Lock|Scheduler|BroadcastChannel|Message)/.test(n)) return 'Workers & WASM';
            if (/Event$|Observer$|Error$/.test(n)) return 'Events & Observers';
            if (/^(Array|Object|String|Number|Boolean|Symbol|BigInt|Map|Set|Weak|Promise|Proxy|Reflect|JSON|Math|Date|RegExp|Intl|Float|Int|Uint|DataView|Error|Function|Global)/.test(n)) return 'JS Built-ins';
            return 'Web Platform';
          }
          var names = [];
          try { names = Object.getOwnPropertyNames(window).sort(); } catch(e){}
          var ifaces = [];
          for (var i = 0; i < names.length; i++) {
            var k = names[i];
            var v;
            try { v = window[k]; } catch(e) { v = undefined; }
            var kind = 'Property';
            if (typeof v === 'function') {
              kind = /^[A-Z]/.test(k) ? 'Constructor' : 'Function';
            } else if (v && typeof v === 'object') {
              kind = 'Object';
            }
            ifaces.push({ name: k, kind: kind, category: catOf(k) });
          }
          return JSON.stringify({ apiItems: items, totalWindowProps: names.length, windowInterfaces: ifaces });
        })();
    """

    const val EXTRACT_READER_ARTICLE_JS = """
        (function(){
          try {
            var root = document.querySelector('article, main, [role="main"], #mw-content-text, .mw-parser-output') || document.body;
            var title = (document.querySelector('h1') && document.querySelector('h1').innerText) || document.title || '';
            var metaAuthor = document.querySelector('meta[name="author"]');
            var byline = metaAuthor ? metaAuthor.content : location.hostname.replace(/^www\./, '');
            var nodes = root.querySelectorAll('h2, h3, p, li, blockquote');
            var parts = [];
            for (var i = 0; i < nodes.length && parts.length < 180; i++) {
              var n = nodes[i];
              if (n.closest('nav, header, footer, aside, .navbox, .infobox, .reflist')) continue;
              var t = (n.innerText || '').trim();
              if (t.length >= 24 || (n.tagName === 'H2' && t.length >= 3) || (n.tagName === 'H3' && t.length >= 3)) {
                parts.push(t);
              }
            }
            return JSON.stringify({ title: title.trim(), byline: byline, url: location.href, paragraphs: parts });
          } catch(e) {
            return JSON.stringify({ title: document.title || 'Article', byline: location.hostname, url: location.href, paragraphs: [] });
          }
        })();
    """

    const val EXTRACT_PAGE_SPEECH_JS = """
        (function(){
          try {
            var root = document.querySelector('article, main, [role="main"], #mw-content-text, .mw-parser-output') || document.body;
            var title = (document.querySelector('h1') && document.querySelector('h1').innerText) || document.title || '';
            var text = (root.innerText || document.body.innerText || '').replace(/\s+/g, ' ').trim();
            if (text.length > 6500) text = text.slice(0, 6500);
            return JSON.stringify({ title: title.trim(), url: location.href, text: text });
          } catch(e) {
            return JSON.stringify({ title: document.title || 'Page', url: location.href, text: '' });
          }
        })();
    """

    const val EXTRACT_PYTHON_SCRIPTS_JS = """
        (function(){
          var nodes = document.querySelectorAll('script[type="text/python"], script[type="application/python"]');
          var out = [];
          for (var i = 0; i < nodes.length; i++) {
            var code = nodes[i].textContent || '';
            if (code.trim().length > 0) out.push(code.trim());
          }
          return out.join('\n\n# --- Next Script ---\n\n');
        })();
    """

    const val INSPECT_DOM_JS = """
        (function(){
          try {
            var selector = 'header, nav, main, article, section, h1, h2, h3, p, a[href], button, form, input, img, video, audio, iframe, footer, div[id]';
            var nodes = document.querySelectorAll(selector);
            var out = [];
            for (var i = 0; i < nodes.length && out.length < 65; i++) {
              var el = nodes[i];
              var tag = el.tagName.toLowerCase();
              var id = el.id || '';
              var cls = (typeof el.className === 'string' ? el.className.trim().split(/\s+/).slice(0,2).join('.') : '');
              var txt = (el.innerText || el.getAttribute('alt') || el.getAttribute('placeholder') || el.getAttribute('src') || '').replace(/\s+/g,' ').trim().slice(0, 72);
              var sel = tag + (id ? '#' + id : (cls ? '.' + cls.split('.')[0] : ''));
              out.push({ tag: tag, id: id, className: cls, textPreview: txt, selector: sel, childCount: el.children ? el.children.length : 0 });
            }
            return JSON.stringify(out);
          } catch(e) { return '[]'; }
        })();
    """

    const val INSPECT_STORAGE_JS = """
        (function(){
          var out = [];
          try {
            for (var i = 0; i < localStorage.length && i < 60; i++) {
              var k = localStorage.key(i);
              out.push({ scope: 'LOCAL', key: k, value: String(localStorage.getItem(k) || '').slice(0, 300) });
            }
          } catch(e){}
          try {
            for (var j = 0; j < sessionStorage.length && j < 40; j++) {
              var sk = sessionStorage.key(j);
              out.push({ scope: 'SESSION', key: sk, value: String(sessionStorage.getItem(sk) || '').slice(0, 300) });
            }
          } catch(e){}
          try {
            if (document.cookie) {
              var pairs = document.cookie.split(';');
              for (var c = 0; c < pairs.length && c < 40; c++) {
                var p = pairs[c].trim();
                var idx = p.indexOf('=');
                if (idx > 0) out.push({ scope: 'COOKIE', key: p.slice(0, idx), value: p.slice(idx + 1).slice(0, 300) });
              }
            }
          } catch(e){}
          return JSON.stringify(out);
        })();
    """

    const val INSPECT_PERF_JS = """
        (function(){
          try {
            var nav = performance.getEntriesByType ? performance.getEntriesByType('navigation')[0] : null;
            var ttfb = nav ? Math.round(nav.responseStart - nav.requestStart) : 0;
            var domReady = nav ? Math.round(nav.domContentLoadedEventEnd - nav.startTime) : 0;
            var load = nav ? Math.round(nav.loadEventEnd - nav.startTime) : 0;
            var res = performance.getEntriesByType ? performance.getEntriesByType('resource').length : 0;
            return JSON.stringify({
              ttfbMs: Math.max(0, ttfb),
              domReadyMs: Math.max(0, domReady),
              loadMs: Math.max(0, load),
              domNodes: document.getElementsByTagName('*').length,
              scriptsCount: document.scripts.length,
              imagesCount: document.images.length,
              stylesheetsCount: document.styleSheets.length,
              transferNote: res + ' resources loaded'
            });
          } catch(e) {
            return JSON.stringify({ ttfbMs: 0, domReadyMs: 0, loadMs: 0, domNodes: 0, scriptsCount: 0, imagesCount: 0, stylesheetsCount: 0, transferNote: '' });
          }
        })();
    """

    fun buildHighlightSelectorJs(selector: String): String {
        val safe = JSONObject.quote(selector)
        return """
            (function(){
              try {
                var el = document.querySelector($safe);
                if (!el) return 'Not found';
                el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                var prev = el.style.outline;
                el.style.outline = '3px solid #38BDF8';
                el.style.outlineOffset = '2px';
                setTimeout(function(){ el.style.outline = prev; }, 2400);
                return 'Highlighted ' + el.tagName.toLowerCase();
              } catch(e){ return 'Error: ' + e.message; }
            })();
        """.trimIndent()
    }

    fun buildVideoControlJs(action: String, value: Float = 0f): String = """
        (function(){
          try {
            var v = document.querySelector('video');
            if (!v) return 'NO_VIDEO';
            if ('$action' === 'togglePlay') {
              if (v.paused) { v.play(); return 'PLAYING'; } else { v.pause(); return 'PAUSED'; }
            }
            if ('$action' === 'seekBy') {
              v.currentTime = Math.max(0, Math.min(v.duration || 999999, v.currentTime + ($value)));
              return String(Math.round(v.currentTime)) + 's';
            }
            if ('$action' === 'setRate') {
              v.playbackRate = $value;
              return '${value}x';
            }
            if ('$action' === 'toggleMute') {
              v.muted = !v.muted;
              return v.muted ? 'MUTED' : 'UNMUTED';
            }
            return 'OK';
          } catch(e){ return 'ERR'; }
        })();
    """.trimIndent()

    fun buildSetPageMuteJs(muted: Boolean): String = """
        (function(){
          try {
            var list = document.querySelectorAll('audio, video');
            for (var i = 0; i < list.length; i++) list[i].muted = $muted;
            return String(list.length);
          } catch(e) { return '0'; }
        })();
    """.trimIndent()

    fun buildScrollJs(toBottom: Boolean): String = if (toBottom) {
        "try{window.scrollTo({top:document.documentElement.scrollHeight||document.body.scrollHeight,behavior:'smooth'});}catch(e){window.scrollTo(0,999999);}"
    } else {
        "try{window.scrollTo({top:0,behavior:'smooth'});}catch(e){window.scrollTo(0,0);}"
    }

    interface WebCallbacks {
        fun onPageStarted(tabId: String, url: String)
        fun onPageCommitVisible(tabId: String, url: String) {}
        fun onPageFinished(tabId: String, url: String, title: String, canBack: Boolean, canForward: Boolean)
        fun onProgressChanged(tabId: String, progress: Int)
        fun onTitleChanged(tabId: String, title: String)
        fun onNavStateChanged(tabId: String, canBack: Boolean, canForward: Boolean)
        fun onPageError(tabId: String, error: PageErrorState)
        fun onTrackerBlocked(tabId: String)
        fun onOpenNewTab(url: String, isPrivate: Boolean)
        fun onPopupBlocked(tabId: String)
        fun onContextLongPress(target: ContextPanelTarget)
        fun onShowCustomView(view: View, callback: WebChromeClient.CustomViewCallback)
        fun onHideCustomView()
        fun onFileChooser(callback: ValueCallback<Array<Uri>>, request: FileChooserRequest)
        fun onDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String, contentLength: Long)
        fun onBlobDownloadData(dataUrl: String, fileName: String, mimeType: String) {}
        fun onGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback)
        fun onGeolocationPermissionsHidePrompt() {}
        fun onMediaPermissionRequest(request: PermissionRequest)
        fun onPermissionRequestCanceled(request: PermissionRequest) {}
        fun onRendererCrash(tabId: String)
        fun onConsoleMessage(tabId: String, level: String, message: String, source: String, lineNumber: Int) {}
        fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?> // js, cookies, adblock
        fun isBatterySaverActive(): Boolean = false
        fun isHttpOnceAllowed(url: String): Boolean
        fun onJsAlert(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun onJsConfirm(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun onJsPrompt(tabId: String, url: String, message: String, defaultValue: String, result: JsPromptResult): Boolean = false
        fun onJsBeforeUnload(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun consumeCacheBypass(tabId: String): Boolean = false
    }

    fun isNetworkOnline(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettings(
        webView: WebView,
        settings: BrowserSettings,
        isPrivate: Boolean,
        isDesktop: Boolean,
        siteJsAllowed: Boolean? = null,
        siteCookiesAllowed: Boolean? = null,
        isBatterySaverActive: Boolean = false
    ) {
        val context = webView.context
        val ws = webView.settings

        val effectiveJs = when {
            siteJsAllowed != null -> siteJsAllowed
            !settings.javaScriptEnabled -> false
            settings.jsPolicy == JsPolicy.BLOCK_ALL.id -> false
            settings.jsPolicy == JsPolicy.ON_REQUEST.id -> false
            else -> true
        }

        ws.javaScriptEnabled = effectiveJs
        ws.domStorageEnabled = true
        @Suppress("DEPRECATION")
        ws.databaseEnabled = true
        ws.allowFileAccess = true
        ws.allowContentAccess = true
        ws.setSupportZoom(true)
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        // True Chrome-mobile viewport scaling: prevents shrunk login boxes (NYT, OAuth) on mobile
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = isDesktop
        val clampedZoom = settings.textZoomPercent.coerceIn(75, 160)
        ws.layoutAlgorithm = if (clampedZoom > 105) {
            WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        } else {
            WebSettings.LayoutAlgorithm.NORMAL
        }
        ws.mediaPlaybackRequiresUserGesture = settings.blockAutoplay
        ws.setSupportMultipleWindows(true)
        ws.javaScriptCanOpenWindowsAutomatically = !settings.blockPopups
        ws.setGeolocationEnabled(true)
        ws.mixedContentMode = if (settings.httpsOnlyMode) {
            WebSettings.MIXED_CONTENT_NEVER_ALLOW
        } else {
            WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        ws.textZoom = clampedZoom
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ws.offscreenPreRaster = settings.offscreenPreRaster && !isBatterySaverActive
        }
        ws.loadsImagesAutomatically = true
        ws.blockNetworkImage = settings.liteDataSaver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ws.safeBrowsingEnabled = true
        }
        val allowAlgoDark = settings.algorithmDarkening
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ws.isAlgorithmicDarkeningAllowed = allowAlgoDark
        }
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.S_V2) {
            @Suppress("DEPRECATION")
            ws.forceDark = if (allowAlgoDark) {
                WebSettings.FORCE_DARK_ON
            } else {
                WebSettings.FORCE_DARK_OFF
            }
        }
        // Keep a neutral white canvas when algorithmic darkening is off so logos/transparency never turn black
        val targetBg = if (allowAlgoDark) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        if (bgColorCache[webView] != targetBg) {
            webView.setBackgroundColor(targetBg)
            bgColorCache[webView] = targetBg
        }

        // Hardware-accelerated Grayscale mode — only change layer type when state flips
        if (grayscaleCache[webView] != settings.grayscaleMode) {
            grayscaleCache[webView] = settings.grayscaleMode
            if (settings.grayscaleMode) {
                val matrix = android.graphics.ColorMatrix().apply { setSaturation(0f) }
                val paint = android.graphics.Paint().apply {
                    colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
                }
                webView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, paint)
            } else {
                webView.setLayerType(android.view.View.LAYER_TYPE_NONE, null)
            }
        }

        val offline = !isNetworkOnline(context) || settings.offlineFirstMode
        val targetCacheMode = when {
            isPrivate -> WebSettings.LOAD_NO_CACHE
            offline -> WebSettings.LOAD_CACHE_ELSE_NETWORK
            else -> WebSettings.LOAD_DEFAULT
        }
        if (ws.cacheMode != targetCacheMode) {
            ws.cacheMode = targetCacheMode
        }

        val targetUa = if (isDesktop) buildChromeDesktopUserAgent(context) else buildChromeMobileUserAgent(context)
        if (ws.userAgentString != targetUa) {
            ws.userAgentString = targetUa
        }

        // Avoid expensive CookieManager IPC / flush() on normal allowed navigations
        val currentHost = runCatching { Uri.parse(webView.url.orEmpty()).host.orEmpty() }.getOrDefault("")
        val hostBlocked = WebPlatformBridge.isCookieBlockedForHost(currentHost)
        val effectiveCookies = (siteCookiesAllowed ?: settings.acceptCookies) && !hostBlocked
        val effectiveThirdParty = effectiveCookies && settings.thirdPartyCookies && !isPrivate
        val prevCookiePair = cookieStateCache[webView]
        if (prevCookiePair == null || prevCookiePair.first != effectiveCookies || prevCookiePair.second != effectiveThirdParty) {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(effectiveCookies)
            cookieManager.setAcceptThirdPartyCookies(webView, effectiveThirdParty)
            cookieStateCache[webView] = effectiveCookies to effectiveThirdParty
        }
        if (!effectiveCookies && currentHost.isNotBlank() && (siteCookiesAllowed == false || hostBlocked)) {
            WebPlatformBridge.expireCookiesForHost(currentHost, webView.url)
        }

        val swTargetCacheMode = if (offline) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
        if (lastSwCacheMode != swTargetCacheMode) {
            lastSwCacheMode = swTargetCacheMode
            runCatching {
                val swSettings = ServiceWorkerController.getInstance().serviceWorkerWebSettings
                swSettings.allowContentAccess = true
                swSettings.allowFileAccess = false
                swSettings.blockNetworkLoads = false
                swSettings.cacheMode = swTargetCacheMode
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    fun createWebView(
        context: Context,
        tabId: String,
        isPrivate: Boolean,
        isDesktop: Boolean,
        settingsProvider: () -> BrowserSettings,
        callbacks: WebCallbacks
    ): WebView {
        val webView = WebView(context).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
            isVerticalScrollBarEnabled = true
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            setInitialScale(0)
        }

        val (jsOv, cookieOv, _) = callbacks.getTabOverrides(tabId)
        applySettings(webView, settingsProvider(), isPrivate, isDesktop, jsOv, cookieOv, callbacks.isBatterySaverActive())
        WebPlatformBridge.ensureServiceWorkerClient(settingsProvider)

        webView.addJavascriptInterface(
            object {
                @android.webkit.JavascriptInterface
                fun onBlobData(dataUrl: String, fileName: String, mimeType: String) {
                    webView.post {
                        callbacks.onBlobDownloadData(dataUrl, fileName, mimeType)
                    }
                }
            },
            "MobcobDownloadBridge"
        )

        var lastTouchX = 0f
        var lastTouchY = 0f
        webView.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
                lastTouchX = event.x
                lastTouchY = event.y
            }
            false
        }

        webView.setOnLongClickListener { view ->
            val wv = view as? WebView ?: return@setOnLongClickListener false
            val hit = wv.hitTestResult
            val hitType = hit.type
            val isImageHit = hitType == WebView.HitTestResult.IMAGE_TYPE ||
                hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            val isLinkOrImage = isImageHit || hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE

            // Never swallow plain text selection, text inputs (<input>/<textarea>),
            // or site-specific long-press handlers (e.g. video 2x hold, custom context menus)
            if (!isLinkOrImage) {
                return@setOnLongClickListener false
            }

            val viewW = wv.width.coerceAtLeast(1).toFloat()
            val viewH = wv.height.coerceAtLeast(1).toFloat()
            val normX = (lastTouchX / viewW).coerceIn(0f, 1f)
            val normY = (lastTouchY / viewH).coerceIn(0f, 1f)
            val pageUrlSnap = wv.url.orEmpty()
            val pageTitleSnap = wv.title.orEmpty()

            fun dispatchWithJsOrFallback(nativeImgSrc: String, nativeLinkHref: String) {
                if (wv.settings.javaScriptEnabled) {
                    wv.evaluateJavascript(
                        buildHitTestJs(normX, normY, isImageHit, nativeImgSrc, nativeLinkHref)
                    ) { raw ->
                        val parsed = parseHitTestJson(raw, pageUrlSnap)
                            ?: fallbackHitTest(hit, nativeImgSrc, nativeLinkHref, pageUrlSnap, pageTitleSnap)
                        if (parsed != null) {
                            wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            callbacks.onContextLongPress(parsed)
                        }
                    }
                } else {
                    val target = fallbackHitTest(hit, nativeImgSrc, nativeLinkHref, pageUrlSnap, pageTitleSnap)
                    if (target != null) {
                        wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        callbacks.onContextLongPress(target)
                    }
                }
            }

            // Query Chromium's native focused node data so SRC_IMAGE_ANCHOR_TYPE (e.g. Wikipedia linked images)
            // always receives the exact image CDN `src` AND the wrapping anchor `url` cleanly.
            val hrefHandler = android.os.Handler(android.os.Looper.getMainLooper()) { msg ->
                val data = msg.data
                val nImg = normalizeWebUrl(data?.getString("src"), pageUrlSnap)
                val nLink = normalizeWebUrl(data?.getString("url"), pageUrlSnap)
                dispatchWithJsOrFallback(nImg, nLink)
                true
            }
            val msg = hrefHandler.obtainMessage()
            wv.requestFocusNodeHref(msg)
            true
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            callbacks.onDownload(url, userAgent, contentDisposition, mimeType, contentLength)
        }

        webView.webViewClient = object : WebViewClient() {

            private val attemptedHttpsUpgrades = mutableSetOf<String>()

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (request == null || request.isForMainFrame) return null
                val cfg = settingsProvider()
                val (_, _, adBlockOverride) = callbacks.getTabOverrides(tabId)
                val blockAds = adBlockOverride ?: cfg.adBlockerEnabled
                if (!blockAds && !cfg.trackerShield) return null
                val reqUrl = request.url ?: return null
                val host = reqUrl.host ?: return null
                val path = reqUrl.path.orEmpty()
                if (AdBlocker.shouldBlock(host, path, blockAds, cfg.trackerShield)) {
                    callbacks.onTrackerBlocked(tabId)
                    val mime = AdBlocker.blockedResponseMime(path)
                    val body = when (mime) {
                        "application/javascript" -> WebPlatformBridge.BLOCKED_JS_BYTES
                        "application/json" -> WebPlatformBridge.BLOCKED_JSON_BYTES
                        else -> WebPlatformBridge.EMPTY_BYTES
                    }
                    return WebResourceResponse(
                        mime,
                        "utf-8",
                        200,
                        "OK",
                        WebPlatformBridge.BLOCKED_HEADERS,
                        ByteArrayInputStream(body)
                    )
                }
                return null
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val req = request ?: return false
                val uri = req.url ?: return false
                val urlStr = uri.toString()
                val cfg = settingsProvider()
                val scheme = uri.scheme?.lowercase().orEmpty()

                if (!UrlHelper.isSafeWebScheme(uri)) {
                    // Launch external app URIs (intent://, tel:, mailto:, upi:, whatsapp:, market:, etc.)
                    if (!req.isForMainFrame) return true
                    return ExternalAppRouter.tryLaunchExternalUri(
                        context = context,
                        uri = uri,
                        allowHttpAppLink = false,
                        currentPageUrl = view?.url,
                        loadFallbackInWebView = { fallbackUrl -> view?.loadUrl(fallbackUrl) }
                    )
                }

                // Hand off supported cross-host http(s):// links/redirects to installed native apps
                if (req.isForMainFrame &&
                    (req.hasGesture() || req.isRedirect) &&
                    cfg.openLinksInApps &&
                    (scheme == "http" || scheme == "https") &&
                    ExternalAppRouter.tryLaunchExternalUri(
                        context = context,
                        uri = uri,
                        allowHttpAppLink = true,
                        currentPageUrl = view?.url,
                        loadFallbackInWebView = { fallbackUrl -> view?.loadUrl(fallbackUrl) }
                    )
                ) {
                    return true
                }

                // HTTPS-Only enforcement only for main-frame navigations (localhost allowed)
                if (req.isForMainFrame && cfg.httpsOnlyMode && UrlHelper.isInsecureHttp(urlStr) && !callbacks.isHttpOnceAllowed(urlStr)) {
                    val upgraded = UrlHelper.upgradeToHttps(urlStr)
                    if (attemptedHttpsUpgrades.add(urlStr)) {
                        view?.loadUrl(upgraded)
                        return true
                    }
                    callbacks.onPageError(
                        tabId,
                        PageErrorState(
                            kind = PageErrorKind.HTTPS_BLOCKED,
                            message = "Blocked insecure HTTP connection for your protection.",
                            failedUrl = urlStr
                        )
                    )
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (!url.isNullOrBlank() && !url.startsWith("chrome-error://", ignoreCase = true)) {
                    callbacks.onPageStarted(tabId, url)
                    callbacks.onNavStateChanged(tabId, view?.canGoBack() == true, view?.canGoForward() == true)
                    val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
                    val (_, cookieOv, _) = callbacks.getTabOverrides(tabId)
                    val cfg = settingsProvider()
                    val hostBlocked = WebPlatformBridge.isCookieBlockedForHost(host)
                    val cookiesAllowed = (cookieOv ?: cfg.acceptCookies) && !hostBlocked
                    val thirdPartyAllowed = cookiesAllowed && cfg.thirdPartyCookies && !isPrivate
                    if (view != null) {
                        val prev = cookieStateCache[view]
                        if (prev == null || prev.first != cookiesAllowed || prev.second != thirdPartyAllowed) {
                            runCatching {
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(cookiesAllowed)
                                cm.setAcceptThirdPartyCookies(view, thirdPartyAllowed)
                                cookieStateCache[view] = cookiesAllowed to thirdPartyAllowed
                            }
                        }
                    }
                    if (!cookiesAllowed && host.isNotBlank() && (cookieOv == false || hostBlocked)) {
                        WebPlatformBridge.expireCookiesForHost(host, url)
                    }
                    if (!cookiesAllowed && view?.settings?.javaScriptEnabled == true && !url.startsWith("file://")) {
                        view.evaluateJavascript(WebPlatformBridge.COOKIE_BLOCK_JS, null)
                    }
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                val finalUrl = url.orEmpty()
                if (finalUrl.isNotBlank() && !finalUrl.startsWith("chrome-error://", ignoreCase = true)) {
                    callbacks.onPageCommitVisible(tabId, finalUrl)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val finalUrl = url.orEmpty()
                if (finalUrl.startsWith("chrome-error://", ignoreCase = true)) {
                    return
                }
                val title = view?.title?.takeIf { it.isNotBlank() } ?: UrlHelper.displayHost(finalUrl)
                callbacks.onPageFinished(
                    tabId = tabId,
                    url = finalUrl,
                    title = title,
                    canBack = view?.canGoBack() == true,
                    canForward = view?.canGoForward() == true
                )
                val cfg = settingsProvider()
                if (callbacks.consumeCacheBypass(tabId) && view != null) {
                    val offline = !isNetworkOnline(context) || cfg.offlineFirstMode
                    view.settings.cacheMode = when {
                        isPrivate -> WebSettings.LOAD_NO_CACHE
                        offline -> WebSettings.LOAD_CACHE_ELSE_NETWORK
                        else -> WebSettings.LOAD_DEFAULT
                    }
                    view.setInitialScale(0)
                }
                val (_, cookieOvNow, adOvNow) = callbacks.getTabOverrides(tabId)
                val hostNow = runCatching { Uri.parse(finalUrl).host.orEmpty() }.getOrDefault("")
                val hostBlockedNow = WebPlatformBridge.isCookieBlockedForHost(hostNow)
                val cookiesAllowedNow = (cookieOvNow ?: cfg.acceptCookies) && !hostBlockedNow
                val jsActive = view?.settings?.javaScriptEnabled == true
                if (jsActive && !finalUrl.startsWith("file://")) {
                    if (!cookiesAllowedNow) {
                        view?.evaluateJavascript(WebPlatformBridge.COOKIE_BLOCK_JS, null)
                        if (hostNow.isNotBlank() && (cookieOvNow == false || hostBlockedNow)) {
                            WebPlatformBridge.expireCookiesForHost(hostNow, finalUrl)
                        }
                    }
                    if (adOvNow ?: cfg.adBlockerEnabled) {
                        view?.evaluateJavascript(AdBlocker.COSMETIC_HIDE_JS, null)
                    }
                }
            }

            override fun onReceivedHttpError(
                view: WebView?,
                request: WebResourceRequest?,
                errorResponse: WebResourceResponse?
            ) {
                super.onReceivedHttpError(view, request, errorResponse)
                val reqUrl = request?.url?.toString().orEmpty()
                val mime = errorResponse?.mimeType.orEmpty()
                val isHtmlDoc = mime.isBlank() || mime.contains("html", ignoreCase = true)
                if (request?.isForMainFrame == true &&
                    errorResponse?.statusCode == 404 &&
                    isHtmlDoc &&
                    !reqUrl.endsWith("/favicon.ico", ignoreCase = true) &&
                    !reqUrl.startsWith("about:", ignoreCase = true)
                ) {
                    callbacks.onPageError(
                        tabId,
                        PageErrorState(
                            kind = PageErrorKind.NOT_FOUND_404,
                            message = "This page doesn't exist or was moved.",
                            failedUrl = reqUrl,
                            httpCode = 404
                        )
                    )
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame != true) return

                val code = error?.errorCode ?: 0
                val desc = error?.description?.toString() ?: "Unable to load page"
                val failedUrl = request.url?.toString().orEmpty()

                // Ignore aborted redirects, cancelled SPA navigations, and unsupported deep-link probes
                if (code == ERROR_UNSUPPORTED_SCHEME ||
                    desc.contains("ERR_ABORTED", ignoreCase = true) ||
                    desc.contains("ERR_BLOCKED_BY_ORB", ignoreCase = true) ||
                    desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
                    desc.contains("ERR_UNKNOWN_URL_SCHEME", ignoreCase = true)
                ) {
                    return
                }

                // Ignore stale error callbacks from an already-superseded navigation
                val activeUrl = view?.url.orEmpty()
                if (activeUrl.isNotBlank() && failedUrl.isNotBlank() &&
                    activeUrl != "about:blank" &&
                    activeUrl.substringBefore('#') != failedUrl.substringBefore('#') &&
                    code == ERROR_UNKNOWN
                ) {
                    return
                }

                val isOfflineErr = !isNetworkOnline(context) ||
                    code == ERROR_HOST_LOOKUP ||
                    code == ERROR_CONNECT ||
                    desc.contains("INTERNET_DISCONNECTED", ignoreCase = true) ||
                    desc.contains("NAME_NOT_RESOLVED", ignoreCase = true)
                callbacks.onPageError(
                    tabId,
                    PageErrorState(
                        kind = if (isOfflineErr) PageErrorKind.OFFLINE else PageErrorKind.GENERIC,
                        message = desc,
                        failedUrl = failedUrl,
                        httpCode = code
                    )
                )
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                // Enterprise crash guard: gracefully recover renderer without killing app
                callbacks.onRendererCrash(tabId)
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                consoleMessage?.let { cm ->
                    val lvl = when (cm.messageLevel()) {
                        ConsoleMessage.MessageLevel.ERROR -> "ERROR"
                        ConsoleMessage.MessageLevel.WARNING -> "WARN"
                        ConsoleMessage.MessageLevel.LOG -> "LOG"
                        else -> "INFO"
                    }
                    callbacks.onConsoleMessage(
                        tabId = tabId,
                        level = lvl,
                        message = cm.message().orEmpty(),
                        source = cm.sourceId().orEmpty(),
                        lineNumber = cm.lineNumber()
                    )
                }
                return super.onConsoleMessage(consoleMessage)
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                callbacks.onProgressChanged(tabId, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                val currentUrl = view?.url.orEmpty()
                if (currentUrl.startsWith("chrome-error://", ignoreCase = true)) return
                if (!title.isNullOrBlank() && !title.equals("Webpage not available", ignoreCase = true)) {
                    callbacks.onTitleChanged(tabId, title)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onShowCustomView(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onHideCustomView()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val cfg = settingsProvider()
                if (cfg.blockPopups && !isUserGesture) {
                    callbacks.onPopupBlocked(tabId)
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val temp = WebView(context)
                var cleaned = false
                fun cleanup() {
                    if (!cleaned) {
                        cleaned = true
                        temp.post { runCatching { temp.destroy() } }
                    }
                }
                temp.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        innerView: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val targetUrl = request?.url?.toString()
                        if (!targetUrl.isNullOrBlank()) {
                            callbacks.onOpenNewTab(targetUrl, isPrivate)
                        }
                        cleanup()
                        return true
                    }

                    override fun onPageStarted(innerView: WebView?, url: String?, favicon: Bitmap?) {
                        if (!url.isNullOrBlank() && url != "about:blank") {
                            callbacks.onOpenNewTab(url, isPrivate)
                            cleanup()
                        }
                    }
                }
                // Safety leak guard in case popup never triggers a navigation
                temp.postDelayed({ cleanup() }, 10_000L)
                transport.webView = temp
                resultMsg.sendToTarget()
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                return callbacks.onJsAlert(tabId, url.orEmpty(), message.orEmpty(), result)
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                return callbacks.onJsConfirm(tabId, url.orEmpty(), message.orEmpty(), result)
            }

            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?
            ): Boolean {
                if (result == null) return false
                return callbacks.onJsPrompt(tabId, url.orEmpty(), message.orEmpty(), defaultValue.orEmpty(), result)
            }

            override fun onJsBeforeUnload(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                if (result == null) return false
                return callbacks.onJsBeforeUnload(tabId, url.orEmpty(), message.orEmpty(), result)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                val accept = fileChooserParams?.acceptTypes
                    ?.flatMap { it.split(',') }
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.toTypedArray()
                    ?: arrayOf("*/*")
                val allowMultiple = fileChooserParams?.mode == FileChooserParams.MODE_OPEN_MULTIPLE
                val captureEnabled = fileChooserParams?.isCaptureEnabled == true
                callbacks.onFileChooser(
                    filePathCallback,
                    FileChooserRequest(
                        acceptTypes = if (accept.isEmpty()) arrayOf("*/*") else accept,
                        allowMultiple = allowMultiple,
                        captureEnabled = captureEnabled
                    )
                )
                return true
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin != null && callback != null) {
                    callbacks.onGeolocationRequest(origin, callback)
                }
            }

            override fun onGeolocationPermissionsHidePrompt() {
                callbacks.onGeolocationPermissionsHidePrompt()
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request != null) {
                    callbacks.onMediaPermissionRequest(request)
                }
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                if (request != null) {
                    callbacks.onPermissionRequestCanceled(request)
                }
            }
        }

        return webView
    }

    private fun fallbackHitTest(
        hit: WebView.HitTestResult,
        nativeImgSrc: String,
        nativeLinkHref: String,
        pageUrl: String,
        pageTitle: String
    ): ContextPanelTarget? {
        val extra = normalizeWebUrl(hit.extra, pageUrl)
        return when (hit.type) {
            WebView.HitTestResult.IMAGE_TYPE -> {
                val imgUrl = nativeImgSrc.ifBlank { extra }
                if (imgUrl.isBlank()) null
                else ContextPanelTarget(
                    kind = ContextTargetKind.IMAGE,
                    url = imgUrl,
                    pageLinkUrl = nativeLinkHref,
                    pageUrl = pageUrl,
                    pageTitle = pageTitle
                )
            }
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                val linkUrl = nativeLinkHref.ifBlank { extra }
                if (nativeImgSrc.isNotBlank()) {
                    ContextPanelTarget(
                        kind = ContextTargetKind.IMAGE,
                        url = nativeImgSrc,
                        pageLinkUrl = linkUrl,
                        pageUrl = pageUrl,
                        pageTitle = pageTitle
                    )
                } else if (linkUrl.isNotBlank()) {
                    ContextPanelTarget(
                        kind = ContextTargetKind.LINK,
                        url = linkUrl,
                        pageLinkUrl = linkUrl,
                        pageUrl = pageUrl,
                        pageTitle = pageTitle
                    )
                } else {
                    null
                }
            }
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                val linkUrl = nativeLinkHref.ifBlank { extra }
                if (linkUrl.isBlank()) null
                else ContextPanelTarget(
                    kind = ContextTargetKind.LINK,
                    url = linkUrl,
                    pageLinkUrl = linkUrl,
                    pageUrl = pageUrl,
                    pageTitle = pageTitle
                )
            }
            else -> null
        }
    }

    private fun parseHitTestJson(raw: String?, fallbackPageUrl: String): ContextPanelTarget? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            val unwrapped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONTokener(raw).nextValue().toString()
            } else raw
            val obj = JSONObject(unwrapped)
            val kindStr = obj.optString("kind")
            val pageUrl = obj.optString("pageUrl").ifBlank { fallbackPageUrl }
            val url = normalizeWebUrl(obj.optString("url"), pageUrl)
            if (kindStr.isBlank() || url.isBlank()) return@runCatching null
            val kind = when (kindStr) {
                "VIDEO" -> ContextTargetKind.VIDEO
                "AUDIO" -> ContextTargetKind.AUDIO
                "IMAGE" -> ContextTargetKind.IMAGE
                else -> ContextTargetKind.LINK
            }
            ContextPanelTarget(
                kind = kind,
                url = url,
                pageLinkUrl = normalizeWebUrl(obj.optString("linkUrl"), pageUrl),
                linkText = obj.optString("text"),
                isProtectedStream = obj.optBoolean("protectedStream", false),
                cssSelector = obj.optString("selector"),
                elementTag = obj.optString("tag"),
                pageUrl = pageUrl,
                pageTitle = obj.optString("pageTitle")
            )
        }.getOrNull()
    }

    fun readCertificateInfo(webView: WebView?, url: String): SiteCertificateInfo {
        val isInternal = UrlHelper.isInternalUrl(url)
        val isHome = url == com.example.data.MOBCOB_HOME_URL
        val host = when {
            isHome -> "Mobcob Homepage"
            isInternal -> UrlHelper.displayHost(url)
            else -> UrlHelper.displayHost(url)
        }
        val isLocal = UrlHelper.isLocalhostUrl(url)
        val isOffline = url.startsWith("file://") && url.endsWith(".mht")
        val isHttps = url.startsWith("https://", ignoreCase = true)
        val cert: SslCertificate? = webView?.certificate
        val dateFmt = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

        return SiteCertificateInfo(
            host = host,
            url = url,
            connectionLabel = when {
                isHome -> "Mobcob Homepage · Verified Safe"
                isInternal -> "Mobcob internal page · Verified Safe"
                isOffline -> "Offline saved archive"
                isLocal -> "Localhost development connection"
                isHttps && cert != null -> "Connection is secure (TLS verified)"
                isHttps -> "HTTPS encrypted connection"
                else -> "Insecure HTTP connection"
            },
            isSecure = isInternal || isHttps || isLocal || isOffline,
            isLocalhost = isLocal,
            isOffline = isOffline,
            issuedTo = cert?.issuedTo?.cName?.ifBlank { cert.issuedTo?.oName.orEmpty() }.orEmpty(),
            issuedBy = cert?.issuedBy?.cName?.ifBlank { cert.issuedBy?.oName.orEmpty() }.orEmpty(),
            validFrom = cert?.validNotBeforeDate?.let { dateFmt.format(it) }.orEmpty(),
            validUntil = cert?.validNotAfterDate?.let { dateFmt.format(it) }.orEmpty()
        )
    }

    fun parseDiagnosticsReport(rawJson: String?): WebApiDiagnosticsReport {
        if (rawJson.isNullOrBlank() || rawJson == "null") return WebApiDiagnosticsReport()
        return runCatching {
            val decoded = if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
                JSONTokener(rawJson).nextValue().toString()
            } else {
                rawJson
            }
            if (decoded.trimStart().startsWith("[")) {
                return@runCatching WebApiDiagnosticsReport(apiItems = parseDiagnosticsJson(rawJson))
            }
            val root = JSONObject(decoded)
            val apiArr = root.optJSONArray("apiItems") ?: JSONArray()
            val apiItems = buildList {
                for (i in 0 until apiArr.length()) {
                    val obj = apiArr.getJSONObject(i)
                    add(
                        ApiDiagnosticItem(
                            name = obj.optString("name"),
                            category = obj.optString("category"),
                            supported = obj.optBoolean("ok"),
                            detail = obj.optString("detail")
                        )
                    )
                }
            }
            val ifaceArr = root.optJSONArray("windowInterfaces") ?: JSONArray()
            val ifaces = buildList {
                for (i in 0 until ifaceArr.length()) {
                    val obj = ifaceArr.getJSONObject(i)
                    add(
                        WindowInterfaceEntry(
                            name = obj.optString("name"),
                            kind = obj.optString("kind", "Property"),
                            category = obj.optString("category", "Web Platform")
                        )
                    )
                }
            }
            WebApiDiagnosticsReport(
                apiItems = apiItems,
                windowInterfaces = ifaces,
                totalWindowProps = root.optInt("totalWindowProps", ifaces.size)
            )
        }.getOrDefault(WebApiDiagnosticsReport())
    }

    fun parseDiagnosticsJson(rawJson: String?): List<ApiDiagnosticItem> {
        if (rawJson.isNullOrBlank() || rawJson == "null") return emptyList()
        return runCatching {
            val decoded = if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
                JSONTokener(rawJson).nextValue().toString()
            } else {
                rawJson
            }
            val unwrapped = if (decoded.trimStart().startsWith("{")) {
                JSONObject(decoded).optJSONArray("apiItems") ?: JSONArray()
            } else {
                JSONArray(decoded)
            }
            buildList {
                for (i in 0 until unwrapped.length()) {
                    val obj = unwrapped.getJSONObject(i)
                    add(
                        ApiDiagnosticItem(
                            name = obj.optString("name"),
                            category = obj.optString("category"),
                            supported = obj.optBoolean("ok"),
                            detail = obj.optString("detail")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
