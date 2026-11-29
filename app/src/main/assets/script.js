(() => {
  const N = window.VortexNative;
  const KEY = 'vortexboost.library.v1';
  const $ = s => document.querySelector(s);
  const esc = s => String(s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const icon = p => '/icon/' + encodeURIComponent(p);
  const STAR = '<svg viewBox="0 0 24 24"><path d="M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1L3.2 9.5l6.1-.9z"/></svg>';

  let lib = [];
  try { lib = JSON.parse(localStorage.getItem(KEY) || '[]'); if (!Array.isArray(lib)) lib = []; } catch (e) { lib = []; }
  let apps = [], cur = 'home', prev = 'home', detPkg = null, filt = 'games', query = '';

  const save = () => { try { localStorage.setItem(KEY, JSON.stringify(lib)); } catch (e) { toast('Library gagal disimpan'); } };
  const inLib = p => lib.some(g => g.pkg === p);
  const isInst = p => apps.some(a => a.pkg === p);
  const getG = p => lib.find(g => g.pkg === p);

  let tt;
  function toast(m) { const t = $('#toast'); t.textContent = m; t.classList.add('on'); clearTimeout(tt); tt = setTimeout(() => t.classList.remove('on'), 2400); }

  function loadApps() {
    if (!N) { toast('Buka aplikasi ini lewat VORTEX BOOST di Android'); apps = []; return; }
    try { apps = JSON.parse(N.getApps()); } catch (e) { apps = []; toast('Gagal membaca daftar aplikasi'); }
  }

  function go(v) {
    if (v !== cur) { prev = cur; }
    cur = v;
    document.querySelectorAll('.page').forEach(p => p.classList.toggle('on', p.id === 'v-' + v));
    document.querySelectorAll('.nav').forEach(n => n.classList.toggle('on', n.dataset.v === (v === 'detail' ? 'home' : v)));
    if (v === 'detail') prev = prev === 'detail' ? 'home' : prev;
    render();
  }

  function card(g) {
    const miss = !isInst(g.pkg);
    return `<div class="card">
      <button class="star ${g.fav ? 'on' : ''}" data-a="fav" data-p="${esc(g.pkg)}" aria-label="Favorit">${STAR}</button>
      <div class="hd" data-a="open" data-p="${esc(g.pkg)}">
        <img src="${icon(g.pkg)}" alt="" onerror="this.style.visibility='hidden'">
        <div style="min-width:0"><div class="nm">${esc(g.name)}</div><div class="pk">${esc(g.pkg)}</div></div>
      </div>
      ${miss ? '<span class="tag warn">Tidak terpasang</span>' : ''}
      <div class="bt"><button class="btn primary" data-a="play" data-p="${esc(g.pkg)}">PLAY</button><button class="btn" data-a="rm" data-p="${esc(g.pkg)}">REMOVE</button></div>
    </div>`;
  }

  function renderHome() {
    $('#s-lib').textContent = lib.length;
    const favs = lib.filter(g => g.fav);
    $('#s-fav').textContent = favs.length;
    $('#s-det').textContent = apps.filter(a => a.isGame && !inLib(a.pkg)).length;
    $('#favwrap').hidden = !favs.length;
    $('#favrow').innerHTML = favs.map(card).join('');
    $('#lib').innerHTML = lib.length ? lib.map(card).join('') :
      '<div class="empty">Library masih kosong.<br>Tambahkan game dari perangkatmu untuk mulai.<br><button class="btn primary" data-a="go" data-v="add">ADD GAME</button></div>';
  }

  function renderAdd() {
    const q = query.trim().toLowerCase();
    let list = apps.filter(a => (filt === 'all' || a.isGame) && (!q || a.name.toLowerCase().includes(q) || a.pkg.toLowerCase().includes(q)));
    const games = apps.filter(a => a.isGame).length;
    $('#add-sub').textContent = games + ' game terdeteksi · ' + apps.length + ' aplikasi dapat dibuka';
    $('#applist').innerHTML = list.length ? list.map(a => `<div class="row">
      <img src="${icon(a.pkg)}" alt="" onerror="this.style.visibility='hidden'">
      <div class="tx"><div class="nm">${esc(a.name)}</div><div class="pk">${esc(a.pkg)}</div>${a.isGame ? '<span class="tag">Game</span>' : ''}</div>
      ${inLib(a.pkg) ? `<button class="btn" data-a="rm" data-p="${esc(a.pkg)}">REMOVE</button>` : `<button class="btn primary" data-a="add" data-p="${esc(a.pkg)}">ADD</button>`}
    </div>`).join('') :
      `<div class="empty" style="grid-column:1/-1">${filt === 'games' && !q ? 'Tidak ada game terdeteksi. Pilih “Semua aplikasi” untuk menambahkan secara manual.' : 'Tidak ada aplikasi yang cocok.'}</div>`;
  }

  function renderDetail() {
    const g = getG(detPkg);
    if (!g) { $('#detail').innerHTML = '<div class="empty">Game tidak ada di library.</div>'; return; }
    const a = apps.find(x => x.pkg === g.pkg);
    $('#detail').innerHTML = `<img src="${icon(g.pkg)}" alt="" onerror="this.style.visibility='hidden'">
      <div><h1>${esc(g.name)}</h1><div class="pk">${esc(g.pkg)}</div>
      <div class="tags">${a && a.isGame ? '<span class="tag">Game</span>' : ''}${isInst(g.pkg) ? '<span class="tag">Terpasang</span>' : '<span class="tag warn">Tidak terpasang</span>'}</div>
      <div class="bt"><button class="btn primary" data-a="play" data-p="${esc(g.pkg)}">PLAY</button>
      <button class="btn" data-a="fav" data-p="${esc(g.pkg)}">${g.fav ? 'HAPUS FAVORIT' : 'FAVORIT'}</button>
      <button class="btn danger" data-a="rm" data-p="${esc(g.pkg)}">REMOVE</button></div></div>`;
  }

  function renderSettings() {
    $('#i-ver').textContent = N ? N.getVersion() : '-';
    $('#i-pkg').textContent = N ? N.getPackageId() : '-';
  }

  function render() {
    if (cur === 'home') renderHome();
    else if (cur === 'add') renderAdd();
    else if (cur === 'detail') renderDetail();
    else renderSettings();
  }

  function play(p) {
    if (!N) return toast('Bridge Android tidak tersedia');
    const r = N.launch(p), g = getG(p), n = g ? g.name : p;
    if (r === 'ok') return;
    toast(r === 'notinstalled' ? n + ' tidak ditemukan. Mungkin sudah di-uninstall.' : 'Gagal membuka ' + n);
    loadApps(); render();
  }

  document.addEventListener('click', e => {
    const el = e.target.closest('[data-a]'); if (!el) return;
    const a = el.dataset.a, p = el.dataset.p;
    if (a === 'go') go(el.dataset.v);
    else if (a === 'filt') { filt = el.dataset.f; document.querySelectorAll('.chip').forEach(c => c.classList.toggle('on', c === el)); renderAdd(); }
    else if (a === 'add') {
      if (inLib(p)) return toast('Sudah ada di library');
      const ap = apps.find(x => x.pkg === p); if (!ap) return;
      lib.push({ pkg: p, name: ap.name, fav: false, added: Date.now() }); save(); toast(ap.name + ' ditambahkan'); render();
    }
    else if (a === 'rm') {
      const g = getG(p); lib = lib.filter(x => x.pkg !== p); save(); toast((g ? g.name : 'Game') + ' dihapus dari library');
      if (cur === 'detail') go(prev === 'detail' ? 'home' : prev); else render();
    }
    else if (a === 'fav') { const g = getG(p); if (g) { g.fav = !g.fav; save(); render(); } }
    else if (a === 'open') { detPkg = p; go('detail'); }
    else if (a === 'play') play(p);
    else if (a === 'back') go(prev === 'detail' ? 'home' : prev);
    else if (a === 'reset') { if (!lib.length) return toast('Library sudah kosong'); if (confirm('Kosongkan seluruh library? Game tidak di-uninstall.')) { lib = []; save(); toast('Library dikosongkan'); } }
  });

  $('#q').addEventListener('input', e => { query = e.target.value; renderAdd(); });

  window.vbBack = () => {
    if (cur === 'detail') { go(prev === 'detail' ? 'home' : prev); return true; }
    if (cur !== 'home') { go('home'); return true; }
    return false;
  };
  window.vbRefresh = () => { loadApps(); render(); };

  loadApps(); render();
})();
