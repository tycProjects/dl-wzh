const FILTERS = [['Normal', 'none'], ['Vivo', 'saturate(1.6) contrast(1.1)'], ['Quente', 'sepia(.35) saturate(1.4)'], ['Frio', 'hue-rotate(20deg) saturate(1.1) brightness(1.05)'], ['P&B', 'grayscale(1) contrast(1.15)'], ['Retrô', 'sepia(.7) contrast(.95)']];
const FLASH = ['#FFFFFF', '#FFD6A5', '#FF5FA2', '#9D6BFF', '#38BDF8', '#4ADE80', '#FACC15', '#FF4D4D'];
const MODES = [['600', '10min'], ['180', '3min'], ['60', '60s'], ['15', '15s'], ['photo', 'Foto'], ['live', 'LIVE']];
let cam;
const clock = s => `${s / 60 | 0}:${String(s % 60 | 0).padStart(2, '0')}`;

function openCamera() {
  const el = page('', `<div class="stage"><canvas width="720" height="1280"></canvas><video class="live" muted playsinline></video><div class="count"></div><div class="rectime"></div></div>
  <button class="soundpill" data-cam="sound">${icon('music')}<span>Adicionar som</span></button>
  <div class="tools">${[['flip', 'flip', 'Virar'], ['flash', 'bolt', 'Flash'], ['timer', 'timer', 'Timer'], ['filters', 'filter', 'Filtros'], ['beauty', 'beauty', 'Beleza'], ['text', 'text', 'Texto']].map(([k, ic, t]) => `<button data-cam="${k}">${icon(ic)}<small class="${k}-label">${t}</small></button>`).join('')}</div>
  <div class="drawer" hidden></div>
  <div class="controls"><div class="modes">${MODES.map(([k, t]) => `<button data-cam="mode" data-k="${k}">${t}</button>`).join('')}</div>
  <div class="shoot"><button data-cam="gallery">${icon('image')}<small>Galeria</small></button><button class="shutter" data-cam="shoot" aria-label="Gravar"></button><span></span></div></div>
  <div class="livehud"><div class="livebar"><b>AO VIVO</b><span class="livetime">0:00</span><span>${icon('eye')} 0</span><button data-cam="endLive">Encerrar</button></div>
    <div class="livefoot"><div class="livechat"></div><small>Prévia local: o público entra quando o servidor for conectado.</small><form class="composer" data-form="live"><input name="text" placeholder="Comentar…" autocomplete="off" maxlength="120"><button class="btn send" aria-label="Enviar">${icon('send')}</button></form></div></div>
  <form class="textedit" data-form="camText" hidden><input name="text" placeholder="Digite seu texto" autocomplete="off" maxlength="60">
    <div class="swatches">${FLASH.concat('#000000').map(x => `<button type="button" data-cam="textColor" data-c="${x}" style="background:${x}" aria-label="Cor ${x}"></button>`).join('')}</div><button class="btn">Concluir</button></form>`, 'camera');
  cam = { el, facing: 'user', mode: '15', filter: 'none', beauty: S.settings.beauty ?? .6, timer: 0, text: '', color: '#FFFFFF', flash: null, power: .8, torch: false, video: $('video', el), canvas: $('canvas', el) };
  el.cleanup = () => { closeCamera(); };
  el.addEventListener('click', e => { const b = e.target.closest('[data-cam]'); if (b) camActions[b.dataset.cam](b); });
  setMode('15'); startStream();
}
async function startStream() {
  const c = cam; if (!c) return;
  stopStream();
  const token = c.token = Symbol();
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: c.facing, width: { ideal: 1280 }, height: { ideal: 720 } },
      audio: true
    });
    if (cam !== c || c.token !== token) return stream.getTracks().forEach(t => t.stop());
    c.stream = stream; c.video.srcObject = stream; await c.video.play().catch(() => {}); draw();
  } catch { if (cam === c && c.token === token) toast('Permita o acesso à câmera e ao microfone'); }
}
function stopStream() {
  if (!cam) return;
  cancelAnimationFrame(cam.raf); cam.stream?.getTracks().forEach(t => t.stop()); cam.stream = null; cam.token = null; cam.torch = false;
}
// O canvas é o que se grava: filtro, espelhamento e texto saem no vídeo
function draw() {
  const c = cam; if (!c) return;
  cancelAnimationFrame(c.raf);
  const g = c.canvas.getContext('2d'), v = c.video, W = 720, H = 1280;
  g.filter = 'none'; g.fillStyle = '#000'; g.fillRect(0, 0, W, H);
  if (v.videoWidth) {
    const k = Math.max(W / v.videoWidth, H / v.videoHeight), w = v.videoWidth * k, h = v.videoHeight * k;
    g.save(); g.filter = c.filter;
    if (c.facing === 'user') { g.translate(W, 0); g.scale(-1, 1); }
    g.drawImage(c.beauty ? beautify(v, c.beauty) : v, (W - w) / 2, (H - h) / 2, w, h); g.restore();
  }
  if (c.text) {
    g.font = 'bold 56px sans-serif'; g.textAlign = 'center'; g.lineWidth = 8; g.lineJoin = 'round';
    g.strokeStyle = c.color === '#000000' ? '#fffc' : '#000a'; g.fillStyle = c.color;
    const lines = c.text.split(' ').reduce((l, word) => {
      const next = l.length ? l[l.length - 1] + ' ' + word : word;
      l.length && g.measureText(next).width <= W - 80 ? l[l.length - 1] = next : l.push(word);
      return l;
    }, []);
    lines.forEach((t, i) => { g.strokeText(t, W / 2, 260 + i * 70, W - 60); g.fillText(t, W / 2, 260 + i * 70, W - 60); });
  }
  c.raf = requestAnimationFrame(draw);
}
function setMode(k) {
  cam.mode = k;
  $$('[data-cam=mode]', cam.el).forEach(b => b.classList.toggle('on', b.dataset.k === k));
  cam.el.classList.toggle('live-mode', k === 'live');
}
function startLive() {
  const c = cam; c.live = Date.now(); c.comments = 0; c.busy = false;
  $('.drawer', c.el).hidden = true; $('.livechat', c.el).innerHTML = ''; $('.livetime', c.el).textContent = '0:00';
  c.el.classList.add('living');
  c.clock = setInterval(() => $('.livetime', c.el).textContent = clock((Date.now() - c.live) / 1000), 500);
}
function endLive() {
  const c = cam; if (!c?.live) return;
  const time = clock((Date.now() - c.live) / 1000);
  clearInterval(c.clock); c.live = null; c.el.classList.remove('living'); answer?.(false);
  note('eye', `Live encerrada: duração ${time}, ${c.comments} comentário(s).`);
  sheet(`<h3>Live encerrada</h3><p class="hint">Duração: ${time} · Comentários: ${c.comments}</p><button class="btn wide" data-act="closeSheet">Concluir</button>`);
}
async function confirmEnd() { if (await ask('Encerrar a live?', 'A transmissão será finalizada.', 'Encerrar')) endLive(); }
window.cameraBack = () => {
  if (!cam || $('#pages').lastElementChild !== cam.el) return false;
  const edit = $('.textedit', cam.el);
  if (!edit.hidden) { edit.hidden = true; return true; }
  if (cam.live) { confirmEnd(); return true; }
  return false;
};
function applyFlash() {
  const c = cam, on = !!c.flash;
  c.el.classList.toggle('flashing', on);
  c.el.style.setProperty('--flash', c.flash || 'transparent');
  c.el.style.setProperty('--power', c.power);
  window.Android?.brightness(on ? 1 : -1);
}
function drawer(kind, html) {
  const d = $('.drawer', cam.el), close = !d.hidden && d.dataset.kind === kind;
  d.dataset.kind = kind; d.innerHTML = html; d.hidden = close;
}
const flashDrawer = () => `<div class="swatches"><button data-cam="color" data-c="">✕</button>${FLASH.map(c => `<button data-cam="color" data-c="${c}" style="background:${c}" class="${cam.flash === c ? 'on' : ''}" aria-label="Cor ${c}"></button>`).join('')}<label class="custom">+<input type="color" value="${cam.flash || '#ff00ff'}"></label></div><label>Intensidade<input type="range" min=".3" max="1" step=".05" value="${cam.power}"></label>`;

