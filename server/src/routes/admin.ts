import os from 'node:os';
import { Router } from 'express';
import { FieldValue } from 'firebase-admin/firestore';
import { matchMaker } from '@colyseus/core';
import { AuthenticatedRequest, requireAdmin, requireAuth } from '../middleware/auth';
import { getDb, recentServerErrors, writeAdminAuditLog, logServerError } from '../services/firebaseAdmin';

export const adminRouter = Router();
adminRouter.use(requireAuth);

adminRouter.get('/me', (req: AuthenticatedRequest, res) => {
  res.json({
    uid: req.user!.uid,
    email: req.user!.email,
    role: req.user!.adminRole
  });
});

adminRouter.get('/overview', requireAdmin('moderator'), async (_req, res) => {
  try {
    const rooms = await matchMaker.query({}).catch(() => []);
    const activePlayers = rooms.reduce((acc, r) => acc + (r.clients || 0), 0);
    const mem = process.memoryUsage();
    const uptimeSec = Math.round(process.uptime());

    let recentMatches: unknown[] = [];
    let catalogCount = 0;
    try {
      const db = getDb();
      const [mSnap, cSnap] = await Promise.all([
        db.collection('match_history').orderBy('finishedAt', 'desc').limit(15).get(),
        db.collection('catalog_items').get()
      ]);
      recentMatches = mSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
      catalogCount = cSnap.size;
    } catch {
      // Safe if running offline without service-account credentials
    }

    res.json({
      status: 'online',
      uptimeSec,
      activeRooms: rooms.length,
      activePlayers,
      rooms: rooms.map((r) => ({ roomId: r.roomId, clients: r.clients, maxClients: r.maxClients, locked: r.locked })),
      system: {
        cpuLoadAvg1m: os.loadavg()[0],
        rssMb: Math.round(mem.rss / (1024 * 1024)),
        heapUsedMb: Math.round(mem.heapUsed / (1024 * 1024)),
        platform: process.platform,
        nodeVersion: process.version
      },
      catalogCount,
      recentMatches,
      recentErrors: recentServerErrors.slice(0, 20)
    });
  } catch (err) {
    logServerError('GET /api/admin/overview', err);
    res.status(500).json({ error: 'Overview failed' });
  }
});

// Create or update catalog items / Limited Edition drops / Seasonal collections
adminRouter.post('/catalog', requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  try {
    const itemId = String(req.body?.itemId || '').trim();
    if (!itemId || !/^[a-zA-Z0-9_\-]+$/.test(itemId)) {
      res.status(400).json({ error: 'Valid itemId required' });
      return;
    }
    const payload = {
      itemId,
      category: String(req.body?.category || 'kit').slice(0, 40),
      rarity: ['realistic', 'rare', 'premium', 'exclusive', 'seasonal', 'limited'].includes(req.body?.rarity)
        ? req.body.rarity
        : 'realistic',
      title: String(req.body?.title || itemId).slice(0, 80),
      description: String(req.body?.description || '').slice(0, 300),
      coinPrice: Math.max(0, Number(req.body?.coinPrice || 0)),
      tulparPrice: Math.max(0, Number(req.body?.tulparPrice || 0)),
      iapSku: String(req.body?.iapSku || '').slice(0, 80),
      active: req.body?.active !== false,
      ...(typeof req.body?.limitedTotalStock === 'number'
        ? { limitedTotalStock: Math.max(0, Math.floor(req.body.limitedTotalStock)) }
        : {}),
      ...(typeof req.body?.limitedRemainingStock === 'number'
        ? { limitedRemainingStock: Math.max(0, Math.floor(req.body.limitedRemainingStock)) }
        : {}),
      updatedAt: FieldValue.serverTimestamp()
    };
    await getDb().collection('catalog_items').doc(itemId).set(payload, { merge: true });
    await writeAdminAuditLog(req.user!, 'UPSERT_CATALOG_ITEM', itemId, payload);
    res.json({ ok: true, itemId });
  } catch (err) {
    logServerError('POST /api/admin/catalog', err);
    res.status(500).json({ error: 'Failed to save catalog item' });
  }
});

