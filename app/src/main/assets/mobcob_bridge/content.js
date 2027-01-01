(function () {
  if (window.__mobcobBridgeLoaded) return;
  window.__mobcobBridgeLoaded = true;

  let port = null;
  let shieldApplied = false;

  function connect() {
    try {
      port = browser.runtime.connectNative("mobcob");
      port.onMessage.addListener(handleMessage);
      port.onDisconnect.addListener(() => {
        port = null;
      });
      port.postMessage({ type: "ready", url: location.href });
    } catch (e) {
      port = null;
    }
  }

  function send(msg) {
    try {
      if (port) port.postMessage(msg);
    } catch (e) {
      // Ignore closed ports during navigation teardown.
    }
  }

  function runInPageContext(code) {
    try {
      if (window.wrappedJSObject && typeof window.wrappedJSObject.eval === "function") {
        return window.wrappedJSObject.eval(code);
      }
    } catch (e) {
      // Fallback below if CSP or compartment blocks wrappedJSObject eval.
    }
    return (0, eval)(code);
  }

  function serializeResult(res) {
    if (res === undefined) return "undefined";
    if (res === null) return "null";
    if (typeof res === "string") return res;
    if (typeof res === "number" || typeof res === "boolean") return String(res);
    try {
      return JSON.stringify(res);
    } catch (e) {
      return String(res);
    }
  }

  function applyShield(cfg) {
    if (!cfg || shieldApplied) return;
    shieldApplied = true;
    const parts = [];
    if (cfg.isSandboxed) {
      parts.push(`
        try {
          if (navigator.geolocation) {
            navigator.geolocation.getCurrentPosition = function(_, err){ if (err) err({code:1,message:'Blocked by Sandbox'}); };
            navigator.geolocation.watchPosition = function(_, err){ if (err) err({code:1,message:'Blocked by Sandbox'}); return 0; };
          }
          if (navigator.clipboard) {
            navigator.clipboard.readText = function(){ return Promise.reject(new DOMException('Blocked by Sandbox','NotAllowedError')); };
          }
        } catch(e){}
      `);
    }
    if (cfg.blockCookies) {
      parts.push(`
        try {
          Object.defineProperty(document, 'cookie', {
            get: function(){ return ''; },
            set: function(){ return ''; },
            configurable: true
          });
        } catch(e){}
      `);
    }
    if (cfg.farblingEnabled && !cfg.isSandboxed) {
      const seed = Number(cfg.seed || 7);
      parts.push(`
        try {
          var seed = ${seed};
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
      `);
    }
    if (cfg.blockHardwareApis) {
      parts.push(`
        try {
          Object.defineProperty(navigator, 'deviceMemory', { get: function(){ return 4; }, configurable: true });
          Object.defineProperty(navigator, 'hardwareConcurrency', { get: function(){ return 4; }, configurable: true });
          if (navigator.getBattery) navigator.getBattery = function(){ return Promise.reject(new DOMException('Blocked by Privacy Shield','NotAllowedError')); };
          if (navigator.getGamepads) navigator.getGamepads = function(){ return []; };
        } catch(e){}
      `);
    }
    if (cfg.blockWifiConnectionApi && cfg.isSandboxed) {
      parts.push(`
        try {
          Object.defineProperty(navigator, 'connection', { get: function(){ return undefined; }, configurable: true });
          Object.defineProperty(navigator, 'mozConnection', { get: function(){ return undefined; }, configurable: true });
        } catch(e){}
      `);
    }
    if (cfg.webrtcPrivacyMode && !cfg.isSandboxed) {
      parts.push(`
        try {
          var OrigPC = window.RTCPeerConnection;
          if (OrigPC && !OrigPC.__mobcobWrapped) {
            var Wrapped = function(c, o){
              var sc = c ? Object.assign({}, c) : {};
              if (!sc.iceTransportPolicy) sc.iceTransportPolicy = 'relay';
              return new OrigPC(sc, o);
            };
            Wrapped.prototype = OrigPC.prototype;
            if (Object.setPrototypeOf) Object.setPrototypeOf(Wrapped, OrigPC);
            Wrapped.__mobcobWrapped = true;
            window.RTCPeerConnection = Wrapped;
          }
        } catch(e){}
      `);
    }
    if (cfg.letterboxingEnabled) {
      parts.push(`
        try {
          document.addEventListener('DOMContentLoaded', function(){
            if (document.getElementById('__mobcob_lb')) return;
            var st = document.createElement('style');
            st.id = '__mobcob_lb';
            st.textContent = 'html { background: #1e293b !important; } body { margin: 0 auto !important; max-width: 100vw !important; padding-left: 8px !important; padding-right: 8px !important; box-sizing: border-box !important; }';
            (document.head || document.documentElement).appendChild(st);
          }, { once: true });
        } catch(e){}
      `);
    }
    if (parts.length > 0) {
      try {
        runInPageContext("(function(){\n" + parts.join("\n") + "\n})();");
      } catch (e) {
        // Ignore pages that disallow compartment eval.
      }
    }
  }

  function handleMessage(msg) {
    if (!msg || typeof msg !== "object") return;
    if (msg.type === "shield") {
      applyShield(msg);
      return;
    }
    if (msg.type === "eval") {
      const id = msg.id;
      const code = String(msg.code || "");
      let out = "";
      try {
        const res = runInPageContext(code);
        out = serializeResult(res);
      } catch (err) {
        out = "Error: " + (err && err.message ? err.message : String(err));
      }
      send({ type: "evalResult", id: id, result: out });
      return;
    }
    if (msg.type === "blobFetch") {
      const blobUrl = String(msg.blobUrl || "");
      const fileName = String(msg.fileName || "download");
      const mimeType = String(msg.mimeType || "application/octet-stream");
      fetch(blobUrl)
        .then((r) => r.blob())
        .then((b) => {
          const reader = new FileReader();
          reader.onloadend = () => {
            send({
              type: "blobData",
              dataUrl: String(reader.result || ""),
              fileName: fileName,
              mimeType: b.type || mimeType
            });
          };
          reader.readAsDataURL(b);
        })
        .catch(() => {
          send({ type: "blobData", dataUrl: "", fileName: fileName, mimeType: mimeType });
        });
      return;
    }
    if (msg.type === "selectionText") {
      const id = msg.id;
      let text = "";
      try {
        text = String(window.getSelection ? window.getSelection().toString() : "").trim();
      } catch (e) {
        text = "";
      }
      send({ type: "evalResult", id: id, result: text });
    }
  }

  // Forward uncaught runtime errors to DevTools Console safely (no native global wrapping).
  window.addEventListener("error", (ev) => {
    try {
      send({
        type: "console",
        level: "ERROR",
        message: String(ev.message || "Script error"),
        source: String(ev.filename || location.href),
        line: Number(ev.lineno || 0)
      });
    } catch (e) {}
  });
  window.addEventListener("unhandledrejection", (ev) => {
    try {
      const r = ev.reason;
      send({
        type: "console",
        level: "ERROR",
        message: "Unhandled rejection: " + String(r && r.message ? r.message : r),
        source: location.href,
        line: 0
      });
    } catch (e) {}
  });

  // Notify Kotlin when PythonLab or other internal events emit via custom event.
  window.addEventListener("mobcob-py-event", (ev) => {
    try {
      const d = ev.detail || {};
      send({ type: "pyEvent", eventType: String(d.type || ""), payload: String(d.payload || "") });
    } catch (e) {}
  });

  connect();
})();
