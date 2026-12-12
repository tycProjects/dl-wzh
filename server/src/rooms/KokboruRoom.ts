import { Room, Client } from '@colyseus/core';
import { Schema, type, MapSchema } from '@colyseus/schema';
import { FieldValue } from 'firebase-admin/firestore';
import {
  DEFAULT_ARENA_BOUNDS,
  RiderSimState,
  TeamSide,
  UlakSimState,
  createInitialUlak,
  stepKokboruSimulation,
  triggerRiderTackle
} from '../physics/KokboruSim';
import { getDb, logServerError, verifyBearerToken, VerifiedUser } from '../services/firebaseAdmin';

export class PlayerSyncSchema extends Schema {
  @type('string') id: string = '';
  @type('string') uid: string = '';
  @type('string') name: string = '';
  @type('string') team: string = 'blue';
  @type('boolean') isBot: boolean = false;
  @type('string') kitId: string = 'nat_red_white';
  @type('string') headgear: string = 'helmet';
  @type('number') x: number = 0;
  @type('number') z: number = 0;
  @type('number') heading: number = 0;
  @type('number') speed: number = 0;
  @type('number') stamina: number = 100;
  @type('boolean') hasUlak: boolean = false;
  @type('boolean') stunned: boolean = false;
  @type('boolean') connected: boolean = true;
}

export class KokboruRoomState extends Schema {
  @type('string') mode: string = 'quick';
  @type('string') format: string = '4v4';
  @type('string') stadiumId: string = 'national';
  @type('string') weatherId: string = 'clear';
  @type('string') phase: string = 'WAITING'; // WAITING | COUNTDOWN | PLAYING | GOAL | FINISHED
  @type('number') scoreBlue: number = 0;
  @type('number') scoreRed: number = 0;
  @type('number') period: number = 1;
  @type('number') timeLeft: number = 90;
  @type('number') ulakX: number = 0;
  @type('number') ulakY: number = 0.19;
  @type('number') ulakZ: number = 0;
  @type('string') ulakState: string = 'GROUND';
  @type('string') ulakCarrierId: string = '';
  @type({ map: PlayerSyncSchema }) players = new MapSchema<PlayerSyncSchema>();
}

interface RoomOptions {
  mode?: string;
  format?: '1v1' | '3v3' | '4v4';
  stadiumId?: string;
  weatherId?: string;
  firestoreRoomId?: string;
  fillBots?: boolean;
  periodSeconds?: number;
}

export class KokboruRoom extends Room<KokboruRoomState> {
  maxClients = 8;
  private simRiders: RiderSimState[] = [];
  private simUlak: UlakSimState = createInitialUlak();
  private lastScorerId: string | null = null;
  private phaseTimer = 0;
  private periodDuration = 90;
  private firestoreRoomId: string | null = null;
  private fillBots = true;
  private startedAtMs = 0;
  private settled = false;

