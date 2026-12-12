import { initializeApp } from 'firebase-admin/app';
import { FieldValue, getFirestore } from 'firebase-admin/firestore';
import { getMessaging } from 'firebase-admin/messaging';
import { HttpsError, onCall } from 'firebase-functions/v2/https';

initializeApp();

const DATABASE_ID = 'ai-studio-android-kokborue-d96bd207-9324-40ed-942c-942ca7ba18eb';
const OWNER_ADMIN_EMAIL = 'nursultanbaibolotov335@gmail.com';
const db = getFirestore(DATABASE_ID);

async function assertAdminRole(uid: string, token: Record<string, unknown> | undefined, minRole: 'moderator' | 'admin' | 'owner') {
  const email = String(token?.email || '').toLowerCase();
  const verified = token?.email_verified === true;
  if (verified && email === OWNER_ADMIN_EMAIL) return 'owner';

  const snap = await db.collection('admins').doc(uid).get();
  if (!snap.exists) {
    throw new HttpsError('permission-denied', 'Admin RBAC required');
  }
  const role = String(snap.get('role') || 'moderator');
  const rank: Record<string, number> = { moderator: 1, admin: 2, owner: 3 };
  if ((rank[role] || 0) < (rank[minRole] || 99)) {
    throw new HttpsError('permission-denied', `Requires ${minRole} role`);
  }
  return role;
}

export const ensureUserProfile = onCall(async (request) => {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Google Sign-In required');
  const uid = request.auth.uid;
  const rawNick = String(request.data?.nickname || request.auth.token.name || 'Чабандес').trim().slice(0, 24);
  const nickname = rawNick.length >= 2 ? rawNick : 'Чабандес';
  const avatarUrl = String(request.data?.avatarUrl || request.auth.token.picture || '').slice(0, 500);

  const userRef = db.collection('users').doc(uid);
  const pubRef = db.collection('players_public').doc(uid);

  await db.runTransaction(async (tx) => {
    const snap = await tx.get(userRef);
    const resolvedNick = snap.exists ? String(snap.get('nickname') || nickname) : nickname;
    const resolvedRating = snap.exists ? Number(snap.get('rating') || 1000) : 1000;
    const resolvedWins = snap.exists ? Number(snap.get('matchesWon') || 0) : 0;
    const resolvedGoals = snap.exists ? Number(snap.get('goalsScored') || 0) : 0;

    if (!snap.exists) {
      tx.set(userRef, {
        userId: uid,
        nickname,
        avatarUrl,
        rankTier: 'Чабандес',
        rating: 1000,
        coins: 1800,
        tulpars: 25,
        matchesPlayed: 0,
        matchesWon: 0,
        goalsScored: 0,
        tackles: 0,
        selectedHorseId: 'argymak_bay',
        selectedSkinId: 'realistic_bay',
        selectedKitId: 'kyrgyz_red',
        enemyKitId: 'blue_team',
        headgear: 'helmet_braid',
        riderNumber: 7,
        riderTag: 'ALA-TOO',
        blocked: false,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp()
      });
    } else {
      tx.update(userRef, {
        updatedAt: FieldValue.serverTimestamp()
      });
    }

    tx.set(
      pubRef,
      {
        userId: uid,
        nickname: resolvedNick,
        nicknameLower: resolvedNick.toLowerCase(),
        avatarUrl,
        rankTier: snap.exists ? String(snap.get('rankTier') || 'Чабандес') : 'Чабандес',
        rating: resolvedRating,
        matchesWon: resolvedWins,
        goalsScored: resolvedGoals,
        searchable: true,
        online: true,
        updatedAt: FieldValue.serverTimestamp()
      },
      { merge: true }
    );
  });

  return { ok: true, uid };
});

