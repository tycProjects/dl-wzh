import crypto from 'node:crypto';
import fs from 'node:fs';
import fsp from 'node:fs/promises';
import path from 'node:path';
import { Router } from 'express';
import { FieldValue } from 'firebase-admin/firestore';
import { SERVER_CONFIG } from '../config';
import { AuthenticatedRequest, requireAdmin, requireAuth } from '../middleware/auth';
import { getDb, getStorageBucketSafe, logServerError } from '../services/firebaseAdmin';

export const assetsRouter = Router();

export interface LocalPackMetadata {
  packId: string;
  packType: 'models_hq' | 'textures_pbr' | 'audio' | 'maps' | 'android_apk' | 'android_aab' | 'pc_build' | 'patch';
  platform: 'all' | 'android' | 'pc';
  version: string;
  sha256: string;
  totalBytes: number;
  chunkSizeBytes: number;
  chunkCount: number;
  fileName: string;
  published: boolean;
  updatedAtIso: string;
}

const VALID_PACK_ID = /^[a-zA-Z0-9_\-]+$/;

async function ensureStorageDirs(): Promise<void> {
  await fsp.mkdir(path.join(SERVER_CONFIG.assetStorageDir, 'staging'), { recursive: true });
  await fsp.mkdir(path.join(SERVER_CONFIG.assetStorageDir, 'published'), { recursive: true });
}

function packFilePath(packId: string): string {
  return path.join(SERVER_CONFIG.assetStorageDir, 'published', `${packId}.bin`);
}

function packMetaPath(packId: string): string {
  return path.join(SERVER_CONFIG.assetStorageDir, 'published', `${packId}.meta.json`);
}

function stagingDirPath(packId: string): string {
  return path.join(SERVER_CONFIG.assetStorageDir, 'staging', packId);
}

// Compute client delta against manifest so unchanged files are never re-downloaded
export function computeDifferentialManifest(
  packs: LocalPackMetadata[],
  clientHave: Record<string, { version?: string; sha256?: string }>
) {
  const toDownload: LocalPackMetadata[] = [];
  const upToDate: string[] = [];

  for (const p of packs) {
    const owned = clientHave[p.packId];
    if (owned && ((owned.sha256 && owned.sha256 === p.sha256) || (owned.version && owned.version === p.version && !owned.sha256))) {
      upToDate.push(p.packId);
    } else {
      toDownload.push(p);
    }
  }
  return { toDownload, upToDate };
}

// Honest platform technical limits disclosure (no fake "unlimited free" promises, zero artificial app limits)
assetsRouter.get('/limits', (_req, res) => {
  res.json(SERVER_CONFIG.platformLimitsInfo);
});

// List published packs + differential check
assetsRouter.get('/manifest', async (_req, res) => {
  try {
    await ensureStorageDirs();
    const pubDir = path.join(SERVER_CONFIG.assetStorageDir, 'published');
    const files = await fsp.readdir(pubDir);
    const localPacks: LocalPackMetadata[] = [];
    for (const f of files) {
      if (!f.endsWith('.meta.json')) continue;
      const raw = await fsp.readFile(path.join(pubDir, f), 'utf8');
      const parsed = JSON.parse(raw) as LocalPackMetadata;
      if (parsed.published) localPacks.push(parsed);
    }
    res.json({
      recommendedChunkBytes: SERVER_CONFIG.recommendedChunkBytes,
      cdnBaseUrl: SERVER_CONFIG.cdnBaseUrl || null,
      packs: localPacks
    });
  } catch (err) {
    logServerError('GET /api/assets/manifest', err);
    res.status(500).json({ error: 'Failed to read asset manifest' });
  }
});

assetsRouter.post('/manifest/diff', async (req, res) => {
  try {
    await ensureStorageDirs();
    const pubDir = path.join(SERVER_CONFIG.assetStorageDir, 'published');
    const files = await fsp.readdir(pubDir);
    const packs: LocalPackMetadata[] = [];
    for (const f of files) {
      if (!f.endsWith('.meta.json')) continue;
      const parsed = JSON.parse(await fsp.readFile(path.join(pubDir, f), 'utf8')) as LocalPackMetadata;
      if (parsed.published) packs.push(parsed);
    }
    const clientHave = (req.body?.have && typeof req.body.have === 'object') ? req.body.have : {};
    const diff = computeDifferentialManifest(packs, clientHave);
    res.json({
      recommendedChunkBytes: SERVER_CONFIG.recommendedChunkBytes,
      ...diff
    });
  } catch (err) {
    logServerError('POST /api/assets/manifest/diff', err);
    res.status(500).json({ error: 'Failed to compute differential update' });
  }
});

