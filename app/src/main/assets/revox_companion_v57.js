/* REVOX Companion V57 — lightweight, event-driven 2D assistant. */
(function () {
  'use strict';
  if (window.__REVOX_COMPANION_V57__) return;
  window.__REVOX_COMPANION_V57__ = true;

  var copy = {
    home: ['مرحباً! أنا رفيق REVOX.', 'idle'],
    cyber: ['مختبر الأمن: تعلّم وافحص بأمان.', 'focus'],
    apk: ['استوديو APK جاهز لمراجعة مشروعك.', 'focus'],
    shizuku: ['لنراجع حالة تكامل Android.', 'focus'],
    jailbreak: ['سأعرض معلومات الجهاز بحذر.', 'focus'],
    terminal: ['المحطة جاهزة للأوامر التعليمية.', 'focus'],
    diagnostics: ['لنراجع حالة جهازك.', 'focus'],
    games: ['وقت الألعاب! لننظم مكتبتك.', 'happy'],
    files: ['لنرتب ملفاتك خطوة بخطوة.', 'focus'],
    ai: ['أنا هنا لمساعدتك في REVOX AI.', 'happy'],
    code: ['لنكتب شيئاً رائعاً.', 'focus'],
    addons: ['لنخصص مساحة العمل.', 'happy'],
    arcade: ['جاهز لتحدٍ خفيف؟', 'happy'],
    missions: ['مهمة جديدة؟ لنبدأ.', 'happy'],
    notes: ['تم فتح مساحة الملاحظات.', 'focus'],
    tasks: ['لنحوّل أفكارك إلى مهام.', 'focus'],
    vault: ['خزنتك المحلية في متناولك.', 'focus'],
    stats: ['لنراجع تقدمك.', 'happy'],
    focus: ['حان وقت التركيز.', 'focus'],
    default: ['أنا معك. ماذا ننجز الآن؟', 'idle']
  };

  function make() {
    if (document.getElementById('rx57Companion')) return;
    var host = document.createElement('aside');
    host.id = 'rx57Companion';
    host.className = 'rx57-companion';
    host.setAttribute('aria-label', 'مساعد REVOX التفاعلي');
    host.innerHTML = '<div class="rx57-bubble" id="rx57Bubble" hidden><b>REVOX COMPANION</b><span id="rx57Message" aria-live="polite">مرحباً! أنا رفيق REVOX.</span></div>' +
      '<button class="rx57-avatar" id="rx57Avatar" type="button" aria-expanded="false" aria-controls="rx57Bubble" aria-label="فتح مساعد REVOX">' +
      '<svg viewBox="0 0 72 72" role="img" aria-label="شخصية REVOX">' +
      '<defs><linearGradient id="rx57g" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#67e8f9"/><stop offset=".55" stop-color="#8b7cff"/><stop offset="1" stop-color="#f0a6c8"/></linearGradient></defs>' +
      '<path class="rx57-aura" d="M36 4 62 19v34L36 68 10 53V19z" fill="url(#rx57g)" opacity=".18"/>' +
      '<rect x="10" y="11" width="52" height="50" rx="19" fill="#10182a" stroke="url(#rx57g)" stroke-width="2.4"/>' +
      '<path d="M18 27Q36 12 54 27" fill="none" stroke="#a5f3fc" stroke-opacity=".55" stroke-width="2"/>' +
      '<g class="rx57-eyes"><ellipse cx="27" cy="34" rx="3.7" ry="5.2" fill="#dffaff"/><ellipse cx="45" cy="34" rx="3.7" ry="5.2" fill="#dffaff"/><circle cx="28" cy="35" r="1.4" fill="#5364a8"/><circle cx="46" cy="35" r="1.4" fill="#5364a8"/></g>' +
      '<path class="rx57-mouth" d="M28 46Q36 52 44 46" fill="none" stroke="#dffaff" stroke-width="2.2" stroke-linecap="round"/>' +
      '<path d="M23 56h26" stroke="#67e8f9" stroke-width="1.4" stroke-linecap="round" opacity=".65"/>' +
      '</svg><i class="rx57-status" aria-hidden="true"></i></button>';
    document.body.appendChild(host);

    var button = host.querySelector('#rx57Avatar');
    var bubble = host.querySelector('#rx57Bubble');
    var message = host.querySelector('#rx57Message');
    var closeTimer = 0;
    function show(text, mood, persistent) {
      message.textContent = text;
      host.dataset.mood = mood || 'idle';
      bubble.hidden = false;
      button.setAttribute('aria-expanded', 'true');
      if (closeTimer) window.clearTimeout(closeTimer);
      if (!persistent) closeTimer = window.setTimeout(function () {
        bubble.hidden = true;
        button.setAttribute('aria-expanded', 'false');
      }, 3200);
    }
    button.addEventListener('click', function () {
      if (!bubble.hidden) {
        bubble.hidden = true;
        button.setAttribute('aria-expanded', 'false');
      } else {
        show('أنا رفيقك داخل REVOX. اختر أداة وسأواكبك.', 'happy', true);
      }
    });

    document.addEventListener('click', function (event) {
      var target = event.target && event.target.closest ? event.target.closest('button,[role="button"],.module') : null;
      if (!target || host.contains(target)) return;
      var moduleCard = target.closest('.module[data-module]');
      var key = target.getAttribute('data-module') || (moduleCard && moduleCard.getAttribute('data-module')) || target.getAttribute('data-mode') || target.id || '';
      var entry = copy[key] || copy.default;
      if (target.matches('[data-module]') && target.getAttribute('data-module') === 'home') entry = copy.home;
      show(entry[0], entry[1], false);
    }, true);

    document.addEventListener('visibilitychange', function () {
      if (document.hidden) {
        if (closeTimer) window.clearTimeout(closeTimer);
        bubble.hidden = true;
        button.setAttribute('aria-expanded', 'false');
      }
    });
  }

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', make, { once: true });
  else make();
})();