  onCreate(options: RoomOptions): void {
    const state = new KokboruRoomState();
    state.mode = options.mode || 'quick';
    state.format = options.format || '4v4';
    state.stadiumId = options.stadiumId || 'national';
    state.weatherId = options.weatherId || 'clear';
    this.periodDuration = Math.max(45, Math.min(180, Number(options.periodSeconds || 90)));
    state.timeLeft = this.periodDuration;
    this.firestoreRoomId = options.firestoreRoomId || null;
    this.fillBots = options.fillBots !== false;
    this.setState(state);

    this.onMessage('input', (client, payload) => {
      const r = this.simRiders.find((x) => x.id === client.sessionId);
      if (!r || this.state.phase !== 'PLAYING') return;
      const throttle = typeof payload?.throttle === 'number' ? Math.max(0, Math.min(1, payload.throttle)) : 0;
      const dx = typeof payload?.dx === 'number' ? payload.dx : 0;
      const dz = typeof payload?.dz === 'number' ? payload.dz : 0;
      const hasDesiredDir = Boolean(payload?.hasDesiredDir) && (Math.abs(dx) > 0.01 || Math.abs(dz) > 0.01);
      r.input = {
        throttle,
        desiredDirX: dx,
        desiredDirZ: dz,
        hasDesiredDir,
        sprint: Boolean(payload?.sprint)
      };
    });

    this.onMessage('action', (client, payload) => {
      const r = this.simRiders.find((x) => x.id === client.sessionId);
      if (!r || this.state.phase !== 'PLAYING') return;
      const act = String(payload?.type || '');
      if (act === 'tackle') {
        triggerRiderTackle(r);
      } else if (act === 'primary') {
        if (this.simUlak.carrierId === r.id) {
          this.lastScorerId = r.id;
          this.throwUlak(r, 0, r.team === 'blue' ? DEFAULT_ARENA_BOUNDS.kazanZ : -DEFAULT_ARENA_BOUNDS.kazanZ, 16.8);
        } else if (this.simUlak.state === 'GROUND' && r.pickupCooldown <= 0 && r.stunTimer <= 0) {
          const d = Math.hypot(r.x - this.simUlak.x, r.z - this.simUlak.z);
          if (d < 5.4) {
            this.simUlak.state = 'CARRIED';
            this.simUlak.carrierId = r.id;
            r.hasUlak = true;
            this.lastScorerId = r.id;
          }
        }
      } else if (act === 'pass') {
        if (this.simUlak.carrierId === r.id) {
          const mate = this.findPassTeammate(r);
          if (mate) {
            this.throwUlak(r, mate.x, mate.z + (r.team === 'blue' ? 2 : -2), 17.5);
          }
        }
      }
    });

    this.onMessage('start_match', (client) => {
      if (this.state.phase === 'WAITING' && this.simRiders[0]?.id === client.sessionId) {
        this.beginMatchCountdown();
      }
    });

    this.setSimulationInterval((dtMs) => this.updateTick(dtMs / 1000), 1000 / 20);
  }

  async onAuth(_client: Client, options: { idToken?: string }): Promise<VerifiedUser> {
    if (!options?.idToken) {
      throw new Error('Firebase Auth ID token is required to join online match');
    }
    return verifyBearerToken(options.idToken);
  }

  async onJoin(client: Client, options: { nickname?: string; kitId?: string; headgear?: string }, auth?: VerifiedUser): Promise<void> {
    const uid = auth?.uid || client.sessionId;
    const blueCount = this.simRiders.filter((r) => r.team === 'blue').length;
    const redCount = this.simRiders.filter((r) => r.team === 'red').length;
    const team: TeamSide = blueCount <= redCount ? 'blue' : 'red';
    const laneIdx = team === 'blue' ? blueCount : redCount;

    const rider: RiderSimState = {
      id: client.sessionId,
      uid,
      name: String(options?.nickname || auth?.name || 'Всадник').slice(0, 24),
      team,
      isBot: false,
      x: (laneIdx - 1.5) * 6.5,
      z: team === 'blue' ? -16 : 16,
      heading: team === 'blue' ? 0 : Math.PI,
      speed: 0,
      stamina: 100,
      maxStamina: 100,
      baseMaxSpeed: 13.0,
      sprintMaxSpeed: 19.2,
      accelRate: 18.0,
      strength: 1.05,
      stunTimer: 0,
      dashTimer: 0,
      dashCooldown: 0,
      pickupCooldown: 0,
      hasUlak: false,
      goals: 0,
      tackles: 0,
      input: { throttle: 0, desiredDirX: 0, desiredDirZ: 0, hasDesiredDir: false, sprint: false }
    };
    this.simRiders.push(rider);

    const ps = new PlayerSyncSchema();
    ps.id = rider.id;
    ps.uid = rider.uid;
    ps.name = rider.name;
    ps.team = rider.team;
    ps.isBot = false;
    ps.kitId = String(options?.kitId || (team === 'blue' ? 'nat_red_white' : 'club_osh'));
    ps.headgear = String(options?.headgear || 'helmet');
    ps.x = rider.x;
    ps.z = rider.z;
    ps.heading = rider.heading;
    this.state.players.set(rider.id, ps);

    // Auto-start quick match after short join window or when 2+ humans join
    if (this.state.phase === 'WAITING' && this.simRiders.filter((r) => !r.isBot).length >= 1) {
      if (this.state.mode === 'quick') {
        this.clock.setTimeout(() => {
          if (this.state.phase === 'WAITING') this.beginMatchCountdown();
        }, 1200);
      }
    }
  }

