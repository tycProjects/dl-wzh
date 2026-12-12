import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import fs from 'node:fs';
import fsp from 'node:fs/promises';
import http from 'node:http';
import path from 'node:path';
import test from 'node:test';
import { SERVER_CONFIG } from '../config';
import { app } from '../index';
import {
  createInitialUlak,
  DEFAULT_ARENA_BOUNDS,
  RiderSimState,
  stepKokboruSimulation,
  triggerRiderTackle
} from '../physics/KokboruSim';
import { computeDifferentialManifest, LocalPackMetadata } from '../routes/assets';

function makeRider(overrides: Partial<RiderSimState> = {}): RiderSimState {
  return {
    id: 'r1',
    uid: 'u1',
    name: 'Test Rider',
    team: 'blue',
    isBot: false,
    x: 0,
    z: 0,
    heading: 0,
    speed: 0,
    stamina: 100,
    maxStamina: 100,
    baseMaxSpeed: 13.5,
    sprintMaxSpeed: 19.2,
    accelRate: 11.5,
    strength: 1.0,
    stunTimer: 0,
    dashTimer: 0,
    dashCooldown: 0,
    pickupCooldown: 0,
    hasUlak: false,
    goals: 0,
    tackles: 0,
    input: {
      throttle: 0,
      desiredDirX: 0,
      desiredDirZ: 1,
      hasDesiredDir: false,
      sprint: false
    },
    ...overrides
  };
}

test('KokboruSim blocks zero-speed mechanical pivot turns and caps sprint velocity', () => {
  const rider = makeRider({
    heading: 0,
    speed: 0,
    input: { throttle: 0, desiredDirX: 1, desiredDirZ: 0, hasDesiredDir: true, sprint: true }
  });
  const ulak = createInitialUlak();
  ulak.z = 40;

  // At zero throttle and standstill, rider accelerates slightly into arc instead of snapping heading
  stepKokboruSimulation(0.05, [rider], ulak, DEFAULT_ARENA_BOUNDS, () => {});
  assert.ok(rider.heading < 0.25, `Heading must turn smoothly without snapping, got ${rider.heading}`);

  // Even under excessive sprint steps, server clamps speed below absolute ceiling
  rider.input.throttle = 1;
  rider.input.sprint = true;
  for (let i = 0; i < 100; i++) {
    stepKokboruSimulation(0.05, [rider], ulak, DEFAULT_ARENA_BOUNDS, () => {});
  }
  assert.ok(
    rider.speed <= rider.sprintMaxSpeed * 1.18 + 0.001,
    `Speed ${rider.speed} exceeded server anti-cheat ceiling`
  );
});

test('KokboruSim handles tackle knock-loose and Tai-Kazan goal scoring', () => {
  const carrier = makeRider({
    id: 'carrier',
    team: 'red',
    x: 0,
    z: 0,
    speed: 6,
    hasUlak: true
  });
  const tackler = makeRider({
    id: 'tackler',
    team: 'blue',
    x: 0,
    z: -1.4,
    heading: 0,
    speed: 19,
    hasUlak: false,
    input: { throttle: 1, desiredDirX: 0, desiredDirZ: 1, hasDesiredDir: true, sprint: true }
  });
  const ulak = createInitialUlak();
  ulak.state = 'CARRIED';
  ulak.carrierId = 'carrier';

  assert.equal(triggerRiderTackle(tackler), true);
  const res = stepKokboruSimulation(0.05, [carrier, tackler], ulak, DEFAULT_ARENA_BOUNDS, () => {});
  assert.equal(res.knockLooseOccurred, true);
  assert.equal(carrier.hasUlak, false);
  assert.equal(ulak.state, 'THROWN');
  assert.equal(tackler.tackles, 1);

  // Now test goal scoring inside Blue's target Tai-Kazan (+kazanZ)
  let scoredTeam: string | null = null;
  const scorer = makeRider({
    id: 'scorer',
    team: 'blue',
    x: 0,
    z: DEFAULT_ARENA_BOUNDS.kazanZ - 0.5,
    hasUlak: true
  });
  const goalUlak = createInitialUlak();
  goalUlak.state = 'CARRIED';
  goalUlak.carrierId = 'scorer';
  stepKokboruSimulation(0.05, [scorer], goalUlak, DEFAULT_ARENA_BOUNDS, (t) => {
    scoredTeam = t;
  });
  assert.equal(scoredTeam, 'blue');
  assert.equal(scorer.goals, 1);
});