export const purchaseShopItem = onCall(async (request) => {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Sign-in required');
  const uid = request.auth.uid;
  const itemId = String(request.data?.itemId || '').trim();
  const currency = request.data?.currency === 'tulpars' ? 'tulpars' : 'coins';
  if (!itemId || !/^[a-zA-Z0-9_\-]+$/.test(itemId)) {
    throw new HttpsError('invalid-argument', 'Valid itemId required');
  }

  const userRef = db.collection('users').doc(uid);
  const catRef = db.collection('catalog_items').doc(itemId);
  const invRef = userRef.collection('inventory').doc(itemId);

  const result = await db.runTransaction(async (tx) => {
    const [uSnap, cSnap, iSnap] = await Promise.all([tx.get(userRef), tx.get(catRef), tx.get(invRef)]);
    if (!uSnap.exists) throw new HttpsError('failed-precondition', 'Profile missing');
    if (uSnap.get('blocked') === true) throw new HttpsError('permission-denied', 'Account suspended');
    if (!cSnap.exists || cSnap.get('active') === false) throw new HttpsError('not-found', 'Catalog item unavailable');
    if (iSnap.exists) return { alreadyOwned: true };

    const price = Number(currency === 'tulpars' ? cSnap.get('tulparPrice') : cSnap.get('coinPrice')) || 0;
    if (price <= 0) throw new HttpsError('failed-precondition', 'Selected currency unavailable for this item');

    const limitedRemaining = cSnap.get('limitedRemainingStock');
    if (typeof limitedRemaining === 'number' && limitedRemaining <= 0) {
      throw new HttpsError('resource-exhausted', 'Limited Edition out of stock');
    }

    const balance = Number(uSnap.get(currency) || 0);
    if (balance < price) throw new HttpsError('failed-precondition', 'Insufficient funds');

    tx.update(userRef, {
      [currency]: balance - price,
      updatedAt: FieldValue.serverTimestamp()
    });
    if (typeof limitedRemaining === 'number') {
      tx.update(catRef, {
        limitedRemainingStock: limitedRemaining - 1,
        updatedAt: FieldValue.serverTimestamp()
      });
    }
    tx.set(invRef, {
      userId: uid,
      itemId,
      itemType: String(cSnap.get('category') || 'kit'),
      source: 'shop_purchase',
      acquiredAt: FieldValue.serverTimestamp()
    });
    tx.set(userRef.collection('transactions').doc(), {
      userId: uid,
      txType: 'shop_purchase',
      currency,
      amount: -price,
      itemId,
      status: 'completed',
      createdAt: FieldValue.serverTimestamp()
    });

    return { alreadyOwned: false, newBalance: balance - price };
  });

  return { ok: true, itemId, currency, ...result };
});

export const sendMatchInvite = onCall(async (request) => {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Sign-in required');
  const fromUid = request.auth.uid;
  const targetUid = String(request.data?.targetUid || '').trim();
  const roomId = String(request.data?.roomId || '').trim();
  const roomCode = String(request.data?.roomCode || '').trim();
  const mode = String(request.data?.mode || 'friends').slice(0, 24);
  if (!targetUid || !roomId || targetUid === fromUid) {
    throw new HttpsError('invalid-argument', 'Valid targetUid and roomId required');
  }

  const senderSnap = await db.collection('users').doc(fromUid).get();
  const fromNickname = String(senderSnap.get('nickname') || request.auth.token.name || 'Чабандес').slice(0, 32);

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

  let pushSent = false;
  try {
    const privSnap = await db.collection('users').doc(targetUid).collection('private').doc('info').get();
    const fcmToken = privSnap.get('fcmToken');
    if (typeof fcmToken === 'string' && fcmToken.length > 10) {
      await getMessaging().send({
        token: fcmToken,
        notification: {
          title: 'Приглашение в Көк-Бөрү',
          body: `${fromNickname} приглашает в матч (${roomCode || roomId})`
        },
        data: { roomId, roomCode, type: 'match_invite' }
      });
      pushSent = true;
    }
  } catch {
    // Non-fatal if user disabled FCM or Blaze notifications are not configured yet
  }

  return { ok: true, inviteId: invRef.id, pushSent };
});

export const setAdminRole = onCall(async (request) => {
  if (!request.auth) throw new HttpsError('unauthenticated', 'Sign-in required');
  await assertAdminRole(request.auth.uid, request.auth.token, 'owner');

  const targetUid = String(request.data?.targetUid || '').trim();
  const role = ['owner', 'admin', 'moderator'].includes(request.data?.role) ? String(request.data.role) : 'moderator';
  const email = String(request.data?.email || '').slice(0, 120);
  if (!targetUid || !/^[a-zA-Z0-9_\-]+$/.test(targetUid)) {
    throw new HttpsError('invalid-argument', 'Valid targetUid required');
  }

  await db.collection('admins').doc(targetUid).set({
    uid: targetUid,
    email,
    role,
    grantedBy: request.auth.uid,
    grantedAt: FieldValue.serverTimestamp()
  });
  await db.collection('admin_audit_logs').doc().set({
    actorUid: request.auth.uid,
    actorEmail: String(request.auth.token.email || ''),
    action: 'SET_ADMIN_ROLE',
    targetId: targetUid,
    details: { role, email },
    createdAt: FieldValue.serverTimestamp()
  });

  return { ok: true, targetUid, role };
});