adminRouter.post('/users/:targetUid/adjust', requireAdmin('admin'), async (req: AuthenticatedRequest, res) => {
  try {
    const targetUid = String(req.params.targetUid || '').trim();
    const coinsDelta = Math.trunc(Number(req.body?.coinsDelta || 0));
    const tulparsDelta = Math.trunc(Number(req.body?.tulparsDelta || 0));
    const grantItemId = req.body?.grantItemId ? String(req.body.grantItemId).trim() : '';
    const blockFlag = typeof req.body?.blocked === 'boolean' ? req.body.blocked : null;

    const db = getDb();
    const userRef = db.collection('users').doc(targetUid);
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(userRef);
      if (!snap.exists) throw new Error('USER_NOT_FOUND');
      const updates: Record<string, unknown> = { updatedAt: FieldValue.serverTimestamp() };
      if (coinsDelta !== 0) updates.coins = FieldValue.increment(coinsDelta);
      if (tulparsDelta !== 0) updates.tulpars = FieldValue.increment(tulparsDelta);
      if (blockFlag !== null) updates.blocked = blockFlag;
      tx.update(userRef, updates);

      if (coinsDelta !== 0 || tulparsDelta !== 0) {
        tx.set(userRef.collection('transactions').doc(), {
          userId: targetUid,
          txType: 'admin_grant',
          currency: tulparsDelta !== 0 ? 'tulpars' : 'coins',
          amount: tulparsDelta !== 0 ? tulparsDelta : coinsDelta,
          itemId: 'admin_adjustment',
          status: 'completed',
          createdAt: FieldValue.serverTimestamp()
        });
      }
      if (grantItemId) {
        tx.set(userRef.collection('inventory').doc(grantItemId), {
          userId: targetUid,
          itemId: grantItemId,
          itemType: 'kit',
          source: 'admin_grant',
          acquiredAt: FieldValue.serverTimestamp()
        });
      }
    });

    await writeAdminAuditLog(req.user!, 'ADJUST_USER', targetUid, {
      coinsDelta,
      tulparsDelta,
      grantItemId,
      blocked: blockFlag
    });
    res.json({ ok: true });
  } catch (err) {
    logServerError('POST /api/admin/users/:targetUid/adjust', err);
    res.status(500).json({ error: err instanceof Error ? err.message : 'Adjustment failed' });
  }
});

adminRouter.post('/admins', requireAdmin('owner'), async (req: AuthenticatedRequest, res) => {
  try {
    const uid = String(req.body?.uid || '').trim();
    const role = ['owner', 'admin', 'moderator'].includes(req.body?.role) ? req.body.role : 'moderator';
    const email = String(req.body?.email || '').slice(0, 120);
    if (!uid || !/^[a-zA-Z0-9_\-]+$/.test(uid)) {
      res.status(400).json({ error: 'Valid uid required' });
      return;
    }
    await getDb().collection('admins').doc(uid).set({
      uid,
      role,
      email,
      grantedAt: FieldValue.serverTimestamp()
    });
    await writeAdminAuditLog(req.user!, 'SET_ADMIN_ROLE', uid, { role, email });
    res.json({ ok: true, uid, role });
  } catch (err) {
    logServerError('POST /api/admin/admins', err);
    res.status(500).json({ error: 'Failed to assign admin role' });
  }
});

adminRouter.get('/logs', requireAdmin('moderator'), async (_req, res) => {
  try {
    const snap = await getDb().collection('admin_audit_logs').orderBy('createdAt', 'desc').limit(50).get();
    res.json({ logs: snap.docs.map((d) => ({ id: d.id, ...d.data() })) });
  } catch (err) {
    logServerError('GET /api/admin/logs', err);
    res.status(500).json({ error: 'Failed to load logs' });
  }
});
