(function () {
  if (window.__mobcobBridgeLoaded) return;
  window.__mobcobBridgeLoaded = true;

  const isTopFrame = (function () {
    try {
      return window === window.top;
    } catch (e) {
      return false;
    }
  })();

  let port = null;
  let policyApplied = false;
  let activeMouseButtons = 0;
  let lastCursorX = -1;
  let lastCursorY = -1;
  const heldKeys = new Map(); // code -> { key, code, keyCode, repeatTimer }

  function connect() {
    try {
      port = browser.runtime.connectNative("mobcob");
      port.onMessage.addListener(handleMessage);
      port.onDisconnect.addListener(() => {
        port = null;
        releaseAllInputs();
      });
      port.postMessage({ type: "ready", isTopFrame: isTopFrame, url: location.href });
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

  // W3C Standards & 3-Tier Privacy Policy:
  // 1) Normal & Pure Gecko modes: ZERO monkey-patches on W3C WebIDL prototypes!
  //    (If the user chose Approximate Location in Normal mode, we only coarsen coords.)
  // 2) Private mode: Native GeckoView fingerprintingProtection.pbmode + coarse geolocation rounding
  //    so websites NEVER receive exact GPS coordinates even if OS returned fine precision.
  // 3) Sandbox mode: Full deterministic-random Persona isolation (city/GPS, timezone,
  //    screen pixels, DPR, CPU cores, RAM, platform, WebGL renderer, Canvas/Audio noise,
  //    clipboard/media/battery/gamepad/connection blocking, and WebRTC relay-only).
  function applyShield(cfg) {
    if (!cfg || policyApplied || cfg.compatMode) {
      policyApplied = true;
      return;
    }
    policyApplied = true;

    if (cfg.isSandboxed && cfg.persona) {
      const pJson = JSON.stringify(cfg.persona);
      const sandboxCode = `
        (function(p){
          try {
            if (window.__mobcobSandboxApplied) return;
            window.__mobcobSandboxApplied = true;
            var seed = Number(p.noiseSeed || 17);

            // 1. Fake Geolocation (random city persona, never touches real GPS)
            var fakeCoords = function(){
              return {
                latitude: p.latitude,
                longitude: p.longitude,
                altitude: null,
                accuracy: p.accuracyMeters || 25000,
                altitudeAccuracy: null,
                heading: null,
                speed: null
              };
            };
            var fakePos = function(){ return { coords: fakeCoords(), timestamp: Date.now() }; };
            if (navigator.geolocation) {
              Object.defineProperty(navigator.geolocation, 'getCurrentPosition', {
                value: function(ok){ if (typeof ok === 'function') setTimeout(function(){ ok(fakePos()); }, 15); },
                configurable: true
              });
              Object.defineProperty(navigator.geolocation, 'watchPosition', {
                value: function(ok){ if (typeof ok === 'function') setTimeout(function(){ ok(fakePos()); }, 15); return 1; },
                configurable: true
              });
              Object.defineProperty(navigator.geolocation, 'clearWatch', {
                value: function(){},
                configurable: true
              });
            }

            // 2. Standardized Fake Screen Metrics & DPR (hides real device pixels)
            var defScreen = function(prop, val){
              try { Object.defineProperty(Screen.prototype, prop, { get: function(){ return val; }, configurable: true }); } catch(e){}
            };
            defScreen('width', p.screenWidth);
            defScreen('height', p.screenHeight);
            defScreen('availWidth', p.screenWidth);
            defScreen('availHeight', Math.max(100, p.screenHeight - 40));
            defScreen('colorDepth', 24);
            defScreen('pixelDepth', 24);
            try { Object.defineProperty(window, 'devicePixelRatio', { get: function(){ return p.dpr || 1; }, configurable: true }); } catch(e){}

            // 3. Hardware & Navigator Persona
            var defNav = function(prop, val){
              try { Object.defineProperty(Navigator.prototype, prop, { get: function(){ return val; }, configurable: true }); } catch(e){}
            };
            defNav('hardwareConcurrency', p.cores);
            defNav('deviceMemory', p.memoryGb);
            defNav('platform', p.platform);
            defNav('language', p.language);
            defNav('languages', [p.language, 'en']);
            defNav('vendor', '');
            defNav('connection', undefined);
            defNav('mozConnection', undefined);
            if (navigator.getBattery) {
              navigator.getBattery = function(){ return Promise.reject(new DOMException('Blocked by Sandbox', 'NotAllowedError')); };
            }
            if (navigator.getGamepads) {
              navigator.getGamepads = function(){ return []; };
            }
            if (navigator.clipboard && navigator.clipboard.readText) {
              navigator.clipboard.readText = function(){ return Promise.reject(new DOMException('Blocked by Sandbox', 'NotAllowedError')); };
            }
            if (navigator.mediaDevices) {
              navigator.mediaDevices.getUserMedia = function(){ return Promise.reject(new DOMException('Blocked by Sandbox', 'NotAllowedError')); };
              navigator.mediaDevices.enumerateDevices = function(){ return Promise.resolve([]); };
            }

            // 4. Timezone matching random persona city
            var origDTF = Intl.DateTimeFormat;
            if (origDTF) {
              var PatchedDTF = function(loc, opts){
                var safeOpts = opts ? Object.assign({}, opts) : {};
                if (!safeOpts.timeZone) safeOpts.timeZone = p.timezone;
                return new origDTF(loc, safeOpts);
              };
              PatchedDTF.prototype = origDTF.prototype;
              PatchedDTF.supportedLocalesOf = origDTF.supportedLocalesOf;
              Intl.DateTimeFormat = PatchedDTF;
            }
            Date.prototype.getTimezoneOffset = function(){ return p.tzOffsetMinutes; };

            // 5. WebGL generic vendor/renderer strings
            var patchGL = function(proto){
              if (!proto || !proto.getParameter) return;
              var orig = proto.getParameter;
              proto.getParameter = function(param){
                if (param === 37445) return 'Mozilla';
                if (param === 37446) return 'Generic GPU (Sandbox)';
                return orig.call(this, param);
              };
            };
            if (typeof WebGLRenderingContext !== 'undefined') patchGL(WebGLRenderingContext.prototype);
            if (typeof WebGL2RenderingContext !== 'undefined') patchGL(WebGL2RenderingContext.prototype);

            // 6. Per-session Canvas2D & WebAudio deterministic noise
            if (typeof CanvasRenderingContext2D !== 'undefined') {
              var origGD = CanvasRenderingContext2D.prototype.getImageData;
              CanvasRenderingContext2D.prototype.getImageData = function(x, y, w, h){
                var img = origGD.call(this, x, y, w, h);
                var d = img.data;
                if (d.length >= 16) {
                  d[0] = (d[0] ^ (seed & 1)) & 255;
                  d[4] = (d[4] ^ ((seed >> 1) & 1)) & 255;
                  d[8] = (d[8] ^ ((seed >> 2) & 1)) & 255;
                }
                return img;
              };
            }
            if (typeof HTMLCanvasElement !== 'undefined') {
              var origTD = HTMLCanvasElement.prototype.toDataURL;
              HTMLCanvasElement.prototype.toDataURL = function(){
                try {
                  var ctx = this.getContext('2d');
                  if (ctx && this.width > 0 && this.height > 0) {
                    var px = origGD.call(ctx, 0, 0, 1, 1);
                    px.data[0] = (px.data[0] ^ (seed & 1)) & 255;
                    ctx.putImageData(px, 0, 0);
                  }
                } catch(e){}
                return origTD.apply(this, arguments);
              };
            }
            if (typeof AudioBuffer !== 'undefined') {
              var origCh = AudioBuffer.prototype.getChannelData;
              AudioBuffer.prototype.getChannelData = function(ch){
                var arr = origCh.call(this, ch);
                if (arr.length > 8 && !arr.__mobcobSb) {
                  arr[0] = arr[0] + (seed * 1e-7);
                  Object.defineProperty(arr, '__mobcobSb', { value: true });
                }
                return arr;
              };
            }

            // 7. WebRTC relay-only inside sandbox (no local LAN IP leak)
            if (typeof RTCPeerConnection === 'function') {
              var OrigPC = RTCPeerConnection;
              var SbPC = function(c, o){
                var sc = c ? Object.assign({}, c) : {};
                sc.iceTransportPolicy = 'relay';
                return new OrigPC(sc, o);
              };
              SbPC.prototype = OrigPC.prototype;
              try { Object.setPrototypeOf(SbPC, OrigPC); } catch(e){}
              window.RTCPeerConnection = SbPC;
            }
          } catch(e){}
        })(${pJson});
      `;
      try {
        runInPageContext(sandboxCode);
      } catch (e) {}
      return;
    }

    // Approximate geolocation rounding ONLY in Private mode or when user chose Approximate location.
    if (cfg.isPrivate || cfg.locationPrecision === "approximate") {
      const grid = cfg.isPrivate ? 10 : 20; // ~11 km in Private, ~5 km in Normal Approximate
      const minAcc = cfg.isPrivate ? 10000 : 2500;
      const geoCode = `
        (function(){
          try {
            if (!navigator.geolocation || navigator.geolocation.__mobcobCoarsened) return;
            var grid = ${grid};
            var minAcc = ${minAcc};
            var coarsen = function(pos){
              if (!pos || !pos.coords) return pos;
              var c = pos.coords;
              return {
                timestamp: pos.timestamp || Date.now(),
                coords: {
                  latitude: Math.round(c.latitude * grid) / grid,
                  longitude: Math.round(c.longitude * grid) / grid,
                  accuracy: Math.max(c.accuracy || minAcc, minAcc),
                  altitude: null,
                  altitudeAccuracy: null,
                  heading: null,
                  speed: null
                }
              };
            };
            var origGet = navigator.geolocation.getCurrentPosition.bind(navigator.geolocation);
            var origWatch = navigator.geolocation.watchPosition.bind(navigator.geolocation);
            navigator.geolocation.getCurrentPosition = function(ok, err, opts){
              var safeOpts = opts ? Object.assign({}, opts, { enableHighAccuracy: false }) : { enableHighAccuracy: false };
              return origGet(function(p){ if (ok) ok(coarsen(p)); }, err, safeOpts);
            };
            navigator.geolocation.watchPosition = function(ok, err, opts){
              var safeOpts = opts ? Object.assign({}, opts, { enableHighAccuracy: false }) : { enableHighAccuracy: false };
              return origWatch(function(p){ if (ok) ok(coarsen(p)); }, err, safeOpts);
            };
            Object.defineProperty(navigator.geolocation, '__mobcobCoarsened', { value: true });
          } catch(e){}
        })();
      `;
      try {
        runInPageContext(geoCode);
      } catch (e) {}
    }

    // Opt-in real Chromium draft & missing-API bridges (Normal mode only; never Sandbox or Pure Gecko Mode).
    // Cookie Store & File System Access use real document.cookie / <input type=file> / Blob download.
    // Battery & Network Info use real Android BatteryManager / ConnectivityManager telemetry (never Private mode).
    if (!cfg.isSandboxed && !cfg.compatMode && cfg.enableChromiumDraftApis) {
      const bridgePayload = JSON.stringify({
        isPrivate: !!cfg.isPrivate,
        realBattery: cfg.realBattery || null,
        realNetwork: cfg.realNetwork || null
      });
      const draftCode = `
        (function(bp){
          try {
            if (window.__mobcobDraftsApplied) return;
            window.__mobcobDraftsApplied = true;

            // 1. W3C Cookie Store API (real async wrapper over document.cookie)
            if (!('cookieStore' in window) && typeof EventTarget === 'function') {
              var parseAllCookies = function(){
                var raw = '';
                try { raw = document.cookie || ''; } catch(e) { raw = ''; }
                if (!raw.trim()) return [];
                return raw.split(';').map(function(pair){
                  var idx = pair.indexOf('=');
                  if (idx < 0) return { name: pair.trim(), value: '' };
                  return { name: pair.slice(0, idx).trim(), value: decodeURIComponent(pair.slice(idx + 1).trim()) };
                }).filter(function(c){ return c.name.length > 0; });
              };
              var cs = new EventTarget();
              cs.onchange = null;
              cs.__mobcobBridge = true;
              var emitChange = function(changed, deleted){
                try {
                  var ev = new Event('change');
                  ev.changed = changed || [];
                  ev.deleted = deleted || [];
                  cs.dispatchEvent(ev);
                  if (typeof cs.onchange === 'function') cs.onchange(ev);
                } catch(e){}
              };
              cs.get = function(arg){
                var name = typeof arg === 'string' ? arg : (arg && arg.name);
                var list = parseAllCookies();
                for (var i = 0; i < list.length; i++) {
                  if (list[i].name === name) return Promise.resolve(list[i]);
                }
                return Promise.resolve(null);
              };
              cs.getAll = function(arg){
                var name = typeof arg === 'string' ? arg : (arg && arg.name);
                var list = parseAllCookies();
                if (!name) return Promise.resolve(list);
                return Promise.resolve(list.filter(function(c){ return c.name === name; }));
              };
              cs.set = function(nameOrOpts, valueArg){
                try {
                  var opts = typeof nameOrOpts === 'string' ? { name: nameOrOpts, value: valueArg } : (nameOrOpts || {});
                  if (!opts.name) return Promise.reject(new TypeError('Cookie name is required'));
                  var str = encodeURIComponent(opts.name) + '=' + encodeURIComponent(opts.value != null ? String(opts.value) : '');
                  if (opts.path) str += '; path=' + opts.path; else str += '; path=/';
                  if (opts.domain) str += '; domain=' + opts.domain;
                  if (opts.expires != null) str += '; expires=' + new Date(opts.expires).toUTCString();
                  if (opts.sameSite) str += '; samesite=' + opts.sameSite;
                  if (opts.partitioned) str += '; partitioned';
                  if (location.protocol === 'https:') str += '; secure';
                  document.cookie = str;
                  emitChange([{ name: opts.name, value: String(opts.value != null ? opts.value : '') }], []);
                  return Promise.resolve();
                } catch(e) { return Promise.reject(e); }
              };
              cs.delete = function(arg){
                try {
                  var opts = typeof arg === 'string' ? { name: arg } : (arg || {});
                  if (!opts.name) return Promise.reject(new TypeError('Cookie name is required'));
                  var str = encodeURIComponent(opts.name) + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=' + (opts.path || '/');
                  if (opts.domain) str += '; domain=' + opts.domain;
                  document.cookie = str;
                  emitChange([], [{ name: opts.name }]);
                  return Promise.resolve();
                } catch(e) { return Promise.reject(e); }
              };
              Object.defineProperty(window, 'cookieStore', { value: cs, configurable: true, enumerable: true });
            }

            // 2. File System Access API (real Android file picker & real Download Manager)
            var makeFileHandle = function(file){
              var current = file;
              return {
                kind: 'file',
                name: file ? file.name : 'untitled',
                __mobcobBridge: true,
                getFile: function(){ return Promise.resolve(current); },
                isSameEntry: function(other){ return Promise.resolve(other === this); },
                queryPermission: function(){ return Promise.resolve('granted'); },
                requestPermission: function(){ return Promise.resolve('granted'); },
                createWritable: function(){
                  var chunks = [];
                  var suggested = current ? current.name : 'download.bin';
                  return Promise.resolve({
                    write: function(data){
                      if (data && typeof data === 'object' && 'type' in data) {
                        if (data.type === 'write' && data.data != null) chunks.push(data.data);
                      } else if (data != null) {
                        chunks.push(data);
                      }
                      return Promise.resolve();
                    },
                    seek: function(){ return Promise.resolve(); },
                    truncate: function(size){ if (size === 0) chunks = []; return Promise.resolve(); },
                    close: function(){
                      var blob = new Blob(chunks, { type: (current && current.type) || 'application/octet-stream' });
                      current = new File([blob], suggested, { type: blob.type });
                      var url = URL.createObjectURL(blob);
                      var a = document.createElement('a');
                      a.href = url;
                      a.download = suggested;
                      a.style.display = 'none';
                      (document.body || document.documentElement).appendChild(a);
                      a.click();
                      setTimeout(function(){ a.remove(); URL.revokeObjectURL(url); }, 1500);
                      return Promise.resolve();
                    }
                  });
                }
              };
            };
            var acceptFromOpts = function(opts){
              if (!opts || !Array.isArray(opts.types)) return '';
              var parts = [];
              for (var i = 0; i < opts.types.length; i++) {
                var acc = opts.types[i] && opts.types[i].accept;
                if (!acc) continue;
                Object.keys(acc).forEach(function(mime){
                  parts.push(mime);
                  if (Array.isArray(acc[mime])) parts = parts.concat(acc[mime]);
                });
              }
              return parts.join(',');
            };
            if (typeof window.showOpenFilePicker !== 'function') {
              var openPicker = function(opts){
                return new Promise(function(resolve, reject){
                  var input = document.createElement('input');
                  input.type = 'file';
                  input.multiple = !!(opts && opts.multiple);
                  var acc = acceptFromOpts(opts);
                  if (acc) input.accept = acc;
                  input.style.display = 'none';
                  var done = false;
                  input.addEventListener('change', function(){
                    if (done) return;
                    done = true;
                    var files = Array.prototype.slice.call(input.files || []);
                    input.remove();
                    if (!files.length) reject(new DOMException('No file selected', 'AbortError'));
                    else resolve(files.map(makeFileHandle));
                  });
                  input.addEventListener('cancel', function(){
                    if (done) return;
                    done = true;
                    input.remove();
                    reject(new DOMException('User aborted', 'AbortError'));
                  });
                  (document.body || document.documentElement).appendChild(input);
                  input.click();
                });
              };
              openPicker.__mobcobBridge = true;
              window.showOpenFilePicker = openPicker;
            }
            if (typeof window.showSaveFilePicker !== 'function') {
              var savePicker = function(opts){
                var name = (opts && opts.suggestedName) ? String(opts.suggestedName) : 'download.txt';
                var placeholder = new File([], name, { type: 'application/octet-stream' });
                return Promise.resolve(makeFileHandle(placeholder));
              };
              savePicker.__mobcobBridge = true;
              window.showSaveFilePicker = savePicker;
            }
            if (typeof window.showDirectoryPicker !== 'function') {
              var dirPicker = function(){
                return new Promise(function(resolve, reject){
                  var input = document.createElement('input');
                  input.type = 'file';
                  input.webkitdirectory = true;
                  input.multiple = true;
                  input.style.display = 'none';
                  var done = false;
                  input.addEventListener('change', function(){
                    if (done) return;
                    done = true;
                    var files = Array.prototype.slice.call(input.files || []);
                    input.remove();
                    if (!files.length) {
                      reject(new DOMException('No folder selected', 'AbortError'));
                      return;
                    }
                    var firstPath = files[0].webkitRelativePath || 'folder';
                    var dirName = firstPath.split('/')[0] || 'folder';
                    var entries = files.map(makeFileHandle);
                    resolve({
                      kind: 'directory',
                      name: dirName,
                      __mobcobBridge: true,
                      isSameEntry: function(other){ return Promise.resolve(other === this); },
                      queryPermission: function(){ return Promise.resolve('granted'); },
                      requestPermission: function(){ return Promise.resolve('granted'); },
                      values: function(){
                        var i = 0;
                        return {
                          next: function(){
                            if (i < entries.length) return Promise.resolve({ done: false, value: entries[i++] });
                            return Promise.resolve({ done: true, value: undefined });
                          },
                          [Symbol.asyncIterator]: function(){ return this; }
                        };
                      },
                      entries: function(){
                        var i = 0;
                        return {
                          next: function(){
                            if (i < entries.length) {
                              var h = entries[i++];
                              return Promise.resolve({ done: false, value: [h.name, h] });
                            }
                            return Promise.resolve({ done: true, value: undefined });
                          },
                          [Symbol.asyncIterator]: function(){ return this; }
                        };
                      }
                    });
                  });
                  input.addEventListener('cancel', function(){
                    if (done) return;
                    done = true;
                    input.remove();
                    reject(new DOMException('User aborted', 'AbortError'));
                  });
                  (document.body || document.documentElement).appendChild(input);
                  input.click();
                });
              };
              dirPicker.__mobcobBridge = true;
              window.showDirectoryPicker = dirPicker;
            }

            // 3. navigator.canShare() check helper matching navigator.share()
            if (typeof navigator.share === 'function' && typeof navigator.canShare !== 'function') {
              navigator.canShare = function(data){
                if (!data || typeof data !== 'object') return false;
                return Boolean(data.title || data.text || data.url);
              };
            }

            // 4. Real Android Battery Status API (Normal mode only; NEVER exposed in Private or Sandbox)
            if (!bp.isPrivate && bp.realBattery && typeof navigator.getBattery !== 'function' && typeof EventTarget === 'function') {
              var b = bp.realBattery;
              var battObj = new EventTarget();
              battObj.__mobcobBridge = true;
              battObj.charging = !!b.charging;
              battObj.level = Number(b.level != null ? b.level : 1);
              battObj.chargingTime = b.chargingTime >= 0 ? Number(b.chargingTime) : Infinity;
              battObj.dischargingTime = b.dischargingTime >= 0 ? Number(b.dischargingTime) : Infinity;
              battObj.onchargingchange = null;
              battObj.onchargingtimechange = null;
              battObj.ondischargingtimechange = null;
              battObj.onlevelchange = null;
              var getBatt = function(){ return Promise.resolve(battObj); };
              getBatt.__mobcobBridge = true;
              Object.defineProperty(Navigator.prototype, 'getBattery', { value: getBatt, configurable: true });
            }

            // 5. Real Android Network Information API (Normal mode only; NEVER exposed in Private or Sandbox)
            if (!bp.isPrivate && bp.realNetwork && !('connection' in navigator) && typeof EventTarget === 'function') {
              var n = bp.realNetwork;
              var connObj = new EventTarget();
              connObj.__mobcobBridge = true;
              connObj.type = String(n.type || 'unknown');
              connObj.effectiveType = String(n.effectiveType || '4g');
              connObj.downlink = Number(n.downlink || 0);
              connObj.rtt = Number(n.rtt || 0);
              connObj.saveData = !!n.saveData;
              connObj.onchange = null;
              Object.defineProperty(Navigator.prototype, 'connection', { get: function(){ return connObj; }, configurable: true });
            }
          } catch(e){}
        })(${bridgePayload});
      `;
      try {
        runInPageContext(draftCode);
      } catch (e) {}
    }
  }

  function makeKeyInit(msg, repeat) {
    return {
      key: String(msg.key || ""),
      code: String(msg.code || msg.key || ""),
      keyCode: Number(msg.keyCode || 0),
      which: Number(msg.keyCode || 0),
      ctrlKey: !!msg.ctrl,
      altKey: !!msg.alt,
      shiftKey: !!msg.shift,
      metaKey: !!msg.meta,
      repeat: !!repeat,
      bubbles: true,
      cancelable: true
    };
  }

  function insertTextIntoEditable(el, text) {
    const tag = (el.tagName || "").toLowerCase();
    if ((tag === "input" || tag === "textarea") && !el.readOnly && !el.disabled) {
      const s = el.selectionStart != null ? el.selectionStart : el.value.length;
      const e = el.selectionEnd != null ? el.selectionEnd : el.value.length;
      const next = el.value.slice(0, s) + text + el.value.slice(e);
      const proto = tag === "input" ? window.HTMLInputElement.prototype : window.HTMLTextAreaElement.prototype;
      const desc = Object.getOwnPropertyDescriptor(proto, "value");
      if (desc && desc.set) {
        desc.set.call(el, next);
      } else {
        el.value = next;
      }
      try { el.selectionStart = el.selectionEnd = s + text.length; } catch (ex) {}
      el.dispatchEvent(new InputEvent("input", { bubbles: true, data: text, inputType: "insertText" }));
      return true;
    }
    if (el.isContentEditable) {
      try { document.execCommand("insertText", false, text); } catch (ex) {}
      return true;
    }
    return false;
  }

  function deleteBackInEditable(el) {
    const tag = (el.tagName || "").toLowerCase();
    if ((tag === "input" || tag === "textarea") && !el.readOnly && !el.disabled) {
      const s = el.selectionStart != null ? el.selectionStart : el.value.length;
      const e = el.selectionEnd != null ? el.selectionEnd : el.value.length;
      const next = s !== e
        ? el.value.slice(0, s) + el.value.slice(e)
        : (s > 0 ? el.value.slice(0, s - 1) + el.value.slice(e) : el.value);
      const proto = tag === "input" ? window.HTMLInputElement.prototype : window.HTMLTextAreaElement.prototype;
      const desc = Object.getOwnPropertyDescriptor(proto, "value");
      if (desc && desc.set) desc.set.call(el, next); else el.value = next;
      const pos = s !== e ? s : Math.max(0, s - 1);
      try { el.selectionStart = el.selectionEnd = pos; } catch (ex) {}
      el.dispatchEvent(new InputEvent("input", { bubbles: true, inputType: "deleteContentBackward" }));
    } else if (el.isContentEditable) {
      try { document.execCommand("delete", false, null); } catch (ex) {}
    }
  }

  function dispatchKeyEvent(type, msg, repeat) {
    const active = document.activeElement;
    const canvas = document.querySelector("canvas");
    const el = (active && active !== document.body && active !== document.documentElement)
      ? active
      : (canvas || document.body || document.documentElement);
    const ev = new KeyboardEvent(type, makeKeyInit(msg, repeat));
    if (el) el.dispatchEvent(ev);
    if (el !== document && el !== window) {
      try { document.dispatchEvent(new KeyboardEvent(type, makeKeyInit(msg, repeat))); } catch (e) {}
      try { window.dispatchEvent(new KeyboardEvent(type, makeKeyInit(msg, repeat))); } catch (e) {}
    }
    return el;
  }

  function releaseAllInputs() {
    heldKeys.forEach((info) => {
      if (info.repeatTimer) clearInterval(info.repeatTimer);
      try { dispatchKeyEvent("keyup", info, false); } catch (e) {}
    });
    heldKeys.clear();
    activeMouseButtons = 0;
  }

  function handleMessage(msg) {
    if (!msg || typeof msg !== "object") return;
    if (msg.type === "shield") {
      applyShield(msg);
      return;
    }
    if (msg.type === "eval") {
      if (!isTopFrame) return;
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
      if (!isTopFrame) return;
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
      if (!isTopFrame) return;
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
        if (action === "releaseAll") {
          releaseAllInputs();
          return;
        }
        const vw = Math.max(window.innerWidth || 1, 1);
        const vh = Math.max(window.innerHeight || 1, 1);
        const nx = Math.min(Math.max(Number(msg.x || 0.5), 0), 1);
        const ny = Math.min(Math.max(Number(msg.y || 0.5), 0), 1);
        const cx = Math.round(nx * vw);
        const cy = Math.round(ny * vh);
        const mvX = lastCursorX >= 0 ? cx - lastCursorX : 0;
        const mvY = lastCursorY >= 0 ? cy - lastCursorY : 0;
        lastCursorX = cx;
        lastCursorY = cy;
        const target = document.elementFromPoint(cx, cy) || document.activeElement || document.querySelector("canvas") || document.body || document.documentElement;
        if (!target) return;
        if ((action === "key" || action === "keyDown" || action === "keyUp") && !isTopFrame && !document.hasFocus()) {
          return;
        }

        if (action === "move") {
          target.dispatchEvent(new PointerEvent("pointermove", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, movementX: mvX, movementY: mvY, buttons: activeMouseButtons, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mousemove", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, movementX: mvX, movementY: mvY, buttons: activeMouseButtons, view: window }));
        } else if (action === "mouseDown") {
          const btn = Number(msg.button || 0);
          activeMouseButtons |= (btn === 2 ? 2 : (btn === 1 ? 4 : 1));
          if (typeof target.focus === "function") target.focus();
          target.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, buttons: activeMouseButtons, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, buttons: activeMouseButtons, view: window }));
        } else if (action === "mouseUp") {
          const btn = Number(msg.button || 0);
          activeMouseButtons &= ~(btn === 2 ? 2 : (btn === 1 ? 4 : 1));
          target.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, buttons: activeMouseButtons, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, buttons: activeMouseButtons, view: window }));
          if (btn === 2) {
            target.dispatchEvent(new MouseEvent("contextmenu", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 2, view: window }));
          } else if (btn === 0) {
            target.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 0, view: window }));
          }
        } else if (action === "click") {
          const btn = Number(msg.button || 0);
          if (typeof target.focus === "function") target.focus();
          target.dispatchEvent(new PointerEvent("pointerdown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mousedown", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, view: window }));
          target.dispatchEvent(new PointerEvent("pointerup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, pointerType: "mouse" }));
          target.dispatchEvent(new MouseEvent("mouseup", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: btn, view: window }));
          if (btn === 2) {
            target.dispatchEvent(new MouseEvent("contextmenu", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 2, view: window }));
          } else {
            target.dispatchEvent(new MouseEvent("click", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, button: 0, view: window }));
          }
        } else if (action === "scroll") {
          const dy = Number(msg.dy || 0);
          const dx = Number(msg.dx || 0);
          target.dispatchEvent(new WheelEvent("wheel", { bubbles: true, cancelable: true, clientX: cx, clientY: cy, deltaX: dx, deltaY: dy }));
          if (Math.abs(dy) > 0 || Math.abs(dx) > 0) {
            window.scrollBy({ left: dx, top: dy, behavior: "auto" });
          }
        } else if (action === "keyDown") {
          const code = String(msg.code || msg.key || "");
          if (heldKeys.has(code)) return;
          const el = dispatchKeyEvent("keydown", msg, false);
          const key = String(msg.key || "");
          if (key.length === 1 && !msg.ctrl && !msg.alt && !msg.meta) {
            dispatchKeyEvent("keypress", msg, false);
            if (el) insertTextIntoEditable(el, key);
          } else if (key === "Backspace" && el) {
            deleteBackInEditable(el);
          } else if (key === "Enter" && el && (el.tagName || "").toLowerCase() === "input" && el.form) {
            try { el.form.requestSubmit ? el.form.requestSubmit() : el.form.submit(); } catch (ex) {}
          }
          const copy = { key: msg.key, code: code, keyCode: msg.keyCode, ctrl: msg.ctrl, alt: msg.alt, shift: msg.shift, meta: msg.meta };
          const timer = setInterval(() => {
            try { dispatchKeyEvent("keydown", copy, true); } catch (e) {}
          }, 80);
          copy.repeatTimer = timer;
          heldKeys.set(code, copy);
        } else if (action === "keyUp") {
          const code = String(msg.code || msg.key || "");
          const info = heldKeys.get(code);
          if (info && info.repeatTimer) clearInterval(info.repeatTimer);
          heldKeys.delete(code);
          dispatchKeyEvent("keyup", msg, false);
        } else if (action === "key") {
          const el = dispatchKeyEvent("keydown", msg, false);
          const key = String(msg.key || "");
          if (key.length === 1 && !msg.ctrl && !msg.alt && !msg.meta) {
            dispatchKeyEvent("keypress", msg, false);
            if (el) insertTextIntoEditable(el, key);
          } else if (key === "Backspace" && el) {
            deleteBackInEditable(el);
          } else if (key === "Enter" && el && (el.tagName || "").toLowerCase() === "input" && el.form) {
            try { el.form.requestSubmit ? el.form.requestSubmit() : el.form.submit(); } catch (ex) {}
          }
          dispatchKeyEvent("keyup", msg, false);
        }
      } catch (e) {}
    }
  }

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

  if (isTopFrame) {
    window.addEventListener("mobcob-py-event", (ev) => {
      try {
        const d = ev.detail || {};
        send({ type: "pyEvent", eventType: String(d.type || ""), payload: String(d.payload || "") });
      } catch (e) {}
    });
  }

  connect();
})();
