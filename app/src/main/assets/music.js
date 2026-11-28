/* Músicas do app (geradas no aparelho, funcionam sem internet) e busca no Internet Archive (domínio público). */
const GENRES = [['LiMidy', ''], ['Pop', 'pop'], ['Lo-fi', 'lofi'], ['Eletrônica', 'electronic'], ['Hip hop', 'hip hop'], ['Rock', 'rock'], ['Calma', 'ambient']];
// nome, estilo, BPM, nota base (MIDI), acordes (semitons; negativo = menor), batida
const BUILTIN = [
  ['Noite Neon', 'Eletrônica', 124, 57, [[0, -1], [8, 1], [3, 1], [10, 1]], 'four'],
  ['Céu de Verão', 'Pop', 108, 60, [[0, 1], [7, 1], [9, -1], [5, 1]], 'pop'],
  ['Chuva Lenta', 'Lo-fi', 76, 55, [[0, -1], [5, -1], [8, 1], [7, 1]], 'lofi'],
  ['Rua 808', 'Hip hop', 90, 53, [[0, -1], [0, -1], [8, 1], [10, 1]], 'hop'],
  ['Estrada', 'Rock', 132, 52, [[0, 1], [10, 1], [5, 1], [0, 1]], 'rock'],
  ['Horizonte', 'Calma', 70, 58, [[0, 1], [9, -1], [5, 1], [7, 1]], 'calm']
];
// Posições em semicolcheias dentro de um compasso
const BEATS = {
  four: { kick: [0, 4, 8, 12], snare: [4, 12], hat: [2, 6, 10, 14], bass: [2, 6, 10, 14], wave: 'sawtooth' },
  pop: { kick: [0, 8, 10], snare: [4, 12], hat: [0, 2, 4, 6, 8, 10, 12, 14], bass: [0, 6, 8, 14], wave: 'triangle' },
  lofi: { kick: [0, 7, 10], snare: [4, 12], hat: [0, 3, 4, 8, 11, 12], bass: [0, 10], wave: 'sine' },
  hop: { kick: [0, 3, 10, 11], snare: [4, 12], hat: [0, 2, 4, 6, 8, 10, 12, 13, 14, 15], bass: [0, 3, 10], wave: 'sine' },
  rock: { kick: [0, 6, 8], snare: [4, 12], hat: [0, 2, 4, 6, 8, 10, 12, 14], bass: [0, 2, 4, 6, 8, 10, 12, 14], wave: 'sawtooth' },
  calm: { kick: [], snare: [], hat: [], bass: [0], wave: 'sine' }
};

async function synth([, , bpm, root, chords, style]) {
  const rate = 22050, step = 15 / bpm, bar = step * 16, beat = BEATS[style];
  const ctx = new OfflineAudioContext(1, Math.round(bar * 8 * rate), rate), master = ctx.createDynamicsCompressor();
  master.connect(ctx.destination);
  const noise = ctx.createBuffer(1, rate, rate);
  noise.getChannelData(0).forEach((_, i, d) => d[i] = Math.random() * 2 - 1);
  const env = (t, dur, vol, attack, out = master) => {
    const g = ctx.createGain();
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(vol, t + attack); g.gain.exponentialRampToValueAtTime(.001, t + dur);
    g.connect(out); return g;
  };
  const filter = (type, frequency) => { const f = ctx.createBiquadFilter(); f.type = type; f.frequency.value = frequency; f.connect(master); return f; };
  const tone = (t, midi, dur, vol, type, out, attack = .01) => {
    const o = ctx.createOscillator(); o.type = type; o.frequency.value = 440 * 2 ** ((midi - 69) / 12);
    o.connect(env(t, dur, vol, attack, out)); o.start(t); o.stop(t + dur);
  };
  const hit = (t, dur, vol, out) => { const s = ctx.createBufferSource(); s.buffer = noise; s.connect(env(t, dur, vol, .002, out)); s.start(t); s.stop(t + dur); };
  const low = filter('lowpass', style === 'rock' ? 1100 : 600), pad = filter('lowpass', style === 'lofi' ? 900 : 2200);
  const snare = filter('bandpass', 1800), hat = filter('highpass', 7000);

  for (let n = 0; n < 8; n++) {
    const [offset, quality] = chords[n % 4], base = root + offset, at = s => n * bar + s * step;
    const notes = [base, base + (quality > 0 ? 4 : 3), base + 7];
    notes.forEach(m => tone(at(0), m, bar, style === 'calm' ? .13 : .07, style === 'rock' ? 'sawtooth' : 'triangle', pad, .08));
    beat.bass.forEach(s => tone(at(s), base - 24, style === 'calm' ? bar : step * 1.9, beat.wave === 'sawtooth' ? .22 : .38, beat.wave, low));
    beat.kick.forEach(s => {
      const o = ctx.createOscillator(), t = at(s);
      o.frequency.setValueAtTime(140, t); o.frequency.exponentialRampToValueAtTime(45, t + .12);
      o.connect(env(t, .22, .7, .002)); o.start(t); o.stop(t + .22);
    });
    beat.snare.forEach(s => hit(at(s), .16, .4, snare));
    beat.hat.forEach(s => hit(at(s), .05, .12, hat));
    // melodia entra na segunda metade
    if (n >= 4 || style === 'calm') [0, 3, 6, 8, 11, 14].forEach((s, i) => tone(at(s), notes[(i + n) % 3] + 12, step * 1.9, .09, 'sine', master));
  }
  return wav(await ctx.startRendering());
}

