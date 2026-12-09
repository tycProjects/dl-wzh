/* REVOX STUDIOS V45 Core utilities — toast, safe notify, version stamp */
(function () {
  'use strict';
  const VERSION = '45.0';

  function ensureToast() {
    let t = document.getElementById('rxToast');
    if (!t) {
      t = document.createElement('div');
      t.id = 'rxToast';
      t.className = 'rx-toast';
      t.setAttribute('role', 'status');
      t.setAttribute('aria-live', 'polite');
      document.body.appendChild(t);
    }
    return t;
  }

  window.notify = function (msg, type) {
    const t = ensureToast();
    t.textContent = String(msg || '');
    t.className = 'rx-toast' + (type === 'error' ? ' error' : type === 'success' ? ' success' : '');
    t.classList.add('show');
    clearTimeout(t._timer);
    t._timer = setTimeout(() => t.classList.remove('show'), 2800);
  };

  // Stamp version on load
  function stampVersion() {
    try {
      document.querySelectorAll('.brand sup, footer > span:last-child, .version').forEach(el => {
        if (el.classList.contains('version')) el.textContent = 'الإصدار ' + VERSION;
        else if (el.tagName === 'SUP') el.textContent = 'V' + VERSION.split('.')[0];
        else if (el.parentElement && el.parentElement.tagName === 'FOOTER') el.textContent = 'V' + VERSION.split('.')[0];
      });
      const title = document.querySelector('title');
      if (title && !title.textContent.includes('44')) title.textContent = 'REVOX STUDIOS V44 — مركز القيادة';
    } catch (_) {}
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', stampVersion);
  } else {
    stampVersion();
  }

  // Expose for other modules
  window.REVOX_V45 = { version: VERSION, notify: window.notify };
  window.REVOX_V44 = window.REVOX_V45;
})();
