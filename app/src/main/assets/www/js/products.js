'use strict';
const Products = (() => {
  const PALETTE = { Fashion: ['#F3E3DD', '#D94A42'], Elektronik: ['#E2E8F0', '#334155'], Rumah: ['#E8EFE4', '#4D7C5B'], Aksesori: ['#F1E9D8', '#A16207'] };
  const DEFAULT_CATS = ['Fashion', 'Elektronik', 'Rumah', 'Aksesori'];
  const DAY = 86400000;
  const seed = () => {
    const n = Date.now();
    const mk = (i, name, price, discount, category, stock, rating, sold, label, age, desc) =>
      ({ id: 'p' + i, name, price, discount, desc, image: '', category, stock, rating, sold, label, createdAt: n - age * DAY });
    return [
      mk(1, 'Kemeja Linen Oxford', 249000, 199000, 'Fashion', 24, 4.8, 320, 'Diskon', 40, 'Kemeja linen ringan, nyaman dipakai seharian dan mudah dipadukan.'),
      mk(2, 'Jaket Bomber Minimalis', 459000, 0, 'Fashion', 12, 4.6, 140, '', 20, 'Jaket bomber dengan bahan water-resistant dan potongan modern.'),
      mk(3, 'Earbuds Nirkabel Pro', 599000, 499000, 'Elektronik', 30, 4.7, 510, 'Terlaris', 90, 'Earbuds dengan peredam bising aktif dan baterai hingga 24 jam.'),
      mk(4, 'Smartwatch Slim 2', 899000, 0, 'Elektronik', 8, 4.5, 95, 'Baru', 3, 'Jam pintar tipis dengan pemantau aktivitas dan layar AMOLED.'),
      mk(5, 'Lampu Meja LED Kayu', 189000, 159000, 'Rumah', 40, 4.9, 410, 'Terlaris', 60, 'Lampu meja hangat dengan tiga tingkat kecerahan.'),
      mk(6, 'Set Gelas Keramik 4 pcs', 129000, 0, 'Rumah', 0, 4.4, 60, '', 15, 'Set gelas keramik matte, aman untuk microwave.'),
      mk(7, 'Tas Selempang Kanvas', 219000, 179000, 'Aksesori', 18, 4.7, 230, 'Diskon', 10, 'Tas selempang kanvas tebal dengan banyak kompartemen.'),
      mk(8, 'Topi Baseball Polos', 89000, 0, 'Aksesori', 55, 4.3, 75, 'Baru', 2, 'Topi katun polos dengan tali belakang yang dapat diatur.')
    ];
  };

  const valid = p => p && typeof p.id === 'string' && typeof p.name === 'string' && p.name.trim() &&
    Number.isFinite(p.price) && p.price >= 0 && Number.isFinite(p.discount) && p.discount >= 0 &&
    Number.isInteger(p.stock) && p.stock >= 0 && Number.isFinite(p.rating) && typeof p.category === 'string';

  let list = Store.arr('products').filter(valid);
  let cats = Store.arr('categories').filter(c => typeof c === 'string' && c.trim());
  if (!list.length) { list = seed(); persist(); }
  if (!cats.length) { cats = DEFAULT_CATS.slice(); persist(); }

  function persist() { Store.set('products', list); Store.set('categories', cats); }

  function art(name, category) {
    const [bg, fg] = PALETTE[category] || ['#EEEEEE', '#555555'];
    const ini = String(name || '?').split(/\s+/).slice(0, 2).map(w => w[0] || '').join('').toUpperCase();
    const svg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 400 400'><rect width='400' height='400' fill='" + bg +
      "'/><circle cx='200' cy='190' r='105' fill='" + fg + "' opacity='.12'/><text x='200' y='225' font-size='92' font-weight='700' text-anchor='middle' fill='" +
      fg + "' font-family='sans-serif'>" + esc(ini) + '</text></svg>';
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }

  const api = {
    art,
    categories: () => cats.slice(),
    all: () => list.slice(),
    get: id => list.find(p => p.id === id) || null,
    price: p => (p.discount > 0 && p.discount < p.price ? p.discount : p.price),
    image: p => p.image || art(p.name, p.category),
    status: p => (p.stock > 0 ? 'Tersedia' : 'Habis'),
    save(input) {
      const p = {
        id: input.id || 'p' + Date.now().toString(36),
        name: String(input.name || '').trim(),
        price: Number(input.price), discount: Number(input.discount) || 0,
        desc: String(input.desc || '').trim(), image: input.image || '',
        category: input.category, stock: Math.floor(Number(input.stock)),
        rating: Number(input.rating), sold: Number(input.sold) || 0,
        label: String(input.label || '').trim(), createdAt: input.createdAt || Date.now()
      };
      if (!p.name) return { ok: false, error: 'Nama produk wajib diisi.' };
      if (!(p.price > 0)) return { ok: false, error: 'Harga harus lebih dari 0.' };
      if (p.discount && p.discount >= p.price) return { ok: false, error: 'Harga diskon harus lebih kecil dari harga normal.' };
      if (!(p.stock >= 0)) return { ok: false, error: 'Stok tidak valid.' };
      if (!(p.rating >= 0 && p.rating <= 5)) return { ok: false, error: 'Rating harus 0 sampai 5.' };
      if (!cats.includes(p.category)) return { ok: false, error: 'Pilih kategori yang valid.' };
      const i = list.findIndex(x => x.id === p.id);
      if (i >= 0) list[i] = Object.assign({}, list[i], p); else list.unshift(p);
      persist();
      return { ok: true, product: p };
    },
    setStock(id, stock) { const p = list.find(x => x.id === id); if (p && stock >= 0) { p.stock = Math.floor(stock); persist(); } },
    adjust(id, deltaStock, deltaSold) {
      const p = list.find(x => x.id === id);
      if (p) { p.stock = Math.max(0, p.stock + deltaStock); p.sold = Math.max(0, p.sold + deltaSold); persist(); }
    },
    remove(id) { list = list.filter(p => p.id !== id); persist(); },
    addCategory(name) {
      const n = String(name || '').trim();
      if (!n) return { ok: false, error: 'Nama kategori kosong.' };
      if (cats.some(c => c.toLowerCase() === n.toLowerCase())) return { ok: false, error: 'Kategori sudah ada.' };
      cats.push(n); persist(); return { ok: true };
    },
    removeCategory(name) {
      if (list.some(p => p.category === name)) return { ok: false, error: 'Masih ada produk di kategori ini.' };
      cats = cats.filter(c => c !== name); persist(); return { ok: true };
    },
    query({ q = '', cat = 'all', sort = 'pop', inStock = false } = {}) {
      const s = q.trim().toLowerCase();
      let r = list.filter(p => (cat === 'all' || p.category === cat) && (!inStock || p.stock > 0) &&
        (!s || p.name.toLowerCase().includes(s) || p.desc.toLowerCase().includes(s) || p.category.toLowerCase().includes(s)));
      const by = { pop: (a, b) => b.sold - a.sold, low: (a, b) => api.price(a) - api.price(b), high: (a, b) => api.price(b) - api.price(a), new: (a, b) => b.createdAt - a.createdAt, stock: (a, b) => b.stock - a.stock };
      return r.sort(by[sort] || by.pop);
    }
  };
  return api;
})();

/* Fallback gambar: bila gagal dimuat, ganti dengan ilustrasi lokal. */
document.addEventListener('error', e => {
  const t = e.target;
  if (t && t.tagName === 'IMG' && !t.dataset.fb) { t.dataset.fb = '1'; t.src = Products.art(t.alt, t.dataset.cat); }
}, true);
