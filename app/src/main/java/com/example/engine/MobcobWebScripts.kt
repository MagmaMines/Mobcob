package com.example.engine

import android.net.Uri
import com.example.data.ApiDiagnosticItem
import com.example.data.WebApiDiagnosticsReport
import com.example.data.WindowInterfaceEntry
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URL

/**
 * Pure JavaScript helpers & response parsers shared across GeckoView tabs
 * (DevTools, Reader Mode, Speech Extraction, Web API Diagnostics, Media, and Scroll).
 */
object MobcobWebScripts {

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
            return runCatching { URL(URL(basePageUrl), candidate).toString() }
                .getOrDefault(candidate)
        }
        return candidate
    }

    // Deprecated: cookie blocking is enforced natively in GeckoView (RFC 6265) without JS overrides.
    const val COOKIE_BLOCK_JS = ""

    const val DIAGNOSTICS_JS = """
        (function(){
          function has(fn){ try { return !!fn(); } catch(e){ return false; } }
          function gl(v){ try { var c=document.createElement('canvas'); return !!c.getContext(v); } catch(e){ return false; } }
          function storageOk(k){ try { return !!window[k]; } catch(e){ return false; } }
          var specs = [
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
            ['Save File Picker (FSA)','Storage',function(){ return typeof window.showSaveFilePicker==='function'; }],
            ['Directory Picker (FSA)','Storage',function(){ return typeof window.showDirectoryPicker==='function'; }],
            ['Cookie Store API','Storage',function(){ return !!window.cookieStore; }],
            ['Web Share canShare()','Device',function(){ return typeof navigator.canShare==='function'; }],
            ['WebAssembly (WASM)','Compute',function(){ return typeof WebAssembly==='object' && typeof WebAssembly.instantiate==='function'; }],
            ['WASM Streaming','Compute',function(){ return typeof WebAssembly==='object' && typeof WebAssembly.compileStreaming==='function'; }],
            ['Web Workers','Compute',function(){ return typeof Worker==='function'; }],
            ['Shared Workers','Compute',function(){ return typeof SharedWorker==='function'; }],
            ['SharedArrayBuffer','Compute',function(){ return typeof SharedArrayBuffer!=='undefined' && !!window.crossOriginIsolated; }],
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
            ['Intl (i18n)','Localization',function(){ return typeof Intl==='object'; }],
            ['Temporal API','JS Core',function(){ return typeof Temporal==='object'; }],
            ['Math / Float16Array','JS Core',function(){ return typeof Math==='object' && typeof Float16Array==='function'; }],
            ['DataView / ArrayBuffer','JS Core',function(){ return typeof DataView==='function' && typeof ArrayBuffer==='function'; }],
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
            ['WebVTT / TextTrack','Media & Audio',function(){ return typeof VTTCue==='function'; }],
            ['HTML5 Audio','Media & Audio',function(){ return typeof HTMLAudioElement==='function'; }],
            ['HTML5 Video','Media & Audio',function(){ return typeof HTMLVideoElement==='function'; }],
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
            ['Web Crypto (SubtleCrypto)','Security',function(){ return !!(window.crypto && window.crypto.subtle); }],
            ['Crypto randomUUID','Security',function(){ return !!(window.crypto && window.crypto.randomUUID); }],
            ['WebAuthn / Credentials','Security',function(){ return !!navigator.credentials && typeof PublicKeyCredential==='function'; }],
            ['Permissions API','Security',function(){ return !!navigator.permissions; }],
            ['Content Security Policy','Security',function(){ return typeof SecurityPolicyViolationEvent==='function'; }],
            ['Subresource Integrity','Security',function(){ return 'integrity' in document.createElement('script'); }],
            ['CORP / SameSite','Security',function(){ return typeof window.isSecureContext==='boolean'; }],
            ['History API','Navigation',function(){ return !!window.history && typeof history.pushState==='function'; }],
            ['Fullscreen API','Display',function(){ return !!document.fullscreenEnabled; }],
            ['Screen Orientation','Display',function(){ return !!(screen && screen.orientation); }],
            ['Visual Viewport','Display',function(){ return !!window.visualViewport; }],
            ['Screen Wake Lock','Device',function(){ return !!navigator.wakeLock; }],
            ['Clipboard API','Device',function(){ return !!navigator.clipboard; }],
            ['Geolocation API','Device',function(){ return 'geolocation' in navigator; }],
            ['Notifications API','Device',function(){ return 'Notification' in window; }],
            ['Push API','Device',function(){ return typeof PushManager==='function'; }],
            ['Vibration API','Device',function(){ return typeof navigator.vibrate==='function'; }],
            ['Gamepad API','Hardware',function(){ return typeof navigator.getGamepads==='function'; }],
            ['WebXR (AR/VR)','Hardware',function(){ return !!navigator.xr; }],
            ['DeviceMotion','Sensors',function(){ return 'DeviceMotionEvent' in window; }],
            ['DeviceOrientation','Sensors',function(){ return 'DeviceOrientationEvent' in window; }],
            ['Pointer Events','Input',function(){ return typeof PointerEvent==='function'; }],
            ['Touch Events','Input',function(){ return 'ontouchstart' in window || navigator.maxTouchPoints > 0; }],
            ['Pointer Lock','Input',function(){ return !!document.exitPointerLock; }],
            ['Web Share API','Device',function(){ return typeof navigator.share==='function'; }],
            ['Navigation Timing','Performance',function(){ return typeof PerformanceNavigationTiming==='function'; }],
            ['Resource Timing','Performance',function(){ return typeof PerformanceResourceTiming==='function'; }],
            ['User Timing (mark/measure)','Performance',function(){ return !!(performance && performance.mark); }],
            ['Paint Timing','Performance',function(){ return typeof PerformancePaintTiming==='function'; }],
            ['WebVitals / LCP','Performance',function(){ return typeof LargestContentfulPaint==='function'; }],
            ['Event Timing','Performance',function(){ return typeof PerformanceEventTiming==='function'; }],
            ['Drag & Drop API','Input',function(){ return typeof DataTransfer==='function'; }],
            ['Selection API','Input',function(){ return typeof Selection==='function'; }],
            ['Input Events','Input',function(){ return typeof InputEvent==='function'; }],
            ['Battery Status API','Hardware',function(){ return typeof navigator.getBattery==='function'; }],
            ['Global Privacy Control','Security',function(){ return !!navigator.globalPrivacyControl; }],
            ['WAI-ARIA / Accessibility','Accessibility',function(){ return 'ariaLabel' in Element.prototype && 'role' in Element.prototype; }],
            ['WebIDL / EventTarget','DOM',function(){ return typeof EventTarget==='function' && typeof CustomEvent==='function'; }],
            ['CSS Grid & Subgrid','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('display: grid') && CSS.supports('grid-template-rows: subgrid')); }],
            ['CSS Container Queries','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('container-type: inline-size')); }],
            ['CSS Custom Properties','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('--a', '1')); }],
            ['CSS :has() Selector','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('selector(:has(*))')); }],
            ['MathML','Markup',function(){ return typeof MathMLElement==='function'; }],
            ['ES Import Maps','JS Core',function(){ return !!(window.HTMLScriptElement && HTMLScriptElement.supports && HTMLScriptElement.supports('importmap')); }],
            ['Unpatched WebRTC Native','W3C Native',function(){ return typeof RTCPeerConnection==='function' && !RTCPeerConnection.__mobcobWrapped; }],
            ['Unpatched document.cookie','W3C Native',function(){ return !Object.prototype.hasOwnProperty.call(document, 'cookie'); }],
            ['Unpatched Canvas2D Native','W3C Native',function(){ return typeof CanvasRenderingContext2D==='function' && typeof CanvasRenderingContext2D.prototype.getImageData==='function'; }],
            ['Unpatched WebAudio Native','W3C Native',function(){ return typeof AudioBuffer==='function' && typeof AudioBuffer.prototype.getChannelData==='function'; }],
            ['Cross-Frame Realm Access','W3C Native',function(){ return typeof window.top==='object' && typeof window.frames==='object'; }],
            ['Navigation API','Navigation',function(){ return !!window.navigation; }],
            ['AbortSignal.timeout','Network',function(){ return typeof AbortSignal==='function' && typeof AbortSignal.timeout==='function'; }],
            ['Intl.Segmenter','Localization',function(){ return typeof Intl==='object' && typeof Intl.Segmenter==='function'; }],
            ['CSS Nesting','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('selector(&)')); }],
            ['CSS content-visibility','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('content-visibility: auto')); }],
            ['CSS Anchor Positioning','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('anchor-name: --a')); }],
            ['CSS Scroll-Driven Anim','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('animation-timeline: scroll()')); }],
            ['Picture-in-Picture','Media & Audio',function(){ return !!document.pictureInPictureEnabled; }],
            ['Payment Request API','Security',function(){ return typeof PaymentRequest==='function'; }],
            ['Web MIDI API','Hardware',function(){ return typeof navigator.requestMIDIAccess==='function'; }],
            ['Web Bluetooth API','Hardware',function(){ return !!navigator.bluetooth; }],
            ['WebUSB API','Hardware',function(){ return !!navigator.usb; }],
            ['WebHID API','Hardware',function(){ return !!navigator.hid; }],
            ['Web Serial API','Hardware',function(){ return !!navigator.serial; }],
            ['Web NFC API','Hardware',function(){ return typeof NDEFReader==='function'; }],
            ['FedCM (IdentityCredential)','Security',function(){ return typeof IdentityCredential==='function'; }],
            ['DecompressionStream','Network',function(){ return typeof DecompressionStream==='function'; }],
            ['CSS @layer (Cascade)','CSS & Layout',function(){ return typeof CSSLayerBlockRule==='function'; }],
            ['CSS @scope','CSS & Layout',function(){ return typeof CSSScopeRule==='function'; }],
            ['CSS backdrop-filter','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('backdrop-filter: blur(4px)')); }],
            ['CSS color-mix() / oklch()','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('color: color-mix(in oklch, red, blue)')); }],
            ['CSS light-dark()','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('color: light-dark(#fff, #000)')); }],
            ['CSS aspect-ratio','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('aspect-ratio: 16 / 9')); }],
            ['CSS @starting-style','CSS & Layout',function(){ return typeof CSSStartingStyleRule==='function'; }],
            ['URL.canParse()','Network',function(){ return typeof URL==='function' && typeof URL.canParse==='function'; }],
            ['Promise.withResolvers()','JS Core',function(){ return typeof Promise==='function' && typeof Promise.withResolvers==='function'; }],
            ['AbortSignal.any()','Network',function(){ return typeof AbortSignal==='function' && typeof AbortSignal.any==='function'; }],
            ['ClipboardItem API','Device',function(){ return typeof ClipboardItem==='function'; }],
            ['KeyframeEffect (WAAPI)','Graphics',function(){ return typeof KeyframeEffect==='function'; }],
            ['CSS.supports()','CSS & Layout',function(){ return !!(window.CSS && typeof CSS.supports==='function'); }],
            ['Web App Manifest Link','DOM',function(){ return typeof HTMLLinkElement==='function' && 'relList' in HTMLLinkElement.prototype; }],
            ['Permissions Policy','Security',function(){ return !!(document.featurePolicy || document.permissionsPolicy); }],
            ['CSS text-wrap: balance','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('text-wrap: balance')); }],
            ['CSS font-palette','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('font-palette: normal')); }],
            ['CSS scroll-snap-type','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('scroll-snap-type: x mandatory')); }],
            ['CSS overscroll-behavior','CSS & Layout',function(){ return !!(window.CSS && CSS.supports && CSS.supports('overscroll-behavior: contain')); }],
            ['CSS prefers-contrast','CSS & Layout',function(){ return typeof window.matchMedia==='function' && window.matchMedia('(prefers-contrast: no-preference)').media !== 'not all'; }],
            ['Cross-Doc View Transition','CSS & Layout',function(){ return typeof PageSwapEvent==='function' || typeof PageRevealEvent==='function'; }],
            ['WebAuthn L3 Capabilities','Security',function(){ return typeof PublicKeyCredential==='function' && typeof PublicKeyCredential.getClientCapabilities==='function'; }],
            ['Element.checkVisibility()','DOM',function(){ return typeof Element==='function' && typeof Element.prototype.checkVisibility==='function'; }],
            ['Element.setHTML() Sanitizer','Security',function(){ return typeof Element==='function' && typeof Element.prototype.setHTML==='function'; }],
            ['Invoker Commands API','DOM',function(){ return typeof HTMLButtonElement==='function' && 'commandForElement' in HTMLButtonElement.prototype; }],
            ['Object.groupBy()','JS Core',function(){ return typeof Object.groupBy==='function'; }],
            ['Set Methods (union/inter)','JS Core',function(){ return typeof Set==='function' && typeof Set.prototype.union==='function'; }],
            ['Iterator Helpers','JS Core',function(){ return typeof Iterator==='function' && typeof Iterator.prototype.map==='function'; }],
            ['RegExp.escape()','JS Core',function(){ return typeof RegExp.escape==='function'; }],
            ['High-Res Perf.now()','Performance',function(){ return typeof performance==='object' && typeof performance.now==='function'; }]
          ];
          var items = specs.map(function(s){
            var ok = has(s[2]);
            var name = s[0];
            var detail = ok ? 'Live in GeckoView' : 'Not available on this page or device';
            if (name === 'SharedArrayBuffer' || name === 'Cross-Origin Isolated') {
              detail = ok
                ? 'Active natively (site sent COOP + COEP headers)'
                : (!window.isSecureContext
                    ? 'Needs HTTPS (or localhost)'
                    : 'Site must send COOP: same-origin + COEP headers (browser standard)');
            } else if (name === 'Battery Status API') {
              detail = ok
                ? (navigator.getBattery && navigator.getBattery.__mobcobBridge
                    ? 'Live (Mobcob real Android BatteryManager bridge · Normal tabs only)'
                    : 'Exposed natively')
                : 'Off in Private/Sandbox/Shields or omitted by Mozilla Gecko for anti-fingerprinting';
            } else if (name === 'WebGPU') {
              detail = ok
                ? 'Active (hardware GPU backend)'
                : 'Needs supported Android GPU/Vulkan driver & GeckoView WebGPU flag';
            } else if (name === 'Service Workers') {
              detail = ok
                ? 'Live in GeckoView (requires HTTPS or localhost to register)'
                : 'Needs HTTPS secure context (blocked on plain HTTP or data: pages)';
            } else if (name === 'Network Information') {
              detail = ok
                ? (navigator.connection && navigator.connection.__mobcobBridge
                    ? 'Live (Mobcob real Android ConnectivityManager bridge · Normal tabs only)'
                    : 'Active natively')
                : 'Off in Private/Sandbox/Shields (protects Wi-Fi/cellular info)';
            } else if (name === 'File System Access' || name === 'Save File Picker (FSA)' || name === 'Directory Picker (FSA)') {
              detail = ok
                ? ((window.showOpenFilePicker && window.showOpenFilePicker.__mobcobBridge)
                    ? 'Live (Mobcob real Android picker & Download Manager bridge)'
                    : 'Active natively')
                : 'Enable Chromium Draft API Bridge in Settings → Experimental';
            } else if (name === 'Cookie Store API') {
              detail = ok
                ? ((window.cookieStore && window.cookieStore.__mobcobBridge)
                    ? 'Live (Mobcob real async document.cookie bridge)'
                    : 'Active natively')
                : 'Enable Chromium Draft API Bridge in Settings → Experimental';
            } else if (name === 'Web Bluetooth API' || name === 'WebUSB API' || name === 'WebHID API' || name === 'Web Serial API' || name === 'Web NFC API') {
              detail = ok
                ? 'Active'
                : 'Intentionally omitted by Mozilla Gecko for security & privacy (never faked)';
            } else if (name === 'Web Share API') {
              detail = ok
                ? 'Live (wired to Android Share sheet)'
                : 'Requires HTTPS secure context';
            } else if (name === 'Notifications API') {
              detail = ok
                ? 'Live (wired to Android Notification channel)'
                : 'Requires HTTPS secure context & notification permission';
            }
            return { name: name, category: s[1], ok: ok, detail: detail };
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
