(function (global) {
  var Kokboru = global.Kokboru = global.Kokboru || {};

  function ControlsController(onActionCallback) {
    this.onAction = onActionCallback || function () {};
    this.joyActive = false;
    this.joyTouchId = null;
    this.joyCenter = { x: 0, y: 0 };
    this.joyVec = { x: 0, y: 0 };
    this.joyRadius = 56;

    this.sprintHeld = false;
    this.keys = {};

    // Camera orbit & chase state
    this.camYawOffset = 0;
    this.camPitch = 0.34;
    this.camDistIndex = 1;
    this.camPresets = [
      { label: 'Близко', dist: 6.2, height: 2.8 },
      { label: 'Стандарт', dist: 8.6, height: 3.7 },
      { label: 'Обзор', dist: 12.2, height: 5.4 }
    ];
    this.camSwipeTouchId = null;
    this.lastSwipePos = { x: 0, y: 0 };
    this.isSwipingCam = false;
    this.shakeTime = 0;
    this.shakeAmp = 0;

    this.currentCamPos = new global.THREE.Vector3(0, 5, -18);
    this.currentLookAt = new global.THREE.Vector3(0, 1.5, 0);
    this._camForward = new global.THREE.Vector3();
    this._camRight = new global.THREE.Vector3();
    this._upVec = new global.THREE.Vector3(0, 1, 0);
    this._desiredDirVec = new global.THREE.Vector3();

    this._bindTouchUI();
    this._bindKeyboard();
  }

  ControlsController.prototype._bindTouchUI = function () {
    var self = this;
    var joyZone = document.getElementById('joy-zone');
    var joyBase = document.getElementById('joy-base');
    var joyKnob = document.getElementById('joy-knob');

    function resetKnob() {
      self.joyActive = false;
      self.joyTouchId = null;
      self.joyVec.x = 0;
      self.joyVec.y = 0;
      if (joyBase) joyBase.style.opacity = '0.68';
      if (joyKnob) joyKnob.style.transform = 'translate(-50%, -50%)';
    }

    function updateKnob(clientX, clientY) {
      var dx = clientX - self.joyCenter.x;
      var dy = clientY - self.joyCenter.y;
      var dist = Math.sqrt(dx * dx + dy * dy);
      var clamped = Math.min(self.joyRadius, dist);
      var nx = dist > 0.001 ? dx / dist : 0;
      var ny = dist > 0.001 ? dy / dist : 0;
      var ratio = clamped / self.joyRadius;
      self.joyVec.x = nx * ratio;
      self.joyVec.y = ny * ratio;
      if (joyKnob) {
        joyKnob.style.transform = 'translate(calc(-50% + ' + (nx * clamped) + 'px), calc(-50% + ' + (ny * clamped) + 'px))';
      }
    }

    if (joyZone) {
      joyZone.addEventListener('touchstart', function (e) {
        e.preventDefault();
        if (Kokboru.audioEngine) Kokboru.audioEngine.unlock();
        if (self.joyTouchId !== null) return;
        var t = e.changedTouches[0];
        self.joyTouchId = t.identifier;
        self.joyActive = true;
        var rect = joyZone.getBoundingClientRect();
        self.joyCenter.x = rect.left + rect.width * 0.5;
        self.joyCenter.y = rect.top + rect.height * 0.5;
        if (joyBase) joyBase.style.opacity = '1';
        updateKnob(t.clientX, t.clientY);
      }, { passive: false });

      joyZone.addEventListener('touchmove', function (e) {
        e.preventDefault();
        for (var i = 0; i < e.changedTouches.length; i++) {
          var t = e.changedTouches[i];
          if (t.identifier === self.joyTouchId) {
            updateKnob(t.clientX, t.clientY);
            break;
          }
        }
      }, { passive: false });

      joyZone.addEventListener('touchend', function (e) {
        for (var i = 0; i < e.changedTouches.length; i++) {
          if (e.changedTouches[i].identifier === self.joyTouchId) {
            resetKnob();
            break;
          }
        }
      });
      joyZone.addEventListener('touchcancel', resetKnob);

      // Mouse drag fallback for testing on desktop/emulator pointer
      var mouseJoy = false;
      joyZone.addEventListener('mousedown', function (e) {
        mouseJoy = true;
        self.joyActive = true;
        var rect = joyZone.getBoundingClientRect();
        self.joyCenter.x = rect.left + rect.width * 0.5;
        self.joyCenter.y = rect.top + rect.height * 0.5;
        updateKnob(e.clientX, e.clientY);
      });
      global.addEventListener('mousemove', function (e) {
        if (mouseJoy) updateKnob(e.clientX, e.clientY);
      });
      global.addEventListener('mouseup', function () {
        if (mouseJoy) {
          mouseJoy = false;
          resetKnob();
        }
      });
    }

    // 360 camera swipe area
    var swipeLayer = document.getElementById('cam-swipe-zone');
    if (swipeLayer) {
      swipeLayer.addEventListener('touchstart', function (e) {
        if (self.camSwipeTouchId !== null) return;
        var t = e.changedTouches[0];
        self.camSwipeTouchId = t.identifier;
        self.lastSwipePos.x = t.clientX;
        self.lastSwipePos.y = t.clientY;
        self.isSwipingCam = true;
      }, { passive: true });

      swipeLayer.addEventListener('touchmove', function (e) {
        var sens = (Kokboru.saveManager && Kokboru.saveManager.data.settings.cameraSensitivity) || 1.0;
        for (var i = 0; i < e.changedTouches.length; i++) {
          var t = e.changedTouches[i];
          if (t.identifier === self.camSwipeTouchId) {
            var dx = t.clientX - self.lastSwipePos.x;
            var dy = t.clientY - self.lastSwipePos.y;
            self.lastSwipePos.x = t.clientX;
            self.lastSwipePos.y = t.clientY;
            self.camYawOffset -= dx * 0.0055 * sens;
            self.camPitch = Math.max(0.14, Math.min(0.85, self.camPitch + dy * 0.004 * sens));
            break;
          }
        }
      }, { passive: true });

      function endCamSwipe(e) {
        for (var i = 0; i < e.changedTouches.length; i++) {
          if (e.changedTouches[i].identifier === self.camSwipeTouchId) {
            self.camSwipeTouchId = null;
            self.isSwipingCam = false;
            break;
          }
        }
      }
      swipeLayer.addEventListener('touchend', endCamSwipe);
      swipeLayer.addEventListener('touchcancel', endCamSwipe);
    }

    // Action buttons
    var btnSprint = document.getElementById('btn-act-sprint');
    if (btnSprint) {
      var setSprint = function (active) {
        self.sprintHeld = active;
        btnSprint.classList.toggle('pressed', active);
      };
      btnSprint.addEventListener('touchstart', function (e) { e.preventDefault(); setSprint(true); }, { passive: false });
      btnSprint.addEventListener('touchend', function () { setSprint(false); });
      btnSprint.addEventListener('touchcancel', function () { setSprint(false); });
      btnSprint.addEventListener('mousedown', function () { setSprint(true); });
      global.addEventListener('mouseup', function () { if (self.sprintHeld) setSprint(false); });
    }

    function bindInstantAction(btn, actionName) {
      if (!btn) return;
      var lastTouchMs = 0;
      btn.addEventListener('touchstart', function (e) {
        e.preventDefault();
        lastTouchMs = Date.now();
        if (Kokboru.audioEngine) Kokboru.audioEngine.unlock();
        self.onAction(actionName);
      }, { passive: false });
      btn.addEventListener('click', function () {
        if (Date.now() - lastTouchMs < 450) return;
        self.onAction(actionName);
      });
    }

    bindInstantAction(document.getElementById('btn-act-primary'), 'primary');
    bindInstantAction(document.getElementById('btn-act-tackle'), 'tackle');
    bindInstantAction(document.getElementById('btn-act-pass'), 'pass');

    var btnCamPreset = document.getElementById('btn-hud-cam');
    var btnCamLabel = document.getElementById('btn-hud-cam-label');
    if (btnCamPreset) {
      btnCamPreset.addEventListener('click', function () {
        if (Kokboru.audioEngine) Kokboru.audioEngine.playClick();
        self.camDistIndex = (self.camDistIndex + 1) % self.camPresets.length;
        self.camYawOffset = 0;
        if (btnCamLabel) {
          btnCamLabel.textContent = self.camPresets[self.camDistIndex].label;
        }
      });
    }
  };

  ControlsController.prototype._bindKeyboard = function () {
    var self = this;
    global.addEventListener('keydown', function (e) {
      self.keys[e.code] = true;
      if (e.code === 'KeyE') self.onAction('primary');
      if (e.code === 'Space') self.onAction('tackle');
      if (e.code === 'KeyQ') self.onAction('pass');
    });
    global.addEventListener('keyup', function (e) {
      self.keys[e.code] = false;
    });
  };

  ControlsController.prototype.triggerShake = function (amp, duration) {
    this.shakeAmp = amp || 0.28;
    this.shakeTime = duration || 0.24;
  };

  ControlsController.prototype.reset = function () {
    this.joyActive = false;
    this.joyTouchId = null;
    this.joyVec.x = 0;
    this.joyVec.y = 0;
    this.sprintHeld = false;
    this.camSwipeTouchId = null;
    this.isSwipingCam = false;
    var joyBase = document.getElementById('joy-base');
    var joyKnob = document.getElementById('joy-knob');
    var btnSprint = document.getElementById('btn-act-sprint');
    if (joyBase) joyBase.style.opacity = '0.68';
    if (joyKnob) joyKnob.style.transform = 'translate(-50%, -50%)';
    if (btnSprint) btnSprint.classList.remove('pressed');
  };

  ControlsController.prototype.applyHudLayout = function () {
    var st = (Kokboru.saveManager && Kokboru.saveManager.data.settings) || {};
    var scale = Math.max(0.75, Math.min(1.35, st.hudScale || 1.0));
    var opacity = Math.max(0.25, Math.min(1.0, typeof st.hudOpacity === 'number' ? st.hudOpacity : 0.88));
    var preset = (Kokboru.HUD_LAYOUT_PRESETS && Kokboru.HUD_LAYOUT_PRESETS[st.hudPreset || 'standard']) || { joy: { x: 0, y: 0 }, act: { x: 0, y: 0 }, scale: 1.0 };
    var offsets = st.hudOffsets || {};
    var effScale = scale * (preset.scale || 1.0);

    var joy = document.getElementById('joy-zone');
    var act = document.getElementById('action-cluster');
    if (joy) {
      var jo = offsets.joy || preset.joy || { x: 0, y: 0 };
      joy.style.opacity = String(opacity);
      joy.style.transformOrigin = 'bottom left';
      joy.style.transform = 'translate(' + jo.x + 'px, ' + jo.y + 'px) scale(' + effScale + ')';
    }
    if (act) {
      var ao = offsets.act || preset.act || { x: 0, y: 0 };
      act.style.opacity = String(opacity);
      act.style.transformOrigin = 'bottom right';
      act.style.transform = 'translate(' + ao.x + 'px, ' + ao.y + 'px) scale(' + effScale + ')';
    }
  };

  ControlsController.prototype.getPlayerInput = function (player, camera) {
    var joySens = (Kokboru.saveManager && Kokboru.saveManager.data.settings.joySensitivity) || 1.0;
    var jx = this.joyVec.x * joySens;
    var jy = this.joyVec.y * joySens;

    if (this.keys.KeyA || this.keys.ArrowLeft) jx -= 1;
    if (this.keys.KeyD || this.keys.ArrowRight) jx += 1;
    if (this.keys.KeyW || this.keys.ArrowUp) jy -= 1;
    if (this.keys.KeyS || this.keys.ArrowDown) jy += 1;

    var mag = Math.sqrt(jx * jx + jy * jy);
    var throttle = Math.min(1, mag);
    var sprint = this.sprintHeld || !!this.keys.ShiftLeft || !!this.keys.ShiftRight;

    var desiredDir = null;
    if (mag > 0.12 && camera) {
      camera.getWorldDirection(this._camForward);
      this._camForward.y = 0;
      if (this._camForward.lengthSq() < 0.0001) this._camForward.set(0, 0, 1);
      this._camForward.normalize();

      this._camRight.crossVectors(this._camForward, this._upVec).normalize();
      var worldX = this._camRight.x * (jx / mag) + this._camForward.x * (-jy / mag);
      var worldZ = this._camRight.z * (jx / mag) + this._camForward.z * (-jy / mag);
      this._desiredDirVec.set(worldX, 0, worldZ).normalize();
      desiredDir = this._desiredDirVec;
    }

    return {
      steerX: 0,
      throttle: throttle,
      desiredDir: desiredDir,
      sprint: sprint
    };
  };

  ControlsController.prototype.updateCamera = function (dt, camera, player) {
    if (!camera || !player) return;
    var preset = this.camPresets[this.camDistIndex];

    // Gently recenter yaw behind horse when galloping & not actively swiping
    if (!this.isSwipingCam && player.speed > 4.0) {
      while (this.camYawOffset > Math.PI) this.camYawOffset -= Math.PI * 2;
      while (this.camYawOffset < -Math.PI) this.camYawOffset += Math.PI * 2;
      this.camYawOffset *= Math.max(0, 1 - dt * 1.65);
    }

    var totalYaw = player.heading + Math.PI + this.camYawOffset;
    var dist = preset.dist + (player.speed / 20) * 1.4;
    var height = preset.height + Math.sin(this.camPitch) * 2.2;

    var idealX = player.pos.x + Math.sin(totalYaw) * dist;
    var idealZ = player.pos.z + Math.cos(totalYaw) * dist;
    var idealY = height;

    var lerpAlpha = Math.min(1, dt * 7.5);
    this.currentCamPos.x += (idealX - this.currentCamPos.x) * lerpAlpha;
    this.currentCamPos.y += (idealY - this.currentCamPos.y) * lerpAlpha;
    this.currentCamPos.z += (idealZ - this.currentCamPos.z) * lerpAlpha;

    var lookAheadX = player.pos.x + Math.sin(player.heading) * 3.2;
    var lookAheadZ = player.pos.z + Math.cos(player.heading) * 3.2;
    this.currentLookAt.x += (lookAheadX - this.currentLookAt.x) * Math.min(1, dt * 10);
    this.currentLookAt.y += (1.65 - this.currentLookAt.y) * Math.min(1, dt * 10);
    this.currentLookAt.z += (lookAheadZ - this.currentLookAt.z) * Math.min(1, dt * 10);

    camera.position.copy(this.currentCamPos);
    if (this.shakeTime > 0) {
      this.shakeTime = Math.max(0, this.shakeTime - dt);
      camera.position.x += (Math.random() - 0.5) * this.shakeAmp;
      camera.position.y += (Math.random() - 0.5) * this.shakeAmp * 0.7;
    }

    // Dynamic FOV boost at full gallop
    var targetFov = 50 + (player.speed / 20) * 11;
    if (Math.abs(camera.fov - targetFov) > 0.1) {
      camera.fov += (targetFov - camera.fov) * Math.min(1, dt * 5);
      camera.updateProjectionMatrix();
    }

    camera.lookAt(this.currentLookAt);
  };

  ControlsController.prototype.updateReplayCamera = function (dt, camera, focusX, focusZ, elapsed) {
    if (!camera) return;
    var angle = 0.65 + elapsed * 0.42;
    var dist = 8.4;
    var tx = focusX + Math.sin(angle) * dist;
    var tz = focusZ + Math.cos(angle) * dist;
    var ty = 4.1;
    camera.position.x += (tx - camera.position.x) * Math.min(1, dt * 6);
    camera.position.y += (ty - camera.position.y) * Math.min(1, dt * 6);
    camera.position.z += (tz - camera.position.z) * Math.min(1, dt * 6);
    this.currentLookAt.set(focusX, 1.35, focusZ);
    camera.lookAt(this.currentLookAt);
  };

  ControlsController.prototype.renderMinimap = function (canvas, riders, ulak, bounds) {
    if (!canvas) return;
    var ctx = canvas.getContext('2d');
    var w = canvas.width;
    var h = canvas.height;

    ctx.clearRect(0, 0, w, h);
    ctx.fillStyle = 'rgba(18, 36, 22, 0.88)';
    ctx.fillRect(0, 0, w, h);

    ctx.strokeStyle = 'rgba(255,255,255,0.35)';
    ctx.lineWidth = 1;
    ctx.strokeRect(3, 3, w - 6, h - 6);
    ctx.beginPath();
    ctx.moveTo(3, h * 0.5);
    ctx.lineTo(w - 3, h * 0.5);
    ctx.stroke();

    function toMapX(wx) { return ((wx + bounds.halfW) / (bounds.halfW * 2)) * (w - 10) + 5; }
    function toMapY(wz) { return ((bounds.halfL - wz) / (bounds.halfL * 2)) * (h - 10) + 5; }

    // Red Kazan (Top target) & Blue Kazan (Bottom home)
    ctx.strokeStyle = '#ef4444';
    ctx.lineWidth = 2;
    ctx.beginPath();
    ctx.arc(toMapX(0), toMapY(bounds.kazanZ), 5.5, 0, Math.PI * 2);
    ctx.stroke();

    ctx.strokeStyle = '#3b82f6';
    ctx.beginPath();
    ctx.arc(toMapX(0), toMapY(-bounds.kazanZ), 5.5, 0, Math.PI * 2);
    ctx.stroke();

    // Riders
    for (var i = 0; i < riders.length; i++) {
      var r = riders[i];
      var rx = toMapX(r.pos.x);
      var ry = toMapY(r.pos.z);
      ctx.fillStyle = r.isPlayer ? '#fde047' : (r.team === 'blue' ? '#60a5fa' : '#f87171');
      ctx.beginPath();
      ctx.arc(rx, ry, r.isPlayer ? 4.2 : 3.0, 0, Math.PI * 2);
      ctx.fill();
    }

    // Ulak marker
    if (ulak) {
      ctx.fillStyle = '#facc15';
      ctx.strokeStyle = '#111';
      ctx.lineWidth = 1;
      ctx.beginPath();
      ctx.arc(toMapX(ulak.pos.x), toMapY(ulak.pos.z), 4.0, 0, Math.PI * 2);
      ctx.fill();
      ctx.stroke();
    }
  };

  Kokboru.ControlsController = ControlsController;
})(window);
