/* Movies, series, actors and trailers via TMDB (free API key from themoviedb.org/settings/api). */
const TMDB = (() => {
  const API = 'https://api.themoviedb.org/3';
  const IMG = 'https://image.tmdb.org/t/p/';
  const cache = new Map();
  const key = () => (Store.get('tmdbKey', '') || (window.TAYRO_CONFIG && window.TAYRO_CONFIG.tmdbKey) || '').trim();
  const lang = () => Store.get('lang', 'en-US');

  async function get(path, params = {}) {
    const k = key(); if (!k) throw new Error('NO_KEY');
    const u = new URL(API + path);
    const bearer = k.length > 60;
    if (!bearer) u.searchParams.set('api_key', k);
    u.searchParams.set('language', lang());
    for (const [a, b] of Object.entries(params)) u.searchParams.set(a, b);
    const ck = u.toString();
    if (cache.has(ck)) return cache.get(ck);
    const r = await fetch(u, bearer ? { headers: { Authorization: 'Bearer ' + k } } : {});
    if (r.status === 401) throw new Error('BAD_KEY');
    if (!r.ok) throw new Error('HTTP ' + r.status);
    const j = await r.json(); cache.set(ck, j); return j;
  }

  const GENRES = {
    movie: [['Action',28],['Comedy',35],['Drama',18],['Thriller',53],['Horror',27],['Sci-Fi',878],['Animation',16],['Romance',10749],['Crime',80],['Documentary',99]],
    tv: [['Action & Adventure',10759],['Comedy',35],['Drama',18],['Crime',80],['Sci-Fi & Fantasy',10765],['Animation',16],['Documentary',99],['Kids',10762]]
  };

  return {
    key, lang, get,
    img: (p, s = 'w500') => p ? IMG + s + p : '',
    rails(kind) {
      const k = kind === 'tv' ? 'tv' : 'movie';
      const base = [
        ['Trending this week', () => get(`/trending/${k}/week`)],
        ['Top rated of all time', () => get(`/${k}/top_rated`)],
        [k === 'movie' ? 'Now in cinemas' : 'On the air', () => get(k === 'movie' ? '/movie/now_playing' : '/tv/on_the_air')],
        ['Arabic ' + (k === 'movie' ? 'cinema' : 'series'), () => get(`/discover/${k}`, { with_original_language: 'ar', sort_by: 'popularity.desc' })],
        ['Français', () => get(`/discover/${k}`, { with_original_language: 'fr', sort_by: 'popularity.desc' })]
      ];
      const gen = GENRES[k].map(([n, id]) => [n, () => get(`/discover/${k}`, { with_genres: id, sort_by: 'popularity.desc', 'vote_count.gte': 200 })]);
      return [...base, ...gen];
    },
    popularActors: () => get('/person/popular'),
    details: (kind, id) => get(`/${kind}/${id}`, { append_to_response: 'videos,credits', include_video_language: 'en,fr,ar,null' }),
    person: (id) => get(`/person/${id}`, { append_to_response: 'combined_credits' }),
    trailerKey(d) {
      const v = (d.videos && d.videos.results || []).filter(x => x.site === 'YouTube');
      const t = v.find(x => x.type === 'Trailer' && x.official) || v.find(x => x.type === 'Trailer') || v.find(x => x.type === 'Teaser') || v[0];
      return t ? t.key : null;
    }
  };
})();
