(function () {
  "use strict";

  // Zero-polyfill, zero-mutation bridge. Never modifies window globals or website APIs.
  if (window.__mobcobBridgeLoaded) return;
  window.__mobcobBridgeLoaded = true;

  let port = null;
  let retryAttempt = 0;

  function handleIncoming(msg) {
    if (!msg || !msg.cmd) return;
    const reqId = msg.requestId || "";
    const p = msg.payload || {};
    let data = "";
    try {
      switch (msg.cmd) {
        case "diagnostics":
          data = runDiagnostics();
          break;
        case "reader":
          data = extractReader();
          break;
        case "speech":
          data = extractSpeech();
          break;
        case "selectedText": {
          const sel = window.getSelection();
          data = sel ? String(sel.toString()) : "";
          break;
        }
        case "scroll": {
          const toBottom = !!p.toBottom;
          window.scrollTo({
            top: toBottom ? (document.documentElement.scrollHeight || document.body.scrollHeight || 999999) : 0,
            behavior: "smooth"
          });
          data = "OK";
          break;
        }
        case "mute": {
          const muted = !!p.muted;
          const nodes = document.querySelectorAll("audio, video");
          for (let i = 0; i < nodes.length; i++) nodes[i].muted = muted;
          data = String(nodes.length);
          break;
        }
        case "clearCookies":
          clearPageCookies();
          data = "OK";
          break;
        case "inspectDom":
          data = inspectDom();
          break;
        case "inspectStorage":
          data = inspectStorage();
          break;
        case "inspectPerf":
          data = inspectPerf();
          break;
        case "setStorage": {
          const k = String(p.key || "");
          const v = String(p.value || "");
          if (p.scope === "SESSION") sessionStorage.setItem(k, v);
          else if (p.scope === "COOKIE") document.cookie = k + "=" + encodeURIComponent(v) + ";path=/";
          else localStorage.setItem(k, v);
          data = "OK";
          break;
        }
        case "deleteStorage": {
          const k = String(p.key || "");
          if (p.scope === "SESSION") sessionStorage.removeItem(k);
          else if (p.scope === "COOKIE") document.cookie = k + "=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/";
          else localStorage.removeItem(k);
          data = "OK";
          break;
        }
        case "highlightSelector": {
          const el = document.querySelector(String(p.selector || ""));
          if (!el) { data = "Not found"; break; }
          el.scrollIntoView({ behavior: "smooth", block: "center" });
          const prev = el.style.outline;
          el.style.outline = "3px solid #38BDF8";
          el.style.outlineOffset = "2px";
          setTimeout(() => { el.style.outline = prev; }, 2400);
          data = "Highlighted " + el.tagName.toLowerCase();
          break;
        }
        case "controlVideo": {
          const v = document.querySelector("video");
          if (!v) { data = "NO_VIDEO"; break; }
          const act = String(p.action || "");
          const val = Number(p.value || 0);
          if (act === "togglePlay") {
            if (v.paused) { v.play(); data = "PLAYING"; } else { v.pause(); data = "PAUSED"; }
          } else if (act === "seekBy") {
            v.currentTime = Math.max(0, Math.min(v.duration || 999999, v.currentTime + val));
            data = Math.round(v.currentTime) + "s";
          } else if (act === "setRate") {
            v.playbackRate = val || 1;
            data = v.playbackRate + "x";
          } else if (act === "toggleMute") {
            v.muted = !v.muted;
            data = v.muted ? "MUTED" : "UNMUTED";
          } else {
            data = "OK";
          }
          break;
        }
        case "pythonScripts": {
          const nodes = document.querySelectorAll('script[type="text/python"], script[type="application/python"]');
          const out = [];
          for (let i = 0; i < nodes.length; i++) {
            const code = (nodes[i].textContent || "").trim();
            if (code) out.push(code);
          }
          data = out.join("\n\n# --- Next Script ---\n\n");
          break;
        }
        case "evalJs": {
          const win = window.wrappedJSObject || window;
          const expr = String(p.expression || "");
          const res = win.eval ? win.eval(expr) : undefined;
          data = res === undefined ? "undefined" : (typeof res === "object" ? JSON.stringify(res) : String(res));
          break;
        }
        default:
          data = "";
      }
    } catch (err) {
      data = "Error: " + (err && err.message ? err.message : String(err));
    }
    if (reqId && port) {
      try {
        port.postMessage({ requestId: reqId, ok: true, data: data });
      } catch (e) {}
    }
  }

  function scheduleReconnect() {
    if (retryAttempt >= 6) return;
    const delay = Math.min(2000, 150 * Math.pow(2, retryAttempt));
    retryAttempt += 1;
    setTimeout(connectPort, delay);
  }

  function connectPort() {
    try {
      const p = browser.runtime.connectNative("mobcobNative");
      port = p;
      p.onMessage.addListener((msg) => {
        retryAttempt = 0;
        handleIncoming(msg);
      });
      p.onDisconnect.addListener(() => {
        if (port === p) port = null;
        scheduleReconnect();
      });
    } catch (e) {
      port = null;
      scheduleReconnect();
    }
  }


  function runDiagnostics() {
    const win = window.wrappedJSObject || window;
    const doc = document.wrappedJSObject || document;
    const nav = win.navigator || navigator;
    function has(fn) { try { return !!fn(); } catch (e) { return false; } }
    function gl(v) {
      try {
        const c = doc.createElement("canvas");
        return !!(c && c.getContext && c.getContext(v));
      } catch (e) { return false; }
    }
    function storageOk(k) { try { return !!win[k]; } catch (e) { return false; } }

    const specs = [
      // Core & DOM
      ["DOM Level 4", "DOM", () => typeof win.Document === "function" && typeof win.Element === "function"],
      ["Shadow DOM", "DOM", () => typeof win.ShadowRoot === "function" && !!win.Element.prototype.attachShadow],
      ["Custom Elements", "DOM", () => !!win.customElements],
      ["HTML Templates", "DOM", () => "content" in doc.createElement("template")],
      ["HTML Dialog", "DOM", () => typeof win.HTMLDialogElement === "function"],
      ["Popover API", "DOM", () => "popover" in win.HTMLElement.prototype],
      ["DOMParser", "DOM", () => typeof win.DOMParser === "function"],
      ["XMLSerializer", "DOM", () => typeof win.XMLSerializer === "function"],
      ["Range & Selection", "DOM", () => typeof win.Range === "function" && !!win.getSelection],
      ["TreeWalker", "DOM", () => typeof win.TreeWalker === "function"],
      ["XPath", "DOM", () => typeof win.XPathEvaluator === "function"],
      ["Sanitizer / TrustedTypes", "Security", () => !!win.trustedTypes || !!win.Sanitizer],
      ["MutationObserver", "Observers", () => typeof win.MutationObserver === "function"],
      ["IntersectionObserver", "Observers", () => typeof win.IntersectionObserver === "function"],
      ["ResizeObserver", "Observers", () => typeof win.ResizeObserver === "function"],
      ["PerformanceObserver", "Observers", () => typeof win.PerformanceObserver === "function"],
      ["ReportingObserver", "Observers", () => typeof win.ReportingObserver === "function"],
      ["View Transitions", "Display", () => typeof doc.startViewTransition === "function"],
      ["CSS Houdini Paint", "Display", () => !!(win.CSS && win.CSS.paintWorklet)],
      ["CSS Typed OM", "Display", () => !!(win.CSS && win.CSS.number)],
      // Networking & Messaging
      ["Fetch API", "Network", () => typeof win.fetch === "function"],
      ["Request / Response / Headers", "Network", () => typeof win.Request === "function" && typeof win.Response === "function"],
      ["AbortController", "Network", () => typeof win.AbortController === "function"],
      ["XMLHttpRequest", "Network", () => typeof win.XMLHttpRequest === "function"],
      ["WebSockets", "Network", () => typeof win.WebSocket === "function"],
      ["Server-Sent Events", "Network", () => typeof win.EventSource === "function"],
      ["WebTransport", "Network", () => typeof win.WebTransport === "function"],
      ["Beacon API", "Network", () => typeof nav.sendBeacon === "function"],
      ["Streams API", "Network", () => typeof win.ReadableStream === "function" && typeof win.WritableStream === "function"],
      ["TransformStream", "Network", () => typeof win.TransformStream === "function"],
      ["Compression Streams", "Network", () => typeof win.CompressionStream === "function"],
      ["URL & URLSearchParams", "Network", () => typeof win.URL === "function" && typeof win.URLSearchParams === "function"],
      ["URLPattern", "Network", () => typeof win.URLPattern === "function"],
      ["FormData", "Network", () => typeof win.FormData === "function"],
      ["BroadcastChannel", "Messaging", () => typeof win.BroadcastChannel === "function"],
      ["MessageChannel", "Messaging", () => typeof win.MessageChannel === "function"],
      ["Channel Messaging", "Messaging", () => typeof win.MessagePort === "function"],
      ["Network Information", "Network", () => !!nav.connection],
      // Storage & Offline
      ["LocalStorage", "Storage", () => storageOk("localStorage")],
      ["SessionStorage", "Storage", () => storageOk("sessionStorage")],
      ["IndexedDB", "Storage", () => typeof win.indexedDB !== "undefined"],
      ["Cache API", "Offline", () => "caches" in win],
      ["Service Workers", "Offline", () => "serviceWorker" in nav],
      ["Background Sync", "Offline", () => typeof win.SyncManager === "function"],
      ["Periodic Sync", "Offline", () => typeof win.PeriodicSyncManager === "function"],
      ["StorageManager", "Storage", () => !!(nav.storage && nav.storage.estimate)],
      ["Origin Private FS (OPFS)", "Storage", () => !!(nav.storage && nav.storage.getDirectory)],
      ["File & Blob API", "Storage", () => typeof win.File === "function" && typeof win.Blob === "function"],
      ["FileReader", "Storage", () => typeof win.FileReader === "function"],
      ["File System Access", "Storage", () => typeof win.showOpenFilePicker === "function"],
      ["Cookie Store API", "Storage", () => !!win.cookieStore],
      // Compute, Workers & JS
      ["WebAssembly (WASM)", "Compute", () => typeof win.WebAssembly === "object" && typeof win.WebAssembly.instantiate === "function"],
      ["WASM Streaming", "Compute", () => typeof win.WebAssembly === "object" && typeof win.WebAssembly.compileStreaming === "function"],
      ["Web Workers", "Compute", () => typeof win.Worker === "function"],
      ["Shared Workers", "Compute", () => typeof win.SharedWorker === "function"],
      ["SharedArrayBuffer", "Compute", () => typeof win.SharedArrayBuffer !== "undefined"],
      ["Atomics", "Compute", () => typeof win.Atomics === "object"],
      ["Cross-Origin Isolated", "Security", () => !!win.crossOriginIsolated],
      ["Web Locks API", "Concurrency", () => !!nav.locks],
      ["Scheduler API", "Compute", () => !!win.scheduler],
      ["requestIdleCallback", "Performance", () => typeof win.requestIdleCallback === "function"],
      ["requestAnimationFrame", "Performance", () => typeof win.requestAnimationFrame === "function"],
      ["queueMicrotask", "Compute", () => typeof win.queueMicrotask === "function"],
      ["structuredClone", "Compute", () => typeof win.structuredClone === "function"],
      ["TextEncoder / Decoder", "Compute", () => typeof win.TextEncoder === "function" && typeof win.TextDecoder === "function"],
      ["TextEncoderStream", "Compute", () => typeof win.TextEncoderStream === "function"],
      ["BigInt / BigInt64Array", "JS Core", () => typeof win.BigInt === "function" && typeof win.BigInt64Array === "function"],
      ["WeakRef / Finalization", "JS Core", () => typeof win.WeakRef === "function"],
      ["Proxy / Reflect", "JS Core", () => typeof win.Proxy === "function" && typeof win.Reflect === "object"],
      ["Intl (i18n)", "Localization", () => typeof win.Intl === "object"],
      ["Temporal API", "JS Core", () => typeof win.Temporal === "object"],
      ["DataView / ArrayBuffer", "JS Core", () => typeof win.DataView === "function" && typeof win.ArrayBuffer === "function"],
      // Media, Audio & RTC
      ["WebRTC (RTCPeerConnection)", "Media & RTC", () => typeof win.RTCPeerConnection === "function"],
      ["RTCDataChannel", "Media & RTC", () => typeof win.RTCDataChannel === "function"],
      ["MediaDevices (Cam/Mic)", "Media & RTC", () => !!(nav.mediaDevices && nav.mediaDevices.getUserMedia)],
      ["Screen Capture", "Media & RTC", () => !!(nav.mediaDevices && nav.mediaDevices.getDisplayMedia)],
      ["Web Audio (AudioContext)", "Media & Audio", () => typeof (win.AudioContext || win.webkitAudioContext) === "function"],
      ["AudioWorklet", "Media & Audio", () => typeof win.AudioWorkletNode === "function"],
      ["OfflineAudioContext", "Media & Audio", () => typeof win.OfflineAudioContext === "function"],
      ["MediaRecorder", "Media & Audio", () => typeof win.MediaRecorder === "function"],
      ["Media Source (MSE)", "Media & Audio", () => typeof win.MediaSource === "function"],
      ["Encrypted Media (EME)", "Media & Audio", () => typeof nav.requestMediaKeySystemAccess === "function"],
      ["Media Session API", "Media & Audio", () => !!nav.mediaSession],
      ["Media Capabilities", "Media & Audio", () => !!nav.mediaCapabilities],
      ["WebCodecs (Video/Audio)", "Media & Audio", () => typeof win.VideoDecoder === "function" && typeof win.AudioDecoder === "function"],
      ["Speech Synthesis (TTS)", "Speech", () => "speechSynthesis" in win],
      ["WebVTT / TextTrack", "Media & Audio", () => typeof win.VTTCue === "function"],
      ["HTML5 Audio", "Media & Audio", () => typeof win.HTMLAudioElement === "function"],
      ["HTML5 Video", "Media & Audio", () => typeof win.HTMLVideoElement === "function"],
      ["Picture-in-Picture", "Display", () => "pictureInPictureEnabled" in doc],
      ["ImageCapture", "Media & Audio", () => typeof win.ImageCapture === "function"],
      // Graphics & Canvas
      ["Canvas 2D", "Graphics", () => gl("2d")],
      ["OffscreenCanvas", "Graphics", () => typeof win.OffscreenCanvas === "function"],
      ["WebGL 1.0", "Graphics", () => gl("webgl")],
      ["WebGL 2.0", "Graphics", () => gl("webgl2")],
      ["WebGPU", "Graphics", () => !!nav.gpu],
      ["SVG DOM", "Graphics", () => typeof win.SVGElement === "function"],
      ["Path2D", "Graphics", () => typeof win.Path2D === "function"],
      ["ImageBitmap", "Graphics", () => typeof win.createImageBitmap === "function"],
      ["ImageDecoder", "Graphics", () => typeof win.ImageDecoder === "function"],
      ["DOMMatrix / DOMPoint", "Graphics", () => typeof win.DOMMatrix === "function" && typeof win.DOMPoint === "function"],
      ["Web Animations (WAAPI)", "Graphics", () => typeof win.Animation === "function" && !!win.Element.prototype.animate],
      ["Font Loading API", "Display", () => !!doc.fonts],
      // Security & Auth
      ["Web Crypto (SubtleCrypto)", "Security", () => !!(win.crypto && win.crypto.subtle)],
      ["Crypto randomUUID", "Security", () => !!(win.crypto && win.crypto.randomUUID)],
      ["WebAuthn / Credentials", "Security", () => !!nav.credentials && typeof win.PublicKeyCredential === "function"],
      ["Permissions API", "Security", () => !!nav.permissions],
      ["Content Security Policy", "Security", () => typeof win.SecurityPolicyViolationEvent === "function"],
      ["Payment Request", "Commerce", () => typeof win.PaymentRequest === "function"],
      ["Subresource Integrity", "Security", () => "integrity" in doc.createElement("script")],
      ["Secure Context", "Security", () => !!win.isSecureContext],
      ["Navigation API", "Navigation", () => !!win.navigation],
      ["History API", "Navigation", () => !!win.history && typeof win.history.pushState === "function"],
      // Device, Display & Hardware
      ["Fullscreen API", "Display", () => !!(doc.fullscreenEnabled || doc.webkitFullscreenEnabled)],
      ["Screen Orientation", "Display", () => !!(win.screen && win.screen.orientation)],
      ["Visual Viewport", "Display", () => !!win.visualViewport],
      ["Screen Wake Lock", "Device", () => !!nav.wakeLock],
      ["Clipboard API", "Device", () => !!nav.clipboard],
      ["Geolocation API", "Device", () => "geolocation" in nav],
      ["Notifications API", "Device", () => "Notification" in win],
      ["Push API", "Device", () => typeof win.PushManager === "function"],
      ["Vibration API", "Device", () => typeof nav.vibrate === "function"],
      ["Gamepad API", "Hardware", () => typeof nav.getGamepads === "function"],
      ["WebXR (AR/VR)", "Hardware", () => !!nav.xr],
      ["DeviceMotion", "Sensors", () => "DeviceMotionEvent" in win],
      ["DeviceOrientation", "Sensors", () => "DeviceOrientationEvent" in win],
      ["Pointer Events", "Input", () => typeof win.PointerEvent === "function"],
      ["Touch Events", "Input", () => "ontouchstart" in win || nav.maxTouchPoints > 0],
      ["Pointer Lock", "Input", () => !!doc.exitPointerLock],
      ["Web Share API", "Device", () => typeof nav.share === "function"],
      // Performance & UI
      ["Navigation Timing", "Performance", () => typeof win.PerformanceNavigationTiming === "function"],
      ["Resource Timing", "Performance", () => typeof win.PerformanceResourceTiming === "function"],
      ["User Timing (mark/measure)", "Performance", () => !!(win.performance && win.performance.mark)],
      ["Paint Timing", "Performance", () => typeof win.PerformancePaintTiming === "function"],
      ["WebVitals / LCP", "Performance", () => typeof win.LargestContentfulPaint === "function"],
      ["Event Timing", "Performance", () => typeof win.PerformanceEventTiming === "function"],
      ["Drag & Drop API", "Input", () => typeof win.DataTransfer === "function"],
      ["Selection API", "Input", () => typeof win.Selection === "function"],
      ["Input Events", "Input", () => typeof win.InputEvent === "function"]
    ];

    const items = specs.map((s) => {
      const ok = has(s[2]);
      let detail = ok ? "Native GeckoView 144 (Firefox)" : "Not available on this page / platform";
      if (!ok && (s[0] === "SharedArrayBuffer" || s[0] === "Cross-Origin Isolated")) {
        detail = !win.isSecureContext
          ? "Requires HTTPS secure context"
          : "Requires site COOP (same-origin) + COEP (require-corp) headers";
      } else if (!ok && s[0] === "Service Workers") {
        detail = !win.isSecureContext ? "Requires HTTPS secure context" : "Disabled or blocked on this origin";
      }
      return { name: s[0], category: s[1], ok: ok, detail: detail };
    });

    function catOf(n) {
      if (/^(HTML|DOM|Document|Element|Node|Shadow|CustomElement|CharacterData|Text|Comment|Range|Selection|TreeWalker|XPath|CSS|StyleSheet)/.test(n)) return "DOM & HTML";
      if (/^(SVG|Canvas|WebGL|GPU|Path2D|Image|OffscreenCanvas|FontFace|VideoFrame|DOMMatrix|DOMPoint|DOMRect)/.test(n)) return "Graphics";
      if (/^(Audio|Media|RTC|Speech|VTT|SourceBuffer|Track|MIDI|StereoPanner|Oscillator|Gain|Biquad|Analyser)/.test(n)) return "Media & Audio";
      if (/^(Fetch|Request|Response|Headers|WebSocket|WebTransport|EventSource|URL|XMLHttp|FormData|Abort|Readable|Writable|Transform|Compression|Decompression)/.test(n)) return "Network";
      if (/^(IDB|Cache|Storage|File|Blob|Directory|Cookie|SyncManager|ServiceWorker)/.test(n)) return "Storage";
      if (/^(Crypto|Subtle|Credential|PublicKey|Authenticator|Payment|Trusted|SecurityPolicy|Identity)/.test(n)) return "Security";
      if (/^(Bluetooth|USB|HID|Serial|NFC|XR|Gamepad|Accelerometer|Gyroscope|Magnetometer|Sensor|Geolocation|WakeLock|Battery|Vibration)/.test(n)) return "Hardware";
      if (/^(Worker|SharedWorker|WebAssembly|Atomics|SharedArrayBuffer|Lock|Scheduler|BroadcastChannel|Message)/.test(n)) return "Workers & WASM";
      if (/Event$|Observer$|Error$/.test(n)) return "Events & Observers";
      if (/^(Array|Object|String|Number|Boolean|Symbol|BigInt|Map|Set|Weak|Promise|Proxy|Reflect|JSON|Math|Date|RegExp|Intl|Float|Int|Uint|DataView|Error|Function|Global)/.test(n)) return "JS Built-ins";
      return "Web Platform";
    }

    let names = [];
    try { names = Object.getOwnPropertyNames(win).sort(); } catch (e) {}
    const ifaces = [];
    for (let i = 0; i < names.length; i++) {
      const k = names[i];
      let v;
      try { v = win[k]; } catch (e) { v = undefined; }
      let kind = "Property";
      if (typeof v === "function") {
        kind = /^[A-Z]/.test(k) ? "Constructor" : "Function";
      } else if (v && typeof v === "object") {
        kind = "Object";
      }
      ifaces.push({ name: k, kind: kind, category: catOf(k) });
    }
    return JSON.stringify({ apiItems: items, totalWindowProps: names.length, windowInterfaces: ifaces });
  }

  function extractReader() {
    try {
      const root = document.querySelector('article, main, [role="main"], #mw-content-text, .mw-parser-output') || document.body;
      const h1 = document.querySelector("h1");
      const title = (h1 && h1.innerText) || document.title || "";
      const metaAuthor = document.querySelector('meta[name="author"]');
      const byline = metaAuthor ? metaAuthor.content : location.hostname.replace(/^www\./, "");
      const nodes = root.querySelectorAll("h2, h3, p, li, blockquote");
      const parts = [];
      for (let i = 0; i < nodes.length && parts.length < 180; i++) {
        const n = nodes[i];
        if (n.closest && n.closest("nav, header, footer, aside, .navbox, .infobox, .reflist")) continue;
        const t = (n.innerText || "").trim();
        if (t.length >= 24 || (n.tagName === "H2" && t.length >= 3) || (n.tagName === "H3" && t.length >= 3)) {
          parts.push(t);
        }
      }
      return JSON.stringify({ title: title.trim(), byline: byline, url: location.href, paragraphs: parts });
    } catch (e) {
      return JSON.stringify({ title: document.title || "Article", byline: location.hostname, url: location.href, paragraphs: [] });
    }
  }

  function extractSpeech() {
    try {
      const root = document.querySelector('article, main, [role="main"], #mw-content-text, .mw-parser-output') || document.body;
      const h1 = document.querySelector("h1");
      const title = (h1 && h1.innerText) || document.title || "";
      let text = ((root && root.innerText) || (document.body && document.body.innerText) || "").replace(/\s+/g, " ").trim();
      if (text.length > 6500) text = text.slice(0, 6500);
      return JSON.stringify({ title: title.trim(), url: location.href, text: text });
    } catch (e) {
      return JSON.stringify({ title: document.title || "Page", url: location.href, text: "" });
    }
  }

  function inspectDom() {
    try {
      const selector = "header, nav, main, article, section, h1, h2, h3, p, a[href], button, form, input, img, video, audio, iframe, footer, div[id]";
      const nodes = document.querySelectorAll(selector);
      const out = [];
      for (let i = 0; i < nodes.length && out.length < 65; i++) {
        const el = nodes[i];
        const tag = el.tagName.toLowerCase();
        const id = el.id || "";
        const cls = typeof el.className === "string" ? el.className.trim().split(/\s+/).slice(0, 2).join(".") : "";
        const txt = (el.innerText || el.getAttribute("alt") || el.getAttribute("placeholder") || el.getAttribute("src") || "").replace(/\s+/g, " ").trim().slice(0, 72);
        const sel = tag + (id ? "#" + id : (cls ? "." + cls.split(".")[0] : ""));
        out.push({ tag: tag, id: id, className: cls, textPreview: txt, selector: sel, childCount: el.children ? el.children.length : 0 });
      }
      return JSON.stringify(out);
    } catch (e) { return "[]"; }
  }

  function inspectStorage() {
    const out = [];
    try {
      for (let i = 0; i < localStorage.length && i < 60; i++) {
        const k = localStorage.key(i);
        out.push({ scope: "LOCAL", key: k, value: String(localStorage.getItem(k) || "").slice(0, 300) });
      }
    } catch (e) {}
    try {
      for (let j = 0; j < sessionStorage.length && j < 40; j++) {
        const sk = sessionStorage.key(j);
        out.push({ scope: "SESSION", key: sk, value: String(sessionStorage.getItem(sk) || "").slice(0, 300) });
      }
    } catch (e) {}
    try {
      if (document.cookie) {
        const pairs = document.cookie.split(";");
        for (let c = 0; c < pairs.length && c < 40; c++) {
          const p = pairs[c].trim();
          const idx = p.indexOf("=");
          if (idx > 0) out.push({ scope: "COOKIE", key: p.slice(0, idx), value: p.slice(idx + 1).slice(0, 300) });
        }
      }
    } catch (e) {}
    return JSON.stringify(out);
  }

  function inspectPerf() {
    try {
      const nav = performance.getEntriesByType ? performance.getEntriesByType("navigation")[0] : null;
      const ttfb = nav ? Math.round(nav.responseStart - nav.requestStart) : 0;
      const domReady = nav ? Math.round(nav.domContentLoadedEventEnd - nav.startTime) : 0;
      const load = nav ? Math.round(nav.loadEventEnd - nav.startTime) : 0;
      const res = performance.getEntriesByType ? performance.getEntriesByType("resource").length : 0;
      return JSON.stringify({
        ttfbMs: Math.max(0, ttfb),
        domReadyMs: Math.max(0, domReady),
        loadMs: Math.max(0, load),
        domNodes: document.getElementsByTagName("*").length,
        scriptsCount: document.scripts.length,
        imagesCount: document.images.length,
        stylesheetsCount: document.styleSheets.length,
        transferNote: res + " resources loaded"
      });
    } catch (e) {
      return JSON.stringify({ ttfbMs: 0, domReadyMs: 0, loadMs: 0, domNodes: 0, scriptsCount: 0, imagesCount: 0, stylesheetsCount: 0, transferNote: "" });
    }
  }

  function clearPageCookies() {
    try {
      const raw = document.cookie;
      if (!raw) return;
      const parts = raw.split(";");
      const host = location.hostname;
      for (let i = 0; i < parts.length; i++) {
        const eq = parts[i].indexOf("=");
        const name = (eq > -1 ? parts[i].slice(0, eq) : parts[i]).trim();
        if (!name) continue;
        document.cookie = name + "=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/";
        document.cookie = name + "=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/;domain=" + host;
        document.cookie = name + "=;expires=Thu, 01 Jan 1970 00:00:00 GMT;path=/;domain=." + host;
      }
    } catch (e) {}
  }

  connectPort();
})();
