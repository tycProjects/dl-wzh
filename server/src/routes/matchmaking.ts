import { Router } from 'express';
import { FieldValue } from 'firebase-admin/firestore';
import { matchMaker } from '@colyseus/core';
import { AuthenticatedRequest, requireAuth } from '../middleware/auth';
import { getDb, sendPushNotification, logServerError } from '../services/firebaseAdmin';

export const matchmakingRouter = Router();
matchmakingRouter.use(requireAuth);

function generateRoomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

matchmakingRouter.post('/rooms', async (req: AuthenticatedRequest, res) => {
  try {
    const uid = req.user!.uid;
    const mode = ['quick', 'friends', 'private', 'team', 'ranked', 'tournament'].includes(req.body?.mode)
      ? req.body.mode
      : 'quick';
    const format = ['1v1', '3v3', '4v4'].includes(req.body?.format) ? req.body.format : '4v4';
    const stadiumId = String(req.body?.stadiumId || 'national').slice(0, 32);
    const weatherId = String(req.body?.weatherId || 'clear').slice(0, 24);
    const privateRoom = mode === 'private' || Boolean(req.body?.privateRoom);
    const maxPlayers = format === '1v1' ? 2 : format === '3v3' ? 6 : 8;
    const code = generateRoomCode();

    const db = getDb();
    const fsRoomRef = db.collection('match_rooms').doc();
    const reservation = await matchMaker.create('kokboru_match', {
      mode,
      format,
      stadiumId,
      weatherId,
      firestoreRoomId: fsRoomRef.id,
      fillBots: mode !== 'private' && mode !== 'friends' ? true : Boolean(req.body?.fillBots ?? true)
    });

    await fsRoomRef.set({
      hostUid: uid,
      code,
      mode,
      format,
      stadiumId,
      weatherId,
      privateRoom,
      status: 'waiting',
      maxPlayers,
      memberUids: [uid],
      colyseusRoomId: reservation.room.roomId,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });

    res.status(201).json({
      roomId: fsRoomRef.id,
      colyseusRoomId: reservation.room.roomId,
      code,
      mode,
      format,
      privateRoom
    });
  } catch (err) {
    logServerError('POST /api/matchmaking/rooms', err);
    res.status(500).json({ error: 'Failed to create match room' });
  }
});

matchmakingRouter.post('/quick', async (req: AuthenticatedRequest, res) => {
  try {
    const uid = req.user!.uid;
    const format = ['1v1', '3v3', '4v4'].includes(req.body?.format) ? req.body.format : '4v4';
    const stadiumId = String(req.body?.stadiumId || 'national').slice(0, 32);
    const weatherId = String(req.body?.weatherId || 'clear').slice(0, 24);

    const rooms = await matchMaker.query({ name: 'kokboru_match', locked: false, private: false });
    const match = rooms.find((r) => (r.clients || 0) < (r.maxClients || 8));
    if (match) {
      res.json({ colyseusRoomId: match.roomId, matchedExisting: true });
      return;
    }

    const fsRoomRef = getDb().collection('match_rooms').doc();
    const created = await matchMaker.create('kokboru_match', {
      mode: 'quick',
      format,
      stadiumId,
      weatherId,
      firestoreRoomId: fsRoomRef.id,
      fillBots: true
    });
    const code = generateRoomCode();
    await fsRoomRef.set({
      hostUid: uid,
      code,
      mode: 'quick',
      format,
      stadiumId,
      weatherId,
      privateRoom: false,
      status: 'waiting',
      maxPlayers: format === '1v1' ? 2 : format === '3v3' ? 6 : 8,
      memberUids: [uid],
      colyseusRoomId: created.room.roomId,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });
    res.json({ roomId: fsRoomRef.id, colyseusRoomId: created.room.roomId, code, matchedExisting: false });
  } catch (err) {
    logServerError('POST /api/matchmaking/quick', err);
    res.status(500).json({ error: 'Quick matchmaking failed' });
  }
});

matchmakingRouter.post('/join-code', async (req: AuthenticatedRequest, res) => {
  try {
    const code = String(req.body?.code || '').trim().toUpperCase();
    if (!code || code.length < 4) {
      res.status(400).json({ error: 'Valid room code required' });
      return;
    }
    const snap = await getDb()
      .collection('match_rooms')
      .where('code', '==', code)
      .where('status', 'in', ['waiting', 'active'])
      .limit(1)
      .get();
    if (snap.empty) {
      res.status(404).json({ error: 'Room not found or already closed' });
      return;
    }
    const doc = snap.docs[0];
    res.json({
      roomId: doc.id,
      colyseusRoomId: doc.get('colyseusRoomId') || null,
      mode: doc.get('mode'),
      format: doc.get('format'),
      stadiumId: doc.get('stadiumId')
    });
  } catch (err) {
    logServerError('POST /api/matchmaking/join-code', err);
    res.status(500).json({ error: 'Failed to join by code' });
  }
});

matchmakingRouter.post('/invite', async (req: AuthenticatedRequest, res) => {
  try {
    const fromUid = req.user!.uid;
    const targetUid = String(req.body?.targetUid || '').trim();
    const roomId = String(req.body?.roomId || '').trim();
    const roomCode = String(req.body?.roomCode || '').trim();
    const mode = String(req.body?.mode || 'friends').slice(0, 24);
    if (!targetUid || !roomId || targetUid === fromUid) {
      res.status(400).json({ error: 'Invalid targetUid or roomId' });
      return;
    }
    const db = getDb();
    const senderSnap = await db.collection('users').doc(fromUid).get();
    const fromNickname = String(senderSnap.get('nickname') || req.user!.name || 'Игрок').slice(0, 32);

    const invRef = db.collection('users').doc(targetUid).collection('invites').doc();
    await invRef.set({
      fromUid,
      fromNickname,
      toUid: targetUid,
      roomId,
      roomCode,
      mode,
      status: 'pending',
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp()
    });

    const pushSent = await sendPushNotification(
      targetUid,
      'Приглашение в матч Көк-Бөрү',
      `${fromNickname} приглашает вас в комнату ${roomCode || roomId}`,
      { roomId, roomCode, type: 'match_invite' }
    );

    res.status(201).json({ inviteId: invRef.id, pushSent });
  } catch (err) {
    logServerError('POST /api/matchmaking/invite', err);
    res.status(500).json({ error: 'Failed to send invite' });
  }
});