// Initiate or inspect a chunked upload session (supports resume of interrupted uploads)
assetsRouter.get('/upload-session/:packId', requireAuth, requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  const packId = String(req.params.packId || '');
  if (!VALID_PACK_ID.test(packId)) {
    res.status(400).json({ error: 'Invalid packId' });
    return;
  }
  await ensureStorageDirs();
  const sDir = stagingDirPath(packId);
  if (!fs.existsSync(sDir)) {
    res.status(404).json({ error: 'Session not found' });
    return;
  }
  const sessionMeta = JSON.parse(await fsp.readFile(path.join(sDir, 'session.json'), 'utf8'));
  const entries = await fsp.readdir(sDir);
  const uploadedChunks = entries
    .filter((e) => /^chunk_\d+\.part$/.test(e))
    .map((e) => Number(e.replace('chunk_', '').replace('.part', '')))
    .sort((a, b) => a - b);
  res.json({ ...sessionMeta, uploadedChunks });
});

assetsRouter.post('/upload-session', requireAuth, requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  try {
    const packId = String(req.body?.packId || '').trim();
    const packType = String(req.body?.packType || 'models_hq');
    const platform = ['all', 'android', 'pc'].includes(req.body?.platform) ? req.body.platform : 'all';
    const version = String(req.body?.version || '1.0.0').slice(0, 32);
    const sha256 = String(req.body?.sha256 || '').trim().toLowerCase();
    const totalBytes = Number(req.body?.totalBytes);
    const chunkSizeBytes = Math.max(1024, Number(req.body?.chunkSizeBytes || SERVER_CONFIG.recommendedChunkBytes));
    const fileName = String(req.body?.fileName || `${packId}.bin`).replace(/[^a-zA-Z0-9._\-]/g, '_');

    // Note: ZERO arbitrary upper limit on totalBytes — any valid non-negative integer is accepted!
    if (!VALID_PACK_ID.test(packId) || !/^[a-f0-9]{64}$/.test(sha256) || !Number.isFinite(totalBytes) || totalBytes < 0) {
      res.status(400).json({ error: 'Invalid packId, sha256 (64 hex chars), or totalBytes' });
      return;
    }

    const chunkCount = Math.max(1, Math.ceil(totalBytes / chunkSizeBytes));
    await ensureStorageDirs();
    const sDir = stagingDirPath(packId);
    await fsp.mkdir(sDir, { recursive: true });
    const sessionData = {
      packId,
      packType,
      platform,
      version,
      sha256,
      totalBytes,
      chunkSizeBytes,
      chunkCount,
      fileName,
      createdBy: req.user!.uid,
      createdAtIso: new Date().toISOString()
    };
    await fsp.writeFile(path.join(sDir, 'session.json'), JSON.stringify(sessionData, null, 2));

    const existingParts = (await fsp.readdir(sDir))
      .filter((e) => /^chunk_\d+\.part$/.test(e))
      .map((e) => Number(e.replace('chunk_', '').replace('.part', '')));

    res.status(201).json({ ...sessionData, uploadedChunks: existingParts });
  } catch (err) {
    logServerError('POST /api/assets/upload-session', err);
    res.status(500).json({ error: 'Failed to initiate upload session' });
  }
});

// Stream single raw binary chunk to staging with optional SHA-256 verification (no memory buffering limit)
assetsRouter.put('/chunk/:packId/:chunkIndex', requireAuth, requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  const packId = String(req.params.packId || '');
  const chunkIndex = Number(req.params.chunkIndex);
  if (!VALID_PACK_ID.test(packId) || !Number.isInteger(chunkIndex) || chunkIndex < 0) {
    res.status(400).json({ error: 'Invalid packId or chunkIndex' });
    return;
  }

  const sDir = stagingDirPath(packId);
  if (!fs.existsSync(path.join(sDir, 'session.json'))) {
    res.status(404).json({ error: 'Upload session not initialized' });
    return;
  }

  const partPath = path.join(sDir, `chunk_${chunkIndex}.part`);
  const tmpPath = `${partPath}.uploading`;
  const expectedChunkSha = String(req.headers['x-chunk-sha256'] || '').trim().toLowerCase();

  try {
    const hash = crypto.createHash('sha256');
    const ws = fs.createWriteStream(tmpPath);
    let byteLength = 0;

    await new Promise<void>((resolve, reject) => {
      req.on('data', (buf: Buffer) => {
        byteLength += buf.length;
        hash.update(buf);
      });
      req.on('error', reject);
      ws.on('error', reject);
      ws.on('finish', () => resolve());
      req.pipe(ws);
    });

    const actualSha = hash.digest('hex');
    if (expectedChunkSha && actualSha !== expectedChunkSha) {
      await fsp.unlink(tmpPath).catch(() => {});
      res.status(422).json({ error: 'CHUNK_CHECKSUM_MISMATCH', expectedChunkSha, actualSha });
      return;
    }

    await fsp.rename(tmpPath, partPath);
    res.json({ ok: true, packId, chunkIndex, byteLength, sha256: actualSha });
  } catch (err) {
    await fsp.unlink(tmpPath).catch(() => {});
    logServerError('PUT /api/assets/chunk', err);
    res.status(500).json({ error: 'Chunk upload stream failed' });
  }
});

