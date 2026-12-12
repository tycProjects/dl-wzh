(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function SoundEngine() {
    this.ctx = null;
    this.masterGain = null;
    this.noiseBuffer = null;
  }

  SoundEngine.prototype._isEnabled = function () {
    return !(Kokboru.saveManager && Kokboru.saveManager.data.settings.soundEnabled === false);
  };

  SoundEngine.prototype.unlock = function () {
    if (!this.ctx) {
      var AudioCtx = global.AudioContext || global.webkitAudioContext;
      if (!AudioCtx) return;
      this.ctx = new AudioCtx();
      this.masterGain = this.ctx.createGain();
      this.masterGain.gain.value = 0.65;
      this.masterGain.connect(this.ctx.destination);
      this._buildNoiseBuffer();
    }
    if (this.ctx && this.ctx.state === 'suspended') {
      this.ctx.resume().catch(function () {});
    }
  };

  SoundEngine.prototype._buildNoiseBuffer = function () {
    if (!this.ctx) return;
    var sr = this.ctx.sampleRate;
    var len = Math.floor(sr * 1.2);
    var buf = this.ctx.createBuffer(1, len, sr);
    var data = buf.getChannelData(0);
    for (var i = 0; i < len; i++) {
      data[i] = Math.random() * 2 - 1;
    }
    this.noiseBuffer = buf;
  };

  SoundEngine.prototype.playClick = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var osc = this.ctx.createOscillator();
      var gain = this.ctx.createGain();
      osc.type = 'triangle';
      osc.frequency.setValueAtTime(540, now);
      osc.frequency.exponentialRampToValueAtTime(240, now + 0.055);
      gain.gain.setValueAtTime(0.14, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.055);
      osc.connect(gain);
      gain.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + 0.06);
    } catch (e) {}
  };

  SoundEngine.prototype.playHoof = function (intensity) {
    if (!this._isEnabled()) return;
    if (!this.ctx || this.ctx.state !== 'running') return;
    try {
      var now = this.ctx.currentTime;
      var vol = Math.min(0.24, Math.max(0.03, (intensity || 0.5) * 0.16));

      var osc = this.ctx.createOscillator();
      var gain = this.ctx.createGain();
      osc.type = 'sine';
      var baseFreq = 115 + Math.random() * 30;
      osc.frequency.setValueAtTime(baseFreq, now);
      osc.frequency.exponentialRampToValueAtTime(42, now + 0.075);

      gain.gain.setValueAtTime(vol, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.08);
      osc.connect(gain);
      gain.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + 0.085);

      if (this.noiseBuffer) {
        var src = this.ctx.createBufferSource();
        src.buffer = this.noiseBuffer;
        var flt = this.ctx.createBiquadFilter();
        flt.type = 'bandpass';
        flt.frequency.value = 650 + Math.random() * 250;
        var ng = this.ctx.createGain();
        ng.gain.setValueAtTime(vol * 0.45, now);
        ng.gain.exponentialRampToValueAtTime(0.001, now + 0.05);
        src.connect(flt);
        flt.connect(ng);
        ng.connect(this.masterGain);
        src.start(now);
        src.stop(now + 0.055);
      }
    } catch (e) {}
  };

  SoundEngine.prototype.playClash = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var osc = this.ctx.createOscillator();
      var gain = this.ctx.createGain();
      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(160, now);
      osc.frequency.exponentialRampToValueAtTime(38, now + 0.16);
      gain.gain.setValueAtTime(0.28, now);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.17);
      osc.connect(gain);
      gain.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + 0.18);

      if (this.noiseBuffer) {
        var src = this.ctx.createBufferSource();
        src.buffer = this.noiseBuffer;
        var flt = this.ctx.createBiquadFilter();
        flt.type = 'lowpass';
        flt.frequency.value = 900;
        var ng = this.ctx.createGain();
        ng.gain.setValueAtTime(0.24, now);
        ng.gain.exponentialRampToValueAtTime(0.001, now + 0.14);
        src.connect(flt);
        flt.connect(ng);
        ng.connect(this.masterGain);
        src.start(now);
        src.stop(now + 0.15);
      }
    } catch (e) {}
  };

  SoundEngine.prototype.playPickup = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var freqs = [330, 495];
      for (var i = 0; i < freqs.length; i++) {
        var osc = this.ctx.createOscillator();
        var gain = this.ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(freqs[i], now + i * 0.05);
        gain.gain.setValueAtTime(0.16, now + i * 0.05);
        gain.gain.exponentialRampToValueAtTime(0.001, now + i * 0.05 + 0.12);
        osc.connect(gain);
        gain.connect(this.masterGain);
        osc.start(now + i * 0.05);
        osc.stop(now + i * 0.05 + 0.13);
      }
    } catch (e) {}
  };

  SoundEngine.prototype.playWhistle = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var osc = this.ctx.createOscillator();
      var lfo = this.ctx.createOscillator();
      var lfoGain = this.ctx.createGain();
      var gain = this.ctx.createGain();

      osc.type = 'sine';
      osc.frequency.setValueAtTime(2650, now);
      lfo.frequency.setValueAtTime(36, now);
      lfoGain.gain.setValueAtTime(140, now);
      lfo.connect(lfoGain);
      lfoGain.connect(osc.frequency);

      gain.gain.setValueAtTime(0.01, now);
      gain.gain.linearRampToValueAtTime(0.18, now + 0.04);
      gain.gain.setValueAtTime(0.16, now + 0.34);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.48);

      osc.connect(gain);
      gain.connect(this.masterGain);
      osc.start(now);
      lfo.start(now);
      osc.stop(now + 0.5);
      lfo.stop(now + 0.5);
    } catch (e) {}
  };

  SoundEngine.prototype.playGoalFanfare = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var notes = [293.66, 369.99, 440.0, 587.33];
      for (var i = 0; i < notes.length; i++) {
        var t = now + i * 0.09;
        var osc = this.ctx.createOscillator();
        var gain = this.ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(notes[i], t);
        gain.gain.setValueAtTime(0.22, t);
        gain.gain.exponentialRampToValueAtTime(0.001, t + 0.42);
        osc.connect(gain);
        gain.connect(this.masterGain);
        osc.start(t);
        osc.stop(t + 0.45);
      }

      if (this.noiseBuffer) {
        var src = this.ctx.createBufferSource();
        src.buffer = this.noiseBuffer;
        var flt = this.ctx.createBiquadFilter();
        flt.type = 'bandpass';
        flt.frequency.value = 1100;
        flt.Q.value = 0.8;
        var ng = this.ctx.createGain();
        ng.gain.setValueAtTime(0.01, now);
        ng.gain.linearRampToValueAtTime(0.26, now + 0.15);
        ng.gain.exponentialRampToValueAtTime(0.001, now + 1.15);
        src.connect(flt);
        flt.connect(ng);
        ng.connect(this.masterGain);
        src.start(now);
        src.stop(now + 1.18);
      }
    } catch (e) {}
  };

  SoundEngine.prototype.playNeigh = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx || this.ctx.state !== 'running') return;
    try {
      var now = this.ctx.currentTime;
      var osc = this.ctx.createOscillator();
      var lfo = this.ctx.createOscillator();
      var lfoG = this.ctx.createGain();
      var flt = this.ctx.createBiquadFilter();
      var gain = this.ctx.createGain();

      osc.type = 'sawtooth';
      osc.frequency.setValueAtTime(520, now);
      osc.frequency.exponentialRampToValueAtTime(760, now + 0.14);
      osc.frequency.exponentialRampToValueAtTime(340, now + 0.65);

      lfo.frequency.setValueAtTime(19, now);
      lfoG.gain.setValueAtTime(42, now);
      lfo.connect(lfoG);
      lfoG.connect(osc.frequency);

      flt.type = 'bandpass';
      flt.frequency.setValueAtTime(1150, now);
      flt.Q.value = 2.4;

      gain.gain.setValueAtTime(0.005, now);
      gain.gain.linearRampToValueAtTime(0.14, now + 0.08);
      gain.gain.exponentialRampToValueAtTime(0.001, now + 0.72);

      osc.connect(flt);
      flt.connect(gain);
      gain.connect(this.masterGain);
      osc.start(now);
      lfo.start(now);
      osc.stop(now + 0.74);
      lfo.stop(now + 0.74);
    } catch (e) {}
  };

  SoundEngine.prototype.playBreathing = function () {
    if (!this._isEnabled()) return;
    if (!this.ctx || this.ctx.state !== 'running' || !this.noiseBuffer) return;
    try {
      var now = this.ctx.currentTime;
      var src = this.ctx.createBufferSource();
      src.buffer = this.noiseBuffer;
      var flt = this.ctx.createBiquadFilter();
      flt.type = 'bandpass';
      flt.frequency.setValueAtTime(420, now);
      flt.Q.value = 1.6;
      var g = this.ctx.createGain();
      g.gain.setValueAtTime(0.005, now);
      g.gain.linearRampToValueAtTime(0.06, now + 0.06);
      g.gain.exponentialRampToValueAtTime(0.001, now + 0.24);
      src.connect(flt);
      flt.connect(g);
      g.connect(this.masterGain);
      src.start(now);
      src.stop(now + 0.25);
    } catch (e) {}
  };

  SoundEngine.prototype.playAlert = function () {
    if (!this._isEnabled()) return;
    this.unlock();
    if (!this.ctx) return;
    try {
      var now = this.ctx.currentTime;
      var osc = this.ctx.createOscillator();
      var g = this.ctx.createGain();
      osc.type = 'triangle';
      osc.frequency.setValueAtTime(660, now);
      osc.frequency.setValueAtTime(880, now + 0.09);
      g.gain.setValueAtTime(0.14, now);
      g.gain.exponentialRampToValueAtTime(0.001, now + 0.24);
      osc.connect(g);
      g.connect(this.masterGain);
      osc.start(now);
      osc.stop(now + 0.25);
    } catch (e) {}
  };

  SoundEngine.prototype.startMenuMusic = function () {
    var st = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
    if (st.soundEnabled === false || st.musicEnabled === false) return;
    if (this._musicTimer) return;
    this.unlock();
    var self = this;
    // Gentle Kyrgyz komuz-inspired pentatonic phrase (D minor / A dorian motif)
    var motif = [293.66, 329.63, 440.0, 392.0, 440.0, 523.25, 440.0, 329.63];
    var idx = 0;
    this._musicTimer = setInterval(function () {
      var curSt = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
      if (curSt.soundEnabled === false || curSt.musicEnabled === false) {
        self.stopMenuMusic();
        return;
      }
      if (!self.ctx || self.ctx.state !== 'running') return;
      try {
        var now = self.ctx.currentTime;
        var osc = self.ctx.createOscillator();
        var g = self.ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(motif[idx % motif.length], now);
        g.gain.setValueAtTime(0.002, now);
        g.gain.linearRampToValueAtTime(0.045, now + 0.025);
        g.gain.exponentialRampToValueAtTime(0.0008, now + 0.52);
        osc.connect(g);
        g.connect(self.masterGain);
        osc.start(now);
        osc.stop(now + 0.55);
        idx++;
      } catch (e) {}
    }, 620);
  };

  SoundEngine.prototype.stopMenuMusic = function () {
    if (this._musicTimer) {
      clearInterval(this._musicTimer);
      this._musicTimer = null;
    }
  };

  Kokboru.audioEngine = new SoundEngine();
})(window);
