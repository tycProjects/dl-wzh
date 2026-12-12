(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var _cbId = 0;
  var _callbacks = {};

  function nextCallback(fn) {
    var id = 'cb_' + (++_cbId) + '_' + Date.now();
    _callbacks[id] = fn;
    return id;
  }

  function hasBridge(method) {
    return !!(global.AndroidBridge && typeof global.AndroidBridge[method] === 'function');
  }

  function OnlineClient() {
    this.snapshot = null;
    this.authUser = null;
    this.ws = null;
    this.activeRoom = null;
    this.reconnectToken = '';
    this.onSnapshotListeners = [];
    this.onRoomStateListeners = [];
    this.onBillingListeners = [];
    this.onDownloadProgressListeners = [];
  }

  OnlineClient.prototype.init = function () {
    if (hasBridge('getFirebaseAuthUserJson')) {
      try {
        this.authUser = JSON.parse(global.AndroidBridge.getFirebaseAuthUserJson());
      } catch (e) {}
    }
    if (hasBridge('getCloudSnapshotJson')) {
      try {
        var initial = JSON.parse(global.AndroidBridge.getCloudSnapshotJson());
        if (initial && !initial.loading) this._applySnapshot(initial);
      } catch (e) {}
    }
  };

  OnlineClient.prototype.getServerUrl = function () {
    var saveUrl = Kokboru.saveManager && Kokboru.saveManager.data.settings && Kokboru.saveManager.data.settings.serverUrl;
    if (saveUrl) return saveUrl.replace(/\/$/, '');
    if (hasBridge('getServerBaseUrl')) {
      var u = global.AndroidBridge.getServerBaseUrl();
      if (u) return u.replace(/\/$/, '');
    }
    if (global.location && global.location.origin && global.location.origin.indexOf('http') === 0) {
      return global.location.origin.replace(/\/$/, '');
    }
    return 'http://127.0.0.1:2567';
  };

  OnlineClient.prototype.setServerUrl = function (url) {
    var clean = String(url || '').trim().replace(/\/$/, '');
    if (Kokboru.saveManager) {
      Kokboru.saveManager.data.settings.serverUrl = clean;
      Kokboru.saveManager.save();
    }
    if (hasBridge('setServerBaseUrl')) {
      global.AndroidBridge.setServerBaseUrl(clean);
    }
  };

  OnlineClient.prototype.getIdToken = function () {
    return new Promise(function (resolve, reject) {
      if (!hasBridge('requestFirebaseIdToken')) {
        var webTok = global.sessionStorage ? global.sessionStorage.getItem('kb_play_token') : '';
        if (webTok) resolve(webTok);
        else reject(new Error('Войдите в аккаунт Google (Android или Web Token)'));
        return;
      }
      var id = nextCallback(function (res) {
        if (res && res.token) resolve(res.token);
        else reject(new Error((res && res.error) || 'Не удалось получить Firebase Token'));
      });
      global.AndroidBridge.requestFirebaseIdToken(id);
    });
  };

  OnlineClient.prototype.apiFetch = function (path, opts) {
    var self = this;
    opts = opts || {};
    return self.getIdToken().then(function (token) {
      var headers = Object.assign({ 'Content-Type': 'application/json' }, opts.headers || {}, {
        Authorization: 'Bearer ' + token
      });
      return fetch(self.getServerUrl() + path, Object.assign({}, opts, { headers: headers }));
    }).then(function (res) {
      return res.text().then(function (txt) {
        var json = {};
        try { json = JSON.parse(txt); } catch (e) {}
        if (!res.ok) throw new Error(json.error || ('HTTP ' + res.status));
        return json;
      });
    });
  };

  OnlineClient.prototype._applySnapshot = function (snap) {
    this.snapshot = snap;
    if (snap && snap.profile && Kokboru.saveManager) {
      var d = Kokboru.saveManager.data;
      d.coins = typeof snap.profile.coins === 'number' ? snap.profile.coins : d.coins;
      d.tulpars = typeof snap.profile.tulpars === 'number' ? snap.profile.tulpars : d.tulpars;
      d.playerName = snap.profile.nickname || d.playerName;
      d.matchesPlayed = snap.profile.matchesPlayed || d.matchesPlayed;
      d.matchesWon = snap.profile.matchesWon || d.matchesWon;
      d.goalsScored = snap.profile.goalsScored || d.goalsScored;
      if (snap.profile.selectedHorseId) d.selectedHorseId = snap.profile.selectedHorseId;
      if (snap.profile.selectedSkinId) d.selectedSkinId = snap.profile.selectedSkinId;
      if (Array.isArray(snap.inventory)) {
        for (var i = 0; i < snap.inventory.length; i++) {
          var inv = snap.inventory[i];
          if (inv.itemType === 'horse' && d.unlockedHorses.indexOf(inv.itemId) === -1) d.unlockedHorses.push(inv.itemId);
          if (inv.itemType === 'horse_skin' && d.unlockedSkins.indexOf(inv.itemId) === -1) d.unlockedSkins.push(inv.itemId);
          if (inv.itemType === 'kit' && d.equipment.unlockedKits.indexOf(inv.itemId) === -1) d.equipment.unlockedKits.push(inv.itemId);
        }
      }
      if (Array.isArray(snap.loadouts) && snap.loadouts.length) {
        if (!Array.isArray(d.equipment.teamLoadouts)) d.equipment.teamLoadouts = [];
        for (var li = 0; li < snap.loadouts.length; li++) {
          var sl = snap.loadouts[li];
          var idx = typeof sl.slotIndex === 'number' ? sl.slotIndex : li;
          if (idx >= 0 && idx < 4) d.equipment.teamLoadouts[idx] = sl;
        }
      }
      Kokboru.saveManager.save();
    }
    for (var k = 0; k < this.onSnapshotListeners.length; k++) {
      try { this.onSnapshotListeners[k](snap); } catch (e) {}
    }
  };

  OnlineClient.prototype.syncAppearance = function () {
    if (!hasBridge('syncAppearanceJson') || !Kokboru.saveManager) return;
    var d = Kokboru.saveManager.data;
    var eq = d.equipment || {};
    global.AndroidBridge.syncAppearanceJson(JSON.stringify({
      nickname: d.playerName || 'Чабандес',
      selectedHorseId: d.selectedHorseId || 'argymak_bay',
      selectedSkinId: d.selectedSkinId || 'realistic_bay',
      selectedKitId: eq.selectedKitId || 'nat_red_white',
      enemyKitId: eq.enemyKitId || 'club_osh',
      headgear: eq.headgear || 'helmet_braid',
      riderNumber: eq.riderNumber || 7,
      riderTag: eq.riderTag || 'ALA-TOO'
    }));
  };

  OnlineClient.prototype.syncTeamLoadouts = function () {
    if (!hasBridge('saveTeamLoadoutsJson') || !Kokboru.saveManager) return;
    var slots = (Kokboru.saveManager.data.equipment && Kokboru.saveManager.data.equipment.teamLoadouts) || [];
    global.AndroidBridge.saveTeamLoadoutsJson(JSON.stringify(slots));
  };

  OnlineClient.prototype.searchPlayers = function (prefix) {
    return new Promise(function (resolve) {
      if (!hasBridge('searchPlayers')) {
        resolve({ ok: false, players: [], error: 'Поиск друзей доступен в Android / Firebase Auth сессии' });
        return;
      }
      var id = nextCallback(resolve);
      global.AndroidBridge.searchPlayers(String(prefix || ''), id);
    });
  };

  OnlineClient.prototype.sendFriendRequest = function (uid, nickname) {
    return new Promise(function (resolve) {
      if (!hasBridge('sendFriendRequest')) {
        resolve({ ok: false, error: 'Недоступно вне Firebase Auth сессии' });
        return;
      }
      var id = nextCallback(resolve);
      global.AndroidBridge.sendFriendRequest(uid, nickname, id);
    });
  };

  OnlineClient.prototype.respondInvite = function (inviteId, accept) {
    if (hasBridge('respondInvite')) {
      global.AndroidBridge.respondInvite(inviteId, !!accept);
    }
  };

  OnlineClient.prototype.purchaseItemServer = function (itemId, currency) {
    return this.apiFetch('/api/shop/purchase', {
      method: 'POST',
      body: JSON.stringify({ itemId: itemId, currency: currency })
    });
  };

  OnlineClient.prototype.queryPlayProducts = function (skus) {
    return new Promise(function (resolve) {
      if (!hasBridge('queryPlayBillingProducts')) {
        resolve({ available: false, message: 'Google Play Billing доступен только в Android приложении (для ПК используйте серверный/веб платёжный шлюз).' });
        return;
      }
      var id = nextCallback(resolve);
      global.AndroidBridge.queryPlayBillingProducts(JSON.stringify(skus || []), id);
    });
  };

  OnlineClient.prototype.launchPlayPurchase = function (sku) {
    return new Promise(function (resolve) {
      if (!hasBridge('launchPlayBillingPurchase')) {
        resolve({ ok: false, error: 'Покупка через Google Play Billing доступна только на Android.' });
        return;
      }
      var id = nextCallback(resolve);
      global.AndroidBridge.launchPlayBillingPurchase(sku, id);
    });
  };

  OnlineClient.prototype.createMatchRoom = function (opts) {
    return this.apiFetch('/api/matchmaking/rooms', {
      method: 'POST',
      body: JSON.stringify(opts || {})
    });
  };

  OnlineClient.prototype.quickMatch = function (opts) {
    return this.apiFetch('/api/matchmaking/quick', {
      method: 'POST',
      body: JSON.stringify(opts || {})
    });
  };

  OnlineClient.prototype.joinByCode = function (code) {
    return this.apiFetch('/api/matchmaking/join-code', {
      method: 'POST',
      body: JSON.stringify({ code: String(code || '').trim().toUpperCase() })
    });
  };

  OnlineClient.prototype.sendRoomInvite = function (targetUid, roomId, roomCode, mode) {
    return this.apiFetch('/api/matchmaking/invite', {
      method: 'POST',
      body: JSON.stringify({ targetUid: targetUid, roomId: roomId, roomCode: roomCode, mode: mode || 'friends' })
    });
  };

  OnlineClient.prototype.fetchAssetLimits = function () {
    if (hasBridge('fetchServerLimits')) {
      return new Promise(function (resolve) {
        var id = nextCallback(resolve);
        global.AndroidBridge.fetchServerLimits(id);
      });
    }
    return fetch(this.getServerUrl() + '/api/assets/limits').then(function (r) { return r.json(); });
  };

  OnlineClient.prototype.checkAssetUpdates = function (haveMap) {
    if (hasBridge('checkAssetManifestDiff')) {
      return new Promise(function (resolve) {
        var id = nextCallback(resolve);
        global.AndroidBridge.checkAssetManifestDiff(JSON.stringify(haveMap || {}), id);
      });
    }
    return fetch(this.getServerUrl() + '/api/assets/manifest/diff', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ have: haveMap || {} })
    }).then(function (r) { return r.json(); });
  };

  OnlineClient.prototype.downloadPack = function (pack) {
    if (hasBridge('downloadAssetPackResumable')) {
      return new Promise(function (resolve) {
        var id = nextCallback(resolve);
        global.AndroidBridge.downloadAssetPackResumable(pack.packId, pack.sha256 || '', pack.version || '1.0.0', id);
      });
    }
    var url = this.getServerUrl() + '/api/assets/stream/' + encodeURIComponent(pack.packId);
    global.open(url, '_blank');
    return Promise.resolve({ ok: true, webDownloadUrl: url });
  };

  OnlineClient.prototype.signOut = function () {
    if (hasBridge('signOutGoogle')) global.AndroidBridge.signOutGoogle();
  };

  var onlineClient = new OnlineClient();
  Kokboru.onlineClient = onlineClient;

  // Global callback bridge called from Android MainActivity
  global.KokboruCloudBridge = {
    onSnapshot: function (jsonStr) {
      try {
        onlineClient._applySnapshot(JSON.parse(jsonStr));
      } catch (e) {}
    },
    onBillingEvent: function (jsonStr) {
      try {
        var ev = JSON.parse(jsonStr);
        for (var i = 0; i < onlineClient.onBillingListeners.length; i++) {
          onlineClient.onBillingListeners[i](ev);
        }
      } catch (e) {}
    },
    onDownloadProgress: function (jsonStr) {
      try {
        var prog = JSON.parse(jsonStr);
        for (var i = 0; i < onlineClient.onDownloadProgressListeners.length; i++) {
          onlineClient.onDownloadProgressListeners[i](prog);
        }
      } catch (e) {}
    },
    resolveCallback: function (callbackId, jsonPayload) {
      var fn = _callbacks[callbackId];
      if (!fn) return;
      delete _callbacks[callbackId];
      try { fn(JSON.parse(jsonPayload)); } catch (e) { fn({ error: String(e) }); }
    }
  };
})(window);
