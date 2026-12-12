(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var EQUIPMENT_KITS = [
    // Национальные комплекты Кыргызстана
    {
      id: 'nat_red_white',
      category: 'national',
      name: 'Ала-Тоо (Красно-белая)',
      desc: 'Традиционные цвета сборной Кыргызстана с золотой вышивкой оюу.',
      price: 0,
      primary: '#b91c1c',
      secondary: '#f8fafc',
      vest: '#7f1d1d',
      pants: '#171c26',
      boots: '#24140a',
      gloves: '#18181b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'nat_red_pro',
      category: 'national',
      name: 'Ак Шумкар (Красная)',
      desc: 'Насыщенная алая форма с золотым кантом и защитным жилетом.',
      price: 0,
      primary: '#dc2626',
      secondary: '#facc15',
      vest: '#450a0a',
      pants: '#141418',
      boots: '#22130b',
      gloves: '#18181b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'nat_black_gold',
      category: 'national',
      name: 'Манас Элита (Чёрно-золотая)',
      desc: 'Элитный тёмно-графитовый комплект с латунным орнаментом.',
      price: 950,
      primary: '#18181b',
      secondary: '#eab308',
      vest: '#27272a',
      pants: '#09090b',
      boots: '#1c1917',
      gloves: '#09090b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'nat_white_sky',
      category: 'national',
      name: 'Түндүк (Бело-небесная)',
      desc: 'Светлая турнирная экипировка с горно-небесным поясом.',
      price: 800,
      primary: '#e2e8f0',
      secondary: '#0284c7',
      vest: '#1e3a8a',
      pants: '#0f172a',
      boots: '#2a1a10',
      gloves: '#1e293b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'nat_festive',
      category: 'national',
      name: 'Нооруз (Праздничная)',
      desc: 'Бордово-бирюзовая парадная форма с национальным узором.',
      price: 1100,
      primary: '#881337',
      secondary: '#f59e0b',
      vest: '#0f766e',
      pants: '#1c1917',
      boots: '#361f12',
      gloves: '#292524',
      hasJacket: true,
      hasArmor: false,
      ornament: true
    },
    {
      id: 'nat_nomad',
      category: 'national',
      name: 'Көчмөндөр (Турнирная)',
      desc: 'Облегчённый боевой комплект для скоростного галопа.',
      price: 1300,
      primary: '#1e3a8a',
      secondary: '#facc15',
      vest: '#7c2d12',
      pants: '#162032',
      boots: '#24140a',
      gloves: '#111827',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },

    // Клубные комплекты регионов
    {
      id: 'club_bishkek',
      category: 'club',
      name: 'Клуб «Бишкек»',
      desc: 'Столичная сине-золотая форма с усиленной защитой корпуса.',
      price: 0,
      primary: '#1d4ed8',
      secondary: '#facc15',
      vest: '#0f172a',
      pants: '#172030',
      boots: '#22130b',
      gloves: '#111827',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'club_osh',
      category: 'club',
      name: 'Клуб «Ош»',
      desc: 'Южный огненно-рубиновый комплект с медной отделкой.',
      price: 0,
      primary: '#be123c',
      secondary: '#fbbf24',
      vest: '#3b0764',
      pants: '#18181b',
      boots: '#26150b',
      gloves: '#1f2937',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'club_talas',
      category: 'club',
      name: 'Клуб «Талас»',
      desc: 'Изумрудно-золотая форма долины Манаса.',
      price: 650,
      primary: '#047857',
      secondary: '#fde047',
      vest: '#064e3b',
      pants: '#111827',
      boots: '#2a1a10',
      gloves: '#18181b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'club_issykkul',
      category: 'club',
      name: 'Клуб «Ысык-Көл»',
      desc: 'Глубокий озёрный лазурный оттенок с серебристой вышивкой.',
      price: 700,
      primary: '#0369a1',
      secondary: '#e2e8f0',
      vest: '#0c4a6e',
      pants: '#0f172a',
      boots: '#1e1b18',
      gloves: '#0f172a',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'club_naryn',
      category: 'club',
      name: 'Клуб «Нарын»',
      desc: 'Утеплённый горный комплект тёмно-янтарного оттенка.',
      price: 700,
      primary: '#92400e',
      secondary: '#fef08a',
      vest: '#451a03',
      pants: '#1c1917',
      boots: '#29170b',
      gloves: '#1c1917',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },

    // Исторические комплекты
    {
      id: 'hist_baatyr',
      category: 'historical',
      name: 'Эпос «Баатыр»',
      desc: 'Исторический чапан с бронзовым поясом кемер и орнаментом.',
      price: 1500,
      primary: '#7f1d1d',
      secondary: '#d97706',
      vest: '#451a03',
      pants: '#292524',
      boots: '#3b2010',
      gloves: '#291d14',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    },
    {
      id: 'hist_bars',
      category: 'historical',
      name: '«Степной Барс»',
      desc: 'Серебристо-сланцевая экипировка горных всадников.',
      price: 1400,
      primary: '#334155',
      secondary: '#cbd5e1',
      vest: '#1e293b',
      pants: '#0f172a',
      boots: '#1c1917',
      gloves: '#1e293b',
      hasJacket: true,
      hasArmor: true,
      ornament: true
    }
  ];

  function KitSystem() {
    this._bodyTexCache = {};
    this._beltTexCache = {};
    this._kyrgyzHeadTex = null;
  }

  KitSystem.prototype.getAllKits = function () {
    var list = EQUIPMENT_KITS.slice();
    var eq = Kokboru.saveManager && Kokboru.saveManager.data.equipment;
    if (eq && Array.isArray(eq.customKits)) {
      for (var i = 0; i < eq.customKits.length; i++) {
        var c = eq.customKits[i];
        list.push({
          id: c.id || 'custom_1',
          category: 'custom',
          name: c.name || 'Мой дизайн',
          desc: 'Пользовательская форма: свой цвет, жилет, защита и номер.',
          price: 0,
          primary: c.primary || '#1d4ed8',
          secondary: c.secondary || '#facc15',
          vest: c.vest || '#111827',
          pants: c.pants || '#1e293b',
          boots: c.boots || '#2b180c',
          gloves: c.gloves || '#111827',
          hasJacket: c.hasJacket !== false,
          hasArmor: c.hasArmor !== false,
          ornament: c.ornament !== false
        });
      }
    }
    return list;
  };

  KitSystem.prototype.getKitById = function (id) {
    var all = this.getAllKits();
    for (var i = 0; i < all.length; i++) {
      if (all[i].id === id) return all[i];
    }
    return all[0];
  };

  KitSystem.prototype.getKitsByCategory = function (cat) {
    var all = this.getAllKits();
    var out = [];
    for (var i = 0; i < all.length; i++) {
      if (all[i].category === cat) out.push(all[i]);
    }
    return out;
  };

  function drawKyrgyzOyuRow(ctx, x0, x1, y, amp, color, lw) {
    ctx.strokeStyle = color;
    ctx.lineWidth = lw || 3;
    for (var x = x0; x <= x1; x += amp * 2.2) {
      ctx.beginPath();
      ctx.moveTo(x - amp, y);
      ctx.lineTo(x, y - amp * 0.72);
      ctx.lineTo(x + amp, y);
      ctx.lineTo(x, y + amp * 0.72);
      ctx.closePath();
      ctx.stroke();
    }
  }

  function drawTundukBadge(ctx, cx, cy, r, ringColor, bgColor) {
    ctx.save();
    ctx.translate(cx, cy);
    ctx.fillStyle = bgColor || '#7f1d1d';
    ctx.beginPath();
    ctx.arc(0, 0, r, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = ringColor || '#facc15';
    ctx.lineWidth = Math.max(2, r * 0.14);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(-r * 0.65, -r * 0.25); ctx.quadraticCurveTo(0, r * 0.2, r * 0.65, -r * 0.25);
    ctx.moveTo(-r * 0.65, r * 0.25); ctx.quadraticCurveTo(0, -r * 0.2, r * 0.65, r * 0.25);
    ctx.moveTo(-r * 0.25, -r * 0.65); ctx.quadraticCurveTo(r * 0.2, 0, -r * 0.25, r * 0.65);
    ctx.moveTo(r * 0.25, -r * 0.65); ctx.quadraticCurveTo(-r * 0.2, 0, r * 0.25, r * 0.65);
    ctx.stroke();
    ctx.restore();
  }

  // Exact UV-mapped 1024x1024 Kok-Boru uniform texture for m003_body (flipY = false)
  KitSystem.prototype.makeKokboruBodyTexture = function (kit, riderNum, riderTag) {
    var numStr = String(riderNum || 7);
    var tagStr = String(riderTag || 'КЫРГЫЗ').toUpperCase().slice(0, 10);
    var cacheKey = [
      kit.primary, kit.secondary, kit.vest, kit.pants, kit.boots, kit.gloves,
      kit.hasArmor ? 1 : 0, kit.ornament ? 1 : 0, numStr, tagStr
    ].join('|');
    if (this._bodyTexCache[cacheKey]) return this._bodyTexCache[cacheKey];

    var c = document.createElement('canvas');
    c.width = 1024;
    c.height = 1024;
    var ctx = c.getContext('2d');

    // Base fill matches riding pants so UV seams stay clean
    ctx.fillStyle = kit.pants || '#171c26';
    ctx.fillRect(0, 0, 1024, 1024);

    // 1. Equestrian riding breeches (y: 0..275 on left & right UV blocks)
    ctx.fillStyle = kit.pants || '#171c26';
    ctx.fillRect(0, 0, 326, 278);
    ctx.fillRect(694, 0, 330, 278);
    // Subtle woven fabric creases
    ctx.strokeStyle = 'rgba(255,255,255,0.05)';
    ctx.lineWidth = 2;
    for (var px = 20; px < 320; px += 26) {
      ctx.beginPath(); ctx.moveTo(px, 6); ctx.lineTo(px + 4, 270); ctx.stroke();
      ctx.beginPath(); ctx.moveTo(1024 - px, 6); ctx.lineTo(1020 - px, 270); ctx.stroke();
    }
    // Team outer leg stripe (лампасы)
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(150, 8, 12, 260);
    ctx.fillRect(862, 8, 12, 260);

    // 2. High leather Kok-Boru riding boots (calves y: 266..415 + shoe blocks)
    var bootCol = kit.boots || '#24140a';
    ctx.fillStyle = bootCol;
    ctx.fillRect(0, 266, 326, 150);
    ctx.fillRect(694, 266, 330, 150);
    // Top boot cuff trim
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(0, 266, 326, 11);
    ctx.fillRect(694, 266, 330, 11);
    // Shoe/foot UV islands (avoiding hand corners x<206 / x>815 below y=880)
    ctx.fillStyle = bootCol;
    ctx.fillRect(206, 695, 148, 329);
    ctx.fillRect(612, 695, 202, 329);
    ctx.fillStyle = '#111111';
    ctx.fillRect(206, 985, 148, 39);
    ctx.fillRect(612, 985, 202, 39);

    // 3. Long Kok-Boru jersey sleeves (y: 415..885 on left & right UV blocks)
    ctx.fillStyle = kit.primary;
    ctx.fillRect(0, 415, 322, 470);
    ctx.fillRect(694, 415, 330, 470);
    // Shoulder cap reinforcement & stripe
    ctx.fillStyle = kit.vest || kit.primary;
    ctx.fillRect(0, 415, 322, 92);
    ctx.fillRect(694, 415, 330, 92);
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(0, 505, 322, 10);
    ctx.fillRect(694, 505, 330, 10);
    // Sleeve cuff ornament
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(0, 845, 322, 16);
    ctx.fillRect(694, 845, 330, 16);
    if (kit.ornament) {
      drawKyrgyzOyuRow(ctx, 18, 305, 830, 12, kit.secondary, 3);
      drawKyrgyzOyuRow(ctx, 710, 1005, 830, 12, kit.secondary, 3);
    }

    // 4. Reinforced leather Kok-Boru riding gloves (y: 885..1024 on outer corners)
    ctx.fillStyle = kit.gloves || '#18181b';
    ctx.fillRect(0, 885, 206, 139);
    ctx.fillRect(814, 885, 210, 139);
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(0, 885, 206, 9);
    ctx.fillRect(814, 885, 210, 9);

    // 5. Central torso jersey (Back y: 80..505, Chest y: 505..915)
    ctx.fillStyle = kit.primary;
    ctx.fillRect(324, 80, 368, 835);

    // Subtle athletic fabric ribs
    ctx.strokeStyle = 'rgba(0,0,0,0.12)';
    ctx.lineWidth = 2;
    for (var ty = 95; ty < 900; ty += 14) {
      ctx.beginPath(); ctx.moveTo(328, ty); ctx.lineTo(688, ty); ctx.stroke();
    }

    // --- BACK TORSO (y: 95..445; flipped -1,-1 around (512, 240)) ---
    if (kit.hasArmor) {
      ctx.fillStyle = kit.vest || '#111827';
      ctx.fillRect(374, 128, 276, 206);
      ctx.strokeStyle = kit.secondary;
      ctx.lineWidth = 3;
      ctx.strokeRect(374, 128, 276, 206);
    }
    ctx.save();
    ctx.translate(512, 232);
    ctx.scale(-1, -1);
    if (kit.ornament) {
      drawKyrgyzOyuRow(ctx, -155, 155, 114, 14, kit.secondary, 3.2);
    }
    ctx.fillStyle = kit.secondary;
    ctx.font = 'bold 28px Roboto, sans-serif';
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';
    ctx.fillText(tagStr, 0, -68);

    ctx.fillStyle = '#ffffff';
    ctx.strokeStyle = 'rgba(0,0,0,0.65)';
    ctx.lineWidth = 7;
    ctx.font = '900 114px Roboto, sans-serif';
    ctx.strokeText(numStr, 0, 14);
    ctx.fillText(numStr, 0, 14);
    ctx.restore();

    // --- CHEST / FRONT TORSO (y: 530..845; upright) ---
    // Neck collar ring around (512, 542)
    ctx.fillStyle = '#111827';
    ctx.beginPath();
    ctx.ellipse(512, 535, 58, 42, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.strokeStyle = kit.secondary;
    ctx.lineWidth = 7;
    ctx.stroke();

    // Protective Kok-Boru padded vest front panel
    if (kit.hasArmor) {
      ctx.fillStyle = kit.vest || '#111827';
      ctx.fillRect(374, 608, 276, 194);
      ctx.strokeStyle = kit.secondary;
      ctx.lineWidth = 3;
      ctx.strokeRect(374, 608, 276, 194);
      // Quilted stitching channels
      ctx.strokeStyle = 'rgba(255,255,255,0.14)';
      ctx.lineWidth = 2;
      for (var qx = 418; qx <= 606; qx += 46) {
        ctx.beginPath(); ctx.moveTo(qx, 612); ctx.lineTo(qx, 798); ctx.stroke();
      }
    }

    // Chest Kyrgyz ornament band & left-chest Tunduk crest
    if (kit.ornament) {
      drawKyrgyzOyuRow(ctx, 360, 660, 772, 13, kit.secondary, 3);
    }
    drawTundukBadge(ctx, 574, 648, 26, kit.secondary, kit.primary);

    var tex = new global.THREE.CanvasTexture(c);
    tex.flipY = false;
    tex.encoding = global.THREE.sRGBEncoding;
    tex.anisotropy = 4;
    this._bodyTexCache[cacheKey] = tex;
    return tex;
  };

  // Transform European head color texture into natural Kyrgyz complexion, raven-black hair & dark eyes
  KitSystem.prototype.makeKyrgyzHeadTexture = function (origTex) {
    if (this._kyrgyzHeadTex) return this._kyrgyzHeadTex;
    var THREE = global.THREE;
    if (!origTex || !origTex.image) return origTex;

    try {
      var img = origTex.image;
      var w = 512;
      var h = 512;
      var c = document.createElement('canvas');
      c.width = w;
      c.height = h;
      var ctx = c.getContext('2d');
      ctx.drawImage(img, 0, 0, w, h);

      var imData = ctx.getImageData(0, 0, w, h);
      var d = imData.data;
      for (var y = 0; y < h; y++) {
        for (var x = 0; x < w; x++) {
          var idx = (y * w + x) * 4;
          var r = d[idx], g = d[idx + 1], b = d[idx + 2];
          if (r + g + b < 12) continue;

          // Side/scalp hair zones -> raven-black Kyrgyz hair
          var inHairSide = (x < 124 || x > 388) && y < 265;
          var inHairCrown = y < 96;
          if (inHairSide || inHairCrown) {
            d[idx] = Math.round(r * 0.34);
            d[idx + 1] = Math.round(g * 0.34);
            d[idx + 2] = Math.round(b * 0.38);
          } else if (y < 410 && x >= 115 && x <= 397) {
            // Warm steppe olive-tan skin tone (remove pink tint)
            d[idx] = Math.min(255, Math.round(r * 0.90));
            d[idx + 1] = Math.min(255, Math.round(g * 0.85));
            d[idx + 2] = Math.min(255, Math.round(b * 0.72));
          }
        }
      }
      ctx.putImageData(imData, 0, 0);

      // Deep dark-brown/black Kyrgyz iris & pupil (measured center (266, 958) -> (133, 479) in 512x512)
      ctx.fillStyle = '#1c110b';
      ctx.beginPath();
      ctx.arc(133, 479, 13, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = '#070505';
      ctx.beginPath();
      ctx.arc(133, 479, 6.5, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = 'rgba(255,255,255,0.75)';
      ctx.beginPath();
      ctx.arc(136, 476, 2.0, 0, Math.PI * 2);
      ctx.fill();

      var tex = new THREE.CanvasTexture(c);
      tex.flipY = false;
      tex.encoding = THREE.sRGBEncoding;
      tex.anisotropy = 4;
      this._kyrgyzHeadTex = tex;
      return tex;
    } catch (e) {
      return origTex;
    }
  };

  KitSystem.prototype.makeOrnamentBeltTexture = function (kit) {
    var key = 'belt|' + kit.primary + '|' + kit.secondary;
    if (this._beltTexCache[key]) return this._beltTexCache[key];

    var c = document.createElement('canvas');
    c.width = 256;
    c.height = 64;
    var ctx = c.getContext('2d');
    ctx.fillStyle = kit.boots || '#24140a';
    ctx.fillRect(0, 0, 256, 64);
    ctx.fillStyle = kit.secondary;
    ctx.fillRect(0, 0, 256, 7);
    ctx.fillRect(0, 57, 256, 7);
    if (kit.ornament !== false) {
      drawKyrgyzOyuRow(ctx, 16, 240, 32, 11, kit.secondary, 3);
    }
    var tex = new global.THREE.CanvasTexture(c);
    tex.wrapS = global.THREE.RepeatWrapping;
    tex.wrapT = global.THREE.ClampToEdgeWrapping;
    tex.repeat.set(2, 1);
    tex.encoding = global.THREE.sRGBEncoding;
    this._beltTexCache[key] = tex;
    return tex;
  };

  KitSystem.prototype.clearEntityOverlays = function (riderRoot) {
    if (!riderRoot) return;
    var toRemove = [];
    riderRoot.traverse(function (o) {
      if (o.userData && o.userData.isKitOverlay) toRemove.push(o);
    });
    for (var i = 0; i < toRemove.length; i++) {
      if (toRemove[i].parent) toRemove[i].parent.remove(toRemove[i]);
    }
  };

  function buildBraidGroup(THREE, hairMat, silverMat) {
    // Traditional Kyrgyz warrior/rider braid (Айдар / Коса) hanging down back of skull (-Y/+X local)
    var braidGroup = new THREE.Group();
    var segGeo1 = new THREE.CylinderGeometry(0.024, 0.019, 0.14, 8);
    var seg1 = new THREE.Mesh(segGeo1, hairMat);
    seg1.position.set(-0.02, -0.12, 0);
    seg1.rotation.z = Math.PI * 0.5 - 0.34;
    braidGroup.add(seg1);

    var segGeo2 = new THREE.CylinderGeometry(0.019, 0.013, 0.15, 8);
    var seg2 = new THREE.Mesh(segGeo2, hairMat);
    seg2.position.set(-0.15, -0.145, 0);
    seg2.rotation.z = Math.PI * 0.5 - 0.12;
    braidGroup.add(seg2);

    var clasp = new THREE.Mesh(new THREE.CylinderGeometry(0.017, 0.017, 0.022, 8), silverMat);
    clasp.position.set(-0.225, -0.153, 0);
    clasp.rotation.z = Math.PI * 0.5;
    braidGroup.add(clasp);

    var tip = new THREE.Mesh(new THREE.ConeGeometry(0.013, 0.055, 8), hairMat);
    tip.position.set(-0.26, -0.155, 0);
    tip.rotation.z = Math.PI * 0.5;
    braidGroup.add(tip);

    return braidGroup;
  }

  KitSystem.prototype.applyKitToEntity = function (horseman, kit, riderNum, riderTag, headgearOverride) {
    if (!horseman || !horseman.rider || horseman.isReferee) return;
    var THREE = global.THREE;
    var activeKit = kit || this.getKitById('nat_red_white');
    var num = riderNum || 7;
    var tag = riderTag || (horseman.team === 'blue' ? 'КӨК БӨРҮ' : 'АТААНДАШ');

    var saveEq = (Kokboru.saveManager && Kokboru.saveManager.data.equipment) || {};
    var headgear = headgearOverride || horseman.headgear || saveEq.headgear || 'helmet';
    horseman.headgear = headgear;

    this.clearEntityOverlays(horseman.rider);

    var bodyTex = this.makeKokboruBodyTexture(activeKit, num, tag);
    var self = this;

    horseman.rider.traverse(function (obj) {
      if (!obj.isMesh || !obj.material) return;
      var mats = Array.isArray(obj.material) ? obj.material : [obj.material];
      var m0 = mats[0];
      var mName = (m0 && m0.name ? m0.name : '').toLowerCase();

      if (mName.indexOf('opacity') !== -1) {
        // Hide messy curly hair strands under helmet/kalpak; keep dark neat hair only if open-head braid
        obj.visible = (headgear === 'braid');
        if (obj.visible) {
          m0.color.setHex(0x141210);
          m0.needsUpdate = true;
        }
        return;
      }

      if (mName.indexOf('body') !== -1) {
        m0.map = bodyTex;
        m0.color.setHex(0xffffff);
        m0.roughness = 0.72;
        m0.metalness = 0.04;
        m0.needsUpdate = true;
      } else if (mName.indexOf('head') !== -1) {
        if (!obj.userData._origHeadMap) obj.userData._origHeadMap = m0.map;
        var kHeadTex = self.makeKyrgyzHeadTexture(obj.userData._origHeadMap);
        if (kHeadTex && m0.map !== kHeadTex) {
          m0.map = kHeadTex;
          m0.color.setHex(0xffffff);
          m0.needsUpdate = true;
        }
      }
    });

    function tagOverlay(obj) {
      obj.userData.isKitOverlay = true;
      return obj;
    }

    var primaryMat = new THREE.MeshStandardMaterial({
      color: activeKit.primary,
      roughness: 0.38,
      metalness: 0.14
    });
    var trimMat = new THREE.MeshStandardMaterial({
      color: activeKit.secondary,
      roughness: 0.36,
      metalness: 0.55
    });
    var leatherMat = new THREE.MeshStandardMaterial({
      color: 0x181310,
      roughness: 0.75,
      metalness: 0.05
    });
    var hairMat = new THREE.MeshStandardMaterial({
      color: 0x111010,
      roughness: 0.85,
      metalness: 0.04
    });

    // 1. Sleek waist belt (Кемер) on Bip01 Pelvis (zero bulky shoulder/chest blocks!)
    var rPelvis = Kokboru.findBone(horseman.rider, 'Bip01 Pelvis');
    if (rPelvis) {
      var beltGroup = tagOverlay(new THREE.Group());
      var beltMat = new THREE.MeshStandardMaterial({
        map: this.makeOrnamentBeltTexture(activeKit),
        roughness: 0.68,
        metalness: 0.12
      });
      var belt = new THREE.Mesh(new THREE.TorusGeometry(0.168, 0.022, 8, 18), beltMat);
      belt.position.set(0.06, 0, 0);
      belt.rotation.y = Math.PI * 0.5;
      beltGroup.add(belt);

      var buckle = new THREE.Mesh(new THREE.BoxGeometry(0.042, 0.018, 0.064), trimMat);
      buckle.position.set(0.06, 0.172, 0);
      beltGroup.add(buckle);
      rPelvis.add(beltGroup);
    }

    // 2. Authentic Kok-Boru Headgear on Bip01 Head (+X = up, +Y = forward, +Z = left)
    var headBone = Kokboru.findBone(horseman.rider, 'Bip01 Head');
    if (headBone) {
      var hgGroup = tagOverlay(new THREE.Group());

      if (headgear === 'kalpak') {
        var feltMat = Kokboru.assetLibrary.getPbrMaterial('wool_boucle', 1, 1, {
          color: 0xf5f2eb,
          roughness: 0.92
        });
        var kalpak = new THREE.Group();
        kalpak.position.set(0.115, -0.008, 0.0);
        kalpak.rotation.z = -Math.PI * 0.5;

        var brim = new THREE.Mesh(new THREE.CylinderGeometry(0.114, 0.132, 0.054, 16), primaryMat);
        brim.position.y = 0.022;
        kalpak.add(brim);

        var crown = new THREE.Mesh(new THREE.ConeGeometry(0.110, 0.195, 8), feltMat);
        crown.position.y = 0.135;
        kalpak.add(crown);

        var tassel = new THREE.Mesh(new THREE.SphereGeometry(0.017, 8, 8), trimMat);
        tassel.position.y = 0.236;
        kalpak.add(tassel);
        hgGroup.add(kalpak);
      } else if (headgear === 'helmet' || headgear === 'helmet_braid') {
        // Kok-Boru Protective Equestrian Sports Helmet (Каска көк-бөрү)
        var helmet = new THREE.Group();
        helmet.position.set(0.095, -0.012, 0.0);

        // Main outer shell hugging cranium (pre-rot X = front-back 1.18x, Z = width 0.96x)
        var shellGeo = new THREE.SphereGeometry(0.114, 18, 12, 0, Math.PI * 2, 0, Math.PI * 0.62);
        var shell = new THREE.Mesh(shellGeo, primaryMat);
        shell.rotation.z = -Math.PI * 0.5;
        shell.scale.set(1.18, 1.00, 0.96);
        helmet.add(shell);

        // Center aerodynamic vent ridge stripe along top/back (XY plane = Up/Forward)
        var ridge = new THREE.Mesh(
          new THREE.TorusGeometry(0.115, 0.012, 6, 16, Math.PI * 0.72),
          trimMat
        );
        ridge.rotation.z = -Math.PI * 0.36;
        ridge.scale.set(1.0, 1.18, 1.0);
        helmet.add(ridge);

        // Short equestrian front visor peak (+Y forward)
        var peakGeo = new THREE.CylinderGeometry(0.106, 0.134, 0.013, 16, 1, false, -Math.PI * 0.86, Math.PI * 0.72);
        var peak = new THREE.Mesh(peakGeo, leatherMat);
        peak.rotation.z = -Math.PI * 0.5;
        peak.position.set(0.012, 0.025, 0.0);
        helmet.add(peak);

        // Gold Tunduk brow crest on forehead
        var crest = new THREE.Mesh(new THREE.CylinderGeometry(0.018, 0.018, 0.008, 12), trimMat);
        crest.position.set(0.045, 0.130, 0);
        helmet.add(crest);

        // Side ear protection pads & chin strap connected seamlessly to chinCup
        var upY = new THREE.Vector3(0, 1, 0);
        var chinPos = new THREE.Vector3(-0.145, 0.075, 0);
        [-1, 1].forEach(function (side) {
          var earPos = new THREE.Vector3(-0.015, -0.01, side * 0.106);
          var earPad = new THREE.Mesh(new THREE.BoxGeometry(0.052, 0.046, 0.015), leatherMat);
          earPad.position.copy(earPos);
          helmet.add(earPad);

          var endPt = new THREE.Vector3(chinPos.x, chinPos.y, side * 0.028);
          var diff = endPt.clone().sub(earPos);
          var len = diff.length();
          var strap = new THREE.Mesh(new THREE.CylinderGeometry(0.0055, 0.0055, len, 6), leatherMat);
          strap.position.copy(earPos).lerp(endPt, 0.5);
          strap.quaternion.setFromUnitVectors(upY, diff.normalize());
          helmet.add(strap);
        });
        var chinCup = new THREE.Mesh(new THREE.BoxGeometry(0.022, 0.028, 0.072), leatherMat);
        chinCup.position.copy(chinPos);
        helmet.add(chinCup);

        hgGroup.add(helmet);
      }

      if (headgear === 'helmet_braid' || headgear === 'braid') {
        hgGroup.add(buildBraidGroup(THREE, hairMat, trimMat));
      }

      headBone.add(hgGroup);
    }
  };

  Kokboru.EQUIPMENT_KITS = EQUIPMENT_KITS;
  Kokboru.kitSystem = new KitSystem();
})(window);
