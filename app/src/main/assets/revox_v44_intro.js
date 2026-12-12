/* REVOX STUDIOS — video welcome intro. Autoplays muted; sound is user-enabled. */
(function () {
  'use strict';
  try {
    if (sessionStorage.getItem('revox_video_intro_session') === '1') return;
    sessionStorage.setItem('revox_video_intro_session', '1');
    if (localStorage.getItem('revox_video_intro_seen') === '1') return;
  } catch (e) {}

  const root = document.createElement('section');
  root.className = 'rx-intro-video';
  root.setAttribute('role', 'dialog');
  root.setAttribute('aria-label', 'مقدمة REVOX STUDIOS');
  root.innerHTML =
    '<video class="rx-intro-video__media" playsinline webkit-playsinline autoplay muted preload="auto" poster="revox_intro_poster.jpg" disablepictureinpicture>' +
      '<source src="revox_intro.mp4" type="video/mp4">' +
    '</video>' +
    '<div class="rx-intro-video__shade"></div>' +
    '<div class="rx-intro-video__controls">' +
      '<button type="button" class="rx-intro-video__sound" aria-label="تشغيل الصوت">تشغيل الصوت</button>' +
      '<button type="button" class="rx-intro-video__skip">تخطّي ›</button>' +
    '</div>' +
    '<div class="rx-intro-video__hint">REVOX STUDIOS · YOUR JOURNEY STARTS NOW</div>';

  function finish() {
    if (root.classList.contains('is-ending')) return;
    root.classList.add('is-ending');
    try { localStorage.setItem('revox_video_intro_seen', '1'); } catch (e) {}
    window.setTimeout(function () { root.remove(); document.dispatchEvent(new Event('revox-video-intro-finished')); }, 550);
  }

  function attach() {
    if (!document.body) return window.setTimeout(attach, 20);
    document.body.appendChild(root);
    const video = root.querySelector('video');
    const sound = root.querySelector('.rx-intro-video__sound');
    root.querySelector('.rx-intro-video__skip').addEventListener('click', finish);
    sound.addEventListener('click', function () {
      video.muted = false;
      video.volume = 1;
      if (video.paused) {
        const p = video.play();
        if (p && p.catch) p.catch(function () { sound.textContent = 'تعذّر تشغيل الفيديو'; });
      }
      sound.textContent = 'الصوت يعمل';
      sound.disabled = true;
    });
    video.addEventListener('waiting', function () { root.classList.add('is-buffering'); });
    video.addEventListener('playing', function () { root.classList.remove('is-buffering'); });
    video.addEventListener('ended', finish);
    video.addEventListener('error', function () {
      // Do not trap users on a broken/missing media asset.
      finish();
    });
    const play = video.play();
    if (play && play.catch) play.catch(function () {
      sound.textContent = 'اضغط لبدء الفيديو';
    });
  }
  attach();
  window.REVOX_INTRO = {
    replay: function () {
      try {
        localStorage.removeItem('revox_video_intro_seen');
        sessionStorage.removeItem('revox_video_intro_session');
      } catch (e) {}
      location.reload();
    }
  };
})();
