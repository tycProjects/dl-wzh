const S = DB.load();
const $ = (s, el = document) => el.querySelector(s);
const $$ = (s, el = document) => [...el.querySelectorAll(s)];
const esc = t => String(t ?? '').replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const save = () => { try { DB.save(S); } catch { toast('Armazenamento cheio'); } };
const today = () => new Date().toLocaleDateString('sv');
const num = n => n >= 1e6 ? (n / 1e6).toFixed(1) + 'M' : n >= 1e3 ? (n / 1e3).toFixed(1) + 'K' : String(n);
const ago = ts => { const s = (Date.now() - ts) / 1e3 | 0, m = s / 60 | 0; return s < 60 ? Math.max(1, s) + 's' : m < 60 ? m + ' min' : m < 1440 ? (m / 60 | 0) + ' h' : (m / 1440 | 0) + ' d'; };
const toggle = (list, v) => { const i = list.indexOf(v); i < 0 ? list.push(v) : list.splice(i, 1); return i < 0; };

const ICONS = {
  home: '<path d="M4 10.5 12 4l8 6.500V20h-5.500v-5h-5v5H4z"/>',
  users: '<circle cx="9" cy="8" r="3.500"/><path d="M2.500 20c0-4 3-6 6.500-6s6.500 2 6.500 6M16 5a3.200 3.200 0 010 6M17.500 14.500c2.500.600 4 2.500 4 5.500"/>',
  user: '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.500 3.500-7 8-7s8 2.500 8 7"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  heart: '<path d="M12 20.200c-.5 0-1-.2-1.400-.5C6 16.200 3.500 13.300 3.500 9.500c0-2.800 2.100-4.700 4.500-4.700 1.700 0 3.100.9 4 2.200.9-1.300 2.300-2.200 4-2.200 2.400 0 4.500 1.900 4.500 4.700 0 3.800-2.500 6.700-7.100 10.200-.4.3-.9.5-1.400.5z"/>',
  chat: '<path d="M4 5h16v11H10l-5 4v-4H4z"/>',
  save: '<path d="M6 6.500a3 3 0 013-3h6a3 3 0 013 3v12.300a1.200 1.200 0 01-1.900 1L12 17l-4.100 2.800a1.200 1.200 0 01-1.900-1z"/>',
  share: '<path d="M13 5l8 7-8 7v-4c-5 0-8 1.500-10 4 .500-6 4-10 10-10z"/>',
  gift: '<path d="M4 9h16v4H4zM6 13v7h12v-7M12 9v11M12 9C7 9 6 4 9 4c2 0 3 3 3 5zm0 0c5 0 6-5 3-5-2 0-3 3-3 5z"/>',
  dots: '<path d="M5 12h.01M12 12h.01M19 12h.01" stroke-width="3.500"/>',
  flip: '<path d="M4 11a8 8 0 0114-5l2 2M20 4v4h-4M20 13a8 8 0 01-14 5l-2-2M4 20v-4h4"/>',
  bolt: '<path d="M13 3 5 14h6l-1 7 9-12h-6z"/>',
  filter: '<circle cx="12" cy="8" r="5"/><circle cx="8" cy="15" r="5"/><circle cx="16" cy="15" r="5"/>',
  timer: '<circle cx="12" cy="13" r="8"/><path d="M12 13V9M9 2h6"/>',
  text: '<path d="M5 7V5h14v2M12 5v14M9 19h6"/>',
  beauty: '<path d="M10 4l1.8 5.2L17 11l-5.2 1.8L10 18l-1.8-5.2L3 11l5.2-1.8z"/><path d="M18.5 15v6M15.5 18h6M18 3v4M16 5h4"/>',
  music: '<path d="M9 18V5l11-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="17" cy="16" r="3"/>',
  image: '<rect x="3" y="4" width="18" height="16" rx="3"/><circle cx="9" cy="10" r="1.500"/><path d="m4 18 6-5 4 3 3-2 4 3"/>',
  mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0014 0M12 18v3"/>',
  back: '<path d="m15 5-7 7 7 7"/>',
  down: '<path d="m6 9 6 6 6-6"/>',
  next: '<path d="m9 6 6 6-6 6"/>',
  mute: '<path d="M4 9h4l5-4v14l-5-4H4zM17 9l5 6M22 9l-5 6"/>',
  sparkle: '<path d="m12 3 2 7 7 2-7 2-2 7-2-7-7-2 7-2z"/>',
  phone: '<rect x="7" y="3" width="10" height="18" rx="2"/><path d="M3 9v6M21 9v6"/>',
  info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.500h.01"/>',
  drive: '<ellipse cx="12" cy="6" rx="8" ry="3"/><path d="M4 6v12c0 4 16 4 16 0V6M4 12c0 4 16 4 16 0"/>',
  close: '<path d="M6 6l12 12M18 6 6 18"/>',
  menu: '<path d="M4 7h16M4 12h16M4 17h16"/>',
  lock: '<rect x="4.500" y="10" width="15" height="10.500" rx="3.500"/><path d="M8 10V7.500a4 4 0 018 0V10"/>',
  repost: '<path d="M4.500 12v-1.500a4 4 0 014-4H19M16 3.500l3 3-3 3M19.500 12v1.500a4 4 0 01-4 4H5M8 20.500l-3-3 3-3"/>',
  grid: '<rect x="3.500" y="3.500" width="7" height="7" rx="2.600"/><rect x="13.500" y="3.500" width="7" height="7" rx="2.600"/><rect x="3.500" y="13.500" width="7" height="7" rx="2.600"/><rect x="13.500" y="13.500" width="7" height="7" rx="2.600"/>',
  wallet: '<path d="M4 7h16v13H4zM4 7l12-3v3M15 13.500h2"/>',
  coin: '<circle cx="12" cy="12" r="9"/><path d="M10 7.500v9h5"/>',
  calendar: '<path d="M4 6h16v14H4zM4 10h16M8 3v5M16 3v5"/>',
  play: '<path d="M7 5l12 7-12 7z"/>',
  fast: '<path d="m4 6 8 6-8 6zM13 6l8 6-8 6z"/>',
  trash: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>',
  block: '<circle cx="12" cy="12" r="9"/><path d="m6 6 12 12"/>',
  eye: '<path d="M2 12s3.500-6 10-6 10 6 10 6-3.500 6-10 6S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
  check: '<path d="m5 13 4 4L19 7"/>',
  pencil: '<path d="M4 20l1-5L16 4l4 4L9 19zM14 6l4 4"/>',
  send: '<path d="M20.500 3.500 4 9.500c-1 .4-1 1.600 0 2l6.200 2.300 2.300 6.200c.4 1 1.6 1 2 0zM10.500 13.500l4.500-4.500"/>',
  smile: '<circle cx="12" cy="12" r="9"/><path d="M8 14.500c1 1.300 2.400 2 4 2s3-.7 4-2M9 9.500h.01M15 9.500h.01"/>',
  pause: '<path d="M9 6v12M15 6v12"/>',
  eyeoff: '<path d="M3 3l18 18M10 6.200A10 10 0 0112 6c6.500 0 10 6 10 6a17 17 0 01-3 3.600M6.500 7.500C3.800 9.300 2 12 2 12s3.500 6 10 6a10 10 0 004-.8M10 10a3 3 0 004 4"/>',
  gear: '<circle cx="12" cy="12" r="3.200"/><path d="M10.300 3.500h3.400l.5 2.300 1.600.9 2.200-.7 1.700 3-1.700 1.500v1.800l1.700 1.600-1.700 2.900-2.200-.7-1.600 1-.5 2.400h-3.400l-.5-2.400-1.600-1-2.200.7-1.700-2.900L6 12.300v-1.800L4.300 9l1.700-3 2.2.7 1.600-.9z"/>',
  receipt: '<path d="M6 3.500h12V21l-3-2-3 2-3-2-3 2zM9 8.500h6M9 12.500h6"/>',
  camera: '<path d="M8 7l1.500-2.500h5L16 7h2.500A2.500 2.500 0 0121 9.500v8a2.500 2.500 0 01-2.500 2.500h-13A2.500 2.500 0 013 17.500v-8A2.500 2.500 0 015.500 7z"/><circle cx="12" cy="13" r="3.500"/>',
  bell: '<path d="M6 17V11a6 6 0 0112 0v6l2 1H4zM10 21h4"/>'
};
const icon = n => `<svg class="i" viewBox="0 0 24 24">${ICONS[n] || ICONS.bell}</svg>`;

