(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  var DIFFICULTY_CFG = {
    easy: { throttleCap: 0.78, tackleChance: 0.25, passTendency: 0.25, sprintThreshold: 45, splay: 0.20 },
    medium: { throttleCap: 0.90, tackleChance: 0.55, passTendency: 0.52, sprintThreshold: 30, splay: 0.08 },
    hard: { throttleCap: 0.98, tackleChance: 0.84, passTendency: 0.76, sprintThreshold: 20, splay: 0.02 },
    pro: { throttleCap: 1.00, tackleChance: 0.96, passTendency: 0.92, sprintThreshold: 14, splay: 0.0 }
  };

  function TeamAIController() {
    this._dirVec = null;
  }

  TeamAIController.prototype.computeInput = function (bot, allRiders, ulak, bounds, diffKey) {
    var THREE = global.THREE;
    if (!this._dirVec && THREE) this._dirVec = new THREE.Vector3();
    var diff = DIFFICULTY_CFG[diffKey || (Kokboru.saveManager && Kokboru.saveManager.data.aiDifficulty) || 'medium'] || DIFFICULTY_CFG.medium;

    var input = {
      steerX: 0,
      throttle: 0.75,
      desiredDir: this._dirVec || new THREE.Vector3(0, 0, 1),
      sprint: false,
      wantTackle: false,
      wantThrow: false,
      passTarget: null
    };

    var enemyKazanZ = bot.team === 'blue' ? bounds.kazanZ : -bounds.kazanZ;
    var ownKazanZ = bot.team === 'blue' ? -bounds.kazanZ : bounds.kazanZ;

    var targetX = 0;
    var targetZ = 0;

    if (ulak.carrier === bot) {
      targetX = 0;
      targetZ = enemyKazanZ;
      input.throttle = diff.throttleCap;
      input.sprint = bot.stamina > diff.sprintThreshold;

      // Dodge nearby opponents
      for (var i = 0; i < allRiders.length; i++) {
        var opp = allRiders[i];
        if (opp.team === bot.team || opp.stunTimer > 0) continue;
        var dx = bot.pos.x - opp.pos.x;
        var dz = bot.pos.z - opp.pos.z;
        var d = Math.sqrt(dx * dx + dz * dz);
        if (d < 5.5 && d > 0.1) {
          targetX += (dx / d) * 7.5;
        }
      }

      var distGoal = Math.hypot(bot.pos.x, bot.pos.z - enemyKazanZ);
      if (distGoal < 6.4) {
        input.wantThrow = true;
      } else {
        var pressured = false;
        for (var p = 0; p < allRiders.length; p++) {
          var e = allRiders[p];
          if (e.team !== bot.team && bot.pos.distanceTo(e.pos) < 3.5) {
            pressured = true;
            break;
          }
        }
        if (pressured && Math.random() < diff.passTendency) {
          var bestMate = null;
          var bestProgress = Math.abs(bot.pos.z - enemyKazanZ);
          for (var m = 0; m < allRiders.length; m++) {
            var mate = allRiders[m];
            if (mate !== bot && mate.team === bot.team && mate.stunTimer <= 0) {
              var mateDistGoal = Math.abs(mate.pos.z - enemyKazanZ);
              var dMate = bot.pos.distanceTo(mate.pos);
              if (mateDistGoal + 4 < bestProgress && dMate < 22 && dMate > 4) {
                bestProgress = mateDistGoal;
                bestMate = mate;
              }
            }
          }
          if (bestMate) input.passTarget = bestMate;
        }
      }
    } else if (ulak.carrier && ulak.carrier.team === bot.team) {
      var carrier = ulak.carrier;
      if (bot.role === 'defender') {
        targetX = carrier.pos.x * 0.4;
        targetZ = (carrier.pos.z + ownKazanZ) * 0.5;
        input.throttle = Math.min(diff.throttleCap, 0.78);
      } else {
        var laneX = (bot.id % 2 === 0 ? 11.5 : -11.5);
        targetX = Math.max(-bounds.halfW + 6, Math.min(bounds.halfW - 6, carrier.pos.x + laneX));
        targetZ = carrier.pos.z + (bot.team === 'blue' ? 12 : -12);
        targetZ = Math.max(-bounds.halfL + 8, Math.min(bounds.halfL - 8, targetZ));
        input.throttle = Math.min(diff.throttleCap, 0.90);
        input.sprint = bot.stamina > 52;
      }
    } else if (ulak.carrier && ulak.carrier.team !== bot.team) {
      var enemyC = ulak.carrier;
      if (bot.role === 'defender') {
        targetX = enemyC.pos.x * 0.55;
        targetZ = (enemyC.pos.z + ownKazanZ) * 0.48;
      } else {
        targetX = enemyC.pos.x + Math.sin(enemyC.heading) * 3.0;
        targetZ = enemyC.pos.z + Math.cos(enemyC.heading) * 3.0;
      }
      input.throttle = diff.throttleCap * 0.96;
      var dCarrier = bot.pos.distanceTo(enemyC.pos);
      input.sprint = dCarrier < 24 && bot.stamina > diff.sprintThreshold;
      if (dCarrier < 2.9 && bot.dashCooldown <= 0 && Math.random() < diff.tackleChance) {
        input.wantTackle = true;
      }
    } else {
      var dUlak = Math.hypot(bot.pos.x - ulak.pos.x, bot.pos.z - ulak.pos.z);
      var closestMateFaster = false;
      for (var t = 0; t < allRiders.length; t++) {
        var r = allRiders[t];
        if (r !== bot && r.team === bot.team) {
          var rd = Math.hypot(r.pos.x - ulak.pos.x, r.pos.z - ulak.pos.z);
          if (rd + 3.5 < dUlak) {
            closestMateFaster = true;
            break;
          }
        }
      }

      if (!closestMateFaster || dUlak < 14) {
        targetX = ulak.pos.x;
        targetZ = ulak.pos.z;
        input.throttle = diff.throttleCap;
        input.sprint = dUlak < 20 && bot.stamina > diff.sprintThreshold;
      } else {
        targetX = ulak.pos.x + (bot.id % 2 === 0 ? 10 : -10);
        targetZ = ulak.pos.z + (bot.team === 'blue' ? 6 : -6);
        input.throttle = Math.min(diff.throttleCap, 0.82);
      }
    }

    var dirX = targetX - bot.pos.x;
    var dirZ = targetZ - bot.pos.z;
    var len = Math.sqrt(dirX * dirX + dirZ * dirZ);
    if (len > 0.1) {
      dirX /= len;
      dirZ /= len;
    } else {
      dirX = Math.sin(bot.heading);
      dirZ = Math.cos(bot.heading);
    }

    if (diff.splay > 0) {
      var wobble = Math.sin(performance.now() * 0.002 + bot.id) * diff.splay;
      dirX += wobble;
      dirZ -= wobble * 0.5;
    }

    // Separation from other horses to avoid clumping
    for (var s = 0; s < allRiders.length; s++) {
      var other = allRiders[s];
      if (other === bot) continue;
      var sx = bot.pos.x - other.pos.x;
      var sz = bot.pos.z - other.pos.z;
      var sd = Math.sqrt(sx * sx + sz * sz);
      if (sd < 3.2 && sd > 0.05) {
        var push = (3.2 - sd) / 3.2;
        dirX += (sx / sd) * push * 1.15;
        dirZ += (sz / sd) * push * 1.15;
      }
    }

    input.desiredDir.set(dirX, 0, dirZ).normalize();
    return input;
  };

  Kokboru.TeamAIController = TeamAIController;
  Kokboru.AI_DIFFICULTIES = DIFFICULTY_CFG;
})(window);