function wav(buffer) {
  const data = buffer.getChannelData(0), v = new DataView(new ArrayBuffer(44 + data.length * 2));
  const text = (at, s) => [...s].forEach((c, i) => v.setUint8(at + i, c.charCodeAt(0)));
  text(0, 'RIFF'); v.setUint32(4, 36 + data.length * 2, true); text(8, 'WAVEfmt '); v.setUint32(16, 16, true);
  v.setUint16(20, 1, true); v.setUint16(22, 1, true); v.setUint32(24, buffer.sampleRate, true); v.setUint32(28, buffer.sampleRate * 2, true);
  v.setUint16(32, 2, true); v.setUint16(34, 16, true); text(36, 'data'); v.setUint32(40, data.length * 2, true);
  data.forEach((s, i) => v.setInt16(44 + i * 2, Math.max(-1, Math.min(1, s)) * 32767, true));
  return new Blob([v], { type: 'audio/wav' });
}

const ARCHIVE = 'https://archive.org/';
// No app o download passa pelo Android, o que evita bloqueio de CORS
const net = url => window.Android ? '/net?u=' + encodeURIComponent(url) : url;
const musicCache = {};
const first = v => Array.isArray(v) ? v.join(', ') : v;

async function getJSON(url) {
  const r = await fetch(net(url));
  if (!r.ok) throw new Error(r.status === 429 ? 'Limite de buscas atingido. Tente mais tarde.' : `O serviço de músicas não respondeu (${r.status}).`);
  return r.json();
}

function builtin() {
  return BUILTIN.map(def => {
    let made;
    return { title: def[0], info: `${def[1]} · ${mmss(1920 / def[2])}`, sound: `${def[0]} · LiMidy`,
      file: () => made ||= synth(def), src: async function () { return this.url ||= URL.createObjectURL(await this.file()); } };
  });
}
const local = builtin();

async function findMusic(query) {
  if (!query) return local;
  if (!musicCache[query]) {
    const terms = query.replace(/[^\p{L}\p{N} ]/gu, ' ').trim();
    if (!terms) return [];
    const q = `(${terms}) AND mediatype:audio AND collection:netlabels AND licenseurl:*publicdomain*`;
    const data = await getJSON(`${ARCHIVE}advancedsearch.php?q=${encodeURIComponent(q)}&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=licenseurl&sort[]=downloads+desc&rows=20&output=json`);
    musicCache[query] = data.response.docs.map(archiveTrack);
  }
  return musicCache[query];
}

function archiveTrack(d) {
  const title = first(d.title) || 'Sem título', creator = first(d.creator) || 'Autor desconhecido';
  const licenseUrl = first(d.licenseurl) || '', license = licenseUrl.includes('/zero/') ? 'CC0' : 'Domínio público';
  const id = encodeURIComponent(d.identifier);
  let address, blob;
  // Cada item pode ter várias faixas: usa o primeiro MP3
  const resolve = async () => {
    if (!address) {
      const files = (await getJSON(`${ARCHIVE}metadata/${id}`)).files || [];
      const mp3 = files.filter(f => /\.mp3$/i.test(f.name)).sort((a, b) => a.name.localeCompare(b.name))[0];
      if (!mp3) throw new Error('Este item não tem MP3.');
      address = `${ARCHIVE}download/${id}/${mp3.name.split('/').map(encodeURIComponent).join('/')}`;
    }
    return address;
  };
  return {
    title, info: `${creator} · ${license}`, sound: `${title} · ${creator}`,
    credit: { title: `${title} · ${creator}`, license, url: `${ARCHIVE}details/${id}`, licenseUrl },
    src: resolve,
    file: async () => {
      if (!blob) {
        const r = await fetch(net(await resolve())); if (!r.ok) throw new Error('Não foi possível baixar a música.');
        blob = await r.blob();
      }
      return blob;
    }
  };
}

