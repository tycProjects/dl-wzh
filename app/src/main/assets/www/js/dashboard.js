'use strict';
/* Dashboard penjual (DEMO). Gerbang passcode ini hanya berjalan di perangkat; BUKAN keamanan sungguhan.
   Untuk toko nyata, proteksi admin harus dilakukan di server (login + role + token). */
const Dashboard = (() => {
  let unlocked = false, tab = 'sum', pendingImage = null;
  const STATUSES = ['Menunggu Pembayaran (Simulasi)', 'Diproses', 'Dikirim', 'Selesai', 'Dibatalkan'];

  function hash(str, salt) {
    const s = salt + ':' + str; let h1 = 0xdeadbeef, h2 = 0x41c6ce57;
    for (let i = 0; i < s.length; i++) { const c = s.charCodeAt(i); h1 = Math.imul(h1 ^ c, 2654435761); h2 = Math.imul(h2 ^ c, 1597334677); }
    h1 = Math.imul(h1 ^ (h1 >>> 16), 2246822507) ^ Math.imul(h2 ^ (h2 >>> 13), 3266489909);
    h2 = Math.imul(h2 ^ (h2 >>> 16), 2246822507) ^ Math.imul(h1 ^ (h1 >>> 13), 3266489909);
    return (h2 >>> 0).toString(16) + (h1 >>> 0).toString(16);
  }
  const cfg = () => { const c = Store.obj('admin'); return typeof c.hash === 'string' && typeof c.salt === 'string' ? c : null; };

  function gate(pass) {
    pass = String(pass || '');
    if (pass.length < 6) return { ok: false, error: 'Passcode minimal 6 karakter.' };
    const c = cfg();
    if (!c) { const salt = Math.random().toString(36).slice(2); Store.set('admin', { salt, hash: hash(pass, salt) }); unlocked = true; return { ok: true }; }
    if (hash(pass, c.salt) !== c.hash) return { ok: false, error: 'Passcode salah.' };
    unlocked = true; return { ok: true };
  }

  const orders = () => Checkout.orders();
  const revenue = () => orders().filter(o => o.status !== 'Dibatalkan').reduce((a, o) => a + o.total, 0);

  function gateHtml() {
    const first = !cfg();
    return '<div class="box"><h2>' + (first ? 'Buat passcode admin' : 'Masuk dashboard') + '</h2>' +
      '<p class="note">Mode DEMO: passcode disimpan di perangkat ini saja. Autentikasi admin sungguhan memerlukan backend.</p>' +
      '<form data-form="gate"><label class="f">Passcode</label><input class="in" type="password" name="pass" autocomplete="off" required minlength="6">' +
      '<button class="btn full" style="margin-top:14px">' + (first ? 'Simpan & masuk' : 'Masuk') + '</button></form></div>';
  }

  function bodyHtml() {
    const tabs = [['sum', 'Ringkasan'], ['ord', 'Pesanan'], ['prod', 'Produk'], ['cat', 'Kategori']];
    let h = '<div class="chips">' + tabs.map(t => '<button class="chip ' + (tab === t[0] ? 'on' : '') + '" data-act="adm-tab" data-tab="' + t[0] + '">' + t[1] + '</button>').join('') +
      '<button class="chip" data-act="adm-lock">Kunci</button></div>';
    const os = orders();
    if (tab === 'sum') {
      const days = []; const now = Date.now();
      for (let i = 6; i >= 0; i--) {
        const d0 = new Date(now - i * 86400000); d0.setHours(0, 0, 0, 0);
        const t0 = d0.getTime();
        days.push(os.filter(o => o.status !== 'Dibatalkan' && o.date >= t0 && o.date < t0 + 86400000).reduce((a, o) => a + o.total, 0));
      }
      const mx = Math.max(1, ...days);
      h += '<div class="stats"><div class="stat"><small>Pesanan</small><b>' + os.length + '</b></div><div class="stat"><small>Produk</small><b>' + Products.all().length + '</b></div>' +
        '<div class="stat"><small>Pendapatan (demo)</small><b>' + fmtRp(revenue()) + '</b></div><div class="stat"><small>Stok menipis (&lt;5)</small><b>' + Products.all().filter(p => p.stock < 5).length + '</b></div></div>' +
        '<div class="box"><small style="color:var(--sec)">Pendapatan 7 hari terakhir</small><div class="bars" style="margin-top:10px">' + days.map(v => '<div style="height:' + Math.round(v / mx * 100) + '%" title="' + fmtRp(v) + '"></div>').join('') + '</div></div>';
    } else if (tab === 'ord') {
      h += os.length ? os.map(o => '<div class="box"><div class="row sp"><b>' + esc(o.id) + '</b><span class="badge">' + esc(o.payment) + '</span></div>' +
        '<p style="color:var(--sec);font-size:12px">' + new Date(o.date).toLocaleString('id-ID') + ' · ' + esc(o.customer) + '</p>' +
        '<p style="margin:6px 0">' + o.items.map(i => esc(i.name) + ' ×' + i.qty).join(', ') + '</p><div class="row sp"><b>' + fmtRp(o.total) + '</b>' +
        '<select class="in" style="width:auto" data-ch="adm-status" data-id="' + esc(o.id) + '"' + (o.status === 'Dibatalkan' ? ' disabled' : '') + '>' +
        STATUSES.map(s => '<option ' + (s === o.status ? 'selected' : '') + '>' + s + '</option>').join('') + '</select></div></div>').join('') : '<div class="empty">Belum ada pesanan.</div>';
    } else if (tab === 'prod') {
      h += '<button class="btn full" data-act="adm-newprod" style="margin-bottom:12px">Tambah produk</button>' + Products.all().map(p =>
        '<div class="box"><div class="line" style="padding:0;border:0"><img src="' + esc(Products.image(p)) + '" alt="' + esc(p.name) + '" data-cat="' + esc(p.category) + '"><div class="info"><h3>' + esc(p.name) + '</h3>' +
        '<small style="color:var(--sec)">' + esc(p.category) + ' · ' + fmtRp(Products.price(p)) + ' · ' + Products.status(p) + '</small>' +
        '<div class="row" style="margin-top:8px"><input class="in" type="number" min="0" style="width:80px" value="' + p.stock + '" data-ch="adm-stock" data-id="' + p.id + '" aria-label="Stok">' +
        '<button class="iconbtn" data-act="adm-edit" data-id="' + p.id + '" aria-label="Edit">' + UI.ic('edit') + '</button>' +
        '<button class="iconbtn" data-act="adm-del" data-id="' + p.id + '" aria-label="Hapus">' + UI.ic('trash') + '</button></div></div></div></div>').join('');
    } else {
      h += '<form class="box" data-form="cat"><label class="f">Kategori baru</label><div class="row"><input class="in" name="name" required><button class="btn">Tambah</button></div></form>' +
        Products.categories().map(c => '<div class="box row sp"><span>' + esc(c) + '</span><button class="iconbtn" data-act="adm-delcat" data-name="' + esc(c) + '" aria-label="Hapus kategori">' + UI.ic('trash') + '</button></div>').join('');
    }
    return h;
  }

  function prodForm(p) {
    pendingImage = p ? p.image : '';
    const v = p || { name: '', price: '', discount: '', stock: '', rating: 4.5, label: '', desc: '', category: Products.categories()[0] };
    return '<h2 style="margin-bottom:6px">' + (p ? 'Edit produk' : 'Produk baru') + '</h2><form data-form="prodform" data-id="' + (p ? p.id : '') + '">' +
      '<label class="f">Nama</label><input class="in" name="name" required value="' + esc(v.name) + '">' +
      '<label class="f">Kategori</label><select class="in" name="category">' + Products.categories().map(c => '<option ' + (c === v.category ? 'selected' : '') + '>' + esc(c) + '</option>').join('') + '</select>' +
      '<div class="row"><div style="flex:1"><label class="f">Harga</label><input class="in" type="number" min="1" name="price" required value="' + esc(v.price) + '"></div>' +
      '<div style="flex:1"><label class="f">Harga diskon</label><input class="in" type="number" min="0" name="discount" value="' + esc(v.discount || '') + '"></div></div>' +
      '<div class="row"><div style="flex:1"><label class="f">Stok</label><input class="in" type="number" min="0" name="stock" required value="' + esc(v.stock) + '"></div>' +
      '<div style="flex:1"><label class="f">Rating (0-5)</label><input class="in" type="number" min="0" max="5" step="0.1" name="rating" required value="' + esc(v.rating) + '"></div></div>' +
      '<label class="f">Label (Baru / Terlaris / Diskon)</label><input class="in" name="label" maxlength="12" value="' + esc(v.label) + '">' +
      '<label class="f">Deskripsi</label><textarea class="in" name="desc" rows="3">' + esc(v.desc) + '</textarea>' +
      '<label class="f">Foto produk (opsional)</label><input class="in" type="file" accept="image/*" data-ch="adm-photo">' +
      '<button class="btn full" style="margin-top:14px">Simpan</button></form>';
  }

  function saveProduct(fd, id) {
    const old = id ? Products.get(id) : null;
    return Products.save({ id: id || '', name: fd.get('name'), category: fd.get('category'), price: fd.get('price'), discount: fd.get('discount'), stock: fd.get('stock'),
      rating: fd.get('rating'), label: fd.get('label'), desc: fd.get('desc'), image: pendingImage || '', sold: old ? old.sold : 0, createdAt: old ? old.createdAt : Date.now() });
  }

  function setStatus(id, status) {
    const os = Store.arr('orders'); const o = os.find(x => x.id === id);
    if (!o || o.status === 'Dibatalkan' || !STATUSES.includes(status)) return;
    if (status === 'Dibatalkan') o.items.forEach(i => Products.adjust(i.id, i.qty, -i.qty)); // kembalikan stok
    o.status = status; Store.set('orders', os);
  }

  function act(name, el) {
    const id = el.dataset.id;
    if (name === 'adm-tab') { tab = el.dataset.tab; UI.render(false); }
    else if (name === 'adm-lock') { unlocked = false; UI.render(false); }
    else if (name === 'adm-newprod') UI.modal(prodForm(null));
    else if (name === 'adm-edit') { const p = Products.get(id); if (p) UI.modal(prodForm(p)); }
    else if (name === 'adm-del') UI.confirm('Hapus produk ini?', 'adm-dodel', id);
    else if (name === 'adm-dodel') { Products.remove(id); UI.close(); UI.toast('Produk dihapus.'); UI.render(false); }
    else if (name === 'adm-delcat') { const r = Products.removeCategory(el.dataset.name); UI.toast(r.ok ? 'Kategori dihapus.' : r.error); UI.render(false); }
  }
  function change(name, el) {
    if (name === 'adm-stock') { Products.setStock(el.dataset.id, Number(el.value)); UI.toast('Stok diperbarui.'); }
    else if (name === 'adm-status') { setStatus(el.dataset.id, el.value); UI.toast('Status pesanan diperbarui.'); UI.render(false); }
    else if (name === 'adm-photo') readImage(el.files[0], 480, d => { if (d) { pendingImage = d; UI.toast('Foto dimuat.'); } else UI.toast('Berkas bukan gambar valid.'); });
  }
  return { gate, saveProduct, act, change, html: () => (unlocked ? bodyHtml() : gateHtml()), isAdminAct: n => n.indexOf('adm-') === 0 };
})();