// Assemble uploaded chunks via streaming, verify whole-file SHA-256, sync to Firebase Storage (if configured) & Firestore metadata
assetsRouter.post('/commit/:packId', requireAuth, requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  const packId = String(req.params.packId || '');
  if (!VALID_PACK_ID.test(packId)) {
    res.status(400).json({ error: 'Invalid packId' });
    return;
  }

  const sDir = stagingDirPath(packId);
  const sessFile = path.join(sDir, 'session.json');
  if (!fs.existsSync(sessFile)) {
    res.status(404).json({ error: 'Upload session not found' });
    return;
  }

  try {
    const sess = JSON.parse(await fsp.readFile(sessFile, 'utf8'));
    const outBin = packFilePath(packId);
    const outTmp = `${outBin}.assembling`;
    const fullHash = crypto.createHash('sha256');
    let assembledBytes = 0;

    const ws = fs.createWriteStream(outTmp);
    const chunkMetaRecords: Array<{ chunkIndex: number; byteOffset: number; byteLength: number; sha256: string }> = [];

    for (let idx = 0; idx < sess.chunkCount; idx++) {
      const p = path.join(sDir, `chunk_${idx}.part`);
      if (!fs.existsSync(p)) {
        ws.destroy();
        await fsp.unlink(outTmp).catch(() => {});
        res.status(400).json({ error: 'MISSING_CHUNK', missingChunkIndex: idx });
        return;
      }

      const chunkHash = crypto.createHash('sha256');
      let cLen = 0;
      const startOffset = assembledBytes;

      await new Promise<void>((resolve, reject) => {
        const rs = fs.createReadStream(p);
        rs.on('data', (rawChunk: Buffer | string) => {
          const buf = Buffer.isBuffer(rawChunk) ? rawChunk : Buffer.from(rawChunk);
          cLen += buf.length;
          assembledBytes += buf.length;
          chunkHash.update(buf);
          fullHash.update(buf);
          if (!ws.write(buf)) {
            rs.pause();
            ws.once('drain', () => rs.resume());
          }
        });
        rs.on('error', reject);
        rs.on('end', () => resolve());
      });

      chunkMetaRecords.push({
        chunkIndex: idx,
        byteOffset: startOffset,
        byteLength: cLen,
        sha256: chunkHash.digest('hex')
      });
    }

    await new Promise<void>((resolve, reject) => {
      ws.on('error', reject);
      ws.end(() => resolve());
    });

    const finalSha256 = fullHash.digest('hex');
    if (finalSha256 !== sess.sha256) {
      await fsp.unlink(outTmp).catch(() => {});
      res.status(422).json({ error: 'FINAL_SHA256_MISMATCH', expected: sess.sha256, actual: finalSha256 });
      return;
    }

    await fsp.rename(outTmp, outBin);

    // Stream assembled pack into Firebase Storage bucket if credentials are configured
    let cloudStorageUrl = '';
    const bucket = getStorageBucketSafe();
    if (bucket && process.env.GOOGLE_APPLICATION_CREDENTIALS) {
      try {
        const destPath = `asset_packs/${packId}/${sess.version}/${sess.fileName}`;
        await bucket.upload(outBin, {
          destination: destPath,
          resumable: true,
          metadata: {
            cacheControl: 'public, max-age=31536000, immutable',
            metadata: { sha256: finalSha256, version: sess.version }
          }
        });
        cloudStorageUrl = `gs://${SERVER_CONFIG.storageBucket}/${destPath}`;
      } catch (storageErr) {
        logServerError('FirebaseStorage.upload', storageErr);
      }
    }

    const publicUrl =
      (SERVER_CONFIG.cdnBaseUrl ? `${SERVER_CONFIG.cdnBaseUrl.replace(/\/$/, '')}/api/assets/stream/${packId}` : '') ||
      `/api/assets/stream/${packId}`;

    const meta: LocalPackMetadata = {
      packId,
      packType: sess.packType,
      platform: sess.platform,
      version: sess.version,
      sha256: finalSha256,
      totalBytes: assembledBytes,
      chunkSizeBytes: sess.chunkSizeBytes,
      chunkCount: sess.chunkCount,
      fileName: sess.fileName,
      published: true,
      updatedAtIso: new Date().toISOString()
    };
    await fsp.writeFile(packMetaPath(packId), JSON.stringify(meta, null, 2));

    // Record lightweight manifest & chunk records separately from binary payload in Firestore
    try {
      const db = getDb();
      const packRef = db.collection('asset_packs').doc(packId);
      await packRef.set({
        packId,
        packType: meta.packType,
        platform: meta.platform,
        version: meta.version,
        sha256: meta.sha256,
        totalBytes: meta.totalBytes,
        chunkSizeBytes: meta.chunkSizeBytes,
        chunkCount: meta.chunkCount,
        cdnUrl: cloudStorageUrl || publicUrl,
        published: true,
        updatedAt: FieldValue.serverTimestamp()
      });

      const batch = db.batch();
      for (const cm of chunkMetaRecords.slice(0, 450)) {
        const cRef = packRef.collection('chunks').doc(`chunk_${cm.chunkIndex}`);
        batch.set(cRef, {
          packId,
          chunkIndex: cm.chunkIndex,
          byteOffset: cm.byteOffset,
          byteLength: cm.byteLength,
          sha256: cm.sha256,
          storagePath: cloudStorageUrl || publicUrl,
          cdnUrl: `${publicUrl}`
        });
      }
      await batch.commit();
    } catch (fsErr) {
      logServerError('Firestore.asset_packs.commit', fsErr);
    }

    await fsp.rm(sDir, { recursive: true, force: true }).catch(() => {});
    res.json({ ok: true, pack: meta, downloadUrl: publicUrl, storageUrl: cloudStorageUrl || null });
  } catch (err) {
    logServerError('POST /api/assets/commit', err);
    res.status(500).json({ error: 'Commit assembly failed' });
  }
});