  async onLeave(client: Client, consented?: boolean): Promise<void> {
    const ps = this.state.players.get(client.sessionId);
    if (ps) ps.connected = false;
    try {
      if (consented) throw new Error('Consented leave');
      await this.allowReconnection(client, 30);
      if (ps) ps.connected = true;
    } catch {
      const idx = this.simRiders.findIndex((r) => r.id === client.sessionId);
      if (idx >= 0) {
        if (this.simUlak.carrierId === client.sessionId) {
          this.simUlak.state = 'GROUND';
          this.simUlak.carrierId = null;
          this.simUlak.y = 0.19;
        }
        this.simRiders.splice(idx, 1);
      }
      this.state.players.delete(client.sessionId);
    }
  }

  private beginMatchCountdown(): void {
    const targetPerTeam = this.state.format === '1v1' ? 1 : this.state.format === '3v3' ? 3 : 4;
    if (this.fillBots) {
      (['blue', 'red'] as TeamSide[]).forEach((team) => {
        let count = this.simRiders.filter((r) => r.team === team).length;
        while (count < targetPerTeam) {
          const botId = `bot_${team}_${count + 1}`;
          const r: RiderSimState = {
            id: botId,
            uid: botId,
            name: team === 'blue' ? `Аргымак-${count + 1}` : `Тулпар-${count + 1}`,
            team,
            isBot: true,
            x: (count - 1.5) * 6.5,
            z: team === 'blue' ? (count === 3 ? -30 : -15) : (count === 3 ? 30 : 15),
            heading: team === 'blue' ? 0 : Math.PI,
            speed: 0,
            stamina: 100,
            maxStamina: 100,
            baseMaxSpeed: 12.4,
            sprintMaxSpeed: 18.4,
            accelRate: 17.0,
            strength: 1.0,
            stunTimer: 0,
            dashTimer: 0,
            dashCooldown: 0,
            pickupCooldown: 0,
            hasUlak: false,
            goals: 0,
            tackles: 0,
            input: { throttle: 0, desiredDirX: 0, desiredDirZ: 0, hasDesiredDir: false, sprint: false }
          };
          this.simRiders.push(r);
          const ps = new PlayerSyncSchema();
          ps.id = botId;
          ps.uid = botId;
          ps.name = r.name;
          ps.team = team;
          ps.isBot = true;
          ps.x = r.x;
          ps.z = r.z;
          ps.heading = r.heading;
          this.state.players.set(botId, ps);
          count++;
        }
      });
    }

    this.startedAtMs = Date.now();
    this.resetPositions();
    this.state.phase = 'COUNTDOWN';
    this.phaseTimer = 2.0;
    this.updateFirestoreRoomStatus('active');
  }

  private resetPositions(): void {
    this.simUlak = createInitialUlak();
    const blue = this.simRiders.filter((r) => r.team === 'blue');
    const red = this.simRiders.filter((r) => r.team === 'red');
    blue.forEach((r, i) => {
      r.x = (i - (blue.length - 1) * 0.5) * 7.2;
      r.z = i === 3 ? -30 : -15;
      r.heading = 0;
      r.speed = 0;
      r.hasUlak = false;
      r.stamina = r.maxStamina;
    });
    red.forEach((r, i) => {
      r.x = -(i - (red.length - 1) * 0.5) * 7.2;
      r.z = i === 3 ? 30 : 15;
      r.heading = Math.PI;
      r.speed = 0;
      r.hasUlak = false;
      r.stamina = r.maxStamina;
    });
  }