function openMusic() {
  const el = page('Sons', `<form class="msearch"><input name="q" type="search" enterkeyhint="search" placeholder="Buscar música na internet" autocomplete="off" maxlength="80"><button class="btn" aria-label="Buscar">${icon('search')}</button></form>
    <div class="chips">${GENRES.map(([n, q]) => `<button data-q="${q}">${n}</button>`).join('')}</div>
    <button class="row device">${icon('drive')}<span>Usar música do aparelho</span></button>
    ${cam.sound ? `<button class="row remove">${icon('close')}<span>Remover som atual</span></button>` : ''}
    <div class="tracks"></div><p class="wnote">As músicas LiMidy funcionam sem internet. As buscas usam o Internet Archive, apenas itens marcados como domínio público, e o crédito vai junto na publicação.</p><audio></audio>`, 'music');
  const camera = cam, list = $('.tracks', el), player = $('audio', el);
  let tracks = [], request = 0, listening = 0;
  el.cleanup = () => { request++; listening++; player.pause(); if (cam === camera && !cam.stream) startStream(); };
  const choose = sound => {
    if (cam !== camera || !el.isConnected) return;
    cam.sound = sound; $('.soundpill span', cam.el).textContent = sound?.name || 'Adicionar som'; closePage();
  };
  const mark = () => $$('.track', list).forEach(row => row.classList.toggle('on', !player.paused && player.track === tracks[row.dataset.i]));
  player.onplay = player.onpause = player.onended = mark;
  player.loop = true;
  async function load(query) {
    const mine = ++request; listening++; player.pause();
    $$('.chips button', el).forEach(b => b.classList.toggle('on', b.dataset.q === query));
    list.innerHTML = '<div class="loading"></div>';
    try {
      const found = await findMusic(query);
      if (mine !== request) return;
      tracks = found;
      list.innerHTML = tracks.map((t, i) => `<div class="track" data-i="${i}"><button class="listen" aria-label="Ouvir">${icon('play')}${icon('pause')}</button>
        <span><b>${esc(t.title)}</b><small>${esc(t.info)}</small></span><button class="btn pill use">Usar</button></div>`).join('') || '<p class="empty">Nenhuma música encontrada.</p>';
    } catch (e) {
      if (mine === request) list.innerHTML = `<p class="empty">${esc(e instanceof TypeError || e instanceof SyntaxError ? 'Sem conexão com o serviço de músicas.' : e.message)}<br>Toque em LiMidy para usar as músicas do app.</p>`;
    }
  }
  $('form', el).onsubmit = e => { e.preventDefault(); e.stopPropagation(); const i = e.target.elements.q; if (i.value.trim()) load(i.value.trim().toLowerCase()); i.blur(); };
  $('.chips', el).onclick = e => { const b = e.target.closest('button'); if (b) load(b.dataset.q); };
  $('.device', el).onclick = async () => {
    const f = await pick('audio/*'); if (f) choose({ name: f.name.replace(/\.\w+$/, ''), file: f });
  };
  const remove = $('.remove', el); if (remove) remove.onclick = () => choose(null);
  list.onclick = async e => {
    const button = e.target.closest('button'); if (!button) return;
    const t = tracks[button.closest('.track').dataset.i];
    if (button.classList.contains('listen')) {
      const mine = ++listening;
      if (player.track === t && !player.paused) return player.pause();
      try {
        if (player.track !== t) {
          player.pause();
          const src = await t.src(); if (mine !== listening) return;
          player.track = t; player.src = src;
        }
        await player.play();
      } catch { if (mine === listening) { player.track = null; toast('Não foi possível tocar esta música'); } }
      return;
    }
    button.disabled = true; button.textContent = 'Baixando…';
    try {
      choose({ name: t.sound, file: await t.file(), credit: t.credit });
    } catch { button.disabled = false; button.textContent = 'Usar'; toast('Não foi possível baixar a música'); }
  };
  load('');
}
