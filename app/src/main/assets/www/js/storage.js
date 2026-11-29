'use strict';
/* Penyimpanan lokal dengan validasi dan penanganan data rusak. DEMO: tidak tersinkron antarperangkat. */
const Store = {
  PREFIX: 'myshop:',
  get(key, fallback) {
    try {
      const raw = localStorage.getItem(this.PREFIX + key);
      return raw === null ? fallback : JSON.parse(raw);
    } catch (e) {
      try { localStorage.removeItem(this.PREFIX + key); } catch (_) { /* abaikan */ }
      return fallback;
    }
  },
  set(key, value) {
    try { localStorage.setItem(this.PREFIX + key, JSON.stringify(value)); return true; }
    catch (e) { console.warn('Storage penuh/ditolak', e); return false; }
  },
  arr(key) { const v = this.get(key, []); return Array.isArray(v) ? v : []; },
  obj(key) { const v = this.get(key, {}); return v && typeof v === 'object' && !Array.isArray(v) ? v : {}; },
  resetAll() {
    try {
      Object.keys(localStorage).filter(k => k.startsWith(this.PREFIX)).forEach(k => localStorage.removeItem(k));
    } catch (e) { console.warn(e); }
  }
};

const fmtRp = n => 'Rp' + Math.round(Number(n) || 0).toLocaleString('id-ID');
const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* Baca gambar lalu perkecil agar hemat memori dan penyimpanan. */
function readImage(file, max, done) {
  if (!file || !/^image\//.test(file.type)) { done(null); return; }
  const fr = new FileReader();
  fr.onerror = () => done(null);
  fr.onload = () => {
    const img = new Image();
    img.onerror = () => done(null);
    img.onload = () => {
      const k = Math.min(1, max / Math.max(img.width, img.height));
      const c = document.createElement('canvas');
      c.width = Math.round(img.width * k); c.height = Math.round(img.height * k);
      c.getContext('2d').drawImage(img, 0, 0, c.width, c.height);
      done(c.toDataURL('image/jpeg', 0.8));
    };
    img.src = fr.result;
  };
  fr.readAsDataURL(file);
}
