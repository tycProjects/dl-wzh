'use strict';
const Checkout = (() => {
  const STATUS_FIRST = 'Menunggu Pembayaran (Simulasi)';
  const PAYMENTS = { transfer: 'Transfer Bank', ewallet: 'E-Wallet', cod: 'COD' };
  const phoneOk = v => /^(\+62|62|0)8[0-9]{8,12}$/.test(String(v).replace(/[\s-]/g, ''));

  function place(f) {
    const lines = Cart.lines();
    if (!lines.length) return { ok: false, error: 'Keranjang kosong.' };
    if (!f.name.trim()) return { ok: false, error: 'Nama penerima wajib diisi.' };
    if (!phoneOk(f.phone)) return { ok: false, error: 'Nomor telepon tidak valid (contoh 08123456789).' };
    if (f.address.trim().length < 10) return { ok: false, error: 'Alamat pengiriman minimal 10 karakter.' };
    if (!PAYMENTS[f.payment]) return { ok: false, error: 'Pilih metode pembayaran.' };
    for (const l of lines) {
      if (l.qty > l.p.stock) return { ok: false, error: 'Stok "' + l.p.name + '" tersisa ' + l.p.stock + '.' };
    }
    const order = {
      id: 'ORD-' + Date.now().toString(36).toUpperCase(),
      date: Date.now(), customer: f.name.trim(), phone: f.phone.trim(), address: f.address.trim(), note: (f.note || '').trim(),
      items: lines.map(l => ({ id: l.p.id, name: l.p.name, price: Products.price(l.p), qty: l.qty })),
      subtotal: Cart.subtotal(), shipping: Cart.shipping(), total: Cart.total(),
      payment: PAYMENTS[f.payment], status: STATUS_FIRST
    };
    lines.forEach(l => Products.adjust(l.p.id, -l.qty, l.qty));
    const orders = Store.arr('orders'); orders.unshift(order); Store.set('orders', orders);
    Cart.clear();
    return { ok: true, order };
  }
  return { place, PAYMENTS, STATUS_FIRST, orders: () => Store.arr('orders').filter(o => o && o.id && Array.isArray(o.items)) };
})();