const camActions = {
  mode: b => {
    if (cam.busy) return;
    setMode(b.dataset.k);
  },
  flip: () => { if (cam.busy) return; cam.facing = cam.facing === 'user' ? 'environment' : 'user'; cam.flash = null; applyFlash(); $('.drawer', cam.el).hidden = true; startStream(); },
  async flash() {
    if (cam.facing === 'environment') {
      try { await cam.stream.getVideoTracks()[0].applyConstraints({ advanced: [{ torch: !cam.torch }] }); cam.torch = !cam.torch; toast(cam.torch ? 'Lanterna ligada' : 'Lanterna desligada'); }
      catch { toast('Lanterna não disponível neste aparelho'); }
      return;
    }
    drawer('flash', flashDrawer());
    $$('.drawer input', cam.el).forEach(i => i.oninput = () => { i.type === 'color' ? cam.flash = i.value : cam.power = +i.value; applyFlash(); });
  },
  color: b => { cam.flash = b.dataset.c || null; applyFlash(); $$('.swatches button', cam.el).forEach(x => x.classList.toggle('on', x === b && !!cam.flash)); },
  filters: () => drawer('filters', `<div class="chips">${FILTERS.map(([n, f]) => `<button data-cam="filter" data-f="${f}" class="${cam.filter === f ? 'on' : ''}">${n}</button>`).join('')}</div>`),
  filter: b => { cam.filter = b.dataset.f; $$('[data-cam=filter]', cam.el).forEach(x => x.classList.toggle('on', x === b)); },
  beauty: () => {
    drawer('beauty', `<label>Suavidade da pele<input type="range" min="0" max="1" step=".05" value="${cam.beauty}"></label>`);
    $('.drawer input', cam.el).oninput = e => { cam.beauty = S.settings.beauty = +e.target.value; save(); };
  },
  timer: () => { cam.timer = { 0: 3, 3: 10, 10: 0 }[cam.timer]; $('.timer-label', cam.el).textContent = cam.timer ? cam.timer + 's' : 'Timer'; },
  text: () => {
    const f = $('.textedit', cam.el), i = f.elements.text;
    i.value = cam.text; i.style.color = cam.color; f.hidden = false; $('.drawer', cam.el).hidden = true; i.focus();
  },
  textColor: b => { cam.color = b.dataset.c; $('.textedit input', cam.el).style.color = cam.color; },
  endLive: () => confirmEnd(),
  sound() { if (!cam.busy) openMusic(); },
  async gallery() {
    if (cam.busy) return;
    const f = await pick('video/*,image/*'); if (!f) return;
    const type = f.type.split('/')[0];
    if (!['video', 'image'].includes(type)) return toast('Formato não suportado');
    editor(f, type);
  },
  shoot() {
    const c = cam;
    if (c.recorder?.state === 'recording') return c.recorder.stop();
    if (c.busy) { clearInterval(c.countdown); c.busy = false; $('.count', c.el).textContent = ''; return; }
    if (!c.stream) return startStream();
    c.busy = true; $('.drawer', c.el).hidden = true;
    const go = () => c.mode === 'photo' ? snap() : c.mode === 'live' ? startLive() : record();
    if (!c.timer) return go();
    let n = c.timer; $('.count', c.el).textContent = n;
    c.countdown = setInterval(() => {
      $('.count', c.el).textContent = --n || '';
      if (!n) { clearInterval(c.countdown); go(); }
    }, 1000);
  }
};
function snap() {
  const c = cam;
  c.canvas.toBlob(b => { c.busy = false; if (cam === c) editor(b, 'image'); }, 'image/jpeg', .92);
}
async function record() {
  const c = cam;
  let tracks = c.stream.getAudioTracks(), ctx, music;
  try {
    if (c.sound) { // mistura microfone + som escolhido
      ctx = new AudioContext(); await ctx.resume();
      const out = ctx.createMediaStreamDestination();
      ctx.createMediaStreamSource(new MediaStream(tracks)).connect(out);
      music = ctx.createBufferSource();
      music.buffer = await ctx.decodeAudioData(await c.sound.file.arrayBuffer());
      music.loop = true; music.connect(out); music.connect(ctx.destination);
      tracks = out.stream.getAudioTracks();
    }
    if (cam !== c) return ctx?.close();
    const video = c.canvas.captureStream(30);
    const stream = new MediaStream([...video.getVideoTracks(), ...tracks]);
    const prefs = ['video/webm;codecs=vp8,opus', 'video/webm', 'video/mp4'];
    const rec = c.recorder = new MediaRecorder(stream, { mimeType: prefs.find(t => MediaRecorder.isTypeSupported(t)), videoBitsPerSecond: 2500000 });
    const chunks = [], max = +c.mode, began = Date.now(), used = music ? c.sound : null;
    rec.ondataavailable = e => e.data.size && chunks.push(e.data);
    rec.onstop = () => {
      clearInterval(c.clock); video.getTracks().forEach(t => t.stop()); music?.stop(); ctx?.close();
      c.busy = false; c.el.classList.remove('recording'); $('.rectime', c.el).textContent = '';
      if (cam === c && chunks.length) editor(new Blob(chunks, { type: rec.mimeType }), 'video', used);
    };
    rec.start(1000); music?.start(); c.el.classList.add('recording');
    c.clock = setInterval(() => {
      const s = (Date.now() - began) / 1000;
      $('.rectime', c.el).textContent = `${clock(s)} / ${clock(max)}`;
      if (s >= max) rec.stop();
    }, 200);
  } catch { c.busy = false; ctx?.close(); toast('Não foi possível gravar'); }
}
function editor(blob, type, used) { // used: música gravada junto no vídeo
  const c = cam; if (!c) return;
  c.flash = null; applyFlash(); stopStream();
  const url = URL.createObjectURL(blob);
  const el = page('', `<div class="preview">${type === 'image' ? `<img src="${url}" alt="Prévia">` : `<video src="${url}" autoplay loop playsinline></video>`}</div>
  <form><textarea name="caption" rows="2" placeholder="Escreva uma legenda…" maxlength="300"></textarea>
    <div class="chips">${['#limidy', '#paravocê', '#games', '#musica'].map(t => `<button type="button" class="tagadd">${t}</button>`).join('')}</div>
    <label class="privacy">${icon('lock')}<span>Só eu posso ver</span><input type="checkbox" name="private" ${S.settings.privateDefault ? 'checked' : ''}><i class="switch"></i></label>
    <div class="publish"><button type="button" class="btn ghost tostory">${icon('plus')} Seu story</button><button class="btn">${icon('check')} Publicar</button></div></form>`, 'editor');
  el.cleanup = () => { URL.revokeObjectURL(url); if (cam === c && c.el.isConnected) startStream(); };
  const form = $('form', el), video = $('video', el);
  if (video) video.onclick = () => video.paused ? video.play() : video.pause();
  $$('.tagadd', el).forEach(b => b.onclick = () => { const t = form.elements.caption; if (!t.value.includes(b.textContent)) t.value = `${t.value} ${b.textContent}`.trim(); });
  const finish = async (apply, next) => {
    const buttons = $$('.publish .btn', el); buttons.forEach(b => b.disabled = true);
    try {
      apply(await DB.put(blob)); save();
      cam = null; c.el.cleanup = null;
      while ($('#pages').lastElementChild) closePage();
      tab = next; render();
    } catch { buttons.forEach(b => b.disabled = false); toast('Sem espaço para salvar'); }
  };
  $('.tostory', el).onclick = () => finish(media => { S.stories.push({ type, media, ts: Date.now() }); note('check', 'Story adicionado por 24 horas.'); }, 'friends');
  form.onsubmit = e => {
    e.preventDefault(); e.stopPropagation();
    const hidden = form.elements.private.checked;
    profileTab = hidden ? 'private' : 'posts'; feedTab = 'foryou';
    finish(media => {
      S.posts.unshift({ id: 'p' + Date.now(), user: 'me', type, media, private: hidden, caption: form.elements.caption.value.trim(), sound: used?.name || 'Som original', credit: used?.credit, likes: 0 });
      pinned = S.posts[0].id;
      note('check', 'Sua publicação foi salva neste aparelho.');
    }, hidden ? 'profile' : 'home');
  };
}
Object.assign(forms, {
  camText: f => { cam.text = f.elements.text.value.trim(); f.hidden = true; f.elements.text.blur(); },
  live: f => {
    const t = f.elements.text.value.trim(); if (!t || !cam?.live) return;
    cam.comments++; $('.livechat', cam.el).insertAdjacentHTML('beforeend', `<p><b>${esc(S.me.name)}</b> ${esc(t)}</p>`);
    f.reset(); const box = $('.livechat', cam.el); box.scrollTop = box.scrollHeight;
  }
});
function closeCamera() {
  if (!cam) return;
  clearInterval(cam.countdown); clearInterval(cam.clock);
  const r = cam.recorder; stopStream(); window.Android?.brightness(-1);
  cam = null; if (r?.state === 'recording') r.stop();
}
window.cameraPause = () => {
  if (!cam) return;
  endLive();
  clearInterval(cam.countdown);
  if (cam.recorder?.state === 'recording') cam.recorder.stop();
  else { cam.busy = false; $('.count', cam.el).textContent = ''; stopStream(); }
  window.Android?.brightness(-1);
};
window.cameraResume = () => {
  if (cam && !cam.stream && $('#pages').lastElementChild === cam.el) { startStream(); applyFlash(); }
};

