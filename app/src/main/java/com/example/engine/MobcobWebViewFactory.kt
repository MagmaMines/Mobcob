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

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 MobcobBrowser/1.0"

    private val SMART_VIEWPORT_JS = """
        (function(){
          try {
            if (window.__mobcobViewportOptimized) return;
            window.__mobcobViewportOptimized = true;
            var imgs = document.querySelectorAll('img:not([loading])');
            for (var i = 0; i < imgs.length; i++) {
              var rect = imgs[i].getBoundingClientRect();
              if (rect.top > window.innerHeight * 1.2) {
                imgs[i].setAttribute('loading', 'lazy');
              }
              if (!imgs[i].getAttribute('decoding')) {
                imgs[i].setAttribute('decoding', 'async');
              }
            }
            var frames = document.querySelectorAll('iframe:not([loading])');
            for (var j = 0; j < frames.length; j++) {
              var src = (frames[j].getAttribute('src') || '').toLowerCase();
              if (src.indexOf('auth') !== -1 || src.indexOf('login') !== -1 || src.indexOf('signin') !== -1 ||
                  src.indexOf('account') !== -1 || src.indexOf('captcha') !== -1 || src.indexOf('turnstile') !== -1) {
                continue;
              }
              var fRect = frames[j].getBoundingClientRect();
              if (fRect.top > window.innerHeight * 1.25) {
                frames[j].setAttribute('loading', 'lazy');
              }
            }
          } catch(e){}
        })();
    """.trimIndent()

    // Fixes shrunk login/auth pages (e.g. NYT, OAuth modals) missing a mobile viewport meta tag
    private val ENSURE_VIEWPORT_JS = """
        (function(){
          try {
            var meta = document.querySelector('meta[name="viewport"]');
            if (!meta) {
              meta = document.createElement('meta');
              meta.name = 'viewport';
              meta.content = 'width=device-width, initial-scale=1.0';
              var head = document.head || document.getElementsByTagName('head')[0];
              if (head) head.appendChild(meta);
            } else {
              var c = (meta.getAttribute('content') || '').toLowerCase();
              if (c.indexOf('width=') === -1 && c.indexOf('initial-scale=') === -1) {
                meta.setAttribute('content', 'width=device-width, initial-scale=1.0, ' + c);
              }
            }
          } catch(e){}
        })();
    """.trimIndent()

    private var cachedMobileUa: String? = null

    private fun buildChromeMobileUserAgent(context: Context): String {
        cachedMobileUa?.let { return it }
        val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
        // Strip the '; wv' WebView token & 'Version/4.0 ' so sites like NYT & Google serve full Chrome mobile UI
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

    private fun buildHitTestJs(xCss: Float, yCss: Float): String = """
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
          function stampTap(el){
            try {
              var prev = document.querySelectorAll('[data-mobcob-tap]');
              for (var i=0;i<prev.length;i++) prev[i].removeAttribute('data-mobcob-tap');
              var tok = String(Date.now());
              el.setAttribute('data-mobcob-tap', tok);
              return '[data-mobcob-tap="' + tok + '"]';
            } catch(e){ return selOf(el); }
          }
          try {
            var el = document.elementFromPoint($xCss, $yCss);
            if (!el) return JSON.stringify({});
            var link = el.closest ? el.closest('a[href]') : null;
            var btn = el.closest ? el.closest('button,[role="button"],input[type="submit"],input[type="button"]') : null;
            var video = el.tagName === 'VIDEO' ? el : (el.closest ? el.closest('video') : null);
            var audio = el.tagName === 'AUDIO' ? el : (el.closest ? el.closest('audio') : null);
            var directImg = (el.tagName === 'IMG') ? el : ((el.closest && el.closest('picture')) ? el.closest('picture').querySelector('img') : null);
            var pUrl = location.href || '';
            var pTitle = document.title || '';

            function pulse(node){
              try {
                if (!node || !node.style) return;
                var prevTr = node.style.transition;
                var prevTf = node.style.transform;
                var prevSh = node.style.boxShadow;
                node.style.transition = 'transform 160ms cubic-bezier(0.22,1,0.36,1), box-shadow 180ms ease';
                node.style.transform = 'scale(0.97)';
                node.style.boxShadow = '0 0 0 3px rgba(59,130,246,0.32)';
                setTimeout(function(){
                  try {
                    node.style.transform = prevTf;
                    node.style.boxShadow = prevSh;
                    setTimeout(function(){ try { node.style.transition = prevTr; } catch(e){} }, 180);
                  } catch(e){}
                }, 260);
              } catch(e){}
            }

            if (video) {
              var vSrc = video.currentSrc || video.src || '';
              if (!vSrc) {
                var srcNode = video.querySelector('source[src]');
                if (srcNode) vSrc = srcNode.src;
              }
              var isBlob = vSrc.indexOf('blob:') === 0 || !vSrc;
              pulse(video);
              return JSON.stringify({ kind: 'VIDEO', url: vSrc || pUrl, linkUrl: link ? link.href : '', text: video.title || pTitle || 'Video', protectedStream: isBlob, selector: selOf(video), tag: video.tagName.toLowerCase(), pageUrl: pUrl, pageTitle: pTitle });
            }
            if (audio) {
              var aSrc = audio.currentSrc || audio.src || '';
              pulse(audio);
              return JSON.stringify({ kind: 'AUDIO', url: aSrc || pUrl, linkUrl: link ? link.href : '', text: audio.title || 'Audio', protectedStream: aSrc.indexOf('blob:') === 0, selector: selOf(audio), tag: audio.tagName.toLowerCase(), pageUrl: pUrl, pageTitle: pTitle });
            }
            if (directImg && (directImg.currentSrc || directImg.src)) {
              pulse(directImg);
              return JSON.stringify({ kind: 'IMAGE', url: directImg.currentSrc || directImg.src, linkUrl: link ? link.href : '', text: directImg.alt || (link ? (link.innerText || '').trim().slice(0, 120) : ''), protectedStream: false, selector: selOf(directImg), tag: 'img', pageUrl: pUrl, pageTitle: pTitle });
            }
            if (link && link.href) {
              pulse(link);
              return JSON.stringify({ kind: 'LINK', url: link.href, linkUrl: link.href, text: (link.innerText || link.textContent || link.getAttribute('aria-label') || '').trim().slice(0, 140), protectedStream: false, selector: selOf(link), tag: 'a', pageUrl: pUrl, pageTitle: pTitle });
            }
            if (btn) {
              var bText = (btn.innerText || btn.value || btn.getAttribute('aria-label') || btn.title || 'Button').trim().slice(0, 120);
              var formAction = (btn.form && btn.form.action) ? btn.form.action : pUrl;
              pulse(btn);
              return JSON.stringify({ kind: 'BUTTON', url: formAction || pUrl, linkUrl: formAction || pUrl, text: bText, protectedStream: false, selector: stampTap(btn), tag: btn.tagName.toLowerCase(), pageUrl: pUrl, pageTitle: pTitle });
            }
            return JSON.stringify({});
          } catch(e) {
            return JSON.stringify({});
          }
        })();
    """.trimIndent()

    private const val ELEMENT_TAP_BRIDGE_JS = """
        (function(){
          if (window.__mobcobTapHooked) return;
          window.__mobcobTapHooked = true;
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
          function stampTap(el){
            try {
              var prev = document.querySelectorAll('[data-mobcob-tap]');
              for (var i=0;i<prev.length;i++) prev[i].removeAttribute('data-mobcob-tap');
              var tok = String(Date.now());
              el.setAttribute('data-mobcob-tap', tok);
              return '[data-mobcob-tap="' + tok + '"]';
            } catch(e){ return selOf(el); }
          }
          document.addEventListener('click', function(ev){
            try {
              if (!window.__mobcobLinkPanelEnabled || window.__mobcobBypassClick) return;
              var t = ev.target;
              if (!t || !t.closest) return;
              var link = t.closest('a[href]');
              if (link && link.href && /^https?:\/\//i.test(link.href)) {
                var imgIn = t.tagName === 'IMG' ? t : null;
                ev.preventDefault();
                ev.stopPropagation();
                if (window.MobcobLinkBridge && window.MobcobLinkBridge.onElementTap) {
                  window.MobcobLinkBridge.onElementTap(JSON.stringify({
                    kind: imgIn ? 'IMAGE' : 'LINK',
                    url: imgIn ? (imgIn.currentSrc || imgIn.src || link.href) : link.href,
                    linkUrl: link.href,
                    text: (link.innerText || link.textContent || link.getAttribute('aria-label') || (imgIn ? imgIn.alt : '') || '').trim().slice(0, 140),
                    protectedStream: false,
                    selector: selOf(link),
                    tag: link.tagName.toLowerCase(),
                    pageUrl: location.href || '',
                    pageTitle: document.title || ''
                  }));
                }
                return;
              }
              var btn = t.closest('button,[role="button"],input[type="submit"],input[type="button"]');
              if (btn) {
                ev.preventDefault();
                ev.stopPropagation();
                var bText = (btn.innerText || btn.value || btn.getAttribute('aria-label') || btn.title || 'Button').trim().slice(0, 120);
                var formAction = (btn.form && btn.form.action) ? btn.form.action : (location.href || '');
                if (window.MobcobLinkBridge && window.MobcobLinkBridge.onElementTap) {
                  window.MobcobLinkBridge.onElementTap(JSON.stringify({
                    kind: 'BUTTON',
                    url: formAction,
                    linkUrl: formAction,
                    text: bText,
                    protectedStream: false,
                    selector: stampTap(btn),
                    tag: btn.tagName.toLowerCase(),
                    pageUrl: location.href || '',
                    pageTitle: document.title || ''
                  }));
                }
              }
            } catch(e) {}
          }, true);
        })();
    """

    /**
     * Non-destructive Apple-grade CSS polish applied gently to every webpage:
     * - Theme-matched accent-color for checkboxes, radios, range sliders, and progress bars
     * - Soft translucent tap highlight & selection tint (replaces harsh Android default)
     * - Smooth pill scrollbars & tactile button active feedback
     * - Luminous focus-visible rings on inputs/textareas/selects without breaking site layouts
     */
    fun buildWebPolishJs(accentHex: String): String {
        val safeHex = if (Regex("^#[0-9a-fA-F]{6}$").matches(accentHex)) accentHex else "#2563EB"
        val r = safeHex.substring(1, 3).toInt(16)
        val g = safeHex.substring(3, 5).toInt(16)
        val b = safeHex.substring(5, 7).toInt(16)
        val css = """
            :root { accent-color: $safeHex; }
            html { -webkit-text-size-adjust: 100%; -webkit-overflow-scrolling: touch; }
            * { -webkit-tap-highlight-color: rgba($r,$g,$b,0.16); }
            ::selection { background: rgba($r,$g,$b,0.24); color: inherit; }
            input[type="checkbox"], input[type="radio"], input[type="range"], progress {
              accent-color: $safeHex;
            }
            ::-webkit-scrollbar { width: 5px; height: 5px; }
            ::-webkit-scrollbar-track { background: transparent; }
            ::-webkit-scrollbar-thumb { background: rgba(120,120,128,0.32); border-radius: 99px; }
            ::-webkit-scrollbar-thumb:hover { background: rgba(120,120,128,0.52); }
        """.trimIndent().replace("\n", " ")
        val quotedCss = JSONObject.quote(css)
        return """
            (function(){
              try {
                var id = '__mobcob_apple_polish';
                var el = document.getElementById(id);
                if (!el) {
                  el = document.createElement('style');
                  el.id = id;
                  (document.head || document.documentElement).appendChild(el);
                }
                el.textContent = $quotedCss;
              } catch(e){}
            })();
        """.trimIndent()
    }

    /**
     * Replaces clunky native Android WebView <select> dropdowns with Mobcob's frosted
     * Apple-style picker sheet and notifies the floating Safari-style keyboard input bar.
     */
    const val WEB_UI_ENHANCE_BRIDGE_JS = """
        (function(){
          if (window.__mobcobUiEnhanced) return;
          window.__mobcobUiEnhanced = true;

          function isFieldArea(el){
            if (!el || !el.tagName) return false;
            var tag = el.tagName.toUpperCase();
            if (tag === 'INPUT') return false;
            if (tag === 'TEXTAREA') return !el.disabled && !el.readOnly;
            if (el.isContentEditable) {
              try {
                var r = el.getBoundingClientRect();
                return r.width > 120 && r.height >= 48;
              } catch(e){ return false; }
            }
            return false;
          }

          function getFieldLabel(el){
            try {
              if (el.getAttribute && el.getAttribute('aria-label')) return el.getAttribute('aria-label').trim().slice(0, 48);
              if (el.id) {
                var lb = document.querySelector('label[for="' + el.id.replace(/"/g, '\\"') + '"]');
                if (lb && lb.innerText) return lb.innerText.trim().slice(0, 48);
              }
              if (el.placeholder) return el.placeholder.trim().slice(0, 48);
              if (el.name) return el.name.replace(/[_-]+/g, ' ').trim().slice(0, 48);
            } catch(e){}
            return '';
          }

          function notifyFocus(el){
            if (!window.MobcobUiBridge || !window.MobcobUiBridge.onInputFocus) return;
            window.__mobcobActiveInput = el;
            window.MobcobUiBridge.onInputFocus(JSON.stringify({
              focused: true,
              inputType: (el.tagName && el.tagName.toUpperCase() === 'TEXTAREA') ? 'textarea' : 'editor',
              fieldLabel: getFieldLabel(el),
              hasPrev: false,
              hasNext: false
            }));
          }

          document.addEventListener('focusin', function(ev){
            try {
              var el = ev.target;
              if (isFieldArea(el)) {
                notifyFocus(el);
              } else {
                window.__mobcobActiveInput = null;
                if (window.MobcobUiBridge && window.MobcobUiBridge.onInputFocus) {
                  window.MobcobUiBridge.onInputFocus(JSON.stringify({ focused: false }));
                }
              }
            } catch(e){}
          }, true);

          document.addEventListener('focusout', function(ev){
            try {
              setTimeout(function(){
                var active = document.activeElement;
                if (!isFieldArea(active)) {
                  window.__mobcobActiveInput = null;
                  if (window.MobcobUiBridge && window.MobcobUiBridge.onInputFocus) {
                    window.MobcobUiBridge.onInputFocus(JSON.stringify({ focused: false }));
                  }
                }
              }, 120);
            } catch(e){}
          }, true);

          function openSelectPicker(sel){
            try {
              var prev = document.querySelectorAll('[data-mobcob-select]');
              for (var p = 0; p < prev.length; p++) prev[p].removeAttribute('data-mobcob-select');
              var tok = String(Date.now()) + '_' + Math.floor(Math.random() * 1000);
              sel.setAttribute('data-mobcob-select', tok);
              var opts = [];
              for (var i = 0; i < sel.options.length; i++) {
                var o = sel.options[i];
                var grp = (o.parentElement && o.parentElement.tagName === 'OPTGROUP') ? (o.parentElement.label || '') : '';
                opts.push({
                  index: i,
                  label: (o.text || o.label || o.value || '').trim(),
                  group: grp,
                  selected: i === sel.selectedIndex,
                  disabled: !!o.disabled
                });
              }
              if (window.MobcobUiBridge && window.MobcobUiBridge.openSelect) {
                window.MobcobUiBridge.openSelect(JSON.stringify({
                  token: tok,
                  title: getFieldLabel(sel) || 'Choose option',
                  host: location.hostname || '',
                  options: opts
                }));
              }
            } catch(e){}
          }

          document.addEventListener('mousedown', function(ev){
            try {
              var t = ev.target;
              if (!t || t.tagName !== 'SELECT') return;
              if (t.disabled || t.multiple || (t.size && t.size > 1)) return;
              if (t.options && t.options.length === 0) return;
              if (window.MobcobUiBridge && window.MobcobUiBridge.openSelect) {
                ev.preventDefault();
                ev.stopPropagation();
                openSelectPicker(t);
              }
            } catch(e){}
          }, true);

          document.addEventListener('click', function(ev){
            try {
              var t = ev.target;
              if (!t || t.tagName !== 'SELECT') return;
              if (t.disabled || t.multiple || (t.size && t.size > 1)) return;
              if (t.options && t.options.length === 0) return;
              if (window.MobcobUiBridge && window.MobcobUiBridge.openSelect) {
                ev.preventDefault();
                ev.stopPropagation();
                t.blur();
              }
            } catch(e){}
          }, true);

          window.__mobcobInputAction = function(action, text){
            try {
              var active = document.activeElement;
              if (!isFieldArea(active)) active = window.__mobcobActiveInput;
              if (action === 'done') {
                if (active && active.blur) active.blur();
                window.__mobcobActiveInput = null;
                return 'OK';
              }
              if (action === 'clear' && active) {
                if (active.isContentEditable) {
                  active.textContent = '';
                } else {
                  var setter = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value');
                  if (setter && setter.set) setter.set.call(active, ''); else active.value = '';
                }
                active.dispatchEvent(new Event('input', { bubbles: true }));
                active.dispatchEvent(new Event('change', { bubbles: true }));
                return 'OK';
              }
              if (action === 'paste' && active) {
                var val = String(text || '');
                if (active.isContentEditable) {
                  document.execCommand('insertText', false, val);
                } else {
                  var s = active.selectionStart != null ? active.selectionStart : (active.value || '').length;
                  var e = active.selectionEnd != null ? active.selectionEnd : s;
                  var cur = active.value || '';
                  var next = cur.slice(0, s) + val + cur.slice(e);
                  var ps = Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value');
                  if (ps && ps.set) ps.set.call(active, next); else active.value = next;
                  try { active.setSelectionRange(s + val.length, s + val.length); } catch(err){}
                }
                active.dispatchEvent(new Event('input', { bubbles: true }));
                return 'OK';
              }
            } catch(e){}
            return 'ERR';
          };
        })();
    """

    fun buildSelectOptionJs(token: String, index: Int): String {
        val tq = JSONObject.quote(token)
        return """
            (function(){
              try {
                var sel = document.querySelector('[data-mobcob-select=' + $tq + ']');
                if (!sel) return 'MISSING';
                sel.removeAttribute('data-mobcob-select');
                if ($index >= 0 && $index < sel.options.length) {
                  sel.selectedIndex = $index;
                  sel.dispatchEvent(new Event('input', { bubbles: true }));
                  sel.dispatchEvent(new Event('change', { bubbles: true }));
                  return 'OK';
                }
                return 'RANGE';
              } catch(e) { return 'ERR'; }
            })();
        """.trimIndent()
    }

    fun buildClearSelectTokenJs(token: String): String {
        val tq = JSONObject.quote(token)
        return "try{var s=document.querySelector('[data-mobcob-select='+$tq+']');if(s)s.removeAttribute('data-mobcob-select');}catch(e){}"
    }

    fun buildInputActionJs(action: String, text: String = ""): String {
        val aq = JSONObject.quote(action)
        val tq = JSONObject.quote(text)
        return "try{if(window.__mobcobInputAction)window.__mobcobInputAction($aq,$tq);}catch(e){}"
    }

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
            return { name: s[0], category: s[1], ok: ok, detail: ok ? 'Live in engine' : 'Unavailable / gated' };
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

    private const val PRECONNECT_HINTS_JS = """
        (function(){
          try {
            if (window.__mobcobPreconnected) return;
            window.__mobcobPreconnected = true;
            var head = document.head || document.documentElement;
            if (!head) return;
            var anchors = document.querySelectorAll('a[href^="https://"]');
            var seen = {};
            var added = 0;
            for (var i = 0; i < anchors.length && added < 4; i++) {
              try {
                var origin = new URL(anchors[i].href).origin;
                if (origin && origin !== location.origin && !seen[origin]) {
                  seen[origin] = true;
                  var link = document.createElement('link');
                  link.rel = 'dns-prefetch';
                  link.href = origin;
                  head.appendChild(link);
                  added++;
                }
              } catch(e){}
            }
          } catch(e){}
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

    // Non-destructive #000000 OLED dark mode: only flips opaque light backgrounds & dark text;
    // preserves 100% of images, videos, CSS background-images, sprites, thumbnails, SVGs, toggles & brand colors.
    const val OLED_DARK_APPLY_JS = """
        (function(){
          try {
            window.__mobcobOledOn = true;
            var sid = '__mobcob_oled_base';
            if (!document.getElementById(sid)) {
              var s = document.createElement('style');
              s.id = sid;
              s.textContent = 'html { color-scheme: dark !important; background-color: #000000 !important; } body { background-color: #000000; color: #F1F5F9; } img, video, canvas, picture, svg { filter: none !important; }';
              (document.head || document.documentElement).appendChild(s);
            }
            var SKIP = { IMG:1, VIDEO:1, AUDIO:1, CANVAS:1, SVG:1, PICTURE:1, SOURCE:1, TRACK:1, IFRAME:1, EMBED:1, OBJECT:1, SCRIPT:1, STYLE:1, LINK:1, META:1, PATH:1, CIRCLE:1, RECT:1, LINE:1, POLYGON:1 };
            function parseRgba(c){
              if (!c || c === 'transparent') return null;
              var m = c.match(/rgba?\((\d+)[,\s]+(\d+)[,\s]+(\d+)(?:[,\/\s]+([\d.]+))?/);
              if (!m) return null;
              return { r:+m[1], g:+m[2], b:+m[3], a: m[4]!==undefined ? +m[4] : 1 };
            }
            function lum(p){ return (0.2126*p.r + 0.7152*p.g + 0.0722*p.b) / 255; }
            function sat(p){ var mx=Math.max(p.r,p.g,p.b), mn=Math.min(p.r,p.g,p.b); return mx===0 ? 0 : (mx-mn)/mx; }
            function paintEl(el){
              if (!el || el.nodeType !== 1 || SKIP[el.tagName]) return;
              if (el.getAttribute('role') === 'img' || el.getAttribute('role') === 'switch') return;
              if (el.dataset.mobcobOled) return;
              var cs = getComputedStyle(el);
              var bgImg = cs.backgroundImage;
              var hasBgMedia = bgImg && bgImg !== 'none';
              var bg = parseRgba(cs.backgroundColor);
              var fg = parseRgba(cs.color);
              var tag = el.tagName;
              var isForm = (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT');
              if (bg && bg.a >= 0.45 && lum(bg) > 0.65 && sat(bg) < 0.25 && !hasBgMedia) {
                el.dataset.mobcobOledBg = el.style.backgroundColor || '';
                el.style.setProperty('background-color', isForm ? '#111318' : (tag === 'BUTTON' ? '#16181F' : '#000000'), 'important');
                if (parseFloat(cs.borderTopWidth) > 0) {
                  el.dataset.mobcobOledBd = el.style.borderColor || '';
                  el.style.setProperty('border-color', '#1F2937', 'important');
                }
                el.dataset.mobcobOled = '1';
              }
              if (fg && fg.a >= 0.35 && lum(fg) < 0.36 && sat(fg) < 0.35) {
                // Keep dark text if parent element still has a light colored button/badge/media bg
                var p = el;
                var onLightPill = false;
                if (hasBgMedia) onLightPill = true;
                else if (bg && bg.a >= 0.65 && lum(bg) > 0.55 && sat(bg) >= 0.25) onLightPill = true;
                if (!onLightPill) {
                  el.dataset.mobcobOledFg = el.style.color || '';
                  el.style.setProperty('color', '#F1F5F9', 'important');
                  el.dataset.mobcobOled = '1';
                }
              }
            }
            function sweep(){
              if (!window.__mobcobOledOn) return;
              var all = document.querySelectorAll('body, main, article, section, header, footer, nav, aside, div, form, table, tr, td, th, ul, ol, li, dialog, h1, h2, h3, h4, h5, h6, p, span, a, label, button, input, textarea, select');
              var max = Math.min(all.length, 1400);
              for (var i = 0; i < max; i++) paintEl(all[i]);
            }
            sweep();
            if (!window.__mobcobOledObs && window.MutationObserver) {
              var timer = null;
              window.__mobcobOledObs = new MutationObserver(function(){
                if (!window.__mobcobOledOn || timer) return;
                timer = setTimeout(function(){ timer = null; sweep(); }, 320);
              });
              window.__mobcobOledObs.observe(document.documentElement, { childList: true, subtree: true });
            }
          } catch(e){}
        })();
    """

    const val OLED_DARK_REMOVE_JS = """
        (function(){
          try {
            window.__mobcobOledOn = false;
            var el = document.getElementById('__mobcob_oled_base');
            if (el) el.remove();
            if (window.__mobcobOledObs) { window.__mobcobOledObs.disconnect(); window.__mobcobOledObs = null; }
            var nodes = document.querySelectorAll('[data-mobcob-oled]');
            for (var i = 0; i < nodes.length; i++) {
              var n = nodes[i];
              if ('mobcobOledBg' in n.dataset) { if (n.dataset.mobcobOledBg) n.style.backgroundColor = n.dataset.mobcobOledBg; else n.style.removeProperty('background-color'); delete n.dataset.mobcobOledBg; }
              if ('mobcobOledFg' in n.dataset) { if (n.dataset.mobcobOledFg) n.style.color = n.dataset.mobcobOledFg; else n.style.removeProperty('color'); delete n.dataset.mobcobOledFg; }
              if ('mobcobOledBd' in n.dataset) { if (n.dataset.mobcobOledBd) n.style.borderColor = n.dataset.mobcobOledBd; else n.style.removeProperty('border-color'); delete n.dataset.mobcobOledBd; }
              delete n.dataset.mobcobOled;
            }
          } catch(e){}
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

    const val DETECT_ACTIVE_MEDIA_JS = """
        (function(){
          try {
            var list = Array.prototype.slice.call(document.querySelectorAll('audio, video'));
            if (!list.length) return JSON.stringify({ hasMedia: false });
            var active = null;
            for (var i = 0; i < list.length; i++) {
              var m = list[i];
              if (!m.paused && !m.ended) { active = m; break; }
            }
            if (!active) {
              for (var j = 0; j < list.length; j++) {
                var c = list[j];
                if ((c.currentSrc || c.src || c.readyState >= 1) && (isNaN(c.duration) || c.duration >= 5 || c.tagName === 'AUDIO')) {
                  active = c;
                  break;
                }
              }
            }
            if (!active) return JSON.stringify({ hasMedia: false });
            var meta = (navigator.mediaSession && navigator.mediaSession.metadata) ? navigator.mediaSession.metadata : null;
            var title = (meta && meta.title) ? meta.title : (active.getAttribute('title') || active.getAttribute('aria-label') || document.title || '');
            var artist = (meta && meta.artist) ? meta.artist : (location.hostname || '').replace(/^www\./, '');
            var dur = (typeof active.duration === 'number' && isFinite(active.duration)) ? active.duration : 0;
            var cur = (typeof active.currentTime === 'number' && isFinite(active.currentTime)) ? active.currentTime : 0;
            return JSON.stringify({
              hasMedia: true,
              isPlaying: !active.paused && !active.ended,
              isMuted: !!active.muted,
              isVideo: active.tagName === 'VIDEO',
              title: String(title || '').trim().slice(0, 90),
              artist: String(artist || '').trim().slice(0, 60),
              currentTimeSec: cur,
              durationSec: dur,
              playbackRate: active.playbackRate || 1.0
            });
          } catch(e) {
            return JSON.stringify({ hasMedia: false });
          }
        })();
    """

    fun buildMediaControlJs(action: String, value: Float = 0f): String = """
        (function(){
          try {
            var list = Array.prototype.slice.call(document.querySelectorAll('audio, video'));
            if (!list.length) return 'NO_MEDIA';
            var active = null;
            for (var i = 0; i < list.length; i++) {
              if (!list[i].paused && !list[i].ended) { active = list[i]; break; }
            }
            if (!active) {
              active = window.__mobcobLastMedia && document.contains(window.__mobcobLastMedia) ? window.__mobcobLastMedia : list[0];
            }
            window.__mobcobLastMedia = active;
            if ('$action' === 'togglePlay') {
              if (active.paused) { var pr = active.play(); if (pr && pr.catch) pr.catch(function(){}); return 'PLAYING'; }
              else { active.pause(); return 'PAUSED'; }
            }
            if ('$action' === 'seekBy') {
              var maxD = (typeof active.duration === 'number' && isFinite(active.duration)) ? active.duration : 999999;
              active.currentTime = Math.max(0, Math.min(maxD, (active.currentTime || 0) + ($value)));
              return 'SEEKED';
            }
            if ('$action' === 'toggleMute') {
              var targetMute = !active.muted;
              for (var k = 0; k < list.length; k++) list[k].muted = targetMute;
              return targetMute ? 'MUTED' : 'UNMUTED';
            }
            if ('$action' === 'setRate') {
              active.playbackRate = $value;
              return 'RATE';
            }
            return 'OK';
          } catch(e) { return 'ERR'; }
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
        fun onFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>)
        fun onDownload(url: String, userAgent: String, contentDisposition: String, mimeType: String, contentLength: Long)
        fun onGeolocationRequest(origin: String, callback: GeolocationPermissions.Callback)
        fun onMediaPermissionRequest(request: PermissionRequest)
        fun onRendererCrash(tabId: String)
        fun onConsoleMessage(tabId: String, level: String, message: String, source: String, lineNumber: Int) {}
        fun getTabOverrides(tabId: String): Triple<Boolean?, Boolean?, Boolean?> // js, cookies, adblock
        fun isHttpOnceAllowed(url: String): Boolean
        fun consumeLinkPanelBypass(url: String): Boolean = false
        fun onJsAlert(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun onJsConfirm(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun onJsPrompt(tabId: String, url: String, message: String, defaultValue: String, result: JsPromptResult): Boolean = false
        fun onJsBeforeUnload(tabId: String, url: String, message: String, result: JsResult): Boolean = false
        fun onSelectPickerRequested(tabId: String, json: String) {}
        fun onInputFocusChanged(tabId: String, json: String) {}
        fun getWebAccentHex(): String = "#2563EB"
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
        siteCookiesAllowed: Boolean? = null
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
            ws.offscreenPreRaster = settings.offscreenPreRaster
        }
        ws.loadsImagesAutomatically = true
        ws.blockNetworkImage = settings.liteDataSaver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ws.safeBrowsingEnabled = true
        }
        val allowAlgoDark = settings.algorithmDarkening && !settings.oledDarkMode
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
        // Keep a neutral white canvas when dark modes are off so logos/transparency never turn black or blue
        if (settings.oledDarkMode || allowAlgoDark) {
            webView.setBackgroundColor(android.graphics.Color.BLACK)
        } else {
            webView.setBackgroundColor(android.graphics.Color.WHITE)
        }

        // Hardware-accelerated Black & White (Grayscale / Monochrome) mode
        if (settings.grayscaleMode) {
            val matrix = android.graphics.ColorMatrix().apply { setSaturation(0f) }
            val paint = android.graphics.Paint().apply {
                colorFilter = android.graphics.ColorMatrixColorFilter(matrix)
            }
            webView.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, paint)
        } else {
            webView.setLayerType(android.view.View.LAYER_TYPE_NONE, null)
        }

        if (ws.javaScriptEnabled && webView.url?.startsWith("http") == true) {
            webView.evaluateJavascript("window.__mobcobLinkPanelEnabled = ${settings.linkClickPanelEnabled};", null)
        }

        val offline = !isNetworkOnline(context) || settings.offlineFirstMode
        ws.cacheMode = when {
            isPrivate -> WebSettings.LOAD_NO_CACHE
            offline -> WebSettings.LOAD_CACHE_ELSE_NETWORK
            else -> WebSettings.LOAD_DEFAULT
        }

        ws.userAgentString = if (isDesktop) DESKTOP_USER_AGENT else buildChromeMobileUserAgent(context)

        // First-party session cookies enabled by default for site compatibility; third-party stays blocked
        val effectiveCookies = siteCookiesAllowed ?: settings.acceptCookies
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(effectiveCookies)
        cookieManager.setAcceptThirdPartyCookies(
            webView,
            effectiveCookies && settings.thirdPartyCookies && !isPrivate
        )

        runCatching {
            val swSettings = ServiceWorkerController.getInstance().serviceWorkerWebSettings
            swSettings.allowContentAccess = true
            swSettings.allowFileAccess = false
            swSettings.cacheMode = ws.cacheMode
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
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT
            )
            setInitialScale(0)
        }

        val (jsOv, cookieOv, _) = callbacks.getTabOverrides(tabId)
        applySettings(webView, settingsProvider(), isPrivate, isDesktop, jsOv, cookieOv)

        webView.addJavascriptInterface(
            object {
                @android.webkit.JavascriptInterface
                fun onElementTap(json: String) {
                    webView.post {
                        if (!settingsProvider().linkClickPanelEnabled) return@post
                        parseHitTestJson(json)?.let(callbacks::onContextLongPress)
                    }
                }
            },
            "MobcobLinkBridge"
        )

        webView.addJavascriptInterface(
            object {
                @android.webkit.JavascriptInterface
                fun openSelect(json: String) {
                    webView.post {
                        callbacks.onSelectPickerRequested(tabId, json)
                    }
                }

                @android.webkit.JavascriptInterface
                fun onInputFocus(json: String) {
                    webView.post {
                        callbacks.onInputFocusChanged(tabId, json)
                    }
                }
            },
            "MobcobUiBridge"
        )

        var lastTouchX = 0f
        var lastTouchY = 0f
        webView.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_DOWN) {
                lastTouchX = event.x
                lastTouchY = event.y
            }
            false
        }

        webView.setOnLongClickListener { view ->
            val wv = view as? WebView ?: return@setOnLongClickListener false
            val density = view.resources.displayMetrics.density.coerceAtLeast(1f)
            val xCss = lastTouchX / density
            val yCss = lastTouchY / density
            val hit = wv.hitTestResult

            if (wv.settings.javaScriptEnabled) {
                wv.evaluateJavascript(buildHitTestJs(xCss, yCss)) { raw ->
                    val parsed = parseHitTestJson(raw)
                    if (parsed != null) {
                        wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        callbacks.onContextLongPress(parsed)
                    } else {
                        fallbackHitTest(hit)?.let {
                            wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            callbacks.onContextLongPress(it)
                        }
                    }
                }
                true
            } else {
                val target = fallbackHitTest(hit)
                if (target != null) {
                    wv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    callbacks.onContextLongPress(target)
                    true
                } else {
                    false
                }
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            callbacks.onDownload(url, userAgent, contentDisposition, mimeType, contentLength)
        }

        webView.webViewClient = object : WebViewClient() {

            private val attemptedHttpsUpgrades = mutableSetOf<String>()
            @Volatile private var lastMainFrameHost: String = ""

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                if (request == null || request.isForMainFrame) {
                    request?.url?.host?.let { lastMainFrameHost = it }
                    return null
                }
                val cfg = settingsProvider()
                val reqUrl = request.url ?: return null
                val host = reqUrl.host ?: return null
                val path = reqUrl.path.orEmpty()
                val (_, _, adBlockOverride) = callbacks.getTabOverrides(tabId)
                val blockAds = adBlockOverride ?: cfg.adBlockerEnabled
                val shouldBlockAd = AdBlocker.shouldBlock(host, path, blockAds, cfg.trackerShield)
                val shouldBlock3pJs = cfg.blockThirdPartyScripts &&
                    AdBlocker.isThirdPartyScriptBlocked(lastMainFrameHost, host, path)
                if (shouldBlockAd || shouldBlock3pJs) {
                    callbacks.onTrackerBlocked(tabId)
                    val mime = AdBlocker.blockedResponseMime(path)
                    val body = when (mime) {
                        "application/javascript" -> "/* blocked */".toByteArray()
                        "application/json" -> "{}".toByteArray()
                        else -> ByteArray(0)
                    }
                    return WebResourceResponse(
                        mime,
                        "utf-8",
                        200,
                        "OK",
                        mapOf("Access-Control-Allow-Origin" to "*"),
                        ByteArrayInputStream(body)
                    )
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val req = request ?: return false
                val uri = req.url ?: return false
                val urlStr = uri.toString()
                if (!UrlHelper.isSafeWebScheme(uri)) {
                    // Prevent automatic app-link hijacks (e.g. YouTube app prompts) unless user tapped a main-frame link
                    if (!req.isForMainFrame || !req.hasGesture()) {
                        return true
                    }
                    return runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        true
                    }.getOrDefault(true)
                }

                // Intercept user link taps to show the compact Chrome Action Panel (unless bypassed)
                val cfg = settingsProvider()
                val scheme = uri.scheme?.lowercase().orEmpty()
                if (req.isForMainFrame &&
                    req.hasGesture() &&
                    cfg.linkClickPanelEnabled &&
                    (scheme == "http" || scheme == "https") &&
                    !callbacks.consumeLinkPanelBypass(urlStr)
                ) {
                    callbacks.onContextLongPress(
                        ContextPanelTarget(
                            kind = ContextTargetKind.LINK,
                            url = urlStr,
                            pageLinkUrl = urlStr,
                            pageUrl = view?.url.orEmpty(),
                            pageTitle = view?.title.orEmpty()
                        )
                    )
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
                if (!url.isNullOrBlank()) {
                    callbacks.onPageStarted(tabId, url)
                    callbacks.onNavStateChanged(tabId, view?.canGoBack() == true, view?.canGoForward() == true)
                }
            }

            override fun onPageCommitVisible(view: WebView?, url: String?) {
                super.onPageCommitVisible(view, url)
                val finalUrl = url.orEmpty()
                if (view?.settings?.javaScriptEnabled == true && finalUrl.startsWith("http")) {
                    view.evaluateJavascript(buildWebPolishJs(callbacks.getWebAccentHex()), null)
                    view.evaluateJavascript(WEB_UI_ENHANCE_BRIDGE_JS, null)
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val finalUrl = url.orEmpty()
                val title = view?.title?.takeIf { it.isNotBlank() } ?: UrlHelper.displayHost(finalUrl)
                callbacks.onPageFinished(
                    tabId = tabId,
                    url = finalUrl,
                    title = title,
                    canBack = view?.canGoBack() == true,
                    canForward = view?.canGoForward() == true
                )
                val cfg = settingsProvider()
                val (jsOvNow, _, adOvNow) = callbacks.getTabOverrides(tabId)
                val jsActive = view?.settings?.javaScriptEnabled == true
                if (jsActive && !finalUrl.startsWith("file://")) {
                    if (!isDesktop) {
                        view?.evaluateJavascript(ENSURE_VIEWPORT_JS, null)
                    }
                    if (cfg.smartViewportLoading) {
                        view?.evaluateJavascript(SMART_VIEWPORT_JS, null)
                    }
                    if (cfg.dnsPreconnect) {
                        view?.evaluateJavascript(PRECONNECT_HINTS_JS, null)
                    }
                    if (adOvNow ?: cfg.adBlockerEnabled) {
                        view?.evaluateJavascript(AdBlocker.COSMETIC_HIDE_JS, null)
                    }
                    if (cfg.oledDarkMode) {
                        view?.evaluateJavascript(OLED_DARK_APPLY_JS, null)
                    } else {
                        view?.evaluateJavascript(OLED_DARK_REMOVE_JS, null)
                    }
                    view?.evaluateJavascript(buildWebPolishJs(callbacks.getWebAccentHex()), null)
                    view?.evaluateJavascript(WEB_UI_ENHANCE_BRIDGE_JS, null)
                    view?.evaluateJavascript(
                        "window.__mobcobLinkPanelEnabled = ${cfg.linkClickPanelEnabled};",
                        null
                    )
                    if (cfg.linkClickPanelEnabled) {
                        view?.evaluateJavascript(ELEMENT_TAP_BRIDGE_JS, null)
                    }
                }
                if (jsOvNow == null && !jsActive) Unit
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
                if (!title.isNullOrBlank()) {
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
                val accept = fileChooserParams?.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray()
                    ?: arrayOf("*/*")
                callbacks.onFileChooser(filePathCallback, accept)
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

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request != null) {
                    callbacks.onMediaPermissionRequest(request)
                }
            }
        }

        return webView
    }

    private fun fallbackHitTest(hit: WebView.HitTestResult): ContextPanelTarget? {
        val extra = hit.extra ?: return null
        return when (hit.type) {
            WebView.HitTestResult.IMAGE_TYPE,
            WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> ContextPanelTarget(
                kind = ContextTargetKind.IMAGE,
                url = extra
            )
            WebView.HitTestResult.SRC_ANCHOR_TYPE -> ContextPanelTarget(
                kind = ContextTargetKind.LINK,
                url = extra,
                pageLinkUrl = extra
            )
            else -> null
        }
    }

    private fun parseHitTestJson(raw: String?): ContextPanelTarget? {
        if (raw.isNullOrBlank() || raw == "null") return null
        return runCatching {
            val unwrapped = if (raw.startsWith("\"") && raw.endsWith("\"")) {
                JSONTokener(raw).nextValue().toString()
            } else raw
            val obj = JSONObject(unwrapped)
            val kindStr = obj.optString("kind")
            val pageUrl = obj.optString("pageUrl")
            val rawUrl = obj.optString("url")
            val url = rawUrl.ifBlank { if (kindStr == "BUTTON") pageUrl else "" }
            if (kindStr.isBlank() || url.isBlank()) return@runCatching null
            val kind = when (kindStr) {
                "BUTTON" -> ContextTargetKind.BUTTON
                "VIDEO" -> ContextTargetKind.VIDEO
                "AUDIO" -> ContextTargetKind.AUDIO
                "IMAGE" -> ContextTargetKind.IMAGE
                else -> ContextTargetKind.LINK
            }
            ContextPanelTarget(
                kind = kind,
                url = url,
                pageLinkUrl = obj.optString("linkUrl"),
                linkText = obj.optString("text"),
                isProtectedStream = obj.optBoolean("protectedStream", false),
                cssSelector = obj.optString("selector"),
                elementTag = obj.optString("tag"),
                pageUrl = obj.optString("pageUrl"),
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
