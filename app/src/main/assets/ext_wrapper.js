/* KiWii extension wrapper. Placeholders are filled in by ExtensionEngine.kt:
   the CFG placeholder becomes a JSON object, the JS placeholder becomes the extension's code. */
(function () {
  if (window.top !== window) return;
  var CFG = /*CFG*/null;

  function toRe(p) {
    if (p === '<all_urls>') return /^(https?|file):\/\//;
    return new RegExp('^' + p.replace(/[.+?^(){}|\[\]\\]/g, '\\$&').replace(/\*/g, '.*') + '$');
  }
  var href = location.href;
  var ok = CFG.matches.some(function (p) { try { return toRe(p).test(href); } catch (e) { return false; } });
  if (!ok) return;
  var blocked = CFG.excludes.some(function (p) { try { return toRe(p).test(href); } catch (e) { return false; } });
  if (blocked) return;

  var kiwii = {
    id: CFG.id,
    get: function (k) { try { return window.__KiWiiBridge.get(CFG.id, String(k)); } catch (e) { return ''; } },
    set: function (k, v) { try { window.__KiWiiBridge.set(CFG.id, String(k), String(v)); } catch (e) {} },
    toast: function (m) { try { window.__KiWiiBridge.toast(String(m)); } catch (e) {} }
  };

  /* A few Greasemonkey helpers so most .user.js files just work. Values are stored as strings. */
  var unsafeWindow = window;
  var GM_info = { script: { name: CFG.name, version: CFG.version } };
  var GM_log = function () { console.log.apply(console, arguments); };
  var GM_addStyle = function (css) {
    var s = document.createElement('style'); s.textContent = css;
    (document.head || document.documentElement).appendChild(s); return s;
  };
  var GM_getValue = function (k, d) { var v = kiwii.get(k); return v === '' ? d : v; };
  var GM_setValue = function (k, v) { kiwii.set(k, v); };

  function injectCss() {
    if (!CFG.css) return;
    var s = document.createElement('style');
    s.setAttribute('data-kiwii-ext', CFG.id);
    s.textContent = CFG.css;
    (document.head || document.documentElement).appendChild(s);
  }

  function main() {
    try {
/*JS*/
    } catch (err) {
      console.warn('[KiWii extension: ' + CFG.name + ']', err);
    }
  }

  function start() { try { injectCss(); } catch (e) {} main(); }

  if (CFG.runAt === 'document-start') {
    start();
  } else if (CFG.runAt === 'document-idle') {
    if (document.readyState === 'complete') setTimeout(start, 0);
    else window.addEventListener('load', function () { setTimeout(start, 0); });
  } else {
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', start);
    else start();
  }
})();