  private findPassTeammate(carrier: RiderSimState): RiderSimState | null {
    let best: RiderSimState | null = null;
    let bestScore = -1e9;
    const dirSign = carrier.team === 'blue' ? 1 : -1;
    for (const r of this.simRiders) {
      if (r.id === carrier.id || r.team !== carrier.team) continue;
      const dist = Math.hypot(r.x - carrier.x, r.z - carrier.z);
      const sc = r.z * dirSign - dist * 0.45;
      if (sc > bestScore) {
        bestScore = sc;
        best = r;
      }
    }
    return best;
  }

  private throwUlak(carrier: RiderSimState, tx: number, tz: number, power: number): void {
    carrier.pickupCooldown = 0.65;
    carrier.hasUlak = false;
    this.simUlak.carrierId = null;
    this.simUlak.state = 'THROWN';
    let dx = tx - this.simUlak.x;
    let dz = tz - this.simUlak.z;
    const len = Math.hypot(dx, dz);
    if (len > 0.1) {
      dx /= len;
      dz /= len;
    } else {
      dx = Math.sin(carrier.heading);
      dz = Math.cos(carrier.heading);
    }
    this.simUlak.vx = dx * power;
    this.simUlak.vy = 6.2;
    this.simUlak.vz = dz * power;
    this.simUlak.y = 1.35;
  }

  private updateBots(): void {
    for (const bot of this.simRiders) {
      if (!bot.isBot) continue;
      let tx = this.simUlak.x;
      let tz = this.simUlak.z;
      let sprint = false;
      if (this.simUlak.carrierId === bot.id) {
        tx = 0;
        tz = bot.team === 'blue' ? DEFAULT_ARENA_BOUNDS.kazanZ : -DEFAULT_ARENA_BOUNDS.kazanZ;
        sprint = true;
      } else if (this.simUlak.carrierId) {
        const car = this.simRiders.find((r) => r.id === this.simUlak.carrierId);
        if (car) {
          tx = car.x;
          tz = car.z;
          sprint = car.team !== bot.team;
          if (car.team !== bot.team && Math.hypot(car.x - bot.x, car.z - bot.z) < 4.5) {
            triggerRiderTackle(bot);
          }
        }
      }
      const dx = tx - bot.x;
      const dz = tz - bot.z;
      const dist = Math.hypot(dx, dz);
      bot.input = {
        throttle: dist > 1.2 ? 0.92 : 0.3,
        desiredDirX: dx,
        desiredDirZ: dz,
        hasDesiredDir: dist > 0.4,
        sprint: sprint || dist > 18
      };
    }
  }

  private updateTick(dt: number): void {
    if (this.state.phase === 'WAITING' || this.state.phase === 'FINISHED') return;

    if (this.state.phase === 'COUNTDOWN') {
      this.phaseTimer -= dt;
      if (this.phaseTimer <= 0) {
        this.state.phase = 'PLAYING';
      }
    } else if (this.state.phase === 'GOAL') {
      this.phaseTimer -= dt;
      if (this.phaseTimer <= 0) {
        this.resetPositions();
        this.state.phase = 'COUNTDOWN';
        this.phaseTimer = 1.5;
      }
    } else if (this.state.phase === 'PLAYING') {
      this.state.timeLeft = Math.max(0, this.state.timeLeft - dt);
      this.updateBots();
      stepKokboruSimulation(dt, this.simRiders, this.simUlak, DEFAULT_ARENA_BOUNDS, (scoringTeam, scorer) => {
        if (scoringTeam === 'blue') this.state.scoreBlue += 1;
        else this.state.scoreRed += 1;
        if (!scorer && this.lastScorerId) {
          const prev = this.simRiders.find((r) => r.id === this.lastScorerId && r.team === scoringTeam);
          if (prev) prev.goals += 1;
        }
        this.simUlak.carrierId = null;
        this.simUlak.state = 'GROUND';
        this.simRiders.forEach((r) => (r.hasUlak = false));
        this.state.phase = 'GOAL';
        this.phaseTimer = 2.4;
      });

      if (this.state.phase === 'PLAYING' && this.state.timeLeft <= 0) {
        if (this.state.period < 3) {
          this.state.period += 1;
          this.state.timeLeft = this.periodDuration;
          this.resetPositions();
          this.state.phase = 'COUNTDOWN';
          this.phaseTimer = 2.0;
        } else {
          this.state.phase = 'FINISHED';
          this.settleMatch();
        }
      }
    }

    // Sync schema snapshot
    this.state.ulakX = Number(this.simUlak.x.toFixed(3));
    this.state.ulakY = Number(this.simUlak.y.toFixed(3));
    this.state.ulakZ = Number(this.simUlak.z.toFixed(3));
    this.state.ulakState = this.simUlak.state;
    this.state.ulakCarrierId = this.simUlak.carrierId || '';

    for (const r of this.simRiders) {
      const ps = this.state.players.get(r.id);
      if (!ps) continue;
      ps.x = Number(r.x.toFixed(3));
      ps.z = Number(r.z.toFixed(3));
      ps.heading = Number(r.heading.toFixed(3));
      ps.speed = Number(r.speed.toFixed(2));
      ps.stamina = Math.round(r.stamina);
      ps.hasUlak = r.hasUlak;
      ps.stunned = r.stunTimer > 0;
    }
  }

