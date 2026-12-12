(function (global) {
  var THREE = global.THREE;
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function setLoading(pct, text, isErr) {
    var txt = document.getElementById('loading-text');
    var bar = document.getElementById('loading-bar-fill');
    var retry = document.getElementById('btn-retry-boot');
    if (txt) {
      txt.textContent = text;
      if (isErr) txt.style.color = '#fca5a5';
    }
    if (bar && typeof pct === 'number') {
      bar.style.width = Math.max(0, Math.min(100, pct)) + '%';
    }
    if (isErr && retry) {
      retry.classList.remove('hidden');
    }
  }

  function KokboruGameApp() {
    if (!THREE) {
      setLoading(0, 'Ошибка: Three.js не загружен', true);
      return;
    }

    var retryBtn = document.getElementById('btn-retry-boot');
    if (retryBtn) {
      retryBtn.addEventListener('click', function () {
        global.location.reload();
      });
    }

    var bootDone = false;
    var bootWatchdog = setTimeout(function () {
      if (!bootDone && retryBtn) {
        retryBtn.classList.remove('hidden');
      }
    }, 14000);

    this.canvas = document.getElementById('game-canvas');
    try {
      this.renderer = new THREE.WebGLRenderer({
        canvas: this.canvas,
        antialias: true,
        powerPreference: 'high-performance'
      });
    } catch (e) {
      this.renderer = new THREE.WebGLRenderer({
        canvas: this.canvas,
        antialias: false
      });
    }

    this.renderer.outputEncoding = THREE.sRGBEncoding;
    this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
    this.renderer.toneMappingExposure = 1.15;
    Kokboru.settingsManager.applyRendererSettings(this.renderer);

    this.camera = new THREE.PerspectiveCamera(
      48,
      Math.max(1, global.innerWidth) / Math.max(1, global.innerHeight),
      0.2,
      550
    );

    this.mode = 'MENU'; // 'MENU' | 'MATCH'
    this.currentPanel = 'home'; // 'home' | 'equipment' | 'arenas' | 'stable' | 'guide' | 'settings'
    this.eqCamBack = false;
    this.lastStartOpts = {};

    this.menuScene = null;
    this.menuHorse = null;
    this.menuOrbit = null;
    this.menuBackdropGroup = null;
    this.menuBackdropKey = null;
    this.menuAnimTimer = 0;
    this.menuAnimState = 'Idle';

    var self = this;
    this.matchManager = new Kokboru.MatchManager(this.renderer, this.camera, function (result) {
      self._onMatchFinished(result);
    });
    this.menuUI = new Kokboru.MenuUIHelper(this);

    this._onResize();
    global.addEventListener('resize', function () { self._onResize(); });

    // Start menu komuz music safely after first user gesture
    var unlockAudioOnce = function () {
      if (Kokboru.audioEngine) {
        Kokboru.audioEngine.unlock();
        if (self.mode === 'MENU') {
          Kokboru.audioEngine.startMenuMusic();
        }
      }
      global.removeEventListener('pointerdown', unlockAudioOnce);
      global.removeEventListener('touchstart', unlockAudioOnce);
    };
    global.addEventListener('pointerdown', unlockAudioOnce, { passive: true });
    global.addEventListener('touchstart', unlockAudioOnce, { passive: true });

    this._bindMenuUI();
    this.lastTime = performance.now();

    var physPromise = Kokboru.physics ? Kokboru.physics.init() : Promise.resolve(null);
    var assetsPromise = Kokboru.assetLibrary.preloadAll(function (pct, label) {
      setLoading(pct, label);
    });

    Promise.all([assetsPromise, physPromise]).then(function () {
      bootDone = true;
      clearTimeout(bootWatchdog);
      var overlay = document.getElementById('loading-overlay');
      if (overlay) overlay.classList.add('hidden');
      self.openMenuMode();
      requestAnimationFrame(function (t) { self._loop(t); });
    }, function (err) {
      clearTimeout(bootWatchdog);
      setLoading(0, 'Ошибка загрузки 3D моделей: ' + (err && err.message ? err.message : String(err)), true);
    });
  }

  KokboruGameApp.prototype._buildMenuShowcase = function () {
    this.menuScene = new THREE.Scene();
    var save = Kokboru.saveManager.data;
    var stId = save.selectedStadium || 'national';
    var wId = save.selectedWeather || 'clear';
    var info = Kokboru.buildShowcaseBackdrop(this.menuScene, this.renderer, stId, {
      includeKazan: false,
      includeCalRing: false,
      weatherId: wId
    });
    this.menuBackdropGroup = info.root;
    this.menuBackdropKey = info.cfg.id + '|' + wId;

    this.menuOrbit = new THREE.OrbitControls(this.camera, this.canvas);
    this.menuOrbit.enableDamping = true;
    this.menuOrbit.enablePan = false;
    this.menuOrbit.minDistance = 2.4;
    this.menuOrbit.maxDistance = 6.5;
    this.menuOrbit.maxPolarAngle = Math.PI * 0.48;
    this.menuOrbit.autoRotate = true;
    this.menuOrbit.autoRotateSpeed = 0.65;

    this._spawnMenuHorse();
    this._positionMenuCamera();
  };

  KokboruGameApp.prototype._positionMenuCamera = function () {
    if (!this.menuOrbit) return;
    if (this.currentPanel === 'equipment') {
      this.menuOrbit.autoRotate = false;
      if (this.eqCamBack) {
        this.camera.position.set(-1.95, 1.88, -2.55);
        this.menuOrbit.target.set(-0.65, 1.26, 0.48);
      } else {
        this.camera.position.set(2.45, 1.72, 2.65);
        this.menuOrbit.target.set(-0.68, 1.16, 0.58);
      }
    } else if (this.currentPanel === 'stable' || this.currentPanel === 'shop') {
      this.menuOrbit.autoRotate = true;
      this.camera.position.set(2.9, 1.75, 3.2);
      this.menuOrbit.target.set(-0.55, 1.05, 0.25);
    } else {
      this.menuOrbit.autoRotate = true;
      this.camera.position.set(3.2, 1.85, 3.5);
      this.menuOrbit.target.set(-0.75, 1.05, 0);
    }
    this.menuOrbit.update();
  };

  KokboruGameApp.prototype._spawnMenuHorse = function (overrideHorseKey, overrideSkin) {
    if (!this.menuScene) return;
    if (this.menuHorse) {
      this.menuScene.remove(this.menuHorse.wrapper);
      this.menuHorse = null;
    }

    var save = Kokboru.saveManager.data;
    var eq = save.equipment || {};
    var horseProf = Kokboru.getHorseById ? Kokboru.getHorseById(save.selectedHorseId || save.selectedHorse) : null;
    var horseKey = overrideHorseKey || (horseProf ? horseProf.baseModel : (save.selectedHorse === 'horse_buckskin.glb' ? 'horseBuckskin' : 'horseBay'));
    var skinObj = overrideSkin || (Kokboru.getHorseSkinById ? Kokboru.getHorseSkinById(save.selectedSkinId) : null);
    var activeKit = Kokboru.kitSystem ? Kokboru.kitSystem.getKitById(eq.selectedKitId) : null;

    this.menuHorse = new Kokboru.HorsemanEntity({
      id: 99,
      team: 'blue',
      isPlayer: false,
      horseId: horseProf ? horseProf.id : undefined,
      horseKey: horseKey,
      horseSkin: skinObj,
      kit: activeKit,
      headgear: eq.headgear || 'helmet_braid',
      riderNumber: eq.riderNumber || 7,
      riderTag: eq.riderTag || 'КЫРГЫЗ',
      x: 0,
      z: 0,
      heading: 0.35,
      scene: this.menuScene
    });
    this.menuHorse.groundRing.visible = false;
    this.menuHorse.headMarker.visible = false;
    this.menuHorse._switchClip('Idle', 1.0);
    this.menuAnimTimer = 0;
    this.menuAnimState = 'Idle';
  };

  KokboruGameApp.prototype._previewHorseAndSkin = function (horseKey, skinId) {
    var save = Kokboru.saveManager.data;
    var horseProf = Kokboru.getHorseById ? Kokboru.getHorseById(save.selectedHorseId || save.selectedHorse) : null;
    var hk = horseKey || (horseProf ? horseProf.baseModel : 'horseBay');
    var skin = Kokboru.getHorseSkinById ? Kokboru.getHorseSkinById(skinId || save.selectedSkinId) : null;
    this._spawnMenuHorse(hk, skin);
  };

  KokboruGameApp.prototype._previewCatalogItem = function (itemId, category) {
    if (category === 'horse' && Kokboru.getHorseById) {
      var h = Kokboru.getHorseById(itemId);
      this._previewHorseAndSkin(h.baseModel, h.defaultSkinId);
    } else if (category === 'horse_skin') {
      this._previewHorseAndSkin(null, itemId);
    } else if (category === 'kit' && Kokboru.kitSystem && this.menuHorse) {
      var kit = Kokboru.kitSystem.getKitById(itemId);
      var eq = Kokboru.saveManager.data.equipment || {};
      this.menuHorse.applyKit(kit, eq.riderNumber || 7, eq.riderTag || 'КЫРГЫЗ', eq.headgear || 'helmet_braid');
    }
  };

  KokboruGameApp.prototype._applyShowcaseKit = function (slotIdx) {
    if (!this.menuHorse || !Kokboru.kitSystem) return;
    var eq = Kokboru.saveManager.data.equipment || {};
    var idx = typeof slotIdx === 'number' ? slotIdx : 0;
    var slot = Array.isArray(eq.teamLoadouts) ? eq.teamLoadouts[idx] : null;
    var kitId = (slot && slot.kitId) || eq.selectedKitId;
    var kit;
    if (slot && kitId === 'custom_slot_' + idx) {
      kit = {
        id: kitId,
        category: 'custom',
        name: slot.slotName || 'Свой дизайн',
        primary: slot.primaryColor || '#1d4ed8',
        secondary: slot.secondaryColor || '#facc15',
        vest: slot.vestColor || '#111827',
        pants: slot.pantsColor || '#1e293b',
        boots: slot.bootsColor || '#2b180c',
        gloves: slot.glovesColor || '#111827',
        hasJacket: true,
        hasArmor: slot.armorEnabled !== false,
        ornament: slot.ornamentEnabled !== false
      };
    } else {
      kit = Kokboru.kitSystem.getKitById(kitId);
    }
    var rNum = (slot && slot.riderNumber) || eq.riderNumber || 7;
    var rTag = (slot && slot.riderTag) || eq.riderTag || 'КЫРГЫЗ';
    var hg = (slot && slot.headgear) || eq.headgear || 'helmet_braid';
    this.menuHorse.applyKit(kit, rNum, rTag, hg);
  };

  KokboruGameApp.prototype._syncMenuMapLook = function (st, weatherId) {
    if (!this.menuScene || !st) return;
    var wId = weatherId || 'clear';
    var nextKey = st.id + '|' + wId;
    if (this.menuBackdropKey === nextKey && this.menuBackdropGroup) return;
    if (this.menuBackdropGroup) {
      this.menuScene.remove(this.menuBackdropGroup);
      this.menuBackdropGroup = null;
    }
    var info = Kokboru.buildShowcaseBackdrop(this.menuScene, this.renderer, st.id, {
      includeKazan: false,
      includeCalRing: false,
      weatherId: wId
    });
    this.menuBackdropGroup = info.root;
    this.menuBackdropKey = nextKey;
  };

  KokboruGameApp.prototype._refreshMenuData = function () {
    var self = this;
    var save = Kokboru.saveManager.data;
    document.getElementById('menu-coins').textContent = String(save.coins);
    var tulparEl = document.getElementById('menu-tulpars');
    if (tulparEl) tulparEl.textContent = String(save.tulpars || 0);
    var badgeEl = document.getElementById('menu-player-badge');
    if (badgeEl) {
      var authUser = Kokboru.onlineClient && Kokboru.onlineClient.authUser;
      badgeEl.textContent = (authUser && authUser.displayName) || save.playerName || 'Чабандес';
    }
    document.getElementById('menu-wins').textContent = save.matchesWon + ' побед • ' + save.goalsScored + ' голов';

    var st = Kokboru.STADIUMS[save.selectedStadium] || Kokboru.STADIUMS.national;
    var wPreset = (Kokboru.WEATHER_PRESETS && Kokboru.WEATHER_PRESETS[save.selectedWeather || 'clear']) || { label: 'Ясно' };
    document.getElementById('home-arena-label').textContent = st.badge + ' • ' + wPreset.label + ' (' + save.matchFormat + ')';

    var hProf = Kokboru.getHorseById ? Kokboru.getHorseById(save.selectedHorseId || save.selectedHorse) : null;
    var horseLabel = hProf ? hProf.name : (save.selectedHorse === 'horse_buckskin.glb' ? 'Тулпар Буланый' : 'Аргымак Гнедой');
    var eq = save.equipment || {};
    var kitName = Kokboru.kitSystem ? Kokboru.kitSystem.getKitById(eq.selectedKitId).name : '';
    document.getElementById('home-horse-label').textContent = kitName ? (horseLabel + ' • ' + kitName) : horseLabel;

    this._syncMenuMapLook(st, save.selectedWeather);

    var keys = Object.keys(Kokboru.STADIUMS);
    var strip = document.getElementById('home-map-strip');
    if (strip) {
      var stripHtml = '';
      for (var q = 0; q < keys.length; q++) {
        var qs = Kokboru.STADIUMS[keys[q]];
        var qAct = qs.id === save.selectedStadium ? ' active' : '';
        stripHtml += '<button class="map-quick-chip' + qAct + '" data-quick-map="' + qs.id + '">' + qs.badge + '</button>';
      }
      strip.innerHTML = stripHtml;
      var qBtns = strip.querySelectorAll('.map-quick-chip');
      for (var qb = 0; qb < qBtns.length; qb++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            Kokboru.audioEngine.playClick();
            save.selectedStadium = btn.getAttribute('data-quick-map');
            Kokboru.saveManager.save();
            self._refreshMenuData();
          });
        })(qBtns[qb]);
      }
    }
    this._renderPauseMapStrip();

    // Stadium cards
    var arenaGrid = document.getElementById('arena-list');
    if (arenaGrid) {
      var arenaHtml = '';
      for (var i = 0; i < keys.length; i++) {
        var s = Kokboru.STADIUMS[keys[i]];
        var sel = s.id === save.selectedStadium ? ' selected' : '';
        arenaHtml +=
          '<button class="choice-card' + sel + '" data-stadium="' + s.id + '">' +
          '<div class="choice-title">' + s.name + '</div>' +
          '<div class="choice-sub">' + s.subtitle + '</div>' +
          '</button>';
      }
      arenaGrid.innerHTML = arenaHtml;
      var aBtns = arenaGrid.querySelectorAll('.choice-card');
      for (var j = 0; j < aBtns.length; j++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            Kokboru.audioEngine.playClick();
            save.selectedStadium = btn.getAttribute('data-stadium');
            Kokboru.saveManager.save();
            self._refreshMenuData();
          });
        })(aBtns[j]);
      }
    }

    // Weather, Difficulty, Format, Period pills
    var wBtns = document.querySelectorAll('[data-weather]');
    for (var w = 0; w < wBtns.length; w++) {
      wBtns[w].classList.toggle('active', wBtns[w].getAttribute('data-weather') === (save.selectedWeather || 'clear'));
    }
    var diffBtns = document.querySelectorAll('[data-diff]');
    for (var df = 0; df < diffBtns.length; df++) {
      diffBtns[df].classList.toggle('active', diffBtns[df].getAttribute('data-diff') === (save.aiDifficulty || 'medium'));
    }
    var fmtBtns = document.querySelectorAll('[data-format]');
    for (var f = 0; f < fmtBtns.length; f++) {
      fmtBtns[f].classList.toggle('active', fmtBtns[f].getAttribute('data-format') === save.matchFormat);
    }
    var durBtns = document.querySelectorAll('[data-period]');
    for (var d = 0; d < durBtns.length; d++) {
      durBtns[d].classList.toggle('active', Number(durBtns[d].getAttribute('data-period')) === save.periodSeconds);
    }

    var stats = ['speed', 'stamina', 'strength'];
    for (var u = 0; u < stats.length; u++) {
      var sk = stats[u];
      var lvl = save.upgrades[sk] || 1;
      var cost = Kokboru.saveManager.getUpgradeCost(sk);
      var lvlEl = document.getElementById('lvl-' + sk);
      if (lvlEl) lvlEl.textContent = lvl + '/5';
      var barEl = document.getElementById('stat-bar-' + sk);
      if (barEl) barEl.style.width = Math.min(100, Math.round((lvl / 5) * 100)) + '%';
      var upBtn = document.getElementById('up-' + sk);
      if (upBtn) {
        if (cost === null) {
          upBtn.textContent = 'МАКС';
          upBtn.disabled = true;
        } else {
          upBtn.textContent = '+ УР (' + cost + ')';
          upBtn.disabled = save.coins < cost;
        }
      }
    }

    // Settings controls
    var gfxBtns = document.querySelectorAll('[data-gfx]');
    for (var g = 0; g < gfxBtns.length; g++) {
      gfxBtns[g].classList.toggle('active', gfxBtns[g].getAttribute('data-gfx') === save.settings.graphics);
    }
    var presetBtns = document.querySelectorAll('[data-hud-preset]');
    for (var pr = 0; pr < presetBtns.length; pr++) {
      presetBtns[pr].classList.toggle('active', presetBtns[pr].getAttribute('data-hud-preset') === (save.settings.hudPreset || 'standard'));
    }
    var stSet = save.settings;
    var setChk = function (id, val) { var el = document.getElementById(id); if (el) el.checked = val; };
    setChk('chk-shadows', stSet.shadows !== false);
    setChk('chk-effects', stSet.effects !== false);
    setChk('chk-sound', stSet.soundEnabled !== false);
    setChk('chk-music', stSet.musicEnabled !== false);
    setChk('chk-vibe', stSet.vibrationEnabled !== false);
    setChk('chk-fps', !!stSet.showFps);
    setChk('chk-telemetry', !!stSet.showTelemetry);

    var hudScale = stSet.hudScale || 1.0;
    var rngHud = document.getElementById('rng-hud-scale');
    var lblHud = document.getElementById('lbl-hud-scale');
    if (rngHud) rngHud.value = String(hudScale);
    if (lblHud) lblHud.textContent = Math.round(hudScale * 100) + '%';

    var hudOp = typeof stSet.hudOpacity === 'number' ? stSet.hudOpacity : 0.88;
    var rngOp = document.getElementById('rng-hud-opacity');
    var lblOp = document.getElementById('lbl-hud-opacity');
    if (rngOp) rngOp.value = String(hudOp);
    if (lblOp) lblOp.textContent = Math.round(hudOp * 100) + '%';

    var camSens = stSet.cameraSensitivity || 1.0;
    var rngCam = document.getElementById('rng-cam-sens');
    var lblCam = document.getElementById('lbl-cam-sens');
    if (rngCam) rngCam.value = String(camSens);
    if (lblCam) lblCam.textContent = camSens.toFixed(1) + 'x';

    if (this.menuUI) {
      if (this.currentPanel === 'stable') this.menuUI.renderStable();
      if (this.currentPanel === 'shop') this.menuUI.renderShop();
      if (this.currentPanel === 'inventory') this.menuUI.renderInventory();
      if (this.currentPanel === 'friends') this.menuUI.renderFriends();
      if (this.currentPanel === 'profile') this.menuUI.renderProfile();
    }
  };

  KokboruGameApp.prototype._renderPauseMapStrip = function () {
    var self = this;
    var pStrip = document.getElementById('pause-map-strip');
    if (!pStrip) return;
    var save = Kokboru.saveManager.data;
    var keys = Object.keys(Kokboru.STADIUMS);
    var pHtml = '';
    for (var i = 0; i < keys.length; i++) {
      var ps = Kokboru.STADIUMS[keys[i]];
      var pAct = ps.id === save.selectedStadium ? ' active' : '';
      pHtml += '<button class="map-quick-chip' + pAct + '" data-pause-map="' + ps.id + '">' + ps.badge + '</button>';
    }
    pStrip.innerHTML = pHtml;
    var pBtns = pStrip.querySelectorAll('[data-pause-map]');
    for (var pb = 0; pb < pBtns.length; pb++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          save.selectedStadium = btn.getAttribute('data-pause-map');
          Kokboru.saveManager.save();
          self.startMatch(self.lastStartOpts);
        });
      })(pBtns[pb]);
    }
  };

  KokboruGameApp.prototype.showPanel = function (panelName) {
    this.currentPanel = panelName;
    var panels = ['home', 'online', 'stable', 'equipment', 'shop', 'inventory', 'friends', 'arenas', 'profile', 'guide', 'settings'];
    for (var i = 0; i < panels.length; i++) {
      var el = document.getElementById('panel-' + panels[i]);
      if (el) el.classList.toggle('hidden', panels[i] !== panelName);
    }
    var navBtns = document.querySelectorAll('[data-nav-panel]');
    for (var n = 0; n < navBtns.length; n++) {
      navBtns[n].classList.toggle('active', navBtns[n].getAttribute('data-nav-panel') === panelName);
    }
    if (this.menuUI) {
      if (panelName === 'equipment') this.menuUI.renderEquipment();
      if (panelName === 'stable') this.menuUI.renderStable();
      if (panelName === 'shop') this.menuUI.renderShop();
      if (panelName === 'inventory') this.menuUI.renderInventory();
      if (panelName === 'friends') this.menuUI.renderFriends();
      if (panelName === 'profile') this.menuUI.renderProfile();
    }
    if (panelName === 'home') {
      this._spawnMenuHorse();
    }
    this._positionMenuCamera();
  };

  KokboruGameApp.prototype.openMenuMode = function () {
    this.mode = 'MENU';
    if (!this.menuScene) {
      try { this._buildMenuShowcase(); } catch (e) { console.warn('Menu showcase err:', e); }
    } else {
      this._spawnMenuHorse();
    }
    if (this.menuOrbit) this.menuOrbit.enabled = true;
    document.getElementById('hud-root').classList.add('hidden');
    document.getElementById('pause-modal').classList.add('hidden');
    document.getElementById('result-modal').classList.add('hidden');
    document.getElementById('menu-root').classList.remove('hidden');
    this._refreshMenuData();
    this.showPanel('home');
  };

  KokboruGameApp.prototype.startMatch = function (opts) {
    this.lastStartOpts = opts || {};
    if (Kokboru.audioEngine) {
      Kokboru.audioEngine.unlock();
      Kokboru.audioEngine.playClick();
      Kokboru.audioEngine.stopMenuMusic();
    }
    this.mode = 'MATCH';
    if (this.menuOrbit) this.menuOrbit.enabled = false;
    document.getElementById('menu-root').classList.add('hidden');
    document.getElementById('result-modal').classList.add('hidden');
    document.getElementById('pause-modal').classList.add('hidden');
    document.getElementById('hud-root').classList.remove('hidden');

    if (global.AndroidBridge && typeof global.AndroidBridge.keepScreenOn === 'function') {
      global.AndroidBridge.keepScreenOn(true);
    }
    this._renderPauseMapStrip();
    this.matchManager.start(this.lastStartOpts);
  };

  KokboruGameApp.prototype.exitMatchToMenu = function () {
    this.matchManager.stop();
    if (global.AndroidBridge && typeof global.AndroidBridge.keepScreenOn === 'function') {
      global.AndroidBridge.keepScreenOn(false);
    }
    this.openMenuMode();
    if (Kokboru.audioEngine) Kokboru.audioEngine.startMenuMusic();
  };

  KokboruGameApp.prototype._onMatchFinished = function (res) {
    document.getElementById('res-title').textContent = res.won ? 'ПОБЕДА КӨК БӨРҮ!' : 'МАТЧ ОКОНЧЕН';
    document.getElementById('res-score').textContent = res.scoreBlue + ' : ' + res.scoreRed;
    document.getElementById('res-reward').textContent = '+' + res.reward + ' монет  •  Таранов: ' + res.tackles;
    document.getElementById('result-modal').classList.remove('hidden');
  };

  KokboruGameApp.prototype._bindMenuUI = function () {
    var self = this;

    document.getElementById('btn-play-now').addEventListener('click', function () {
      self.startMatch({ practice: false });
    });
    document.getElementById('btn-practice-now').addEventListener('click', function () {
      self.startMatch({ practice: true });
    });
    var navBtns = document.querySelectorAll('[data-nav-panel]');
    for (var nv = 0; nv < navBtns.length; nv++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.showPanel(btn.getAttribute('data-nav-panel'));
        });
      })(navBtns[nv]);
    }

    var quickOpen = [
      ['btn-open-online', 'online'],
      ['btn-open-equipment', 'equipment'],
      ['btn-open-stable', 'stable'],
      ['btn-open-shop', 'shop'],
      ['btn-open-friends', 'friends'],
      ['btn-open-arenas', 'arenas'],
      ['btn-open-profile', 'profile'],
      ['btn-open-guide', 'guide'],
      ['btn-open-settings', 'settings']
    ];
    for (var qo = 0; qo < quickOpen.length; qo++) {
      (function (id, target) {
        var el = document.getElementById(id);
        if (!el) return;
        el.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.showPanel(target);
        });
      })(quickOpen[qo][0], quickOpen[qo][1]);
    }

    var backBtns = document.querySelectorAll('.btn-panel-back');
    for (var i = 0; i < backBtns.length; i++) {
      backBtns[i].addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        self.showPanel('home');
      });
    }

    document.getElementById('btn-arena-play').addEventListener('click', function () {
      self.startMatch({ practice: false });
    });

    this.menuUI.initAll();

    // Weather, Difficulty, Format & Period
    var bindChipGroup = function (selector, attr, prop, isNum) {
      var btns = document.querySelectorAll(selector);
      for (var n = 0; n < btns.length; n++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            Kokboru.audioEngine.playClick();
            var raw = btn.getAttribute(attr);
            Kokboru.saveManager.data[prop] = isNum ? Number(raw) : raw;
            Kokboru.saveManager.save();
            self._refreshMenuData();
          });
        })(btns[n]);
      }
    };
    bindChipGroup('[data-weather]', 'data-weather', 'selectedWeather', false);
    bindChipGroup('[data-diff]', 'data-diff', 'aiDifficulty', false);
    bindChipGroup('[data-format]', 'data-format', 'matchFormat', false);
    bindChipGroup('[data-period]', 'data-period', 'periodSeconds', true);

    ['speed', 'stamina', 'strength'].forEach(function (k) {
      var upEl = document.getElementById('up-' + k);
      if (upEl) {
        upEl.addEventListener('click', function () {
          if (Kokboru.saveManager.buyUpgrade(k)) {
            Kokboru.audioEngine.playPickup();
            self._refreshMenuData();
          }
        });
      }
    });

    // Bilingual guide toggle
    var guideBtns = document.querySelectorAll('[data-guide-lang]');
    for (var gl = 0; gl < guideBtns.length; gl++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          var lang = btn.getAttribute('data-guide-lang');
          for (var x = 0; x < guideBtns.length; x++) {
            guideBtns[x].classList.toggle('active', guideBtns[x] === btn);
          }
          document.getElementById('guide-ru').classList.toggle('hidden', lang !== 'ru');
          document.getElementById('guide-ky').classList.toggle('hidden', lang !== 'ky');
        });
      })(guideBtns[gl]);
    }

    // Settings
    var gfxBtns = document.querySelectorAll('[data-gfx]');
    for (var g = 0; g < gfxBtns.length; g++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          Kokboru.saveManager.data.settings.graphics = btn.getAttribute('data-gfx');
          Kokboru.saveManager.save();
          Kokboru.settingsManager.applyRendererSettings(self.renderer);
          self.menuBackdropKey = null;
          self._spawnMenuHorse();
          self._refreshMenuData();
        });
      })(gfxBtns[g]);
    }

    var bindBoolSetting = function (id, key, onChange) {
      var el = document.getElementById(id);
      if (!el) return;
      el.addEventListener('change', function (e) {
        Kokboru.saveManager.data.settings[key] = e.target.checked;
        Kokboru.saveManager.save();
        if (onChange) onChange(e.target.checked);
      });
    };
    bindBoolSetting('chk-shadows', 'shadows', function () {
      Kokboru.settingsManager.applyRendererSettings(self.renderer);
      self.menuBackdropKey = null;
      self._refreshMenuData();
    });
    bindBoolSetting('chk-effects', 'effects');
    bindBoolSetting('chk-sound', 'soundEnabled', function (on) {
      if (!on) Kokboru.audioEngine.stopMenuMusic();
      else Kokboru.audioEngine.startMenuMusic();
    });
    bindBoolSetting('chk-music', 'musicEnabled', function (on) {
      if (on) Kokboru.audioEngine.startMenuMusic();
      else Kokboru.audioEngine.stopMenuMusic();
    });
    bindBoolSetting('chk-vibe', 'vibrationEnabled');
    bindBoolSetting('chk-fps', 'showFps');
    bindBoolSetting('chk-telemetry', 'showTelemetry');

    var presetBtns2 = document.querySelectorAll('[data-hud-preset]');
    for (var hp = 0; hp < presetBtns2.length; hp++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          var pKey = btn.getAttribute('data-hud-preset') || 'standard';
          Kokboru.saveManager.data.settings.hudPreset = pKey;
          Kokboru.saveManager.data.settings.hudOffsets = {};
          Kokboru.saveManager.save();
          self.matchManager.controls.applyHudLayout();
          self._refreshMenuData();
        });
      })(presetBtns2[hp]);
    }

    var rngHud = document.getElementById('rng-hud-scale');
    if (rngHud) {
      rngHud.addEventListener('input', function () {
        var val = parseFloat(rngHud.value) || 1.0;
        Kokboru.saveManager.data.settings.hudScale = val;
        Kokboru.saveManager.save();
        var lbl = document.getElementById('lbl-hud-scale');
        if (lbl) lbl.textContent = Math.round(val * 100) + '%';
        self.matchManager.controls.applyHudLayout();
      });
    }
    var rngOp2 = document.getElementById('rng-hud-opacity');
    if (rngOp2) {
      rngOp2.addEventListener('input', function () {
        var val = parseFloat(rngOp2.value) || 0.88;
        Kokboru.saveManager.data.settings.hudOpacity = val;
        Kokboru.saveManager.save();
        var lbl = document.getElementById('lbl-hud-opacity');
        if (lbl) lbl.textContent = Math.round(val * 100) + '%';
        self.matchManager.controls.applyHudLayout();
      });
    }
    var rngCam = document.getElementById('rng-cam-sens');
    if (rngCam) {
      rngCam.addEventListener('input', function () {
        var val = parseFloat(rngCam.value) || 1.0;
        Kokboru.saveManager.data.settings.cameraSensitivity = val;
        Kokboru.saveManager.save();
        var lbl = document.getElementById('lbl-cam-sens');
        if (lbl) lbl.textContent = val.toFixed(1) + 'x';
      });
    }

    // HUD, Replay & Pause buttons
    document.getElementById('btn-hud-pause').addEventListener('click', function () {
      Kokboru.audioEngine.playClick();
      self.matchManager.setPaused(true);
    });
    document.getElementById('btn-skip-replay').addEventListener('click', function () {
      Kokboru.audioEngine.playClick();
      self.matchManager.skipReplay();
    });
    document.getElementById('btn-resume').addEventListener('click', function () {
      Kokboru.audioEngine.playClick();
      self.matchManager.setPaused(false);
    });
    document.getElementById('btn-restart').addEventListener('click', function () {
      self.startMatch(self.lastStartOpts);
    });
    document.getElementById('btn-quit-match').addEventListener('click', function () {
      Kokboru.audioEngine.playClick();
      self.exitMatchToMenu();
    });
    document.getElementById('btn-res-rematch').addEventListener('click', function () {
      self.startMatch(self.lastStartOpts);
    });
    document.getElementById('btn-res-menu').addEventListener('click', function () {
      Kokboru.audioEngine.playClick();
      self.exitMatchToMenu();
    });
  };

  KokboruGameApp.prototype.onAndroidBack = function () {
    var hudModal = document.getElementById('hud-layout-modal');
    if (hudModal && !hudModal.classList.contains('hidden')) {
      var doneBtn = document.getElementById('btn-hud-layout-done');
      if (doneBtn) doneBtn.click();
      return true;
    }
    if (this.mode === 'MATCH') {
      if (this.matchManager.phase === 'FINISHED') {
        this.exitMatchToMenu();
      } else {
        this.matchManager.setPaused(!this.matchManager.paused);
      }
      return true;
    }
    if (this.currentPanel !== 'home') {
      this.showPanel('home');
      return true;
    }
    return false;
  };

  KokboruGameApp.prototype._onResize = function () {
    var w = Math.max(1, global.innerWidth);
    var h = Math.max(1, global.innerHeight);
    this.camera.aspect = w / h;
    this.camera.updateProjectionMatrix();
    this.renderer.setSize(w, h, false);
  };

  KokboruGameApp.prototype._loop = function (now) {
    var self = this;
    requestAnimationFrame(function (t) { self._loop(t); });
    var rawDt = (now - this.lastTime) / 1000;
    this.lastTime = now;

    if (this.mode === 'MATCH') {
      this.matchManager.update(rawDt);
    } else if (this.menuScene) {
      var dt = Math.min(0.05, Math.max(0.001, rawDt));
      if (this.menuHorse) {
        if (this.currentPanel === 'home') {
          this.menuAnimTimer += dt;
          if (this.menuAnimState === 'Idle' && this.menuAnimTimer > 7.5) {
            this.menuAnimState = 'Graze';
            this.menuAnimTimer = 0;
          } else if (this.menuAnimState === 'Graze' && this.menuAnimTimer > 5.2) {
            this.menuAnimState = 'Idle';
            this.menuAnimTimer = 0;
          }
        } else {
          this.menuAnimState = 'Idle';
          this.menuAnimTimer = 0;
        }
        this.menuHorse.applyControls(dt, { throttle: 0, steerX: 0, forceClip: this.menuAnimState }, { halfW: 10, halfL: 10 }, null);
      }
      if (this.menuOrbit) this.menuOrbit.update();
      this.renderer.render(this.menuScene, this.camera);
    }
  };

  global.KokboruApp = new KokboruGameApp();
})(window);
