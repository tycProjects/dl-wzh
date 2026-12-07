/* Photos from the internet: Wikipedia (landmarks) and iptv-org logos (channels without a logo). */
const Photos = (() => {
  const mem = new Map();
  async function wiki(title) {
    if (mem.has(title)) return mem.get(title);
    const key = 'ph_' + title, now = Date.now();
    try { const c = JSON.parse(localStorage.getItem(key) || 'null'); if (c && now - c.t < 6048e5) { mem.set(title, c.u); return c.u; } } catch (e) {}
    let u = '';
    try {
      const r = await fetch('https://en.wikipedia.org/api/rest_v1/page/summary/' + encodeURIComponent(title.replace(/ /g, '_')));
      if (r.ok) { const j = await r.json(); u = (j.thumbnail && j.thumbnail.source ? j.thumbnail.source.replace(/\/\d+px-/, '/900px-') : '') || (j.originalimage && j.originalimage.source) || ''; }
    } catch (e) {}
    mem.set(title, u);
    try { if (u) localStorage.setItem(key, JSON.stringify({ t: now, u })); } catch (e) {}
    return u;
  }
  async function summary(title) {
    const key = 'sm_' + title, now = Date.now();
    try { const c = JSON.parse(localStorage.getItem(key) || 'null'); if (c && now - c.t < 6048e5) return c.d; } catch (e) {}
    try {
      const r = await fetch('https://en.wikipedia.org/api/rest_v1/page/summary/' + encodeURIComponent(title.replace(/ /g, '_')));
      if (!r.ok) return null;
      const j = await r.json();
      const d = { title: j.title || title, desc: j.description || '', text: j.extract || '', img: j.thumbnail ? j.thumbnail.source.replace(/\/\d+px-/, '/500px-') : '', big: j.thumbnail ? j.thumbnail.source.replace(/\/\d+px-/, '/1000px-') : '', url: (j.content_urls && j.content_urls.desktop && j.content_urls.desktop.page) || '' };
      try { localStorage.setItem(key, JSON.stringify({ t: now, d })); } catch (e) {}
      return d;
    } catch (e) { return null; }
  }
  let logosP = null;
  function logos() {
    if (!logosP) logosP = fetch('https://iptv-org.github.io/api/logos.json').then(r => r.json()).then(a => { const m = new Map(); for (const x of a) if (x.channel && x.url && !m.has(x.channel.toLowerCase())) m.set(x.channel.toLowerCase(), x.url); return m; }).catch(() => new Map());
    return logosP;
  }
  return {
    wiki, summary,
    wikiMany: async titles => (await Promise.all(titles.map(wiki))).filter(Boolean),
    logo: async (id, name, cc) => { const m = await logos(); const ks = [id && id.replace(/@.*$/, ''), id, name && cc ? name.replace(/[^A-Za-z0-9]/g, '') + '.' + cc : ''].filter(Boolean).map(k => k.toLowerCase()); for (const k of ks) if (m.get(k)) return m.get(k); return ''; }
  };
})();