const CREATORS = {
  lipee: { name: 'Lipee', bio: 'Criador do LiMidy', followers: 1200, c: ['#22C55E', '#0A3D91'] },
  gamer: { name: 'Zona Gamer', bio: 'Jogadas e dicas', followers: 845, c: ['#0EA5E9', '#0B3D24'] },
  beats: { name: 'Beats BR', bio: 'Som novo todo dia', followers: 2310, c: ['#2F80FF', '#0A1F44'] }
};
const DEMOS = [
  { id: 'd1', user: 'lipee', type: 'demo', big: 'LiMidy', caption: 'Bem-vindo ao LiMidy! Toque no + e publique o seu primeiro vídeo #limidy', sound: 'Som original', likes: 128, c: CREATORS.lipee.c },
  { id: 'd2', user: 'gamer', type: 'demo', big: 'GAMES', caption: 'Qual jogo você quer ver aqui? Comenta #games', sound: 'Arcade', likes: 87, c: CREATORS.gamer.c },
  { id: 'd3', user: 'beats', type: 'demo', big: 'BEATS', caption: 'Grave com seu som favorito #musica', sound: 'Batida da noite', likes: 342, c: CREATORS.beats.c }
];
const GIFTS = [['🌹', 'Rosa', 1], ['💜', 'Coração', 5], ['🍕', 'Pizza', 20], ['🚀', 'Foguete', 50], ['👑', 'Coroa', 200], ['🦁', 'Leão', 500]];

const allPosts = () => [...S.posts, ...DEMOS];
const publicPosts = () => allPosts().filter(p => !p.private);
const findPost = id => allPosts().find(p => p.id === id);
const user = id => id === 'me' ? S.me : CREATORS[id];
const comments = id => S.comments[id] || (S.comments[id] = []);
const avatar = (id, cls = '') => {
  const u = user(id), grad = u.c || ['#22C55E', '#2F80FF'];
  return `<span class="avatar ${cls}" style="--a:${grad[0]};--b:${grad[1]}" ${u.avatar ? `data-bg="${u.avatar}"` : ''}>${u.avatar ? '' : esc(u.name[0] || '?')}</span>`;
};
// Carrega mídias salvas nos elementos recém-criados
function hydrate(root) {
  $$('[data-bg]', root).forEach(async e => e.style.backgroundImage = `url(${await DB.url(e.dataset.bg)})`);
  $$('[data-src]', root).forEach(async e => e.src = await DB.url(e.dataset.src));
}

let toastTimer;
function toast(msg) {
  const t = $('#toast'); t.textContent = msg; t.classList.add('on');
  clearTimeout(toastTimer); toastTimer = setTimeout(() => t.classList.remove('on'), 2200);
}
function sheet(html) {
  const p = $('#sheet .panel'); clearTimeout(sheetTimer); p.innerHTML = html; $('#sheet').classList.remove('closing'); $('#sheet').hidden = false; hydrate(p); return p;
}
let sheetTimer;
function closeSheet() {
  const s = $('#sheet'); if (s.hidden || s.classList.contains('closing')) return;
  stopVoice(); $$('audio', s).forEach(a => a.pause()); s.classList.add('closing');
  sheetTimer = setTimeout(() => { s.hidden = true; s.classList.remove('closing'); }, S.settings.calm ? 0 : 200);
}
let answer;
function ask(title, text, ok = 'OK') {
  answer?.(false);
  const d = $('#dialog');
  d.innerHTML = `<div class="box"><h3>${esc(title)}</h3><p>${esc(text)}</p><div><button data-act="dialogNo">Cancelar</button><button class="yes" data-act="dialogYes">${esc(ok)}</button></div></div>`;
  d.hidden = false;
  return new Promise(done => answer = v => { answer = null; d.hidden = true; done(v); });
}
function page(title, html, cls = '') {
  pauseFeed();
  const el = document.createElement('section');
  el.className = 'page ' + cls;
  el.innerHTML = `<header><button data-act="back" aria-label="Voltar">${icon(['camera', 'storyview', 'visual'].includes(cls) ? 'close' : 'back')}</button><h2>${esc(title)}</h2><i></i></header><div class="body">${html}</div>`;
  $('#pages').append(el); hydrate(el); return el;
}
function closePage() {
  const el = $('#pages').lastElementChild; if (!el) return;
  stopVoice(); el.cleanup?.(); $$('video,audio', el).forEach(m => m.pause());
  if (S.settings.calm) el.remove();
  else { // sai de #pages na hora e anima por cima
    el.classList.add('leaving'); document.body.append(el);
    el.animate([{ transform: 'none', opacity: 1 }, { transform: 'translateX(100%)', opacity: .4 }], { duration: 200, easing: 'ease-in', fill: 'forwards' });
    setTimeout(() => el.remove(), 200);
  }
  if (!$('#pages').children.length && tab !== 'home' && !(tab === 'friends' && $('#view .feed'))) render(); else resumeFeed();
}
const pick = accept => new Promise(ok => {
  const i = $('#file'); i.value = ''; i.accept = accept;
  i.onchange = () => ok(i.files[0]); i.click();
});
function note(ic, text) { S.notes.unshift({ icon: ic, text, ts: Date.now() }); S.notes.length = Math.min(S.notes.length, 50); S.unread++; save(); badge(); }
function badge() { $('[data-tab=inbox]').dataset.badge = S.settings.hideBadge ? '' : S.unread || ''; }

