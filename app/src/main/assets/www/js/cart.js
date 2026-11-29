'use strict';
const notifyChange = () => document.dispatchEvent(new CustomEvent('shop:change'));

const Cart = (() => {
  let items = Store.arr('cart').filter(i => i && typeof i.id === 'string' && Number.isInteger(i.qty) && i.qty > 0);
  const sync = () => {
    items = items.map(i => { const p = Products.get(i.id); return p ? { id: i.id, qty: Math.min(i.qty, p.stock) } : null; }).filter(i => i && i.qty > 0);
    Store.set('cart', items); notifyChange();
  };
  sync();
  return {
    add(id, q = 1) {
      const p = Products.get(id);
      if (!p) return { ok: false, msg: 'Produk tidak ditemukan.' };
      if (p.stock < 1) return { ok: false, msg: 'Stok habis.' };
      const cur = items.find(i => i.id === id);
      const next = (cur ? cur.qty : 0) + q;
      if (next > p.stock) return { ok: false, msg: 'Stok hanya tersisa ' + p.stock + '.' };
      if (cur) cur.qty = next; else items.push({ id, qty: q });
      sync(); return { ok: true, msg: 'Ditambahkan ke keranjang.' };
    },
    setQty(id, q) {
      const p = Products.get(id); const cur = items.find(i => i.id === id);
      if (!p || !cur) return { ok: false, msg: 'Item tidak ada.' };
      if (q < 1) { this.remove(id); return { ok: true, msg: '' }; }
      if (q > p.stock) return { ok: false, msg: 'Stok hanya tersisa ' + p.stock + '.' };
      cur.qty = q; sync(); return { ok: true, msg: '' };
    },
    remove(id) { items = items.filter(i => i.id !== id); sync(); },
    clear() { items = []; sync(); },
    lines() { return items.map(i => { const p = Products.get(i.id); return { p, qty: i.qty, sub: Products.price(p) * i.qty }; }); },
    count: () => items.reduce((a, i) => a + i.qty, 0),
    subtotal() { return this.lines().reduce((a, l) => a + l.sub, 0); },
    shipping() { const s = this.subtotal(); return s === 0 || s >= 500000 ? 0 : 15000; },
    total() { return this.subtotal() + this.shipping(); }
  };
})();

const Wishlist = (() => {
  let ids = Store.arr('wishlist').filter(x => typeof x === 'string');
  return {
    has: id => ids.includes(id),
    toggle(id) { ids = ids.includes(id) ? ids.filter(x => x !== id) : ids.concat(id); Store.set('wishlist', ids); return ids.includes(id); },
    list: () => ids.map(id => Products.get(id)).filter(Boolean)
  };
})();
