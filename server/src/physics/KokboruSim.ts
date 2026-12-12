export type TeamSide = 'blue' | 'red';

export interface SimBounds {
  halfW: number;
  halfL: number;
  kazanZ: number;
  kazanR: number;
}

export interface RiderSimInput {
  throttle: number; // 0..1
  desiredDirX: number;
  desiredDirZ: number;
  hasDesiredDir: boolean;
  sprint: boolean;
}

export interface RiderSimState {
  id: string;
  uid: string;
  name: string;
  team: TeamSide;
  isBot: boolean;
  x: number;
  z: number;
  heading: number;
  speed: number;
  stamina: number;
  maxStamina: number;
  baseMaxSpeed: number;
  sprintMaxSpeed: number;
  accelRate: number;
  strength: number;
  stunTimer: number;
  dashTimer: number;
  dashCooldown: number;
  pickupCooldown: number;
  hasUlak: boolean;
  goals: number;
  tackles: number;
  input: RiderSimInput;
}

export interface UlakSimState {
  state: 'GROUND' | 'CARRIED' | 'THROWN';
  carrierId: string | null;
  x: number;
  y: number;
  z: number;
  vx: number;
  vy: number;
  vz: number;
}

export const DEFAULT_ARENA_BOUNDS: SimBounds = {
  halfW: 36,
  halfL: 80,
  kazanZ: 64,
  kazanR: 4.1
};

export function createInitialUlak(): UlakSimState {
  return {
    state: 'GROUND',
    carrierId: null,
    x: 0,
    y: 0.19,
    z: 0,
    vx: 0,
    vy: 0,
    vz: 0
  };
}

export function triggerRiderTackle(rider: RiderSimState): boolean {
  if (rider.dashCooldown > 0 || rider.stunTimer > 0 || rider.stamina < 18) return false;
  rider.stamina = Math.max(0, rider.stamina - 22);
  rider.dashTimer = 0.42;
  rider.dashCooldown = 1.45;
  rider.speed = Math.max(rider.speed, rider.sprintMaxSpeed * 1.12);
  return true;
}