/* ---------- Carteira ---------- */
function coins(value, text) {
  S.wallet.coins += value;
  S.wallet.history.unshift({ text, value, ts: Date.now() });
  S.wallet.history.length = Math.min(S.wallet.history.length, 50);
  save();
}
function newDay() { if (S.wallet.day !== today()) Object.assign(S.wallet, { day: today(), watched: 0 }); }
const COIN = '<svg class="coin" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="12" fill="#B97A00"/><circle cx="12" cy="11.600" r="10.800" fill="#FFC828"/><circle cx="12" cy="12" r="8" fill="#EDA600" stroke="#FFE58F" stroke-width="1.200"/><path d="M9.600 8v8h4.800" fill="none" stroke="#fff" stroke-width="2.400" stroke-linecap="round" stroke-linejoin="round"/></svg>';
// moeda e valor sempre alinhados no centro
const amount = v => `<span class="amount">${COIN}<span>${v}</span></span>`;
// [moedas, preço em reais] — valores de teste, nada é cobrado
const PACKS = [[5, .49], [10, .99], [30, 2.99], [70, 6.99], [140, 13.90], [350, 34.90], [700, 69.90], [1400, 139.90]];
const CURRENCIES = { BRL: 'Real brasileiro', USD: 'Dólar americano', EUR: 'Euro' };
const money = (v, c = 'BRL') => v.toLocaleString('pt-BR', { style: 'currency', currency: c });
let pack = 2;
const link = (act, title, extra = '') => `<button class="wcard wlink" data-act="${act}"><b>${title}</b><span>${extra}</span>${icon('next')}</button>`;
function walletBody() {
  newDay();
  const w = S.wallet, done = w.checkin === today(), hide = w.hide, cur = w.currency || 'BRL', last = w.history[0];
  return `<div class="estimate"><button data-act="hideBalance">Saldo estimado <em>${cur}</em> ${icon(hide ? 'eyeoff' : 'eye')}</button>
    <button class="value" data-act="balanceInfo">${hide ? '••••' : '0,00'} ${icon('next')}</button></div>
  <button class="wcard coincard" data-act="getCoins"><span><small>${amount('Moedas')}</small><b>${hide ? '••••' : w.coins}</b></span><span class="go">Obter moedas ${icon('next')}</span></button>
  ${link('transactions', 'Transações', last ? `${esc(last.text)}: ${last.value > 0 ? '+' : ''}${last.value}` : 'Nenhuma')}
  <div class="wcard"><div class="wrow">${icon('calendar')}<span>Check-in diário<small>Sequência: ${w.streak} dia(s)</small></span><button class="btn pill" data-act="checkin" ${done ? 'disabled' : ''}>${done ? 'Feito' : 'Receber'}</button></div>
    <div class="wrow">${icon('play')}<span>Assista vídeos<small>+5 moedas a cada 5 vídeos · ${Math.min(w.watched, 50)}/50</small><progress max="50" value="${w.watched}"></progress></span></div></div>
  <div class="wcard"><div class="wrow">${COIN}<span><b>${PACKS[2][0]}</b> <small class="inline">${money(PACKS[2][1])}</small></span><button class="btn pill" data-act="topup" data-i="2">Recarregar</button></div></div>
  <p class="wnote">Modo de teste: as moedas não valem dinheiro e nada é cobrado.</p>`;
}
const coinsBody = () => `<div class="scroll"><div class="wcard saldo"><span>Saldo em moedas</span><b>${amount(S.wallet.coins)}</b></div>
  <div class="wcard"><h3>Recarregar</h3><div class="grid3">${PACKS.map(([v, price], i) => `<button class="pack ${i === pack ? 'on' : ''}" data-act="pickPack" data-i="${i}"><b>${amount(v)}</b><small>${money(price)}</small></button>`).join('')}</div></div>
  <p class="wnote">Modo de teste: os preços são ilustrativos e nada é cobrado.</p></div>
  <div class="paybar"><button class="btn wide pill" data-act="topup" data-i="${pack}">Recarregar ${PACKS[pack][0]} moedas</button></div>`;
const historyBody = () => S.wallet.history.length ? `<div class="wcard">${S.wallet.history.map(h => `<div class="wrow">${COIN}<span>${esc(h.text)}<small>${new Date(h.ts).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })}</small></span><b class="${h.value > 0 ? 'up' : 'down'}">${h.value > 0 ? '+' : ''}${h.value}</b></div>`).join('')}</div>` : '<p class="empty">Nenhuma transação ainda.</p>';
const walletSettings = () => `${link('currency', 'Exibição de moeda', S.wallet.currency || 'BRL')}<h4>Suporte</h4>${link('help', 'Ajuda')}${link('feedback', 'Enviar feedback')}`;
function walletPage(title, body, cls, act, ic, label) {
  const el = page(title, body, 'money ' + cls);
  if (act) $('header i', el).outerHTML = `<button data-act="${act}" aria-label="${label}">${icon(ic)}</button>`;
  return el;
}
function refreshWallet() {
  [['wallet', walletBody], ['getcoins', coinsBody], ['history', historyBody], ['walletset', walletSettings]]
    .forEach(([cls, body]) => $$(`#pages .${cls} > .body`).forEach(b => b.innerHTML = body()));
}

/* ---------- Feed ---------- */
let tab = 'home', feedTab = 'foryou', observer, watchTimer, seenTimer, pinned;
// Ordem aleatória sorteada a cada abertura do app
const order = {}, rank = id => order[id] ??= Math.random();
function forYou() {
  return publicPosts().filter(p => !S.hidden.includes(p.id) && !S.seen.includes(p.id))
    .sort((a, b) => (b.id === pinned) - (a.id === pinned) || rank(a.id) - rank(b.id));
}
const followedPosts = () => publicPosts().filter(p => !S.hidden.includes(p.id) && S.following.includes(p.user));
function mediaHTML(p) {
  if (p.type === 'video') return `<video data-src="${p.media}" loop playsinline preload="metadata"></video>`;
  if (p.type === 'image') return `<div class="photo" data-bg="${p.media}"></div>`;
  if (p.type === 'audio') return `<div class="art" style="--a:#22C55E;--b:#0A3D91"><div class="wave">${'<i></i>'.repeat(14)}</div><audio data-src="${p.media}" loop></audio></div>`;
  return `<div class="art" style="--a:${p.c[0]};--b:${p.c[1]}"><em></em><em></em><span>${esc(p.big)}</span></div>`;
}
function slide(p) {
  const u = user(p.user), liked = S.liked.includes(p.id);
  const act = (a, ic, n, on) => `<button data-act="${a}" class="${on ? 'on ' + a : a}">${icon(ic)}<small>${n}</small></button>`;
  return `<article class="slide" data-id="${p.id}">${mediaHTML(p)}<div class="paused">${icon('play')}</div>
  <aside>
    <div class="who"><button data-act="creator" data-user="${p.user}">${avatar(p.user)}</button>
    ${p.user !== 'me' && !S.following.includes(p.user) ? `<button class="follow" data-act="follow" data-user="${p.user}">${icon('plus')}</button>` : ''}</div>
    ${act('like', 'heart', num(p.likes + (liked ? 1 : 0)), liked)}
    ${act('comments', 'chat', num(comments(p.id).length))}
    ${act('bookmark', 'save', 'Salvar', S.saved.includes(p.id))}
    ${p.user !== 'me' ? act('gifts', 'gift', num(S.gifts[p.id] || 0)) : ''}
    ${act('share', 'share', 'Enviar')}
    <button data-act="more" aria-label="Mais">${icon('dots')}</button>
    <span class="disc">${icon('music')}</span>
  </aside>
  <div class="info"><b>@${esc(u.handle || p.user)}</b><p>${esc(p.caption).replace(/#[\p{L}\p{N}_]+/gu, '<em>$&</em>')}</p><div class="sound" ${p.credit ? 'data-act="credit"' : ''}>${icon('music')} ${esc(p.sound)}</div></div>
  <div class="bar"><i></i></div></article>`;
}
function renderFeed(list, start) {
  const main = feedTab === 'foryou';
  const posts = list || (main ? forYou() : followedPosts());
  const end = `<div class="feedend"><h3>Você já viu todos os vídeos</h3><p>Para rever algum, use a pesquisa.</p><button class="btn" data-act="search">${icon('search')} Pesquisar</button></div>`;
  const html = `<div class="feed">${posts.map(slide).join('')}${list ? '' : main ? end : posts.length ? '' : '<div class="empty">Siga criadores para ver os vídeos deles aqui.</div>'}</div>`;
  if (list) { const el = page('', html, 'player'); observe($('.feed', el), start); return; }
  $('#view').innerHTML = `<div class="tabs top">${[['following', 'Seguindo'], ['foryou', 'Para você']].map(([k, t]) => `<button data-act="feedTab" data-k="${k}" class="${k === feedTab ? 'on' : ''}">${t}</button>`).join('')}</div><button class="topsearch" data-act="search" aria-label="Pesquisar">${icon('search')}</button>${html}`;
  observe($('#view .feed'));
}
let observers = [];
function observe(feed, start) {
  hydrate(feed);
  const o = new IntersectionObserver(es => es.forEach(e => {
    e.target.dataset.visible = e.intersectionRatio >= .6 ? '1' : '';
    e.intersectionRatio >= .6 ? play(e.target) : stop(e.target);
  }), { root: feed, threshold: .6 });
  $$('.slide', feed).forEach(s => {
    o.observe(s);
    const m = $('video,audio', s);
    if (m) {
      m.ontimeupdate = () => $('.bar i', s).style.width = (isFinite(m.duration) ? m.currentTime / m.duration * 100 : 0) + '%';
      m.oncanplay = () => { if (s.dataset.visible && !s.classList.contains('stopped')) play(s); };
    }
  });
  if (start) $(`[data-id="${start}"]`, feed)?.scrollIntoView();
  if (feed.closest('#view')) { observer?.disconnect(); observer = o; }
}
function play(s) {
  if (s.closest('#view') && ($('#pages').children.length || document.hidden)) return;
  s.classList.remove('stopped'); s.classList.add('playing');
  const m = $('video,audio', s);
  if (m) { m.loop = !S.settings.autoscroll; m.muted = !!S.settings.muted; m.onended = () => s.nextElementSibling?.scrollIntoView({ behavior: 'smooth' }); m.play().catch(() => {}); }
  clearTimeout(seenTimer);
  seenTimer = setTimeout(() => {
    const id = s.dataset.id;
    if (s.isConnected && !S.seen.includes(id)) { S.seen.push(id); save(); }
  }, 1000);
  clearTimeout(watchTimer);
  watchTimer = setTimeout(() => {
    newDay();
    if (!s.isConnected || s.dataset.seen) return;
    s.dataset.seen = 1;
    if (S.wallet.watched < 50 && ++S.wallet.watched % 5 === 0) { coins(5, 'Recompensa por assistir'); toast('+5 moedas'); }
    save();
    if (S.settings.autoscroll && !m) s.nextElementSibling?.scrollIntoView({ behavior: 'smooth' });
  }, 4000);
}
function stop(s) {
  s.classList.remove('playing', 'speed');
  const m = $('video,audio', s); if (m) { m.pause(); m.playbackRate = 1; }
}
function pauseFeed() { clearTimeout(watchTimer); clearTimeout(seenTimer); $$('.slide.playing').forEach(stop); }
function resumeFeed() { const s = $('.slide[data-visible="1"]', $('#pages').lastElementChild || $('#view')); if (s) play(s); }
function redraw(s) {
  const p = findPost(s.dataset.id), t = document.createElement('div');
  t.innerHTML = slide(p);
  $('aside', s).replaceWith($('aside', t)); hydrate($('aside', s));
}

