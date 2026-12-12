(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var FIELD_HALF_W = 36;
  var FIELD_HALF_L = 70;
  var KAZAN_Z = 56;
  var KAZAN_RADIUS = 3.2;

  var STADIUMS = {
    national: {
      id: 'national',
      name: 'Ак-Кула (Национальный стадион)',
      subtitle: 'Бишкек • Трибуны, юрты и горный фон',
      badge: 'Национальный',
      skyTop: '#1e40af',
      skyBottom: '#bae6fd',
      fogColor: 0xa6c8e0,
      fogDensity: 0.0036,
      sunColor: 0xfff4db,
      sunIntensity: 2.15,
      sunPos: [42, 58, 32],
      hemiSky: 0xe0f2fe,
      hemiGround: 0x3b2f21,
      hemiIntensity: 1.0,
      groundPbr: 'grass_ground',
      groundTint: 0xdbe8cf,
      outerPbr: 'sparse_grass',
      outerTint: 0xc8d4b8,
      hasGrandstands: true,
      hasFloodlights: false,
      yurtCount: 10,
      grassTufts: 220,
      bushCount: 44,
      treeCount: 22,
      night: false
    },
    mountain: {
      id: 'mountain',
      name: 'Сон-Кёль (Горное жайлоо)',
      subtitle: 'Альпийский луг, юрточный лагерь и ели',
      badge: 'Горы и юрты',
      skyTop: '#0369a1',
      skyBottom: '#e0f2fe',
      fogColor: 0xbfe2f5,
      fogDensity: 0.0042,
      sunColor: 0xfff8e7,
      sunIntensity: 2.25,
      sunPos: [-45, 50, 26],
      hemiSky: 0xf0f9ff,
      hemiGround: 0x3c4a2b,
      hemiIntensity: 1.1,
      groundPbr: 'sparse_grass',
      groundTint: 0xd7e8c5,
      outerPbr: 'grass_ground',
      outerTint: 0xc2d4ae,
      hasGrandstands: false,
      hasFloodlights: false,
      yurtCount: 16,
      grassTufts: 320,
      bushCount: 64,
      treeCount: 38,
      night: false
    },
    open_arena: {
      id: 'open_arena',
      name: 'Иссык-Куль (Степная арена)',
      subtitle: 'Укатанный грунт, закат и степные травы',
      badge: 'Степной грунт',
      skyTop: '#7c2d12',
      skyBottom: '#fdba74',
      fogColor: 0xd99b66,
      fogDensity: 0.0044,
      sunColor: 0xffb36b,
      sunIntensity: 2.35,
      sunPos: [58, 22, -26],
      hemiSky: 0xfed7aa,
      hemiGround: 0x4b2f1c,
      hemiIntensity: 0.92,
      groundPbr: 'park_dirt',
      groundTint: 0xe6cdb0,
      outerPbr: 'sparse_grass',
      outerTint: 0xc7aa82,
      hasGrandstands: true,
      hasFloodlights: false,
      yurtCount: 12,
      grassTufts: 240,
      bushCount: 52,
      treeCount: 14,
      night: false
    },
    modern_night: {
      id: 'modern_night',
      name: 'Арена Манас (Ночной матч)',
      subtitle: 'Прожекторы, каменные трибуны и флаги',
      badge: 'Ночная арена',
      skyTop: '#020617',
      skyBottom: '#1e293b',
      fogColor: 0x0f172a,
      fogDensity: 0.0042,
      sunColor: 0xe2e8f0,
      sunIntensity: 1.7,
      sunPos: [25, 64, 20],
      hemiSky: 0x93c5fd,
      hemiGround: 0x1e293b,
      hemiIntensity: 0.9,
      groundPbr: 'grass_ground',
      groundTint: 0xb6cfb0,
      outerPbr: 'sparse_grass',
      outerTint: 0x6b7c68,
      hasGrandstands: true,
      hasFloodlights: true,
      yurtCount: 8,
      grassTufts: 160,
      bushCount: 30,
      treeCount: 10,
      night: true
    },
    traditional: {
      id: 'traditional',
      name: 'Долон (Долина кочевников)',
      subtitle: 'Дикая трава, 18 юрт и деревянная ограда',
      badge: 'Традиционная',
      skyTop: '#2563eb',
      skyBottom: '#fef08a',
      fogColor: 0xcbd9b8,
      fogDensity: 0.004,
      sunColor: 0xfff1c9,
      sunIntensity: 2.1,
      sunPos: [32, 46, 44],
      hemiSky: 0xfef9c3,
      hemiGround: 0x4b3b24,
      hemiIntensity: 1.02,
      groundPbr: 'sparse_grass',
      groundTint: 0xdce6c1,
      outerPbr: 'grass_ground',
      outerTint: 0xc7d4a5,
      hasGrandstands: false,
      hasFloodlights: false,
      yurtCount: 18,
      grassTufts: 340,
      bushCount: 70,
      treeCount: 28,
      night: false
    }
  };

  var WEATHER_PRESETS = {
    clear: { id: 'clear', label: 'Ясно' },
    sunset: {
      id: 'sunset',
      label: 'Золотой час',
      skyTop: '#4c1d95',
      skyBottom: '#fb923c',
      fogColor: 0xe6a168,
      fogMult: 1.08,
      sunColor: 0xff9f55,
      sunIntensity: 2.3,
      sunPos: [58, 19, -28],
      hemiSky: 0xfed7aa,
      hemiGround: 0x452817,
      hemiIntensity: 0.94
    },
    overcast: {
      id: 'overcast',
      label: 'Облачно',
      skyTop: '#475569',
      skyBottom: '#cbd5e1',
      fogColor: 0x94a3b8,
      fogMult: 1.38,
      sunColor: 0xe2e8f0,
      sunIntensity: 1.42,
      sunPos: [20, 52, 22],
      hemiSky: 0xdbeafe,
      hemiGround: 0x3b3f39,
      hemiIntensity: 1.15
    },
    night: {
      id: 'night',
      label: 'Ночь',
      skyTop: '#020617',
      skyBottom: '#1e293b',
      fogColor: 0x0f172a,
      fogMult: 1.12,
      sunColor: 0xe2e8f0,
      sunIntensity: 1.65,
      sunPos: [24, 62, 18],
      hemiSky: 0x93c5fd,
      hemiGround: 0x1e293b,
      hemiIntensity: 0.92,
      night: true,
      hasFloodlights: true
    }
  };

  function resolveStadiumWithWeather(stadiumId, weatherId) {
    var base = STADIUMS[stadiumId] || STADIUMS.national;
    var wKey = weatherId || (Kokboru.saveManager && Kokboru.saveManager.data.selectedWeather) || 'clear';
    var w = WEATHER_PRESETS[wKey];
    var cfg = Object.assign({}, base, { weatherTag: wKey });
    if (w && wKey !== 'clear') {
      if (w.skyTop) cfg.skyTop = w.skyTop;
      if (w.skyBottom) cfg.skyBottom = w.skyBottom;
      if (w.fogColor) cfg.fogColor = w.fogColor;
      if (w.fogMult) cfg.fogDensity = base.fogDensity * w.fogMult;
      if (w.sunColor) cfg.sunColor = w.sunColor;
      if (w.sunIntensity) cfg.sunIntensity = w.sunIntensity;
      if (w.sunPos) cfg.sunPos = w.sunPos;
      if (w.hemiSky) cfg.hemiSky = w.hemiSky;
      if (w.hemiGround) cfg.hemiGround = w.hemiGround;
      if (w.hemiIntensity) cfg.hemiIntensity = w.hemiIntensity;
      if (w.night) cfg.night = true;
      if (w.hasFloodlights) cfg.hasFloodlights = true;
    }
    return cfg;
  }

  function makeSkyTexture(cfg) {
    var c = document.createElement('canvas');
    c.width = 4;
    c.height = 256;
    var ctx = c.getContext('2d');
    var g = ctx.createLinearGradient(0, 0, 0, 256);
    g.addColorStop(0, cfg.skyTop);
    g.addColorStop(0.55, cfg.skyBottom);
    g.addColorStop(1, cfg.night ? '#0b1120' : '#d6d3c9');
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 4, 256);
    var tex = new global.THREE.CanvasTexture(c);
    tex.encoding = global.THREE.sRGBEncoding;
    return tex;
  }

  function makeFieldMarkingsTexture() {
    var w = 1024;
    var h = 2048;
    var c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    var ctx = c.getContext('2d');
    ctx.clearRect(0, 0, w, h);

    var pxPerMeterX = w / (FIELD_HALF_W * 2);
    var pxPerMeterZ = h / (FIELD_HALF_L * 2);
    var kazanYTop = (FIELD_HALF_L - KAZAN_Z) * pxPerMeterZ;
    var kazanYBot = (FIELD_HALF_L + KAZAN_Z) * pxPerMeterZ;

    // Subtle earthen hoof-wear patches around Center & Tai-Kazans
    function drawDirtPatch(cx, cy, rad) {
      var grad = ctx.createRadialGradient(cx, cy, rad * 0.2, cx, cy, rad);
      grad.addColorStop(0, 'rgba(92, 66, 40, 0.72)');
      grad.addColorStop(0.65, 'rgba(92, 66, 40, 0.28)');
      grad.addColorStop(1, 'rgba(92, 66, 40, 0)');
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(cx, cy, rad, 0, Math.PI * 2);
      ctx.fill();
    }
    drawDirtPatch(w * 0.5, h * 0.5, 8.5 * pxPerMeterX);
    drawDirtPatch(w * 0.5, kazanYTop, 7.5 * pxPerMeterX);
    drawDirtPatch(w * 0.5, kazanYBot, 7.5 * pxPerMeterX);

    // Chalk pitch markings
    ctx.strokeStyle = 'rgba(248, 250, 252, 0.78)';
    ctx.lineWidth = 5;
    ctx.strokeRect(18, 18, w - 36, h - 36);

    ctx.beginPath();
    ctx.moveTo(18, h * 0.5);
    ctx.lineTo(w - 18, h * 0.5);
    ctx.stroke();

    ctx.beginPath();
    ctx.arc(w * 0.5, h * 0.5, 7 * pxPerMeterX, 0, Math.PI * 2);
    ctx.stroke();

    var zoneTop = (FIELD_HALF_L - 36) * pxPerMeterZ;
    var zoneBot = (FIELD_HALF_L + 36) * pxPerMeterZ;
    ctx.beginPath();
    ctx.moveTo(18, zoneTop);
    ctx.lineTo(w - 18, zoneTop);
    ctx.moveTo(18, zoneBot);
    ctx.lineTo(w - 18, zoneBot);
    ctx.stroke();

    ctx.strokeStyle = 'rgba(250, 204, 21, 0.88)';
    ctx.beginPath();
    ctx.arc(w * 0.5, kazanYTop, 4.4 * pxPerMeterX, 0, Math.PI * 2);
    ctx.stroke();
    ctx.beginPath();
    ctx.arc(w * 0.5, kazanYBot, 4.4 * pxPerMeterX, 0, Math.PI * 2);
    ctx.stroke();

    var tex = new global.THREE.CanvasTexture(c);
    tex.encoding = global.THREE.sRGBEncoding;
    tex.anisotropy = 4;
    return tex;
  }

  function makeKyrgyzOrnamentTexture() {
    var c = document.createElement('canvas');
    c.width = 512;
    c.height = 128;
    var ctx = c.getContext('2d');

    ctx.fillStyle = '#7f1d1d';
    ctx.fillRect(0, 0, 512, 128);

    // Gold border trim
    ctx.fillStyle = '#eab308';
    ctx.fillRect(0, 0, 512, 10);
    ctx.fillRect(0, 118, 512, 10);

    // Traditional repeating Kyrgyz horn/diamond motifs
    ctx.strokeStyle = '#fef08a';
    ctx.lineWidth = 4;
    for (var x = 32; x < 512; x += 64) {
      ctx.beginPath();
      ctx.moveTo(x - 22, 64);
      ctx.lineTo(x, 26);
      ctx.lineTo(x + 22, 64);
      ctx.lineTo(x, 102);
      ctx.closePath();
      ctx.stroke();

      ctx.beginPath();
      ctx.arc(x - 16, 46, 8, Math.PI * 0.5, Math.PI * 1.9);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(x + 16, 46, 8, -Math.PI * 0.9, Math.PI * 0.5);
      ctx.stroke();
    }

    var tex = new global.THREE.CanvasTexture(c);
    tex.wrapS = global.THREE.RepeatWrapping;
    tex.wrapT = global.THREE.ClampToEdgeWrapping;
    tex.repeat.set(4, 1);
    tex.encoding = global.THREE.sRGBEncoding;
    return tex;
  }

  function makeKyrgyzFlagTexture() {
    var c = document.createElement('canvas');
    c.width = 256;
    c.height = 160;
    var ctx = c.getContext('2d');
    ctx.fillStyle = '#b91c1c';
    ctx.fillRect(0, 0, 256, 160);

    // Golden sun rays & Tunduk emblem
    ctx.save();
    ctx.translate(128, 80);
    ctx.strokeStyle = '#facc15';
    ctx.lineWidth = 3;
    for (var i = 0; i < 24; i++) {
      var a = (i / 24) * Math.PI * 2;
      ctx.beginPath();
      ctx.moveTo(Math.cos(a) * 26, Math.sin(a) * 26);
      ctx.lineTo(Math.cos(a) * 44, Math.sin(a) * 44);
      ctx.stroke();
    }
    ctx.fillStyle = '#facc15';
    ctx.beginPath();
    ctx.arc(0, 0, 24, 0, Math.PI * 2);
    ctx.fill();

    ctx.strokeStyle = '#b91c1c';
    ctx.lineWidth = 3;
    ctx.beginPath();
    ctx.arc(0, 0, 17, 0, Math.PI * 2);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(-14, -7); ctx.quadraticCurveTo(0, 5, 14, -7);
    ctx.moveTo(-14, 7); ctx.quadraticCurveTo(0, -5, 14, 7);
    ctx.moveTo(-7, -14); ctx.quadraticCurveTo(5, 0, -7, 14);
    ctx.moveTo(7, -14); ctx.quadraticCurveTo(-5, 0, 7, 14);
    ctx.stroke();
    ctx.restore();

    var tex = new global.THREE.CanvasTexture(c);
    tex.encoding = global.THREE.sRGBEncoding;
    return tex;
  }

  function normalizeModelToHeight(obj, targetHeight) {
    var THREE = global.THREE;
    obj.updateMatrixWorld(true);
    var box = new THREE.Box3().setFromObject(obj);
    var size = new THREE.Vector3();
    box.getSize(size);
    if (size.y > 0.0001) {
      obj.scale.multiplyScalar(targetHeight / size.y);
    }
    obj.updateMatrixWorld(true);
    box.setFromObject(obj);
    var center = new THREE.Vector3();
    box.getCenter(center);
    obj.position.x -= center.x;
    obj.position.z -= center.z;
    obj.position.y -= box.min.y;
    return box;
  }

  function placeScaledGlb(parent, key, targetHeight, x, y, z, rotY) {
    var THREE = global.THREE;
    var raw = Kokboru.assetLibrary.cloneStatic(key);
    if (!raw) return null;
    var wrap = new THREE.Group();
    wrap.add(raw);
    normalizeModelToHeight(raw, targetHeight);
    wrap.position.set(x, y, z);
    wrap.rotation.y = rotY || 0;
    parent.add(wrap);
    return wrap;
  }

  function buildInstancedFoliage(parent, key, placements, targetHeight) {
    var THREE = global.THREE;
    var srcRoot = Kokboru.assetLibrary.cloneStatic(key);
    if (!srcRoot || placements.length === 0) return;

    var srcMesh = null;
    srcRoot.traverse(function (o) {
      if (!srcMesh && o.isMesh) srcMesh = o;
    });
    if (!srcMesh) return;

    srcRoot.updateMatrixWorld(true);
    var geo = srcMesh.geometry.clone();
    geo.applyMatrix4(srcMesh.matrixWorld);
    geo.computeBoundingBox();
    var b = geo.boundingBox;
    var sz = new THREE.Vector3();
    var ctr = new THREE.Vector3();
    b.getSize(sz);
    b.getCenter(ctr);
    geo.translate(-ctr.x, -b.min.y, -ctr.z);
    var baseScale = sz.y > 0.001 ? targetHeight / sz.y : 1.0;

    var mat = srcMesh.material.clone();
    mat.alphaTest = 0.35;
    mat.side = THREE.DoubleSide;

    var inst = new THREE.InstancedMesh(geo, mat, placements.length);
    inst.castShadow = false;
    inst.receiveShadow = true;

    var dummy = new THREE.Object3D();
    for (var i = 0; i < placements.length; i++) {
      var p = placements[i];
      dummy.position.set(p.x, p.y || 0, p.z);
      dummy.rotation.set(0, p.rot || 0, 0);
      var s = baseScale * (p.scale || 1.0);
      dummy.scale.set(s, s, s);
      dummy.updateMatrix();
      inst.setMatrixAt(i, dummy.matrix);
    }
    inst.instanceMatrix.needsUpdate = true;
    parent.add(inst);
  }

  // Authentic PBR Kyrgyz Yurt (Боз үй) using real photographic wool & wood textures + Kyrgyz ornament belt
  function createYurtMaterials() {
    var THREE = global.THREE;
    var feltMat = Kokboru.assetLibrary.getPbrMaterial('wool_boucle', 3, 2, {
      color: 0xeae2d3,
      roughness: 0.94,
      normalScale: 1.0
    });
    var darkFeltMat = Kokboru.assetLibrary.getPbrMaterial('wool_boucle', 2, 1, {
      color: 0xb9aa96,
      roughness: 0.95
    });
    var woodMat = Kokboru.assetLibrary.getPbrMaterial('weathered_brown_planks', 2, 2, {
      color: 0xc29e7a,
      roughness: 0.85
    });
    var ornamentMat = new THREE.MeshStandardMaterial({
      map: makeKyrgyzOrnamentTexture(),
      roughness: 0.78
    });
    return { felt: feltMat, darkFelt: darkFeltMat, wood: woodMat, ornament: ornamentMat };
  }

  function buildKyrgyzYurt(parent, mats, x, z, rotY, scale) {
    var THREE = global.THREE;
    var g = new THREE.Group();
    g.position.set(x, 0, z);
    g.rotation.y = rotY || 0;
    if (scale) g.scale.setScalar(scale);

    // Stone/earth foundation pad
    var base = new THREE.Mesh(
      new THREE.CylinderGeometry(3.25, 3.45, 0.14, 24),
      mats.darkFelt
    );
    base.position.y = 0.07;
    base.receiveShadow = true;
    g.add(base);

    // Cylindrical felt wall (Кереге)
    var wall = new THREE.Mesh(
      new THREE.CylinderGeometry(3.05, 3.12, 1.85, 24),
      mats.felt
    );
    wall.position.y = 1.05;
    wall.castShadow = true;
    wall.receiveShadow = true;
    g.add(wall);

    // Traditional Kyrgyz ornament belt (Белдемчи / Оюу)
    var belt = new THREE.Mesh(
      new THREE.CylinderGeometry(3.08, 3.09, 0.42, 24, 1, true),
      mats.ornament
    );
    belt.position.y = 1.65;
    g.add(belt);

    // Conical felt dome (Уук)
    var roof = new THREE.Mesh(
      new THREE.ConeGeometry(3.22, 1.65, 24),
      mats.felt
    );
    roof.position.y = 2.75;
    roof.castShadow = true;
    roof.receiveShadow = true;
    g.add(roof);

    // Carved wooden Tunduk crown ring (Түндүк)
    var tundukRing = new THREE.Mesh(
      new THREE.TorusGeometry(0.62, 0.07, 8, 20),
      mats.wood
    );
    tundukRing.rotation.x = Math.PI / 2;
    tundukRing.position.y = 3.36;
    g.add(tundukRing);

    var tundukCap = new THREE.Mesh(
      new THREE.ConeGeometry(0.74, 0.34, 16),
      mats.darkFelt
    );
    tundukCap.position.y = 3.55;
    g.add(tundukCap);

    // Wooden carved doorway frame (Босого) facing arena
    var doorFrame = new THREE.Mesh(
      new THREE.BoxGeometry(1.18, 1.62, 0.32),
      mats.wood
    );
    doorFrame.position.set(0, 0.92, 3.02);
    doorFrame.castShadow = true;
    g.add(doorFrame);

    var doorInner = new THREE.Mesh(
      new THREE.BoxGeometry(0.86, 1.42, 0.34),
      mats.ornament
    );
    doorInner.position.set(0, 0.85, 3.03);
    g.add(doorInner);

    parent.add(g);
    return g;
  }

  function buildNationalFlagPole(parent, woodMat, flagMat, x, z, height) {
    var THREE = global.THREE;
    var h = height || 8.5;
    var g = new THREE.Group();
    g.position.set(x, 0, z);

    var pole = new THREE.Mesh(
      new THREE.CylinderGeometry(0.08, 0.11, h, 8),
      woodMat
    );
    pole.position.y = h * 0.5;
    pole.castShadow = true;
    g.add(pole);

    var flag = new THREE.Mesh(
      new THREE.PlaneGeometry(2.6, 1.65, 6, 3),
      flagMat
    );
    flag.position.set(1.32, h - 0.95, 0);
    flag.castShadow = true;
    g.add(flag);

    parent.add(g);
    return flag;
  }

  function buildWoodenFencePerimeter(parent, woodMat, stoneMat) {
    var THREE = global.THREE;
    var postGeo = new THREE.BoxGeometry(0.22, 1.25, 0.22);
    var railGeoZ = new THREE.BoxGeometry(0.12, 0.14, 8.2);
    var railGeoX = new THREE.BoxGeometry(8.2, 0.14, 0.12);

    // Sidelines
    for (var z = -FIELD_HALF_L; z <= FIELD_HALF_L; z += 8) {
      [-FIELD_HALF_W - 1.2, FIELD_HALF_W + 1.2].forEach(function (px) {
        var post = new THREE.Mesh(postGeo, woodMat);
        post.position.set(px, 0.62, z);
        post.castShadow = true;
        parent.add(post);

        if (z < FIELD_HALF_L) {
          var r1 = new THREE.Mesh(railGeoZ, woodMat);
          r1.position.set(px, 0.98, z + 4);
          var r2 = new THREE.Mesh(railGeoZ, woodMat);
          r2.position.set(px, 0.52, z + 4);
          parent.add(r1);
          parent.add(r2);
        }
      });
    }

    // Endlines
    for (var x = -FIELD_HALF_W; x <= FIELD_HALF_W; x += 8) {
      [-FIELD_HALF_L - 1.2, FIELD_HALF_L + 1.2].forEach(function (pz) {
        var post = new THREE.Mesh(postGeo, woodMat);
        post.position.set(x, 0.62, pz);
        post.castShadow = true;
        parent.add(post);

        if (x < FIELD_HALF_W) {
          var rx1 = new THREE.Mesh(railGeoX, woodMat);
          rx1.position.set(x + 4, 0.98, pz);
          var rx2 = new THREE.Mesh(railGeoX, woodMat);
          rx2.position.set(x + 4, 0.52, pz);
          parent.add(rx1);
          parent.add(rx2);
        }
      });
    }

    // Corner stone cairns
    var corners = [
      [-FIELD_HALF_W - 1.8, -FIELD_HALF_L - 1.8],
      [FIELD_HALF_W + 1.8, -FIELD_HALF_L - 1.8],
      [-FIELD_HALF_W - 1.8, FIELD_HALF_L + 1.8],
      [FIELD_HALF_W + 1.8, FIELD_HALF_L + 1.8]
    ];
    for (var c = 0; c < corners.length; c++) {
      var plinth = new THREE.Mesh(new THREE.CylinderGeometry(0.85, 1.05, 1.5, 10), stoneMat);
      plinth.position.set(corners[c][0], 0.75, corners[c][1]);
      plinth.castShadow = true;
      parent.add(plinth);
    }
  }

  function buildRealisticGrandstand(parent, stoneMat, woodMat, ornamentMat, x, z, rotY) {
    var THREE = global.THREE;
    var g = new THREE.Group();
    g.position.set(x, 0, z);
    g.rotation.y = rotY;

    // 4 stepped stone + wood seating tiers (34m long)
    for (var t = 0; t < 4; t++) {
      var tier = new THREE.Mesh(
        new THREE.BoxGeometry(1.75, 0.75 + t * 0.65, 34),
        stoneMat
      );
      tier.position.set(t * 1.65, (0.75 + t * 0.65) * 0.5, 0);
      tier.castShadow = true;
      tier.receiveShadow = true;
      g.add(tier);

      var bench = new THREE.Mesh(
        new THREE.BoxGeometry(1.4, 0.14, 33.8),
        woodMat
      );
      bench.position.set(t * 1.65, 0.75 + t * 0.65 + 0.06, 0);
      g.add(bench);
    }

    // Back canopy wall with Kyrgyz ornament trim
    var backWall = new THREE.Mesh(new THREE.BoxGeometry(0.45, 4.6, 34), stoneMat);
    backWall.position.set(6.2, 2.3, 0);
    g.add(backWall);

    var bannerStrip = new THREE.Mesh(new THREE.BoxGeometry(0.55, 0.7, 33.6), ornamentMat);
    bannerStrip.position.set(5.9, 4.4, 0);
    g.add(bannerStrip);

    parent.add(g);
  }

  function buildTaiKazan(parent, dirtMat, stoneMat, zPos, ringColor) {
    var THREE = global.THREE;
    var group = new THREE.Group();
    group.position.set(0, 0, zPos);

    // Realistic earthen Tai-Kazan mound
    var mound = new THREE.Mesh(
      new THREE.CylinderGeometry(3.25, 4.35, 0.58, 28, 1, false),
      dirtMat
    );
    mound.position.y = 0.29;
    mound.receiveShadow = true;
    mound.castShadow = true;
    group.add(mound);

    // Photogrammetry scanned stone ring GLTF (stone_fire_pit_1k.gltf)
    var pit = Kokboru.assetLibrary.cloneStatic('stonePit');
    if (pit) {
      pit.updateMatrixWorld(true);
      var box = new THREE.Box3().setFromObject(pit);
      var sz = new THREE.Vector3();
      box.getSize(sz);
      var s = sz.x > 0.01 ? 4.4 / sz.x : 3.0;
      pit.scale.set(s, s * 0.95, s);
      pit.updateMatrixWorld(true);
      box.setFromObject(pit);
      var ctr = new THREE.Vector3();
      box.getCenter(ctr);
      pit.position.x -= ctr.x;
      pit.position.z -= ctr.z;
      pit.position.y -= box.min.y - 0.34;
      group.add(pit);
    } else {
      var fallbackRim = new THREE.Mesh(new THREE.TorusGeometry(2.0, 0.45, 12, 28), stoneMat);
      fallbackRim.rotation.x = Math.PI / 2;
      fallbackRim.position.y = 0.65;
      group.add(fallbackRim);
    }

    // Subtle crisp goal ring halo on ground
    var haloGeo = new THREE.RingGeometry(3.9, 4.25, 36);
    haloGeo.rotateX(-Math.PI / 2);
    var haloMat = new THREE.MeshBasicMaterial({
      color: ringColor,
      transparent: true,
      opacity: 0.72,
      side: THREE.DoubleSide
    });
    var halo = new THREE.Mesh(haloGeo, haloMat);
    halo.position.y = 0.06;
    group.add(halo);

    parent.add(group);
    return { group: group, halo: halo };
  }

  function buildStadiumScene(scene, stadiumId, weatherId) {
    var THREE = global.THREE;
    var cfg = resolveStadiumWithWeather(stadiumId, weatherId);
    var root = new THREE.Group();
    scene.add(root);

    var profile = Kokboru.settingsManager ? Kokboru.settingsManager.getProfile() : { shadows: true, shadowSize: 1024, drawDistance: 1.0 };
    var drawDist = Math.max(0.6, profile.drawDistance || 1.0);
    scene.background = makeSkyTexture(cfg);
    scene.fog = new THREE.FogExp2(cfg.fogColor, cfg.fogDensity / drawDist);

    // Lighting
    var hemi = new THREE.HemisphereLight(cfg.hemiSky, cfg.hemiGround, cfg.hemiIntensity);
    root.add(hemi);

    var sun = new THREE.DirectionalLight(cfg.sunColor, cfg.sunIntensity);
    sun.position.set(cfg.sunPos[0], cfg.sunPos[1], cfg.sunPos[2]);
    sun.castShadow = !!profile.shadows;
    sun.shadow.mapSize.set(profile.shadowSize, profile.shadowSize);
    sun.shadow.camera.near = 5;
    sun.shadow.camera.far = 190;
    sun.shadow.camera.left = -68;
    sun.shadow.camera.right = 68;
    sun.shadow.camera.top = 75;
    sun.shadow.camera.bottom = -75;
    sun.shadow.bias = -0.0003;
    sun.shadow.normalBias = 0.022;
    root.add(sun);

    var fill = new THREE.DirectionalLight(cfg.night ? 0x60a5fa : 0xfef3c7, cfg.night ? 0.65 : 0.48);
    fill.position.set(-40, 26, -35);
    root.add(fill);

    // PBR Materials
    var outerMat = Kokboru.assetLibrary.getPbrMaterial(cfg.outerPbr, 48, 48, {
      color: cfg.outerTint,
      roughness: 0.96
    });
    var outerGeo = new THREE.PlaneGeometry(460, 460);
    outerGeo.rotateX(-Math.PI / 2);
    var outerGround = new THREE.Mesh(outerGeo, outerMat);
    outerGround.position.y = -0.03;
    outerGround.receiveShadow = true;
    root.add(outerGround);

    // Tiled photographic PBR Pitch Ground
    var pitchMat = Kokboru.assetLibrary.getPbrMaterial(cfg.groundPbr, 16, 30, {
      color: cfg.groundTint,
      roughness: 0.9,
      normalScale: 0.95
    });
    var fieldGeo = new THREE.PlaneGeometry(FIELD_HALF_W * 2, FIELD_HALF_L * 2);
    fieldGeo.rotateX(-Math.PI / 2);
    var fieldMesh = new THREE.Mesh(fieldGeo, pitchMat);
    fieldMesh.receiveShadow = true;
    root.add(fieldMesh);

    // Crisp Chalk Lines Decal Overlay
    var linesMat = new THREE.MeshBasicMaterial({
      map: makeFieldMarkingsTexture(),
      transparent: true,
      depthWrite: false,
      polygonOffset: true,
      polygonOffsetFactor: -1
    });
    var linesMesh = new THREE.Mesh(fieldGeo, linesMat);
    linesMesh.position.y = 0.02;
    root.add(linesMesh);

    var woodMat = Kokboru.assetLibrary.getPbrMaterial('weathered_brown_planks', 2, 1, {
      color: 0xb99672,
      roughness: 0.86
    });
    var stoneMat = Kokboru.assetLibrary.getPbrMaterial('stone_wall', 3, 2, {
      color: 0xc2bcb3,
      roughness: 0.92
    });
    var dirtMat = Kokboru.assetLibrary.getPbrMaterial('park_dirt', 3, 3, {
      color: 0xb89674,
      roughness: 0.95
    });

    // Tai-Kazans (real photogrammetry stone pit + earthen mound)
    var blueKazan = buildTaiKazan(root, dirtMat, stoneMat, -KAZAN_Z, 0x3b82f6);
    var redKazan = buildTaiKazan(root, dirtMat, stoneMat, KAZAN_Z, 0xef4444);

    // Realistic Wooden & Stone Perimeter Rail
    buildWoodenFencePerimeter(root, woodMat, stoneMat);

    // Kyrgyz National Flags around field
    var flagMat = new THREE.MeshStandardMaterial({
      map: makeKyrgyzFlagTexture(),
      side: THREE.DoubleSide,
      roughness: 0.72
    });
    var flagZs = [-62, -24, 0, 24, 62];
    for (var f = 0; f < flagZs.length; f++) {
      buildNationalFlagPole(root, woodMat, flagMat, -FIELD_HALF_W - 2.6, flagZs[f], 8.5);
      buildNationalFlagPole(root, woodMat, flagMat, FIELD_HALF_W + 2.6, flagZs[f], 8.5);
    }

    // Authentic Kyrgyz Yurts (Боз үй) around the arena!
    var yurtMats = createYurtMaterials();
    var yurtSpots = [
      // Endzones behind Tai-Kazans
      [-18, -FIELD_HALF_L - 12, 0.15, 1.05],
      [18, -FIELD_HALF_L - 12, -0.15, 1.05],
      [-18, FIELD_HALF_L + 12, Math.PI - 0.15, 1.05],
      [18, FIELD_HALF_L + 12, Math.PI + 0.15, 1.05],
      // Left & Right ethnic village flanks
      [-FIELD_HALF_W - 12, -52, Math.PI * 0.45, 1.0],
      [-FIELD_HALF_W - 12, 52, Math.PI * 0.55, 1.0],
      [FIELD_HALF_W + 12, -52, -Math.PI * 0.45, 1.0],
      [FIELD_HALF_W + 12, 52, -Math.PI * 0.55, 1.0],
      [-FIELD_HALF_W - 22, -16, Math.PI * 0.5, 1.15],
      [-FIELD_HALF_W - 22, 16, Math.PI * 0.5, 1.15],
      [FIELD_HALF_W + 22, -16, -Math.PI * 0.5, 1.15],
      [FIELD_HALF_W + 22, 16, -Math.PI * 0.5, 1.15],
      [-FIELD_HALF_W - 13, -28, Math.PI * 0.52, 0.95],
      [-FIELD_HALF_W - 13, 28, Math.PI * 0.48, 0.95],
      [FIELD_HALF_W + 13, -28, -Math.PI * 0.52, 0.95],
      [FIELD_HALF_W + 13, 28, -Math.PI * 0.48, 0.95],
      [-32, -FIELD_HALF_L - 16, 0.3, 1.1],
      [32, FIELD_HALF_L + 16, Math.PI + 0.3, 1.1]
    ];
    var yCount = Math.min(cfg.yurtCount || 10, yurtSpots.length);
    for (var y = 0; y < yCount; y++) {
      var ys = yurtSpots[y];
      buildKyrgyzYurt(root, yurtMats, ys[0], ys[1], ys[2], ys[3]);
    }

    // Grandstands (realistic stone/wood + ornament canopy, zero cartoon blocks)
    if (cfg.hasGrandstands) {
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, -FIELD_HALF_W - 8.5, -20, Math.PI);
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, -FIELD_HALF_W - 8.5, 20, Math.PI);
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, FIELD_HALF_W + 8.5, -20, 0);
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, FIELD_HALF_W + 8.5, 20, 0);
    }

    // Night Floodlights
    if (cfg.hasFloodlights) {
      var towers = [
        [-FIELD_HALF_W - 16, -46],
        [FIELD_HALF_W + 16, -46],
        [-FIELD_HALF_W - 16, 46],
        [FIELD_HALF_W + 16, 46]
      ];
      for (var t = 0; t < towers.length; t++) {
        var mast = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.36, 18, 8), stoneMat);
        mast.position.set(towers[t][0], 9, towers[t][1]);
        root.add(mast);
        var head = new THREE.Mesh(
          new THREE.BoxGeometry(2.4, 0.8, 0.9),
          new THREE.MeshBasicMaterial({ color: 0xf8fafc })
        );
        head.position.set(towers[t][0], 18, towers[t][1]);
        head.lookAt(0, 0, towers[t][1] * 0.4);
        root.add(head);
        var lamp = new THREE.PointLight(0xe0f2fe, 1.2, 125, 1.35);
        lamp.position.set(towers[t][0], 17.5, towers[t][1]);
        root.add(lamp);
      }
    }

    // Real 3D Grass Tufts & Bushes (Instanced GLB foliage!)
    var grass1Placements = [];
    var grass2Placements = [];
    var bushPlacements = [];
    var totalGrass = cfg.grassTufts || 220;
    for (var gi = 0; gi < totalGrass; gi++) {
      // Cluster along outside of arena borders, yurt yards, and outer steppe
      var sidePick = gi % 4;
      var gx, gz;
      if (sidePick === 0) {
        gx = -FIELD_HALF_W - 2.2 - Math.random() * 26;
        gz = (Math.random() - 0.5) * (FIELD_HALF_L * 2 + 28);
      } else if (sidePick === 1) {
        gx = FIELD_HALF_W + 2.2 + Math.random() * 26;
        gz = (Math.random() - 0.5) * (FIELD_HALF_L * 2 + 28);
      } else if (sidePick === 2) {
        gx = (Math.random() - 0.5) * (FIELD_HALF_W * 2 + 24);
        gz = -FIELD_HALF_L - 2.2 - Math.random() * 24;
      } else {
        gx = (Math.random() - 0.5) * (FIELD_HALF_W * 2 + 24);
        gz = FIELD_HALF_L + 2.2 + Math.random() * 24;
      }
      var item = { x: gx, y: 0, z: gz, rot: Math.random() * Math.PI * 2, scale: 0.75 + Math.random() * 0.95 };
      if (gi % 2 === 0) grass1Placements.push(item);
      else grass2Placements.push(item);
    }

    var totalBush = cfg.bushCount || 40;
    for (var bi = 0; bi < totalBush; bi++) {
      var bang = (bi / totalBush) * Math.PI * 2 + Math.random() * 0.25;
      var bx = Math.cos(bang) * (FIELD_HALF_W + 18 + Math.random() * 34);
      var bz = Math.sin(bang) * (FIELD_HALF_L + 16 + Math.random() * 34);
      bushPlacements.push({ x: bx, y: 0, z: bz, rot: Math.random() * Math.PI * 2, scale: 0.8 + Math.random() * 0.85 });
    }

    buildInstancedFoliage(root, 'grass1', grass1Placements, 0.75);
    buildInstancedFoliage(root, 'grass2', grass2Placements, 0.85);
    buildInstancedFoliage(root, 'bush1', bushPlacements, 1.55);

    // Tian-Shan Mountain Ring (real PBR textured mountain_01 & mountain_02 GLBs)
    var mountainRing = 14;
    for (var m = 0; m < mountainRing; m++) {
      var ang = (m / mountainRing) * Math.PI * 2;
      var dist = 145 + (m % 3) * 28;
      var mx = Math.cos(ang) * dist;
      var mz = Math.sin(ang) * dist;
      var mKey = (m % 2 === 0) ? 'mountain1' : 'mountain2';
      var mHeight = 40 + (m % 4) * 12;
      var mt = placeScaledGlb(root, mKey, mHeight, mx, -0.5, mz, ang + Math.PI * 0.4);
      if (mt) {
        mt.scale.x *= 1.5;
        mt.scale.z *= 1.5;
      }
    }

    // Real PBR Tian-Shan Spruce Trees (tree_01.glb)
    var treeCount = cfg.treeCount || 20;
    for (var tr = 0; tr < treeCount; tr++) {
      var tang = (tr / treeCount) * Math.PI * 2 + 0.19;
      var tx = Math.cos(tang) * (FIELD_HALF_W + 30 + (tr % 4) * 10);
      var tz = Math.sin(tang) * (FIELD_HALF_L + 22 + (tr % 5) * 9);
      placeScaledGlb(root, 'tree1', 9.0 + (tr % 3) * 2.5, tx, 0, tz, tr * 1.1);
    }

    // Real 3D Animated Spectator placements (grandstand tiers + yurt sidelines)
    var profileGfx = Kokboru.settingsManager ? Kokboru.settingsManager.getProfile() : { crowdDetail: 0.85 };
    var crowdDetail = typeof profileGfx.crowdDetail === 'number' ? profileGfx.crowdDetail : 0.85;
    var spectatorSpots = [];
    if (cfg.hasGrandstands) {
      var standSpecs = [
        { gx: -FIELD_HALF_W - 8.5, gz: -20, side: -1, rotY: Math.PI * 0.5 },
        { gx: -FIELD_HALF_W - 8.5, gz: 20, side: -1, rotY: Math.PI * 0.5 },
        { gx: FIELD_HALF_W + 8.5, gz: -20, side: 1, rotY: -Math.PI * 0.5 },
        { gx: FIELD_HALF_W + 8.5, gz: 20, side: 1, rotY: -Math.PI * 0.5 }
      ];
      var zOffsets = crowdDetail >= 0.95 ? [-12, -4, 4, 12] : (crowdDetail >= 0.7 ? [-10, 0, 10] : [-7, 7]);
      var tiers = crowdDetail >= 0.7 ? [0, 2] : [1];
      for (var stIdx = 0; stIdx < standSpecs.length; stIdx++) {
        var sp = standSpecs[stIdx];
        for (var ti = 0; ti < tiers.length; ti++) {
          var tierLvl = tiers[ti];
          var sx = sp.gx + sp.side * (tierLvl * 1.65);
          var sy = 0.75 + tierLvl * 0.65 + 0.13;
          for (var zi = 0; zi < zOffsets.length; zi++) {
            spectatorSpots.push({
              x: sx,
              y: sy,
              z: sp.gz + zOffsets[zi] + ((ti + stIdx) % 2 === 0 ? 1.2 : -1.2),
              rotY: sp.rotY + ((zi % 2 === 0 ? 1 : -1) * 0.12)
            });
          }
        }
      }
    } else {
      // Sideline yurt/meadow spectators for open & mountain arenas
      var sidelineCount = crowdDetail >= 0.95 ? 20 : (crowdDetail >= 0.7 ? 14 : 8);
      for (var si = 0; si < sidelineCount; si++) {
        var onLeft = si % 2 === 0;
        var szPos = -56 + (si / sidelineCount) * 112;
        spectatorSpots.push({
          x: onLeft ? (-FIELD_HALF_W - 3.6 - (si % 3) * 0.8) : (FIELD_HALF_W + 3.6 + (si % 3) * 0.8),
          y: 0,
          z: szPos,
          rotY: onLeft ? Math.PI * 0.5 : -Math.PI * 0.5
        });
      }
    }

    return {
      cfg: cfg,
      root: root,
      blueKazan: blueKazan,
      redKazan: redKazan,
      spectatorSpots: spectatorSpots,
      bounds: { halfW: FIELD_HALF_W, halfL: FIELD_HALF_L, kazanZ: KAZAN_Z, kazanR: KAZAN_RADIUS }
    };
  }

  function buildShowcaseBackdrop(scene, renderer, stadiumId, opts) {
    var THREE = global.THREE;
    var options = opts || {};
    var cfg = resolveStadiumWithWeather(stadiumId, options.weatherId);
    var root = new THREE.Group();
    scene.add(root);

    scene.background = makeSkyTexture(cfg);
    scene.fog = new THREE.FogExp2(cfg.fogColor, cfg.night ? 0.011 : 0.0085);
    if (Kokboru.settingsManager && typeof Kokboru.settingsManager.applyEnvToScene === 'function' && renderer) {
      Kokboru.settingsManager.applyEnvToScene(renderer, scene, cfg);
    }

    var profile = Kokboru.settingsManager ? Kokboru.settingsManager.getProfile() : { shadows: true, shadowSize: 1024 };

    var hemi = new THREE.HemisphereLight(cfg.hemiSky, cfg.hemiGround, cfg.hemiIntensity || 1.05);
    root.add(hemi);

    var sun = new THREE.DirectionalLight(cfg.sunColor, cfg.sunIntensity ? Math.max(2.0, cfg.sunIntensity) : 2.35);
    var sp = cfg.sunPos || [12, 16, 12];
    var spVec = new THREE.Vector3(sp[0], Math.max(12, sp[1]), sp[2]).normalize().multiplyScalar(20);
    sun.position.copy(spVec);
    sun.castShadow = !!profile.shadows;
    sun.shadow.mapSize.set(profile.shadowSize || 1024, profile.shadowSize || 1024);
    sun.shadow.camera.near = 1;
    sun.shadow.camera.far = 55;
    sun.shadow.camera.left = -18;
    sun.shadow.camera.right = 18;
    sun.shadow.camera.top = 18;
    sun.shadow.camera.bottom = -18;
    sun.shadow.bias = -0.0003;
    sun.shadow.normalBias = 0.022;
    root.add(sun);

    var rim = new THREE.DirectionalLight(cfg.night ? 0x93c5fd : 0xfde68a, cfg.night ? 0.95 : 1.0);
    rim.position.set(-spVec.x * 0.7, 6.0, -spVec.z * 0.7);
    root.add(rim);

    // PBR Arena Ground matching stadium cfg
    var groundMat = Kokboru.assetLibrary.getPbrMaterial(cfg.groundPbr || 'grass_ground', 16, 16, {
      color: cfg.groundTint || 0xdbe8cf,
      roughness: cfg.groundPbr === 'park_dirt' ? 0.94 : 0.90,
      normalScale: 0.95
    });
    var ground = new THREE.Mesh(new THREE.CircleGeometry(76, 48), groundMat);
    ground.rotation.x = -Math.PI / 2;
    ground.receiveShadow = true;
    root.add(ground);

    // Outer steppe ring transition
    var outerMat = Kokboru.assetLibrary.getPbrMaterial(cfg.outerPbr || 'sparse_grass', 28, 28, {
      color: cfg.outerTint || 0xc8d4b8,
      roughness: 0.96
    });
    var outerRing = new THREE.Mesh(new THREE.RingGeometry(75, 210, 48), outerMat);
    outerRing.rotation.x = -Math.PI / 2;
    outerRing.position.y = -0.02;
    outerRing.receiveShadow = true;
    root.add(outerRing);

    if (options.includeCalRing !== false) {
      var calGeo = new THREE.RingGeometry(1.75, 1.82, 48);
      calGeo.rotateX(-Math.PI / 2);
      var calRing = new THREE.Mesh(calGeo, new THREE.MeshBasicMaterial({
        color: 0xfacc15,
        transparent: true,
        opacity: 0.42,
        side: THREE.DoubleSide
      }));
      calRing.position.y = 0.015;
      root.add(calRing);
    }

    var woodMat = Kokboru.assetLibrary.getPbrMaterial('weathered_brown_planks', 2, 1, {
      color: 0xb99672,
      roughness: 0.86
    });
    var stoneMat = Kokboru.assetLibrary.getPbrMaterial('stone_wall', 3, 2, {
      color: 0xc2bcb3,
      roughness: 0.92
    });
    var dirtMat = Kokboru.assetLibrary.getPbrMaterial('park_dirt', 2, 2, {
      color: 0xb89674,
      roughness: 0.95
    });

    // Authentic Kyrgyz Yurts (Боз үй)
    var yurtMats = createYurtMaterials();
    var yurtPlacements = [
      [-10.5, -13.5, 0.52, 0.95],
      [9.5, -15.0, -0.38, 0.92],
      [-18.5, -5.5, 1.15, 0.95],
      [18.0, -7.5, -1.05, 0.92]
    ];
    var yLim = (cfg.yurtCount || 10) >= 14 ? 4 : 2;
    for (var yp = 0; yp < yLim; yp++) {
      var ysp = yurtPlacements[yp];
      buildKyrgyzYurt(root, yurtMats, ysp[0], ysp[1], ysp[2], ysp[3]);
    }

    // National Flags
    var flagMat = new THREE.MeshStandardMaterial({
      map: makeKyrgyzFlagTexture(),
      side: THREE.DoubleSide,
      roughness: 0.72
    });
    buildNationalFlagPole(root, woodMat, flagMat, -14.5, -11.0, 7.5);
    buildNationalFlagPole(root, woodMat, flagMat, 14.5, -11.0, 7.5);

    // Grandstands on arenas that feature stadium seating
    if (cfg.hasGrandstands) {
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, -23, -12, Math.PI * 0.88);
      buildRealisticGrandstand(root, stoneMat, woodMat, yurtMats.ornament, 23, -12, -Math.PI * 0.12);
    }

    // Night floodlight towers
    if (cfg.hasFloodlights) {
      var flSpots = [
        [-19, -18],
        [19, -18]
      ];
      for (var fl = 0; fl < flSpots.length; fl++) {
        var mast = new THREE.Mesh(new THREE.CylinderGeometry(0.2, 0.3, 14, 8), stoneMat);
        mast.position.set(flSpots[fl][0], 7, flSpots[fl][1]);
        root.add(mast);
        var head = new THREE.Mesh(
          new THREE.BoxGeometry(2.0, 0.7, 0.8),
          new THREE.MeshBasicMaterial({ color: 0xf8fafc })
        );
        head.position.set(flSpots[fl][0], 14, flSpots[fl][1]);
        head.lookAt(0, 1, 0);
        root.add(head);
        var lamp = new THREE.PointLight(0xe0f2fe, 1.35, 70, 1.4);
        lamp.position.set(flSpots[fl][0], 13.5, flSpots[fl][1]);
        root.add(lamp);
      }
    }

    // 3D Grass tufts & bushes around perimeter
    var grass1Placements = [];
    var grass2Placements = [];
    var totalG = Math.min(36, Math.round((cfg.grassTufts || 200) / 8));
    for (var g = 0; g < totalG; g++) {
      var ga = (g / totalG) * Math.PI * 2;
      var gr = 4.5 + (g % 4) * 2.2;
      var gItem = { x: Math.cos(ga) * gr, y: 0, z: Math.sin(ga) * gr, rot: ga, scale: 0.75 + (g % 3) * 0.2 };
      if (g % 2 === 0) grass1Placements.push(gItem);
      else grass2Placements.push(gItem);
    }
    buildInstancedFoliage(root, 'grass1', grass1Placements, 0.65);
    buildInstancedFoliage(root, 'grass2', grass2Placements, 0.75);

    var bushPlacements = [];
    var totalB = Math.min(14, Math.round((cfg.bushCount || 40) / 4));
    for (var b = 0; b < totalB; b++) {
      var ba = (b / totalB) * Math.PI * 2 + 0.2;
      var br = 13 + (b % 3) * 4.5;
      bushPlacements.push({ x: Math.cos(ba) * br, y: 0, z: Math.sin(ba) * br, rot: ba, scale: 0.85 + (b % 2) * 0.35 });
    }
    buildInstancedFoliage(root, 'bush1', bushPlacements, 1.35);

    // Tian-Shan Spruce Trees
    var trees = Math.min(12, Math.round((cfg.treeCount || 16) / 3));
    for (var tr = 0; tr < trees; tr++) {
      var ta = -Math.PI * 0.92 + (tr / Math.max(1, trees - 1)) * Math.PI * 1.15;
      var trad = 22 + (tr % 3) * 5;
      placeScaledGlb(root, 'tree1', 8.0 + (tr % 3) * 2.0, Math.cos(ta) * trad, 0, Math.sin(ta) * trad, tr * 0.9);
    }

    // Tian-Shan Mountain Ring
    for (var m = 0; m < 10; m++) {
      var ma = (m / 10) * Math.PI * 2;
      var mt = placeScaledGlb(
        root,
        m % 2 === 0 ? 'mountain1' : 'mountain2',
        18 + (m % 3) * 6,
        Math.cos(ma) * 62,
        -0.4,
        Math.sin(ma) * 62,
        ma
      );
      if (mt) {
        mt.scale.x *= 1.5;
        mt.scale.z *= 1.5;
      }
    }

    // Optional Tai-Kazan for Inspection Lab Ulak+Rapier testing
    var kazanProp = null;
    if (options.includeKazan) {
      var kazanInfo = buildTaiKazan(root, dirtMat, stoneMat, 9.5, 0xef4444);
      kazanProp = kazanInfo.group;
      kazanProp.scale.setScalar(0.82);
      kazanProp.visible = false;
    }

    return {
      root: root,
      cfg: cfg,
      kazanProp: kazanProp,
      sun: sun
    };
  }

  Kokboru.STADIUMS = STADIUMS;
  Kokboru.WEATHER_PRESETS = WEATHER_PRESETS;
  Kokboru.FIELD_BOUNDS = { halfW: FIELD_HALF_W, halfL: FIELD_HALF_L, kazanZ: KAZAN_Z, kazanR: KAZAN_RADIUS };
  Kokboru.buildStadiumScene = buildStadiumScene;
  Kokboru.buildShowcaseBackdrop = buildShowcaseBackdrop;
  Kokboru.createYurtMaterials = createYurtMaterials;
  Kokboru.buildKyrgyzYurt = buildKyrgyzYurt;
})(window);
