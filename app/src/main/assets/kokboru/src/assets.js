(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var MODEL_MANIFEST = {
    horseBayHQ: 'horse_hq.glb',
    horseBayMobile: 'horse_mobile.glb',
    horseBuckskinHQ: 'horse_buckskin_hq.glb',
    horseBuckskinMobile: 'horse_buckskin_mobile.glb',
    horseReferee: 'horse_referee.glb',
    horseRefereeMobile: 'horse_referee_mobile.glb',
    riderRed: 'rider_red.glb',
    riderRedMobile: 'rider_red_mobile.glb',
    referee: 'referee.glb',
    spectator: 'spectator.glb',
    ulak: 'ulak.glb',
    ulakMobile: 'ulak_mobile.glb',
    mountain1: 'mountain_01.glb',
    mountain2: 'mountain_02.glb',
    tree1: 'tree_01.glb',
    grass1: 'grass01.glb',
    grass2: 'grass02.glb',
    bush1: 'bush01.glb'
  };

  var GLTF_MANIFEST = {
    stonePit: 'stone_pit/stone_fire_pit_1k.gltf'
  };

  var PBR_TEXTURES = [
    'grass_ground',
    'sparse_grass',
    'park_dirt',
    'wool_boucle',
    'weathered_brown_planks',
    'stone_wall'
  ];

  function AssetLibrary() {
    this.cache = {};
    this.pbr = {};
    this.loaded = false;
    this.qualityTier = 'HIGH'; // 'HIGH' | 'MOBILE'
  }

  AssetLibrary.prototype.setQualityTier = function (tier) {
    this.qualityTier = tier === 'MOBILE' ? 'MOBILE' : 'HIGH';
  };

  AssetLibrary.prototype.resolveHorseKey = function (baseCoat, forceTier) {
    var tier = forceTier || this.qualityTier;
    if (baseCoat === 'horseBuckskin') {
      return tier === 'MOBILE' ? 'horseBuckskinMobile' : 'horseBuckskinHQ';
    }
    if (baseCoat === 'horseReferee') {
      return tier === 'MOBILE' ? 'horseRefereeMobile' : 'horseReferee';
    }
    return tier === 'MOBILE' ? 'horseBayMobile' : 'horseBayHQ';
  };

  AssetLibrary.prototype.resolveRiderKey = function (teamOrRole, forceTier) {
    var tier = forceTier || this.qualityTier;
    if (teamOrRole === 'referee') return 'referee';
    if (teamOrRole === 'spectator') return 'spectator';
    return tier === 'MOBILE' ? 'riderRedMobile' : 'riderRed';
  };

  AssetLibrary.prototype.resolveUlakKey = function (forceTier) {
    var tier = forceTier || this.qualityTier;
    return tier === 'MOBILE' ? 'ulakMobile' : 'ulak';
  };

  AssetLibrary.prototype._loadSingleGlb = function (key, fileName) {
    var THREE = global.THREE;
    return new Promise(function (resolve, reject) {
      var loader = new THREE.GLTFLoader();
      var readyPromise = (global.MeshoptDecoder && global.MeshoptDecoder.ready)
        ? Promise.race([
            global.MeshoptDecoder.ready,
            new Promise(function (res) { setTimeout(res, 3500); })
          ])
        : Promise.resolve();

      var xhr = new XMLHttpRequest();
      xhr.open('GET', './models/' + fileName, true);
      xhr.responseType = 'arraybuffer';
      xhr.timeout = 14000;

      xhr.ontimeout = function () {
        reject(new Error('Timeout loading models/' + fileName));
      };

      xhr.onload = function () {
        if (xhr.status !== 200 && xhr.status !== 0) {
          reject(new Error('HTTP ' + xhr.status + ' for models/' + fileName));
          return;
        }
        var buffer = xhr.response;
        if (!buffer || buffer.byteLength === 0) {
          reject(new Error('Empty GLB models/' + fileName));
          return;
        }
        readyPromise.then(function () {
          if (global.MeshoptDecoder && typeof loader.setMeshoptDecoder === 'function') {
            loader.setMeshoptDecoder(global.MeshoptDecoder);
          }
          loader.parse(
            buffer,
            './models/',
            function (gltf) {
              var isHorse = key.indexOf('horse') === 0;
              var isHorseHQ = isHorse && key.indexOf('Mobile') === -1;
              var isHuman = key.indexOf('rider') === 0 || key === 'referee' || key === 'spectator';
              var isUlak = key.indexOf('ulak') === 0;

              gltf.scene.traverse(function (obj) {
                if (obj.isMesh) {
                  obj.castShadow = key !== 'spectator';
                  obj.receiveShadow = true;
                  obj.frustumCulled = false;

                  var maxAniso = (Kokboru.settingsManager && Kokboru.settingsManager.maxAnisotropy) || 8;
                  if (isHorse && obj.material) {
                    var mats = Array.isArray(obj.material) ? obj.material : [obj.material];
                    for (var m = 0; m < mats.length; m++) {
                      var mat = mats[m];
                      if (!mat) continue;
                      if (m === 0) {
                        // Coat & anatomical muscle specular/normal response
                        mat.metalness = 0.05;
                        mat.roughness = isHorseHQ ? 0.44 : 0.54;
                        mat.envMapIntensity = 0.72;
                        if (mat.normalScale) {
                          mat.normalScale.set(isHorseHQ ? 1.42 : 1.1, isHorseHQ ? 1.42 : 1.1);
                        }
                      } else {
                        mat.metalness = 0.08;
                        mat.roughness = 0.65;
                        mat.envMapIntensity = 0.55;
                      }
                      [mat.map, mat.normalMap, mat.roughnessMap].forEach(function (tx) {
                        if (tx) {
                          tx.anisotropy = isHorseHQ ? maxAniso : Math.min(4, maxAniso);
                          tx.minFilter = THREE.LinearMipmapLinearFilter;
                          tx.magFilter = THREE.LinearFilter;
                          tx.needsUpdate = true;
                        }
                      });
                    }
                  } else if ((isHuman || isUlak) && obj.material) {
                    var hmats = Array.isArray(obj.material) ? obj.material : [obj.material];
                    for (var h = 0; h < hmats.length; h++) {
                      var hm = hmats[h];
                      if (!hm) continue;
                      if (typeof hm.metalness === 'number') hm.metalness = Math.min(hm.metalness, 0.08);
                      if (typeof hm.roughness === 'number') hm.roughness = Math.max(hm.roughness, 0.68);
                      hm.envMapIntensity = 0.55;
                      [hm.map, hm.normalMap, hm.roughnessMap].forEach(function (htx) {
                        if (htx) {
                          htx.anisotropy = maxAniso;
                          htx.minFilter = THREE.LinearMipmapLinearFilter;
                          htx.magFilter = THREE.LinearFilter;
                        }
                      });
                    }
                  }
                }
              });
              resolve({ key: key, file: fileName, gltf: gltf });
            },
            function (err) {
              reject(err || new Error('GLTF parse error ' + fileName));
            }
          );
        }, reject);
      };

      xhr.onerror = function () {
        reject(new Error('Network error loading models/' + fileName));
      };
      xhr.send();
    });
  };

  AssetLibrary.prototype._loadSingleGltf = function (key, relPath) {
    var THREE = global.THREE;
    return new Promise(function (resolve, reject) {
      var loader = new THREE.GLTFLoader();
      loader.load(
        './models/' + relPath,
        function (gltf) {
          gltf.scene.traverse(function (obj) {
            if (obj.isMesh) {
              obj.castShadow = true;
              obj.receiveShadow = true;
              obj.frustumCulled = false;
            }
          });
          resolve({ key: key, file: relPath, gltf: gltf });
        },
        undefined,
        function (err) {
          reject(err || new Error('Failed loading models/' + relPath));
        }
      );
    });
  };

  AssetLibrary.prototype._loadPbrPair = function (name) {
    var THREE = global.THREE;
    var texLoader = new THREE.TextureLoader();

    function loadOne(url, isSrgb) {
      return new Promise(function (resolve, reject) {
        texLoader.load(
          url,
          function (tex) {
            tex.wrapS = THREE.RepeatWrapping;
            tex.wrapT = THREE.RepeatWrapping;
            tex.anisotropy = (Kokboru.settingsManager && Kokboru.settingsManager.maxAnisotropy) || 8;
            tex.minFilter = THREE.LinearMipmapLinearFilter;
            tex.magFilter = THREE.LinearFilter;
            if (isSrgb) tex.encoding = THREE.sRGBEncoding;
            resolve(tex);
          },
          undefined,
          function () {
            reject(new Error('Texture load failed: ' + url));
          }
        );
      });
    }

    return Promise.all([
      loadOne('./textures/pbr/' + name + '_diff.jpg', true),
      loadOne('./textures/pbr/' + name + '_nor.jpg', false)
    ]).then(function (pair) {
      return { name: name, map: pair[0], normalMap: pair[1] };
    });
  };

  AssetLibrary.prototype.preloadAll = function (onProgress) {
    var self = this;
    if (this.loaded) {
      if (onProgress) onProgress(100, 'Готово');
      return Promise.resolve(this.cache);
    }

    var OPTIONAL_KEYS = {
      horseBayMobile: true,
      horseBuckskinMobile: true,
      horseReferee: true,
      horseRefereeMobile: true,
      riderBlueMobile: true,
      riderRedMobile: true,
      ulakMobile: true,
      referee: true,
      spectator: true,
      stonePit: true,
      mountain1: true,
      mountain2: true,
      tree1: true,
      grass1: true,
      grass2: true,
      bush1: true
    };

    var tasks = [];
    var glbKeys = Object.keys(MODEL_MANIFEST);
    for (var i = 0; i < glbKeys.length; i++) {
      (function (k) {
        tasks.push({
          label: MODEL_MANIFEST[k],
          optional: !!OPTIONAL_KEYS[k],
          run: function () {
            return self._loadSingleGlb(k, MODEL_MANIFEST[k]).then(function (res) {
              self.cache[k] = res.gltf;
            });
          }
        });
      })(glbKeys[i]);
    }

    var gltfKeys = Object.keys(GLTF_MANIFEST);
    for (var j = 0; j < gltfKeys.length; j++) {
      (function (k) {
        tasks.push({
          label: GLTF_MANIFEST[k],
          optional: !!OPTIONAL_KEYS[k],
          run: function () {
            return self._loadSingleGltf(k, GLTF_MANIFEST[k]).then(function (res) {
              self.cache[k] = res.gltf;
            });
          }
        });
      })(gltfKeys[j]);
    }

    for (var p = 0; p < PBR_TEXTURES.length; p++) {
      (function (texName) {
        tasks.push({
          label: 'PBR: ' + texName,
          optional: true,
          run: function () {
            return self._loadPbrPair(texName).then(function (pair) {
              self.pbr[texName] = pair;
            });
          }
        });
      })(PBR_TEXTURES[p]);
    }

    var total = tasks.length;
    var done = 0;

    function runWithTimeout(task) {
      return new Promise(function (resolve, reject) {
        var settled = false;
        var timer = setTimeout(function () {
          if (settled) return;
          settled = true;
          reject(new Error('Timeout: ' + task.label));
        }, 14000);
        task.run().then(function () {
          if (settled) return;
          settled = true;
          clearTimeout(timer);
          resolve();
        }, function (err) {
          if (settled) return;
          settled = true;
          clearTimeout(timer);
          reject(err);
        });
      });
    }

    function runNext(idx) {
      if (idx >= total) {
        self.loaded = true;
        return Promise.resolve(self.cache);
      }
      var t = tasks[idx];
      return runWithTimeout(t).then(function () {
        done++;
        if (onProgress) {
          onProgress(Math.round((done / total) * 100), 'Загрузка 3D-моделей: ' + t.label);
        }
        return runNext(idx + 1);
      }, function (err) {
        if (t.optional) {
          console.warn('Optional asset skipped:', t.label, err);
          done++;
          if (onProgress) {
            onProgress(Math.round((done / total) * 100), 'Загрузка 3D-ресурсов: ' + t.label);
          }
          return runNext(idx + 1);
        }
        return Promise.reject(err);
      });
    }

    return runNext(0);
  };

  AssetLibrary.prototype.getPbrMaterial = function (name, repX, repY, extra) {
    var THREE = global.THREE;
    var pair = this.pbr[name];
    var opts = extra || {};
    var matOpts = {
      roughness: typeof opts.roughness === 'number' ? opts.roughness : 0.88,
      metalness: typeof opts.metalness === 'number' ? opts.metalness : 0.04,
      envMapIntensity: typeof opts.envMapIntensity === 'number' ? opts.envMapIntensity : 0.45,
      color: opts.color || 0xffffff
    };
    var maxAniso = (Kokboru.settingsManager && Kokboru.settingsManager.maxAnisotropy) || 8;
    if (pair) {
      var map = pair.map.clone();
      map.needsUpdate = true;
      map.anisotropy = maxAniso;
      map.repeat.set(repX || 1, repY || 1);
      var nor = pair.normalMap.clone();
      nor.needsUpdate = true;
      nor.anisotropy = maxAniso;
      nor.repeat.set(repX || 1, repY || 1);
      matOpts.map = map;
      matOpts.normalMap = nor;
      matOpts.normalScale = new THREE.Vector2(opts.normalScale || 0.85, opts.normalScale || 0.85);
    }
    return new THREE.MeshStandardMaterial(matOpts);
  };

  AssetLibrary.prototype.cloneStatic = function (key) {
    var entry = this.cache[key];
    if (!entry) return null;
    return entry.scene.clone(true);
  };

  AssetLibrary.prototype.cloneSkinned = function (key) {
    var entry = this.cache[key];
    if (!entry) return null;
    var cloned;
    if (global.THREE && global.THREE.SkeletonUtils) {
      cloned = global.THREE.SkeletonUtils.clone(entry.scene);
    } else {
      cloned = entry.scene.clone(true);
    }
    // Clone materials per instance so wireframe/texture inspection toggles don't bleed across entities
    cloned.traverse(function (o) {
      if (o.isMesh && o.material) {
        if (Array.isArray(o.material)) {
          o.material = o.material.map(function (m) { return m.clone(); });
        } else {
          o.material = o.material.clone();
        }
      }
    });
    return cloned;
  };

  function findBone(root, rawName) {
    if (!root || !rawName) return null;
    var THREE = global.THREE;
    return root.getObjectByName(rawName)
      || root.getObjectByName(rawName.replace(/\s+/g, '_'))
      || (THREE && THREE.PropertyBinding
        ? root.getObjectByName(THREE.PropertyBinding.sanitizeNodeName(rawName))
        : null);
  }

  // Root-relative delta rotation (100% invariant to wrapper.rotation.y heading!)
  function applyRootDeltaToBone(root, bone, rootAxis, deg) {
    if (!root || !bone || !bone.parent || !deg) return;
    var THREE = global.THREE;
    root.updateMatrixWorld(true);
    var rootWorldQ = new THREE.Quaternion();
    root.getWorldQuaternion(rootWorldQ);
    var parentWorldQ = new THREE.Quaternion();
    bone.parent.getWorldQuaternion(parentWorldQ);
    var parentRelQ = rootWorldQ.clone().invert().multiply(parentWorldQ);
    var localAxis = rootAxis.clone().applyQuaternion(parentRelQ.invert()).normalize();
    var deltaQ = new THREE.Quaternion().setFromAxisAngle(localAxis, THREE.MathUtils.degToRad(deg));
    bone.quaternion.premultiply(deltaQ);
  }

  // Build root-relative quaternion keyframe tracks supporting multi-axis per bone
  function buildBoneTracks(root, times, boneDefs) {
    var THREE = global.THREE;
    var tracks = [];
    root.updateMatrixWorld(true);
    var rootWorldQ = new THREE.Quaternion();
    root.getWorldQuaternion(rootWorldQ);
    var rootInvQ = rootWorldQ.clone().invert();

    for (var b = 0; b < boneDefs.length; b++) {
      var def = boneDefs[b];
      var bone = findBone(root, def.name);
      if (!bone || !bone.parent) continue;

      var parentWorldQ = new THREE.Quaternion();
      bone.parent.getWorldQuaternion(parentWorldQ);
      var parentRelQ = rootInvQ.clone().multiply(parentWorldQ);
      var parentRelInvQ = parentRelQ.clone().invert();

      var axis1 = (def.axis || new THREE.Vector3(1, 0, 0)).clone().applyQuaternion(parentRelInvQ).normalize();
      var axis2 = def.axis2 ? def.axis2.clone().applyQuaternion(parentRelInvQ).normalize() : null;
      var restQ = bone.quaternion.clone();

      var values = [];
      for (var i = 0; i < times.length; i++) {
        var fq = restQ.clone();
        if (def.angles && def.angles[i]) {
          var q1 = new THREE.Quaternion().setFromAxisAngle(axis1, THREE.MathUtils.degToRad(def.angles[i]));
          fq.premultiply(q1);
        }
        if (axis2 && def.angles2 && def.angles2[i]) {
          var q2 = new THREE.Quaternion().setFromAxisAngle(axis2, THREE.MathUtils.degToRad(def.angles2[i]));
          fq.premultiply(q2);
        }
        values.push(fq.x, fq.y, fq.z, fq.w);
      }
      tracks.push(new THREE.QuaternionKeyframeTrack(bone.name + '.quaternion', times, values));
    }
    return tracks;
  }

  // ALL 8 REQUIRED HORSE ANIMATION CLIPS (full skeleton: legs, fetlocks, hooves, spine, neck, head, ears, tail)
  AssetLibrary.prototype.createHorseClips = function (horseRoot) {
    var THREE = global.THREE;
    var axisX = new THREE.Vector3(1, 0, 0);
    var axisY = new THREE.Vector3(0, 1, 0);
    var axisZ = new THREE.Vector3(0, 0, 1);
    var times5 = [0, 0.25, 0.5, 0.75, 1.0];

    function makeClip(name, cfg, duration) {
      var dur = duration || 1.0;
      var tArr = times5.map(function (t) { return t * dur; });
      var defs = [
        { name: 'horse L UpperArm', axis: axisX, angles: cfg.flUpper, axis2: cfg.flUpperYaw ? axisY : null, angles2: cfg.flUpperYaw },
        { name: 'horse L Forearm', axis: axisX, angles: cfg.flLower },
        { name: 'horse L Hand', axis: axisX, angles: cfg.flHand || [0, 0, 0, 0, 0] },
        { name: 'horse L Finger0', axis: axisX, angles: cfg.flHoof || [0, 0, 0, 0, 0] },

        { name: 'horse R UpperArm', axis: axisX, angles: cfg.frUpper, axis2: cfg.frUpperYaw ? axisY : null, angles2: cfg.frUpperYaw },
        { name: 'horse R Forearm', axis: axisX, angles: cfg.frLower },
        { name: 'horse R Hand', axis: axisX, angles: cfg.frHand || [0, 0, 0, 0, 0] },
        { name: 'horse R Finger0', axis: axisX, angles: cfg.frHoof || [0, 0, 0, 0, 0] },

        { name: 'horse L Thigh', axis: axisX, angles: cfg.hlUpper },
        { name: 'horse L Calf', axis: axisX, angles: cfg.hlLower },
        { name: 'horse L Foot', axis: axisX, angles: cfg.hlFoot || [0, 0, 0, 0, 0] },
        { name: 'horse L Toe0', axis: axisX, angles: cfg.hlHoof || [0, 0, 0, 0, 0] },

        { name: 'horse R Thigh', axis: axisX, angles: cfg.hrUpper },
        { name: 'horse R Calf', axis: axisX, angles: cfg.hrLower },
        { name: 'horse R Foot', axis: axisX, angles: cfg.hrFoot || [0, 0, 0, 0, 0] },
        { name: 'horse R Toe0', axis: axisX, angles: cfg.hrHoof || [0, 0, 0, 0, 0] },

        { name: 'horse Pelvis', axis: axisX, angles: cfg.pelvis || [0, 0, 0, 0, 0], axis2: cfg.pelvisYaw ? axisY : null, angles2: cfg.pelvisYaw },
        { name: 'horse Spine', axis: axisX, angles: cfg.spine0 || [0, 0, 0, 0, 0], axis2: cfg.spineYaw ? axisY : null, angles2: cfg.spineYaw },
        { name: 'horse Spine1', axis: axisX, angles: cfg.spine },
        { name: 'horse Spine2', axis: axisX, angles: cfg.spine2 || [0, 0, 0, 0, 0] },
        { name: 'horse Neck', axis: axisX, angles: cfg.neck, axis2: cfg.neckYaw ? axisY : null, angles2: cfg.neckYaw },
        { name: 'horse Neck1', axis: axisX, angles: cfg.neck1 || [0, 0, 0, 0, 0] },
        { name: 'horse Head', axis: axisX, angles: cfg.head, axis2: cfg.headYaw ? axisY : null, angles2: cfg.headYaw },
        { name: 'horse Ear L', axis: axisX, angles: cfg.earL || [0, 6, 0, -4, 0] },
        { name: 'horse Ear R', axis: axisX, angles: cfg.earR || [0, -4, 0, 6, 0] },
        { name: 'horse Tail', axis: axisX, angles: cfg.tail, axis2: cfg.tailYaw ? axisY : null, angles2: cfg.tailYaw },
        { name: 'horse Tail1', axis: axisX, angles: cfg.tail1, axis2: cfg.tailYaw ? axisY : null, angles2: cfg.tailYaw },
        { name: 'horse Tail2', axis: axisX, angles: cfg.tail2 || cfg.tail1 },
        { name: 'horse Tail3', axis: axisX, angles: cfg.tail3 || [-5, -4, -5, -4, -5] }
      ];

      var tracks = buildBoneTracks(horseRoot, tArr, defs);

      if (cfg.bounce || cfg.bounceArr) {
        var pelvis = findBone(horseRoot, 'Bip01');
        if (pelvis) {
          var rp = pelvis.position.clone();
          var b = cfg.bounceArr || [0, cfg.bounce, -cfg.bounce * 0.45, cfg.bounce, 0];
          tracks.push(new THREE.VectorKeyframeTrack(pelvis.name + '.position', tArr, [
            rp.x, rp.y + b[0], rp.z,
            rp.x, rp.y + b[1], rp.z,
            rp.x, rp.y + b[2], rp.z,
            rp.x, rp.y + b[3], rp.z,
            rp.x, rp.y + b[4], rp.z
          ]));
        }
      }
      return new THREE.AnimationClip(name, dur, tracks);
    }

    return [
      makeClip('Idle', {
        flUpper: [0, 0.8, 0, -0.8, 0],
        flLower: [0, 0, 0, 0, 0],
        frUpper: [0, -0.8, 0, 0.8, 0],
        frLower: [0, 0, 0, 0, 0],
        hlUpper: [0, 0, 0, 0, 0],
        hlLower: [0, 0, 0, 0, 0],
        hrUpper: [0, 0, 0, 0, 0],
        hrLower: [0, 0, 0, 0, 0],
        spine: [0, -1.4, 0, 1.2, 0],
        spine2: [0, 1.2, 0, -1.0, 0],
        neck: [0, -2.5, 0, 2.2, 0],
        neckYaw: [-2, 4, 2, -4, -2],
        head: [0, 3.0, 0, -2.5, 0],
        earL: [0, 10, -4, 6, 0],
        earR: [4, -6, 8, 0, 4],
        tail: [-35, -33, -35, -33, -35],
        tailYaw: [0, 6, 0, -6, 0],
        tail1: [-32, -30, -33, -31, -32],
        tail2: [-14, -12, -16, -13, -14],
        tail3: [-6, -4, -7, -5, -6]
      }, 2.4),

      makeClip('Graze', {
        flUpper: [4, 5, 4, 5, 4],
        flLower: [0, 0, 0, 0, 0],
        frUpper: [-3, -2, -3, -2, -3],
        frLower: [0, 0, 0, 0, 0],
        hlUpper: [0, 0, 0, 0, 0],
        hlLower: [0, 0, 0, 0, 0],
        hrUpper: [0, 0, 0, 0, 0],
        hrLower: [0, 0, 0, 0, 0],
        spine: [2, 3, 2, 3, 2],
        spine2: [4, 6, 5, 6, 4],
        neck: [42, 60, 63, 58, 42],
        neck1: [16, 24, 26, 22, 16],
        neckYaw: [-3, 3, 5, -2, -3],
        head: [-10, -18, -14, -20, -10],
        headYaw: [-2, 4, -3, 3, -2],
        earL: [4, 10, 2, 8, 4],
        earR: [2, 8, 10, 4, 2],
        tail: [-35, -33, -35, -32, -35],
        tailYaw: [0, 7, 0, -7, 0],
        tail1: [-32, -30, -33, -30, -32],
        tail2: [-14, -12, -15, -13, -14],
        tail3: [-6, -4, -6, -5, -6]
      }, 3.6),

      makeClip('Walk', {
        flUpper: [-16, -4, 16, 4, -16],
        flLower: [4, 18, 4, 3, 4],
        flHand: [-4, 14, -6, 4, -4],
        flHoof: [0, 12, -8, 0, 0],
        frUpper: [16, 4, -16, -4, 16],
        frLower: [4, 3, 4, 18, 4],
        frHand: [-6, 4, -4, 14, -6],
        frHoof: [-8, 0, 0, 12, -8],
        hlUpper: [14, -3, -14, 3, 14],
        hlLower: [-6, -18, -6, -3, -6],
        hlFoot: [4, -12, 6, 2, 4],
        hrUpper: [-14, 3, 14, -3, -14],
        hrLower: [-6, -3, -6, -18, -6],
        hrFoot: [6, 2, 4, -12, 6],
        spine: [-1, 0, -1, 0, -1],
        neck: [-2.5, 2.5, -2.5, 2.5, -2.5],
        head: [2.5, -2.5, 2.5, -2.5, 2.5],
        tail: [-29, -26, -29, -26, -29],
        tailYaw: [-4, 4, -4, 4, -4],
        tail1: [-30, -27, -30, -27, -30],
        tail2: [-16, -13, -16, -13, -16],
        tail3: [-6, -4, -6, -4, -6],
        bounceArr: [0.026, 0.036, 0.024, 0.036, 0.026]
      }, 1.0),

      makeClip('Trot', {
        flUpper: [-25, 0, 25, 0, -25],
        flLower: [8, 34, 8, 10, 8],
        flHand: [-8, 20, -10, 6, -8],
        flHoof: [4, 16, -10, 4, 4],
        frUpper: [25, 0, -25, 0, 25],
        frLower: [8, 10, 8, 34, 8],
        frHand: [-10, 6, -8, 20, -10],
        frHoof: [-10, 4, 4, 16, -10],
        hlUpper: [22, 0, -22, 0, 22],
        hlLower: [-12, -8, -12, -32, -12],
        hlFoot: [8, 4, -6, -18, 8],
        hrUpper: [-22, 0, 22, 0, -22],
        hrLower: [-12, -32, -12, -8, -12],
        hrFoot: [-6, -18, 8, 4, -6],
        spine: [-2.5, 1.5, -2.5, 1.5, -2.5],
        neck: [-3.5, 2.5, -3.5, 2.5, -3.5],
        head: [3.5, -2.5, 3.5, -2.5, 3.5],
        tail: [-25, -21, -25, -21, -25],
        tail1: [-27, -23, -27, -23, -27],
        tail2: [-15, -12, -15, -12, -15],
        tail3: [-5, -4, -5, -4, -5],
        bounceArr: [0.022, 0.052, 0.018, 0.052, 0.022]
      }, 0.72),

      makeClip('Gallop', {
        flUpper: [-38, 10, 36, -14, -38],
        flLower: [14, 18, 52, 44, 14],
        flHand: [-12, 10, 22, -14, -12],
        flHoof: [8, -10, 18, -12, 8],
        frUpper: [-20, -38, 12, 34, -20],
        frLower: [44, 14, 20, 52, 44],
        frHand: [-14, -12, 10, 22, -14],
        frHoof: [-12, 8, -10, 18, -12],
        hlUpper: [34, -10, -36, 14, 34],
        hlLower: [-26, -12, 30, -16, -26],
        hlFoot: [16, 6, -20, 12, 16],
        hlHoof: [10, -8, -14, 8, 10],
        hrUpper: [18, 34, -14, -34, 18],
        hrLower: [-18, -26, -12, 30, -18],
        hrFoot: [12, 16, 6, -20, 12],
        hrHoof: [8, 10, -8, -14, 8],
        spine0: [4, -3, 3, -4, 4],
        spine: [-6, 5, -5, 4, -6],
        spine2: [4, -4, 3, -3, 4],
        neck: [-9, 7, -8, 6, -9],
        neck1: [-4, 4, -3, 3, -4],
        head: [8, -6, 7, -5, 8],
        tail: [-19, -14, -18, -15, -19],
        tail1: [-23, -19, -22, -19, -23],
        tail2: [-14, -11, -13, -11, -14],
        tail3: [-5, -4, -5, -4, -5],
        bounceArr: [-0.005, 0.042, -0.015, 0.038, -0.005]
      }, 0.56),

      makeClip('Fast Gallop', {
        flUpper: [-46, 14, 42, -18, -46],
        flLower: [16, 20, 60, 50, 16],
        flHand: [-16, 14, 26, -18, -16],
        flHoof: [12, -12, 22, -14, 12],
        frUpper: [-22, -46, 14, 42, -22],
        frLower: [50, 16, 20, 60, 50],
        frHand: [-18, -16, 14, 26, -18],
        frHoof: [-14, 12, -12, 22, -14],
        hlUpper: [42, -12, -44, 16, 42],
        hlLower: [-32, -14, 36, -18, -32],
        hlFoot: [20, 8, -26, 16, 20],
        hlHoof: [14, -10, -18, 10, 14],
        hrUpper: [20, 42, -16, -42, 20],
        hrLower: [-20, -32, -14, 36, -20],
        hrFoot: [16, 20, 8, -26, 16],
        hrHoof: [10, 14, -10, -18, 10],
        spine0: [6, -5, 5, -6, 6],
        spine: [-8, 7, -7, 6, -8],
        spine2: [5, -5, 4, -4, 5],
        neck: [-11, 8, -9, 7, -11],
        neck1: [-5, 4, -4, 3, -5],
        head: [9, -6, 7, -5, 9],
        tail: [-13, -9, -12, -10, -13],
        tail1: [-17, -14, -16, -14, -17],
        tail2: [-11, -9, -10, -9, -11],
        tail3: [-5, -4, -5, -4, -5],
        bounceArr: [-0.01, 0.055, -0.02, 0.05, -0.01]
      }, 0.44),

      makeClip('Turn', {
        // Active stepping turn gait; directional neck/spine bend is applied dynamically per steerAngle!
        flUpper: [-24, 4, 22, -4, -24],
        flLower: [10, 30, 12, 18, 10],
        flHand: [-8, 18, -8, 8, -8],
        frUpper: [22, -6, -24, 6, 22],
        frLower: [12, 18, 10, 30, 12],
        frHand: [-8, 8, -8, 18, -8],
        hlUpper: [20, -4, -22, 4, 20],
        hlLower: [-14, -8, -14, -28, -14],
        hrUpper: [-22, 4, 20, -4, -22],
        hrLower: [-14, -28, -14, -8, -14],
        spine: [-2.5, 1.5, -2.5, 1.5, -2.5],
        neck: [-4, 2, -4, 2, -4],
        head: [3, -2, 3, -2, 3],
        tail: [-23, -19, -23, -19, -23],
        tail1: [-25, -21, -25, -21, -25],
        tail2: [-14, -11, -14, -11, -14],
        tail3: [-5, -4, -5, -4, -5],
        bounceArr: [0.024, 0.044, 0.020, 0.044, 0.024]
      }, 0.66),

      makeClip('Stop', {
        // Grounded Kok-Boru sliding halt: hindquarters sit low on turf, forelegs brace ahead
        pelvis: [-8, -10, -9, -7, -8],
        spine0: [-2, -3, -2, -1, -2],
        spine: [-2, -4, -3, -1, -2],
        neck: [12, 16, 14, 10, 12],
        head: [-14, -18, -16, -12, -14],
        flUpper: [-28, -32, -30, -26, -28],
        flLower: [8, 6, 8, 10, 8],
        flHand: [-8, -10, -8, -6, -8],
        frUpper: [-24, -28, -26, -22, -24],
        frLower: [10, 8, 10, 12, 10],
        frHand: [-8, -10, -8, -6, -8],
        hlUpper: [-14, -18, -16, -12, -14],
        hlLower: [14, 18, 16, 12, 14],
        hlFoot: [-6, -8, -6, -4, -6],
        hrUpper: [-12, -16, -14, -10, -12],
        hrLower: [12, 16, 14, 10, 12],
        hrFoot: [-6, -8, -6, -4, -6],
        tail: [-26, -22, -24, -27, -26],
        tail1: [-26, -23, -24, -27, -26],
        tail2: [-13, -11, -12, -14, -13],
        tail3: [-5, -4, -4, -6, -5],
        bounceArr: [-0.055, -0.075, -0.065, -0.045, -0.055]
      }, 0.9),

      makeClip('Rear', {
        // Rearing pose with hind hooves firmly planted on ground (Y=0) while forebody & forelegs lift!
        pelvis: [-14, -18, -16, -17, -14],
        spine0: [-10, -14, -12, -13, -10],
        spine: [-18, -22, -20, -21, -18],
        spine2: [-8, -12, -10, -11, -8],
        neck: [18, 22, 20, 20, 18],
        head: [-20, -24, -22, -22, -20],
        flUpper: [-42, -56, -34, -54, -42],
        flLower: [68, 82, 54, 78, 68],
        flHand: [24, 32, 18, 30, 24],
        frUpper: [-34, -50, -56, -38, -34],
        frLower: [56, 74, 82, 58, 56],
        frHand: [20, 28, 32, 22, 20],
        hlUpper: [18, 24, 21, 23, 18],
        hlLower: [8, 12, 10, 11, 8],
        hrUpper: [18, 24, 21, 23, 18],
        hrLower: [8, 12, 10, 11, 8],
        tail: [-14, -10, -12, -11, -14],
        tail1: [-19, -15, -17, -16, -19],
        tail2: [-11, -9, -10, -9, -11],
        tail3: [-4, -3, -4, -3, -4],
        bounceArr: [0.01, -0.01, 0.0, -0.01, 0.01]
      }, 1.35)
    ];
  };

  AssetLibrary.prototype.poseRiderSeated = function (riderRoot) {
    var THREE = global.THREE;
    var axisX = new THREE.Vector3(1, 0, 0);
    var axisY = new THREE.Vector3(0, 1, 0);
    var axisZ = new THREE.Vector3(0, 0, 1);

    riderRoot.updateMatrixWorld(true);

    var lThigh = findBone(riderRoot, 'Bip01 L Thigh');
    var rThigh = findBone(riderRoot, 'Bip01 R Thigh');
    var lCalf = findBone(riderRoot, 'Bip01 L Calf');
    var rCalf = findBone(riderRoot, 'Bip01 R Calf');
    var lFoot = findBone(riderRoot, 'Bip01 L Foot');
    var rFoot = findBone(riderRoot, 'Bip01 R Foot');
    var spine1 = findBone(riderRoot, 'Bip01 Spine1');
    var lUpper = findBone(riderRoot, 'Bip01 L UpperArm');
    var rUpper = findBone(riderRoot, 'Bip01 R UpperArm');
    var lFore = findBone(riderRoot, 'Bip01 L Forearm');
    var rFore = findBone(riderRoot, 'Bip01 R Forearm');

    applyRootDeltaToBone(riderRoot, lThigh, axisZ, 24);
    applyRootDeltaToBone(riderRoot, lThigh, axisX, -50);

    applyRootDeltaToBone(riderRoot, rThigh, axisZ, -24);
    applyRootDeltaToBone(riderRoot, rThigh, axisX, -50);

    applyRootDeltaToBone(riderRoot, spine1, axisX, 12);

    applyRootDeltaToBone(riderRoot, lUpper, axisZ, -46);
    applyRootDeltaToBone(riderRoot, lUpper, axisY, -54);
    applyRootDeltaToBone(riderRoot, lUpper, axisX, -14);

    applyRootDeltaToBone(riderRoot, rUpper, axisZ, 46);
    applyRootDeltaToBone(riderRoot, rUpper, axisY, 54);
    applyRootDeltaToBone(riderRoot, rUpper, axisX, -14);

    riderRoot.updateMatrixWorld(true);

    applyRootDeltaToBone(riderRoot, lCalf, axisX, 74);
    applyRootDeltaToBone(riderRoot, rCalf, axisX, 74);
    applyRootDeltaToBone(riderRoot, lFoot, axisX, -14);
    applyRootDeltaToBone(riderRoot, rFoot, axisX, -14);

    applyRootDeltaToBone(riderRoot, lFore, axisY, -34);
    applyRootDeltaToBone(riderRoot, lFore, axisX, -22);
    applyRootDeltaToBone(riderRoot, rFore, axisY, 34);
    applyRootDeltaToBone(riderRoot, rFore, axisX, -22);
  };

  // ALL 7 REQUIRED RIDER ANIMATIONS + Referee & Spectator Cheer (layered on seated rest pose!)
  AssetLibrary.prototype.createRiderClips = function (riderRoot) {
    var THREE = global.THREE;
    var axisX = new THREE.Vector3(1, 0, 0);
    var axisY = new THREE.Vector3(0, 1, 0);
    var axisZ = new THREE.Vector3(0, 0, 1);
    var times5 = [0, 0.25, 0.5, 0.75, 1.0];

    function makeRiderClip(name, defs, dur) {
      var d = dur || 1.0;
      var tArr = times5.map(function (t) { return t * d; });
      return new THREE.AnimationClip(name, d, buildBoneTracks(riderRoot, tArr, defs));
    }

    return [
      makeRiderClip('Idle', [
        { name: 'Bip01 Spine1', axis: axisX, angles: [0, 2, 0, -1.5, 0] },
        { name: 'Bip01 Head', axis: axisY, angles: [0, 8, 0, -8, 0], axis2: axisX, angles2: [0, 2, 0, 2, 0] },
        { name: 'Bip01 L Forearm', axis: axisX, angles: [0, -3, 0, -2, 0] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [0, -2, 0, -3, 0] }
      ], 2.2),

      makeRiderClip('Riding', [
        { name: 'Bip01 Spine', axis: axisX, angles: [8, 12, 8, 11, 8] },
        { name: 'Bip01 Spine1', axis: axisX, angles: [10, 15, 9, 14, 10] },
        { name: 'Bip01 Head', axis: axisX, angles: [-12, -16, -12, -15, -12] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-8, -14, -6, -12, -8] },
        { name: 'Bip01 L Forearm', axis: axisX, angles: [-14, -18, -12, -16, -14] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-6, -12, -8, -14, -6] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-10, -16, -12, -15, -10] }
      ], 0.6),

      makeRiderClip('Holding reins', [
        { name: 'Bip01 Spine1', axis: axisX, angles: [12, 14, 12, 14, 12] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-24, -28, -24, -27, -24], axis2: axisY, angles2: [-14, -16, -14, -16, -14] },
        { name: 'Bip01 L Forearm', axis: axisX, angles: [-28, -32, -28, -30, -28] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-22, -26, -22, -25, -22], axis2: axisY, angles2: [14, 16, 14, 16, 14] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-26, -30, -26, -28, -26] },
        { name: 'Bip01 Head', axis: axisX, angles: [-10, -12, -10, -12, -10] }
      ], 0.8),

      makeRiderClip('Picking up ulak', [
        // Classic Kok-Boru deep right-side lean from saddle to scoop Ulak from grass!
        { name: 'Bip01 Spine', axis: axisZ, angles: [0, -26, -36, -22, 0], axis2: axisX, angles2: [6, 18, 24, 16, 6] },
        { name: 'Bip01 Spine1', axis: axisZ, angles: [0, -20, -28, -18, 0], axis2: axisX, angles2: [6, 16, 22, 14, 6] },
        { name: 'Bip01 Head', axis: axisZ, angles: [0, 18, 24, 14, 0], axis2: axisX, angles2: [-6, -10, -14, -8, -6] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-16, -26, -30, -22, -16] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-10, -52, -78, -48, -10], axis2: axisZ, angles2: [0, -18, -24, -14, 0] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-18, 12, 22, 10, -18] }
      ], 1.1),

      makeRiderClip('Holding ulak', [
        // Takynga basuu: right leg/arm pinning Ulak tightly against right side of saddle
        { name: 'Bip01 Spine1', axis: axisX, angles: [12, 16, 12, 15, 12], axis2: axisZ, angles2: [-6, -8, -6, -8, -6] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-22, -26, -22, -25, -22] },
        { name: 'Bip01 L Forearm', axis: axisX, angles: [-26, -30, -26, -28, -26] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-14, -18, -14, -16, -14], axis2: axisZ, angles2: [12, 14, 12, 14, 12] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-36, -40, -36, -38, -36] },
        { name: 'Bip01 R Thigh', axis: axisZ, angles: [6, 8, 6, 8, 6] },
        { name: 'Bip01 Head', axis: axisX, angles: [-10, -12, -10, -12, -10] }
      ], 0.7),

      makeRiderClip('Throwing ulak', [
        // Powerful wind-up and launch into Tai-Kazan!
        { name: 'Bip01 Spine1', axis: axisY, angles: [14, -22, 26, 8, 0], axis2: axisX, angles2: [10, 4, 24, 14, 10] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-20, 42, -98, -32, -14], axis2: axisZ, angles2: [0, -28, -12, 10, 0] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-34, -52, 12, 4, -22] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-24, -28, -20, -24, -24] },
        { name: 'Bip01 Head', axis: axisX, angles: [-8, -6, -14, -10, -8] }
      ], 0.85),

      makeRiderClip('Passing ulak', [
        // Smooth lateral arm swing & torso twist to pass Ulak to a teammate
        { name: 'Bip01 Spine1', axis: axisY, angles: [0, -18, 22, 6, 0], axis2: axisX, angles2: [10, 12, 16, 12, 10] },
        { name: 'Bip01 R UpperArm', axis: axisZ, angles: [10, 26, -32, -12, 10], axis2: axisX, angles2: [-16, -24, -48, -28, -16] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-32, -40, 8, -14, -32] },
        { name: 'Bip01 Head', axis: axisY, angles: [0, -12, 18, 6, 0] }
      ], 0.8),

      makeRiderClip('Referee', [
        // Referee riding upright and raising whistle/signal hand
        { name: 'Bip01 Spine1', axis: axisX, angles: [4, 6, 4, 6, 4] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-16, -68, -74, -68, -16] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-24, -62, -68, -62, -24] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-22, -24, -22, -24, -22] },
        { name: 'Bip01 Head', axis: axisY, angles: [-10, 10, 0, -10, -10] }
      ], 1.4),

      makeRiderClip('Cheer', [
        // Crowd spectator clapping / raising arms in celebration!
        { name: 'Bip01 Spine1', axis: axisX, angles: [0, -8, 4, -8, 0] },
        { name: 'Bip01 L UpperArm', axis: axisX, angles: [-18, -96, -54, -104, -18], axis2: axisZ, angles2: [0, 18, 8, 20, 0] },
        { name: 'Bip01 R UpperArm', axis: axisX, angles: [-18, -104, -54, -96, -18], axis2: axisZ, angles2: [0, -18, -8, -20, 0] },
        { name: 'Bip01 L Forearm', axis: axisX, angles: [-24, -18, -32, -16, -24] },
        { name: 'Bip01 R Forearm', axis: axisX, angles: [-24, -16, -32, -18, -24] },
        { name: 'Bip01 Head', axis: axisX, angles: [0, -10, 2, -10, 0] }
      ], 1.1)
    ];
  };

  AssetLibrary.prototype.poseSpectatorStanding = function (specRoot) {
    var THREE = global.THREE;
    var axisX = new THREE.Vector3(1, 0, 0);
    var axisZ = new THREE.Vector3(0, 0, 1);
    specRoot.updateMatrixWorld(true);
    applyRootDeltaToBone(specRoot, findBone(specRoot, 'Bip01 L UpperArm'), axisZ, -58);
    applyRootDeltaToBone(specRoot, findBone(specRoot, 'Bip01 R UpperArm'), axisZ, 58);
    applyRootDeltaToBone(specRoot, findBone(specRoot, 'Bip01 L Forearm'), axisX, -18);
    applyRootDeltaToBone(specRoot, findBone(specRoot, 'Bip01 R Forearm'), axisX, -18);
  };

  AssetLibrary.prototype.poseUlakCarcass = function (goatRoot) {
    var THREE = global.THREE;
    var axisX = new THREE.Vector3(1, 0, 0);
    var axisZ = new THREE.Vector3(0, 0, 1);

    goatRoot.updateMatrixWorld(true);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat L UpperArm'), axisX, 68);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat R UpperArm'), axisX, 64);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat L Forearm'), axisX, 42);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat R Forearm'), axisX, 42);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat L Thigh'), axisX, -65);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat R Thigh'), axisX, -62);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat L Calf'), axisX, 55);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat R Calf'), axisX, 55);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat Neck'), axisX, 24);
    applyRootDeltaToBone(goatRoot, findBone(goatRoot, 'goat Head'), axisZ, 18);
  };

  Kokboru.findBone = findBone;
  Kokboru.applyRootDeltaToBone = applyRootDeltaToBone;
  Kokboru.assetLibrary = new AssetLibrary();
  Kokboru.MODEL_MANIFEST = MODEL_MANIFEST;
})(window);
