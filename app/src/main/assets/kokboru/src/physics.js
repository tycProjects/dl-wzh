(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function RapierPhysicsManager() {
    this.RAPIER = null;
    this.ready = false;
    this.world = null;
    this.ulakBody = null;
    this.horseBodies = [];
    this.staticBodies = [];
    this.initPromise = null;
  }

  RapierPhysicsManager.prototype.init = function () {
    var self = this;
    if (this.ready && this.RAPIER) return Promise.resolve(this.RAPIER);
    if (this.initPromise) return this.initPromise;

    this.initPromise = import('../vendor/rapier.mjs').then(function (mod) {
      var R = mod.default || mod;
      var p = (typeof R.init === 'function') ? R.init() : Promise.resolve();
      return Promise.resolve(p).then(function () {
        self.RAPIER = R;
        self.ready = true;
        return R;
      });
    }).catch(function (err) {
      console.warn('Rapier.js init fallback:', err);
      self.ready = false;
      return null;
    });

    return this.initPromise;
  };

  RapierPhysicsManager.prototype.createArenaWorld = function (bounds) {
    if (!this.ready || !this.RAPIER) return false;
    var R = this.RAPIER;
    this.disposeWorld();

    this.world = new R.World({ x: 0.0, y: -16.5, z: 0.0 });
    this.horseBodies = [];
    this.staticBodies = [];

    // Ground plane collider (Y = 0)
    var groundBody = this.world.createRigidBody(R.RigidBodyDesc.fixed().setTranslation(0, -0.5, 0));
    this.world.createCollider(
      R.ColliderDesc.cuboid(240, 0.5, 240).setRestitution(0.32).setFriction(0.82),
      groundBody
    );
    this.staticBodies.push(groundBody);

    if (bounds) {
      var hw = bounds.halfW || 36;
      var hl = bounds.halfL || 70;
      var kz = bounds.kazanZ || 56;
      // Arena perimeter fences
      var walls = [
        [0, 1.5, -hl - 0.6, hw + 2, 2.0, 0.6],
        [0, 1.5, hl + 0.6, hw + 2, 2.0, 0.6],
        [-hw - 0.6, 1.5, 0, 0.6, 2.0, hl + 2],
        [hw + 0.6, 1.5, 0, 0.6, 2.0, hl + 2]
      ];
      for (var i = 0; i < walls.length; i++) {
        var w = walls[i];
        var wb = this.world.createRigidBody(R.RigidBodyDesc.fixed().setTranslation(w[0], w[1], w[2]));
        this.world.createCollider(
          R.ColliderDesc.cuboid(w[3], w[4], w[5]).setRestitution(0.4).setFriction(0.5),
          wb
        );
        this.staticBodies.push(wb);
      }

      // Tai-Kazan rim colliders (ring of segments around each Kazan pit)
      var kazanZs = [-kz, kz];
      for (var k = 0; k < kazanZs.length; k++) {
        var zc = kazanZs[k];
        var segs = 12;
        var rimR = 2.65;
        for (var s = 0; s < segs; s++) {
          var a = (s / segs) * Math.PI * 2;
          var rx = Math.cos(a) * rimR;
          var rz = zc + Math.sin(a) * rimR;
          var rb = this.world.createRigidBody(R.RigidBodyDesc.fixed().setTranslation(rx, 0.42, rz));
          this.world.createCollider(
            R.ColliderDesc.ball(0.48).setRestitution(0.35).setFriction(0.7),
            rb
          );
          this.staticBodies.push(rb);
        }
      }
    }

    // Dynamic Ulak rigid body (32 kg carcass, enlarged 1.00x geometry)
    var uDesc = R.RigidBodyDesc.dynamic()
      .setTranslation(0, 0.39, 0)
      .setLinearDamping(0.42)
      .setAngularDamping(1.2);
    this.ulakBody = this.world.createRigidBody(uDesc);
    this.world.createCollider(
      R.ColliderDesc.ball(0.38).setDensity(35.0).setRestitution(0.28).setFriction(0.85),
      this.ulakBody
    );

    return true;
  };

  RapierPhysicsManager.prototype.registerHorseBody = function (x, z) {
    if (!this.world || !this.RAPIER) return null;
    var R = this.RAPIER;
    var desc = R.RigidBodyDesc.kinematicPositionBased().setTranslation(x, 0.95, z);
    var rb = this.world.createRigidBody(desc);
    this.world.createCollider(
      R.ColliderDesc.capsule(0.55, 0.62).setRestitution(0.35).setFriction(0.4),
      rb
    );
    this.horseBodies.push(rb);
    return rb;
  };

  RapierPhysicsManager.prototype.syncHorseBody = function (rb, x, z, heading) {
    if (!rb) return;
    var half = (heading || 0) * 0.5;
    rb.setNextKinematicTranslation({ x: x, y: 0.95, z: z });
    rb.setNextKinematicRotation({ x: 0, y: Math.sin(half), z: 0, w: Math.cos(half) });
  };

  RapierPhysicsManager.prototype.setUlakCarried = function (x, y, z) {
    if (!this.ulakBody) return;
    this.ulakBody.setBodyType(this.RAPIER.RigidBodyType.KinematicPositionBased, true);
    this.ulakBody.setNextKinematicTranslation({ x: x, y: y, z: z });
    this.ulakBody.setLinvel({ x: 0, y: 0, z: 0 }, true);
    this.ulakBody.setAngvel({ x: 0, y: 0, z: 0 }, true);
  };

  RapierPhysicsManager.prototype.launchUlak = function (x, y, z, vx, vy, vz) {
    if (!this.ulakBody || !this.RAPIER) return;
    this.ulakBody.setBodyType(this.RAPIER.RigidBodyType.Dynamic, true);
    this.ulakBody.setTranslation({ x: x, y: y, z: z }, true);
    this.ulakBody.setLinvel({ x: vx, y: vy, z: vz }, true);
    this.ulakBody.setAngvel({ x: (Math.random() - 0.5) * 4, y: (Math.random() - 0.5) * 4, z: (Math.random() - 0.5) * 4 }, true);
    this.ulakBody.wakeUp();
  };

  RapierPhysicsManager.prototype.step = function (dt) {
    if (!this.world) return;
    this.world.timestep = Math.min(0.033, Math.max(0.004, dt));
    this.world.step();
  };

  RapierPhysicsManager.prototype.getUlakState = function () {
    if (!this.ulakBody) return null;
    var t = this.ulakBody.translation();
    var r = this.ulakBody.rotation();
    var v = this.ulakBody.linvel();
    return {
      x: t.x, y: t.y, z: t.z,
      qx: r.x, qy: r.y, qz: r.z, qw: r.w,
      speed: Math.hypot(v.x, v.y, v.z),
      vy: v.y
    };
  };

  RapierPhysicsManager.prototype.disposeWorld = function () {
    if (this.world) {
      try { this.world.free(); } catch (e) {}
    }
    this.world = null;
    this.ulakBody = null;
    this.horseBodies = [];
    this.staticBodies = [];
  };

  Kokboru.physics = new RapierPhysicsManager();
})(window);
