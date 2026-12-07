/* TAYRO TV - main app */
(() => {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s);
  const app = $('#app');
  const PAGE = 120;
  const put = (p, ...k) => p.append(...k.flat(Infinity).filter(x => x != null && x !== false));

  function h(tag, props = {}, ...kids) {
    const e = document.createElement(tag);
    for (const [k, v] of Object.entries(props || {})) {
      if (v == null || v === false) continue;
      if (k === 'class') e.className = v;
      else if (k === 'on') for (const [ev, fn] of Object.entries(v)) e.addEventListener(ev, fn);
      else if (k === 'html') e.innerHTML = v;
      else e.setAttribute(k, v === true ? '' : v);
    }
    for (const c of kids.flat(Infinity)) { if (c == null || c === false) continue; e.append(c.nodeType ? c : document.createTextNode(c)); }
    return e;
  }
  const svg = (inner, s = 28) => `<svg viewBox="0 0 24 24" width="${s}" height="${s}" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${inner}</svg>`;
  const IC = {
    tv: '<rect x="2" y="7" width="20" height="15" rx="2"/><polyline points="17 2 12 7 7 2"/>',
    film: '<rect x="2" y="2" width="20" height="20" rx="2.18"/><path d="M7 2v20M17 2v20M2 12h20M2 7h5M2 17h5M17 17h5M17 7h5"/>',
    series: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="m10 9 5 3-5 3z"/>',
    trophy: '<path d="M6 9H4.5a2.5 2.5 0 0 1 0-5H6M18 9h1.5a2.5 2.5 0 0 0 0-5H18M4 22h16M10 14.66V17c0 .55-.47.98-.97 1.21C7.85 18.75 7 20.24 7 22M14 14.66V17c0 .55.47.98.97 1.21C16.15 18.75 17 20.24 17 22M18 2H6v7a6 6 0 0 0 12 0V2Z"/>',
    play: '<polygon points="6 3 20 12 6 21 6 3" fill="currentColor"/>',
    vol: '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.5 8.5a5 5 0 0 1 0 7M19 5a10 10 0 0 1 0 14"/>',
    mute: '<polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="m22 9-6 6M16 9l6 6"/>'
  };

  Channels.setHide(() => Prefs.get('hideDead') !== false);
  const state = { okSet: new Set(), view: '', live: { title: '', items: [], src: null, q: '', shown: PAGE, loading: false }, player: { list: [], idx: -1, hls: null, timer: null } };

  /* ---------- helpers ---------- */
  const hue = s => { let n = 0; for (const c of s) n = (n * 31 + c.charCodeAt(0)) % 360; return n; };
  const initials = n => (n.replace(/[^\p{L}\p{N} ]/gu, '').trim().split(/\s+/).slice(0, 2).map(w => w[0]).join('') || 'TV').toUpperCase();
  function logoBox(ch, cls = 'logo-box') {
    const mono = () => { const b = h('div', { class: cls + ' mono' }, initials(ch.name)); b.style.background = `linear-gradient(135deg,hsl(${hue(ch.name)} 65% 46%),hsl(${(hue(ch.name) + 40) % 360} 60% 32%))`; return b; };
    const viaDb = m => { Photos.logo(ch.tvgId, ch.name, ch.country).then(u => { if (u && m.isConnected && u !== ch.logo) m.replaceWith(logoBox({ ...ch, logo: u, tvgId: '', name: ch.name, _db: 1 }, cls)); }); return m; };
    if (!ch.logo) return viaDb(mono());
    const box = h('div', { class: cls });
    const img = h('img', { src: ch.logo, alt: '', loading: 'lazy', referrerpolicy: 'no-referrer' });
    img.addEventListener('error', () => { const m = mono(); box.replaceWith(m); if (!ch._db) viaDb(m); }, { once: true });
    box.append(img); return box;
  }
  let toastT;
  function toast(msg) { const t = $('#toast'); t.textContent = msg; t.hidden = false; clearTimeout(toastT); toastT = setTimeout(() => t.hidden = true, 3200); }
  const flagOf = cc => cc ? Channels.flag(cc) : '';

  /* ---------- channel card ---------- */
  function chCard(ch, list, i) {
    const fav = h('span', { class: 'fav' + (Store.isFav(ch.url) ? ' on' : ''), role: 'button', 'aria-label': 'Favorite', tabindex: '-1', on: { click: e => { e.stopPropagation(); const on = Store.toggleFav(ch); fav.classList.toggle('on', on); fav.textContent = on ? '★' : '☆'; Sfx.fav(); if (state.live.src && state.live.src.t === 'fav' && !on) loadSource(state.live.src); } } }, Store.isFav(ch.url) ? '★' : '☆');
    return h('button', { class: 'ch glass', on: { click: () => play(ch, list, i) } },
      h('div', { class: 'top-r' }, logoBox(ch), h('span', { class: 'badge' }, 'LIVE')),
      h('strong', {}, ch.name),
      h('small', {}, [flagOf(ch.country), ch.country ? Channels.nameOf(ch.country) : '', ch.group && ch.group !== 'Undefined' ? '· ' + ch.group : ''].filter(Boolean).join(' ')),
      fav);
  }
  function grid(list, n) { const g = h('div', { class: 'grid' }); list.slice(0, n).forEach((c, i) => g.append(chCard(c, list, i))); return g; }

  /* ---------- PROFILE / AVATAR ---------- */
  const AVATARS = [['#B7FF2A', '#22D3EE'], ['#FF7A18', '#FF3B4E'], ['#7C5CFF', '#22D3EE'], ['#FF4DA6', '#7C5CFF'], ['#34D399', '#3B82F6'], ['#FFC857', '#FF4DA6']];
  const profile = () => Store.get('profile', { name: 'Tayro', av: 0 });
  function avatarEl(size = 46, p = profile()) {
    const [a, b] = AVATARS[p.av % AVATARS.length];
    const e = h('span', { class: 'avatar' }, ((p.name || 'T').trim()[0] || 'T').toUpperCase());
    e.style.cssText = `width:${size}px;height:${size}px;font-size:${Math.round(size * 0.44)}px;background:linear-gradient(135deg,${a},${b})`;
    return e;
  }
  function drawAvatarBtn() { $('#avBtn').replaceChildren(avatarEl(38)); }
  function openProfile() {
    let sel = profile().av;
    const name = h('input', { type: 'text', value: profile().name, maxlength: 20, placeholder: 'Your name' });
    const prev = h('div', { style: 'display:flex;justify-content:center' }, avatarEl(96));
    const opts = h('div', { style: 'display:flex;gap:12px;justify-content:center;flex-wrap:wrap' });
    const drawOpts = () => { prev.replaceChildren(avatarEl(96, { name: name.value, av: sel })); opts.replaceChildren(...AVATARS.map((_, i) => { const b = h('button', { class: 'av-opt' + (i === sel ? ' on' : ''), 'aria-label': 'Avatar ' + (i + 1), on: { click: () => { sel = i; Sfx.click(); drawOpts(); } } }, avatarEl(52, { name: name.value, av: i })); return b; })); };
    name.addEventListener('input', drawOpts); drawOpts();
    showModal(h('div', { class: 'm-body', style: 'align-items:stretch;text-align:center;max-width:520px;margin:0 auto' }, h('h2', {}, 'Your profile'), prev, opts, h('div', { class: 'field' }, name),
      h('button', { class: 'btn pri', style: 'justify-content:center', on: { click: () => { Store.set('profile', { name: name.value.trim() || 'Tayro', av: sel }); drawAvatarBtn(); Sfx.fav(); closeModal(); if (state.view === 'home') render(); } } }, 'Save profile')));
  }

  /* ---------- HOME (everything in one page) ---------- */
  async function playQuick() {
    const rec = Store.recent();
    if (rec.length) return play(rec[0], rec, 0);
    try { const l = await Channels.country('tn'); if (l.length) play(l[0], l, 0); else toast('No channels available right now'); } catch (e) { Sfx.error(); toast('Could not load channels (check your connection)'); }
  }
  function homeRail(title, href, load, mk) {
    const rail = h('div', { class: 'rail' }, ...Array.from({ length: 6 }, () => h('div', { class: 'ch glass skel', style: 'height:150px' })));
    const sec = h('section', { class: 'section' }, h('div', { class: 'row' }, h('h2', { class: 'accent' }, title), href ? h('a', { class: 'link', href }, 'See all →') : null), rail);
    lazy(sec, () => load().then(items => { if (state.view !== 'home') return; if (!items || !items.length) sec.remove(); else rail.replaceChildren(...mk(items)); }).catch(() => sec.remove()));
    return sec;
  }
  const chRail = items => items.slice(0, 24).map((c, i) => chCard(c, items, i));
  const posterRail = kind => r => (r.results || []).filter(x => x.poster_path).slice(0, 20).map(i => poster(i, kind));

  /* ---------- HOME LAUNCHER (big animated tiles, TV-remote friendly) ---------- */
  const GEAR = '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06A1.65 1.65 0 0 0 4.68 15a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06A1.65 1.65 0 0 0 9 4.68a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06A1.65 1.65 0 0 0 19.4 9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>';
  function openSrc(src) { state.live.src = src; if (location.hash === '#live') render(); else location.hash = '#live'; }
  const AR_CODES = ['eg', 'sa', 'ae', 'qa', 'kw', 'jo', 'lb', 'iq', 'sy', 'ps', 'sd', 'ye', 'om', 'bh'];
  const TILES = [
    { id: 'live', label: 'Live TV', sub: 'Tunisia + world', art: 'live', go: () => openSrc({ t: 'country', id: 'tn' }) },
    { id: 'films', label: 'Films', sub: 'Trailers & stars', art: 'films', go: () => { location.hash = '#movies'; } },
    { id: 'series', label: 'Séries', sub: 'Binge-worthy', art: 'series', go: () => { location.hash = '#series'; } },
    { id: 'sports', label: 'Sports', sub: 'beIN & football', art: 'sports', go: () => { location.hash = '#sports'; } },
    { id: 'tunisia', label: 'Tunisia', sub: 'Watania · Hannibal · Nessma', art: 'tunisia', go: () => openSrc({ t: 'country', id: 'tn' }) },
    { id: 'france', label: 'France', sub: 'French HD', art: 'france', go: () => openSrc({ t: 'country', id: 'fr' }) },
    { id: 'maghreb', label: 'Maghreb', sub: 'TN · DZ · MA · LY', art: 'maghreb', go: () => openSrc({ t: 'multi', id: 'maghreb', codes: ['tn', 'dz', 'ma', 'ly', 'mr'] }) },
    { id: 'arabic', label: 'Arabic', sub: 'Gulf · Levant · Egypt', art: 'arabic', go: () => openSrc({ t: 'multi', id: 'arabic', codes: AR_CODES }) },
    { id: 'kids', label: 'Cartoons', sub: 'Kids & family', art: 'kids', go: () => openSrc({ t: 'cat', id: 'kids' }) },
    { id: 'settings', label: 'Settings', sub: 'Themes · speed test', art: 'settings', go: () => { location.hash = '#settings'; } }
  ];
  const flagImg = (cc, w = 28) => { const i = h('img', { class: 'flag', src: `https://flagcdn.com/w80/${cc}.png`, alt: cc.toUpperCase(), width: w, loading: 'lazy', referrerpolicy: 'no-referrer' }); i.addEventListener('error', () => i.replaceWith(h('span', { class: 'flag-emo' }, Channels.flag(cc))), { once: true }); return i; };
  const flagRow = list => h('div', { class: 'flag-row' }, list.map(cc => flagImg(cc, 30)));
  const TILE_PHOTOS = {
    sports: ['Stade Olympique de Radès', 'Association football', 'FIFA World Cup', 'Camp Nou'],
    maghreb: ['Sidi Bou Said', 'Medina of Tunis', 'Amphitheatre of El Jem', 'Carthage'],
    arabic: ['Burj Khalifa', 'Giza pyramid complex', 'Sheikh Zayed Grand Mosque', 'Petra'],
    france: ['Eiffel Tower', 'Arc de Triomphe', 'Louvre', 'Mont-Saint-Michel'],
    tunisia: ['Sidi Bou Said', 'Medina of Tunis', 'Amphitheatre of El Jem', 'Carthage', 'Djerba'],
    films: ['Hollywood Sign', 'Cannes Film Festival'],
    series: ['Television', 'Streaming media']
  };
  function slideshow(a, urls) {
    if (!urls.length) return;
    a.classList.add('has-photo');
    const imgs = urls.map((u, i) => h('img', { class: 'slide' + (i === 0 ? ' on' : ''), src: u, alt: '', loading: 'lazy', referrerpolicy: 'no-referrer' }));
    a.prepend(...imgs); let i = 0;
    if (imgs.length < 2) return;
    const t = setInterval(() => { if (!a.isConnected) { clearInterval(t); return; } imgs[i].classList.remove('on'); i = (i + 1) % imgs.length; imgs[i].classList.add('on'); }, 3400);
  }
  function tileArt(t) {
    const a = h('div', { class: 'l-art art-' + t.art });
    if (t.art === 'live') {
      if (Prefs.get('video')) { const v = h('video', { src: 'img/hero.mp4', autoplay: true, muted: true, loop: true, playsinline: true, 'aria-hidden': 'true', tabindex: '-1' }); v.muted = true; a.append(v); setTimeout(() => v.play().catch(() => {}), 0); }
      a.append(h('span', { class: 'live-pill' }, 'LIVE'));
    }
    else if (t.art === 'films' || t.art === 'series') {
      a.append(h('span', { class: 'art-ic', html: svg(IC[t.art === 'films' ? 'film' : 'series'], 72) }));
      const kind = t.art === 'films' ? 'movie' : 'tv';
      if (TMDB.key()) TMDB.get('/trending/' + kind + '/week').then(r => { const its = (r.results || []).filter(x => x.poster_path); a.__ids = its.map(x => x.id); slideshow(a, its.slice(0, 8).map(x => TMDB.img(x.poster_path, 'w500'))); }).catch(() => Photos.wikiMany(TILE_PHOTOS[t.art]).then(u => slideshow(a, u)));
      else Photos.wikiMany(TILE_PHOTOS[t.art]).then(u => slideshow(a, u));
    }
    else if (t.art === 'sports') { a.append(h('span', { class: 'pitch' }), h('span', { class: 'ball' }, '⚽')); Photos.wikiMany(TILE_PHOTOS.sports).then(u => slideshow(a, u)); }
    else if (t.art === 'tunisia' || t.art === 'france') {
      if (Prefs.get('video')) { const v = h('video', { class: 'flagvid', src: 'img/' + t.art + '.mp4', autoplay: true, muted: true, loop: true, playsinline: true, 'aria-hidden': 'true', tabindex: '-1' }); v.muted = true; a.append(v); setTimeout(() => v.play().catch(() => {}), 0); }
      a.append(h('span', { class: 'flag-badge' }, flagImg(t.art === 'tunisia' ? 'tn' : 'fr', 54)));
      Photos.wikiMany(TILE_PHOTOS[t.art]).then(u => slideshow(a, u));
    }
    else if (t.art === 'maghreb') { a.append(h('span', { class: 'crescent' }, '☪'), flagRow(['tn', 'dz', 'ma', 'ly'])); Photos.wikiMany(TILE_PHOTOS.maghreb).then(u => slideshow(a, u)); }
    else if (t.art === 'arabic') { a.append(h('span', { class: 'ar-word' }, 'عربي'), flagRow(['sa', 'ae', 'eg', 'qa'])); Photos.wikiMany(TILE_PHOTOS.arabic).then(u => slideshow(a, u)); }
    else if (t.art === 'kids') ['🧸', '🎈', '🦁', '🚀', '🦄'].forEach((e, i) => { const s = h('span', { class: 'float' }, e); s.style.cssText = `left:${8 + i * 19}%;animation-delay:${i * -1.3}s`; a.append(s); });
    else if (t.art === 'settings') {
      if (Prefs.get('video')) { const v = h('video', { class: 'flagvid', src: 'img/settings.mp4', autoplay: true, muted: true, loop: true, playsinline: true, 'aria-hidden': 'true', tabindex: '-1' }); v.muted = true; a.append(v); setTimeout(() => v.play().catch(() => {}), 0); }
      else a.append(h('span', { class: 'gear', html: svg(GEAR, 110) }));
    }
    return a;
  }
  // preview video inside the focused tile (trailer for films/series, stadium clip for sports)
  let previewT;
  function previewFocus(el, t) {
    document.querySelectorAll('.l-art .pv').forEach(x => x.remove());
    clearTimeout(previewT);
    if (!Prefs.get('video')) return;
    const art = el.querySelector('.l-art');
    if (t.art === 'sports') { previewT = setTimeout(() => { const v = h('video', { class: 'pv', src: 'img/hero.mp4', autoplay: true, muted: true, loop: true, playsinline: true }); v.muted = true; art.append(v); v.play().catch(() => {}); }, 500); }
    else if ((t.art === 'films' || t.art === 'series') && TMDB.key()) {
      previewT = setTimeout(async () => {
        try {
          const kind = t.art === 'films' ? 'movie' : 'tv';
          const ids = art.__ids || ((await TMDB.get('/trending/' + kind + '/week')).results || []).map(x => x.id);
          for (const id of ids.slice(0, 6)) {
            const key = TMDB.trailerKey(await TMDB.details(kind, id));
            if (!key || !el.classList.contains('focus')) { if (!el.classList.contains('focus')) return; continue; }
            art.append(h('iframe', { class: 'pv', src: `https://www.youtube-nocookie.com/embed/${key}?autoplay=1&mute=1&controls=0&loop=1&playlist=${key}&modestbranding=1&playsinline=1&rel=0`, allow: 'autoplay; encrypted-media', tabindex: '-1', title: 'Preview' })); return;
          }
        } catch (e) {}
      }, 900);
    }
  }
  function particles(canvas) {
    if (!Prefs.get('anim') || matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const c = canvas.getContext('2d'); let w, hh, dots = [];
    const fit = () => { w = canvas.width = canvas.clientWidth; hh = canvas.height = canvas.clientHeight; dots = Array.from({ length: Math.round(w / 22) }, () => ({ x: Math.random() * w, y: Math.random() * hh, r: Math.random() * 2 + .4, s: Math.random() * .4 + .1, a: Math.random() })); };
    fit(); new ResizeObserver(fit).observe(canvas);
    (function loop() { if (!canvas.isConnected) return; c.clearRect(0, 0, w, hh); for (const d of dots) { d.y -= d.s; d.a += .01; if (d.y < -5) { d.y = hh + 5; d.x = Math.random() * w; } c.globalAlpha = .25 + .5 * Math.abs(Math.sin(d.a)); c.fillStyle = '#d8ccff'; c.beginPath(); c.arc(d.x, d.y, d.r, 0, 6.283); c.fill(); } requestAnimationFrame(loop); })();
  }
  function launcher() {
    const grid = Prefs.get('layout') === 'grid';
    let idx = grid ? 0 : 3;
    const stage = h('div', { class: 'l-stage' + (grid ? ' gridm' : '') });
    const tiles = TILES.map((t, i) => h('button', { class: 'l-tile', 'data-id': t.id, style: grid ? 'grid-area:' + t.id : null, 'aria-label': t.label, on: { mouseenter: () => focusTile(i), click: () => { focusTile(i, true); Sfx.open(); t.go(); } } }, tileArt(t), h('span', { class: 'l-play', html: svg(IC.play, 26) }), h('div', { class: 'l-label' }, t.label, h('small', {}, t.sub))));
    function focusTile(i, center) {
      idx = Math.max(0, Math.min(TILES.length - 1, i));
      tiles.forEach((el, k) => { el.classList.toggle('focus', k === idx); el.classList.toggle('adj', Math.abs(k - idx) === 1); });
      previewFocus(tiles[idx], TILES[idx]);
      if (center && !grid) { const el = tiles[idx]; stage.scrollTo({ left: el.offsetLeft - stage.clientWidth / 2 + el.offsetWidth / 2, behavior: 'smooth' }); }
    }
    stage.append(...tiles);
    const time = h('b', {}, ''), date = h('span', {}, '');
    const tick = () => { if (!time.isConnected) return; const d = new Date(); time.textContent = d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }); date.textContent = d.toLocaleDateString([], { weekday: 'long', day: 'numeric', month: 'long' }); setTimeout(tick, 20000); };
    const canvas = h('canvas', { 'aria-hidden': 'true' });
    const rec = Store.recent();
    const box = h('section', { class: 'launcher', 'aria-label': 'Main menu' }, h('div', { class: 'aurora' }), canvas,
      h('div', { class: 'l-top' },
        h('div', { class: 'l-brand' }, h('span', { class: 'mark' }, h('span', { html: svg(IC.play, 22) })), h('div', {}, h('b', {}, 'TAYRO PRO'), h('small', {}, 'NEXT LEVEL IPTV'))),
        h('button', { class: 'l-trailer', 'aria-label': 'Watch the TAYRO trailer', on: { click: openTrailer } }, h('span', { html: svg(IC.play, 18) }), 'Watch trailer'),
        h('div', { class: 'l-clock' }, time, date, h('em', {}, 'TAYRO TV PRO · v3.5'))),
      stage,
      h('div', { class: 'l-ticker', 'aria-hidden': 'true' }, h('span', {}, 'Info: Tunisian & world TV  •  beIN Sports  •  Films, Séries & trailers  •  Best actors  •  Press / to search  •  ← ↑ → ↓ to move, Enter to open, Back to close  •  Settings: themes, speed test, M3U8  •  Enjoy TAYRO TV PRO  •  ')),
      h('div', { class: 'l-bot' },
        h('button', { class: 'l-link', on: { click: openProfile } }, avatarEl(30), profile().name),
        h('button', { class: 'btn fire', on: { click: playQuick } }, h('span', { html: svg(IC.play, 20) }), rec.length ? 'Resume watching' : 'Play live now'),
        h('button', { class: 'l-link', on: { click: () => toast('TAYRO PRO · ← → to browse · Enter to open · / to search') } }, 'ⓘ About')));
    requestAnimationFrame(() => { tick(); particles(canvas); focusTile(idx, true); stage.scrollLeft = tiles[idx].offsetLeft - stage.clientWidth / 2 + tiles[idx].offsetWidth / 2; });
    box.__nav = dir => {
      if (!grid) { const n = idx + (dir === 'r' ? 1 : dir === 'l' ? -1 : 0); if (n === idx || n < 0 || n >= TILES.length) return false; focusTile(n, true); Sfx.hover(); return true; }
      const rc = tiles.map(el => el.getBoundingClientRect()), cur = rc[idx], cx = cur.left + cur.width / 2, cy = cur.top + cur.height / 2;
      let best = -1, bd = 1e9;
      rc.forEach((r, k) => { if (k === idx) return; const x = r.left + r.width / 2 - cx, y = r.top + r.height / 2 - cy; const ok = dir === 'r' ? x > 8 && Math.abs(y) <= Math.abs(x) * 2.4 : dir === 'l' ? x < -8 && Math.abs(y) <= Math.abs(x) * 2.4 : dir === 'd' ? y > 8 && Math.abs(x) <= Math.abs(y) * 2.4 : y < -8 && Math.abs(x) <= Math.abs(y) * 2.4; if (ok) { const ov = (dir === 'u' || dir === 'd') ? Math.min(r.right, cur.right) - Math.max(r.left, cur.left) : Math.min(r.bottom, cur.bottom) - Math.max(r.top, cur.top); const d = Math.hypot(x, y) * (ov > 8 ? 1 : 3); if (d < bd) { bd = d; best = k; } } });
      if (best < 0) return false; focusTile(best, false); Sfx.hover(); return true;
    };
    box.__open = () => tiles[idx].click();
    return box;
  }
  document.addEventListener('keydown', e => {
    if (state.view !== 'home' || !$('#modal').hidden || !$('#player').hidden || /INPUT|SELECT|TEXTAREA/.test(document.activeElement.tagName)) return;
    const box = $('.launcher'); if (!box) return;
    const dirs = { ArrowRight: 'r', ArrowLeft: 'l', ArrowDown: 'd', ArrowUp: 'u' };
    if (dirs[e.key]) { if (box.__nav(dirs[e.key])) e.preventDefault(); }
    else if (e.key === 'Enter' && document.activeElement === document.body) box.__open();
  });

  function openTrailer() {
    Sfx.trailer();
    const v = h('video', { src: 'img/trailer.mp4', controls: true, autoplay: true, playsinline: true, style: 'width:100%;border-radius:18px;background:#000;display:block' });
    showModal(h('div', { class: 'm-body' }, h('h2', { style: 'margin-bottom:12px' }, 'TAYRO TV PRO · Trailer'), v));
    $('#modalCard').classList.add('wide'); v.play().catch(() => {});
    const o = new MutationObserver(() => { if ($('#modal').hidden) { try { v.pause(); } catch (e) {} $('#modalCard').classList.remove('wide'); o.disconnect(); } }); o.observe($('#modal'), { attributes: true, attributeFilter: ['hidden'] });
  }
  function viewHome() {
    const rec = Store.recent(), fav = Store.favs();
    put(app, launcher(),
      rec.length ? h('section', { class: 'section' }, h('div', { class: 'row' }, h('h2', { class: 'accent' }, '🕘 Continue watching')), h('div', { class: 'rail' }, chRail(rec))) : null,
      fav.length ? h('section', { class: 'section' }, h('div', { class: 'row' }, h('h2', { class: 'accent' }, '⭐ Your favorites')), h('div', { class: 'rail' }, chRail(fav))) : null,
      homeRail('🇹🇳 Live now in Tunisia', '#live', () => Channels.country('tn'), chRail),
      homeRail('⚽ beIN & Sports', '#sports', () => Channels.category('sports').then(l => [...l.filter(c => /bein/i.test(c.name)), ...l.filter(c => !/bein/i.test(c.name))]), chRail));
    if (TMDB.key()) {
      put(app,
        homeRail('🔥 Trending movies', '#movies', () => TMDB.get('/trending/movie/week'), posterRail('movie')),
        homeRail('📺 Trending series', '#series', () => TMDB.get('/trending/tv/week'), posterRail('tv')),
        homeRail('⭐ Best actors', '#movies', () => TMDB.popularActors(), r => r.results.filter(a => a.profile_path).slice(0, 20).map(actorCard)));
    } else put(app, wkRail('🎬 Best movies', WK.films, 'film'), wkRail('📺 Top series', WK.series, 'tv'), wkRail('⭐ Best actors', WK.actors.concat(WK.arab.slice(0, 8)), 'actor'), noKey());
    put(app,
      homeRail('📰 World news', '#live', () => Channels.category('news'), chRail),
      homeRail('🎬 Movie channels', '#live', () => Channels.category('movies'), chRail),
      homeRail('🧸 Kids', '#live', () => Channels.category('kids'), chRail));
  }

  /* ---------- LIVE ---------- */
  function viewLive(param) {
    const L = state.live;
    const side = h('aside', { class: 'side glass' });
    const main = h('div', {});
    const btn = (label, src, extra) => { const on = L.src && L.src.t === src.t && L.src.id === src.id; return h('button', { class: on ? 'on' : '', 'data-k': src.t + ':' + (src.id || ''), on: { click: () => loadSource(src) } }, h('span', {}, label), extra ? h('small', {}, extra) : null); };
    const cInput = h('input', { type: 'search', placeholder: 'Find a country…' });
    const cList = h('div', {});
    const drawCountries = () => { const q = cInput.value.toLowerCase(); cList.replaceChildren(...Channels.COUNTRIES.filter(c => !q || c.en.toLowerCase().includes(q) || c.ar.includes(q)).map(c => btn(`${c.flag}  ${c.en}`, { t: 'country', id: c.code }))); };
    cInput.addEventListener('input', drawCountries); drawCountries();
    side.append(
      h('h4', {}, 'MY CHANNELS'), btn('⭐ Favorites', { t: 'fav' }, String(Store.favs().length)), btn('🕘 Recently watched', { t: 'recent' }),
      h('h4', {}, 'FEATURED'), btn('🇹🇳 Tunisia', { t: 'country', id: 'tn' }), btn('⚽ beIN & Sports', { t: 'cat', id: 'sports' }),
      h('h4', {}, 'WORLD PLAYLISTS'), ...Channels.WORLD.map(w => btn(w.name, { t: 'url', id: w.url }, w.note)),
      h('h4', {}, 'CATEGORIES'), ...Channels.CATEGORIES.filter(c => c !== 'sports').map(c => btn(c[0].toUpperCase() + c.slice(1), { t: 'cat', id: c })),
      h('h4', {}, 'COUNTRIES (WORLD)'), cInput, cList);
    put(app, h('div', { class: 'row' }, h('div', {}, h('h1', { class: 'view-title' }, 'Live TV'), h('p', { class: 'sub', id: 'liveSub' }, ''))),
      h('div', { class: 'live-layout' }, side, main));
    main.id = 'liveMain';
    if (!L.src) L.src = { t: 'country', id: 'tn' };
    loadSource(L.src);
  }

  async function loadSource(src) {
    const L = state.live; L.src = src; L.q = ''; L.group = ''; L.shown = PAGE; L.loading = true;
    const q = $('#q'); if (q && state.view === 'live') q.value = '';
    document.querySelectorAll('.side button').forEach(b => b.classList.toggle('on', b.dataset.k === src.t + ':' + (src.id || '')));
    const main = $('#liveMain'); if (!main) return;
    main.replaceChildren(h('div', { class: 'grid' }, ...Array.from({ length: 6 }, () => h('div', { class: 'ch glass skel', style: 'height:150px' }))));
    try {
      let items = [];
      if (src.t === 'fav') items = Store.favs();
      else if (src.t === 'recent') items = Store.recent();
      else if (src.t === 'country') items = await Channels.country(src.id);
      else if (src.t === 'cat') items = await Channels.category(src.id);
      else if (src.t === 'custom') items = src.items;
      else if (src.t === 'url') items = await Channels.custom(src.id);
      else if (src.t === 'multi') items = await Channels.multi(src.codes);
      L.items = items;
      L.title = src.t === 'multi' ? src.id : src.t === 'url' ? (Channels.WORLD.find(w => w.url === src.id) || { name: 'Playlist' }).name : src.t === 'country' ? Channels.nameOf(src.id) : src.t === 'cat' ? src.id : src.t === 'fav' ? 'Favorites' : src.t === 'recent' ? 'Recently watched' : 'My playlist';
    } catch (e) { L.items = []; main.replaceChildren(h('div', { class: 'empty glass' }, 'Could not load this list. Check your connection and try again.')); L.loading = false; return; }
    L.loading = false; drawLive();
  }

  function drawLive() {
    const L = state.live, main = $('#liveMain'); if (!main) return;
    const q = L.q.toLowerCase();
    let list = q ? L.items.filter(c => (c.name + ' ' + (c.group || '')).toLowerCase().includes(q)) : L.items;
    const gc = {}; L.items.forEach(c => { if (c.group) gc[c.group] = (gc[c.group] || 0) + 1; });
    const groups = Object.entries(gc).sort((a, b) => b[1] - a[1]).slice(0, 80);
    if (L.group && !gc[L.group]) L.group = '';
    if (L.group) list = list.filter(c => c.group === L.group);
    const sub = $('#liveSub'); if (sub) sub.textContent = `${list.length} channels · ${L.title}`;
    if (L.logoOnly) list = list.filter(c => c.logo);
    main.replaceChildren();
    const dead = Channels.deadCount();
    const scanBtn = h('button', { class: 'chip', on: { click: () => scanLive(list, scanBtn) } }, '🩺 Check streams');
    main.append(h('div', { class: 'tools-row' },
      h('button', { class: 'chip' + (L.logoOnly ? ' on' : ''), on: { click: () => { L.logoOnly = !L.logoOnly; L.shown = PAGE; Sfx.click(); drawLive(); } } }, '🖼 With logo only'),
      h('button', { class: 'chip' + (Prefs.get('hideDead') ? ' on' : ''), on: { click: () => { Prefs.set('hideDead', !Prefs.get('hideDead')); Sfx.click(); loadSource(L.src); } } }, `🚫 Hide dead${dead ? ' (' + dead + ')' : ''}`),
      scanBtn));
    if (L.items.length > 150 && groups.length > 1) { const sel = h('select', { class: 'grp glass', on: { change: () => { L.group = sel.value; L.shown = PAGE; drawLive(); } } }, h('option', { value: '' }, 'All groups'), ...groups.map(([g, n]) => h('option', { value: g, selected: g === L.group }, `${g} (${n})`))); main.append(sel); }
    if (!list.length) { main.append(h('div', { class: 'empty glass' }, L.src.t === 'fav' ? 'No favorites yet - tap the ☆ on any channel.' : L.src.t === 'recent' ? 'Nothing watched yet.' : 'No channels found.')); return; }
    main.append(grid(list, L.shown));
    if (list.length > L.shown) main.append(h('button', { class: 'more glass', on: { click: () => { L.shown += PAGE; drawLive(); } } }, `Show more (${list.length - L.shown})`));
  }

  async function scanLive(list, btn) {
    const todo = list.filter(c => !state.okSet.has(c.url)).slice(0, 160); let done = 0, dead = 0, unk = 0, i = 0; const deadList = [];
    if (!todo.length) { toast('Nothing left to check here'); return; }
    btn.disabled = true;
    const work = async () => { while (i < todo.length) { const c = todo[i++]; const r = await Channels.probe(c.url); if (r === 'dead') { if (!(c.alts || []).length) { deadList.push(c.url); dead++; } } else if (r === 'ok') state.okSet.add(c.url); else unk++; btn.textContent = `🩺 Checking ${++done}/${todo.length}`; } };
    await Promise.all(Array.from({ length: 8 }, work));
    btn.disabled = false; Sfx.chime();
    if (todo.length > 3 && deadList.length === todo.length) { toast('Every stream failed - probably your connection. Nothing was hidden.'); drawLive(); return; }
    deadList.forEach(u => Channels.markBad(u));
    toast(unk > todo.length / 2 ? 'The browser blocks stream checks (CORS) - the APK / EXE can check. Broken channels are still hidden automatically after you try them.' : `Checked ${todo.length}: ${dead} dead hidden`);
    loadSource(state.live.src);
  }

  /* ---------- SPORTS ---------- */
  async function viewSports() {
    const wrap = h('div', {});
    put(app, h('h1', { class: 'view-title' }, 'Sports & beIN'), h('p', { class: 'sub' }, 'Football, beIN Sports channels and sports TV from around the world.'),
      h('div', { class: 'notice glass' }, h('span', {}, 'ℹ️ beIN Sports is a paid service. Free playlists only include what the providers publish openly. For your own subscription, import your authorized M3U in Settings.'), h('a', { class: 'btn sec', href: '#settings' }, 'Import playlist')),
      wrap);
    put(wrap, h('div', { class: 'grid' }, ...Array.from({ length: 4 }, () => h('div', { class: 'ch glass skel', style: 'height:150px' }))));
    const user = Store.get('userList', []);
    const res = await Promise.allSettled([Channels.category('sports'), Channels.country('qa'), Channels.country('fr'), Channels.country('sa'), Channels.country('tn')]);
    if (state.view !== 'sports') return;
    const all = [...user, ...res.flatMap(r => r.status === 'fulfilled' ? r.value : [])];
    const seen = new Set(), uniq = all.filter(c => !seen.has(c.url) && seen.add(c.url));
    const bein = uniq.filter(c => /bein/i.test(c.name));
    const sports = uniq.filter(c => !/bein/i.test(c.name) && (c.cat === 'sports' || /sport|foot|ligue|liga|premier|eurosport|dazn/i.test(c.name)));
    wrap.replaceChildren();
    const sec = (t, l) => l.length ? h('section', { class: 'section' }, h('div', { class: 'row' }, h('h2', {}, `${t} (${l.length})`)), grid(l, 60)) : null;
    put(wrap, sec('beIN Sports', bein) || h('div', { class: 'empty glass' }, 'No beIN channels found in the free lists. Import your playlist in Settings.'), sec('Sports channels', sports));
  }

  /* ---------- MOVIES / SERIES ---------- */
  /* ---- Works WITHOUT a TMDB key: photos, bios and info from Wikipedia ---- */
  const WK = {
    films: ['The Godfather', 'The Shawshank Redemption', 'Inception', 'The Dark Knight', 'Interstellar', 'Gladiator (2000 film)', 'Titanic (1997 film)', 'Avatar (2009 film)', 'Pulp Fiction', 'Forrest Gump', 'The Matrix', 'Fight Club', 'Casablanca (film)', 'Dune (2021 film)', 'Oppenheimer (film)', 'Joker (2019 film)', 'Parasite (2019 film)', 'The Lion King (1994 film)', 'Avengers: Endgame', 'Top Gun: Maverick', 'The Messenger (1976 film)', 'Hedi (film)', 'The Beauty and the Dogs', 'Bedwin Hacker'],
    series: ['Breaking Bad', 'Game of Thrones', 'Money Heist', 'Peaky Blinders (TV series)', 'Stranger Things', 'The Last of Us (TV series)', 'Squid Game', 'Dark (TV series)', 'Narcos', 'Vikings (TV series)', 'The Witcher (TV series)', 'Prison Break', 'Friends', 'Better Call Saul', 'Sherlock (TV series)', 'House (TV series)', 'Black Mirror', 'Succession (TV series)', 'Lost (TV series)', 'Bab Al-Hara', 'Choufli Hal'],
    actors: ['Leonardo DiCaprio', 'Brad Pitt', 'Morgan Freeman', 'Tom Hanks', 'Robert De Niro', 'Al Pacino', 'Denzel Washington', 'Scarlett Johansson', 'Angelina Jolie', 'Will Smith', 'Johnny Depp', 'Keanu Reeves', 'Tom Cruise', 'Jason Statham', 'Dwayne Johnson', 'Margot Robbie', 'Cillian Murphy', 'Zendaya'],
    arab: ['Hend Sabri', 'Dhafer L\'Abidine', 'Lotfi Abdelli', 'Hichem Rostom', 'Fatma Ben Saïdane', 'Adel Imam', 'Yousra', 'Ahmed Helmy', 'Omar Sharif', 'Nelly Karim', 'Amr Waked', 'Mona Zaki', 'Karim Abdel Aziz', 'Jamel Debbouze', 'Omar Sy', 'Tahar Rahim', 'Marion Cotillard', 'Jean Reno']
  };
  function wkCard(title, kind) {
    const shortT = title.replace(/ \((\d{4} )?(film|TV series)\)$/i, '');
    const b = h('button', { class: kind === 'actor' ? 'actor' : 'poster', on: { click: () => openWiki(title, kind) } });
    if (kind === 'actor') b.append(h('div', { class: 'ph skel' }), h('b', {}, shortT), h('span', {}, ''));
    else b.append(h('div', { class: 'cap' }, h('b', {}, shortT), h('span', {}, '')));
    Photos.summary(title).then(d => {
      if (!d || !d.img) { b.remove(); return; }
      const img = h('img', { src: d.img, alt: shortT, loading: 'lazy', referrerpolicy: 'no-referrer' }); img.addEventListener('error', () => b.remove(), { once: true });
      if (kind === 'actor') { const ph = b.querySelector('.ph'); ph.classList.remove('skel'); ph.append(img); b.querySelector('span').textContent = (d.desc || '').split(',')[0].slice(0, 28); }
      else { b.prepend(img); b.querySelector('.cap span').textContent = (d.desc || '').replace(/^\d{4}\s/, '').slice(0, 34); }
    });
    return b;
  }
  async function openWiki(title, kind) {
    showModal(h('div', { class: 'm-body' }, h('div', { class: 'skel', style: 'height:240px;border-radius:20px' })));
    const d = await Photos.summary(title); if (!d) { closeModal(); toast('Could not load info (check your connection)'); return; }
    const q = encodeURIComponent(d.title + (kind === 'actor' ? '' : ' official trailer'));
    showModal(h('div', {},
      h('div', { class: 'person-head' }, h('div', { class: 'ph' + (kind === 'actor' ? '' : ' film') }, d.big ? h('img', { src: d.big, alt: d.title, referrerpolicy: 'no-referrer' }) : null),
        h('div', {}, h('h2', {}, d.title), h('p', { class: 'sub' }, d.desc))),
      h('div', { class: 'm-body' }, h('p', { class: 'bio' }, d.text || ''),
        h('div', { class: 'btns' },
          kind === 'actor' ? null : h('a', { class: 'btn pri', target: '_blank', rel: 'noopener', href: 'https://www.youtube.com/results?search_query=' + q }, h('span', { html: svg(IC.play, 20) }), 'Watch trailer'),
          d.url ? h('a', { class: 'btn sec', target: '_blank', rel: 'noopener', href: d.url }, 'Wikipedia') : null))));
  }
  function wkRail(title, list, kind, id) {
    const rail = h('div', { class: 'rail' }); const sec = h('section', { class: 'section', id }, h('div', { class: 'row' }, h('h2', {}, title)), rail);
    lazy(sec, () => list.forEach(t => rail.append(wkCard(t, kind))));
    return sec;
  }
  function wkHero(list, label) {
    const hero = h('div', { class: 'hero', style: 'min-height:340px' }, h('div', {}, h('span', { class: 'pill' }, label), h('h1', {}, '…'), h('p', {}, ''), h('div', { class: 'btns' })));
    let i = 0;
    const show = async () => { for (let n = 0; n < list.length; n++) { const t = list[(i + n) % list.length]; const d = await Photos.summary(t); if (d && d.big) { i = (i + n + 1) % list.length; hero.style.backgroundImage = `url(${d.big})`; hero.querySelector('h1').textContent = d.title; hero.querySelector('p').textContent = (d.text || '').slice(0, 220); const bt = hero.querySelector('.btns'); bt.replaceChildren(h('button', { class: 'btn pri', on: { click: () => openWiki(t, 'film') } }, h('span', { html: svg(IC.play, 20) }), 'Info & trailer')); return; } } };
    show(); const iv = setInterval(() => { if (!hero.isConnected) clearInterval(iv); else show(); }, 9000);
    return hero;
  }
  function wkPage(kind) {
    const isTv = kind === 'tv';
    put(app, wkHero(isTv ? WK.series : WK.films, isTv ? 'POPULAR SERIES' : 'ALL-TIME FAVOURITES'),
      wkRail(isTv ? '📺 Top series' : '🎬 Best movies', isTv ? WK.series : WK.films, isTv ? 'tv' : 'film'),
      wkRail('⭐ Best actors', WK.actors, 'actor'), wkRail('🌍 Arab, Tunisian & French stars', WK.arab, 'actor'),
      isTv ? wkRail('🎬 Movies', WK.films, 'film') : wkRail('📺 Series', WK.series, 'tv'),
      noKey());
  }
  function noKey() {
    return h('div', { class: 'notice glass' }, h('span', {}, '🎬 Want live trending lists, genres and real trailers inside the app? Add your free TMDB API key (30 seconds).'), h('a', { class: 'btn pri', href: '#settings' }, 'Add key'));
  }
  function poster(it, kind) {
    const k = it.media_type || kind, title = it.title || it.name || '';
    const year = (it.release_date || it.first_air_date || '').slice(0, 4);
    const b = h('button', { class: 'poster', on: { click: () => openDetail(k, it.id) } },
      it.poster_path ? h('img', { src: TMDB.img(it.poster_path, 'w342'), alt: title, loading: 'lazy' }) : null,
      h('div', { class: 'cap' }, h('b', {}, title), h('span', {}, `${it.vote_average ? '★ ' + it.vote_average.toFixed(1) + ' · ' : ''}${year}`)));
    return b;
  }
  function actorCard(p) {
    return h('button', { class: 'actor', on: { click: () => openPerson(p.id) } },
      h('div', { class: 'ph' }, p.profile_path ? h('img', { src: TMDB.img(p.profile_path, 'w185'), alt: p.name, loading: 'lazy' }) : initials(p.name)),
      h('b', {}, p.name), h('span', {}, p.known_for_department || 'Acting'));
  }
  function lazy(el, fn) {
    if (!('IntersectionObserver' in window)) { fn(); return; }
    const io = new IntersectionObserver(es => { if (es[0].isIntersecting) { io.disconnect(); fn(); } }, { rootMargin: '400px' });
    io.observe(el);
  }
  async function viewMedia(kind) {
    const isTv = kind === 'tv';
    put(app, h('h1', { class: 'view-title' }, isTv ? 'Series' : 'Movies'), h('p', { class: 'sub' }, isTv ? 'Popular, top rated and by genre.' : 'Trailers, best actors and every genre.'));
    if (!TMDB.key()) { wkPage(kind); return; }
    const heroBox = h('div', { class: 'hero skel', style: 'min-height:380px' });
    put(app, heroBox, h('div', { id: 'results' }));
    try {
      const tr = await TMDB.get(`/trending/${kind}/week`);
      if (state.view !== (isTv ? 'series' : 'movies')) return;
      const top = (tr.results || []).find(x => x.backdrop_path) || tr.results[0];
      if (top) {
        const t = top.title || top.name;
        const hero = h('div', { class: 'hero' }, h('div', {}, h('span', { class: 'pill' }, 'TRENDING THIS WEEK'), h('h1', {}, t), h('p', {}, top.overview || ''),
          h('div', { class: 'btns' }, h('button', { class: 'btn pri', on: { click: () => openDetail(kind, top.id, true) } }, h('span', { html: svg(IC.play, 20) }), 'Watch trailer'), h('button', { class: 'btn sec', on: { click: () => openDetail(kind, top.id) } }, 'Details'))));
        if (top.backdrop_path) hero.style.backgroundImage = `url(${TMDB.img(top.backdrop_path, 'w1280')})`;
        heroBox.replaceWith(hero);
      } else heroBox.remove();
    } catch (e) { heroBox.remove(); put(app, apiError(e)); return; }

    // Best actors
    const aRail = h('div', { class: 'rail' }, ...Array.from({ length: 8 }, () => h('div', { class: 'actor' }, h('div', { class: 'ph skel' }))));
    put(app, h('section', { class: 'section' }, h('h2', {}, '⭐ Best actors'), aRail));
    TMDB.popularActors().then(r => aRail.replaceChildren(...r.results.filter(p => p.profile_path).slice(0, 20).map(actorCard))).catch(() => aRail.replaceChildren());

    for (const [title, fn] of TMDB.rails(kind)) {
      const rail = h('div', { class: 'rail' }, ...Array.from({ length: 8 }, () => h('div', { class: 'poster skel' })));
      const sec = h('section', { class: 'section' }, h('h2', {}, title), rail);
      put(app, sec);
      lazy(sec, () => fn().then(r => { const items = (r.results || []).filter(x => x.poster_path); if (!items.length) sec.remove(); else rail.replaceChildren(...items.map(i => poster(i, kind))); }).catch(() => sec.remove()));
    }
  }
  function apiError(e) {
    return h('div', { class: 'notice glass' }, h('span', {}, e.message === 'BAD_KEY' ? '🔑 Your TMDB key was rejected. Check it in Settings.' : '⚠️ Could not reach TMDB. Check your internet connection.'), h('a', { class: 'btn sec', href: '#settings' }, 'Settings'));
  }

  /* ---------- modals ---------- */
  function showModal(content) {
    const m = $('#modal'), c = $('#modalCard'); c.replaceChildren(h('button', { class: 'icon-btn glass m-close', 'aria-label': 'Close', on: { click: closeModal } }, '✕'), content);
    m.hidden = false; document.body.style.overflow = 'hidden'; Sfx.open(); c.scrollTop = 0;
  }
  function closeModal() { const m = $('#modal'); if (m.hidden) return; m.hidden = true; $('#modalCard').replaceChildren(); document.body.style.overflow = ''; Sfx.close(); }
  $('#modal').addEventListener('click', e => { if (e.target.id === 'modal') closeModal(); });

  async function openDetail(kind, id, autoTrailer) {
    if (kind === 'person') return openPerson(id);
    showModal(h('div', { class: 'm-body' }, h('div', { class: 'skel', style: 'height:300px;border-radius:20px' })));
    try {
      const d = await TMDB.details(kind, id);
      const title = d.title || d.name, key = TMDB.trailerKey(d);
      const media = h('div', { class: 'm-media' });
      if (d.backdrop_path) media.style.backgroundImage = `url(${TMDB.img(d.backdrop_path, 'w1280')})`;
      const playTrailer = () => { Sfx.trailer(); media.replaceChildren(h('iframe', { src: `https://www.youtube-nocookie.com/embed/${key}?autoplay=1&rel=0`, allow: 'autoplay; encrypted-media; picture-in-picture; fullscreen', allowfullscreen: true, title: title + ' trailer' })); };
      if (key) media.append(h('button', { class: 'btn pri', on: { click: playTrailer } }, h('span', { html: svg(IC.play, 20) }), 'Play trailer'));
      else media.append(h('span', { class: 'btn sec' }, 'No trailer available'));
      const cast = (d.credits && d.credits.cast || []).filter(p => p.profile_path).slice(0, 16);
      const year = (d.release_date || d.first_air_date || '').slice(0, 4);
      const meta = [year, d.runtime ? d.runtime + ' min' : '', d.number_of_seasons ? d.number_of_seasons + ' season(s)' : '', d.vote_average ? '★ ' + d.vote_average.toFixed(1) : '', ...(d.genres || []).map(g => g.name)].filter(Boolean);
      const body = h('div', { class: 'm-body' }, h('h2', {}, title), d.tagline ? h('p', { class: 'sub' }, d.tagline) : null,
        h('div', { class: 'meta' }, meta.map(m => h('span', {}, m))), h('p', { class: 'bio' }, d.overview || 'No description available.'),
        cast.length ? h('div', {}, h('h3', { style: 'margin:8px 0' }, 'Cast'), h('div', { class: 'rail' }, cast.map(p => h('button', { class: 'actor', on: { click: () => openPerson(p.id) } }, h('div', { class: 'ph' }, h('img', { src: TMDB.img(p.profile_path, 'w185'), alt: p.name, loading: 'lazy' })), h('b', {}, p.name), h('span', {}, p.character || ''))))) : null);
      showModal(h('div', {}, media, body));
      if (autoTrailer && key) playTrailer();
    } catch (e) { closeModal(); toast(e.message === 'BAD_KEY' ? 'TMDB key rejected' : 'Could not load details'); }
  }
  async function openPerson(id) {
    showModal(h('div', { class: 'm-body' }, h('div', { class: 'skel', style: 'height:240px;border-radius:20px' })));
    try {
      const p = await TMDB.person(id);
      const credits = ((p.combined_credits && p.combined_credits.cast) || []).filter(c => c.poster_path && (c.media_type === 'movie' || c.media_type === 'tv'))
        .sort((a, b) => (b.popularity || 0) - (a.popularity || 0));
      const seen = new Set(), top = credits.filter(c => !seen.has(c.id) && seen.add(c.id)).slice(0, 18);
      showModal(h('div', {}, h('div', { class: 'person-head' }, h('div', { class: 'ph' }, p.profile_path ? h('img', { src: TMDB.img(p.profile_path, 'w342'), alt: p.name }) : null),
        h('div', { style: 'display:flex;flex-direction:column;gap:10px' }, h('h2', { style: 'font-size:34px' }, p.name),
          h('div', { class: 'meta' }, [p.known_for_department, p.birthday ? 'Born ' + p.birthday : '', p.place_of_birth].filter(Boolean).map(m => h('span', {}, m))),
          h('p', { class: 'bio' }, (p.biography || 'No biography available.').slice(0, 700) + ((p.biography || '').length > 700 ? '…' : '')))),
        h('div', { class: 'm-body', style: 'padding-top:0' }, h('h3', {}, 'Known for'), h('div', { class: 'rail' }, top.map(c => poster(c, c.media_type))))));
    } catch (e) { closeModal(); toast('Could not load actor'); }
  }

  /* ---------- SETTINGS (iOS style) ---------- */
  const Net = {
    async ping(n = 6) {
      const t = [];
      for (let i = 0; i < n; i++) { const s = performance.now(); try { await fetch('https://speed.cloudflare.com/__down?bytes=0&r=' + Math.random(), { cache: 'no-store' }); t.push(performance.now() - s); } catch (e) {} }
      if (!t.length) throw new Error('offline');
      t.sort((a, b) => a - b); const med = t[Math.floor(t.length / 2)];
      return { ping: Math.round(t[0]), jitter: Math.round(t.slice(1).reduce((a, x, i) => a + Math.abs(x - t[i]), 0) / Math.max(1, t.length - 1)), med };
    },
    async down(tick, ms = 7000) {
      const ctl = new AbortController(), s = performance.now(); let got = 0, mbps = 0;
      try {
        const r = await fetch('https://speed.cloudflare.com/__down?bytes=100000000&r=' + Math.random(), { cache: 'no-store', signal: ctl.signal });
        const rd = r.body.getReader();
        for (;;) { const { done, value } = await rd.read(); if (done) break; got += value.length; const dt = (performance.now() - s) / 1000; if (dt > 0.5) { mbps = got * 8 / dt / 1e6; tick(mbps); } if (performance.now() - s > ms) { ctl.abort(); break; } }
      } catch (e) { if (!got) throw e; }
      return mbps;
    },
    async up(tick) {
      const blob = new Blob([new Uint8Array(3000000)]), s = performance.now();
      await fetch('https://speed.cloudflare.com/__up', { method: 'POST', body: blob });
      const v = 3e6 * 8 / ((performance.now() - s) / 1000) / 1e6; tick(v); return v;
    }
  };

  function viewSettings() {
    const ico = (bg, g) => h('span', { class: 'ios-ic', style: 'background:' + bg }, g);
    const row = (bg, g, label, ctrl, sub, onClick) => h('div', { class: 'ios-row' + (onClick ? ' tap' : ''), on: onClick ? { click: onClick } : {} }, ico(bg, g), h('div', { class: 'ios-t' }, h('b', {}, label), sub ? h('small', {}, sub) : null), ctrl ? h('div', { class: 'ios-c' }, ctrl) : null);
    const group = (title, foot, ...rows) => h('section', { class: 'ios-sec' }, title ? h('h4', {}, title) : null, h('div', { class: 'ios-group' }, rows), foot ? h('p', { class: 'ios-foot' }, foot) : null);
    const sw = (key, after) => { const i = h('input', { type: 'checkbox', checked: !!Prefs.get(key) }); i.addEventListener('change', () => { Prefs.set(key, i.checked); Sfx.click(); if (after) after(); }); return h('label', { class: 'switch' }, i, h('span', {})); };
    const seg = (opts, key, after) => { const box = h('div', { class: 'seg' }); const draw = () => box.replaceChildren(...opts.map(([v, l]) => h('button', { class: Prefs.get(key) === v ? 'on' : '', on: { click: () => { Prefs.set(key, v); Sfx.click(); draw(); if (after) after(); } } }, l))); draw(); return box; };
    const full = (...c) => h('div', { class: 'ios-row col' }, ...c);

    // theme cards
    const THEMES = [['dark', 'Dark', '#0B1220', '#B7FF2A'], ['amoled', 'AMOLED', '#000', '#22D3EE'], ['midnight', 'Midnight', '#0A1B4D', '#7CB2FF'], ['purple', 'Purple', '#2A0E7A', '#FF5CA8'], ['light', 'Light', '#F2F2F7', '#007AFF']];
    const themeBox = h('div', { class: 'themes' });
    const drawThemes = () => themeBox.replaceChildren(...THEMES.map(([id, n, bg, ac]) => { const b = h('button', { class: 'theme-card' + (Prefs.get('theme') === id ? ' on' : ''), on: { click: () => { Prefs.set('theme', id); Sfx.click(); drawThemes(); } } }, h('span', { class: 'tc-prev', style: `background:${bg}` }, h('i', { style: `background:${ac}` }), h('i', { style: 'background:rgba(255,255,255,.35);width:60%' })), n); return b; }));
    drawThemes();
    const ACCENTS = ['#B7FF2A', '#22D3EE', '#FF5CA8', '#FF9F0A', '#7C9CFF', '#30D158', '#FF453A', '#BF5AF2'];
    const accBox = h('div', { class: 'dots' });
    const drawAcc = () => accBox.replaceChildren(...ACCENTS.map(c => h('button', { class: 'dot' + (Prefs.get('accent') === c ? ' on' : ''), 'aria-label': c, style: 'background:' + c, on: { click: () => { Prefs.set('accent', c); Sfx.click(); drawAcc(); } } })));
    drawAcc();
    const wallSel = h('select', { on: { change: e => Prefs.set('wall', e.target.value) } }, ...Prefs.WALLS.map(w => h('option', { value: w, selected: Prefs.get('wall') === w }, w)));

    // speed test
    const arc = '<svg viewBox="0 0 120 70" width="260"><path d="M10 62 A50 50 0 0 1 110 62" class="g-bg"/><path d="M10 62 A50 50 0 0 1 110 62" class="g-fg" stroke-dasharray="157" stroke-dashoffset="157"/></svg>';
    const gauge = h('div', { class: 'gauge', html: arc });
    const gv = h('b', {}, '--'), gl = h('small', {}, 'Mbps');
    gauge.append(h('div', { class: 'g-num' }, gv, gl));
    const setG = v => { gv.textContent = v.toFixed(1); gauge.querySelector('.g-fg').style.strokeDashoffset = String(157 * (1 - Math.min(1, v / 150))); };
    const stat = (l) => { const v = h('b', {}, '--'); return [h('div', { class: 'st' }, h('small', {}, l), v), v]; };
    const [sPing, vPing] = stat('Ping (ms)'), [sJit, vJit] = stat('Jitter (ms)'), [sDown, vDown] = stat('Download'), [sUp, vUp] = stat('Upload');
    const verdict = h('p', { class: 'verdict' }, 'Tap Start to test your internet speed.');
    const cn = navigator.connection;
    const info = cn ? [cn.type, cn.effectiveType, cn.downlink ? '~' + cn.downlink + ' Mbps reported' : '', cn.saveData ? 'data saver ON' : ''].filter(Boolean).join(' · ') : 'Connection details are not available in this browser';
    const goBtn = h('button', { class: 'btn pri', style: 'justify-content:center' }, 'Start test');
    goBtn.addEventListener('click', async () => {
      goBtn.disabled = true; goBtn.textContent = 'Testing…'; [vPing, vJit, vDown, vUp].forEach(x => x.textContent = '--'); setG(0); verdict.textContent = 'Measuring latency…';
      try {
        const p = await Net.ping(); vPing.textContent = p.ping; vJit.textContent = p.jitter;
        verdict.textContent = 'Measuring download…'; const d = await Net.down(setG); setG(d); vDown.textContent = d.toFixed(1) + ' Mbps';
        verdict.textContent = 'Measuring upload…'; try { const u = await Net.up(() => {}); vUp.textContent = u.toFixed(1) + ' Mbps'; } catch (e) { vUp.textContent = 'n/a'; }
        const q = d < 3 ? '⚠️ Too slow for most streams - expect buffering. Try 5 GHz Wi-Fi or an Ethernet cable.' : d < 8 ? '📺 OK for SD / basic HD channels.' : d < 25 ? '✅ Great for Full HD channels and movies.' : '🚀 Excellent - 4K and multiple streams are fine.';
        verdict.textContent = q + (p.ping > 150 ? ' High latency detected (' + p.ping + ' ms).' : '');
        Sfx.fav();
      } catch (e) { verdict.textContent = '❌ Test failed - you may be offline or the test server is blocked.'; Sfx.error(); }
      goBtn.disabled = false; goBtn.textContent = 'Test again';
    });

    // content inputs
    const keyIn = h('input', { type: 'password', placeholder: 'TMDB API key or Read Access Token', value: Store.get('tmdbKey', '') });
    const lang = h('select', {}, ...[['en-US', 'English'], ['fr-FR', 'Français'], ['ar', 'العربية']].map(([v, l]) => h('option', { value: v, selected: Store.get('lang', 'en-US') === v }, l)));
    const url = h('input', { type: 'url', placeholder: 'https://…/list.m3u or .m3u8' });
    const file = h('input', { type: 'file', accept: '.m3u,.m3u8,.txt', hidden: true });
    const sUrl = h('input', { type: 'url', placeholder: 'https://…/stream.m3u8 (or .mp4)' });
    const sName = h('input', { type: 'text', placeholder: 'Name (optional)' });
    const mkCh = () => { const u = sUrl.value.trim(); if (!/^https?:\/\//i.test(u)) { Sfx.error(); toast('Enter a valid http(s) link'); return null; } return { name: sName.value.trim() || 'My stream', logo: '', url: u, group: 'My streams', country: '', cat: 'general' }; };
    const addList = items => { const old = Store.get('userList', []); const seen = new Set(old.map(c => c.url)); const merged = [...items.filter(c => !seen.has(c.url)), ...old].slice(0, 5000); Store.set('userList', merged); state.live.src = { t: 'custom', items: merged }; toast(`Imported ${items.length} channel(s)`); location.hash = '#live'; };
    file.addEventListener('change', async () => { const f = file.files[0]; if (f) addList(await Channels.fromText(await f.text())); });
    const p = profile();

    put(app, h('h1', { class: 'view-title' }, 'Settings'),
      h('div', { class: 'ios' },
        group('', '', h('div', { class: 'ios-row tap prof', on: { click: openProfile } }, avatarEl(60), h('div', { class: 'ios-t' }, h('b', { style: 'font-size:22px' }, p.name), h('small', {}, 'Profile & avatar')), h('span', { class: 'chev' }, '›'))),
        group('Appearance', 'Themes, colors and background apply instantly.',
          full(h('b', {}, 'Theme'), themeBox),
          row('#5E5CE6', '🎨', 'Accent color', accBox),
          row('#0A84FF', '🖼', 'Background', seg([['aurora', 'Aurora'], ['gradient', 'Gradient'], ['photo', 'Photo'], ['solid', 'Solid']], 'bg', () => render())),
          Prefs.get('bg') === 'photo' ? row('#30B0C7', '📍', 'Wallpaper photo', wallSel, 'From Wikipedia') : null,
          row('#FF9F0A', '🔠', 'Interface size', seg([[0.9, 'S'], [1, 'M'], [1.15, 'L'], [1.3, 'XL']], 'zoom'), 'Bigger is better on a TV'),
          row('#5E5CE6', '▤', 'Home layout', seg([['grid', 'Grid'], ['carousel', 'Carousel']], 'layout', () => render())),
          row('#BF5AF2', '▦', 'Tile size', seg([[0.85, 'S'], [1, 'M'], [1.15, 'L']], 'tile')),
          row('#FF375F', '✨', 'Animations', sw('anim', () => render())),
          row('#34C759', '▶️', 'Video previews', sw('video', () => render()), 'Play video inside the tiles')),
        group('Sound', '',
          row('#FF453A', '🔊', 'Sound effects', (() => { const i = h('input', { type: 'checkbox', checked: Sfx.on }); i.addEventListener('change', () => { Sfx.setOn(i.checked); }); return h('label', { class: 'switch' }, i, h('span', {})); })()),
          row('#FF9F0A', '🎚', 'Volume', (() => { const v = h('input', { type: 'range', min: 0, max: 1, step: 0.05, value: Sfx.vol }); v.addEventListener('input', () => { Sfx.setVol(v.value); Sfx.click(); }); return v; })())),
        group('Playback', '',
          row('#30B0C7', '⏭', 'Auto-skip broken channels', sw('skip'), '5 second countdown, then next channel'),
          row('#FF453A', '🚫', 'Hide dead channels', sw('hideDead'), 'Streams that failed are hidden for 3 days'),
          row('#FF453A', '♻️', 'Hidden channels', h('button', { class: 'btn', on: { click: () => { Channels.resetDead(); toast('All channels restored'); render(); } } }, `Restore (${Channels.deadCount()})`)),
          row('#FF9F0A', '📺', 'Channel info bar', sw('zap'), 'Logo, name and details slide up when you change channel'),
          row('#5E5CE6', '⏱', 'Info bar duration', seg([[4, '4s'], [6, '6s'], [10, '10s']], 'zapSecs'))),
        group('Network', 'Wi-Fi signal strength cannot be read by a web app. The test measures your real internet speed.',
          full(gauge, h('div', { class: 'stats' }, sPing, sJit, sDown, sUp), verdict, h('small', { class: 'muted' }, '📶 ' + info + (navigator.onLine ? '' : ' · OFFLINE')), goBtn)),
        group('Movies & Series', 'Free key: themoviedb.org → Settings → API. Stored only in this browser.',
          full(h('div', { class: 'field' }, keyIn, lang, h('button', { class: 'btn pri', on: { click: () => { Store.set('tmdbKey', keyIn.value.trim()); Store.set('lang', lang.value); Sfx.fav(); toast('Saved ✓'); } } }, 'Save')))),
        group('Playlists (M3U / M3U8)', 'Only use playlists and streams you are allowed to use, for example your own subscription.',
          full(h('b', {}, 'Import a playlist'), h('div', { class: 'field' }, url, h('button', { class: 'btn pri', on: { click: async () => { if (!url.value.trim()) return; try { addList(await Channels.custom(url.value.trim())); } catch (e) { Sfx.error(); toast('Could not load it (CORS or bad link)'); } } } }, 'Load'), h('button', { class: 'btn sec', on: { click: () => file.click() } }, 'File…'), file)),
          full(h('b', {}, 'Play a stream link'), h('div', { class: 'field' }, sUrl, sName), h('div', { class: 'field' },
            h('button', { class: 'btn fire', on: { click: () => { const c = mkCh(); if (c) play(c, [c], 0); } } }, h('span', { html: svg(IC.play, 18) }), 'Play now'),
            h('button', { class: 'btn sec', on: { click: () => { const c = mkCh(); if (c) addList([c]); } } }, 'Save to my channels')))),
        group('Data', '',
          row('#FF9F0A', '⭐', 'Clear favorites', null, null, () => { Store.set('favs', []); toast('Favorites cleared'); }),
          row('#0A84FF', '🕘', 'Clear history', null, null, () => { Store.set('recent', []); toast('History cleared'); }),
          row('#8E8E93', '📥', 'Remove imported channels', null, null, () => { Store.set('userList', []); toast('Imported channels removed'); }),
          row('#FF453A', '↺', 'Reset all settings', null, null, () => { Prefs.reset(); toast('Settings reset'); render(); })),
        group('About', '', row('#32ADE6', 'ℹ️', 'TAYRO TV PRO', h('small', {}, 'v3.1')), row('#8E8E93', '⌨️', 'Shortcuts', h('small', {}, '← → Enter  ↑ ↓  F  M  /  Esc'))),
      ));
  }

  /* ---------- PLAYER ---------- */
  const P = state.player, video = $('#video'), playerEl = $('#player'), pStatus = $('#pStatus');
  function setStatus(msg) { pStatus.hidden = !msg; pStatus.textContent = msg || ''; }
  function play(ch, list, idx) {
    P.list = list && list.length ? list : [ch]; P.idx = idx != null ? idx : Math.max(0, P.list.indexOf(ch));
    openStream(P.list[P.idx], true);
  }
  let zapT, zapClock;
  function updateQ() { const q = $('#zQ'); if (!q) return; const hh = video.videoHeight; q.textContent = hh ? `${hh >= 2160 ? '4K' : hh >= 1080 ? 'FULL HD' : hh >= 720 ? 'HD' : 'SD'} ${hh}p` : ''; }
  function showZap(ch) {
    if (!Prefs.get('zap') || !ch) return;
    const z = $('#zap'), n = P.list.length, i = P.idx;
    $('#zNum').textContent = n > 1 ? String(i + 1).padStart(2, '0') : '▶';
    $('#zLogo').replaceChildren(logoBox(ch, 'zl'));
    $('#zName').textContent = ch.name;
    $('#zMeta').textContent = [flagOf(ch.country), ch.country ? Channels.nameOf(ch.country) : '', ch.group, ch.cat && ch.cat.toLowerCase() !== (ch.group || '').toLowerCase() ? ch.cat : ''].filter(Boolean).join(' · ');
    $('#zNext').textContent = n > 1 ? 'Next ▸ ' + P.list[(i + 1) % n].name : '';
    updateQ();
    z.hidden = false; z.classList.remove('out'); z.classList.remove('in'); void z.offsetWidth; z.classList.add('in');
    Sfx.zapIn();
    const secs = Number(Prefs.get('zapSecs')) || 6, tm = $('#zTimer');
    tm.style.animation = 'none'; void tm.offsetWidth; tm.style.animation = `zaptimer ${secs}s linear forwards`;
    clearTimeout(zapT); zapT = setTimeout(hideZap, secs * 1000);
    clearInterval(zapClock); const tick = () => { $('#zClock').textContent = new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }); }; tick(); zapClock = setInterval(tick, 20000);
  }
  function hideZap(silent) { const z = $('#zap'); if (z.hidden) return; clearTimeout(zapT); if (silent === true) { z.hidden = true; return; } z.classList.remove('in'); z.classList.add('out'); Sfx.zapOut(); setTimeout(() => { if (z.classList.contains('out')) z.hidden = true; }, 700); }
  function openStream(ch, first, alt) {
    clearTimeout(P.timer);
    if (first) { playerEl.hidden = false; document.body.style.overflow = 'hidden'; Sfx.open(); } else Sfx.switchChannel();
    $('#pName').textContent = ch.name;
    $('#pMeta').textContent = [flagOf(ch.country), ch.country ? Channels.nameOf(ch.country) : '', ch.group].filter(Boolean).join(' ');
    $('#pLogo').replaceChildren(logoBox(ch, 'p-logo-inner'));
    $('#pFav').textContent = Store.isFav(ch.url) ? '★' : '☆';
    Store.pushRecent(ch);
    destroyHls(); setStatus('Loading ' + ch.name + '…');
    const fail = () => failed(ch, alt);
    const ok = () => setStatus('');
    video.onplaying = () => { ok(); updateQ(); }; video.onerror = fail;
    if (!alt) { ch._tried = [ch.url]; showZap(ch); }
    const url = alt || ch.url;
    if (window.Hls && Hls.isSupported()) {
      const hls = new Hls({ maxBufferLength: 20, enableWorker: true }); P.hls = hls;
      hls.loadSource(url); hls.attachMedia(video);
      hls.on(Hls.Events.MANIFEST_PARSED, () => video.play().catch(() => {}));
      hls.on(Hls.Events.ERROR, (_, d) => { if (d.fatal) fail(); });
    } else if (video.canPlayType('application/vnd.apple.mpegurl') || !/\.m3u8/i.test(url)) {
      video.src = url; video.play().catch(() => {});
    } else fail();
    P.loadTimer = setTimeout(() => { if (video.readyState < 2 && !playerEl.hidden && P.list[P.idx] === ch) failed(ch); }, 20000);
  }
  function failed(ch, cur) {
    if (P.list[P.idx] !== ch) return;
    Sfx.error(); destroyHls();
    const next = (ch.alts || []).find(u => !(ch._tried || []).includes(u));
    if (next) { (ch._tried = ch._tried || []).push(next); setStatus(`${ch.name}: trying backup stream ${ch._tried.length - 1}/${ch.alts.length}…`); P.cd = setTimeout(() => { if (P.list[P.idx] === ch) openStream(ch, false, next); }, 600); return; }
    (ch._tried || [ch.url]).forEach(u => Channels.markBad(u));
    if (P.list.length < 2 || !Prefs.get('skip')) { setStatus('This stream is not available right now.'); return; }
    let n = 5; setStatus(`${ch.name} is not available - next channel in ${n}s`);
    clearInterval(P.cd); P.cd = setInterval(() => { n--; if (n <= 0) { clearInterval(P.cd); step(1); } else setStatus(`${ch.name} is not available - next channel in ${n}s`); }, 1000);
  }
  function destroyHls() { clearTimeout(P.loadTimer); clearInterval(P.cd); if (P.hls) { try { P.hls.destroy(); } catch (e) {} P.hls = null; } video.removeAttribute('src'); video.load(); }
  function step(d) { if (P.list.length < 2) return; clearInterval(P.cd); P.idx = (P.idx + d + P.list.length) % P.list.length; openStream(P.list[P.idx]); }
  function closePlayer() { if (playerEl.hidden) return; hideZap(true); destroyHls(); playerEl.hidden = true; setStatus(''); document.body.style.overflow = ''; Sfx.close(); if (document.fullscreenElement) document.exitFullscreen().catch(() => {}); if (state.view === 'home' || state.view === 'live') { /* refresh recents */ if (state.view === 'home') render(); else if (state.live.src && state.live.src.t === 'recent') loadSource(state.live.src); } }
  $('#pClose').onclick = closePlayer; $('#pPrev').onclick = () => step(-1); $('#pNext').onclick = () => step(1);
  $('#pFav').onclick = () => { const ch = P.list[P.idx]; if (!ch) return; const on = Store.toggleFav(ch); $('#pFav').textContent = on ? '★' : '☆'; Sfx.fav(); };
  $('#pFs').onclick = () => { if (document.fullscreenElement) document.exitFullscreen(); else playerEl.requestFullscreen && playerEl.requestFullscreen().catch(() => {}); };
  let idleT; playerEl.addEventListener('mousemove', () => { playerEl.classList.remove('idle'); clearTimeout(idleT); idleT = setTimeout(() => playerEl.classList.add('idle'), 3000); });

  /* ---------- router / search / sound button ---------- */
  function render() {
    closeModal();
    const view = (location.hash.replace('#', '') || 'home').split('?')[0];
    state.view = ['home', 'live', 'movies', 'series', 'sports', 'settings'].includes(view) ? view : 'home';
    document.querySelectorAll('#nav a').forEach(a => a.classList.toggle('on', a.dataset.view === state.view));
    const changed = state.prevView && state.prevView !== state.view; state.prevView = state.view;
    app.replaceChildren(); window.scrollTo(0, 0);
    app.classList.remove('page-in'); void app.offsetWidth; app.classList.add('page-in'); if (changed) Sfx.whoosh();
    ({ home: viewHome, live: viewLive, movies: () => viewMedia('movie'), series: () => viewMedia('tv'), sports: viewSports, settings: viewSettings })[state.view]();
  }
  window.addEventListener('hashchange', render);

  const q = $('#q');
  q.addEventListener('input', () => { if (state.view === 'live') { state.live.q = q.value; state.live.shown = PAGE; drawLive(); } });
  q.addEventListener('keydown', async e => {
    if (e.key !== 'Enter' || !q.value.trim()) return;
    const term = q.value.trim();
    if (state.view === 'movies' || state.view === 'series') {
      try {
        const r = await TMDB.get('/search/multi', { query: term });
        const items = (r.results || []).filter(x => x.poster_path || x.profile_path);
        const box = $('#results'); if (!box) return;
        box.replaceChildren(h('section', { class: 'section' }, h('h2', {}, `Results for “${term}”`), h('div', { class: 'rail' }, items.map(i => i.media_type === 'person' ? actorCard(i) : poster(i, i.media_type)))));
        box.scrollIntoView({ behavior: 'smooth' });
      } catch (err) { toast(err.message === 'NO_KEY' ? 'Add your TMDB key in Settings' : 'Search failed'); }
    } else if (state.view !== 'live') { state.live.q = term; location.hash = '#live'; setTimeout(() => { q.value = term; drawLive(); }, 50); }
  });

  const sfxBtn = $('#sfxBtn');
  function drawSfx() { sfxBtn.innerHTML = svg(Sfx.on ? IC.vol : IC.mute, 22); sfxBtn.setAttribute('aria-pressed', String(Sfx.on)); }
  sfxBtn.addEventListener('click', () => { Sfx.setOn(!Sfx.on); drawSfx(); });
  drawSfx();
  $('#avBtn').addEventListener('click', openProfile); drawAvatarBtn();

  // global sound hooks
  document.addEventListener('mouseover', e => { if (e.target.closest && e.target.closest('.ch,.poster,.actor,.tile,.btn,.nav a,.side button')) Sfx.hover(); });
  document.addEventListener('click', e => { if (e.target.closest && e.target.closest('.nav a,.side button,.tile,.btn,.more')) Sfx.click(); });

  // keyboard
  document.addEventListener('keydown', e => {
    const typing = /INPUT|SELECT|TEXTAREA/.test(document.activeElement.tagName);
    if (e.key === '/' && !typing) { e.preventDefault(); q.focus(); return; }
    if (e.key === 'Escape') { if (!$('#modal').hidden) closeModal(); else if (!playerEl.hidden) closePlayer(); else if (typing) document.activeElement.blur(); return; }
    if (playerEl.hidden || typing) return;
    if (e.key === 'ArrowUp' || e.key === 'ChannelUp') { e.preventDefault(); step(-1); }
    else if (e.key === 'ArrowDown' || e.key === 'ChannelDown') { e.preventDefault(); step(1); }
    else if (e.key === 'f' || e.key === 'F') $('#pFs').click();
    else if (e.key === 'i' || e.key === 'I' || e.key === 'Enter') showZap(P.list[P.idx]);
    else if (e.key === 'm' || e.key === 'M') video.muted = !video.muted;
  });

  document.addEventListener('pointerdown', () => { if (!window.__chimed) { window.__chimed = true; Sfx.intro(); } }, { once: true });
  window.__back = () => { if (!$('#modal').hidden) { closeModal(); return true; } if (!playerEl.hidden) { closePlayer(); return true; } return false; };
  render();
})();
