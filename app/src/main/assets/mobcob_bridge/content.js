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
      return;
    }
    if (msg.type === "desktopInput") {
      try {
        const action = String(msg.action || "");
        const vw = Math.max(window.innerWidth || 1, 1);
        const vh = Math.max(window.innerHeight || 1, 1);
        const nx = Math.min(Math.max(Number(msg.x || 0.5), 0), 1);
        const ny = Math.min(Math.max(Number(msg.y || 0.5), 0), 1);
        const cx = Math.round(nx * vw);
        const cy = Math.round(ny * vh);
        const target = document.elementFromPoint(cx, cy) || document.activeElement || document.body || document.documentElement;
        if (action === "move") {
          target.dispatchEvent(new PointerEvent("pointermove", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mousemove", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, view: window }));
        } else if (action === "click") {
          const btn = Number(msg.button || 0);
          target.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, view: window }));
          target.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, view: window }));
          if (btn === 2) {
            target.dispatchEvent(new MouseEvent("contextmenu", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 2, view: window }));
          } else {
            if (typeof target.focus === "function") target.focus();
            target.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 0, view: window }));
          }
        } else if (action === "scroll") {
          const dy = Number(msg.dy || 0);
          const dx = Number(msg.dx || 0);
          target.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, deltaX: dx, deltaY: dy }));
          if (Math.abs(dy) > 0 || Math.abs(dx) > 0) {
            window.scrollBy({ left: dx, top: dy, behavior: "auto" });
          }
        } else if (action === "key") {
          const key = String(msg.key || "");
          const code = String(msg.code || key);
          const keyCode = Number(msg.keyCode || 0);
          const ctrlKey = !!msg.ctrl;
          const altKey = !!msg.alt;
          const shiftKey = !!msg.shift;
          const metaKey = !!msg.meta;
          const el = document.activeElement || target || document.body || document.documentElement;
          const init = {
            key: key,
            code: code,
            keyCode: keyCode,
            which: keyCode,
            ctrlKey: ctrlKey,
            altKey: altKey,
            shiftKey: shiftKey,
            metaKey: metaKey,
            bubbles: true,
            cancelable: true
          };
          el.dispatchEvent(new KeyboardEvent("keydown", init));
          if (key.length === 1 && !ctrlKey && !altKey && !metaKey) {
            el.dispatchEvent(new KeyboardEvent("keypress", init));
            const tag = (el.tagName || "").toLowerCase();
            if ((tag === "input" || tag === "textarea") && !el.readOnly && !el.disabled) {
              const s = el.selectionStart != null ? el.selectionStart : el.value.length;
              const e = el.selectionEnd != null ? el.selectionEnd : el.value.length;
              el.value = el.value.slice(0, s) + key + el.value.slice(e);
              el.selectionStart = el.selectionEnd = s + key.length;
              el.dispatchEvent(new Event("input", { bubbles: true }));
            } else if (el.isContentEditable) {
              try { document.execCommand("insertText", false, key); } catch (ex) {}
            }
          } else if (key === "Backspace") {
            const tag = (el.tagName || "").toLowerCase();
            if ((tag === "input" || tag === "textarea") && !el.readOnly && !el.disabled) {
              const s = el.selectionStart != null ? el.selectionStart : el.value.length;
              const e = el.selectionEnd != null ? el.selectionEnd : el.value.length;
              if (s !== e) {
                el.value = el.value.slice(0, s) + el.value.slice(e);
                el.selectionStart = el.selectionEnd = s;
              } else if (s > 0) {
                el.value = el.value.slice(0, s - 1) + el.value.slice(e);
                el.selectionStart = el.selectionEnd = s - 1;
              }
              el.dispatchEvent(new Event("input", { bubbles: true }));
            }
          } else if (key === "Enter" && (el.tagName || "").toLowerCase() === "input" && el.form) {
            try { el.form.requestSubmit ? el.form.requestSubmit() : el.form.submit(); } catch (ex) {}
          }
          el.dispatchEvent(new KeyboardEvent("keyup", init));
        }
      } catch (e) {}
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
