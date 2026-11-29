'use strict';
const ICONS = {
  home: '<path d="M3 11l9-8 9 8v10a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
  explore: '<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',
  heart: '<path d="M12 21s-8-5.2-8-11a4.5 4.5 0 0 1 8-2.8A4.5 4.5 0 0 1 20 10c0 5.8-8 11-8 11z"/>',
  cart: '<path d="M3 4h2l2.4 11h10.2L20 7H6"/><circle cx="9" cy="19.5" r="1.3"/><circle cx="17" cy="19.5" r="1.3"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7"/>',
  moon: '<path d="M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M2 12h2M20 12h2M5 5l1.4 1.4M17.6 17.6L19 19M5 19l1.4-1.4M17.6 6.4L19 5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>', minus: '<path d="M5 12h14"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>', edit: '<path d="M4 20h4L19 9l-4-4L4 16z"/>',
  back: '<path d="M15 5l-7 7 7 7"/>', chev: '<path d="M9 5l7 7-7 7"/>',
  star: '<path d="M12 3l2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1L3.2 9.5l6.1-.9z"/>',
  list: '<path d="M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01"/>', shield: '<path d="M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6z"/>',
  out: '<path d="M10 4H5v16h5M15 8l4 4-4 4M19 12H9"/>'
};

const UI = (() => {
  const ic = n => '<svg class="ic" viewBox="0 0 24 24" aria-hidden="true">' + (ICONS[n] || '') + '</svg>';
  const modalEl = document.getElementById('modal');
  let renderFn = () => {};
  function toast(msg) {
    if (!msg) return;
    const box = document.getElementById('toasts'); const t = document.createElement('div');
    t.className = 'toast'; t.textContent = msg; box.appendChild(t);
    while (box.children.length > 3) box.removeChild(box.firstChild);
    setTimeout(() => t.remove(), 2400);
  }
  function modal(html) { modalEl.innerHTML = '<div class="sheet" role="dialog" aria-modal="true">' + html + '</div>'; modalEl.hidden = false; }
  function close() { modalEl.hidden = true; modalEl.innerHTML = ''; }
  function confirm(text, act, id) {
    modal('<h3 style="margin-bottom:12px">' + esc(text) + '</h3><div class="row"><button class="btn ghost full" data-act="close">Batal</button><button class="btn acc full" data-act="' + esc(act) + '" data-id="' + esc(id || '') + '">Ya, lanjut</button></div>');
  }
  return { ic, toast, modal, close, confirm, isOpen: () => !modalEl.hidden, render: a => renderFn(a), setRender: f => { renderFn = f; } };
})();