function like(s, force) {
  const id = s.dataset.id, on = S.liked.includes(id);
  if (force && on) return;
  if (toggle(S.liked, id)) { redraw(s); $('[data-act=like]', s).classList.add('pop'); } else redraw(s);
  save();
}
function burst(x, y) {
  const h = document.createElement('div'); h.className = 'burst'; h.innerHTML = icon('heart');
  h.style.left = x + 'px'; h.style.top = y + 'px'; document.body.append(h); setTimeout(() => h.remove(), 700);
}
let tapTimer, lastTap = 0;
function tapSlide(s, e) {
  const now = Date.now();
  if (now - lastTap < 280) { clearTimeout(tapTimer); like(s, true); burst(e.clientX, e.clientY); }
  else tapTimer = setTimeout(() => {
    if (s.classList.contains('playing')) { stop(s); s.classList.add('stopped'); clearTimeout(watchTimer); } else play(s);
  }, 280);
  lastTap = now;
}

/* ---------- Comentários e voz ---------- */
let voice;
async function recordVoice(button, done) {
  if (voice) return voice.stop();
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
    const rec = new MediaRecorder(stream), chunks = [];
    let began;
    rec.ondataavailable = e => chunks.push(e.data);
    rec.onstop = async () => {
      stream.getTracks().forEach(t => t.stop()); button.classList.remove('rec');
      const cancelled = voice?.cancelled; voice = null;
      const dur = Math.max(1, Math.round((Date.now() - began) / 1000));
      if (!cancelled) done(await DB.put(new Blob(chunks, { type: rec.mimeType })), dur);
    };
    rec.start(); began = Date.now(); voice = rec; button.classList.add('rec');
    toast('Gravando… toque no microfone para enviar');
    setTimeout(() => rec.state === 'recording' && rec.stop(), 60000);
  } catch { toast('Permita o acesso ao microfone'); }
}
function stopVoice() { if (voice && voice.state === 'recording') { voice.cancelled = true; voice.stop(); } }
const mmss = s => `${s / 60 | 0}:${String(Math.round(s) % 60).padStart(2, '0')}`;
function voiceHTML(m) {
  let seed = [...m.audio].reduce((a, c) => a * 31 + c.charCodeAt(0) >>> 0, 7);
  const bars = Array.from({ length: 28 }, () => `<i style="height:${6 + (seed = seed * 48271 % 2147483647) % 19}px"></i>`).join('');
  return `<div class="voice" data-dur="${m.dur || ''}"><button type="button" data-act="voicePlay" aria-label="Tocar áudio">${icon('play')}${icon('pause')}</button><div class="bars" data-act="voiceSeek">${bars}</div><small>${m.dur ? mmss(m.dur) : '0:00'}</small><audio data-src="${m.audio}" preload="metadata"></audio></div>`;
}
// Atualiza o player conforme o áudio toca (gravações antigas não trazem a duração)
function voiceUpdate(e) {
  const a = e.target, box = a.closest?.('.voice'); if (!box) return;
  if (e.type === 'loadedmetadata' && !box.dataset.dur && !isFinite(a.duration)) { box.dataset.probe = 1; a.currentTime = 1e7; return; }
  if (box.dataset.probe) { if (!isFinite(a.duration)) return; delete box.dataset.probe; a.currentTime = 0; }
  if (!box.dataset.dur && isFinite(a.duration)) box.dataset.dur = a.duration;
  if (e.type === 'play') $$('.voice audio').forEach(x => x !== a && x.pause());
  if (e.type === 'ended') a.currentTime = 0;
  const dur = +box.dataset.dur || 0, at = a.currentTime;
  box.classList.toggle('on', !a.paused);
  $$('.bars i', box).forEach((bar, i, all) => bar.classList.toggle('done', dur > 0 && i < at / dur * all.length));
  $('small', box).textContent = mmss(a.paused && !at ? dur : at);
}
const bubble = m => m.audio ? voiceHTML(m) : `<p>${esc(m.text)}</p>`;
const EMOJIS = '😀 😂 🤣 😊 😍 🥰 😘 😎 🤩 🥳 😅 😉 🙃 🤔 😴 😭 😢 😡 🤯 😱 🙄 😏 👍 👎 👏 🙌 🙏 💪 👀 🔥 ❤️ 💙 💚 🤍 💔 ✨ 🎉 🎮 🎵 ⚽'.split(' ');
const composer = (send, mic, hint) => `<div class="emojis" hidden>${EMOJIS.map(e => `<button type="button" data-act="addEmoji">${e}</button>`).join('')}</div>
<form class="composer" data-form="${send}"><div class="field"><input name="text" placeholder="${hint}" autocomplete="off" maxlength="300"><button type="button" data-act="emoji" aria-label="Emojis">${icon('smile')}</button></div>
  <button type="button" class="mic" data-act="${mic}" aria-label="Enviar áudio">${icon('mic')}</button><button class="btn send" aria-label="Enviar">${icon('send')}</button></form>`;
