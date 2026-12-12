(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var GRAPHICS_PROFILES = {
    LOW: {
      label: 'LOW',
      pixelRatioCap: 1.15,
      shadows: true,
      shadowSize: 1024,
      maxDust: 28,
      crowdDetail: 0.6,
      drawDistance: 0.78
    },
    MEDIUM: {
      label: 'MEDIUM',
      pixelRatioCap: 1.5,
      shadows: true,
      shadowSize: 1024,
      maxDust: 54,
      crowdDetail: 0.8,
      drawDistance: 0.92
    },
    HIGH: {
      label: 'HIGH',
      pixelRatioCap: 2.0,
      shadows: true,
      shadowSize: 2048,
      maxDust: 84,
      crowdDetail: 1.0,
      drawDistance: 1.0
    },
    ULTRA: {
      label: 'ULTRA',
      pixelRatioCap: 2.5,
      shadows: true,
      shadowSize: 2048,
      maxDust: 110,
      crowdDetail: 1.0,
      drawDistance: 1.2
    }
  };

  function SettingsManager() {
    this.detectedTier = this.detectDeviceTier();
    this.maxAnisotropy = 4;
    this._envCache = {};
    this._fpsWindow = [];
    this._autoQualityShift = 0;
  }

  SettingsManager.prototype.detectDeviceTier = function () {
    try {
      if (global.AndroidBridge && typeof global.AndroidBridge.getDeviceTier === 'function') {
        var tier = global.AndroidBridge.getDeviceTier();
        if (GRAPHICS_PROFILES[tier]) return tier;
      }
    } catch (e) {}
    return 'HIGH';
  };

  SettingsManager.prototype.getProfile = function () {
    var st = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
    var pref = st.graphics || 'AUTO';
    var key = pref === 'AUTO' ? this.detectedTier : pref;
    if (pref === 'AUTO' && this._autoQualityShift < 0 && key === 'HIGH') {
      key = 'MEDIUM';
    }
    var base = GRAPHICS_PROFILES[key] || GRAPHICS_PROFILES.HIGH;
    return {
      label: base.label,
      pixelRatioCap: base.pixelRatioCap,
      shadows: st.shadows === false ? false : base.shadows,
      shadowSize: base.shadowSize,
      maxDust: st.effects === false ? 0 : base.maxDust,
      crowdDetail: base.crowdDetail,
      drawDistance: (typeof st.drawDistance === 'number' ? st.drawDistance : base.drawDistance)
    };
  };

  SettingsManager.prototype.reportFpsSample = function (fps, renderer) {
    var st = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
    if (st.graphics !== 'AUTO') return;
    this._fpsWindow.push(fps);
    if (this._fpsWindow.length < 6) return;
    var sum = 0;
    for (var i = 0; i < this._fpsWindow.length; i++) sum += this._fpsWindow[i];
    var avg = sum / this._fpsWindow.length;
    this._fpsWindow.length = 0;
    if (avg < 24 && this._autoQualityShift >= 0) {
      this._autoQualityShift = -1;
      if (renderer) this.applyRendererSettings(renderer);
    } else if (avg > 48 && this._autoQualityShift < 0) {
      this._autoQualityShift = 0;
      if (renderer) this.applyRendererSettings(renderer);
    }
  };

  SettingsManager.prototype.applyRendererSettings = function (renderer) {
    var THREE = global.THREE;
    if (!renderer) return;
    var profile = this.getProfile();
    var nativeDpr = Math.max(1.0, global.devicePixelRatio || 1.5);
    var dpr = Math.min(nativeDpr, profile.pixelRatioCap);
    renderer.setPixelRatio(Math.max(1.0, dpr));
    renderer.shadowMap.enabled = !!profile.shadows;
    if (profile.shadows && THREE) {
      renderer.shadowMap.type = THREE.PCFSoftShadowMap;
      renderer.shadowMap.autoUpdate = true;
    }
    if (renderer.capabilities && typeof renderer.capabilities.getMaxAnisotropy === 'function') {
      this.maxAnisotropy = Math.max(2, Math.min(8, renderer.capabilities.getMaxAnisotropy()));
    }
    if (Kokboru.assetLibrary && typeof Kokboru.assetLibrary.setQualityTier === 'function') {
      Kokboru.assetLibrary.setQualityTier(profile.label === 'LOW' ? 'MOBILE' : 'HIGH');
    }
  };

  SettingsManager.prototype.applyEnvToScene = function (renderer, scene, cfg) {
    var THREE = global.THREE;
    if (!renderer || !scene || !THREE || !THREE.PMREMGenerator) return;
    var key = (cfg && cfg.id ? cfg.id : 'national') + '_' + (cfg && cfg.weatherTag ? cfg.weatherTag : 'clear');
    if (this._envCache[key]) {
      scene.environment = this._envCache[key];
      return;
    }
    try {
      var pmrem = new THREE.PMREMGenerator(renderer);
      var envScene = new THREE.Scene();

      var skyColor = new THREE.Color((cfg && cfg.hemiSky) || 0xdbeafe);
      var groundColor = new THREE.Color((cfg && cfg.hemiGround) || 0x4b3d2b);
      var sunColor = new THREE.Color((cfg && cfg.sunColor) || 0xfff5dc);

      var skyDome = new THREE.Mesh(
        new THREE.SphereGeometry(20, 16, 12),
        new THREE.MeshBasicMaterial({ color: skyColor, side: THREE.BackSide })
      );
      envScene.add(skyDome);

      var groundDisc = new THREE.Mesh(
        new THREE.CircleGeometry(20, 16),
        new THREE.MeshBasicMaterial({ color: groundColor, side: THREE.DoubleSide })
      );
      groundDisc.rotation.x = -Math.PI * 0.5;
      groundDisc.position.y = -0.1;
      envScene.add(groundDisc);

      var sunGlow = new THREE.Mesh(
        new THREE.SphereGeometry(2.4, 10, 10),
        new THREE.MeshBasicMaterial({ color: sunColor.clone().multiplyScalar(cfg && cfg.night ? 1.4 : 2.2) })
      );
      var sp = (cfg && cfg.sunPos) || [10, 14, 11];
      sunGlow.position.set(sp[0], sp[1], sp[2]).normalize().multiplyScalar(15);
      envScene.add(sunGlow);

      var rt = pmrem.fromScene(envScene, 0.045);
      pmrem.dispose();
      this._envCache[key] = rt.texture;
      scene.environment = rt.texture;
    } catch (e) {
      // Safe fallback
    }
  };

  SettingsManager.prototype.vibrate = function (ms) {
    if (Kokboru.saveManager && Kokboru.saveManager.data.settings.vibrationEnabled === false) return;
    try {
      if (global.AndroidBridge && typeof global.AndroidBridge.vibrate === 'function') {
        global.AndroidBridge.vibrate(ms || 35);
      }
    } catch (e) {}
  };

  Kokboru.settingsManager = new SettingsManager();
})(window);
