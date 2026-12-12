(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function DustPool(scene, maxCount) {
    var THREE = global.THREE;
    this.particles = [];
    this.cursor = 0;

    var geo = new THREE.DodecahedronGeometry(0.18, 0);
    for (var i = 0; i < maxCount; i++) {
      var mat = new THREE.MeshBasicMaterial({
        color: 0xc2a37d,
        transparent: true,
        opacity: 0,
        depthWrite: false
      });
      var mesh = new THREE.Mesh(geo, mat);
      mesh.visible = false;
      scene.add(mesh);
      this.particles.push({
        mesh: mesh,
        vx: 0,
        vy: 0,
        vz: 0,
        life: 0,
        maxLife: 0.5
      });
    }
  }

  DustPool.prototype.spawn = function (x, y, z, vx, vz, scale) {
    var p = this.particles[this.cursor];
    this.cursor = (this.cursor + 1) % this.particles.length;
    p.mesh.position.set(x, y, z);
    p.mesh.scale.setScalar(scale || 1.0);
    p.mesh.visible = true;
    p.mesh.material.opacity = 0.55;
    p.vx = vx + (Math.random() - 0.5) * 1.4;
    p.vy = 0.8 + Math.random() * 1.2;
    p.vz = vz + (Math.random() - 0.5) * 1.4;
    p.life = 0;
    p.maxLife = 0.35 + Math.random() * 0.25;
  };

  DustPool.prototype.update = function (dt) {
    for (var i = 0; i < this.particles.length; i++) {
      var p = this.particles[i];
      if (!p.mesh.visible) continue;
      p.life += dt;
      if (p.life >= p.maxLife) {
        p.mesh.visible = false;
        continue;
      }
      var t = p.life / p.maxLife;
      p.mesh.position.x += p.vx * dt;
      p.mesh.position.y += p.vy * dt;
      p.mesh.position.z += p.vz * dt;
      p.vy -= 1.4 * dt;
      p.mesh.scale.setScalar(1.0 + t * 1.8);
      p.mesh.material.opacity = 0.52 * (1 - t);
    }
  };

  function HoofprintPool(scene, maxCount) {
    var THREE = global.THREE;
    this.prints = [];
    this.cursor = 0;
    var geo = new THREE.RingGeometry(0.06, 0.14, 8, 1, 0, Math.PI * 1.45);
    geo.rotateX(-Math.PI * 0.5);
    for (var i = 0; i < (maxCount || 48); i++) {
      var mat = new THREE.MeshBasicMaterial({
        color: 0x3f2e1d,
        transparent: true,
        opacity: 0,
        depthWrite: false
      });
      var mesh = new THREE.Mesh(geo, mat);
      mesh.visible = false;
      scene.add(mesh);
      this.prints.push({ mesh: mesh, life: 0, maxLife: 4.5 });
    }
  }

  HoofprintPool.prototype.stamp = function (x, z, heading) {
    var p = this.prints[this.cursor];
    this.cursor = (this.cursor + 1) % this.prints.length;
    p.mesh.position.set(x, 0.028, z);
    p.mesh.rotation.y = heading + Math.PI * 0.5;
    p.mesh.material.opacity = 0.48;
    p.mesh.visible = true;
    p.life = 0;
  };

  HoofprintPool.prototype.update = function (dt) {
    for (var i = 0; i < this.prints.length; i++) {
      var p = this.prints[i];
      if (!p.mesh.visible) continue;
      p.life += dt;
      if (p.life >= p.maxLife) {
        p.mesh.visible = false;
        continue;
      }
      p.mesh.material.opacity = 0.48 * (1 - p.life / p.maxLife);
    }
  };

  var _vBit = null;
  var _vHandL = null;
  var _vHandR = null;
  var _vBitL = null;
  var _vBitR = null;
  var _vWorldAnchor = null;
  var _vAxisY = null;
  function ensureScratch() {
    var THREE = global.THREE;
    if (!_vBit && THREE) {
      _vBit = new THREE.Vector3();
      _vHandL = new THREE.Vector3();
      _vHandR = new THREE.Vector3();
      _vBitL = new THREE.Vector3();
      _vBitR = new THREE.Vector3();
      _vWorldAnchor = new THREE.Vector3();
      _vAxisY = new THREE.Vector3(0, 1, 0);
    }
  }

  // Skinned GLBs (horse_hq/mobile, rider_*, referee, spectator) already store world-scale meters
  // grounded at Y = 0 in rest pose, while THREE.Box3().setFromObject reads unskinned/quantized
  // local coordinates that falsely lift characters into mid-air. Use exact calibrated scales at Y = 0.
  function placeGroundedHorse(obj) {
    obj.scale.setScalar(0.92);
    obj.position.set(0, 0, 0);
    obj.rotation.set(0, 0, 0);
    obj.updateMatrixWorld(true);
  }

  function placeGroundedHuman(obj) {
    obj.scale.setScalar(1.0);
    obj.position.set(0, 0, 0);
    obj.rotation.set(0, 0, 0);
    obj.updateMatrixWorld(true);
  }

  function makeOrnamentTexture() {
    if (Kokboru._sharedOrnamentTex) return Kokboru._sharedOrnamentTex;
    var c = document.createElement('canvas');
    c.width = 256;
    c.height = 64;
    var ctx = c.getContext('2d');
    ctx.fillStyle = '#7f1d1d';
    ctx.fillRect(0, 0, 256, 64);
    ctx.fillStyle = '#eab308';
    ctx.fillRect(0, 0, 256, 6);
    ctx.fillRect(0, 58, 256, 6);
    ctx.strokeStyle = '#fef08a';
    ctx.lineWidth = 2.5;
    for (var x = 16; x < 256; x += 32) {
      ctx.beginPath();
      ctx.moveTo(x - 11, 32);
      ctx.lineTo(x, 12);
      ctx.lineTo(x + 11, 32);
      ctx.lineTo(x, 52);
      ctx.closePath();
      ctx.stroke();
    }
    var tex = new global.THREE.CanvasTexture(c);
    tex.wrapS = global.THREE.RepeatWrapping;
    tex.wrapT = global.THREE.ClampToEdgeWrapping;
    tex.repeat.set(2, 1);
    tex.encoding = global.THREE.sRGBEncoding;
    Kokboru._sharedOrnamentTex = tex;
    return tex;
  }

  function HorsemanEntity(opts) {
    var THREE = global.THREE;
    this.id = opts.id;
    this.team = opts.team || 'blue'; // 'blue' | 'red' | 'referee'
    this.isPlayer = !!opts.isPlayer;
    this.isReferee = this.team === 'referee';
    this.role = opts.role || 'forward';
    this.name = opts.name || (this.isReferee ? 'Калыс (Судья)' : (this.team === 'blue' ? 'Көк Бөрү' : 'Кызыл Арстан'));

    // Gameplay stats (breed 6-stat profile + stable upgrades)
    var horseProf = Kokboru.getHorseById ? Kokboru.getHorseById(opts.horseId || opts.horseKey) : null;
    var hs = (horseProf && horseProf.stats) || { speed: 80, acceleration: 80, stamina: 82, agility: 82, stability: 80, staminaRecovery: 82 };
    var spdLvl = opts.speedLvl || 1;
    var stamLvl = opts.staminaLvl || 1;
    var strLvl = opts.strengthLvl || 1;

    this.baseMaxSpeed = 11.4 + (hs.speed / 100) * 2.2 + (spdLvl - 1) * 0.62;
    this.sprintMaxSpeed = 16.8 + (hs.speed / 100) * 3.2 + (spdLvl - 1) * 0.78;
    this.accelRate = 14.0 + (hs.acceleration / 100) * 5.2 + (spdLvl - 1) * 1.05;
    this.turnRate = 2.65 + (hs.agility / 100) * 0.55;
    this.agilityFactor = 0.88 + (hs.agility / 100) * 0.26;
    this.maxStamina = 85 + (hs.stamina / 100) * 32 + (stamLvl - 1) * 16;
    this.stamina = this.maxStamina;
    this.staminaRecovRate = 10.5 + (hs.staminaRecovery / 100) * 6.5;
    this.strength = 0.85 + (hs.stability / 100) * 0.35 + (strLvl - 1) * 0.14;
    this.kitConfig = opts.kit || null;
    this.horseSkin = opts.horseSkin || null;
    this.headgear = opts.headgear || null;
    this.riderNumber = opts.riderNumber || (opts.id + 1);
    this.riderTag = opts.riderTag || (this.team === 'blue' ? 'КӨК БӨРҮ' : 'АРСТАН');

    // Physics & animation state
    this.pos = new THREE.Vector3(opts.x || 0, 0, opts.z || 0);
    this.heading = opts.heading || 0;
    this.speed = 0;
    this.prevSpeed = 0;
    this.accelSmoothed = 0;
    this.steerAngle = 0;
    this.steerSmoothed = 0;
    this.stunTimer = 0;
    this.dashTimer = 0;
    this.dashCooldown = 0;
    this.pickupCooldown = 0;
    this.actionAnimTimer = 0;
    this.actionAnimName = null;
    this.hoofTimer = 0;
    this.dustTimer = 0;
    this.hasUlak = false;
    this.muscleBoost = 1.0;

    // Root scene wrapper
    this.wrapper = new THREE.Group();
    this.wrapper.position.copy(this.pos);
    this.wrapper.rotation.y = this.heading;
    opts.scene.add(this.wrapper);

    this.horseHolder = new THREE.Group();
    this.wrapper.add(this.horseHolder);

    // Quality tier resolution (High Quality vs Mobile Optimized LOD)
    this.baseCoat = opts.horseKey || (horseProf ? horseProf.baseModel : null) || (this.isReferee ? 'horseReferee' : (this.team === 'blue' ? 'horseBay' : 'horseBuckskin'));
    var tier = opts.forceQuality || (Kokboru.assetLibrary.qualityTier || 'HIGH');
    this.qualityTier = tier;

    var hqKey = Kokboru.assetLibrary.resolveHorseKey(this.baseCoat, 'HIGH');
    var mobKey = Kokboru.assetLibrary.resolveHorseKey(this.baseCoat, 'MOBILE');
    if (!Kokboru.assetLibrary.cache[hqKey]) hqKey = mobKey;
    if (!Kokboru.assetLibrary.cache[mobKey]) mobKey = hqKey;

    var primaryKey = tier === 'MOBILE' ? mobKey : hqKey;
    this.horse = Kokboru.assetLibrary.cloneSkinned(primaryKey);
    this.horseLod = null;

    if (opts.enableLOD && tier === 'HIGH' && hqKey !== mobKey && Kokboru.assetLibrary.cache[mobKey]) {
      this.horseLod = new THREE.LOD();
      this.horseLod.addLevel(this.horse, 0);
      this.horseMobile = Kokboru.assetLibrary.cloneSkinned(mobKey);
      placeGroundedHorse(this.horseMobile);
      this.horseLod.addLevel(this.horseMobile, 28);
      this.horseHolder.add(this.horseLod);
    } else {
      this.horseHolder.add(this.horse);
    }

    placeGroundedHorse(this.horse);

    // Collect morph-target meshes on HQ horse for real-time muscular dynamics
    this.morphMeshes = [];
    this.horse.traverse(function (o) {
      if (o.isMesh && o.morphTargetInfluences && o.morphTargetInfluences.length >= 4) {
        this.morphMeshes.push(o);
      }
    }.bind(this));

    // Measure saddle point & skeleton anchors (strictly on grounded Y=0 horse)
    var spineBone = Kokboru.findBone(this.horse, 'horse Spine1');
    var saddleLocal = new THREE.Vector3(0, 1.30, -0.16);
    if (spineBone) {
      saddleLocal.setFromMatrixPosition(spineBone.matrixWorld);
      this.wrapper.worldToLocal(saddleLocal);
    }

    this.pelvisBone = Kokboru.findBone(this.horse, 'Bip01');
    this.pelvisRestY = this.pelvisBone ? this.pelvisBone.position.y : 0;
    this.horseSpine1Bone = spineBone;
    this.horseSpine1RestScale = spineBone ? spineBone.scale.clone() : new THREE.Vector3(1, 1, 1);
    this.horseMouthBone = Kokboru.findBone(this.horse, 'horse Xtra Mouth') || Kokboru.findBone(this.horse, 'horse Head');

    function collectTurnBones(root) {
      return {
        root: root,
        spine1: Kokboru.findBone(root, 'horse Spine1'),
        spine2: Kokboru.findBone(root, 'horse Spine2'),
        neck: Kokboru.findBone(root, 'horse Neck'),
        neck1: Kokboru.findBone(root, 'horse Neck1'),
        head: Kokboru.findBone(root, 'horse Head'),
        tail: Kokboru.findBone(root, 'horse Tail'),
        tail1: Kokboru.findBone(root, 'horse Tail1')
      };
    }
    this.turnBonesHQ = collectTurnBones(this.horse);
    this.turnBonesMob = this.horseMobile ? collectTurnBones(this.horseMobile) : null;

    // Setup Horse AnimationMixer (all 8 animations)
    var hClips = Kokboru.assetLibrary.createHorseClips(this.horse);
    this.mixer = new THREE.AnimationMixer(this.horse);
    this.actions = {};
    for (var i = 0; i < hClips.length; i++) {
      this.actions[hClips[i].name] = this.mixer.clipAction(hClips[i]);
    }
    this.activeClipName = 'Idle';
    this.actions.Idle.play();
    this.activeAction = this.actions.Idle;

    if (this.horseMobile) {
      var mClips = Kokboru.assetLibrary.createHorseClips(this.horseMobile);
      this.mobileMixer = new THREE.AnimationMixer(this.horseMobile);
      this.mobileActions = {};
      for (var mi = 0; mi < mClips.length; mi++) {
        this.mobileActions[mClips[mi].name] = this.mobileMixer.clipAction(mClips[mi]);
      }
      this.mobileActions.Idle.play();
      this.mobileActiveAction = this.mobileActions.Idle;
    }

    // Authentic Kyrgyz Saddle Shirdak blanket & Metal Stirrups (Üzengü) anchored to horse
    this._attachSaddleTack(spineBone);
    if (this.horseSkin) {
      this.applyHorseSkin(this.horseSkin);
    }

    // Clone rigged Human GLB for Rider
    this.riderMount = new THREE.Group();
    this.wrapper.add(this.riderMount);
    this.rider = null;
    this.riderMixer = null;
    this.riderActions = {};
    this.activeRiderClipName = 'Idle';
    this.activeRiderAction = null;
    this.riderLeftHand = null;
    this.riderRightHand = null;
    this.reinsLines = null;

    if (!opts.skipRider) {
      this._buildRider(opts.riderTeam || this.team, tier, saddleLocal);
    }

    // Team identification ground ring & overhead marker
    var teamHex = this.isReferee ? 0xfacc15 : (this.team === 'blue' ? 0x2563eb : 0xdc2626);
    var ringGeo = new THREE.RingGeometry(this.isPlayer ? 0.92 : 0.72, this.isPlayer ? 1.12 : 0.86, 28);
    ringGeo.rotateX(-Math.PI / 2);
    var ringMat = new THREE.MeshBasicMaterial({
      color: this.isPlayer ? 0xfacc15 : teamHex,
      transparent: true,
      opacity: this.isPlayer ? 0.85 : 0.5,
      side: THREE.DoubleSide
    });
    this.groundRing = new THREE.Mesh(ringGeo, ringMat);
    this.groundRing.position.y = 0.04;
    this.wrapper.add(this.groundRing);

    var markerGeo = new THREE.OctahedronGeometry(this.isPlayer ? 0.14 : 0.11, 0);
    var markerMat = new THREE.MeshBasicMaterial({ color: teamHex });
    this.headMarker = new THREE.Mesh(markerGeo, markerMat);
    this.headMarker.position.set(0, 2.58, saddleLocal.z - 0.10);
    this.wrapper.add(this.headMarker);

    // Ulak carry anchor (right side of saddle under thigh/hand, adjusted for 1.00x Ulak)
    this.ulakAnchor = new THREE.Group();
    this.ulakAnchor.position.set(-0.46, saddleLocal.y + 0.08, saddleLocal.z + 0.05);
    this.wrapper.add(this.ulakAnchor);

    // Rapier physics collider handle (registered by MatchManager / InspectionLab)
    this.physicsBody = null;
  }

  HorsemanEntity.prototype._attachSaddleTack = function (spineBone) {
    var THREE = global.THREE;
    if (!spineBone) return;
    var ornamentMat = new THREE.MeshStandardMaterial({
      map: makeOrnamentTexture(),
      roughness: 0.86,
      metalness: 0.04
    });
    this._blanketMat = ornamentMat;
    var leatherMat = new THREE.MeshStandardMaterial({
      color: 0x3f2414,
      roughness: 0.62,
      metalness: 0.08
    });
    var brassMat = new THREE.MeshStandardMaterial({
      color: 0xd4a24c,
      roughness: 0.35,
      metalness: 0.78
    });

    // Kyrgyz Shirdak felt saddle blanket curved over Spine1 (in Spine1 bone local space)
    // Note: in Spine1 bone space, local -Y points UP in world! (Y=(-0.0,-1.0,-0.06), X=forward, Z=left)
    var blanket = new THREE.Mesh(
      new THREE.CylinderGeometry(0.29, 0.32, 0.56, 14, 1, true, -Math.PI * 0.42, Math.PI * 0.84),
      ornamentMat
    );
    this._blanketMesh = blanket;
    blanket.rotation.z = Math.PI * 0.5;
    blanket.rotation.y = Math.PI * 0.5;
    blanket.position.set(-0.04, -0.02, 0);
    blanket.scale.set(1.0, 1.0, 0.90);
    spineBone.add(blanket);

    // Carved Kyrgyz saddle pommel arch (Ээр кашы) on back surface (local -Y = world +Y)
    var pommel = new THREE.Mesh(new THREE.TorusGeometry(0.11, 0.022, 8, 14, Math.PI), leatherMat);
    pommel.position.set(0.16, -0.27, 0);
    pommel.rotation.z = -Math.PI * 0.5;
    pommel.rotation.x = Math.PI * 0.5;
    spineBone.add(pommel);

    var pommelTrim = new THREE.Mesh(new THREE.TorusGeometry(0.112, 0.008, 6, 12, Math.PI), brassMat);
    pommelTrim.position.copy(pommel.position);
    pommelTrim.rotation.copy(pommel.rotation);
    spineBone.add(pommelTrim);

    // Leather stirrup straps + metal Üzengü rings aligned to rider boots
    [-1, 1].forEach(function (side) {
      var strap = new THREE.Mesh(new THREE.BoxGeometry(0.032, 0.02, 0.52), leatherMat);
      strap.position.set(-0.02, 0.10, side * 0.36);
      strap.rotation.x = Math.PI * 0.5;
      spineBone.add(strap);

      var stirrup = new THREE.Mesh(new THREE.TorusGeometry(0.055, 0.009, 6, 12), brassMat);
      stirrup.position.set(-0.02, 0.36, side * 0.37);
      stirrup.rotation.y = Math.PI * 0.5;
      spineBone.add(stirrup);
    });
  };

  HorsemanEntity.prototype._buildRider = function (teamKey, tier, saddleLocal) {
    var THREE = global.THREE;
    var riderKey = Kokboru.assetLibrary.resolveRiderKey(teamKey, tier);
    if (!Kokboru.assetLibrary.cache[riderKey]) riderKey = Kokboru.assetLibrary.resolveRiderKey(teamKey, 'HIGH');
    this.rider = Kokboru.assetLibrary.cloneSkinned(riderKey);
    if (!this.rider) return;

    this.riderMount.add(this.rider);
    placeGroundedHuman(this.rider);

    // Pose human in authentic seated riding posture (root-invariant!)
    Kokboru.assetLibrary.poseRiderSeated(this.rider);
    this.rider.updateMatrixWorld(true);

    // Align rider pelvis cleanly onto horse back/saddle surface (Spine1 + 0.21m = ~1.51m)
    var rPelvis = Kokboru.findBone(this.rider, 'Bip01 Pelvis');
    var pelvisYOffset = 0.895;
    if (rPelvis) {
      var rpVec = new THREE.Vector3().setFromMatrixPosition(rPelvis.matrixWorld);
      this.riderMount.worldToLocal(rpVec);
      pelvisYOffset = rpVec.y;
    }
    this.saddleBaseY = (saddleLocal.y + 0.21) - pelvisYOffset;
    this.saddleBaseZ = saddleLocal.z - 0.08;
    this.riderMount.position.set(0, this.saddleBaseY, this.saddleBaseZ);

    // Setup Rider AnimationMixer (all 7 rider animations + Referee)
    var rClips = Kokboru.assetLibrary.createRiderClips(this.rider);
    this.riderMixer = new THREE.AnimationMixer(this.rider);
    this.riderActions = {};
    for (var i = 0; i < rClips.length; i++) {
      this.riderActions[rClips[i].name] = this.riderMixer.clipAction(rClips[i]);
    }
    var initClip = this.isReferee ? 'Referee' : 'Idle';
    if (this.riderActions[initClip]) {
      this.riderActions[initClip].play();
      this.activeRiderAction = this.riderActions[initClip];
      this.activeRiderClipName = initClip;
    }

    this.riderLeftHand = Kokboru.findBone(this.rider, 'Bip01 L Hand');
    this.riderRightHand = Kokboru.findBone(this.rider, 'Bip01 R Hand');

    if (this.isReferee) {
      // Referee (Калыс) keeps traditional dark-slate & gold Ak-Kalpak and referee sash
      var feltHatMat = Kokboru.assetLibrary.getPbrMaterial('wool_boucle', 1, 1, {
        color: 0xf5f2eb,
        roughness: 0.92
      });
      var refTrimMat = new THREE.MeshStandardMaterial({
        color: 0x1e293b,
        roughness: 0.78
      });
      var refGoldMat = new THREE.MeshStandardMaterial({
        color: 0xfacc15,
        roughness: 0.42,
        metalness: 0.65
      });
      this.kalpakTrimMat = refTrimMat;
      this.kalpakGoldMat = refGoldMat;

      var headBone = Kokboru.findBone(this.rider, 'Bip01 Head');
      if (headBone) {
        var kalpak = new THREE.Group();
        kalpak.position.set(0.11, 0.0, 0.0);
        kalpak.rotation.z = -Math.PI * 0.5;
        var brim = new THREE.Mesh(new THREE.CylinderGeometry(0.118, 0.138, 0.058, 16), refTrimMat);
        brim.position.y = 0.025;
        kalpak.add(brim);
        var crown = new THREE.Mesh(new THREE.ConeGeometry(0.115, 0.21, 8), feltHatMat);
        crown.position.y = 0.145;
        kalpak.add(crown);
        var tassel = new THREE.Mesh(new THREE.SphereGeometry(0.018, 8, 8), refGoldMat);
        tassel.position.y = 0.25;
        kalpak.add(tassel);
        headBone.add(kalpak);
      }

      if (rPelvis) {
        var belt = new THREE.Mesh(new THREE.TorusGeometry(0.17, 0.028, 8, 18), refTrimMat);
        belt.position.set(0.06, 0, 0);
        belt.rotation.y = Math.PI * 0.5;
        rPelvis.add(belt);
        var buckle = new THREE.Mesh(new THREE.BoxGeometry(0.04, 0.02, 0.07), refGoldMat);
        buckle.position.set(0.06, 0.175, 0);
        rPelvis.add(buckle);
      }
    } else if (Kokboru.kitSystem) {
      var eq = (Kokboru.saveManager && Kokboru.saveManager.data.equipment) || {};
      var defaultKitId = this.team === 'blue' ? (eq.selectedKitId || 'nat_red_white') : (eq.enemyKitId || 'club_osh');
      var activeKit = this.kitConfig || Kokboru.kitSystem.getKitById(defaultKitId);
      Kokboru.kitSystem.applyKitToEntity(this, activeKit, this.riderNumber, this.riderTag, this.headgear);
    }

    // Dynamic 3D leather reins connecting horse bit to rider's left hand
    var reinMat = new THREE.MeshStandardMaterial({ color: 0x2b180c, roughness: 0.72 });
    var reinGeo = new THREE.CylinderGeometry(0.008, 0.008, 1, 6);
    reinGeo.rotateX(Math.PI * 0.5);
    this.reinL = new THREE.Mesh(reinGeo, reinMat);
    this.reinR = new THREE.Mesh(reinGeo, reinMat);
    this.wrapper.add(this.reinL);
    this.wrapper.add(this.reinR);
  };

  HorsemanEntity.prototype.applyKit = function (kit, num, tag, headgear) {
    this.kitConfig = kit;
    if (typeof num !== 'undefined') this.riderNumber = num;
    if (typeof tag !== 'undefined') this.riderTag = tag;
    if (typeof headgear !== 'undefined') this.headgear = headgear;
    if (Kokboru.kitSystem && !this.isReferee) {
      Kokboru.kitSystem.applyKitToEntity(this, kit, this.riderNumber, this.riderTag, this.headgear);
    }
  };

  HorsemanEntity.prototype.applyHorseSkin = function (skinCfg) {
    if (!skinCfg || !this.horse) return;
    this.horseSkin = skinCfg;
    var THREE = global.THREE;
    var coatCol = new THREE.Color(skinCfg.coatHex || '#ffffff');
    var maneCol = new THREE.Color(skinCfg.maneHex || '#181412');
    var applyToRoot = function (root) {
      if (!root) return;
      root.traverse(function (obj) {
        if (!obj.isMesh || !obj.material) return;
        if (obj.userData && obj.userData.isKitOverlay) return;
        var mats = Array.isArray(obj.material) ? obj.material : [obj.material];
        for (var i = 0; i < mats.length; i++) {
          var m = mats[i];
          if (!m || !m.color) continue;
          var name = ((obj.name || '') + ' ' + (m.name || '')).toLowerCase();
          if (name.indexOf('eye') !== -1 || name.indexOf('cornea') !== -1 || name.indexOf('hoof') !== -1) continue;
          if (name.indexOf('mane') !== -1 || name.indexOf('tail') !== -1 || name.indexOf('hair') !== -1) {
            m.color.copy(maneCol);
          } else {
            m.color.copy(coatCol);
          }
          m.needsUpdate = true;
        }
      });
    };
    applyToRoot(this.horse);
    applyToRoot(this.horseMobile);

    if (this._blanketMat && Kokboru.kitSystem && Kokboru.kitSystem.makeOrnamentBeltTexture) {
      this._blanketMat.map = Kokboru.kitSystem.makeOrnamentBeltTexture({
        boots: skinCfg.blanketPrimary || '#7f1d1d',
        primary: skinCfg.blanketPrimary || '#7f1d1d',
        secondary: skinCfg.blanketTrim || '#eab308',
        ornament: true
      });
      this._blanketMat.needsUpdate = true;
    }
  };

  HorsemanEntity.prototype.setRiderVisible = function (visible) {
    if (this.riderMount) this.riderMount.visible = !!visible;
    if (this.reinL) this.reinL.visible = !!visible;
    if (this.reinR) this.reinR.visible = !!visible;
  };

  HorsemanEntity.prototype._updateReins = function () {
    if (!this.reinL || !this.reinL.visible || !this.horseMouthBone || !this.riderLeftHand) return;
    ensureScratch();
    _vBit.setFromMatrixPosition(this.horseMouthBone.matrixWorld);
    this.wrapper.worldToLocal(_vBit);
    _vHandL.setFromMatrixPosition(this.riderLeftHand.matrixWorld);
    this.wrapper.worldToLocal(_vHandL);
    if (this.riderRightHand) {
      _vHandR.setFromMatrixPosition(this.riderRightHand.matrixWorld);
      this.wrapper.worldToLocal(_vHandR);
    } else {
      _vHandR.copy(_vHandL);
    }

    _vBitL.copy(_vBit); _vBitL.x += 0.07; _vBitL.y += 0.02; _vBitL.z += 0.02;
    _vBitR.copy(_vBit); _vBitR.x -= 0.07; _vBitR.y += 0.02; _vBitR.z += 0.02;

    function placeStrap(mesh, a, b) {
      var dist = a.distanceTo(b);
      if (dist < 0.05 || dist > 3.0) { mesh.visible = false; return; }
      mesh.visible = true;
      mesh.position.copy(a).lerp(b, 0.5);
      mesh.scale.set(1, 1, dist);
      _vWorldAnchor.copy(b);
      mesh.parent.localToWorld(_vWorldAnchor);
      mesh.lookAt(_vWorldAnchor);
    }
    placeStrap(this.reinL, _vBitL, _vHandL);
    placeStrap(this.reinR, _vBitR, this.hasUlak ? _vHandL : _vHandR);
  };

  HorsemanEntity.prototype._switchClip = function (name, timeScale) {
    if (this.actions[name]) {
      if (this.activeClipName !== name) {
        var next = this.actions[name];
        next.reset();
        next.setEffectiveWeight(1);
        next.play();
        if (this.activeAction) {
          this.activeAction.crossFadeTo(next, 0.18, true);
        }
        this.activeAction = next;
        this.activeClipName = name;
      }
      if (this.activeAction) {
        this.activeAction.setEffectiveTimeScale(timeScale || 1.0);
      }
    }
    if (this.mobileActions && this.mobileActions[name]) {
      var mNext = this.mobileActions[name];
      if (this.mobileActiveAction !== mNext) {
        mNext.reset();
        mNext.setEffectiveWeight(1);
        mNext.play();
        if (this.mobileActiveAction) this.mobileActiveAction.crossFadeTo(mNext, 0.18, true);
        this.mobileActiveAction = mNext;
      }
      if (this.mobileActiveAction) this.mobileActiveAction.setEffectiveTimeScale(timeScale || 1.0);
    }
  };

  HorsemanEntity.prototype.switchRiderClip = function (name, timeScale, oneShotDuration) {
    if (!this.riderActions || !this.riderActions[name]) return;
    if (oneShotDuration) {
      this.actionAnimName = name;
      this.actionAnimTimer = oneShotDuration;
    }
    if (this.activeRiderClipName !== name) {
      var next = this.riderActions[name];
      next.reset();
      next.setEffectiveWeight(1);
      next.play();
      if (this.activeRiderAction) {
        this.activeRiderAction.crossFadeTo(next, 0.16, true);
      }
      this.activeRiderAction = next;
      this.activeRiderClipName = name;
    }
    if (this.activeRiderAction) {
      this.activeRiderAction.setEffectiveTimeScale(timeScale || 1.0);
    }
  };

  HorsemanEntity.prototype.updateMuscleDynamics = function (dt, isBraking) {
    var accel = (this.speed - this.prevSpeed) / Math.max(0.004, dt);
    this.prevSpeed = this.speed;
    this.accelSmoothed += (accel - this.accelSmoothed) * Math.min(1, dt * 8);

    var speedNorm = Math.min(1, this.speed / Math.max(1, this.sprintMaxSpeed));
    var stridePulse = 0.5 + 0.5 * Math.sin(performance.now() * 0.014 * (0.4 + speedNorm));

    // Propulsion (croup/hamstring/shoulder tension during acceleration & gallop)
    var prop = Math.min(1.0,
      Math.max(0, this.accelSmoothed / 10.0) * 0.65 +
      speedNorm * (0.35 + 0.35 * stridePulse)
    ) * this.muscleBoost;

    // Braking (pectoral chest & foreleg brace)
    var brake = Math.min(1.0,
      (isBraking || this.accelSmoothed < -4.5 || this.activeClipName === 'Stop')
        ? Math.min(1.0, Math.abs(Math.min(0, this.accelSmoothed)) / 12.0 + 0.45)
        : 0
    ) * this.muscleBoost;

    // Lateral turn flexion
    var turnAmt = Math.min(1.0, Math.abs(this.steerAngle) * 0.45) * this.muscleBoost;
    var turnL = this.steerAngle > 0.15 ? turnAmt : 0;
    var turnR = this.steerAngle < -0.15 ? turnAmt : 0;

    for (var i = 0; i < this.morphMeshes.length; i++) {
      var inf = this.morphMeshes[i].morphTargetInfluences;
      inf[0] = Math.min(1.3, prop);
      inf[1] = Math.min(1.3, brake);
      inf[2] = Math.min(1.2, turnL);
      inf[3] = Math.min(1.2, turnR);
    }

    // Subtle ribcage breathing expansion on Spine1
    if (this.horseSpine1Bone) {
      var breathRate = 2.6 + speedNorm * 4.5;
      var breath = Math.sin(performance.now() * 0.001 * breathRate) * (0.012 + speedNorm * 0.014);
      this.horseSpine1Bone.scale.set(
        this.horseSpine1RestScale.x,
        this.horseSpine1RestScale.y + breath * 0.6,
        this.horseSpine1RestScale.z + breath
      );
    }
  };

  HorsemanEntity.prototype.triggerTackle = function () {
    if (this.dashCooldown > 0 || this.stunTimer > 0 || this.stamina < 18) return false;
    this.stamina = Math.max(0, this.stamina - 22);
    this.dashTimer = 0.42;
    this.dashCooldown = 1.45;
    this.speed = Math.max(this.speed, this.sprintMaxSpeed * 1.12);
    return true;
  };

  HorsemanEntity.prototype.applyTurnBend = function (lodLevel) {
    if (!Kokboru.applyRootDeltaToBone) return;
    var tb = (lodLevel === 1 && this.turnBonesMob) ? this.turnBonesMob : this.turnBonesHQ;
    if (!tb || !tb.root) return;
    var normTurn = Math.max(-1.0, Math.min(1.0, this.steerSmoothed / 2.2));
    if (Math.abs(normTurn) < 0.015) return;

    ensureScratch();
    Kokboru.applyRootDeltaToBone(tb.root, tb.spine1, _vAxisY, normTurn * 3.0);
    Kokboru.applyRootDeltaToBone(tb.root, tb.spine2, _vAxisY, normTurn * 4.5);
    Kokboru.applyRootDeltaToBone(tb.root, tb.neck, _vAxisY, normTurn * 9.5);
    Kokboru.applyRootDeltaToBone(tb.root, tb.neck1, _vAxisY, normTurn * 7.0);
    Kokboru.applyRootDeltaToBone(tb.root, tb.head, _vAxisY, normTurn * 6.5);
    Kokboru.applyRootDeltaToBone(tb.root, tb.tail, _vAxisY, -normTurn * 7.0);
    Kokboru.applyRootDeltaToBone(tb.root, tb.tail1, _vAxisY, -normTurn * 6.0);
  };

  HorsemanEntity.prototype.applyControls = function (dt, input, bounds, dustPool, hoofPool) {
    if (this.dashTimer > 0) this.dashTimer = Math.max(0, this.dashTimer - dt);
    if (this.dashCooldown > 0) this.dashCooldown = Math.max(0, this.dashCooldown - dt);
    if (this.pickupCooldown > 0) this.pickupCooldown = Math.max(0, this.pickupCooldown - dt);
    if (this.actionAnimTimer > 0) {
      this.actionAnimTimer = Math.max(0, this.actionAnimTimer - dt);
      if (this.actionAnimTimer === 0) this.actionAnimName = null;
    }

    var isBraking = false;
    var rawSteer = 0;

    if (this.stunTimer > 0) {
      this.stunTimer = Math.max(0, this.stunTimer - dt);
      this.speed = Math.max(0, this.speed - 14 * dt);
      isBraking = true;
    } else {
      var isSprinting = !!input.sprint && this.stamina > 4 && (input.throttle > 0.25 || this.dashTimer > 0);
      if (isSprinting && this.dashTimer <= 0) {
        this.stamina = Math.max(0, this.stamina - 21 * dt);
      } else {
        this.stamina = Math.min(this.maxStamina, this.stamina + (this.staminaRecovRate || 14) * dt);
      }

      var maxSpd = (isSprinting || this.dashTimer > 0) ? this.sprintMaxSpeed : this.baseMaxSpeed;
      var targetSpeed = maxSpd * Math.max(0, Math.min(1, input.throttle || 0));
      if (this.dashTimer > 0) targetSpeed = this.sprintMaxSpeed * 1.15;
      if (this.hasUlak) targetSpeed *= 0.94;

      var diff = 0;
      var hasDesiredDir = !!input.desiredDir;
      var hasSteerX = !hasDesiredDir && Math.abs(input.steerX || 0) > 0.04;

      if (hasDesiredDir) {
        var targetH = Math.atan2(input.desiredDir.x, input.desiredDir.z);
        diff = targetH - this.heading;
        while (diff > Math.PI) diff -= Math.PI * 2;
        while (diff < -Math.PI) diff += Math.PI * 2;

        // No stationary tank-turret pivot! Horse must actively step forward to turn.
        if (Math.abs(diff) > 0.10 && targetSpeed < 2.2) {
          if ((input.throttle || 0) > 0.02 || Math.abs(diff) > 0.30) {
            targetSpeed = Math.max(targetSpeed, Math.min(4.2, 1.9 + Math.abs(diff) * 1.6));
          }
        }
        // Gather hindquarters slightly into sharp turns at full gallop
        if (targetSpeed > 8.5 && Math.abs(diff) > 0.72) {
          targetSpeed *= Math.max(0.72, 1.0 - (Math.abs(diff) - 0.72) * 0.22);
        }
      } else if (hasSteerX) {
        if (targetSpeed < 2.4) {
          targetSpeed = Math.max(targetSpeed, 2.4 * Math.min(1, Math.abs(input.steerX)));
        }
      }

      if (this.speed < targetSpeed) {
        this.speed = Math.min(targetSpeed, this.speed + this.accelRate * dt);
      } else {
        if (this.speed - targetSpeed > 4.0) isBraking = true;
        this.speed = Math.max(targetSpeed, this.speed - 16.5 * dt);
      }

      // Strictly forbid heading rotation when hooves are planted at zero speed (< 0.22 m/s)
      if (this.speed >= 0.22) {
        var u = Math.max(0, Math.min(1, (this.speed - 0.22) / 2.38));
        var speedRamp = u * u * (3 - 2 * u);
        var gaitArcRate = (2.55 - 0.83 * Math.min(1, Math.max(0, (this.speed - 4.0) / 14.0))) * (this.agilityFactor || 1.0);
        var effectiveTurnRate = speedRamp * gaitArcRate;

        if (hasDesiredDir) {
          var maxStep = effectiveTurnRate * dt;
          var deltaH = Math.abs(diff) > 0.01 ? Math.max(-maxStep, Math.min(maxStep, diff)) : 0;
          this.heading += deltaH;
          rawSteer = dt > 0.0005 ? (deltaH / dt) : 0;
        } else if (hasSteerX) {
          var deltaS = -input.steerX * effectiveTurnRate * dt;
          this.heading += deltaS;
          rawSteer = dt > 0.0005 ? (deltaS / dt) : 0;
        }
      }
    }

    this.steerAngle = rawSteer;
    this.steerSmoothed += (rawSteer - this.steerSmoothed) * Math.min(1, dt * 7.5);

    var sinH = Math.sin(this.heading);
    var cosH = Math.cos(this.heading);
    this.pos.x += sinH * this.speed * dt;
    this.pos.z += cosH * this.speed * dt;

    var limitX = bounds.halfW - 1.4;
    var limitZ = bounds.halfL - 1.4;
    if (this.pos.x > limitX) { this.pos.x = limitX; this.speed *= 0.7; }
    if (this.pos.x < -limitX) { this.pos.x = -limitX; this.speed *= 0.7; }
    if (this.pos.z > limitZ) { this.pos.z = limitZ; this.speed *= 0.7; }
    if (this.pos.z < -limitZ) { this.pos.z = -limitZ; this.speed *= 0.7; }

    this.wrapper.position.set(this.pos.x, 0, this.pos.z);
    this.wrapper.rotation.y = this.heading;
    // Negative Z rotation leans the horse INWARD toward +X on LEFT turns (steerSmoothed > 0)
    var targetBank = -Math.max(-0.22, Math.min(0.22, this.steerSmoothed * 0.08 * Math.min(1, this.speed / 9.5)));
    this.horseHolder.rotation.z += (targetBank - this.horseHolder.rotation.z) * Math.min(1, dt * 8);

    // Sync Rapier kinematic collider
    if (this.physicsBody && Kokboru.physics) {
      Kokboru.physics.syncHorseBody(this.physicsBody, this.pos.x, this.pos.z, this.heading);
    }

    // Select from all 8 Horse Clips
    if (input.forceClip) {
      this._switchClip(input.forceClip, input.forceTimeScale || 1.0);
    } else if (isBraking && this.speed > 3.2 && this.speed < 9.5) {
      this._switchClip('Stop', 1.15);
    } else if (this.speed > 14.2) {
      this._switchClip('Fast Gallop', 1.05 + (this.speed - 14.2) * 0.055);
    } else if (this.speed > 8.8) {
      this._switchClip('Gallop', 1.0 + (this.speed - 8.8) * 0.065);
    } else if (this.speed > 0.5 && this.speed <= 8.8 && Math.abs(this.steerSmoothed) > 0.65) {
      this._switchClip('Turn', 0.95 + Math.min(0.45, this.speed * 0.06));
    } else if (this.speed > 4.2) {
      this._switchClip('Trot', 0.95 + (this.speed - 4.2) * 0.1);
    } else if (this.speed > 0.25) {
      this._switchClip('Walk', 0.88 + this.speed * 0.14);
    } else {
      this._switchClip('Idle', 0.9);
    }

    // Update active LOD mixer, then layer dynamic left/right spine & neck turn bend
    var lodLevel = this.horseLod ? this.horseLod.getCurrentLevel() : 0;
    if (lodLevel === 1 && this.mobileMixer) {
      this.mobileMixer.update(dt);
    } else {
      this.mixer.update(dt);
    }
    this.applyTurnBend(lodLevel);

    // Update real-time anatomical muscle morphs & breathing
    this.updateMuscleDynamics(dt, isBraking);

    // Sync Rider clip & saddle bounce
    if (this.riderMixer) {
      if (this.actionAnimTimer > 0 && this.actionAnimName) {
        this.switchRiderClip(this.actionAnimName, 1.0);
      } else if (input.forceRiderClip) {
        this.switchRiderClip(input.forceRiderClip, 1.0);
      } else if (this.isReferee) {
        this.switchRiderClip('Referee', 0.9);
      } else if (this.hasUlak) {
        this.switchRiderClip('Holding ulak', 1.0 + (this.speed / 18) * 0.3);
      } else if (this.speed > 8.5) {
        this.switchRiderClip('Riding', 1.0 + (this.speed - 8.5) * 0.06);
      } else if (this.speed > 0.8) {
        this.switchRiderClip('Holding reins', 0.95);
      } else {
        this.switchRiderClip('Idle', 0.85);
      }
      this.riderMixer.update(dt);
    }

    var bounceDelta = this.pelvisBone ? (this.pelvisBone.position.y - this.pelvisRestY) * 0.48 : 0;
    this.riderMount.position.y = this.saddleBaseY + bounceDelta;
    this.riderMount.rotation.x = Math.min(0.22, (this.speed / this.sprintMaxSpeed) * 0.18);
    this.riderMount.rotation.z = this.horseHolder.rotation.z * 0.9;
    this.riderMount.rotation.y = Math.max(-0.18, Math.min(0.18, this.steerSmoothed * 0.07));
    this._updateReins();

    // Beacon pulse for Ulak carrier
    if (this.hasUlak) {
      this.headMarker.material.color.setHex(0xfacc15);
      this.headMarker.scale.setScalar(1.35 + Math.sin(performance.now() * 0.01) * 0.2);
    } else if (!this.isReferee) {
      this.headMarker.material.color.setHex(this.team === 'blue' ? 0x3b82f6 : 0xef4444);
      this.headMarker.scale.setScalar(1.0);
    }

    // Hoof dust particles, hoofprints & hoofbeat SFX
    if (this.speed > 5.8) {
      this.dustTimer += dt * (this.speed / 10);
      if (this.dustTimer >= 0.095) {
        this.dustTimer = 0;
        var hx = this.pos.x - sinH * 0.72 + (Math.random() - 0.5) * 0.45;
        var hz = this.pos.z - cosH * 0.72 + (Math.random() - 0.5) * 0.45;
        if (dustPool) {
          dustPool.spawn(hx, 0.12, hz, -sinH * 1.4, -cosH * 1.4, 0.75 + (this.speed / 18) * 0.65);
        }
        if (hoofPool && this.speed > 8.0) {
          hoofPool.stamp(hx, hz, this.heading);
        }
      }
    }

    if (this.isPlayer && this.speed > 1.8 && Kokboru.audioEngine) {
      var stepInterval = Math.max(0.14, 0.46 - (this.speed / 22) * 0.30);
      this.hoofTimer += dt;
      if (this.hoofTimer >= stepInterval) {
        this.hoofTimer = 0;
        Kokboru.audioEngine.playHoof(this.speed / this.sprintMaxSpeed);
      }
    }
  };

  function UlakEntity(scene, forceTier) {
    var THREE = global.THREE;
    this.state = 'GROUND'; // 'GROUND' | 'CARRIED' | 'THROWN'
    this.carrier = null;
    this.pos = new THREE.Vector3(0, 0.19, 0);
    this.vel = new THREE.Vector3(0, 0, 0);

    this.wrapper = new THREE.Group();
    this.wrapper.position.copy(this.pos);
    scene.add(this.wrapper);

    var uKey = Kokboru.assetLibrary.resolveUlakKey(forceTier);
    if (!Kokboru.assetLibrary.cache[uKey]) uKey = 'ulak';
    this.goat = Kokboru.assetLibrary.cloneSkinned(uKey);
    this.wrapper.add(this.goat);

    // Enlarged (+17.6%) authentic Ulak carcass (~1.16m) resting cleanly on Y = 0 turf
    this.goat.scale.setScalar(1.00);
    Kokboru.assetLibrary.poseUlakCarcass(this.goat);
    this.goat.rotation.z = Math.PI * 0.44;
    this.goat.position.set(0.42, 0.13, -0.14);
    this.goat.updateMatrixWorld(true);

    var ringGeo = new THREE.RingGeometry(0.72, 0.94, 24);
    ringGeo.rotateX(-Math.PI / 2);
    var ringMat = new THREE.MeshBasicMaterial({
      color: 0xfacc15,
      transparent: true,
      opacity: 0.88,
      side: THREE.DoubleSide
    });
    this.groundBeacon = new THREE.Mesh(ringGeo, ringMat);
    this.groundBeacon.position.y = -0.15;
    this.wrapper.add(this.groundBeacon);

    var beamGeo = new THREE.CylinderGeometry(0.06, 0.25, 3.4, 12, 1, true);
    var beamMat = new THREE.MeshBasicMaterial({
      color: 0xfde047,
      transparent: true,
      opacity: 0.28,
      side: THREE.DoubleSide,
      depthWrite: false
    });
    this.beam = new THREE.Mesh(beamGeo, beamMat);
    this.beam.position.y = 1.7;
    this.wrapper.add(this.beam);
  }

  UlakEntity.prototype.resetToCenter = function () {
    this.setCarrier(null);
    this.state = 'GROUND';
    this.pos.set(0, 0.19, 0);
    this.vel.set(0, 0, 0);
    this.wrapper.position.copy(this.pos);
    this.wrapper.rotation.set(0, Math.random() * Math.PI * 2, 0);
    this.groundBeacon.visible = true;
    this.beam.visible = true;
    if (Kokboru.physics && Kokboru.physics.ulakBody) {
      Kokboru.physics.setUlakCarried(0, 0.28, 0);
    }
  };

  UlakEntity.prototype.setCarrier = function (horseman) {
    if (this.carrier) {
      this.carrier.hasUlak = false;
    }
    this.carrier = horseman;
    if (horseman) {
      horseman.hasUlak = true;
      horseman.switchRiderClip('Picking up ulak', 1.35, 0.45);
      this.state = 'CARRIED';
      this.vel.set(0, 0, 0);
      this.groundBeacon.visible = false;
      this.beam.visible = false;
    } else {
      this.state = 'GROUND';
    }
  };

  UlakEntity.prototype.throwToward = function (targetX, targetZ, forwardHeading, power) {
    if (this.carrier) {
      this.carrier.pickupCooldown = 0.65;
      this.carrier.hasUlak = false;
      this.carrier.switchRiderClip('Throwing ulak', 1.25, 0.55);
    }
    this.carrier = null;
    this.state = 'THROWN';
    this.groundBeacon.visible = false;
    this.beam.visible = false;

    var dx = targetX - this.pos.x;
    var dz = targetZ - this.pos.z;
    var dist = Math.sqrt(dx * dx + dz * dz);
    if (dist > 0.1) {
      dx /= dist;
      dz /= dist;
    } else {
      dx = Math.sin(forwardHeading);
      dz = Math.cos(forwardHeading);
    }

    var horizSpeed = power || Math.min(18, Math.max(8, dist * 1.45));
    this.vel.set(dx * horizSpeed, 6.4, dz * horizSpeed);
    this.pos.y = 1.35;

    if (Kokboru.physics && Kokboru.physics.ulakBody) {
      Kokboru.physics.launchUlak(this.pos.x, this.pos.y, this.pos.z, this.vel.x, this.vel.y, this.vel.z);
    }
  };

  UlakEntity.prototype.knockLoose = function (dirX, dirZ) {
    if (this.carrier) {
      this.carrier.pickupCooldown = 1.1;
      this.carrier.hasUlak = false;
    }
    this.carrier = null;
    this.state = 'THROWN';
    this.groundBeacon.visible = false;
    this.beam.visible = false;
    this.vel.set(dirX * 7.5 + (Math.random() - 0.5) * 3, 5.5, dirZ * 7.5 + (Math.random() - 0.5) * 3);
    this.pos.y = 1.3;

    if (Kokboru.physics && Kokboru.physics.ulakBody) {
      Kokboru.physics.launchUlak(this.pos.x, this.pos.y, this.pos.z, this.vel.x, this.vel.y, this.vel.z);
    }
  };

  UlakEntity.prototype.update = function (dt, bounds, onGoal) {
    ensureScratch();
    if (this.state === 'CARRIED' && this.carrier) {
      this.carrier.ulakAnchor.getWorldPosition(_vWorldAnchor);
      var strideBob = Math.sin(performance.now() * 0.015) * 0.025 * Math.min(1, this.carrier.speed / 12);
      this.pos.copy(_vWorldAnchor);
      this.pos.y += strideBob;
      this.wrapper.position.copy(this.pos);
      this.wrapper.rotation.set(0.24 + strideBob * 1.4, this.carrier.heading + Math.PI * 0.4, 0.24);
      if (Kokboru.physics && Kokboru.physics.ulakBody) {
        Kokboru.physics.setUlakCarried(this.pos.x, this.pos.y, this.pos.z);
      }
      return;
    }

    if (this.state === 'THROWN') {
      if (Kokboru.physics && Kokboru.physics.ulakBody) {
        var rState = Kokboru.physics.getUlakState();
        if (rState) {
          this.pos.set(rState.x, Math.max(0.19, rState.y), rState.z);
          this.wrapper.position.copy(this.pos);
          this.wrapper.quaternion.set(rState.qx, rState.qy, rState.qz, rState.qw);
          if (rState.y <= 0.42 && rState.speed < 0.75) {
            this.state = 'GROUND';
            this.pos.y = 0.19;
            this.wrapper.position.copy(this.pos);
            this.wrapper.rotation.set(0, this.wrapper.rotation.y, 0);
            this.groundBeacon.visible = true;
            this.beam.visible = true;
          }
        }
      } else {
        this.vel.y -= 16.5 * dt;
        this.pos.x += this.vel.x * dt;
        this.pos.y += this.vel.y * dt;
        this.pos.z += this.vel.z * dt;
        this.wrapper.rotation.x += 5.5 * dt;
        this.wrapper.rotation.y += 3.2 * dt;
        if (this.pos.y <= 0.16) {
          this.pos.y = 0.16;
          if (Math.abs(this.vel.y) > 2.2) {
            this.vel.y = -this.vel.y * 0.32;
            this.vel.x *= 0.65;
            this.vel.z *= 0.65;
          } else {
            this.vel.set(0, 0, 0);
            this.state = 'GROUND';
            this.wrapper.rotation.set(0, this.wrapper.rotation.y, 0);
            this.groundBeacon.visible = true;
            this.beam.visible = true;
          }
        }
        this.pos.x = Math.max(-bounds.halfW + 1, Math.min(bounds.halfW - 1, this.pos.x));
        this.pos.z = Math.max(-bounds.halfL + 1, Math.min(bounds.halfL - 1, this.pos.z));
        this.wrapper.position.copy(this.pos);
      }

      if (bounds && bounds.kazanZ) {
        var dBlue = Math.hypot(this.pos.x, this.pos.z + bounds.kazanZ);
        var dRed = Math.hypot(this.pos.x, this.pos.z - bounds.kazanZ);
        if (dRed <= bounds.kazanR && this.pos.y <= 2.1) {
          if (onGoal) onGoal('blue');
          return;
        }
        if (dBlue <= bounds.kazanR && this.pos.y <= 2.1) {
          if (onGoal) onGoal('red');
          return;
        }
      }
      return;
    }

    var pulse = 1.0 + Math.sin(performance.now() * 0.006) * 0.14;
    this.groundBeacon.scale.setScalar(pulse);
    this.beam.material.opacity = 0.2 + Math.sin(performance.now() * 0.005) * 0.08;
  };

  // Mounted 3D Kyrgyz Referee (Калыс) riding Ak-Boz At stallion
  function RefereeEntity(scene, tier) {
    this.entity = new HorsemanEntity({
      id: 90,
      team: 'referee',
      riderTeam: 'referee',
      horseKey: 'horseReferee',
      isPlayer: false,
      name: 'Калыс (Судья)',
      x: -18,
      z: 0,
      heading: Math.PI * 0.5,
      scene: scene,
      forceQuality: tier,
      enableLOD: tier === 'HIGH'
    });
    this.entity.groundRing.visible = false;
    this.entity.headMarker.scale.setScalar(0.85);
    this.whistleCooldown = 0;
  }

  RefereeEntity.prototype.signalWhistle = function () {
    this.entity.switchRiderClip('Referee', 1.35, 1.4);
  };

  RefereeEntity.prototype.update = function (dt, ulak, riders, bounds, dustPool) {
    var THREE = global.THREE;
    // Stay 11m laterally off the Ulak action so referee never blocks play
    var sideX = ulak.pos.x > 0 ? Math.max(-bounds.halfW + 4, ulak.pos.x - 13) : Math.min(bounds.halfW - 4, ulak.pos.x + 13);
    var targetZ = Math.max(-bounds.halfL + 10, Math.min(bounds.halfL - 10, ulak.pos.z * 0.85));
    var dx = sideX - this.entity.pos.x;
    var dz = targetZ - this.entity.pos.z;
    var dist = Math.hypot(dx, dz);

    var desiredDir = null;
    var throttle = 0;
    if (dist > 2.5) {
      desiredDir = new THREE.Vector3(dx / dist, 0, dz / dist);
      throttle = Math.min(0.85, dist / 14);
    } else {
      // Face toward Ulak
      var ux = ulak.pos.x - this.entity.pos.x;
      var uz = ulak.pos.z - this.entity.pos.z;
      if (Math.hypot(ux, uz) > 0.5) {
        desiredDir = new THREE.Vector3(ux, 0, uz).normalize();
      }
      throttle = 0;
    }

    this.entity.applyControls(dt, {
      steerX: 0,
      throttle: throttle,
      desiredDir: desiredDir,
      sprint: dist > 18
    }, bounds, dustPool);
  };

  // Real 3D Animated Spectators (spectator.glb) around grandstands and sidelines
  function SpectatorCrowd(scene, placements, tier) {
    this.members = [];
    this.cheerTimer = 0;
    if (!Kokboru.assetLibrary.cache.spectator || !placements || placements.length === 0) return;

    for (var i = 0; i < placements.length; i++) {
      var p = placements[i];
      var model = Kokboru.assetLibrary.cloneSkinned('spectator');
      if (!model) continue;

      placeGroundedHuman(model);
      Kokboru.assetLibrary.poseSpectatorStanding(model);

      var wrap = new global.THREE.Group();
      wrap.position.set(p.x, p.y || 0, p.z);
      wrap.rotation.y = p.rotY || 0;
      wrap.add(model);

      // Authentic Kyrgyz Ak-Kalpak on spectators too
      var head = Kokboru.findBone(model, 'Bip01 Head');
      if (head) {
        var kalpak = new global.THREE.Mesh(
          new global.THREE.ConeGeometry(0.11, 0.19, 6),
          new global.THREE.MeshStandardMaterial({ color: (i % 3 === 0) ? 0xeab308 : 0xf1f5f9, roughness: 0.9 })
        );
        kalpak.position.set(0.16, 0, 0);
        kalpak.rotation.z = -Math.PI * 0.5;
        head.add(kalpak);
      }

      scene.add(wrap);

      // Animate subset or all spectators cleanly
      var mixer = new global.THREE.AnimationMixer(model);
      var clips = Kokboru.assetLibrary.createRiderClips(model);
      var cheerAction = null;
      var idleAction = null;
      for (var c = 0; c < clips.length; c++) {
        if (clips[c].name === 'Cheer') cheerAction = mixer.clipAction(clips[c]);
        if (clips[c].name === 'Idle') idleAction = mixer.clipAction(clips[c]);
      }
      if (idleAction) {
        idleAction.time = (i * 0.37) % 2.0;
        idleAction.play();
      }

      this.members.push({
        wrap: wrap,
        mixer: mixer,
        idleAction: idleAction,
        cheerAction: cheerAction,
        cheering: false,
        phase: i * 0.7
      });
    }
  }

  SpectatorCrowd.prototype.triggerCheer = function (duration) {
    this.cheerTimer = duration || 3.2;
    for (var i = 0; i < this.members.length; i++) {
      var m = this.members[i];
      if (m.cheerAction && !m.cheering) {
        m.cheering = true;
        m.cheerAction.reset();
        m.cheerAction.setEffectiveTimeScale(0.85 + (i % 4) * 0.12);
        m.cheerAction.play();
        if (m.idleAction) m.idleAction.crossFadeTo(m.cheerAction, 0.2, true);
      }
    }
  };

  SpectatorCrowd.prototype.update = function (dt) {
    if (this.members.length === 0) return;
    if (this.cheerTimer > 0) {
      this.cheerTimer = Math.max(0, this.cheerTimer - dt);
      if (this.cheerTimer === 0) {
        for (var i = 0; i < this.members.length; i++) {
          var m = this.members[i];
          if (m.cheering && m.idleAction && m.cheerAction) {
            m.cheering = false;
            m.idleAction.reset();
            m.idleAction.play();
            m.cheerAction.crossFadeTo(m.idleAction, 0.35, true);
          }
        }
      }
    }
    for (var j = 0; j < this.members.length; j++) {
      this.members[j].mixer.update(dt);
    }
  };

  Kokboru.DustPool = DustPool;
  Kokboru.HoofprintPool = HoofprintPool;
  Kokboru.HorsemanEntity = HorsemanEntity;
  Kokboru.UlakEntity = UlakEntity;
  Kokboru.RefereeEntity = RefereeEntity;
  Kokboru.SpectatorCrowd = SpectatorCrowd;
})(window);
