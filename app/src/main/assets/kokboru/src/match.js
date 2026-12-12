(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function MatchManager(renderer, camera, onMatchFinish) {
    this.renderer = renderer;
    this.camera = camera;
    this.onMatchFinish = onMatchFinish || function () {};
    this.scene = null;
    this.stadium = null;
    this.riders = [];
    this.referee = null;
    this.crowd = null;
    this.player = null;
    this.ulak = null;
    this.dustPool = null;
    this.hoofPool = null;
    this.ai = new Kokboru.TeamAIController();
    this.controls = new Kokboru.ControlsController(this._handlePlayerAction.bind(this));

    this.running = false;
    this.paused = false;
    this.isPractice = false;
    this.phase = 'IDLE'; // 'COUNTDOWN' | 'PLAYING' | 'REPLAY' | 'GOAL' | 'FINISHED'
    this.phaseTimer = 0;

    this.scoreBlue = 0;
    this.scoreRed = 0;
    this.period = 1;
    this.maxPeriods = 3;
    this.periodDuration = 90;
    this.timeLeft = 90;
    this.playerGoals = 0;
    this.playerTackles = 0;
    this.lastScorerName = '';

    this.fpsAccum = 0;
    this.fpsFrames = 0;
    this.breathTimer = 0;
    this.refWarningCooldown = 0;

    this.replayFrames = [];
    this.replaySampleTimer = 0;
    this.replayCursor = 0;
    this.replayElapsed = 0;
  }

  MatchManager.prototype.start = function (opts) {
    var THREE = global.THREE;
    var save = Kokboru.saveManager.data;
    this.stop();

    this.isPractice = !!(opts && opts.practice);
    Kokboru.settingsManager.applyRendererSettings(this.renderer);
    this.scene = new THREE.Scene();
    this.stadium = Kokboru.buildStadiumScene(
      this.scene,
      save.selectedStadium || 'national',
      save.selectedWeather || 'clear'
    );
    Kokboru.settingsManager.applyEnvToScene(this.renderer, this.scene, this.stadium.cfg);
    var profile = Kokboru.settingsManager.getProfile();
    var qualityTier = profile.label === 'LOW' ? 'MOBILE' : 'HIGH';
    Kokboru.assetLibrary.setQualityTier(qualityTier);

    if (Kokboru.physics && Kokboru.physics.ready) {
      Kokboru.physics.createArenaWorld(this.stadium.bounds);
    }

    this.dustPool = new Kokboru.DustPool(this.scene, profile.maxDust || 48);
    this.hoofPool = profile.maxDust > 0 ? new Kokboru.HoofprintPool(this.scene, 48) : null;

    this.ulak = new Kokboru.UlakEntity(this.scene, qualityTier);
    this.riders = [];

    var eq = save.equipment || {};
    var playerKit = Kokboru.kitSystem ? Kokboru.kitSystem.getKitById(eq.selectedKitId) : null;
    var enemyKit = Kokboru.kitSystem ? Kokboru.kitSystem.getKitById(eq.enemyKitId) : null;
    var teamLoadouts = Array.isArray(eq.teamLoadouts) ? eq.teamLoadouts : [];

    var teamCount = this.isPractice ? 1 : (save.matchFormat === '1v1' ? 1 : (save.matchFormat === '3v3' ? 3 : 4));
    var blueNames = ['Вы (Капитан)', 'Баатыр', 'Тимур', 'Эрмек'];
    var redNames = ['Каныбек', 'Арстан', 'Данияр', 'Бекзат'];
    var roles = ['attacker', 'winger', 'winger', 'defender'];

    var playerHorseProf = Kokboru.getHorseById ? Kokboru.getHorseById(save.selectedHorseId || save.selectedHorse) : null;
    var playerHorseKey = playerHorseProf ? playerHorseProf.baseModel : (save.selectedHorse === 'horse_buckskin.glb' ? 'horseBuckskin' : 'horseBay');
    var playerHorseSkin = Kokboru.getHorseSkinById ? Kokboru.getHorseSkinById(save.selectedSkinId) : null;

    for (var i = 0; i < teamCount; i++) {
      var xOff = this.isPractice ? 0 : (i - (teamCount - 1) * 0.5) * 7.5;
      var slot = teamLoadouts[i] || null;
      var mateKit = playerKit;
      if (slot && Kokboru.kitSystem) {
        if (slot.kitId === 'custom_slot_' + i) {
          mateKit = {
            id: slot.kitId,
            category: 'custom',
            name: slot.slotName || blueNames[i],
            primary: slot.primaryColor || '#b91c1c',
            secondary: slot.secondaryColor || '#f8fafc',
            vest: slot.vestColor || '#7f1d1d',
            pants: slot.pantsColor || '#171c26',
            boots: slot.bootsColor || '#24140a',
            gloves: slot.glovesColor || '#18181b',
            hasJacket: true,
            hasArmor: slot.armorEnabled !== false,
            ornament: slot.ornamentEnabled !== false
          };
        } else if (slot.kitId) {
          mateKit = Kokboru.kitSystem.getKitById(slot.kitId);
        }
      }
      var blueRider = new Kokboru.HorsemanEntity({
        id: i,
        team: 'blue',
        isPlayer: i === 0,
        role: roles[i] || 'winger',
        name: (slot && slot.slotName) || blueNames[i],
        horseId: i === 0 ? (save.selectedHorseId || save.selectedHorse) : undefined,
        horseKey: i === 0 ? playerHorseKey : (i % 2 === 0 ? 'horseBay' : 'horseBuckskin'),
        horseSkin: i === 0 ? playerHorseSkin : null,
        kit: mateKit,
        headgear: i === 0 ? (eq.headgear || 'helmet_braid') : ((slot && slot.headgear) || eq.headgear || 'helmet'),
        riderNumber: i === 0 ? (eq.riderNumber || 7) : ((slot && slot.riderNumber) || (i + 8)),
        riderTag: i === 0 ? (eq.riderTag || 'КЫРГЫЗ') : ((slot && slot.riderTag) || blueNames[i]),
        forceQuality: qualityTier,
        enableLOD: qualityTier === 'HIGH',
        speedLvl: i === 0 ? save.upgrades.speed : 2,
        staminaLvl: i === 0 ? save.upgrades.stamina : 2,
        strengthLvl: i === 0 ? save.upgrades.strength : 2,
        x: xOff,
        z: -16 - (i === 3 ? 16 : 0),
        heading: 0,
        scene: this.scene
      });
      if (Kokboru.physics && Kokboru.physics.world) {
        blueRider.physicsBody = Kokboru.physics.registerHorseBody(blueRider.pos.x, blueRider.pos.z);
      }
      this.riders.push(blueRider);
      if (i === 0) this.player = blueRider;

      if (!this.isPractice) {
        var redRider = new Kokboru.HorsemanEntity({
          id: 10 + i,
          team: 'red',
          isPlayer: false,
          role: roles[i] || 'winger',
          name: redNames[i],
          horseKey: i % 2 === 0 ? 'horseBuckskin' : 'horseBay',
          kit: enemyKit,
          headgear: (enemyKit && enemyKit.category === 'historical') ? 'kalpak' : 'helmet',
          riderNumber: i + 10,
          riderTag: redNames[i],
          forceQuality: qualityTier,
          enableLOD: qualityTier === 'HIGH',
          speedLvl: 2,
          staminaLvl: 2,
          strengthLvl: 2,
          x: -xOff,
          z: 16 + (i === 3 ? 16 : 0),
          heading: Math.PI,
          scene: this.scene
        });
        if (Kokboru.physics && Kokboru.physics.world) {
          redRider.physicsBody = Kokboru.physics.registerHorseBody(redRider.pos.x, redRider.pos.z);
        }
        this.riders.push(redRider);
      }
    }

    this.referee = new Kokboru.RefereeEntity(this.scene, qualityTier);
    if (Kokboru.physics && Kokboru.physics.world && this.referee && this.referee.entity) {
      this.referee.entity.physicsBody = Kokboru.physics.registerHorseBody(this.referee.entity.pos.x, this.referee.entity.pos.z);
    }
    this.crowd = this.isPractice ? null : new Kokboru.SpectatorCrowd(this.scene, this.stadium.spectatorSpots, qualityTier);

    this.scoreBlue = 0;
    this.scoreRed = 0;
    this.period = 1;
    this.periodDuration = save.periodSeconds || 90;
    this.timeLeft = this.periodDuration;
    this.playerGoals = 0;
    this.playerTackles = 0;
    this.refWarningCooldown = 0;
    this.replayFrames = [];

    this._resetPositions();
    this.controls.applyHudLayout();
    this.controls.currentCamPos.set(this.player.pos.x, 4.2, this.player.pos.z - 9.5);
    this.controls.currentLookAt.set(this.player.pos.x, 1.5, this.player.pos.z + 4);

    // FPS + telemetry badge visibility respects setting
    var fpsEl = document.getElementById('hud-fps');
    if (fpsEl) fpsEl.classList.toggle('hidden', !save.settings.showFps && !save.settings.showTelemetry);
    this.lastPhysicsMs = 0;

    var replayPill = document.getElementById('replay-overlay');
    if (replayPill) replayPill.classList.add('hidden');

    this.paused = false;
    this.running = true;
    this.phase = this.isPractice ? 'PLAYING' : 'COUNTDOWN';
    this.phaseTimer = this.isPractice ? 0 : 2.4;
    if (this.isPractice) {
      this._hideBanner();
    } else {
      this._showBanner('ТАЙМ 1 • ПРИГОТОВЬТЕСЬ!', 'Атакуйте красный Тай-казан впереди');
    }
    this._updateScoreUI();
    this._updateHUD();
  };

  MatchManager.prototype.stop = function () {
    this.running = false;
    if (this.controls) this.controls.reset();
    if (Kokboru.physics) Kokboru.physics.disposeWorld();
    if (this.scene) {
      this.scene.traverse(function (obj) {
        if (obj.geometry && typeof obj.geometry.dispose === 'function') {
          obj.geometry.dispose();
        }
        if (obj.material) {
          var mats = Array.isArray(obj.material) ? obj.material : [obj.material];
          for (var i = 0; i < mats.length; i++) {
            if (mats[i] && typeof mats[i].dispose === 'function') mats[i].dispose();
          }
        }
      });
    }
    var replayPill = document.getElementById('replay-overlay');
    if (replayPill) replayPill.classList.add('hidden');
    this.riders = [];
    this.referee = null;
    this.crowd = null;
    this.player = null;
    this.ulak = null;
    this.dustPool = null;
    this.hoofPool = null;
    this.stadium = null;
    this.scene = null;
    this.replayFrames = [];
  };

  MatchManager.prototype.skipReplay = function () {
    if (this.phase === 'REPLAY') {
      var replayPill = document.getElementById('replay-overlay');
      if (replayPill) replayPill.classList.add('hidden');
      this.phase = 'GOAL';
      this.phaseTimer = 0.8;
    }
  };

  MatchManager.prototype.setPaused = function (flag) {
    this.paused = flag;
    if (flag && this.controls) this.controls.reset();
    var pauseModal = document.getElementById('pause-modal');
    if (pauseModal) pauseModal.classList.toggle('hidden', !flag);
  };

  MatchManager.prototype._resetPositions = function () {
    this.ulak.resetToCenter();
    var blueIdx = 0;
    var redIdx = 0;
    var teamCount = this.riders.length / 2;

    for (var i = 0; i < this.riders.length; i++) {
      var r = this.riders[i];
      r.speed = 0;
      r.stunTimer = 0;
      r.dashTimer = 0;
      r.hasUlak = false;
      r.stamina = r.maxStamina;

      if (r.team === 'blue') {
        var bx = (blueIdx - (teamCount - 1) * 0.5) * 7.5;
        r.pos.set(bx, 0, blueIdx === 3 ? -30 : -15);
        r.heading = 0;
        blueIdx++;
      } else {
        var rx = -(redIdx - (teamCount - 1) * 0.5) * 7.5;
        r.pos.set(rx, 0, redIdx === 3 ? 30 : 15);
        r.heading = Math.PI;
        redIdx++;
      }
      r.wrapper.position.copy(r.pos);
      r.wrapper.rotation.y = r.heading;
    }
  };

  MatchManager.prototype._showBanner = function (title, sub) {
    var box = document.getElementById('match-banner');
    var tEl = document.getElementById('banner-title');
    var sEl = document.getElementById('banner-sub');
    if (!box || !tEl || !sEl) return;
    tEl.textContent = title;
    sEl.textContent = sub || '';
    box.classList.remove('hidden');
  };

  MatchManager.prototype._hideBanner = function () {
    var box = document.getElementById('match-banner');
    if (box) box.classList.add('hidden');
  };

  MatchManager.prototype._handlePlayerAction = function (act) {
    if (!this.running || this.paused || this.phase !== 'PLAYING' || !this.player) return;
    var bounds = this.stadium.bounds;

    if (act === 'primary') {
      if (this.ulak.carrier === this.player) {
        this.lastScorerName = this.player.name;
        this.ulak.throwToward(0, bounds.kazanZ, this.player.heading, 16.8);
        Kokboru.audioEngine.playPickup();
      } else if (this.ulak.state === 'GROUND') {
        var dist = Math.hypot(this.player.pos.x - this.ulak.pos.x, this.player.pos.z - this.ulak.pos.z);
        if (dist < 5.4 && this.player.pickupCooldown <= 0) {
          this.ulak.setCarrier(this.player);
          this.lastScorerName = this.player.name;
          Kokboru.audioEngine.playPickup();
          Kokboru.settingsManager.vibrate(45);
        }
      }
    } else if (act === 'tackle') {
      if (this.player.triggerTackle()) {
        Kokboru.audioEngine.playClash();
        Kokboru.audioEngine.playNeigh();
        Kokboru.settingsManager.vibrate(35);
      }
    } else if (act === 'pass') {
      if (this.ulak.carrier === this.player) {
        var bestMate = null;
        var bestScore = -9999;
        for (var i = 0; i < this.riders.length; i++) {
          var m = this.riders[i];
          if (m !== this.player && m.team === 'blue') {
            var forwardScore = m.pos.z - this.player.pos.distanceTo(m.pos) * 0.4;
            if (forwardScore > bestScore) {
              bestScore = forwardScore;
              bestMate = m;
            }
          }
        }
        if (bestMate) {
          this.ulak.throwToward(bestMate.pos.x, bestMate.pos.z + 2.0, this.player.heading, 17.5);
          this.player.switchRiderClip('Passing ulak', 1.25, 0.55);
          Kokboru.audioEngine.playPickup();
        }
      }
    }
  };

  MatchManager.prototype._handleGoal = function (scoringTeam) {
    if (this.phase !== 'PLAYING') return;

    if (scoringTeam === 'blue') {
      this.scoreBlue++;
      if (this.player && this.lastScorerName === this.player.name) this.playerGoals++;
      this._showBanner(
        this.isPractice ? 'ПОПАДАНИЕ В ТАЙ-КАЗАН!' : 'ТАЙ-КАЗАН! ГОЛ КӨК БӨРҮ!',
        this.isPractice ? 'Отличный бросок! Улак возвращён в центр' : 'Отличный бросок! +1 очко синим'
      );
    } else {
      this.scoreRed++;
      this._showBanner('ГОЛ СОПЕРНИКОВ!', 'Кызыл Арстан поразили ваш Тай-казан');
    }

    this.ulak.setCarrier(null);
    this.ulak.state = 'GROUND';
    this.ulak.groundBeacon.visible = false;
    this.ulak.beam.visible = false;
    this.ulak.pos.set(0, 0.85, scoringTeam === 'blue' ? this.stadium.bounds.kazanZ : -this.stadium.bounds.kazanZ);
    this.ulak.wrapper.position.copy(this.ulak.pos);
    this.ulak.wrapper.rotation.set(0, 0, 0);

    Kokboru.audioEngine.playGoalFanfare();
    if (this.referee) this.referee.signalWhistle();
    if (this.crowd) this.crowd.triggerCheer(3.5);
    Kokboru.settingsManager.vibrate(140);
    this.controls.triggerShake(0.42, 0.35);
    this._updateScoreUI();

    if (!this.isPractice && this.replayFrames.length >= 16) {
      this.phase = 'REPLAY';
      this.replayCursor = 0;
      this.replayElapsed = 0;
      var replayPill = document.getElementById('replay-overlay');
      if (replayPill) replayPill.classList.remove('hidden');
    } else {
      this.phase = 'GOAL';
      this.phaseTimer = this.isPractice ? 1.8 : 2.6;
    }
  };

  MatchManager.prototype._recordReplayFrame = function () {
    var ridersSnap = [];
    for (var i = 0; i < this.riders.length; i++) {
      var r = this.riders[i];
      ridersSnap.push({ x: r.pos.x, z: r.pos.z, h: r.heading, s: r.speed });
    }
    this.replayFrames.push({
      riders: ridersSnap,
      ux: this.ulak.pos.x,
      uy: this.ulak.pos.y,
      uz: this.ulak.pos.z,
      urx: this.ulak.wrapper.rotation.x,
      ury: this.ulak.wrapper.rotation.y
    });
    if (this.replayFrames.length > 72) this.replayFrames.shift();
  };

  MatchManager.prototype._resolveCollisions = function () {
    for (var i = 0; i < this.riders.length; i++) {
      for (var j = i + 1; j < this.riders.length; j++) {
        var a = this.riders[i];
        var b = this.riders[j];
        var dx = b.pos.x - a.pos.x;
        var dz = b.pos.z - a.pos.z;
        var dist = Math.sqrt(dx * dx + dz * dz);
        var minDist = 1.95;

        if (dist < minDist && dist > 0.001) {
          var nx = dx / dist;
          var nz = dz / dist;
          var overlap = (minDist - dist) * 0.5;
          a.pos.x -= nx * overlap;
          a.pos.z -= nz * overlap;
          b.pos.x += nx * overlap;
          b.pos.z += nz * overlap;

          if (a.team !== b.team) {
            var aAttack = a.dashTimer > 0 || a.speed > b.speed + 4.5;
            var bAttack = b.dashTimer > 0 || b.speed > a.speed + 4.5;

            if (aAttack && this.ulak.carrier === b && Math.random() < 0.85 * a.strength) {
              this.ulak.knockLoose(nx, nz);
              b.stunTimer = 0.85;
              if (a.isPlayer) this.playerTackles++;
              Kokboru.audioEngine.playClash();
              Kokboru.settingsManager.vibrate(85);
              this.controls.triggerShake(0.35, 0.25);
            } else if (bAttack && this.ulak.carrier === a && Math.random() < 0.85 * b.strength) {
              this.ulak.knockLoose(-nx, -nz);
              a.stunTimer = 0.85;
              Kokboru.audioEngine.playClash();
              Kokboru.settingsManager.vibrate(85);
              this.controls.triggerShake(0.35, 0.25);
            } else if (this.refWarningCooldown <= 0 && !this.isPractice) {
              // Active Referee foul check: high-speed ramming far away from Ulak!
              var ulakNear = Math.hypot(a.pos.x - this.ulak.pos.x, a.pos.z - this.ulak.pos.z) < 7.5;
              if (!ulakNear && ((a.dashTimer > 0 && a.speed > 13.5) || (b.dashTimer > 0 && b.speed > 13.5))) {
                var offender = a.dashTimer > 0 ? a : b;
                offender.speed *= 0.45;
                this.refWarningCooldown = 5.5;
                if (this.referee) this.referee.signalWhistle();
                Kokboru.audioEngine.playWhistle();
                Kokboru.audioEngine.playAlert();
                this._showBanner('КАЛЫС (СУДЬЯ): ЗАМЕЧАНИЕ!', offender.name + ' — толчок вдали от улака');
                var self = this;
                setTimeout(function () { if (self.phase === 'PLAYING') self._hideBanner(); }, 2100);
              }
            }
          }
        }
      }
    }
  };

  MatchManager.prototype._updateHUD = function () {
    if (!this.player || !this.stadium) return;
    var bounds = this.stadium.bounds;

    var stamFill = document.getElementById('hud-stamina-fill');
    if (stamFill) {
      stamFill.style.width = Math.round((this.player.stamina / this.player.maxStamina) * 100) + '%';
    }

    var spdEl = document.getElementById('hud-speed');
    if (spdEl) spdEl.textContent = Math.round(this.player.speed * 3.6) + ' км/ч';
    var gaitEl = document.getElementById('hud-gait');
    if (gaitEl) {
      var gaitNames = { Idle: 'Стоит', Walk: 'Шаг', Trot: 'Рысь', Gallop: 'Галоп', 'Fast Gallop': 'Карьер', Turn: 'Поворот', Stop: 'Тормоз', Graze: 'Отдых' };
      gaitEl.textContent = gaitNames[this.player.activeClipName] || 'В движении';
    }

    var btnPrim = document.getElementById('btn-act-primary');
    var btnPrimLabel = document.getElementById('btn-act-primary-label');
    var hintEl = document.getElementById('hud-hint');
    if (btnPrim) {
      if (this.ulak.carrier === this.player) {
        var dGoal = Math.hypot(this.player.pos.x, this.player.pos.z - bounds.kazanZ);
        if (dGoal < 10.5) {
          if (btnPrimLabel) btnPrimLabel.textContent = 'В КАЗАН';
          btnPrim.classList.add('glow-gold');
          if (hintEl) hintEl.textContent = 'Тай-казан в ' + Math.round(dGoal) + ' м — бросайте или въезжайте!';
        } else {
          if (btnPrimLabel) btnPrimLabel.textContent = 'БРОСИТЬ';
          btnPrim.classList.remove('glow-gold');
          if (hintEl) hintEl.textContent = 'Улак у вас • до Тай-казана ' + Math.round(dGoal) + ' м';
        }
      } else {
        var dUlak = Math.hypot(this.player.pos.x - this.ulak.pos.x, this.player.pos.z - this.ulak.pos.z);
        if (this.ulak.state === 'GROUND' && dUlak < 5.4) {
          if (btnPrimLabel) btnPrimLabel.textContent = 'ПОДНЯТЬ';
          btnPrim.classList.add('glow-gold');
          if (hintEl) hintEl.textContent = 'Улак рядом (' + dUlak.toFixed(1) + ' м) — нажмите ПОДНЯТЬ';
        } else {
          if (btnPrimLabel) btnPrimLabel.textContent = 'ПОДНЯТЬ';
          btnPrim.classList.remove('glow-gold');
          if (hintEl) {
            hintEl.textContent = this.ulak.carrier
              ? ('Улак: ' + this.ulak.carrier.name)
              : ('Улак на земле • ' + Math.round(dUlak) + ' м');
          }
        }
      }
    }

    var mm = document.getElementById('minimap-canvas');
    this.controls.renderMinimap(mm, this.riders, this.ulak, bounds);
  };

  MatchManager.prototype._updateScoreUI = function () {
    var bEl = document.getElementById('score-blue');
    var rEl = document.getElementById('score-red');
    var pEl = document.getElementById('match-period');
    var tEl = document.getElementById('match-timer');
    if (bEl) bEl.textContent = String(this.scoreBlue);
    if (rEl) rEl.textContent = String(this.scoreRed);
    if (pEl) pEl.textContent = this.isPractice ? 'ТРЕН.' : (this.period > this.maxPeriods ? 'ОТ' : (this.period + '/' + this.maxPeriods));
    if (tEl) {
      if (this.isPractice) {
        tEl.textContent = '∞';
      } else {
        var secs = Math.max(0, Math.ceil(this.timeLeft));
        var mins = Math.floor(secs / 60);
        var rem = secs % 60;
        tEl.textContent = mins + ':' + (rem < 10 ? '0' : '') + rem;
      }
    }
  };

  MatchManager.prototype.update = function (rawDt) {
    if (!this.running || !this.scene) return;
    var dt = Math.min(0.05, Math.max(0.001, rawDt));
    if (this.refWarningCooldown > 0) this.refWarningCooldown = Math.max(0, this.refWarningCooldown - dt);

    this.fpsAccum += rawDt;
    this.fpsFrames++;
    if (this.fpsAccum >= 0.7) {
      var curFps = Math.round(this.fpsFrames / this.fpsAccum);
      var fpsEl = document.getElementById('hud-fps');
      if (fpsEl) {
        var stSet = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
        if (stSet.showTelemetry) {
          var frameMs = (1000 / Math.max(1, curFps)).toFixed(1);
          var physMs = (this.lastPhysicsMs || 0).toFixed(1);
          var heapStr = '';
          if (global.performance && global.performance.memory && global.performance.memory.usedJSHeapSize) {
            heapStr = ' · ' + Math.round(global.performance.memory.usedJSHeapSize / (1024 * 1024)) + 'МБ';
          }
          fpsEl.textContent = curFps + ' FPS · ' + frameMs + 'мс · Физ ' + physMs + 'мс' + heapStr;
        } else {
          fpsEl.textContent = curFps + ' FPS';
        }
      }
      if (Kokboru.settingsManager) Kokboru.settingsManager.reportFpsSample(curFps, this.renderer);
      this.fpsAccum = 0;
      this.fpsFrames = 0;
    }

    if (this.paused) {
      this.renderer.render(this.scene, this.camera);
      return;
    }

    var bounds = this.stadium.bounds;

    if (this.phase === 'COUNTDOWN') {
      this.phaseTimer -= dt;
      for (var c = 0; c < this.riders.length; c++) {
        this.riders[c].applyControls(dt, { throttle: 0, steerX: 0, sprint: false }, bounds, null);
      }
      if (this.referee) this.referee.update(dt, this.ulak, this.riders, bounds, null);
      if (this.crowd) this.crowd.update(dt);
      this.controls.updateCamera(dt, this.camera, this.player);
      if (this.phaseTimer <= 0) {
        this.phase = 'PLAYING';
        this._hideBanner();
        Kokboru.audioEngine.playWhistle();
        if (this.referee) this.referee.signalWhistle();
        if (this.crowd) this.crowd.triggerCheer(1.6);
      }
    } else if (this.phase === 'REPLAY') {
      var slowDt = dt * 0.58;
      this.replayElapsed += dt;
      this.replayCursor += slowDt * 20;
      var fIdx = Math.min(this.replayFrames.length - 1, Math.floor(this.replayCursor));
      var fr = this.replayFrames[fIdx];
      if (fr) {
        for (var ri = 0; ri < this.riders.length && ri < fr.riders.length; ri++) {
          var rObj = this.riders[ri];
          var rs = fr.riders[ri];
          rObj.pos.set(rs.x, 0, rs.z);
          rObj.heading = rs.h;
          rObj.speed = rs.s;
          rObj.wrapper.position.copy(rObj.pos);
          rObj.wrapper.rotation.y = rs.h;
          rObj.mixer.update(slowDt);
          if (rObj.riderMixer) rObj.riderMixer.update(slowDt);
        }
        this.ulak.pos.set(fr.ux, fr.uy, fr.uz);
        this.ulak.wrapper.position.copy(this.ulak.pos);
        this.ulak.wrapper.rotation.set(fr.urx, fr.ury, 0);
        this.controls.updateReplayCamera(dt, this.camera, fr.ux, fr.uz, this.replayElapsed);
      }
      if (this.crowd) this.crowd.update(dt);
      if (this.replayCursor >= this.replayFrames.length - 1 || this.replayElapsed > 3.8) {
        this.skipReplay();
      }
    } else if (this.phase === 'GOAL') {
      this.phaseTimer -= dt;
      for (var g = 0; g < this.riders.length; g++) {
        this.riders[g].applyControls(dt, { throttle: 0.25, steerX: 0, sprint: false }, bounds, this.dustPool, this.hoofPool);
      }
      if (this.referee) this.referee.update(dt, this.ulak, this.riders, bounds, this.dustPool);
      if (this.crowd) this.crowd.update(dt);
      this.dustPool.update(dt);
      if (this.hoofPool) this.hoofPool.update(dt);
      this.controls.updateCamera(dt, this.camera, this.player);
      if (this.phaseTimer <= 0) {
        this._resetPositions();
        if (this.isPractice) {
          this.phase = 'PLAYING';
          this._hideBanner();
        } else {
          this.phase = 'COUNTDOWN';
          this.phaseTimer = 1.6;
          this._showBanner('ЦЕНТРАЛЬНЫЙ РОЗЫГРЫШ', 'Мчитесь к улаку!');
        }
      }
    } else if (this.phase === 'PLAYING') {
      if (!this.isPractice) {
        this.timeLeft -= dt;
        this._updateScoreUI();
      }

      var pInput = this.controls.getPlayerInput(this.player, this.camera);
      this.player.applyControls(dt, pInput, bounds, this.dustPool, this.hoofPool);

      if (this.player.speed > 13.8 && Kokboru.audioEngine) {
        this.breathTimer += dt;
        if (this.breathTimer >= 1.35) {
          this.breathTimer = 0;
          Kokboru.audioEngine.playBreathing();
        }
      }

      for (var i = 0; i < this.riders.length; i++) {
        var r = this.riders[i];
        if (r.isPlayer) continue;
        var aiInput = this.ai.computeInput(r, this.riders, this.ulak, bounds);
        r.applyControls(dt, aiInput, bounds, this.dustPool, this.hoofPool);

        if (aiInput.wantTackle) r.triggerTackle();
        if (aiInput.wantThrow && this.ulak.carrier === r) {
          var targetKazanZ = r.team === 'blue' ? bounds.kazanZ : -bounds.kazanZ;
          this.lastScorerName = r.name;
          this.ulak.throwToward(0, targetKazanZ, r.heading, 15.5);
        } else if (aiInput.passTarget && this.ulak.carrier === r) {
          this.ulak.throwToward(aiInput.passTarget.pos.x, aiInput.passTarget.pos.z, r.heading, 16.0);
          r.switchRiderClip('Passing ulak', 1.25, 0.55);
        }
      }

      this._resolveCollisions();
      if (this.referee) this.referee.update(dt, this.ulak, this.riders, bounds, this.dustPool);
      if (this.crowd) this.crowd.update(dt);

      // Fair balanced Ulak pickup (button for 5.4m reach; tight 1.45m hoof-line ride-over when not sprinting blindly)
      if (this.ulak.state === 'GROUND') {
        for (var u = 0; u < this.riders.length; u++) {
          var candidate = this.riders[u];
          if (candidate.pickupCooldown <= 0 && candidate.stunTimer <= 0) {
            var dU = Math.hypot(candidate.pos.x - this.ulak.pos.x, candidate.pos.z - this.ulak.pos.z);
            var threshold = candidate.isPlayer ? (candidate.speed < 13.0 ? 1.45 : 0.95) : 1.75;
            if (dU < threshold) {
              this.ulak.setCarrier(candidate);
              this.lastScorerName = candidate.name;
              if (candidate.isPlayer) {
                Kokboru.audioEngine.playPickup();
                Kokboru.settingsManager.vibrate(45);
              }
              break;
            }
          }
        }
      } else if (this.ulak.state === 'CARRIED' && this.ulak.carrier) {
        var car = this.ulak.carrier;
        var goalZ = car.team === 'blue' ? bounds.kazanZ : -bounds.kazanZ;
        if (Math.hypot(car.pos.x, car.pos.z - goalZ) <= bounds.kazanR + 0.5) {
          this.lastScorerName = car.name;
          this._handleGoal(car.team);
        }
      }

      var physStart = performance.now();
      if (Kokboru.physics && Kokboru.physics.world) {
        Kokboru.physics.step(dt);
      }
      this.lastPhysicsMs = performance.now() - physStart;

      var self = this;
      this.ulak.update(dt, bounds, function (teamScored) {
        self._handleGoal(teamScored);
      });

      this.dustPool.update(dt);
      if (this.hoofPool) this.hoofPool.update(dt);

      if (!this.isPractice && this.phase === 'PLAYING') {
        this.replaySampleTimer += dt;
        if (this.replaySampleTimer >= 0.05) {
          this.replaySampleTimer = 0;
          this._recordReplayFrame();
        }
      }

      this.controls.updateCamera(dt, this.camera, this.player);
      this._updateHUD();

      if (!this.isPractice && this.timeLeft <= 0) {
        Kokboru.audioEngine.playWhistle();
        if (this.period < this.maxPeriods) {
          this.period++;
          this.timeLeft = this.periodDuration;
          this._resetPositions();
          this.phase = 'COUNTDOWN';
          this.phaseTimer = 2.4;
          this._showBanner('ТАЙМ ' + this.period, 'Смена сторон, вперёд!');
          this._updateScoreUI();
        } else if (this.scoreBlue === this.scoreRed) {
          this.period = 4;
          this.timeLeft = 45;
          this._resetPositions();
          this.phase = 'COUNTDOWN';
          this.phaseTimer = 2.4;
          this._showBanner('ОВЕРТАЙМ! ЗОЛОТОЙ ГОЛ', 'Кто первым забьёт в Тай-казан — побеждает!');
          this._updateScoreUI();
        } else {
          this._finishMatch();
        }
      }
    }

    this.renderer.render(this.scene, this.camera);
  };

  MatchManager.prototype._finishMatch = function () {
    this.phase = 'FINISHED';
    this.running = false;
    var won = this.scoreBlue > this.scoreRed;
    var reward = (won ? 500 : 200) + this.scoreBlue * 90 + this.playerTackles * 30;

    var save = Kokboru.saveManager.data;
    save.coins += reward;
    save.matchesPlayed++;
    if (won) save.matchesWon++;
    save.goalsScored += this.scoreBlue;
    Kokboru.saveManager.save();

    this.onMatchFinish({
      won: won,
      scoreBlue: this.scoreBlue,
      scoreRed: this.scoreRed,
      reward: reward,
      tackles: this.playerTackles
    });
  };

  Kokboru.MatchManager = MatchManager;
})(window);
