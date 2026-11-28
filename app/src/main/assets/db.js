// Camada de dados local. Para ligar um banco online, troque apenas este arquivo.
const DB = (() => {
  const KEY = 'limidy.v1', ACC = 'limidy.accounts', urls = {};
  const read = (k, fallback) => { try { return JSON.parse(localStorage.getItem(k)) || fallback; } catch { return fallback; } };
  const index = () => read(ACC, { active: '', list: [''] });
  const keyOf = id => id ? KEY + '.' + id : KEY;
  const writeIndex = i => localStorage.setItem(ACC, JSON.stringify(i));
  // ids de todas as mídias citadas no estado de uma conta
  const mediaOf = o => !o || typeof o !== 'object' ? [] : Object.entries(o).flatMap(([k, v]) => ['media', 'audio', 'avatar', 'banner'].includes(k) && typeof v === 'string' ? [v] : mediaOf(v));
  const initial = () => ({
    me: { name: 'Você', handle: 'voce', bio: '', avatar: null, banner: null },
    posts: [], seen: [], stories: [], reposts: [], liked: [], saved: [], following: [], hidden: [], comments: {}, gifts: {},
    chats: {}, notes: [{ icon: '🎉', text: 'Bem-vindo ao LiMidy! Você ganhou 100 moedas.', ts: Date.now() }], unread: 1,
    wallet: { coins: 100, history: [{ text: 'Bônus de boas-vindas', value: 100, ts: Date.now() }], checkin: '', streak: 0, day: '', watched: 0 },
    settings: { autoscroll: false }
  });
  let idb;
  const open = () => idb || (idb = new Promise((ok, fail) => {
    const r = indexedDB.open('limidy', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('media');
    r.onsuccess = () => ok(r.result);
    r.onerror = () => fail(r.error);
  }));
  const tx = async (mode, fn) => {
    const db = await open();
    return new Promise((ok, fail) => {
      const t = db.transaction('media', mode), r = fn(t.objectStore('media'));
      t.oncomplete = () => ok(r.result);
      t.onerror = t.onabort = () => fail(t.error);
    });
  };
  return {
    load() { return Object.assign(initial(), read(keyOf(index().active), null)); },
    save(state) { localStorage.setItem(keyOf(index().active), JSON.stringify(state)); },
    accounts() {
      const i = index();
      return i.list.map(id => ({ id, active: id === i.active, ...Object.assign(initial(), read(keyOf(id), null)).me }));
    },
    addAccount(name, handle) {
      const i = index(), id = Date.now().toString(36), state = initial();
      Object.assign(state.me, { name, handle });
      localStorage.setItem(keyOf(id), JSON.stringify(state));
      i.list.push(id); i.active = id; writeIndex(i);
    },
    switchAccount(id) { const i = index(); i.active = id; writeIndex(i); },
    async removeAccount() {
      const i = index(), key = keyOf(i.active), media = mediaOf(read(key, {}));
      localStorage.removeItem(key);
      i.list = i.list.filter(x => x !== i.active); i.active = i.list[0]; writeIndex(i);
      for (const m of media) await this.remove(m);
    },
    async put(blob) {
      const id = 'm' + Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
      await tx('readwrite', s => s.put(blob, id));
      return id;
    },
    async url(id) {
      if (!urls[id]) {
        const blob = await tx('readonly', s => s.get(id));
        if (!blob) return '';
        urls[id] = URL.createObjectURL(blob);
      }
      return urls[id];
    },
    async remove(id) {
      if (!id) return;
      URL.revokeObjectURL(urls[id]); delete urls[id];
      await tx('readwrite', s => s.delete(id));
    },
    async reset() {
      index().list.forEach(id => localStorage.removeItem(keyOf(id)));
      localStorage.removeItem(ACC);
      await tx('readwrite', s => s.clear());
    }
  };
})();