// Resumable HTTP Range Streaming Download with ETag & SHA-256 integrity headers (CDN compatible)
assetsRouter.get('/stream/:packId', async (req, res) => {
  const packId = String(req.params.packId || '');
  if (!VALID_PACK_ID.test(packId)) {
    res.status(400).json({ error: 'Invalid packId' });
    return;
  }
  const binPath = packFilePath(packId);
  const metaPath = packMetaPath(packId);
  if (!fs.existsSync(binPath) || !fs.existsSync(metaPath)) {
    res.status(404).json({ error: 'Asset pack not found' });
    return;
  }

  try {
    const meta = JSON.parse(await fsp.readFile(metaPath, 'utf8')) as LocalPackMetadata;
    const stat = await fsp.stat(binPath);
    const total = stat.size;
    const rangeHeader = req.headers.range;

    res.setHeader('Accept-Ranges', 'bytes');
    res.setHeader('ETag', `"${meta.sha256}"`);
    res.setHeader('X-Pack-SHA256', meta.sha256);
    res.setHeader('X-Pack-Version', meta.version);
    res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
    res.setHeader('Content-Disposition', `attachment; filename="${meta.fileName}"`);

    if (rangeHeader) {
      const m = /^bytes=(\d*)-(\d*)$/.exec(rangeHeader);
      if (!m) {
        res.status(416).setHeader('Content-Range', `bytes */${total}`).end();
        return;
      }
      const start = m[1] ? parseInt(m[1], 10) : 0;
      const end = m[2] ? Math.min(total - 1, parseInt(m[2], 10)) : total - 1;
      if (start >= total || start > end) {
        res.status(416).setHeader('Content-Range', `bytes */${total}`).end();
        return;
      }
      res.status(206);
      res.setHeader('Content-Range', `bytes ${start}-${end}/${total}`);
      res.setHeader('Content-Length', String(end - start + 1));
      res.setHeader('Content-Type', 'application/octet-stream');
      fs.createReadStream(binPath, { start, end }).pipe(res);
      return;
    }

    res.status(200);
    res.setHeader('Content-Length', String(total));
    res.setHeader('Content-Type', 'application/octet-stream');
    fs.createReadStream(binPath).pipe(res);
  } catch (err) {
    logServerError('GET /api/assets/stream', err);
    res.status(500).json({ error: 'Stream failed' });
  }
});
