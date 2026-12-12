(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function esc(str) {
    return String(str == null ? '' : str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function MenuUIHelper(app) {
    this.app = app;
    this.activeKitCat = 'national';
    this.activeSquadSlot = 0;
    this.activeShopFilter = 'all';
    this.activeOnlineMode = 'quick';
    this.compareHorseId = 'tulpar_buckskin';
    this.currentOnlineRoom = null;
    this.currentOnlineWs = null;
    this._hudDragBound = false;
  }

  MenuUIHelper.prototype.initAll = function () {
    this.bindEquipmentUI();
    this.bindStableUI();
    this.bindShopUI();
    this.bindFriendsUI();
    this.bindOnlineUI();
    this.bindProfileUI();
    this.bindResourceManagerUI();
    this.bindHudLayoutEditor();

    var self = this;
    if (Kokboru.onlineClient) {
      Kokboru.onlineClient.init();
      Kokboru.onlineClient.onSnapshotListeners.push(function () {
        self.app._refreshMenuData();
      });
      Kokboru.onlineClient.onBillingListeners.push(function (ev) {
        self._setShopNote(ev && ev.message ? ev.message : 'Статус Google Play Billing обновлён');
        self.app._refreshMenuData();
      });
      Kokboru.onlineClient.onDownloadProgressListeners.push(function (prog) {
        var st = document.getElementById('asset-manager-status');
        if (st && prog) {
          var doneBytes = prog.bytesDownloaded || prog.downloadedBytes || 0;
          var mbDone = (doneBytes / (1024 * 1024)).toFixed(1);
          var mbTot = ((prog.totalBytes || 0) / (1024 * 1024)).toFixed(1);
          st.textContent = 'Загрузка ' + esc(prog.packId || '') + ': ' + mbDone + ' / ' + mbTot + ' МБ' + (prog.resumed ? ' (докачка)' : '');
        }
      });
    }
  };

  /* ================= SQUAD EQUIPMENT (4 RIDERS) ================= */
  MenuUIHelper.prototype._getActiveSlotObj = function () {
    var eq = Kokboru.saveManager.data.equipment;
    if (!Array.isArray(eq.teamLoadouts)) return null;
    return eq.teamLoadouts[this.activeSquadSlot] || eq.teamLoadouts[0];
  };

  MenuUIHelper.prototype.bindEquipmentUI = function () {
    var self = this;
    var app = this.app;

    var slotBtns = document.querySelectorAll('[data-squad-slot]');
    for (var s = 0; s < slotBtns.length; s++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.activeSquadSlot = parseInt(btn.getAttribute('data-squad-slot'), 10) || 0;
          self.renderEquipment();
          app._applyShowcaseKit(self.activeSquadSlot);
        });
      })(slotBtns[s]);
    }

    var catBtns = document.querySelectorAll('[data-kit-cat]');
    for (var i = 0; i < catBtns.length; i++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.activeKitCat = btn.getAttribute('data-kit-cat');
          if (self.activeKitCat === 'custom') {
            var eq = Kokboru.saveManager.data.equipment;
            var slot = self._getActiveSlotObj();
            var customId = self.activeSquadSlot === 0 ? 'custom_1' : ('custom_slot_' + self.activeSquadSlot);
            if (self.activeSquadSlot === 0) eq.selectedKitId = customId;
            if (slot) slot.kitId = customId;
            Kokboru.saveManager.save();
            app._applyShowcaseKit(self.activeSquadSlot);
          }
          self.renderEquipment();
          app._refreshMenuData();
        });
      })(catBtns[i]);
    }

    var btnFlip = document.getElementById('btn-eq-cam-flip');
    if (btnFlip) {
      btnFlip.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        app.eqCamBack = !app.eqCamBack;
        app._positionMenuCamera();
      });
    }

    var inpNum = document.getElementById('inp-rider-num');
    if (inpNum) {
      inpNum.addEventListener('input', function () {
        var val = parseInt(inpNum.value, 10);
        if (isNaN(val)) return;
        val = Math.max(1, Math.min(99, val));
        var eq = Kokboru.saveManager.data.equipment;
        var slot = self._getActiveSlotObj();
        if (self.activeSquadSlot === 0) eq.riderNumber = val;
        if (slot) slot.riderNumber = val;
        Kokboru.saveManager.save();
        app._applyShowcaseKit(self.activeSquadSlot);
      });
    }

    var inpTag = document.getElementById('inp-rider-tag');
    if (inpTag) {
      inpTag.addEventListener('input', function () {
        var clean = String(inpTag.value || 'КЫРГЫЗ').toUpperCase().slice(0, 10);
        var eq = Kokboru.saveManager.data.equipment;
        var slot = self._getActiveSlotObj();
        if (self.activeSquadSlot === 0) eq.riderTag = clean || 'КЫРГЫЗ';
        if (slot) slot.riderTag = clean || 'КЫРГЫЗ';
        Kokboru.saveManager.save();
        app._applyShowcaseKit(self.activeSquadSlot);
      });
    }

    var selEnemy = document.getElementById('sel-enemy-kit');
    if (selEnemy) {
      selEnemy.addEventListener('change', function () {
        Kokboru.saveManager.data.equipment.enemyKitId = selEnemy.value;
        Kokboru.saveManager.save();
      });
    }

    var hgBtns = document.querySelectorAll('[data-headgear]');
    for (var h = 0; h < hgBtns.length; h++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          var hg = btn.getAttribute('data-headgear') || 'helmet';
          var eq = Kokboru.saveManager.data.equipment;
          var slot = self._getActiveSlotObj();
          if (self.activeSquadSlot === 0) eq.headgear = hg;
          if (slot) slot.headgear = hg;
          Kokboru.saveManager.save();
          app._applyShowcaseKit(self.activeSquadSlot);
          self.renderEquipment();
        });
      })(hgBtns[h]);
    }

    var custFields = [
      ['cust-primary', 'primary', 'primaryColor', 'value'],
      ['cust-secondary', 'secondary', 'secondaryColor', 'value'],
      ['cust-vest', 'vest', 'vestColor', 'value'],
      ['cust-boots', 'boots', 'bootsColor', 'value'],
      ['cust-gloves', 'gloves', 'glovesColor', 'value'],
      ['cust-pants', 'pants', 'pantsColor', 'value'],
      ['cust-armor', 'hasArmor', 'armorEnabled', 'checked'],
      ['cust-ornament', 'ornament', 'ornamentEnabled', 'checked']
    ];
    for (var c = 0; c < custFields.length; c++) {
      (function (id, prop, slotProp, attr) {
        var el = document.getElementById(id);
        if (!el) return;
        var handler = function () {
          self._onCustomChange(prop, slotProp, el[attr]);
        };
        el.addEventListener('input', handler);
        if (attr === 'checked') el.addEventListener('change', handler);
      })(custFields[c][0], custFields[c][1], custFields[c][2], custFields[c][3]);
    }

    var btnSync = document.getElementById('btn-sync-squad-cloud');
    if (btnSync) {
      btnSync.addEventListener('click', function () {
        Kokboru.audioEngine.playPickup();
        Kokboru.saveManager.save();
        if (Kokboru.onlineClient) {
          Kokboru.onlineClient.syncAppearance();
          Kokboru.onlineClient.syncTeamLoadouts();
        }
        btnSync.textContent = 'Сохранено в облако ✓';
        setTimeout(function () {
          btnSync.textContent = 'Сохранить экипировку отряда в облако';
        }, 1800);
      });
    }
  };

  MenuUIHelper.prototype._onCustomChange = function (prop, slotProp, value) {
    var eq = Kokboru.saveManager.data.equipment;
    var slot = this._getActiveSlotObj();
    if (this.activeSquadSlot === 0 && eq.customKits && eq.customKits[0]) {
      eq.customKits[0][prop] = value;
      eq.selectedKitId = eq.customKits[0].id || 'custom_1';
    }
    if (slot) {
      slot[slotProp] = value;
      slot.kitId = this.activeSquadSlot === 0 ? 'custom_1' : ('custom_slot_' + this.activeSquadSlot);
    }
    Kokboru.saveManager.save();
    this.app._applyShowcaseKit(this.activeSquadSlot);
    this.renderEquipment();
  };

  MenuUIHelper.prototype.renderEquipment = function () {
    var self = this;
    var app = this.app;
    var save = Kokboru.saveManager.data;
    var eq = save.equipment;
    var slot = this._getActiveSlotObj();

    var slotBtns = document.querySelectorAll('[data-squad-slot]');
    for (var s = 0; s < slotBtns.length; s++) {
      slotBtns[s].classList.toggle('active', parseInt(slotBtns[s].getAttribute('data-squad-slot'), 10) === this.activeSquadSlot);
    }

    var catBtns = document.querySelectorAll('[data-kit-cat]');
    for (var i = 0; i < catBtns.length; i++) {
      catBtns[i].classList.toggle('active', catBtns[i].getAttribute('data-kit-cat') === this.activeKitCat);
    }

    var activeHg = (slot && slot.headgear) || eq.headgear || 'helmet';
    var hgBtns = document.querySelectorAll('[data-headgear]');
    for (var h = 0; h < hgBtns.length; h++) {
      hgBtns[h].classList.toggle('active', hgBtns[h].getAttribute('data-headgear') === activeHg);
    }

    var inpNum = document.getElementById('inp-rider-num');
    if (inpNum && document.activeElement !== inpNum) {
      inpNum.value = (slot && slot.riderNumber) || eq.riderNumber || 7;
    }
    var inpTag = document.getElementById('inp-rider-tag');
    if (inpTag && document.activeElement !== inpTag) {
      inpTag.value = (slot && slot.riderTag) || eq.riderTag || 'КЫРГЫЗ';
    }

    var selEnemy = document.getElementById('sel-enemy-kit');
    if (selEnemy && Kokboru.kitSystem) {
      var allPresets = Kokboru.EQUIPMENT_KITS || [];
      var optHtml = '';
      for (var e = 0; e < allPresets.length; e++) {
        var ek = allPresets[e];
        var selectedAttr = ek.id === eq.enemyKitId ? ' selected' : '';
        optHtml += '<option value="' + esc(ek.id) + '"' + selectedAttr + '>' + esc(ek.name) + '</option>';
      }
      selEnemy.innerHTML = optHtml;
    }

    var customEd = document.getElementById('kit-custom-editor');
    if (customEd) customEd.classList.toggle('hidden', this.activeKitCat !== 'custom');
    if (this.activeKitCat === 'custom') {
      var ck = (this.activeSquadSlot === 0 && eq.customKits && eq.customKits[0])
        ? eq.customKits[0]
        : {
          primary: slot ? slot.primaryColor : '#1d4ed8',
          secondary: slot ? slot.secondaryColor : '#facc15',
          vest: slot ? slot.vestColor : '#111827',
          boots: slot ? slot.bootsColor : '#2b180c',
          gloves: slot ? slot.glovesColor : '#111827',
          pants: slot ? slot.pantsColor : '#1e293b',
          hasArmor: slot ? slot.armorEnabled !== false : true,
          ornament: slot ? slot.ornamentEnabled !== false : true
        };
      var setVal = function (id, v) { var el = document.getElementById(id); if (el) el.value = v; };
      var setChk = function (id, v) { var el = document.getElementById(id); if (el) el.checked = !!v; };
      setVal('cust-primary', ck.primary || '#1d4ed8');
      setVal('cust-secondary', ck.secondary || '#facc15');
      setVal('cust-vest', ck.vest || '#111827');
      setVal('cust-boots', ck.boots || '#2b180c');
      setVal('cust-gloves', ck.gloves || '#111827');
      setVal('cust-pants', ck.pants || '#1e293b');
      setChk('cust-armor', ck.hasArmor !== false);
      setChk('cust-ornament', ck.ornament !== false);
    }

    var listEl = document.getElementById('kit-catalog-list');
    if (!listEl || !Kokboru.kitSystem) return;
    if (this.activeKitCat === 'custom') {
      listEl.innerHTML = '<div class="kit-info-box">Настройте цвета чапана, камзола, сапог, перчаток и кыргызского орнамента для бойца №' + (this.activeSquadSlot + 1) + '. Изменения сразу видны на 3D-модели справа.</div>';
      return;
    }

    var activeSlotKitId = (slot && slot.kitId) || eq.selectedKitId;
    var kits = Kokboru.kitSystem.getKitsByCategory(this.activeKitCat);
    var html = '';
    for (var k = 0; k < kits.length; k++) {
      var item = kits[k];
      var unlocked = Kokboru.saveManager.isKitUnlocked(item.id);
      var equipped = activeSlotKitId === item.id;
      var btnText = equipped ? 'Надето' : (unlocked ? 'Надеть' : ('Купить (' + item.price + ')'));
      var btnDis = (!unlocked && save.coins < item.price) ? ' disabled' : '';

      html +=
        '<div class="kit-card' + (equipped ? ' selected' : '') + '">' +
        '  <div>' +
        '    <div class="kit-top">' +
        '      <div class="kit-name">' + esc(item.name) + '</div>' +
        '      <div class="kit-swatches">' +
        '        <span class="kit-swatch" style="background:' + esc(item.primary) + '"></span>' +
        '        <span class="kit-swatch" style="background:' + esc(item.secondary) + '"></span>' +
        '        <span class="kit-swatch" style="background:' + esc(item.vest) + '"></span>' +
        '      </div>' +
        '    </div>' +
        '    <div class="kit-desc">' + esc(item.desc) + '</div>' +
        '  </div>' +
        '  <button class="kit-btn' + (equipped ? ' equipped' : '') + '" data-kit-action="' + esc(item.id) + '"' + btnDis + '>' + btnText + '</button>' +
        '</div>';
    }
    listEl.innerHTML = html;

    var actBtns = listEl.querySelectorAll('[data-kit-action]');
    for (var b = 0; b < actBtns.length; b++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          var kitId = btn.getAttribute('data-kit-action');
          var kit = Kokboru.kitSystem.getKitById(kitId);
          if (Kokboru.saveManager.isKitUnlocked(kitId)) {
            Kokboru.audioEngine.playClick();
            if (self.activeSquadSlot === 0) eq.selectedKitId = kitId;
            if (slot) slot.kitId = kitId;
            Kokboru.saveManager.save();
            app._applyShowcaseKit(self.activeSquadSlot);
            self.renderEquipment();
            app._refreshMenuData();
          } else if (Kokboru.saveManager.unlockKit(kitId, kit.price || 0)) {
            Kokboru.audioEngine.playPickup();
            if (self.activeSquadSlot === 0) eq.selectedKitId = kitId;
            if (slot) slot.kitId = kitId;
            Kokboru.saveManager.save();
            app._applyShowcaseKit(self.activeSquadSlot);
            self.renderEquipment();
            app._refreshMenuData();
          }
        });
      })(actBtns[b]);
    }
  };

  /* ================= STABLE (6 HORSES, 6 STATS, COMPARISON, SKINS) ================= */
  MenuUIHelper.prototype.bindStableUI = function () {
    var self = this;
    var selCmp = document.getElementById('sel-compare-horse');
    if (selCmp) {
      selCmp.addEventListener('change', function () {
        self.compareHorseId = selCmp.value;
        self.renderStable();
      });
    }
  };

  MenuUIHelper.prototype.renderStable = function () {
    var self = this;
    var app = this.app;
    var save = Kokboru.saveManager.data;
    var horses = Kokboru.HORSES_CATALOG || [];
    var skins = Kokboru.HORSE_SKINS_CATALOG || [];
    var rarityMeta = Kokboru.RARITY_META || {};

    var listEl = document.getElementById('stable-horse-list');
    if (listEl) {
      var html = '';
      for (var i = 0; i < horses.length; i++) {
        var h = horses[i];
        var unlocked = Kokboru.saveManager.isHorseUnlocked(h.id);
        var selected = (save.selectedHorseId || 'argymak_bay') === h.id;
        var rar = rarityMeta[h.rarity] || { label: h.rarity, color: '#94a3b8' };
        var priceStr = h.priceTulpars > 0 ? (h.priceTulpars + ' тулп.') : (h.priceCoins > 0 ? (h.priceCoins + ' сомов') : 'Открыто');
        var actLabel = selected ? 'Выбрана' : (unlocked ? 'Выбрать' : ('Купить (' + priceStr + ')'));

        var statPairs = [
          ['Скорость', h.stats.speed],
          ['Ускорение', h.stats.acceleration],
          ['Выносл.', h.stats.stamina],
          ['Ловкость', h.stats.agility],
          ['Устойч.', h.stats.stability],
          ['Восстан.', h.stats.staminaRecovery]
        ];
        var statsHtml = '<div class="mini-stats-grid">';
        for (var sp = 0; sp < statPairs.length; sp++) {
          statsHtml += '<div class="mini-stat-item"><div class="mini-stat-row"><span>' + statPairs[sp][0] + '</span><b>' + statPairs[sp][1] + '</b></div></div>';
        }
        statsHtml += '</div>';

        html +=
          '<div class="horse-card' + (selected ? ' selected' : '') + '">' +
          '  <div>' +
          '    <div class="kit-top">' +
          '      <div class="kit-name">' + esc(h.name) + '</div>' +
          '      <span class="rarity-badge" style="color:' + esc(rar.color) + ';border-color:' + esc(rar.color) + '">' + esc(rar.label) + '</span>' +
          '    </div>' +
          '    <div class="kit-desc">' + esc(h.breed) + '</div>' +
          statsHtml +
          '  </div>' +
          '  <div class="card-btn-row">' +
          '    <button class="kit-btn secondary" data-horse-preview="' + esc(h.id) + '">Примерить</button>' +
          '    <button class="kit-btn' + (selected ? ' equipped' : '') + '" data-horse-action="' + esc(h.id) + '">' + esc(actLabel) + '</button>' +
          '  </div>' +
          '</div>';
      }
      listEl.innerHTML = html;

      var prevBtns = listEl.querySelectorAll('[data-horse-preview]');
      for (var p = 0; p < prevBtns.length; p++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            Kokboru.audioEngine.playClick();
            var hid = btn.getAttribute('data-horse-preview');
            var hObj = Kokboru.getHorseById(hid);
            app._previewHorseAndSkin(hObj.baseModel, hObj.defaultSkinId);
          });
        })(prevBtns[p]);
      }

      var actBtns = listEl.querySelectorAll('[data-horse-action]');
      for (var a = 0; a < actBtns.length; a++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            var hid = btn.getAttribute('data-horse-action');
            var hObj = Kokboru.getHorseById(hid);
            if (Kokboru.saveManager.isHorseUnlocked(hid)) {
              Kokboru.audioEngine.playClick();
              save.selectedHorseId = hObj.id;
              save.selectedHorse = hObj.legacyFile;
              save.selectedSkinId = hObj.defaultSkinId;
              Kokboru.saveManager.save();
              app._spawnMenuHorse();
              app._refreshMenuData();
              if (Kokboru.onlineClient) Kokboru.onlineClient.syncAppearance();
            } else if (Kokboru.saveManager.unlockByCurrency('horse', hObj.id, hObj.priceCoins, hObj.priceTulpars)) {
              Kokboru.audioEngine.playPickup();
              save.selectedHorseId = hObj.id;
              save.selectedHorse = hObj.legacyFile;
              save.selectedSkinId = hObj.defaultSkinId;
              Kokboru.saveManager.save();
              app._spawnMenuHorse();
              app._refreshMenuData();
              if (Kokboru.onlineClient) Kokboru.onlineClient.syncAppearance();
            } else {
              Kokboru.audioEngine.playAlert();
            }
          });
        })(actBtns[a]);
      }
    }

    // Comparison box
    var selCmp = document.getElementById('sel-compare-horse');
    var cmpBody = document.getElementById('stable-compare-body');
    var activeHorse = Kokboru.getHorseById(save.selectedHorseId || 'argymak_bay');
    if (selCmp) {
      var opts = '';
      for (var ch = 0; ch < horses.length; ch++) {
        opts += '<option value="' + esc(horses[ch].id) + '"' + (horses[ch].id === self.compareHorseId ? ' selected' : '') + '>' + esc(horses[ch].name) + '</option>';
      }
      selCmp.innerHTML = opts;
    }
    if (cmpBody && activeHorse) {
      var other = Kokboru.getHorseById(self.compareHorseId);
      var keys = [
        ['Скорость', 'speed'],
        ['Ускорение', 'acceleration'],
        ['Выносливость', 'stamina'],
        ['Ловкость', 'agility'],
        ['Устойчивость', 'stability'],
        ['Восстановление', 'staminaRecovery']
      ];
      var cmpHtml = '';
      for (var ck = 0; ck < keys.length; ck++) {
        var kProp = keys[ck][1];
        var v1 = activeHorse.stats[kProp];
        var v2 = other.stats[kProp];
        var diff = v2 - v1;
        var diffColor = diff > 0 ? '#86efac' : (diff < 0 ? '#fca5a5' : '#94a3b8');
        var diffStr = (diff > 0 ? '+' : '') + diff;
        cmpHtml += '<div class="mini-stat-item"><div class="mini-stat-row"><span>' + keys[ck][0] + '</span><b>' + v1 + ' → ' + v2 + ' <span style="color:' + diffColor + '">(' + diffStr + ')</span></b></div></div>';
      }
      cmpBody.innerHTML = cmpHtml;
    }

    // Skins list
    var skinEl = document.getElementById('stable-skin-list');
    if (skinEl) {
      var skHtml = '';
      for (var s = 0; s < skins.length; s++) {
        var sk = skins[s];
        var skUnlocked = Kokboru.saveManager.isSkinUnlocked(sk.id);
        var skSelected = save.selectedSkinId === sk.id;
        var rarMeta = rarityMeta[sk.rarity] || { label: sk.rarity, color: '#94a3b8' };
        var skPrice = sk.priceTulpars > 0 ? (sk.priceTulpars + ' тулп.') : (sk.priceCoins > 0 ? (sk.priceCoins + ' сомов') : 'Базовый');
        var skBtnText = skSelected ? 'Надето' : (skUnlocked ? 'Надеть' : ('Купить (' + skPrice + ')'));

        skHtml +=
          '<div class="horse-card' + (skSelected ? ' selected' : '') + '">' +
          '  <div>' +
          '    <div class="kit-top">' +
          '      <div class="kit-name">' + esc(sk.name) + '</div>' +
          '      <div class="kit-swatches">' +
          '        <span class="kit-swatch" style="background:' + esc(sk.coatHex) + '"></span>' +
          '        <span class="kit-swatch" style="background:' + esc(sk.blanketPrimary) + '"></span>' +
          '      </div>' +
          '    </div>' +
          '    <span class="rarity-badge" style="color:' + esc(rarMeta.color) + ';border-color:' + esc(rarMeta.color) + ';margin:3px 0;">' + esc(rarMeta.label) + '</span>' +
          '    <div class="kit-desc">' + esc(sk.desc) + '</div>' +
          '  </div>' +
          '  <div class="card-btn-row">' +
          '    <button class="kit-btn secondary" data-skin-preview="' + esc(sk.id) + '">Примерить</button>' +
          '    <button class="kit-btn' + (skSelected ? ' equipped' : '') + '" data-skin-action="' + esc(sk.id) + '">' + esc(skBtnText) + '</button>' +
          '  </div>' +
          '</div>';
      }
      skinEl.innerHTML = skHtml;

      var skPrevBtns = skinEl.querySelectorAll('[data-skin-preview]');
      for (var spb = 0; spb < skPrevBtns.length; spb++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            Kokboru.audioEngine.playClick();
            app._previewHorseAndSkin(null, btn.getAttribute('data-skin-preview'));
          });
        })(skPrevBtns[spb]);
      }

      var skActBtns = skinEl.querySelectorAll('[data-skin-action]');
      for (var sab = 0; sab < skActBtns.length; sab++) {
        (function (btn) {
          btn.addEventListener('click', function () {
            var sid = btn.getAttribute('data-skin-action');
            var skinObj = Kokboru.getHorseSkinById(sid);
            if (Kokboru.saveManager.isSkinUnlocked(sid)) {
              Kokboru.audioEngine.playClick();
              save.selectedSkinId = sid;
              Kokboru.saveManager.save();
              app._spawnMenuHorse();
              app._refreshMenuData();
              if (Kokboru.onlineClient) Kokboru.onlineClient.syncAppearance();
            } else if (Kokboru.saveManager.unlockByCurrency('horse_skin', sid, skinObj.priceCoins, skinObj.priceTulpars)) {
              Kokboru.audioEngine.playPickup();
              save.selectedSkinId = sid;
              Kokboru.saveManager.save();
              app._spawnMenuHorse();
              app._refreshMenuData();
              if (Kokboru.onlineClient) Kokboru.onlineClient.syncAppearance();
            } else {
              Kokboru.audioEngine.playAlert();
            }
          });
        })(skActBtns[sab]);
      }
    }
  };

  /* ================= SHOP & LIMITED EDITION & PLAY BILLING ================= */
  MenuUIHelper.prototype._setShopNote = function (msg) {
    var note = document.getElementById('shop-status-note');
    if (!note) return;
    note.textContent = msg;
    note.classList.remove('hidden');
  };

  MenuUIHelper.prototype.bindShopUI = function () {
    var self = this;
    var fBtns = document.querySelectorAll('[data-shop-filter]');
    for (var i = 0; i < fBtns.length; i++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.activeShopFilter = btn.getAttribute('data-shop-filter') || 'all';
          for (var j = 0; j < fBtns.length; j++) {
            fBtns[j].classList.toggle('active', fBtns[j] === btn);
          }
          self.renderShop();
        });
      })(fBtns[i]);
    }

    var btnIap = document.getElementById('btn-query-iap');
    if (btnIap) {
      btnIap.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (!Kokboru.onlineClient) return;
        self._setShopNote('Запрос товаров Google Play Store...');
        Kokboru.onlineClient.queryPlayProducts(['kokboru_tulpar_50', 'kokboru_bundle_limited']).then(function (res) {
          self._renderIapProducts(res);
        });
      });
    }
  };

  MenuUIHelper.prototype._renderIapProducts = function (res) {
    var el = document.getElementById('shop-iap-list');
    if (!el) return;
    if (!res || res.available === false) {
      el.innerHTML = '<div class="data-row"><span>' + esc((res && res.message) || 'Google Play Billing доступен только на Android-устройстве из Play Store.') + '</span></div>';
      return;
    }
    var products = res.products || [];
    if (!products.length) {
      el.innerHTML = '<div class="data-row"><span>Товары Play Billing не настроены в Play Console (ожидаются SKU kokboru_tulpar_50, kokboru_bundle_limited).</span></div>';
      return;
    }
    var html = '';
    for (var i = 0; i < products.length; i++) {
      var p = products[i];
      html +=
        '<div class="data-row">' +
        '  <div><b>' + esc(p.title || p.productId) + '</b><div class="kit-desc">' + esc(p.description || '') + '</div></div>' +
        '  <button class="kit-btn" data-buy-sku="' + esc(p.productId) + '">' + esc(p.price || 'Купить') + '</button>' +
        '</div>';
    }
    el.innerHTML = html;
    var btns = el.querySelectorAll('[data-buy-sku]');
    for (var b = 0; b < btns.length; b++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.onlineClient.launchPlayPurchase(btn.getAttribute('data-buy-sku'));
        });
      })(btns[b]);
    }
  };

  MenuUIHelper.prototype.renderShop = function () {
    var self = this;
    var app = this.app;
    var el = document.getElementById('shop-catalog-list');
    if (!el) return;
    var snapCat = Kokboru.onlineClient && Kokboru.onlineClient.snapshot && Array.isArray(Kokboru.onlineClient.snapshot.catalog) && Kokboru.onlineClient.snapshot.catalog.length
      ? Kokboru.onlineClient.snapshot.catalog
      : (Kokboru.DEFAULT_SHOP_ITEMS || []);
    var rarityMeta = Kokboru.RARITY_META || {};
    var save = Kokboru.saveManager;

    var filtered = [];
    for (var i = 0; i < snapCat.length; i++) {
      var it = snapCat[i];
      if (self.activeShopFilter === 'all' || it.category === self.activeShopFilter || (self.activeShopFilter === 'limited' && it.rarity === 'limited')) {
        filtered.push(it);
      }
    }

    var html = '';
    for (var f = 0; f < filtered.length; f++) {
      var item = filtered[f];
      var rar = rarityMeta[item.rarity] || { label: item.rarity || 'Базовый', color: '#94a3b8' };
      var owned = (item.category === 'horse' && save.isHorseUnlocked(item.itemId)) ||
                  (item.category === 'horse_skin' && save.isSkinUnlocked(item.itemId)) ||
                  (item.category === 'kit' && save.isKitUnlocked(item.itemId));
      var priceLabel = item.tulparPrice > 0
        ? (item.tulparPrice + ' тулпаров')
        : (item.coinPrice > 0 ? (item.coinPrice + ' сомов') : (item.iapSku ? 'Play Store' : 'Бесплатно'));
      var stockLine = (item.rarity === 'limited' && typeof item.limitedTotalStock === 'number')
        ? ('<div class="kit-desc" style="color:#fca5a5;">Тираж: ' + (item.limitedRemainingStock != null ? item.limitedRemainingStock : item.limitedTotalStock) + ' / ' + item.limitedTotalStock + '</div>')
        : '';

      html +=
        '<div class="shop-card">' +
        '  <div>' +
        '    <div class="kit-top">' +
        '      <div class="kit-name">' + esc(item.title) + '</div>' +
        '      <span class="rarity-badge" style="color:' + esc(rar.color) + ';border-color:' + esc(rar.color) + '">' + esc(rar.label) + '</span>' +
        '    </div>' +
        '    <div class="kit-desc">' + esc(item.description || '') + '</div>' +
        stockLine +
        '  </div>' +
        '  <div class="card-btn-row">' +
        (item.category !== 'bundle' ? '<button class="kit-btn secondary" data-shop-preview="' + esc(item.itemId) + '|' + esc(item.category) + '">Примерить 3D</button>' : '') +
        '    <button class="kit-btn' + (owned ? ' equipped' : '') + '" data-shop-buy="' + esc(item.itemId) + '"' + (owned ? ' disabled' : '') + '>' + (owned ? 'В коллекции' : ('Купить · ' + priceLabel)) + '</button>' +
        '  </div>' +
        '</div>';
    }
    el.innerHTML = html || '<div class="status-note">В этой категории сейчас нет товаров.</div>';

    var pBtns = el.querySelectorAll('[data-shop-preview]');
    for (var p = 0; p < pBtns.length; p++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          var parts = btn.getAttribute('data-shop-preview').split('|');
          app._previewCatalogItem(parts[0], parts[1]);
        });
      })(pBtns[p]);
    }

    var bBtns = el.querySelectorAll('[data-shop-buy]');
    for (var b = 0; b < bBtns.length; b++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          var itemId = btn.getAttribute('data-shop-buy');
          var targetItem = null;
          for (var x = 0; x < snapCat.length; x++) {
            if (snapCat[x].itemId === itemId) { targetItem = snapCat[x]; break; }
          }
          if (!targetItem) return;
          if (targetItem.iapSku && !targetItem.coinPrice && !targetItem.tulparPrice) {
            Kokboru.onlineClient.launchPlayPurchase(targetItem.iapSku).then(function (r) {
              self._setShopNote((r && (r.message || r.error)) || 'Инициирована покупка Play Billing.');
            });
            return;
          }
          var currency = targetItem.tulparPrice > 0 ? 'tulpars' : 'coins';
          if (Kokboru.onlineClient && Kokboru.saveManager.data.settings.serverUrl) {
            self._setShopNote('Оформление покупки на сервере...');
            Kokboru.onlineClient.purchaseItemServer(itemId, currency).then(function () {
              Kokboru.audioEngine.playPickup();
              Kokboru.saveManager.unlockByCurrency(targetItem.category, targetItem.itemId, targetItem.coinPrice || 0, targetItem.tulparPrice || 0);
              self._setShopNote('Покупка подтверждена сервером и добавлена в инвентарь!');
              app._refreshMenuData();
            }).catch(function (err) {
              Kokboru.audioEngine.playAlert();
              self._setShopNote('Ошибка сервера: ' + err.message);
            });
          } else if (Kokboru.saveManager.unlockByCurrency(targetItem.category, targetItem.itemId, targetItem.coinPrice || 0, targetItem.tulparPrice || 0)) {
            Kokboru.audioEngine.playPickup();
            self._setShopNote('Добавлено в инвентарь (локальный баланс; укажите URL сервера в «Онлайн» для серверной валидации).');
            app._refreshMenuData();
          } else {
            Kokboru.audioEngine.playAlert();
            self._setShopNote('Недостаточно валюты для покупки.');
          }
        });
      })(bBtns[b]);
    }
  };

  /* ================= INVENTORY ================= */
  MenuUIHelper.prototype.renderInventory = function () {
    var el = document.getElementById('inventory-list');
    if (!el) return;
    var save = Kokboru.saveManager.data;
    var app = this.app;
    var html = '';

    var horses = Kokboru.HORSES_CATALOG || [];
    for (var i = 0; i < horses.length; i++) {
      if (Kokboru.saveManager.isHorseUnlocked(horses[i].id)) {
        var activeH = save.selectedHorseId === horses[i].id;
        html +=
          '<div class="shop-card' + (activeH ? ' selected' : '') + '">' +
          '  <div><div class="kit-name">' + esc(horses[i].name) + '</div><div class="kit-desc">' + esc(horses[i].breed) + '</div></div>' +
          '  <button class="kit-btn' + (activeH ? ' equipped' : '') + '" data-inv-equip="horse|' + esc(horses[i].id) + '">' + (activeH ? 'Выбрано' : 'Выбрать') + '</button>' +
          '</div>';
      }
    }

    var skins = Kokboru.HORSE_SKINS_CATALOG || [];
    for (var s = 0; s < skins.length; s++) {
      if (Kokboru.saveManager.isSkinUnlocked(skins[s].id)) {
        var activeS = save.selectedSkinId === skins[s].id;
        html +=
          '<div class="shop-card' + (activeS ? ' selected' : '') + '">' +
          '  <div><div class="kit-name">' + esc(skins[s].name) + '</div><div class="kit-desc">Окрас и сбруя</div></div>' +
          '  <button class="kit-btn' + (activeS ? ' equipped' : '') + '" data-inv-equip="horse_skin|' + esc(skins[s].id) + '">' + (activeS ? 'Надето' : 'Надеть') + '</button>' +
          '</div>';
      }
    }

    el.innerHTML = html;
    var btns = el.querySelectorAll('[data-inv-equip]');
    for (var b = 0; b < btns.length; b++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          var parts = btn.getAttribute('data-inv-equip').split('|');
          if (parts[0] === 'horse') {
            var hObj = Kokboru.getHorseById(parts[1]);
            save.selectedHorseId = hObj.id;
            save.selectedHorse = hObj.legacyFile;
          } else if (parts[0] === 'horse_skin') {
            save.selectedSkinId = parts[1];
          }
          Kokboru.saveManager.save();
          app._spawnMenuHorse();
          app._refreshMenuData();
        });
      })(btns[b]);
    }
  };

  /* ================= FRIENDS & MATCH INVITES ================= */
  MenuUIHelper.prototype.bindFriendsUI = function () {
    var self = this;
    var btn = document.getElementById('btn-friend-search');
    var inp = document.getElementById('inp-friend-search');
    if (btn && inp) {
      btn.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        var outEl = document.getElementById('friend-search-results');
        if (!Kokboru.onlineClient) return;
        outEl.innerHTML = '<div class="data-row"><span>Поиск...</span></div>';
        Kokboru.onlineClient.searchPlayers(inp.value).then(function (res) {
          if (!res || !res.ok) {
            outEl.innerHTML = '<div class="data-row"><span>' + esc((res && res.error) || 'Нет результатов') + '</span></div>';
            return;
          }
          var players = res.players || [];
          if (!players.length) {
            outEl.innerHTML = '<div class="data-row"><span>Игроки с таким ником не найдены.</span></div>';
            return;
          }
          var html = '';
          for (var i = 0; i < players.length; i++) {
            var pl = players[i];
            var targetId = pl.userId || pl.uid || '';
            html +=
              '<div class="data-row">' +
              '  <span><b>' + esc(pl.nickname || targetId) + '</b> · Рейтинг ' + (pl.rating || 1000) + '</span>' +
              '  <button class="kit-btn" data-add-friend="' + esc(targetId) + '" data-add-name="' + esc(pl.nickname || '') + '">Добавить</button>' +
              '</div>';
          }
          outEl.innerHTML = html;
          var adds = outEl.querySelectorAll('[data-add-friend]');
          for (var a = 0; a < adds.length; a++) {
            (function (ab) {
              ab.addEventListener('click', function () {
                Kokboru.onlineClient.sendFriendRequest(ab.getAttribute('data-add-friend'), ab.getAttribute('data-add-name')).then(function (r) {
                  ab.textContent = r && r.ok ? 'Запрос отправлен ✓' : (r && r.error ? r.error : 'Ошибка');
                  ab.disabled = true;
                });
              });
            })(adds[a]);
          }
        });
      });
    }
  };

  MenuUIHelper.prototype.renderFriends = function () {
    var snap = Kokboru.onlineClient && Kokboru.onlineClient.snapshot;
    var invEl = document.getElementById('match-invites-list');
    var frEl = document.getElementById('friends-list');
    var invites = (snap && snap.invites) || [];
    var friends = (snap && snap.friends) || [];

    if (invEl) {
      if (!invites.length) {
        invEl.innerHTML = '<div class="data-row"><span>Нет активных приглашений в матч.</span></div>';
      } else {
        var iHtml = '';
        for (var i = 0; i < invites.length; i++) {
          var inv = invites[i];
          var invId = inv.id || inv.inviteId || '';
          iHtml +=
            '<div class="data-row">' +
            '  <span>Приглашение от <b>' + esc(inv.fromNickname || 'игрока') + '</b> в комнату <b>' + esc(inv.roomCode || inv.roomId) + '</b> (' + esc(inv.mode || 'friends') + ')</span>' +
            '  <div style="display:flex;gap:5px;">' +
            '    <button class="kit-btn" data-inv-acc="' + esc(invId) + '">Принять</button>' +
            '    <button class="kit-btn secondary" data-inv-dec="' + esc(invId) + '">Отклонить</button>' +
            '  </div>' +
            '</div>';
        }
        invEl.innerHTML = iHtml;
        var accs = invEl.querySelectorAll('[data-inv-acc]');
        for (var a = 0; a < accs.length; a++) {
          accs[a].addEventListener('click', function () { Kokboru.onlineClient.respondInvite(this.getAttribute('data-inv-acc'), true); });
        }
        var decs = invEl.querySelectorAll('[data-inv-dec]');
        for (var d = 0; d < decs.length; d++) {
          decs[d].addEventListener('click', function () { Kokboru.onlineClient.respondInvite(this.getAttribute('data-inv-dec'), false); });
        }
      }
    }

    if (frEl) {
      if (!friends.length) {
        frEl.innerHTML = '<div class="data-row"><span>Список друзей пуст — найдите соперников по нику выше.</span></div>';
      } else {
        var fHtml = '';
        for (var f = 0; f < friends.length; f++) {
          var fr = friends[f];
          fHtml +=
            '<div class="data-row">' +
            '  <span><b>' + esc(fr.friendNickname || fr.friendUid) + '</b> · ' + esc(fr.status || 'accepted') + '</span>' +
            (this.currentOnlineRoom ? '<button class="kit-btn" data-inv-friend="' + esc(fr.friendUid) + '">Позвать в комнату</button>' : '') +
            '</div>';
        }
        frEl.innerHTML = fHtml;
        var invBtns = frEl.querySelectorAll('[data-inv-friend]');
        for (var ib = 0; ib < invBtns.length; ib++) {
          (function (btn) {
            btn.addEventListener('click', function () {
              Kokboru.onlineClient.sendRoomInvite(btn.getAttribute('data-inv-friend'), self.currentOnlineRoom.roomId, self.currentOnlineRoom.roomCode, self.activeOnlineMode).then(function () {
                btn.textContent = 'Приглашён ✓';
              });
            });
          })(invBtns[ib]);
        }
      }
    }
  };

  /* ================= ONLINE MULTIPLAYER ================= */
  MenuUIHelper.prototype.bindOnlineUI = function () {
    var self = this;
    var inpUrl = document.getElementById('inp-server-url');
    if (inpUrl) {
      inpUrl.value = Kokboru.onlineClient ? Kokboru.onlineClient.getServerUrl() : '';
      inpUrl.addEventListener('change', function () {
        if (Kokboru.onlineClient) Kokboru.onlineClient.setServerUrl(inpUrl.value);
      });
    }

    var mBtns = document.querySelectorAll('[data-online-mode]');
    for (var i = 0; i < mBtns.length; i++) {
      (function (btn) {
        btn.addEventListener('click', function () {
          Kokboru.audioEngine.playClick();
          self.activeOnlineMode = btn.getAttribute('data-online-mode') || 'quick';
          for (var j = 0; j < mBtns.length; j++) mBtns[j].classList.toggle('active', mBtns[j] === btn);
        });
      })(mBtns[i]);
    }

    var stBox = document.getElementById('online-server-status');
    var setSt = function (msg) { if (stBox) stBox.textContent = msg; };

    var btnHealth = document.getElementById('btn-test-server');
    if (btnHealth) {
      btnHealth.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (inpUrl && Kokboru.onlineClient) Kokboru.onlineClient.setServerUrl(inpUrl.value);
        var t0 = Date.now();
        setSt('Подключение к ' + Kokboru.onlineClient.getServerUrl() + '...');
        fetch(Kokboru.onlineClient.getServerUrl() + '/api/health')
          .then(function (r) { return r.json(); })
          .then(function (h) {
            setSt('Сервер онлайн (' + (Date.now() - t0) + ' мс) • Игровой протокол ' + (h.gameServer || 'Colyseus'));
          })
          .catch(function (e) {
            setSt('Сервер недоступен: ' + e.message + '. Проверьте Cloud Run / VPS URL.');
          });
      });
    }

    var onJoinResult = function (res) {
      self.currentOnlineRoom = res;
      var box = document.getElementById('online-room-box');
      if (box) {
        box.classList.remove('hidden');
        box.innerHTML =
          '<div><b>Комната готова:</b> код <span style="color:var(--brass-bright);font-weight:900;">' + esc(res.roomCode || res.roomId) + '</span></div>' +
          '<div class="kit-desc" style="margin:4px 0;">Режим: ' + esc(res.mode || self.activeOnlineMode) + ' · ID: ' + esc(res.roomId) + '</div>' +
          '<button id="btn-launch-online-3d" class="btn-primary-cta">Войти в 3D-арену онлайна</button>';
        var launchBtn = document.getElementById('btn-launch-online-3d');
        if (launchBtn) {
          launchBtn.addEventListener('click', function () {
            self.app.startMatch({ practice: false, onlineRoom: res });
          });
        }
      }
      setSt('Комната ' + (res.roomCode || res.roomId) + ' подключена!');
      self.renderFriends();
    };

    var btnQuick = document.getElementById('btn-online-quick');
    if (btnQuick) {
      btnQuick.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (inpUrl && Kokboru.onlineClient) Kokboru.onlineClient.setServerUrl(inpUrl.value);
        setSt('Поиск активной комнаты...');
        Kokboru.onlineClient.quickMatch({
          mode: self.activeOnlineMode,
          format: Kokboru.saveManager.data.matchFormat,
          stadium: Kokboru.saveManager.data.selectedStadium
        }).then(onJoinResult).catch(function (e) { setSt('Ошибка матчмейкинга: ' + e.message); });
      });
    }

    var btnCreate = document.getElementById('btn-online-create');
    if (btnCreate) {
      btnCreate.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (inpUrl && Kokboru.onlineClient) Kokboru.onlineClient.setServerUrl(inpUrl.value);
        setSt('Создание комнаты...');
        Kokboru.onlineClient.createMatchRoom({
          mode: self.activeOnlineMode,
          format: Kokboru.saveManager.data.matchFormat,
          stadium: Kokboru.saveManager.data.selectedStadium,
          privateRoom: self.activeOnlineMode === 'friends'
        }).then(onJoinResult).catch(function (e) { setSt('Ошибка создания комнаты: ' + e.message); });
      });
    }

    var btnCode = document.getElementById('btn-online-join-code');
    var inpCode = document.getElementById('inp-room-code');
    if (btnCode && inpCode) {
      btnCode.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        setSt('Вход по коду...');
        Kokboru.onlineClient.joinByCode(inpCode.value).then(onJoinResult).catch(function (e) { setSt('Ошибка входа: ' + e.message); });
      });
    }
  };

  /* ================= PROFILE & HISTORY ================= */
  MenuUIHelper.prototype.bindProfileUI = function () {
    var btnOut = document.getElementById('btn-signout-google');
    if (btnOut) {
      btnOut.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (Kokboru.onlineClient) Kokboru.onlineClient.signOut();
      });
    }
  };

  MenuUIHelper.prototype.renderProfile = function () {
    var sumEl = document.getElementById('profile-summary-box');
    var histEl = document.getElementById('profile-matches-list');
    var snap = Kokboru.onlineClient && Kokboru.onlineClient.snapshot;
    var prof = snap && snap.profile;
    var auth = Kokboru.onlineClient && Kokboru.onlineClient.authUser;
    var d = Kokboru.saveManager.data;

    if (sumEl) {
      sumEl.innerHTML =
        '<div><b>' + esc((prof && prof.nickname) || (auth && auth.displayName) || d.playerName) + '</b></div>' +
        '<div class="kit-desc">' + esc((auth && auth.email) || 'Локальный режим / Веб-профиль') + ' · Ранг: ' + esc((prof && prof.rankTier) || 'Новичок') + ' · Рейтинг: ' + ((prof && prof.rating) || 1000) + '</div>' +
        '<div class="kit-desc">Матчей: ' + d.matchesPlayed + ' · Побед: ' + d.matchesWon + ' · Голов: ' + d.goalsScored + '</div>';
    }
    if (histEl) {
      var matches = (snap && (snap.matchHistory || snap.matches)) || [];
      if (!matches.length) {
        histEl.innerHTML = '<div class="data-row"><span>История онлайн-матчей пуста.</span></div>';
      } else {
        var html = '';
        for (var i = 0; i < matches.length; i++) {
          var m = matches[i];
          var bSc = m.blueScore != null ? m.blueScore : (m.scoreBlue || 0);
          var rSc = m.redScore != null ? m.redScore : (m.scoreRed || 0);
          html += '<div class="data-row"><span><b>' + esc(m.mode || 'match') + '</b> · ' + esc(m.stadiumId || m.stadium || 'national') + '</span><b>' + bSc + ' : ' + rSc + '</b></div>';
        }
        histEl.innerHTML = html;
      }
    }
  };

  /* ================= UNCAPPED ASSET DOWNLOADER ================= */
  MenuUIHelper.prototype.bindResourceManagerUI = function () {
    var btnCheck = document.getElementById('btn-check-assets');
    var btnLimits = document.getElementById('btn-check-limits');
    var st = document.getElementById('asset-manager-status');
    var listEl = document.getElementById('asset-packs-list');

    if (btnLimits) {
      btnLimits.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (st) st.textContent = 'Запрос фактических лимитов платформы...';
        Kokboru.onlineClient.fetchAssetLimits().then(function (lim) {
          if (!st) return;
          st.textContent = 'Искусственных лимитов в приложении НЕТ. ' +
            'Тариф Spark: 5 ГБ Storage (1 ГБ/день). Blaze: по объёму (~$0.026/ГБ/мес + $0.12/ГБ трафик). ' +
            'Cloud Run HTTPS: до 32 МБ на запрос — обходится чанковой передачей (Range).';
          if (lim && lim.notes && listEl) {
            listEl.innerHTML = lim.notes.map(function (n) {
              return '<div class="data-row"><span>' + esc(n) + '</span></div>';
            }).join('');
          }
        }).catch(function (e) {
          if (st) st.textContent = 'Ошибка запроса лимитов: ' + e.message;
        });
      });
    }

    if (btnCheck) {
      btnCheck.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        if (st) st.textContent = 'Проверка дифф-обновлений пакетов...';
        Kokboru.onlineClient.checkAssetUpdates({}).then(function (res) {
          var toDl = (res && res.toDownload) || [];
          if (st) st.textContent = 'Пакетов к обновлению: ' + toDl.length + '. Неизменённые пакеты пропускаются автоматически.';
          if (!listEl) return;
          if (!toDl.length) {
            listEl.innerHTML = '<div class="data-row"><span>Все пакеты актуальны.</span></div>';
            return;
          }
          listEl.innerHTML = toDl.map(function (p, idx) {
            var mb = ((p.totalSizeBytes || 0) / (1024 * 1024)).toFixed(1);
            return '<div class="data-row"><span><b>' + esc(p.title || p.packId) + '</b> (' + mb + ' МБ)</span>' +
              '<button class="kit-btn" data-dl-idx="' + idx + '">Скачать (Range)</button></div>';
          }).join('');
          var dlBtns = listEl.querySelectorAll('[data-dl-idx]');
          for (var i = 0; i < dlBtns.length; i++) {
            (function (btn) {
              btn.addEventListener('click', function () {
                var pack = toDl[parseInt(btn.getAttribute('data-dl-idx'), 10)];
                if (pack) Kokboru.onlineClient.downloadPack(pack);
              });
            })(dlBtns[i]);
          }
        }).catch(function (e) {
          if (st) st.textContent = 'Сервер ресурсов не отвечает: ' + e.message;
        });
      });
    }
  };

  /* ================= HUD DRAG LAYOUT EDITOR ================= */
  MenuUIHelper.prototype.bindHudLayoutEditor = function () {
    var self = this;
    var app = this.app;
    var modal = document.getElementById('hud-layout-modal');
    var hudRoot = document.getElementById('hud-root');
    var menuRoot = document.getElementById('menu-root');
    var joy = document.getElementById('joy-zone');
    var act = document.getElementById('action-cluster');

    function enterEditor() {
      if (!modal || !hudRoot || !menuRoot) return;
      menuRoot.classList.add('hidden');
      hudRoot.classList.remove('hidden');
      modal.classList.remove('hidden');
      if (joy) joy.classList.add('hud-editing');
      if (act) act.classList.add('hud-editing');
      app.matchManager.controls.applyHudLayout();
      self._attachDragHandlers(joy, 'joy');
      self._attachDragHandlers(act, 'act');
    }

    function exitEditor(saveChanges) {
      if (saveChanges) Kokboru.saveManager.save();
      if (joy) joy.classList.remove('hud-editing');
      if (act) act.classList.remove('hud-editing');
      if (modal) modal.classList.add('hidden');
      if (hudRoot) hudRoot.classList.add('hidden');
      if (menuRoot) menuRoot.classList.remove('hidden');
    }

    var btnOpen = document.getElementById('btn-edit-hud-layout');
    if (btnOpen) {
      btnOpen.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        enterEditor();
      });
    }

    var btnReset = document.getElementById('btn-hud-layout-reset');
    if (btnReset) {
      btnReset.addEventListener('click', function () {
        Kokboru.audioEngine.playClick();
        Kokboru.saveManager.data.settings.hudOffsets = {};
        Kokboru.saveManager.save();
        app.matchManager.controls.applyHudLayout();
      });
    }

    var btnDone = document.getElementById('btn-hud-layout-done');
    if (btnDone) {
      btnDone.addEventListener('click', function () {
        Kokboru.audioEngine.playPickup();
        exitEditor(true);
      });
    }
  };

  MenuUIHelper.prototype._attachDragHandlers = function (el, key) {
    if (!el || el.dataset.dragBound === '1') return;
    el.dataset.dragBound = '1';
    var app = this.app;
    var dragging = false;
    var startX = 0, startY = 0, baseX = 0, baseY = 0;

    function getOffsets() {
      var st = Kokboru.saveManager.data.settings;
      if (!st.hudOffsets) st.hudOffsets = {};
      if (!st.hudOffsets[key]) st.hudOffsets[key] = { x: 0, y: 0 };
      return st.hudOffsets[key];
    }

    function onStart(cx, cy) {
      if (!el.classList.contains('hud-editing')) return false;
      dragging = true;
      startX = cx; startY = cy;
      var cur = getOffsets();
      baseX = cur.x; baseY = cur.y;
      return true;
    }

    function onMove(cx, cy) {
      if (!dragging) return;
      var cur = getOffsets();
      cur.x = Math.max(-160, Math.min(160, Math.round(baseX + (cx - startX))));
      cur.y = Math.max(-140, Math.min(80, Math.round(baseY + (cy - startY))));
      app.matchManager.controls.applyHudLayout();
    }

    function onEnd() { dragging = false; }

    el.addEventListener('touchstart', function (e) {
      if (!el.classList.contains('hud-editing')) return;
      e.preventDefault(); e.stopPropagation();
      var t = e.changedTouches[0];
      onStart(t.clientX, t.clientY);
    }, { passive: false });

    el.addEventListener('touchmove', function (e) {
      if (!dragging) return;
      e.preventDefault(); e.stopPropagation();
      var t = e.changedTouches[0];
      onMove(t.clientX, t.clientY);
    }, { passive: false });

    el.addEventListener('touchend', onEnd);
    el.addEventListener('touchcancel', onEnd);
    el.addEventListener('mousedown', function (e) {
      if (onStart(e.clientX, e.clientY)) { e.preventDefault(); e.stopPropagation(); }
    });
    global.addEventListener('mousemove', function (e) { onMove(e.clientX, e.clientY); });
    global.addEventListener('mouseup', onEnd);
  };

  Kokboru.MenuUIHelper = MenuUIHelper;
})(window);
