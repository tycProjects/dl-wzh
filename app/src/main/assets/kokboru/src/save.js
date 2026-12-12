(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};
  var STORAGE_KEY = 'kokboru_elite_save_v3';

  function createDefaultTeamLoadouts() {
    var names = ['Капитан (Вы)', 'Чабандес №2', 'Защитник №3', 'Нападающий №4'];
    var nums = [7, 10, 4, 9];
    var out = [];
    for (var i = 0; i < 4; i++) {
      out.push({
        id: 'slot_' + i,
        slotIndex: i,
        slotName: names[i],
        kitId: 'nat_red_white',
        headgear: i === 0 ? 'helmet_braid' : 'helmet',
        primaryColor: '#b91c1c',
        secondaryColor: '#f8fafc',
        vestColor: '#7f1d1d',
        pantsColor: '#171c26',
        bootsColor: '#24140a',
        glovesColor: '#18181b',
        riderNumber: nums[i],
        riderTag: i === 0 ? 'КЫРГЫЗ' : 'АЛА-ТОО',
        armorEnabled: true,
        ornamentEnabled: true
      });
    }
    return out;
  }

  function createDefaultSave() {
    return {
      playerName: 'Аргымакчы',
      coins: 1800,
      tulpars: 25,
      matchesPlayed: 0,
      matchesWon: 0,
      goalsScored: 0,
      selectedHorse: 'horse.glb',
      selectedHorseId: 'argymak_bay',
      selectedSkinId: 'realistic_bay',
      unlockedHorses: ['argymak_bay', 'tulpar_buckskin'],
      unlockedSkins: ['realistic_bay', 'realistic_buckskin'],
      selectedStadium: 'national',
      selectedWeather: 'clear',
      aiDifficulty: 'medium',
      matchFormat: '4v4',
      periodSeconds: 90,
      upgrades: {
        speed: 1,
        stamina: 1,
        strength: 1
      },
      equipment: {
        selectedKitId: 'nat_red_white',
        enemyKitId: 'club_osh',
        headgear: 'helmet_braid',
        unlockedKits: [
          'nat_red_white',
          'nat_red_pro',
          'club_osh',
          'club_bishkek'
        ],
        riderNumber: 7,
        riderTag: 'КЫРГЫЗ',
        teamLoadouts: createDefaultTeamLoadouts(),
        customKits: [
          {
            id: 'custom_1',
            name: 'Мой дизайн #1',
            primary: '#1d4ed8',
            secondary: '#facc15',
            vest: '#111827',
            pants: '#1e293b',
            boots: '#2b180c',
            gloves: '#111827',
            hasJacket: true,
            hasArmor: true,
            ornament: true
          }
        ]
      },
      settings: {
        graphics: 'AUTO',
        shadows: true,
        effects: true,
        antialias: true,
        drawDistance: 1.0,
        targetFps: 60,
        showFps: false,
        showTelemetry: false,
        soundEnabled: true,
        musicEnabled: true,
        vibrationEnabled: true,
        cameraMode: 'CHASE',
        cameraSensitivity: 1.0,
        joySensitivity: 1.0,
        hudScale: 1.0,
        hudOpacity: 0.88,
        hudPreset: 'standard',
        hudOffsets: {},
        serverUrl: ''
      }
    };
  }

  function deepMerge(target, src) {
    if (!src || typeof src !== 'object') return;
    for (var k in src) {
      if (!Object.prototype.hasOwnProperty.call(src, k)) continue;
      if (src[k] && typeof src[k] === 'object' && !Array.isArray(src[k]) &&
          target[k] && typeof target[k] === 'object' && !Array.isArray(target[k])) {
        deepMerge(target[k], src[k]);
      } else if (src[k] !== undefined) {
        target[k] = src[k];
      }
    }
  }

  function SaveManager() {
    this.data = createDefaultSave();
    this.load();
  }

  SaveManager.prototype.load = function () {
    var raw = null;
    try {
      if (global.AndroidBridge && typeof global.AndroidBridge.loadGameData === 'function') {
        var nativeRaw = global.AndroidBridge.loadGameData();
        if (nativeRaw && nativeRaw.length > 2) raw = nativeRaw;
      }
    } catch (e) {}

    if (!raw) {
      try {
        raw = (global.localStorage ? (global.localStorage.getItem(STORAGE_KEY) || global.localStorage.getItem('kokboru_elite_save_v2')) : null);
      } catch (e) {}
    }

    if (raw) {
      try {
        var parsed = JSON.parse(raw);
        deepMerge(this.data, parsed);
      } catch (e) {}
    }
    if (!Array.isArray(this.data.equipment.teamLoadouts) || this.data.equipment.teamLoadouts.length < 4) {
      this.data.equipment.teamLoadouts = createDefaultTeamLoadouts();
    }
    return this.data;
  };

  SaveManager.prototype.save = function () {
    var serialized = JSON.stringify(this.data);
    try {
      if (global.localStorage) global.localStorage.setItem(STORAGE_KEY, serialized);
    } catch (e) {}
    try {
      if (global.AndroidBridge && typeof global.AndroidBridge.saveGameData === 'function') {
        global.AndroidBridge.saveGameData(serialized);
      }
    } catch (e) {}
  };

  SaveManager.prototype.getUpgradeCost = function (statKey) {
    var lvl = this.data.upgrades[statKey] || 1;
    if (lvl >= 5) return null;
    return 450 * lvl;
  };

  SaveManager.prototype.buyUpgrade = function (statKey) {
    var cost = this.getUpgradeCost(statKey);
    if (cost === null || this.data.coins < cost) return false;
    this.data.coins -= cost;
    this.data.upgrades[statKey] = (this.data.upgrades[statKey] || 1) + 1;
    this.save();
    return true;
  };

  SaveManager.prototype.isKitUnlocked = function (kitId) {
    if (!this.data.equipment || !this.data.equipment.unlockedKits) return true;
    return this.data.equipment.unlockedKits.indexOf(kitId) !== -1 || kitId.indexOf('custom_') === 0;
  };

  SaveManager.prototype.unlockKit = function (kitId, price) {
    if (this.isKitUnlocked(kitId)) return true;
    if (this.data.coins < price) return false;
    this.data.coins -= price;
    this.data.equipment.unlockedKits.push(kitId);
    this.data.equipment.selectedKitId = kitId;
    this.save();
    return true;
  };

  SaveManager.prototype.isHorseUnlocked = function (horseId) {
    return (this.data.unlockedHorses || []).indexOf(horseId) !== -1;
  };

  SaveManager.prototype.isSkinUnlocked = function (skinId) {
    return (this.data.unlockedSkins || []).indexOf(skinId) !== -1;
  };

  SaveManager.prototype.unlockByCurrency = function (category, itemId, coinPrice, tulparPrice) {
    if (coinPrice > 0 && this.data.coins < coinPrice) return false;
    if (tulparPrice > 0 && this.data.tulpars < tulparPrice) return false;
    this.data.coins -= (coinPrice || 0);
    this.data.tulpars -= (tulparPrice || 0);
    if (category === 'horse' && !this.isHorseUnlocked(itemId)) this.data.unlockedHorses.push(itemId);
    if (category === 'horse_skin' && !this.isSkinUnlocked(itemId)) this.data.unlockedSkins.push(itemId);
    if (category === 'kit' && !this.isKitUnlocked(itemId)) this.data.equipment.unlockedKits.push(itemId);
    this.save();
    return true;
  };

  Kokboru.saveManager = new SaveManager();
})(window);