test('Differential manifest skips unchanged files by SHA-256 and selects only updated packs', () => {
  const packs: LocalPackMetadata[] = [
    {
      packId: 'horses_hq_8k',
      packType: 'models_hq',
      platform: 'all',
      version: '2.1.0',
      sha256: 'a'.repeat(64),
      totalBytes: 8_589_934_592, // 8 GiB — verifies zero artificial MB/GB limit in metadata
      chunkSizeBytes: 8_388_608,
      chunkCount: 1024,
      fileName: 'horses_hq_8k.pak',
      published: true,
      updatedAtIso: new Date().toISOString()
    },
    {
      packId: 'chuy_valley_map',
      packType: 'maps',
      platform: 'all',
      version: '1.2.0',
      sha256: 'b'.repeat(64),
      totalBytes: 2_147_483_648,
      chunkSizeBytes: 8_388_608,
      chunkCount: 256,
      fileName: 'chuy_valley_map.pak',
      published: true,
      updatedAtIso: new Date().toISOString()
    }
  ];

  const diff = computeDifferentialManifest(packs, {
    horses_hq_8k: { version: '2.1.0', sha256: 'a'.repeat(64) },
    chuy_valley_map: { version: '1.1.0', sha256: 'c'.repeat(64) }
  });

  assert.deepEqual(diff.upToDate, ['horses_hq_8k']);
  assert.equal(diff.toDownload.length, 1);
  assert.equal(diff.toDownload[0].packId, 'chuy_valley_map');
});

test('HTTP server exposes health, honest limits, Range streaming with SHA-256, and protects Admin endpoints', async () => {
  const pubDir = path.join(SERVER_CONFIG.assetStorageDir, 'published');
  await fsp.mkdir(pubDir, { recursive: true });
  const packId = `test_pack_${Date.now()}`;
  const payload = Buffer.from('KOKBORU-ELITE-CHUNKED-STREAM-PAYLOAD-0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ');
  const sha = crypto.createHash('sha256').update(payload).digest('hex');

  const binPath = path.join(pubDir, `${packId}.bin`);
  const metaPath = path.join(pubDir, `${packId}.meta.json`);
  await fsp.writeFile(binPath, payload);
  await fsp.writeFile(
    metaPath,
    JSON.stringify({
      packId,
      packType: 'patch',
      platform: 'all',
      version: '1.0.0',
      sha256: sha,
      totalBytes: payload.length,
      chunkSizeBytes: 16,
      chunkCount: Math.ceil(payload.length / 16),
      fileName: `${packId}.bin`,
      published: true,
      updatedAtIso: new Date().toISOString()
    })
  );

  const server = http.createServer(app);
  await new Promise<void>((resolve) => server.listen(0, '127.0.0.1', () => resolve()));
  const addr = server.address();
  assert.ok(addr && typeof addr === 'object');
  const baseUrl = `http://127.0.0.1:${addr.port}`;

  try {
    // 1. Health & Honest Limits
    const healthRes = await fetch(`${baseUrl}/api/health`);
    assert.equal(healthRes.status, 200);
    const healthJson = (await healthRes.json()) as { ok: boolean };
    assert.equal(healthJson.ok, true);

    const limitsRes = await fetch(`${baseUrl}/api/assets/limits`);
    assert.equal(limitsRes.status, 200);
    const limitsJson = (await limitsRes.json()) as { appArtificialSizeLimit: null | number };
    assert.equal(limitsJson.appArtificialSizeLimit, null);

    // 2. Resumable Range Download & SHA-256 verification
    const part1 = await fetch(`${baseUrl}/api/assets/stream/${packId}`, {
      headers: { Range: 'bytes=0-19' }
    });
    assert.equal(part1.status, 206);
    assert.equal(part1.headers.get('x-pack-sha256'), sha);
    const buf1 = Buffer.from(await part1.arrayBuffer());
    assert.equal(buf1.length, 20);

    const part2 = await fetch(`${baseUrl}/api/assets/stream/${packId}`, {
      headers: { Range: `bytes=20-${payload.length - 1}` }
    });
    assert.equal(part2.status, 206);
    const buf2 = Buffer.from(await part2.arrayBuffer());
    const reassembled = Buffer.concat([buf1, buf2]);
    const actualSha = crypto.createHash('sha256').update(reassembled).digest('hex');
    assert.equal(actualSha, sha);

    // 3. Unauthenticated admin & chunk upload must be rejected (401)
    const adminRes = await fetch(`${baseUrl}/api/admin/overview`);
    assert.equal(adminRes.status, 401);

    const uploadInitRes = await fetch(`${baseUrl}/api/assets/upload-session`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ packId: 'x', sha256: 'a'.repeat(64), totalBytes: 1024 })
    });
    assert.equal(uploadInitRes.status, 401);
  } finally {
    await new Promise<void>((resolve) => server.close(() => resolve()));
    await fsp.unlink(binPath).catch(() => {});
    await fsp.unlink(metaPath).catch(() => {});
    if (fs.existsSync(pubDir) && (await fsp.readdir(pubDir)).length === 0) {
      await fsp.rmdir(pubDir).catch(() => {});
    }
  }
});