let current;
function openComments(s) {
  current = s;
  const list = comments(s.dataset.id);
  const p = sheet(`<h3>${list.length} comentário(s)</h3><div class="list">${list.map(c => `<div class="comment">${avatar('me', 'sm')}<div><small>${esc(S.me.name)} · ${ago(c.ts)}</small>${bubble(c)}</div></div>`).join('') || '<p class="empty">Seja o primeiro a comentar.</p>'}</div>${composer('comment', 'voiceComment', 'Adicionar comentário…')}`);
  $('.list', p).scrollTop = 1e6;
}
function addComment(data) { comments(current.dataset.id).push({ ...data, ts: Date.now() }); save(); redraw(current); openComments(current); }

/* ---------- Busca, caixa de entrada e perfil ---------- */
const thumb = p => `<button class="thumb" data-act="open" data-id="${p.id}" style="--a:${p.c?.[0] || '#1c1c1c'};--b:${p.c?.[1] || '#050505'}">
  ${p.type === 'video' ? `<video data-src="${p.media}" muted preload="metadata"></video>` : p.type === 'image' ? `<span class="photo" data-bg="${p.media}"></span>` : `<span class="big">${p.big ? esc(p.big) : icon('mic')}</span>`}<small>${icon('heart')} ${num(p.likes + (S.liked.includes(p.id) ? 1 : 0))}</small></button>`;
