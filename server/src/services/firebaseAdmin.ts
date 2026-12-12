import { initializeApp, getApps, applicationDefault, App } from 'firebase-admin/app';
import { getAuth, DecodedIdToken } from 'firebase-admin/auth';
import { getFirestore, Firestore, FieldValue } from 'firebase-admin/firestore';
import { getMessaging } from 'firebase-admin/messaging';
import { getStorage } from 'firebase-admin/storage';
import { SERVER_CONFIG } from '../config';

let firebaseApp: App | null = null;
let firestoreInstance: Firestore | null = null;

export type AdminRole = 'owner' | 'admin' | 'moderator';

export interface VerifiedUser {
  uid: string;
  email: string | null;
  emailVerified: boolean;
  name: string | null;
  adminRole: AdminRole | null;
}

export const recentServerErrors: Array<{ time: string; scope: string; message: string }> = [];

export function logServerError(scope: string, err: unknown): void {
  const message = err instanceof Error ? err.message : String(err);
  recentServerErrors.unshift({
    time: new Date().toISOString(),
    scope,
    message
  });
  if (recentServerErrors.length > 100) recentServerErrors.length = 100;
  console.error(`[${scope}]`, message);
}

export function getFirebaseApp(): App {
  if (firebaseApp) return firebaseApp;
  const existing = getApps();
  if (existing.length > 0) {
    firebaseApp = existing[0];
    return firebaseApp;
  }
  const hasCreds = Boolean(process.env.GOOGLE_APPLICATION_CREDENTIALS || process.env.FIRESTORE_EMULATOR_HOST);
  firebaseApp = initializeApp({
    projectId: SERVER_CONFIG.firebaseProjectId,
    storageBucket: SERVER_CONFIG.storageBucket,
    ...(hasCreds ? { credential: applicationDefault() } : {})
  });
  return firebaseApp;
}

export function getDb(): Firestore {
  if (firestoreInstance) return firestoreInstance;
  const app = getFirebaseApp();
  firestoreInstance = getFirestore(app, SERVER_CONFIG.firestoreDatabaseId);
  return firestoreInstance;
}

export async function resolveAdminRole(uid: string, email: string | null, emailVerified: boolean): Promise<AdminRole | null> {
  if (emailVerified && email && email.toLowerCase() === SERVER_CONFIG.ownerAdminEmail) {
    return 'owner';
  }
  try {
    const doc = await getDb().collection('admins').doc(uid).get();
    if (!doc.exists) return null;
    const role = doc.get('role');
    if (role === 'owner' || role === 'admin' || role === 'moderator') return role;
  } catch (err) {
    logServerError('resolveAdminRole', err);
  }
  return null;
}

export async function verifyBearerToken(idToken: string): Promise<VerifiedUser> {
  if (!idToken || idToken.length < 20) {
    throw new Error('Missing or malformed Firebase ID token');
  }

  const decoded: DecodedIdToken = await getAuth(getFirebaseApp()).verifyIdToken(idToken, true);
  const email = typeof decoded.email === 'string' ? decoded.email : null;
  const emailVerified = decoded.email_verified === true;
  const name = typeof decoded.name === 'string' ? decoded.name : null;
  const adminRole = await resolveAdminRole(decoded.uid, email, emailVerified);

  return {
    uid: decoded.uid,
    email,
    emailVerified,
    name,
    adminRole
  };
}

export async function writeAdminAuditLog(
  actor: VerifiedUser,
  action: string,
  target: string,
  details: Record<string, unknown>
): Promise<void> {
  try {
    await getDb().collection('admin_audit_logs').add({
      actorUid: actor.uid,
      actorEmail: actor.email || '',
      actorRole: actor.adminRole || 'moderator',
      action,
      target,
      details,
      createdAt: FieldValue.serverTimestamp()
    });
  } catch (err) {
    logServerError('writeAdminAuditLog', err);
  }
}

export async function sendPushNotification(targetUid: string, title: string, body: string, data?: Record<string, string>): Promise<boolean> {
  try {
    const priv = await getDb().collection('users').doc(targetUid).collection('private').doc('info').get();
    const fcmToken = priv.exists ? priv.get('fcmToken') : null;
    if (!fcmToken || typeof fcmToken !== 'string') return false;
    await getMessaging(getFirebaseApp()).send({
      token: fcmToken,
      notification: { title, body },
      data: data || {}
    });
    return true;
  } catch (err) {
    logServerError('sendPushNotification', err);
    return false;
  }
}

export function getStorageBucketSafe() {
  try {
    return getStorage(getFirebaseApp()).bucket(SERVER_CONFIG.storageBucket);
  } catch {
    return null;
  }
}