  private async updateFirestoreRoomStatus(status: string): Promise<void> {
    if (!this.firestoreRoomId) return;
    try {
      await getDb().collection('match_rooms').doc(this.firestoreRoomId).update({
        status,
        updatedAt: FieldValue.serverTimestamp()
      });
    } catch (err) {
      logServerError('updateFirestoreRoomStatus', err);
    }
  }

  private async settleMatch(): Promise<void> {
    if (this.settled) return;
    this.settled = true;
    const humans = this.simRiders.filter((r) => !r.isBot);
    const winnerTeam: 'blue' | 'red' | 'draw' =
      this.state.scoreBlue > this.state.scoreRed ? 'blue' : this.state.scoreRed > this.state.scoreBlue ? 'red' : 'draw';
    const durationSeconds = Math.max(1, Math.round((Date.now() - this.startedAtMs) / 1000));

    try {
      const db = getDb();
      const participantUids = humans.map((h) => h.uid).slice(0, 8);
      if (participantUids.length > 0) {
        await db.collection('match_history').add({
          roomId: this.firestoreRoomId || this.roomId,
          mode: this.state.mode,
          stadiumId: this.state.stadiumId,
          scoreBlue: this.state.scoreBlue,
          scoreRed: this.state.scoreRed,
          winnerTeam,
          participantUids,
          durationSeconds,
          finishedAt: FieldValue.serverTimestamp()
        });
      }

      for (const h of humans) {
        const won = winnerTeam === h.team;
        const coinReward = (won ? 350 : 140) + h.goals * 80 + h.tackles * 20;
        const ratingDelta = won ? 24 : winnerTeam === 'draw' ? 4 : -14;
        const userRef = db.collection('users').doc(h.uid);
        await db.runTransaction(async (tx) => {
          const snap = await tx.get(userRef);
          if (!snap.exists) return;
          const prevRating = Number(snap.get('rating') || 1000);
          tx.update(userRef, {
            coins: FieldValue.increment(coinReward),
            rating: Math.max(100, prevRating + ratingDelta),
            matchesPlayed: FieldValue.increment(1),
            matchesWon: FieldValue.increment(won ? 1 : 0),
            goalsScored: FieldValue.increment(h.goals),
            tackles: FieldValue.increment(h.tackles),
            updatedAt: FieldValue.serverTimestamp()
          });
          tx.set(userRef.collection('transactions').doc(), {
            userId: h.uid,
            txType: 'match_reward',
            currency: 'coins',
            amount: coinReward,
            itemId: this.roomId,
            status: 'completed',
            createdAt: FieldValue.serverTimestamp()
          });
        });
      }
      await this.updateFirestoreRoomStatus('finished');
    } catch (err) {
      logServerError('settleMatch', err);
    }
  }
}