(() => {
  const $ = s => document.querySelector(s);
  const view = $('#view'), nav = $('#nav');
  const S = { page: 'home', params: {}, q: '', cat: 'all', sort: 'pop', inStock: false, stack: [], slide: 0, timer: null, qty: 1, lastCount: 0 };
  const TABS = [['home', 'Home', 'home'], ['explore', 'Explore', 'explore'], ['wishlist', 'Wishlist', 'heart'], ['cart', 'Cart', 'cart'], ['profile', 'Profile', 'user']];
  const SUB = ['checkout', 'orders', 'admin'];
  const settings = () => Object.assign({ theme: 'light', reduceMotion: false }, Store.obj('settings'));
  const reduce = () => settings().reduceMotion || (window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches);
  const profile = () => Object.assign({ name: '', email: '', phone: '', address: '', photo: '' }, Store.obj('profile'));

  function applyTheme() {
    const s = settings();
    document.documentElement.dataset.theme = s.theme === 'dark' ? 'dark' : 'light';
    document.documentElement.classList.toggle('rm', !!s.reduceMotion);
  }

  /* ---------- komponen ---------- */
  const card = p => {
    const out = p.stock < 1;
    return '<article class="card" data-act="open" data-id="' + p.id + '"><div class="ph"><img loading="lazy" src="' + esc(Products.image(p)) + '" alt="' + esc(p.name) + '" data-cat="' + esc(p.category) + '">' +
      (p.label ? '<span class="tag">' + esc(p.label) + '</span>' : '') +
      '<button class="wl ' + (Wishlist.has(p.id) ? 'on' : '') + '" data-act="wish" data-id="' + p.id + '" aria-label="Wishlist">' + UI.ic('heart') + '</button></div>' +
      '<div class="cb"><h3>' + esc(p.name) + '</h3><div class="rt">' + UI.ic('star') + ' ' + p.rating.toFixed(1) + ' · ' + p.sold + ' terjual</div>' +
      '<div class="pr"><b>' + fmtRp(Products.price(p)) + '</b>' + (Products.price(p) < p.price ? '<s>' + fmtRp(p.price) + '</s>' : '') + '</div>' +
      '<button class="btn sm" data-act="add" data-id="' + p.id + '"' + (out ? ' disabled' : '') + '>' + (out ? 'Stok habis' : 'Tambah') + '</button></div></article>';
  };
  const head = (title, back) => '<div class="pagehead">' + (back ? '<button class="iconbtn" data-act="back" aria-label="Kembali">' + UI.ic('back') + '</button>' : '') + '<h1>' + esc(title) + '</h1></div>';
  const empty = t => '<div class="empty">' + esc(t) + '</div>';
  const chips = () => '<div class="chips"><button class="chip ' + (S.cat === 'all' ? 'on' : '') + '" data-act="cat" data-cat="all">Semua</button>' +
    Products.categories().map(c => '<button class="chip ' + (S.cat === c ? 'on' : '') + '" data-act="cat" data-cat="' + esc(c) + '">' + esc(c) + '</button>').join('') + '</div>';

  /* ---------- halaman ---------- */
  const SLIDES = [['Diskon hingga 30%', 'Koleksi pilihan minggu ini', 'linear-gradient(135deg,#171717,#4a4a4a)'],
    ['Gratis ongkir', 'Untuk belanja di atas Rp500.000', 'linear-gradient(135deg,#D94A42,#a83530)'],
    ['Produk baru', 'Tiba setiap pekan di MyShop', 'linear-gradient(135deg,#334155,#64748b)']];

  const PAGES = {
    home() {
      const all = Products.all();
      const featured = all.slice().sort((a, b) => b.rating - a.rating).slice(0, 6);
      const newest = all.slice().sort((a, b) => b.createdAt - a.createdAt).slice(0, 6);
      const best = all.slice().sort((a, b) => b.sold - a.sold).slice(0, 6);
      const row = (t, list, sort) => '<div class="sec"><h2>' + t + '</h2><a data-act="more" data-sort="' + sort + '">Lihat semua</a></div><div class="hrow">' + list.map(card).join('') + '</div>';
      return '<div class="top"><div class="brand"><div class="logo-mark">M</div>MyShop</div><div class="row"><div class="clock"><b class="clk-t"></b><span class="clk-d"></span></div>' +
        '<button class="iconbtn" data-act="theme" aria-label="Ganti tema">' + UI.ic(settings().theme === 'dark' ? 'sun' : 'moon') + '</button></div></div>' +
        '<form class="search" data-form="search">' + UI.ic('explore') + '<input name="q" placeholder="Cari produk" aria-label="Cari produk" autocomplete="off"></form>' +
        '<div class="banner" id="banner">' + SLIDES.map((s, i) => '<div class="slide ' + (i === S.slide ? 'on' : '') + '" style="background:' + s[2] + '"><h2>' + s[0] + '</h2><p>' + s[1] + '</p></div>').join('') +
        '<div class="dots">' + SLIDES.map((s, i) => '<i class="' + (i === S.slide ? 'on' : '') + '"></i>').join('') + '</div></div>' +
        chips() + row('Produk unggulan', featured, 'pop') + row('Produk terbaru', newest, 'new') + row('Produk terlaris', best, 'pop') +
        '<div class="box"><h3>Informasi toko</h3><p style="color:var(--sec);margin-top:4px">MyShop · Buka setiap hari 08.00-21.00 WIB<br>Gratis ongkir untuk belanja Rp500.000 ke atas. Aplikasi ini berjalan dalam mode demo.</p></div>';
    },
    explore() {
      return head('Explore') + '<div class="search">' + UI.ic('explore') + '<input id="q" data-in="q" value="' + esc(S.q) + '" placeholder="Cari produk" autocomplete="off"></div>' + chips() +
        '<div class="row sp" style="margin-bottom:12px"><select class="in" data-ch="sort" style="width:auto"><option value="pop"' + (S.sort === 'pop' ? ' selected' : '') + '>Terpopuler</option><option value="low"' + (S.sort === 'low' ? ' selected' : '') + '>Harga terendah</option>' +
        '<option value="high"' + (S.sort === 'high' ? ' selected' : '') + '>Harga tertinggi</option><option value="new"' + (S.sort === 'new' ? ' selected' : '') + '>Terbaru</option><option value="stock"' + (S.sort === 'stock' ? ' selected' : '') + '>Stok terbanyak</option></select>' +
        '<label class="row" style="font-size:13px"><input type="checkbox" data-ch="stock"' + (S.inStock ? ' checked' : '') + '> Stok tersedia</label></div><div id="results">' + results() + '</div>';
    },
    wishlist() {
      const l = Wishlist.list();
      return head('Wishlist') + (l.length ? '<div class="grid">' + l.map(card).join('') + '</div>' : empty('Wishlist masih kosong. Ketuk ikon hati pada produk.'));
    },
    cart() {
      const ls = Cart.lines();
      if (!ls.length) return head('Keranjang') + empty('Keranjang kosong.') + '<button class="btn full" data-act="nav" data-page="explore">Mulai belanja</button>';
      return head('Keranjang') + '<div class="box">' + ls.map(l => '<div class="line"><img src="' + esc(Products.image(l.p)) + '" alt="' + esc(l.p.name) + '" data-cat="' + esc(l.p.category) + '"><div class="info"><h3>' + esc(l.p.name) + '</h3>' +
        '<div style="color:var(--sec);font-size:12px">' + fmtRp(Products.price(l.p)) + ' · stok ' + l.p.stock + '</div><div class="row sp" style="margin-top:8px"><div class="step"><button data-act="dec" data-id="' + l.p.id + '" aria-label="Kurangi">' + UI.ic('minus') + '</button>' +
        '<span>' + l.qty + '</span><button data-act="inc" data-id="' + l.p.id + '" aria-label="Tambah">' + UI.ic('plus') + '</button></div><b>' + fmtRp(l.sub) + '</b>' +
        '<button class="iconbtn" data-act="rm" data-id="' + l.p.id + '" aria-label="Hapus">' + UI.ic('trash') + '</button></div></div></div>').join('') + '</div>' + summary() +
        '<button class="btn full acc" data-act="checkout">Lanjut ke checkout</button>';
    },
    checkout() {
      const ls = Cart.lines(); const pr = profile();
      if (!ls.length) return head('Checkout', true) + empty('Keranjang kosong.');
      return head('Checkout', true) + '<form data-form="checkout"><div class="box"><h3>Data penerima</h3><label class="f">Nama penerima</label><input class="in" name="name" required value="' + esc(pr.name) + '">' +
        '<label class="f">Nomor telepon</label><input class="in" name="phone" type="tel" required value="' + esc(pr.phone) + '" placeholder="08123456789"><label class="f">Alamat pengiriman</label><textarea class="in" name="address" rows="3" required>' + esc(pr.address) + '</textarea>' +
        '<label class="f">Catatan pesanan (opsional)</label><input class="in" name="note"></div>' +
        '<div class="box"><h3>Produk (' + Cart.count() + ' barang)</h3>' + ls.map(l => '<div class="row sp" style="padding:4px 0"><span>' + esc(l.p.name) + ' ×' + l.qty + '</span><span>' + fmtRp(l.sub) + '</span></div>').join('') + '</div>' +
        '<div class="box"><h3>Metode pembayaran (simulasi)</h3><div class="pay" style="margin-top:8px"><label><input type="radio" name="payment" value="transfer" checked><span>Transfer bank</span></label><label><input type="radio" name="payment" value="ewallet"><span>E-Wallet</span></label><label><input type="radio" name="payment" value="cod"><span>COD</span></label></div>' +
        '<p class="note">Tidak ada pembayaran sungguhan. Integrasi payment gateway memerlukan backend.</p></div>' + summary() + '<button class="btn full acc">Buat pesanan (simulasi)</button></form>';
    },
    orders() {
      const os = Checkout.orders();
      return head('Riwayat pesanan', true) + (os.length ? os.map(o => '<div class="box"><div class="row sp"><b>' + esc(o.id) + '</b><span class="badge">' + esc(o.status) + '</span></div>' +
        '<p style="color:var(--sec);font-size:12px">' + new Date(o.date).toLocaleString('id-ID') + ' · ' + esc(o.payment) + '</p><p style="margin:6px 0">' + o.items.map(i => esc(i.name) + ' ×' + i.qty).join(', ') + '</p><b>' + fmtRp(o.total) + '</b></div>').join('') : empty('Belum ada pesanan.'));
    },
    profile() {
      const p = profile(); const st = settings();
      const menu = (act, icon, text) => '<div class="menu" data-act="' + act + '">' + UI.ic(icon) + '<span>' + text + '</span>' + UI.ic('chev') + '</div>';
      return head('Profil') + '<div class="box"><div class="row"><div class="avatar">' + (p.photo ? '<img src="' + esc(p.photo) + '" alt="Foto profil">' : esc((p.name || 'P')[0].toUpperCase())) + '</div>' +
        '<div><b>' + esc(p.name || 'Pengguna') + '</b><div style="color:var(--sec);font-size:12px">Akun lokal (demo)</div></div></div>' +
        '<form data-form="profile"><label class="f">Foto profil</label><input class="in" type="file" accept="image/*" data-ch="photo"><label class="f">Nama</label><input class="in" name="name" value="' + esc(p.name) + '">' +
        '<label class="f">Email</label><input class="in" name="email" type="email" value="' + esc(p.email) + '"><label class="f">Nomor telepon</label><input class="in" name="phone" type="tel" value="' + esc(p.phone) + '">' +
        '<label class="f">Alamat</label><textarea class="in" name="address" rows="2">' + esc(p.address) + '</textarea><button class="btn full" style="margin-top:12px">Simpan profil</button></form>' +
        '<p class="note">Data tersimpan di perangkat ini saja. Akun online sungguhan memerlukan backend autentikasi.</p></div>' +
        '<div class="box">' + menu('orders', 'list', 'Riwayat pesanan') + menu('nav" data-page="wishlist', 'heart', 'Wishlist') + menu('theme', st.theme === 'dark' ? 'sun' : 'moon', 'Tema: ' + (st.theme === 'dark' ? 'Gelap' : 'Terang')) +
        menu('motion', 'list', 'Kurangi animasi: ' + (st.reduceMotion ? 'Aktif' : 'Mati')) + menu('admin', 'shield', 'Dashboard penjual') + menu('reset', 'trash', 'Reset data demo') + menu('logout', 'out', 'Logout (hapus profil lokal)') + '</div>';
    },
    admin() { return head('Dashboard penjual', true) + Dashboard.html(); }
  };

  const summary = () => '<div class="box sum"><div><span>Subtotal</span><span>' + fmtRp(Cart.subtotal()) + '</span></div><div><span>Ongkir</span><span>' + (Cart.shipping() ? fmtRp(Cart.shipping()) : 'Gratis') + '</span></div><div class="tot"><span>Total</span><span>' + fmtRp(Cart.total()) + '</span></div></div>';
  const results = () => { const r = Products.query({ q: S.q, cat: S.cat, sort: S.sort, inStock: S.inStock }); return r.length ? '<div class="grid">' + r.map(card).join('') + '</div>' : empty('Produk tidak ditemukan.'); };

  /* ---------- render & navigasi ---------- */
  function stopSlider() { clearInterval(S.timer); S.timer = null; }
  function startSlider() {
    if (reduce()) return;
    S.timer = setInterval(() => {
      const sl = document.querySelectorAll('#banner .slide'), dots = document.querySelectorAll('#banner .dots i');
      if (!sl.length) { stopSlider(); return; }
      S.slide = (S.slide + 1) % sl.length;
      sl.forEach((e, i) => e.classList.toggle('on', i === S.slide)); dots.forEach((e, i) => e.classList.toggle('on', i === S.slide));
    }, 4000);
  }
  function renderNav() {
    const n = Cart.count();
    nav.innerHTML = TABS.map(t => '<button class="' + (S.page === t[0] ? 'on' : '') + '" data-act="nav" data-page="' + t[0] + '" aria-label="' + t[1] + '">' + UI.ic(t[2]) + t[1] +
      (t[0] === 'cart' && n ? '<span class="cnt' + (n > S.lastCount ? ' bump' : '') + '">' + n + '</span>' : '') + '</button>').join('');
    S.lastCount = n;
  }
  function render(animate) {
    stopSlider();
    try { view.innerHTML = (PAGES[S.page] || PAGES.home)(); }
    catch (e) { console.error(e); view.innerHTML = '<div class="empty">Terjadi kesalahan menampilkan halaman.</div>'; }
    if (animate !== false && !reduce()) { view.classList.remove('enter'); void view.offsetWidth; view.classList.add('enter'); }
    renderNav(); Clock.paint(); if (S.page === 'home') startSlider();
  }
  function go(page, params, push) {
    if (push) S.stack.push({ page: S.page, params: S.params }); else if (!SUB.includes(page)) S.stack = [];
    S.page = PAGES[page] ? page : 'home'; S.params = params || {};
    UI.close(); render(true); window.scrollTo(0, 0);
  }
  UI.setRender(render);

  /* ---------- detail produk ---------- */
  function openProduct(id) {
    const p = Products.get(id); if (!p) return; S.qty = 1;
    UI.modal('<img class="hero" src="' + esc(Products.image(p)) + '" alt="' + esc(p.name) + '" data-cat="' + esc(p.category) + '"><div class="row sp"><h2>' + esc(p.name) + '</h2>' + (p.label ? '<span class="tag" style="position:static">' + esc(p.label) + '</span>' : '') + '</div>' +
      '<div class="rt" style="margin:4px 0">' + UI.ic('star') + ' ' + p.rating.toFixed(1) + ' · ' + p.sold + ' terjual · ' + esc(p.category) + ' · <b>' + Products.status(p) + '</b> (stok ' + p.stock + ')</div>' +
      '<div class="pr" style="margin:6px 0"><b style="font-size:20px">' + fmtRp(Products.price(p)) + '</b>' + (Products.price(p) < p.price ? '<s>' + fmtRp(p.price) + '</s>' : '') + '</div><p style="color:var(--sec);margin-bottom:14px">' + esc(p.desc) + '</p>' +
      '<div class="row sp"><div class="step"><button data-act="dq-" aria-label="Kurangi">' + UI.ic('minus') + '</button><span id="dq">1</span><button data-act="dq+" data-max="' + p.stock + '" aria-label="Tambah">' + UI.ic('plus') + '</button></div>' +
      '<button class="btn acc" style="flex:1" data-act="addq" data-id="' + p.id + '"' + (p.stock < 1 ? ' disabled' : '') + '>' + (p.stock < 1 ? 'Stok habis' : 'Tambah ke keranjang') + '</button></div>');
  }

  const result = r => { UI.toast(r.msg || r.error); return r; };

  /* ---------- aksi klik ---------- */
  const ACTS = {
    nav: el => go(el.dataset.page), back: () => AppBack(), close: () => UI.close(),
    theme: () => { const s = settings(); s.theme = s.theme === 'dark' ? 'light' : 'dark'; Store.set('settings', s); applyTheme(); render(false); },
    motion: () => { const s = settings(); s.reduceMotion = !s.reduceMotion; Store.set('settings', s); applyTheme(); render(false); UI.toast('Pengaturan animasi disimpan.'); },
    open: el => openProduct(el.dataset.id),
    wish: el => { const on = Wishlist.toggle(el.dataset.id); UI.toast(on ? 'Masuk wishlist.' : 'Dihapus dari wishlist.'); if (S.page === 'wishlist') render(false); else el.classList.toggle('on', on); },
    add: el => { const r = result(Cart.add(el.dataset.id, 1)); if (r.ok && !reduce()) { el.classList.remove('pop'); void el.offsetWidth; el.classList.add('pop'); } },
    addq: el => { const r = result(Cart.add(el.dataset.id, S.qty)); if (r.ok) UI.close(); },
    'dq+': el => { if (S.qty < Number(el.dataset.max)) S.qty++; $('#dq').textContent = S.qty; },
    'dq-': () => { if (S.qty > 1) S.qty--; $('#dq').textContent = S.qty; },
    inc: el => { result(Cart.setQty(el.dataset.id, (Cart.lines().find(l => l.p.id === el.dataset.id) || { qty: 0 }).qty + 1)); render(false); },
    dec: el => { Cart.setQty(el.dataset.id, (Cart.lines().find(l => l.p.id === el.dataset.id) || { qty: 1 }).qty - 1); render(false); },
    rm: el => { Cart.remove(el.dataset.id); render(false); },
    cat: el => { S.cat = el.dataset.cat; if (S.page === 'home') go('explore'); else render(false); },
    more: el => { S.sort = el.dataset.sort; S.cat = 'all'; S.q = ''; go('explore'); },
    checkout: () => { if (!Cart.count()) { UI.toast('Keranjang kosong.'); return; } go('checkout', {}, true); },
    orders: () => go('orders', {}, true), admin: () => go('admin', {}, true),
    reset: () => UI.confirm('Reset semua data demo (keranjang, pesanan, profil, produk)?', 'doreset'),
    doreset: () => { Store.resetAll(); location.reload(); },
    logout: () => UI.confirm('Hapus data profil lokal?', 'dologout'),
    dologout: () => { Store.set('profile', {}); UI.close(); UI.toast('Profil lokal dihapus.'); render(false); }
  };
  document.addEventListener('click', e => {
    const b = e.target.closest('.btn'); if (b && !reduce() && !b.disabled) { const r = b.getBoundingClientRect(); const s = document.createElement('span'); s.className = 'rip'; s.style.left = (e.clientX - r.left) + 'px'; s.style.top = (e.clientY - r.top) + 'px'; b.appendChild(s); setTimeout(() => s.remove(), 520); }
    if (e.target.id === 'modal') { UI.close(); return; }
    const el = e.target.closest('[data-act]'); if (!el) return;
    const name = el.dataset.act;
    try {
      if (ACTS[name]) ACTS[name](el); else if (Dashboard.isAdminAct(name)) Dashboard.act(name, el);
    } catch (err) { console.error(err); UI.toast('Terjadi kesalahan. Coba lagi.'); }
  });

  /* ---------- input, perubahan, form ---------- */
  let debounce = 0;
  document.addEventListener('input', e => {
    if (e.target.dataset.in === 'q') { S.q = e.target.value; clearTimeout(debounce); debounce = setTimeout(() => { const r = $('#results'); if (r) r.innerHTML = results(); }, 180); }
  });
  document.addEventListener('change', e => {
    const t = e.target, n = t.dataset.ch; if (!n) return;
    if (n === 'sort') { S.sort = t.value; $('#results').innerHTML = results(); }
    else if (n === 'stock') { S.inStock = t.checked; $('#results').innerHTML = results(); }
    else if (n === 'photo') readImage(t.files[0], 200, d => { if (!d) { UI.toast('Berkas bukan gambar valid.'); return; } const p = profile(); p.photo = d; Store.set('profile', p); render(false); });
    else if (n.indexOf('adm-') === 0) Dashboard.change(n, t);
  });
  document.addEventListener('submit', e => {
    const f = e.target.closest('form[data-form]'); if (!f) return; e.preventDefault();
    const fd = new FormData(f), name = f.dataset.form;
    try {
      if (name === 'search') { S.q = String(fd.get('q') || ''); S.cat = 'all'; go('explore'); }
      else if (name === 'checkout') {
        const r = Checkout.place({ name: fd.get('name'), phone: fd.get('phone'), address: fd.get('address'), note: fd.get('note'), payment: fd.get('payment') });
        if (!r.ok) { UI.toast(r.error); return; }
        S.stack = []; S.page = 'orders'; render(true); window.scrollTo(0, 0);
        UI.toast('Pesanan demo ' + r.order.id + ' dibuat. Tidak ada pembayaran sungguhan.');
      } else if (name === 'profile') {
        const p = profile(); ['name', 'email', 'phone', 'address'].forEach(k => { p[k] = String(fd.get(k) || '').trim(); });
        Store.set('profile', p); UI.toast('Profil disimpan.'); render(false);
      } else if (name === 'gate') { const r = Dashboard.gate(fd.get('pass')); if (!r.ok) UI.toast(r.error); else render(false); }
      else if (name === 'prodform') { const r = Dashboard.saveProduct(fd, f.dataset.id); UI.toast(r.ok ? 'Produk disimpan.' : r.error); if (r.ok) { UI.close(); render(false); } }
      else if (name === 'cat') { const r = Products.addCategory(fd.get('name')); UI.toast(r.ok ? 'Kategori ditambahkan.' : r.error); if (r.ok) render(false); }
    } catch (err) { console.error(err); UI.toast('Terjadi kesalahan. Coba lagi.'); }
  });

  /* ---------- siklus hidup & tombol Back Android ---------- */
  window.AppBack = () => {
    if (UI.isOpen()) { UI.close(); return true; }
    if (S.stack.length) { const prev = S.stack.pop(); S.page = prev.page; S.params = prev.params; render(true); return true; }
    if (S.page !== 'home') { go('home'); return true; }
    return false;
  };
  window.AppResume = () => { applyTheme(); Clock.start(); };
  document.addEventListener('shop:change', renderNav);
  window.addEventListener('storage', () => render(false));

  /* ---------- start ---------- */
  applyTheme();
  view.innerHTML = '<div class="skel" style="height:44px;margin:14px 0"></div><div class="skel" style="height:150px"></div><div class="grid" style="margin-top:14px"><div class="skel" style="height:200px"></div><div class="skel" style="height:200px"></div></div>';
  Clock.start();
  setTimeout(() => { render(true); const sp = $('#splash'); sp.classList.add('out'); setTimeout(() => sp.remove(), 450); }, reduce() ? 100 : 800);
})();