/* ---------- Pesquisa visual (compara cores no próprio aparelho) ---------- */
function openVisual() {
  const el = page('Pesquisa visual', `<video class="live" muted playsinline></video><div class="frame"><i></i><i></i><i></i><i></i></div>
    <p>Encontre vídeos com cores parecidas</p>
    <div class="vbar"><span></span><button class="vshot" aria-label="Pesquisar">${icon('search')}</button><button class="vsend">${icon('image')}<small>Enviar</small></button></div>`, 'visual');
  const video = $('video', el);
  let stream, token, torch = false;
  const stop = () => { token = null; torch = false; stream?.getTracks().forEach(t => t.stop()); stream = null; };
  const startVideo = async () => {
    stop(); const mine = token = Symbol();
    try {
      const s = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' }, audio: false });
      if (token !== mine) return s.getTracks().forEach(t => t.stop());
      stream = s; video.srcObject = s; video.play().catch(() => {});
    } catch { if (token === mine) toast('Permita o acesso à câmera ou envie uma foto'); }
  };
  el.cleanup = el.pause = stop; el.resume = startVideo;
  $('header i', el).outerHTML = `<button class="vflash" aria-label="Flash">${icon('bolt')}</button>`;
  $('.vflash', el).onclick = async e => {
    const button = e.currentTarget;
    try { await stream.getVideoTracks()[0].applyConstraints({ advanced: [{ torch: !torch }] }); torch = !torch; button.classList.toggle('on', torch); }
    catch { toast('Lanterna não disponível neste aparelho'); }
  };
  $('.vshot', el).onclick = () => {
    if (!video.videoWidth) return toast('Aguarde a câmera');
    visualResults(snapshot(video, video.videoWidth, video.videoHeight));
  };
  $('.vsend', el).onclick = async () => {
    const f = await pick('image/*'); if (!f || !el.isConnected) return;
    try { const img = await createImageBitmap(f); visualResults(snapshot(img, img.width, img.height)); }
    catch { toast('Não foi possível abrir a imagem'); }
  };
  startVideo();
}
// Recorte quadrado central, reduzido
function snapshot(source, w, h) {
  const canvas = document.createElement('canvas'), side = Math.min(w, h);
  canvas.width = canvas.height = 96;
  canvas.getContext('2d').drawImage(source, (w - side) / 2, (h - side) / 2, side, side, 0, 0, 96, 96);
  return canvas;
}
function meanColor(canvas) {
  const d = canvas.getContext('2d').getImageData(0, 0, 96, 96).data, sum = [0, 0, 0];
  for (let i = 0; i < d.length; i += 4) for (let k = 0; k < 3; k++) sum[k] += d[i + k];
  return sum.map(v => v / (d.length / 4));
}
async function postColor(p) {
  if (p.type === 'demo') {
    const canvas = document.createElement('canvas'); canvas.width = canvas.height = 96;
    const g = canvas.getContext('2d'), grad = g.createLinearGradient(0, 0, 96, 96);
    grad.addColorStop(0, p.c[0]); grad.addColorStop(1, p.c[1]); g.fillStyle = grad; g.fillRect(0, 0, 96, 96);
    return meanColor(canvas);
  }
  const url = await DB.url(p.media);
  const media = document.createElement(p.type === 'video' ? 'video' : 'img');
  await new Promise((ok, fail) => {
    media[p.type === 'video' ? 'onloadeddata' : 'onload'] = ok; media.onerror = fail;
    media.muted = true; media.preload = 'auto'; media.src = url; setTimeout(fail, 3000);
  });
  return meanColor(snapshot(media, media.videoWidth || media.naturalWidth, media.videoHeight || media.naturalHeight));
}
let visualBusy = false;
async function visualResults(shot) {
  if (visualBusy) return;
  visualBusy = true;
  try {
    const target = meanColor(shot), found = [];
    for (const p of publicPosts().filter(p => p.type !== 'audio')) {
      try { found.push([Math.hypot(...(await postColor(p)).map((v, k) => v - target[k])), p]); } catch {}
    }
    if (!$('#pages').lastElementChild?.classList.contains('visual')) return;
    closePage();
    page('Resultados', `<img class="vthumb" src="${shot.toDataURL('image/jpeg', .85)}" alt="Imagem pesquisada"><h3>Cores mais parecidas</h3>${grid(found.sort((a, b) => a[0] - b[0]).map(x => x[1]))}`);
  } finally { visualBusy = false; }
}
