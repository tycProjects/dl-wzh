/* Channels: M3U loading from iptv-org (free public playlists) + user playlists. Logos come from tvg-logo. */
const Channels = (() => {
  const BASE = 'https://iptv-org.github.io/iptv';
  const cache = new Map();
  let blocked = null;
  let hideFn = () => true;
  const DEAD = 'tt_dead', TTL = 3 * 864e5;
  const deadMap = () => { try { const m = JSON.parse(localStorage.getItem(DEAD) || '{}'), now = Date.now(); let ch = false; for (const k in m) if (now - m[k] > TTL) { delete m[k]; ch = true; } if (ch) localStorage.setItem(DEAD, JSON.stringify(m)); return m; } catch (e) { return {}; } };
  const isDead = u => !!deadMap()[u];
  const saveDead = m => { try { localStorage.setItem(DEAD, JSON.stringify(m)); } catch (e) {} };
  const vis = l => hideFn() ? (m => l.filter(c => !m[c.url]))(deadMap()) : l;
  const norm = n => n.toLowerCase().replace(/\b(hd|fhd|sd|uhd|4k|tv|channel|chaine|chaîne)\b/g, '').replace(/[^\p{L}\p{N}]/gu, '');
  const TOP = /watani|hannibal|nessma|attessia|hiwar|carthage|telvza|tunisna|janoubia|tunis|bein|jazeera|arabiya|france ?24|tf1|m6|canal|arte|euronews|bbc|cnn|sky|rai ?\d|mbc|rotana|abu dhabi|dubai|ssc|sharjah/i;
  /* clean a parsed list: merge duplicate names (keep backup urls), rank logos / known channels first, push geo-blocked & part-time ones last */
  function tidy(list) {
    const by = new Map();
    for (const c of list) {
      const k = norm(c.name) + '|' + (c.country || '');
      if (!k.startsWith('|') && by.has(k)) { const f = by.get(k); (f.alts = f.alts || []).push(c.url); if (!f.logo && c.logo) f.logo = c.logo; continue; }
      by.set(k || c.url, c);
    }
    const sc = c => (TOP.test(c.name) ? 3 : 0) + (c.logo ? 2 : 0) + (/\b(hd|fhd|1080|720)\b/i.test(c.name) ? 1 : 0) - (c.geo ? 3 : 0) - (c.part ? 2 : 0);
    return [...by.values()].map((c, i) => [c, i]).sort((a, b) => sc(b[0]) - sc(a[0]) || a[1] - b[1]).map(x => x[0]);
  }
  /* probe a stream: ok / dead / unknown. In the app (APK/EXE) there is no CORS wall, so a network error means dead. */
  const native = /androidplatform|Electron/i.test(location.host + navigator.userAgent);
  async function probe(url) {
    const ctl = new AbortController(), to = setTimeout(() => ctl.abort(), 7000);
    try {
      const r = await fetch(url, { signal: ctl.signal, cache: 'no-store' });
      if (!r.ok) return 'dead';
      if (/\.m3u8|mpegurl/i.test(url + (r.headers.get('content-type') || ''))) { const t = (await r.text()).slice(0, 400); return /#EXTM3U/.test(t) ? 'ok' : 'dead'; }
      return 'ok';
    } catch (e) { return e.name === 'AbortError' ? 'dead' : (native ? 'dead' : 'unknown'); }
    finally { clearTimeout(to); }
  }

  // [code, English name, Arabic name]
  const COUNTRIES = [
    ['tn','Tunisia','تونس'],['dz','Algeria','الجزائر'],['ma','Morocco','المغرب'],['ly','Libya','ليبيا'],['eg','Egypt','مصر'],
    ['sa','Saudi Arabia','السعودية'],['ae','United Arab Emirates','الإمارات'],['qa','Qatar','قطر'],['kw','Kuwait','الكويت'],['bh','Bahrain','البحرين'],
    ['om','Oman','عمان'],['jo','Jordan','الأردن'],['lb','Lebanon','لبنان'],['iq','Iraq','العراق'],['sy','Syria','سوريا'],['ps','Palestine','فلسطين'],
    ['sd','Sudan','السودان'],['mr','Mauritania','موريتانيا'],['ye','Yemen','اليمن'],
    ['fr','France','فرنسا'],['gb','United Kingdom','بريطانيا'],['us','United States','أمريكا'],['ca','Canada','كندا'],['de','Germany','ألمانيا'],
    ['es','Spain','إسبانيا'],['it','Italy','إيطاليا'],['pt','Portugal','البرتغال'],['nl','Netherlands','هولندا'],['be','Belgium','بلجيكا'],
    ['ch','Switzerland','سويسرا'],['at','Austria','النمسا'],['se','Sweden','السويد'],['no','Norway','النرويج'],['dk','Denmark','الدنمارك'],
    ['pl','Poland','بولندا'],['ro','Romania','رومانيا'],['gr','Greece','اليونان'],['tr','Turkey','تركيا'],['ru','Russia','روسيا'],['ua','Ukraine','أوكرانيا'],
    ['ir','Iran','إيران'],['il','Israel','إسرائيل'],['in','India','الهند'],['pk','Pakistan','باكستان'],['bd','Bangladesh','بنغلاديش'],['cn','China','الصين'],
    ['jp','Japan','اليابان'],['kr','South Korea','كوريا الجنوبية'],['id','Indonesia','إندونيسيا'],['my','Malaysia','ماليزيا'],['ph','Philippines','الفلبين'],
    ['th','Thailand','تايلاند'],['vn','Vietnam','فيتنام'],['au','Australia','أستراليا'],['nz','New Zealand','نيوزيلندا'],
    ['br','Brazil','البرازيل'],['ar','Argentina','الأرجنتين'],['mx','Mexico','المكسيك'],['co','Colombia','كولومبيا'],['cl','Chile','تشيلي'],['pe','Peru','بيرو'],
    ['ng','Nigeria','نيجيريا'],['za','South Africa','جنوب أفريقيا'],['sn','Senegal','السنغال'],['ci','Ivory Coast','ساحل العاج'],['ke','Kenya','كينيا'],['gh','Ghana','غانا'],['cm','Cameroon','الكاميرون']
  ].map(([code, en, ar]) => ({ code, en, ar, flag: flag(code) }));

  const WORLD = [
    { name: 'iptv-org · All', note: 'all', url: 'https://iptv-org.github.io/iptv/index.m3u' },
    { name: 'iptv-org · By country', note: 'A-Z', url: 'https://iptv-org.github.io/iptv/index.country.m3u' },
    { name: 'Free-TV', note: 'curated', url: 'https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8' },
    { name: 'World IP TV', note: 'Romaxa55', url: 'https://raw.githubusercontent.com/Romaxa55/world_ip_tv/main/output/index.m3u' }
  ];
  const CATEGORIES = ['news','sports','movies','series','kids','music','entertainment','documentary','religious','comedy','culture','animation','general'];

  function flag(cc) { return [...cc.toUpperCase()].map(c => String.fromCodePoint(0x1F1E6 + c.charCodeAt(0) - 65)).join(''); }
  const nameOf = cc => (COUNTRIES.find(c => c.code === cc) || { en: cc.toUpperCase() }).en;

  async function loadBlocked() {
    if (blocked) return blocked;
    blocked = new Set();
    try { const r = await fetch('data/blocklist.json'); const j = await r.json(); (j.urls || []).forEach(u => blocked.add(u)); } catch (e) {}
    return blocked;
  }

  function guessCat(group, name) {
    const s = (group + ' ' + name).toLowerCase();
    for (const c of CATEGORIES) if (s.includes(c)) return c;
    if (/bein|sport|foot|match|ligue|liga|premier/.test(s)) return 'sports';
    if (/film|cine|cinéma|movie|ciné/.test(s)) return 'movies';
    if (/quran|coran|islam|sunna|iqra/.test(s)) return 'religious';
    if (/cartoon|toon|junior|baby|spacetoon/.test(s)) return 'kids';
    return 'general';
  }

  function parseM3U(text, country) {
    const out = [], lines = text.split(/\r?\n/);
    let cur = null;
    for (const raw of lines) {
      const line = raw.trim();
      if (!line) continue;
      if (line.startsWith('#EXTINF')) {
        const attr = k => { const m = line.match(new RegExp(k + '="([^"]*)"', 'i')); return m ? m[1] : ''; };
        const name = (line.split(/,(?=[^,]*$)/)[1] || attr('tvg-name') || 'Channel').trim();
        const group = attr('group-title');
        cur = { geo: /geo-?block/i.test(name), part: /not 24\/7|24\/7 not/i.test(name), name: name.replace(/\s*\[.*?\]|\s*\(\d{3,4}p\)/g, '').trim() || name, logo: attr('tvg-logo'), group, tvgId: attr('tvg-id'), country: country || ((attr('tvg-id').match(/\.([a-z]{2})(?:@|$)/i) || [])[1] || (attr('tvg-country') || '').split(';')[0]).toLowerCase() };
        cur.cat = guessCat(group, name);
      } else if (!line.startsWith('#') && cur) {
        cur.url = line; out.push(cur); cur = null;
      }
    }
    return out;
  }

  async function fetchText(url) {
    const ctl = new AbortController(); const to = setTimeout(() => ctl.abort(), 20000);
    try { const r = await fetch(url, { signal: ctl.signal }); if (!r.ok) throw new Error('HTTP ' + r.status); return await r.text(); }
    finally { clearTimeout(to); }
  }

  async function load(url, country) {
    if (cache.has(url)) return cache.get(url);
    const [text, bl] = await Promise.all([fetchText(url), loadBlocked()]);
    const seen = new Set();
    let parsed = parseM3U(text, country);
    if (!parsed.length && /#EXT-X-(STREAM-INF|TARGETDURATION|MEDIA-SEQUENCE)/.test(text)) { let host = 'Stream'; try { host = new URL(url).hostname; } catch (e) {} parsed = [{ name: host, logo: '', url, group: 'Direct stream', country: '', cat: 'general' }]; }
    const list = parsed.filter(c => {
      if (!/^https?:/i.test(c.url) || bl.has(c.url) || seen.has(c.url)) return false;
      seen.add(c.url); return true;
    });
    const out = tidy(list);
    cache.set(url, out);
    return out;
  }

  return {
    COUNTRIES, CATEGORIES, WORLD, nameOf, flag,
    multi: async (codes) => { const r = await Promise.allSettled(codes.map(c => load(`${BASE}/countries/${c}.m3u`, c))); const seen = new Set(); return vis(r.flatMap(x => x.status === 'fulfilled' ? x.value : []).filter(c => !seen.has(c.url) && seen.add(c.url))); },
    country: cc => load(`${BASE}/countries/${cc}.m3u`, cc).then(vis),
    category: cat => load(`${BASE}/categories/${cat}.m3u`).then(vis),
    custom: (url) => load(url).then(vis),
    fromText: async (text) => { const bl = await loadBlocked(); return parseM3U(text).filter(c => /^https?:/i.test(c.url) && !bl.has(c.url)); },
    markBad(url) { const m = deadMap(); m[url] = Date.now(); saveDead(m); },
    deadCount: () => Object.keys(deadMap()).length,
    resetDead() { saveDead({}); },
    setHide(fn) { hideFn = fn; },
    probe, native, isDead
  };
})();
