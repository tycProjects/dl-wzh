/* User preferences (theme, accent, background, sizes...) - iOS-like settings. */
const Prefs = (() => {
  const LOW = (navigator.deviceMemory || 4) <= 2;
  const DEF = { theme: 'dark', accent: '#B7FF2A', bg: 'aurora', wall: 'Sidi Bou Said', zoom: 1, tile: 1, anim: !LOW, video: !LOW, skip: true, layout: 'grid', hideDead: true, zap: true, zapSecs: 6 };
  let p = { ...DEF, ...(Store.get('prefs', {}) || {}) };
  const WALLS = ['Sidi Bou Said', 'Carthage', 'Amphitheatre of El Jem', 'Eiffel Tower', 'Burj Khalifa', 'Giza pyramid complex'];
  function apply() {
    const r = document.documentElement;
    r.dataset.theme = p.theme; r.dataset.anim = p.anim ? 'on' : 'off'; r.dataset.bg = p.bg;
    r.style.setProperty('--lime', p.accent); r.style.setProperty('--tile', p.tile);
    if (document.body) document.body.style.zoom = p.zoom;
    const wall = document.getElementById('wall');
    if (wall) {
      if (p.bg === 'photo' && window.Photos) Photos.wiki(p.wall).then(u => { if (u && p.bg === 'photo') wall.style.backgroundImage = `url(${u})`; });
      else wall.style.backgroundImage = '';
    }
  }
  return {
    DEF, WALLS, get: k => p[k],
    set(k, v) { p[k] = v; Store.set('prefs', p); apply(); },
    reset() { p = { ...DEF }; Store.set('prefs', p); apply(); },
    apply
  };
})();
