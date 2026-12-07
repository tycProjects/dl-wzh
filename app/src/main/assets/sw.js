/* TAYRO TV: offline shell. Network first, cache fallback. Streams/APIs are never cached. */
const V = 'tayro-v3.5', SHELL = ['./', 'index.html', 'css/app.css', 'js/app.js', 'js/sound.js', 'js/store.js', 'js/photos.js', 'js/prefs.js', 'js/channels.js', 'js/config.js', 'js/tmdb.js', 'img/tayrotv-logo.png'];
self.addEventListener('install', e => { e.waitUntil(caches.open(V).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()).catch(() => {})); });
self.addEventListener('activate', e => { e.waitUntil(caches.keys().then(k => Promise.all(k.filter(x => x !== V).map(x => caches.delete(x)))).then(() => self.clients.claim())); });
self.addEventListener('fetch', e => {
  const r = e.request, u = new URL(r.url);
  if (r.method !== 'GET' || u.origin !== location.origin || /\.(mp4|m3u8|ts)$/i.test(u.pathname)) return;
  e.respondWith(fetch(r).then(res => { const cp = res.clone(); caches.open(V).then(c => c.put(r, cp)).catch(() => {}); return res; }).catch(() => caches.match(r)));
});