const grid = list => list.length ? `<div class="grid3 videos">${list.map(thumb).join('')}</div>` : '<p class="empty">Nada por aqui ainda.</p>';
const userRow = id => `<button class="row" data-act="creator" data-user="${id}">${avatar(id)}<span>${esc(user(id).name)}<small>@${id} · ${num(user(id).followers)} seguidores</small></span></button>`;
const hashtags = p => p.caption.match(/#[\p{L}\p{N}_]+/gu) || [];
let picks = [];
function shufflePicks() {
  const pool = new Set([...publicPosts().flatMap(p => [...hashtags(p), p.sound]), ...Object.values(CREATORS).map(c => c.name)]);
  pool.delete('Som original');
  picks = [...pool].sort(() => Math.random() - .5).slice(0, 4);
}
const term = (q, sub = '', hot) => `<button class="term ${hot ? 'hot' : ''}" data-act="tag" data-q="${esc(q)}"><span>${esc(q)}${sub ? `<small>${sub}</small>` : ''}</span></button>`;
function suggestions() {
  const likes = {};
  publicPosts().forEach(p => new Set(hashtags(p)).forEach(t => likes[t] = (likes[t] || 0) + p.likes));
  const top = Object.entries(likes).sort((a, b) => b[1] - a[1]).slice(0, 6);
  return `<div class="shead"><h3>Você pode gostar</h3><button data-act="refreshPicks">${icon('flip')} Atualizar</button></div>${picks.map(p => term(p)).join('')}
  <hr><div class="shead"><h3>Em alta no LiMidy</h3></div>${top.map(([t, n], i) => term(t, `${num(n)} curtidas`, i < 3)).join('')}
  <div class="shead"><h3>Vídeos</h3></div>${grid(publicPosts())}`;
}
function results(q = '') {
  const t = q.trim().toLowerCase().replace(/^@/, '');
  if (!t) return suggestions();
  const users = Object.keys(CREATORS).filter(k => (k + CREATORS[k].name).toLowerCase().includes(t));
  const posts = publicPosts().filter(p => `${p.caption} ${p.sound} ${user(p.user).name}`.toLowerCase().includes(t));
  return `${users.length ? '<h3>Criadores</h3>' + users.map(userRow).join('') : ''}<h3>Publicações</h3>${grid(posts)}`;
}
function showResults(q) { const r = $('#results'); r.innerHTML = results(q); hydrate(r); }
function openSearch() {
  shufflePicks();
  const el = page('Pesquisar', '<div id="results"></div>', 'searching');
  $('header', el).innerHTML = `<button data-act="back" aria-label="Voltar">${icon('back')}</button>
    <form data-form="search"><div class="field"><input id="q" enterkeyhint="search" autocomplete="off" placeholder="${esc(picks[0] || 'Pesquisar')}"><button type="button" data-act="visualSearch" aria-label="Pesquisa visual">${icon('camera')}</button></div><button class="go">Procurar</button></form>`;
  showResults('');
}

/* ---------- Stories (24 h) ---------- */
function myStories() {
  const old = S.stories.filter(s => Date.now() - s.ts >= 864e5);
  if (old.length) { S.stories = S.stories.filter(s => !old.includes(s)); save(); old.forEach(s => DB.remove(s.media)); }
  return S.stories;
}
function storiesRow() {
  const mine = myStories().length;
  return `<div class="stories"><div class="story ${mine ? 'new' : ''}"><button data-act="${mine ? 'viewStory' : 'addStory'}" data-user="me">${avatar('me')}</button><button class="add" data-act="addStory" aria-label="Novo story">${icon('plus')}</button><small>Seu story</small></div>
  ${Object.keys(CREATORS).map(id => `<div class="story new"><button data-act="viewStory" data-user="${id}">${avatar(id)}</button><small>${esc(user(id).name)}</small></div>`).join('')}</div>`;
}
function openStory(id) {
  const list = id === 'me' ? [...myStories()] : [{ type: 'demo', big: user(id).bio, c: user(id).c }];
  if (!list.length) return;
  const el = page(user(id).name, '', 'storyview'), body = $('.body', el);
  let i = -1, timer;
  const next = () => {
    clearTimeout(timer);
    if (!el.isConnected) return;
    const s = list[++i];
    if (!s) { if ($('#pages').lastElementChild === el) closePage(); return; }
    body.innerHTML = `<div class="progress">${list.map((_, k) => `<i class="${k < i ? 'done' : k === i ? 'now' : ''}"></i>`).join('')}</div>${s.type === 'video' ? `<video data-src="${s.media}" autoplay playsinline></video>` : mediaHTML(s)}`;
    hydrate(body);
    const v = $('video', body);
    if (v) { v.onended = next; v.onerror = next; } else timer = setTimeout(next, 5000);
    body.classList.toggle('timed', !v);
  };
  body.onclick = next; el.cleanup = () => clearTimeout(timer); next();
}
let inboxTab = 'chats';
const views = {
  home: () => renderFeed(),
  friends: () => {
    const list = followedPosts();
    if (!list.length) return `<div class="screen"><h2 class="title">Amigos</h2>${storiesRow()}<h3>Sugestões para seguir</h3>${Object.keys(CREATORS).map(userRow).join('')}</div>`;
    $('#view').innerHTML = `<div class="friendsbar">${storiesRow()}</div><div class="feed">${list.map(slide).join('')}</div>`;
    hydrate($('#view .friendsbar')); observe($('#view .feed'));
  },
  inbox: () => {
    S.unread = 0; save(); badge();
    const chats = Object.keys(CREATORS).map(id => {
      const last = S.chats[id]?.at(-1);
      return `<button class="row" data-act="chat" data-user="${id}">${avatar(id)}<span>${esc(user(id).name)}<small>${last ? esc(last.audio ? 'Mensagem de áudio' : last.text) : 'Iniciar conversa'}</small></span></button>`;
    }).join('');
    const notes = S.notes.map(n => `<div class="row"><span class="round">${n.icon === 'coin' ? COIN : icon(n.icon)}</span><span>${esc(n.text)}<small>${ago(n.ts)}</small></span></div>`).join('');
    return `<div class="screen"><h2 class="title">Mensagens</h2>${storiesRow()}<div class="chips">${[['chats', 'Conversas'], ['notes', 'Atividade']].map(([k, t]) => `<button data-act="inboxTab" data-k="${k}" class="${k === inboxTab ? 'on' : ''}">${t}</button>`).join('')}</div>${inboxTab === 'chats' ? chats : notes}</div>`;
  },
  profile: () => `<div class="screen profile">${profileHTML('me')}</div>`
};
let profileTab = 'posts';
const PROFILE_TABS = [['posts', 'grid', 'Publicações'], ['private', 'lock', 'Privados'], ['reposts', 'repost', 'Reposts'], ['saved', 'save', 'Salvos'], ['liked', 'heart', 'Curtidas']];
function profileHTML(id) {
  const u = user(id), mine = id === 'me', posts = publicPosts().filter(p => p.user === id);
  const followed = S.following.includes(id);
  const stats = [[mine ? S.following.length : 0, 'Seguindo'], [mine ? 0 : u.followers + (followed ? 1 : 0), 'Seguidores'], [posts.reduce((a, p) => a + p.likes + (S.liked.includes(p.id) ? 1 : 0), 0), 'Curtidas']];
  const shown = !mine || profileTab === 'posts' ? posts : profileTab === 'private' ? S.posts.filter(p => p.private) : allPosts().filter(p => S[profileTab].includes(p.id));
  return `<div class="banner" ${u.banner ? `data-bg="${u.banner}"` : u.c ? `style="background-image:linear-gradient(160deg,${u.c})"` : ''}>
    ${mine ? `<button data-act="wallet" aria-label="Carteira">${icon('wallet')}</button><i></i><button data-act="banner" aria-label="Trocar banner">${icon('image')}</button><button data-act="settings" aria-label="Configurações">${icon('menu')}</button>` : ''}</div>
  <div class="head">${mine ? `<button class="pfp" data-act="edit" aria-label="Editar perfil">${avatar(id, 'xl')}<span>${icon('pencil')}</span></button>` : avatar(id, 'xl')}
  ${mine ? `<button class="name" data-act="accounts"><h2>${esc(u.name)}</h2>${icon('down')}</button>` : `<h2>${esc(u.name)}</h2>`}<small>@${esc(u.handle || id)}</small>
  <div class="stats">${stats.map(([n, t]) => `<div><b>${num(n)}</b><small>${t}</small></div>`).join('')}</div>
  ${mine ? '' : `<div class="actions"><button class="btn ${followed ? 'ghost' : ''}" data-act="follow" data-user="${id}">${followed ? 'Seguindo' : 'Seguir'}</button><button class="btn ghost" data-act="chat" data-user="${id}">Mensagem</button></div>`}
  <p>${esc(u.bio)}</p></div>
  ${mine ? `<div class="tabs">${PROFILE_TABS.map(([k, ic, t]) => `<button data-act="profileTab" data-k="${k}" class="${k === profileTab ? 'on' : ''}" aria-label="${t}">${icon(ic)}</button>`).join('')}</div>` : ''}${grid(shown)}`;
}
const item = (act, ic, label, extra = icon('next'), key = '') => `<button class="row" data-act="${act}" data-key="${key}">${icon(ic)}<span>${label}</span>${extra}</button>`;
const option = (key, ic, label) => item('option', ic, label, `<i class="switch ${S.settings[key] ? 'on' : ''}"></i>`, key);
const group = (title, ...rows) => `<h3>${title}</h3><div class="group">${rows.join('')}</div>`;
const settingsBody = () => group('Conta', item('edit', 'user', 'Editar perfil'), item('accounts', 'users', 'Trocar ou adicionar conta'), item('wallet', 'wallet', 'Carteira'), option('privateDefault', 'lock', 'Publicar como privado'))
  + group('Reprodução', option('autoscroll', 'repost', 'Rolagem automática'), option('muted', 'mute', 'Vídeos sem som'))
  + group('Aparência e toque', option('calm', 'sparkle', 'Reduzir animações'), option('vibrate', 'phone', 'Vibrar ao tocar'))
  + group('Notificações', option('hideBadge', 'bell', 'Ocultar contador de mensagens'), item('clearNotes', 'trash', 'Limpar atividade'))
  + group('Conteúdo e armazenamento', item('restore', 'eye', 'Restaurar publicações ocultas', `<small>${S.hidden.length}</small>`), item('storage', 'drive', 'Espaço utilizado'))
  + group('Sobre', item('invite', 'share', 'Convidar amigos'), item('about', 'info', 'Sobre o LiMidy'))
  + group('Dados', DB.accounts().length > 1 ? item('removeAccount', 'close', 'Remover esta conta') : '', item('reset', 'trash', 'Apagar todos os dados'));
const refreshSettings = () => { const b = $('#pages .settings .body'); if (b) b.innerHTML = settingsBody(); };
const applySettings = () => { document.body.classList.toggle('calm', !!S.settings.calm); badge(); };
function reloadProfile() { try { sessionStorage.setItem('tab', 'profile'); } catch {} location.reload(); }
function openChat(id) {
  const el = page(user(id).name, '<div class="msgs"></div>' + composer('message', 'voiceMessage', 'Mensagem…'), 'chatpage');
  el.dataset.user = id;
  $('header button', el).insertAdjacentHTML('afterend', `<button class="chatpic" data-act="creator" data-user="${id}" aria-label="Ver perfil">${avatar(id, 'sm')}</button>`);
  hydrate(el); drawChat(el);
}
function drawChat(el) {
  const m = $('.msgs', el);
  m.innerHTML = (S.chats[el.dataset.user] || []).map(x => `<div class="msg">${bubble(x)}</div>`).join('') || '<p class="empty">Mensagens ficam salvas só neste aparelho.</p>';
  hydrate(m); m.scrollTop = 1e6;
}
function sendMessage(el, data) { (S.chats[el.dataset.user] ||= []).push({ ...data, ts: Date.now() }); save(); drawChat(el); }

function render() {
  pauseFeed(); observer?.disconnect();
  $$('#nav button').forEach(b => b.classList.toggle('on', b.dataset.tab === tab));
  const html = views[tab]();
  if (html) { $('#view').innerHTML = html; hydrate($('#view')); }
}
function refreshProfiles() {
  $$('.page.creator').forEach(el => { $('.body', el).innerHTML = profileHTML(el.dataset.user); hydrate(el); });
  if (tab === 'profile') render();
}

/* ---------- Ações ---------- */
const actions = {
  credit: (b, s) => { const c = findPost(s.dataset.id).credit; sheet(`<h3>Crédito da música</h3><p class="credit">${esc(c.title)}<br>Licença ${esc(c.license)}<br><br>Fonte: ${esc(c.url)}<br>${esc(c.licenseUrl)}</p>`); },
  back: closePage, closeSheet,
  feedTab: b => { feedTab = b.dataset.k; render(); },
  profileTab: b => { profileTab = b.dataset.k; render(); },
  inboxTab: b => { inboxTab = b.dataset.k; render(); },
  search: () => openSearch(),
  refreshPicks: () => { shufflePicks(); $('#q').placeholder = picks[0] || 'Pesquisar'; showResults(''); },
  visualSearch: () => { $('#q').blur(); openVisual(); },
  viewStory: b => openStory(b.dataset.user),
  addStory: async () => {
    const f = await pick('image/*,video/*'); if (!f) return;
    const type = f.type.split('/')[0];
    if (!['image', 'video'].includes(type)) return toast('Escolha uma foto ou um vídeo');
    try { S.stories.push({ type, media: await DB.put(f), ts: Date.now() }); save(); render(); toast('Story adicionado'); }
    catch { toast('Sem espaço para salvar'); }
  },
  like: (b, s) => like(s),
  bookmark: (b, s) => { toast(toggle(S.saved, s.dataset.id) ? 'Salvo' : 'Removido dos salvos'); save(); redraw(s); $('[data-act=bookmark]', s).classList.add('pop'); },
  comments: (b, s) => openComments(s),
  emoji: b => { const list = b.closest('.composer').previousElementSibling; list.hidden = !list.hidden; b.closest('.composer').elements.text.blur(); },
  addEmoji: b => {
    const i = b.parentElement.nextElementSibling.elements.text, e = b.textContent;
    if (i.value.length + e.length <= i.maxLength) i.setRangeText(e, i.selectionStart, i.selectionEnd, 'end');
  },
  voiceComment: b => recordVoice(b, (audio, dur) => addComment({ audio, dur })),
  voiceMessage: b => { const el = b.closest('.page'); recordVoice(b, (audio, dur) => sendMessage(el, { audio, dur })); },
  voicePlay: b => { const a = $('audio', b.parentElement); a.paused ? a.play().catch(() => toast('Não foi possível tocar')) : a.pause(); },
  voiceSeek: (b, s, e) => { const box = b.parentElement, r = b.getBoundingClientRect(), dur = +box.dataset.dur; if (dur) $('audio', box).currentTime = (e.clientX - r.left) / r.width * dur; },
  follow: b => {
    toggle(S.following, b.dataset.user); save();
    const s = b.closest('.slide');
    if (s) $$(`.slide`).filter(x => findPost(x.dataset.id)?.user === b.dataset.user).forEach(redraw);
    else refreshProfiles();
  },
  creator: b => {
    const id = b.dataset.user;
    if (id === 'me') { while ($('#pages').lastElementChild) closePage(); tab = 'profile'; return render(); }
    const el = page(user(id).name, profileHTML(id), 'creator'); el.dataset.user = id;
  },
  open: b => {
    const ids = $$('.thumb', b.parentElement).map(t => t.dataset.id);
    renderFeed(ids.map(findPost).filter(Boolean), b.dataset.id);
  },
  tag: b => { $('#q').value = b.dataset.q; showResults(b.dataset.q); },
  share: (b, s) => {
    current = s; const done = S.reposts.includes(s.dataset.id);
    sheet(`<button class="row" data-act="repost">${icon('repost')} ${done ? 'Remover repost' : 'Repostar'}</button><button class="row" data-act="send">${icon('share')} Compartilhar</button>`);
  },
  repost: () => { toast(toggle(S.reposts, current.dataset.id) ? 'Repostado no seu perfil' : 'Repost removido'); save(); closeSheet(); },
  send: () => {
    const p = findPost(current.dataset.id), text = `${p.caption} — @${user(p.user).handle || p.user} no LiMidy`;
    closeSheet();
    window.Android ? Android.share(text) : navigator.clipboard?.writeText(text).then(() => toast('Texto copiado'));
  },
  gifts: (b, s) => { current = s; sheet(`<h3>Enviar presente</h3><p class="hint balanceline">Saldo: ${amount(S.wallet.coins)}</p><div class="grid3">${GIFTS.map(([e, n, v], i) => `<button class="card" data-act="gift" data-i="${i}"><b>${e}</b>${n}<small>${amount(v)}</small></button>`).join('')}</div><button class="btn wide" data-act="wallet">Abrir carteira</button>`); },
  gift: b => {
    const [e, n, v] = GIFTS[b.dataset.i], id = current.dataset.id;
    if (S.wallet.coins < v) return toast('Moedas insuficientes');
    coins(-v, `Presente: ${n}`); S.gifts[id] = (S.gifts[id] || 0) + 1; save(); redraw(current); closeSheet();
    const f = document.createElement('div'); f.className = 'giftfx'; f.textContent = e; document.body.append(f); setTimeout(() => f.remove(), 1600);
  },
  more: (b, s) => {
    current = s; const mine = findPost(s.dataset.id).user === 'me';
    sheet(`<button class="row" data-act="speed">${icon('fast')} Velocidade 1x / 2x</button><button class="row" data-act="autoscroll">${icon('repost')} Rolagem automática: ${S.settings.autoscroll ? 'ligada' : 'desligada'}</button>
    <button class="row" data-act="${mine ? 'delete' : 'hide'}">${icon(mine ? 'trash' : 'block')} ${mine ? 'Excluir publicação' : 'Não tenho interesse'}</button>`);
  },
  speed: () => { const m = $('video,audio', current); closeSheet(); if (!m) return toast('Disponível em vídeos e áudios'); m.playbackRate = m.playbackRate === 1 ? 2 : 1; toast(m.playbackRate + 'x'); },
  autoscroll: () => { S.settings.autoscroll = !S.settings.autoscroll; save(); closeSheet(); play(current); toast(S.settings.autoscroll ? 'Rolagem automática ligada' : 'Rolagem automática desligada'); },
  hide: () => { S.hidden.push(current.dataset.id); save(); closeSheet(); stop(current); current.remove(); toast('Não vamos mostrar mais'); },
  delete: async () => {
    closeSheet(); if (!await ask('Excluir publicação?', 'Essa ação não pode ser desfeita.', 'Excluir')) return;
    const id = current.dataset.id, p = findPost(id);
    S.posts = S.posts.filter(x => x.id !== id); delete S.comments[id]; save(); await DB.remove(p.media);
    while ($('#pages').lastElementChild) closePage(); render();
  },
  chat: b => openChat(b.dataset.user),
  wallet: () => { closeSheet(); walletPage('Carteira', walletBody(), 'wallet', 'walletSettings', 'gear', 'Configurações da carteira'); },
  getCoins: () => walletPage('Obter moedas', coinsBody(), 'getcoins', 'transactions', 'receipt', 'Transações'),
  transactions: () => walletPage('Transações', historyBody(), 'history'),
  walletSettings: () => walletPage('Configurações', walletSettings(), 'walletset'),
  hideBalance: () => { S.wallet.hide = !S.wallet.hide; save(); refreshWallet(); },
  balanceInfo: () => sheet('<h3>Saldo estimado</h3><p class="hint">Mostra ganhos em dinheiro. Ele fica zerado até o banco de dados e os pagamentos serem conectados; ainda não há saque.</p>'),
  pickPack: b => { pack = +b.dataset.i; refreshWallet(); },
  currency: () => sheet(`<h3>Exibição de moeda</h3>${Object.entries(CURRENCIES).map(([k, n]) => `<button class="row" data-act="setCurrency" data-k="${k}"><span>${n}<small>${k}</small></span>${k === (S.wallet.currency || 'BRL') ? icon('check') : ''}</button>`).join('')}`),
  setCurrency: b => { S.wallet.currency = b.dataset.k; save(); closeSheet(); refreshWallet(); },
  help: () => sheet('<h3>Ajuda</h3><p class="hint"><b>Como ganhar moedas?</b> Faça o check-in diário e assista vídeos.<br><br><b>Para que servem?</b> Para enviar presentes nos vídeos.<br><br><b>Posso sacar?</b> Ainda não.</p>'),
  feedback: () => { const text = 'Meu feedback sobre o LiMidy: '; window.Android ? Android.share(text) : navigator.clipboard?.writeText(text).then(() => toast('Texto copiado')); },
  checkin: () => {
    const w = S.wallet; if (w.checkin === today()) return;
    const y = new Date(Date.now() - 864e5).toLocaleDateString('sv');
    w.streak = w.checkin === y ? w.streak + 1 : 1; w.checkin = today();
    const v = 10 * Math.min(w.streak, 7); coins(v, 'Check-in diário'); note('coin', `Check-in feito: +${v} moedas`); refreshWallet();
  },
  topup: async b => {
    const [v] = PACKS[b.dataset.i];
    if (!await ask('Recarga de teste', `Adicionar ${v} moedas? Nenhum valor será cobrado.`, 'Adicionar')) return;
    coins(v, 'Recarga de teste'); refreshWallet(); toast('Moedas adicionadas');
  },
  banner: () => setImage('banner'),
  changeAvatar: () => setImage('avatar'),
  edit: () => sheet(`<h3>Editar perfil</h3><form data-form="profile" class="stack"><button type="button" class="btn ghost" data-act="changeAvatar">Trocar foto</button>
    <input name="name" value="${esc(S.me.name)}" placeholder="Nome" required maxlength="30"><input name="handle" value="${esc(S.me.handle)}" placeholder="Usuário" required maxlength="24" pattern="[A-Za-z0-9_.]+">
    <textarea name="bio" placeholder="Bio" maxlength="120">${esc(S.me.bio)}</textarea><button class="btn wide">Salvar</button></form>`),
  settings: () => page('Configurações', settingsBody(), 'settings'),
  option: b => { const k = b.dataset.key; S.settings[k] = !S.settings[k]; save(); applySettings(); b.querySelector('.switch').classList.toggle('on'); },
  restore: () => { S.hidden = []; save(); refreshSettings(); toast('Publicações restauradas'); },
  clearNotes: () => { S.notes = []; S.unread = 0; save(); badge(); toast('Atividade limpa'); },
  storage: async () => { const e = await navigator.storage?.estimate?.(); toast(e ? `${(e.usage / 1048576).toFixed(1)} MB usados` : 'Informação indisponível'); },
  invite: () => { const text = 'Conheça o LiMidy!'; window.Android ? Android.share(text) : navigator.clipboard?.writeText(text).then(() => toast('Texto copiado')); },
  about: () => sheet('<h3>LiMidy 2.2</h3><p class="hint">App de vídeos curtos criado por Lipee. Os dados ficam salvos neste aparelho.</p>'),
  accounts: () => sheet(`<h3>Contas</h3>${DB.accounts().map(u => `<button class="row" data-act="switch" data-id="${u.id}"><span class="avatar" style="--a:#22C55E;--b:#2F80FF" ${u.avatar ? `data-bg="${u.avatar}"` : ''}>${u.avatar ? '' : esc(u.name[0])}</span><span>${esc(u.name)}<small>@${esc(u.handle)}</small></span>${u.active ? icon('check') : ''}</button>`).join('')}<button class="row" data-act="newAccount"><span class="round">${icon('plus')}</span><span>Adicionar conta</span></button>`),
  switch: b => { const u = DB.accounts().find(x => x.id === b.dataset.id); if (u.active) return closeSheet(); DB.switchAccount(u.id); reloadProfile(); },
  newAccount: () => sheet(`<h3>Adicionar conta</h3><form data-form="account" class="stack"><input name="nick" placeholder="Nome" required maxlength="30"><input name="handle" placeholder="Usuário (sem espaços)" required maxlength="24" pattern="[A-Za-z0-9_.]+"><button class="btn wide">Criar conta</button></form><p class="hint">Conta local, salva neste aparelho.</p>`),
  removeAccount: async () => { if (await ask('Remover conta?', 'Publicações e carteira desta conta serão apagadas.', 'Remover')) { await DB.removeAccount(); reloadProfile(); } },
  reset: async () => { if (await ask('Apagar tudo?', 'Todas as contas e publicações deste aparelho serão apagadas.', 'Apagar')) { await DB.reset(); location.reload(); } },
  dialogYes: () => answer?.(true),
  dialogNo: () => answer?.(false)
};
async function setImage(key) {
  const f = await pick('image/*'); if (!f) return;
  const old = S.me[key]; S.me[key] = await DB.put(f); save(); await DB.remove(old);
  closeSheet(); render();
}
const forms = {
  search: f => { const i = f.elements.q; if (!i.value.trim()) i.value = picks[0] || ''; showResults(i.value); i.blur(); },
  account: f => { const name = f.nick.value.trim(); if (!name) return; DB.addAccount(name, f.handle.value.trim()); reloadProfile(); },
  comment: f => { const text = f.text.value.trim(); if (text) addComment({ text }); },
  message: f => { const text = f.text.value.trim(); if (text) { sendMessage(f.closest('.page'), { text }); f.reset(); f.previousElementSibling.hidden = true; } },
  profile: f => { Object.assign(S.me, { name: f.elements.name.value.trim() || 'Você', handle: f.handle.value.trim(), bio: f.bio.value.trim() }); save(); closeSheet(); render(); }
};

function start() {
  document.documentElement.style.setProperty('--sat', (window.Android?.statusBar?.() || 0) + 'px');
  $$('#nav button').forEach(b => {
    const t = b.dataset.tab;
    if (t !== 'create') b.innerHTML = icon({ home: 'home', friends: 'users', inbox: 'chat', profile: 'user' }[t]) + `<small>${{ home: 'Início', friends: 'Amigos', inbox: 'Mensagens', profile: 'Perfil' }[t]}</small>`;
    else b.innerHTML = `<span class="plus">${icon('plus')}</span>`;
    b.onclick = () => { if (t === 'create') return openCamera(); tab = t; render(); };
  });
  document.addEventListener('click', e => {
    const b = e.target.closest('[data-act]');
    if (b) return actions[b.dataset.act]?.(b, b.closest('.slide'), e);
    const s = e.target.closest('.slide');
    if (s) tapSlide(s, e);
  });
  document.addEventListener('submit', e => { e.preventDefault(); forms[e.target.dataset.form]?.(e.target); });
  document.addEventListener('input', e => { if (e.target.id === 'q') showResults(e.target.value); });
  // Um único áudio tocando em chats e comentários
  ['loadedmetadata', 'durationchange', 'timeupdate', 'play', 'pause', 'ended'].forEach(t => document.addEventListener(t, voiceUpdate, true));
  document.addEventListener('touchstart', () => {}, { passive: true }); // ativa :active no WebView
  document.addEventListener('click', e => S.settings.vibrate && e.target.closest('button') && navigator.vibrate?.(12), true);
  try { tab = sessionStorage.getItem('tab') || tab; sessionStorage.removeItem('tab'); } catch {}
  applySettings(); render();
}
window.appBack = () => {
  if (answer) answer(false);
  else if (!$('#sheet').hidden) closeSheet();
  else if (window.cameraBack?.()) return true;
  else if ($('#pages').children.length) closePage();
  else if (tab !== 'home') { tab = 'home'; render(); }
  else return false;
  return true;
};
window.appPause = () => { $$('#pages .page').forEach(p => p.pause?.()); pauseFeed(); stopVoice(); $$('audio,video:not(.live)').forEach(m => m.pause()); window.cameraPause?.(); };
window.appResume = () => { $('#pages').lastElementChild?.resume?.(); window.cameraResume?.(); resumeFeed(); };