export function stepKokboruSimulation(
  dt: number,
  riders: RiderSimState[],
  ulak: UlakSimState,
  bounds: SimBounds,
  onGoal: (scoringTeam: TeamSide, scorer: RiderSimState | null) => void
): { knockLooseOccurred: boolean } {
  const safeDt = Math.min(0.05, Math.max(0.001, dt));
  let knockLooseOccurred = false;

  // 1. Update each rider's kinematics (anti-cheat velocity caps + realistic no-pivot turns)
  for (const r of riders) {
    if (r.dashTimer > 0) r.dashTimer = Math.max(0, r.dashTimer - safeDt);
    if (r.dashCooldown > 0) r.dashCooldown = Math.max(0, r.dashCooldown - safeDt);
    if (r.pickupCooldown > 0) r.pickupCooldown = Math.max(0, r.pickupCooldown - safeDt);

    if (r.stunTimer > 0) {
      r.stunTimer = Math.max(0, r.stunTimer - safeDt);
      r.speed = Math.max(0, r.speed - 14 * safeDt);
    } else {
      const clampedThrottle = Math.max(0, Math.min(1, r.input.throttle || 0));
      const isSprinting = r.input.sprint && r.stamina > 4 && (clampedThrottle > 0.25 || r.dashTimer > 0);
      if (isSprinting && r.dashTimer <= 0) {
        r.stamina = Math.max(0, r.stamina - 21 * safeDt);
      } else {
        r.stamina = Math.min(r.maxStamina, r.stamina + 14 * safeDt);
      }

      const maxSpd = isSprinting || r.dashTimer > 0 ? r.sprintMaxSpeed : r.baseMaxSpeed;
      let targetSpeed = maxSpd * clampedThrottle;
      if (r.dashTimer > 0) targetSpeed = r.sprintMaxSpeed * 1.15;
      if (r.hasUlak) targetSpeed *= 0.94;

      let diff = 0;
      if (r.input.hasDesiredDir) {
        const len = Math.hypot(r.input.desiredDirX, r.input.desiredDirZ);
        if (len > 0.001) {
          const targetH = Math.atan2(r.input.desiredDirX / len, r.input.desiredDirZ / len);
          diff = targetH - r.heading;
          while (diff > Math.PI) diff -= Math.PI * 2;
          while (diff < -Math.PI) diff += Math.PI * 2;
          if (Math.abs(diff) > 0.1 && targetSpeed < 2.2) {
            if (clampedThrottle > 0.02 || Math.abs(diff) > 0.3) {
              targetSpeed = Math.max(targetSpeed, Math.min(4.2, 1.9 + Math.abs(diff) * 1.6));
            }
          }
          if (targetSpeed > 8.5 && Math.abs(diff) > 0.72) {
            targetSpeed *= Math.max(0.72, 1.0 - (Math.abs(diff) - 0.72) * 0.22);
          }
        }
      }

      if (r.speed < targetSpeed) {
        r.speed = Math.min(targetSpeed, r.speed + r.accelRate * safeDt);
      } else {
        r.speed = Math.max(targetSpeed, r.speed - 16.5 * safeDt);
      }

      // Hard server velocity ceiling
      const absoluteCeiling = r.sprintMaxSpeed * 1.18;
      if (r.speed > absoluteCeiling) r.speed = absoluteCeiling;

      if (r.speed >= 0.22 && r.input.hasDesiredDir) {
        const u = Math.max(0, Math.min(1, (r.speed - 0.22) / 2.38));
        const speedRamp = u * u * (3 - 2 * u);
        const gaitArcRate = 2.55 - 0.83 * Math.min(1, Math.max(0, (r.speed - 4.0) / 14.0));
        const maxStep = speedRamp * gaitArcRate * safeDt;
        const deltaH = Math.abs(diff) > 0.01 ? Math.max(-maxStep, Math.min(maxStep, diff)) : 0;
        r.heading += deltaH;
      }
    }

    r.x += Math.sin(r.heading) * r.speed * safeDt;
    r.z += Math.cos(r.heading) * r.speed * safeDt;

    const limX = bounds.halfW - 1.4;
    const limZ = bounds.halfL - 1.4;
    if (r.x > limX) { r.x = limX; r.speed *= 0.7; }
    if (r.x < -limX) { r.x = -limX; r.speed *= 0.7; }
    if (r.z > limZ) { r.z = limZ; r.speed *= 0.7; }
    if (r.z < -limZ) { r.z = -limZ; r.speed *= 0.7; }
  }

  // 2. Authoritative horse-to-horse separation & tackle knock-loose
  for (let i = 0; i < riders.length; i++) {
    for (let j = i + 1; j < riders.length; j++) {
      const a = riders[i];
      const b = riders[j];
      const dx = b.x - a.x;
      const dz = b.z - a.z;
      const dist = Math.hypot(dx, dz);
      const minDist = 1.95;

      if (dist < minDist && dist > 0.001) {
        const nx = dx / dist;
        const nz = dz / dist;
        const overlap = (minDist - dist) * 0.5;
        a.x -= nx * overlap;
        a.z -= nz * overlap;
        b.x += nx * overlap;
        b.z += nz * overlap;

        if (a.team !== b.team) {
          const aAttack = a.dashTimer > 0 || a.speed > b.speed + 4.5;
          const bAttack = b.dashTimer > 0 || b.speed > a.speed + 4.5;

          if (aAttack && ulak.carrierId === b.id) {
            ulak.carrierId = null;
            ulak.state = 'THROWN';
            ulak.vx = nx * 7.5;
            ulak.vy = 5.5;
            ulak.vz = nz * 7.5;
            ulak.y = 1.3;
            b.hasUlak = false;
            b.pickupCooldown = 1.1;
            b.stunTimer = 0.85;
            a.tackles += 1;
            knockLooseOccurred = true;
          } else if (bAttack && ulak.carrierId === a.id) {
            ulak.carrierId = null;
            ulak.state = 'THROWN';
            ulak.vx = -nx * 7.5;
            ulak.vy = 5.5;
            ulak.vz = -nz * 7.5;
            ulak.y = 1.3;
            a.hasUlak = false;
            a.pickupCooldown = 1.1;
            a.stunTimer = 0.85;
            b.tackles += 1;
            knockLooseOccurred = true;
          }
        }
      }
    }
  }

  // 3. Ulak pickup, carry & goal validation
  if (ulak.state === 'GROUND') {
    for (const r of riders) {
      if (r.pickupCooldown <= 0 && r.stunTimer <= 0) {
        const dU = Math.hypot(r.x - ulak.x, r.z - ulak.z);
        const threshold = r.speed < 13.0 ? 1.5 : 1.0;
        if (dU < threshold) {
          ulak.state = 'CARRIED';
          ulak.carrierId = r.id;
          r.hasUlak = true;
          break;
        }
      }
    }
  } else if (ulak.state === 'CARRIED' && ulak.carrierId) {
    const carrier = riders.find((r) => r.id === ulak.carrierId) || null;
    if (!carrier) {
      ulak.state = 'GROUND';
      ulak.carrierId = null;
      ulak.y = 0.19;
    } else {
      ulak.x = carrier.x - Math.cos(carrier.heading) * 0.45;
      ulak.z = carrier.z + Math.sin(carrier.heading) * 0.45;
      ulak.y = 1.35;

      const targetGoalZ = carrier.team === 'blue' ? bounds.kazanZ : -bounds.kazanZ;
      if (Math.hypot(carrier.x, carrier.z - targetGoalZ) <= bounds.kazanR + 0.5) {
        carrier.goals += 1;
        onGoal(carrier.team, carrier);
      }
    }
  } else if (ulak.state === 'THROWN') {
    ulak.vy -= 16.5 * safeDt;
    ulak.x += ulak.vx * safeDt;
    ulak.y += ulak.vy * safeDt;
    ulak.z += ulak.vz * safeDt;
    if (ulak.y <= 0.19) {
      ulak.y = 0.19;
      if (Math.abs(ulak.vy) > 2.2) {
        ulak.vy = -ulak.vy * 0.32;
        ulak.vx *= 0.65;
        ulak.vz *= 0.65;
      } else {
        ulak.vx = 0;
        ulak.vy = 0;
        ulak.vz = 0;
        ulak.state = 'GROUND';
      }
    }
    ulak.x = Math.max(-bounds.halfW + 1, Math.min(bounds.halfW - 1, ulak.x));
    ulak.z = Math.max(-bounds.halfL + 1, Math.min(bounds.halfL - 1, ulak.z));

    const dRed = Math.hypot(ulak.x, ulak.z - bounds.kazanZ);
    const dBlue = Math.hypot(ulak.x, ulak.z + bounds.kazanZ);
    if (dRed <= bounds.kazanR && ulak.y <= 2.1) {
      onGoal('blue', null);
    } else if (dBlue <= bounds.kazanR && ulak.y <= 2.1) {
      onGoal('red', null);
    }
  }

  return { knockLooseOccurred };
}
