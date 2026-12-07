/* TAYRO sound effects - synthesized with WebAudio (no audio files needed). */
const Sfx = (() => {
  let ctx = null;
  let on = true, vol = 0.5;
  try { on = JSON.parse(localStorage.getItem('tt_sfx') ?? 'true'); vol = +(localStorage.getItem('tt_vol') ?? 0.5); } catch (e) {}
  let lastHover = 0;

  function ac() {
    if (!on) return null;
    if (!ctx) {
      const A = window.AudioContext || window.webkitAudioContext;
      if (!A) return null;
      try { ctx = new A(); } catch (e) { return null; }
    }
    if (ctx.state === 'suspended') ctx.resume().catch(() => {});
    return ctx;
  }
  function tone(freq, dur, { type = 'sine', gain = 0.12, slide = 0, delay = 0 } = {}) {
    const c = ac(); if (!c) return;
    const t = c.currentTime + delay;
    const o = c.createOscillator(), g = c.createGain();
    o.type = type; o.frequency.setValueAtTime(freq, t);
    if (slide) o.frequency.exponentialRampToValueAtTime(Math.max(30, freq + slide), t + dur);
    const peak = gain * vol * 2;
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(Math.max(0.0002, peak), t + 0.012);
    g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
    o.connect(g).connect(c.destination);
    o.start(t); o.stop(t + dur + 0.02);
  }
  function noise(dur, { gain = 0.08, freq = 2500, delay = 0 } = {}) {
    const c = ac(); if (!c) return;
    const t = c.currentTime + delay;
    const buf = c.createBuffer(1, Math.ceil(c.sampleRate * dur), c.sampleRate);
    const d = buf.getChannelData(0);
    for (let i = 0; i < d.length; i++) d[i] = (Math.random() * 2 - 1) * (1 - i / d.length);
    const s = c.createBufferSource(); s.buffer = buf;
    const f = c.createBiquadFilter(); f.type = 'bandpass'; f.frequency.value = freq; f.Q.value = 0.8;
    const g = c.createGain(); g.gain.value = gain * vol * 2;
    s.connect(f).connect(g).connect(c.destination); s.start(t);
  }
  return {
    get on() { return on; },
    get vol() { return vol; },
    setOn(v) { on = !!v; try { localStorage.setItem('tt_sfx', JSON.stringify(on)); } catch (e) {} if (on) this.click(); },
    setVol(v) { vol = Math.min(1, Math.max(0, +v)); try { localStorage.setItem('tt_vol', String(vol)); } catch (e) {} },
    hover() { const n = performance.now(); if (n - lastHover < 70) return; lastHover = n; tone(1400, 0.05, { type: 'triangle', gain: 0.03 }); },
    click() { tone(660, 0.07, { type: 'square', gain: 0.05 }); tone(990, 0.09, { type: 'square', gain: 0.04, delay: 0.05 }); },
    open() { tone(300, 0.28, { type: 'sawtooth', gain: 0.05, slide: 700 }); noise(0.25, { gain: 0.03, freq: 3500 }); },
    close() { tone(700, 0.22, { type: 'sawtooth', gain: 0.04, slide: -450 }); },
    switchChannel() { noise(0.35, { gain: 0.09, freq: 1800 }); tone(220, 0.12, { type: 'square', gain: 0.03, delay: 0.05 }); },
    intro() { [523, 659, 784, 1047].forEach((f, i) => tone(f, 0.22, { type: 'triangle', gain: 0.07, delay: i * 0.09 })); },
    trailer() { tone(110, 0.6, { type: 'sawtooth', gain: 0.06, slide: 90 }); noise(0.5, { gain: 0.05, freq: 900 }); },
    zapIn() { tone(380, 0.22, { type: 'sawtooth', gain: 0.04, slide: 900 }); noise(0.14, { gain: 0.04, freq: 3000 }); tone(1320, 0.2, { type: 'sine', gain: 0.07, delay: 0.16 }); tone(1760, 0.26, { type: 'sine', gain: 0.05, delay: 0.26 }); },
    zapOut() { tone(1000, 0.3, { type: 'sawtooth', gain: 0.035, slide: -650 }); noise(0.2, { gain: 0.03, freq: 1400, delay: 0.05 }); },
    whoosh() { noise(0.32, { gain: 0.05, freq: 1100 }); tone(260, 0.3, { type: 'sine', gain: 0.03, slide: 380 }); },
    chime() { [880, 1175, 1568].forEach((f, i) => tone(f, 0.25, { type: 'sine', gain: 0.07, delay: i * 0.09 })); },
    fav() { tone(880, 0.1, { type: 'sine', gain: 0.08 }); tone(1320, 0.18, { type: 'sine', gain: 0.07, delay: 0.08 }); },
    error() { tone(200, 0.18, { type: 'square', gain: 0.05 }); tone(150, 0.25, { type: 'square', gain: 0.05, delay: 0.16 }); }
  };
})();
