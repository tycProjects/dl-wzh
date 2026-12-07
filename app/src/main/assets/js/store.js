/* Small localStorage wrapper (works even if storage is blocked). */
const Store = (() => {
  const mem = {};
  const get = (k, d) => { try { const v = localStorage.getItem('tt_' + k); return v == null ? (k in mem ? mem[k] : d) : JSON.parse(v); } catch (e) { return k in mem ? mem[k] : d; } };
  const set = (k, v) => { mem[k] = v; try { localStorage.setItem('tt_' + k, JSON.stringify(v)); } catch (e) {} };
  return {
    get, set,
    favs: () => get('favs', []),
    recent: () => get('recent', []),
    isFav: (url) => get('favs', []).some(c => c.url === url),
    toggleFav(ch) {
      let f = get('favs', []);
      const had = f.some(c => c.url === ch.url);
      f = had ? f.filter(c => c.url !== ch.url) : [slim(ch), ...f];
      set('favs', f); return !had;
    },
    pushRecent(ch) {
      const r = [slim(ch), ...get('recent', []).filter(c => c.url !== ch.url)].slice(0, 24);
      set('recent', r);
    }
  };
  function slim(c) { return { name: c.name, logo: c.logo, url: c.url, group: c.group, country: c.country, cat: c.cat, tvgId: c.tvgId }; }
})();
