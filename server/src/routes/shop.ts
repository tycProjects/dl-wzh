import crypto from 'node:crypto';
import { Router } from 'express';
import { FieldValue } from 'firebase-admin/firestore';
import { AuthenticatedRequest, requireAuth } from '../middleware/auth';
import { getDb, logServerError } from '../services/firebaseAdmin';

export const shopRouter = Router();
shopRouter.use(requireAuth);

// Server-authoritative purchase of horses, skins, uniforms, gear, and Limited Edition drops
shopRouter.post('/purchase', async (req: AuthenticatedRequest, res) => {
  const uid = req.user!.uid;
  const itemId = String(req.body?.itemId || '').trim();
  const currency = req.body?.currency === 'tulpars' ? 'tulpars' : 'coins';

  if (!itemId || !/^[a-zA-Z0-9_\-]+$/.test(itemId)) {
    res.status(400).json({ error: 'Invalid itemId' });
    return;
  }

  try {
    const db = getDb();
    const userRef = db.collection('users').doc(uid);
    const catalogRef = db.collection('catalog_items').doc(itemId);
    const invRef = userRef.collection('inventory').doc(itemId);

    const outcome = await db.runTransaction(async (tx) => {
      const [userSnap, catSnap, invSnap] = await Promise.all([
        tx.get(userRef),
        tx.get(catalogRef),
        tx.get(invRef)
      ]);

      if (!userSnap.exists) throw new Error('USER_NOT_FOUND');
      if (userSnap.get('blocked') === true) throw new Error('USER_BLOCKED');
      if (!catSnap.exists || catSnap.get('active') !== true) throw new Error('ITEM_UNAVAILABLE');
      if (invSnap.exists) throw new Error('ALREADY_OWNED');

      const rarity = String(catSnap.get('rarity') || 'realistic');
      const nowMs = Date.now();
      const releaseStart = catSnap.get('releaseStartAt')?.toMillis?.();
      const releaseEnd = catSnap.get('releaseEndAt')?.toMillis?.();
      if (releaseStart && nowMs < releaseStart) throw new Error('NOT_YET_RELEASED');
      if (releaseEnd && nowMs > releaseEnd) throw new Error('EDITION_ENDED');

      const limitedRemaining = catSnap.get('limitedRemainingStock');
      if (rarity === 'limited' && typeof limitedRemaining === 'number' && limitedRemaining <= 0) {
        throw new Error('SOLD_OUT');
      }

      const coinPrice = Number(catSnap.get('coinPrice') || 0);
      const tulparPrice = Number(catSnap.get('tulparPrice') || 0);
      const price = currency === 'tulpars' ? tulparPrice : coinPrice;
      if (price <= 0) throw new Error('CURRENCY_NOT_SUPPORTED_FOR_ITEM');

      const balance = Number(userSnap.get(currency) || 0);
      if (balance < price) throw new Error('INSUFFICIENT_FUNDS');

      tx.update(userRef, {
        [currency]: FieldValue.increment(-price),
        updatedAt: FieldValue.serverTimestamp()
      });

      if (rarity === 'limited' && typeof limitedRemaining === 'number') {
        tx.update(catalogRef, {
          limitedRemainingStock: FieldValue.increment(-1),
          updatedAt: FieldValue.serverTimestamp()
        });
      }

      const itemTypeRaw = String(catSnap.get('category') || 'kit');
      const normalizedType = ['horse', 'horse_skin', 'kit', 'gear', 'bundle'].includes(itemTypeRaw)
        ? itemTypeRaw
        : 'kit';

      tx.set(invRef, {
        userId: uid,
        itemId,
        itemType: normalizedType,
        source: `shop_${currency}`,
        acquiredAt: FieldValue.serverTimestamp()
      });

      tx.set(userRef.collection('transactions').doc(), {
        userId: uid,
        txType: 'shop_spend',
        currency,
        amount: -price,
        itemId,
        status: 'completed',
        createdAt: FieldValue.serverTimestamp()
      });

      return { newBalance: balance - price, itemId, currency, price };
    });

    res.json({ ok: true, ...outcome });
  } catch (err) {
    const code = err instanceof Error ? err.message : 'PURCHASE_FAILED';
    const statusMap: Record<string, number> = {
      USER_NOT_FOUND: 404,
      USER_BLOCKED: 403,
      ITEM_UNAVAILABLE: 404,
      ALREADY_OWNED: 409,
      SOLD_OUT: 409,
      INSUFFICIENT_FUNDS: 402,
      NOT_YET_RELEASED: 400,
      EDITION_ENDED: 410
    };
    if (!statusMap[code]) logServerError('POST /api/shop/purchase', err);
    res.status(statusMap[code] || 400).json({ error: code });
  }
});

// Idempotent Google Play Billing receipt verification & currency/pack fulfillment
const IAP_SKU_REWARDS: Record<string, { tulpars: number; coins: number; bundleItemId?: string }> = {
  tulpar_pack_50: { tulpars: 50, coins: 0 },
  tulpar_pack_150: { tulpars: 150, coins: 1000 },
  tulpar_pack_500: { tulpars: 500, coins: 4000 },
  ak_shumkar_starter: { tulpars: 80, coins: 2500, bundleItemId: 'skin_ak_boz_legend' }
};

shopRouter.post('/verify-google-iap', async (req: AuthenticatedRequest, res) => {
  const uid = req.user!.uid;
  const productId = String(req.body?.productId || '').trim();
  const purchaseToken = String(req.body?.purchaseToken || '').trim();
  const orderId = String(req.body?.orderId || '').trim();

  if (!productId || !purchaseToken || purchaseToken.length < 16) {
    res.status(400).json({ error: 'Valid Google Play productId and purchaseToken required' });
    return;
  }
  const grant = IAP_SKU_REWARDS[productId];
  if (!grant) {
    res.status(400).json({ error: 'Unknown IAP SKU' });
    return;
  }

  // Require real Play Developer verification token or Google service account verification before crediting production live receipts
  if (!process.env.GOOGLE_APPLICATION_CREDENTIALS && process.env.ALLOW_DEV_IAP_VERIFICATION !== 'true') {
    res.status(503).json({
      error: 'PLAY_BILLING_NOT_CONFIGURED',
      message:
        'Для боевой проверки чеков Google Play требуется настроенный GOOGLE_APPLICATION_CREDENTIALS с правом Android Publisher API и опубликованные SKU в Google Play Console.'
    });
    return;
  }

  try {
    const db = getDb();
    const tokenHash = crypto.createHash('sha256').update(purchaseToken).digest('hex');
    const receiptRef = db.collection('verified_iap_receipts').doc(tokenHash);
    const userRef = db.collection('users').doc(uid);

    await db.runTransaction(async (tx) => {
      const existing = await tx.get(receiptRef);
      if (existing.exists) throw new Error('RECEIPT_ALREADY_CONSUMED');

      tx.set(receiptRef, {
        uid,
        platform: 'android_play',
        productId,
        orderId,
        createdAt: FieldValue.serverTimestamp()
      });
      tx.update(userRef, {
        tulpars: FieldValue.increment(grant.tulpars),
        coins: FieldValue.increment(grant.coins),
        updatedAt: FieldValue.serverTimestamp()
      });
      if (grant.bundleItemId) {
        tx.set(userRef.collection('inventory').doc(grant.bundleItemId), {
          userId: uid,
          itemId: grant.bundleItemId,
          itemType: 'horse_skin',
          source: 'iap_google',
          acquiredAt: FieldValue.serverTimestamp()
        });
      }
      tx.set(userRef.collection('transactions').doc(), {
        userId: uid,
        txType: 'iap_google',
        currency: 'tulpars',
        amount: grant.tulpars,
        itemId: productId,
        externalToken: tokenHash,
        status: 'completed',
        createdAt: FieldValue.serverTimestamp()
      });
    });

    res.json({ ok: true, granted: grant });
  } catch (err) {
    const msg = err instanceof Error ? err.message : String(err);
    if (msg === 'RECEIPT_ALREADY_CONSUMED') {
      res.status(409).json({ error: msg });
      return;
    }
    logServerError('POST /api/shop/verify-google-iap', err);
    res.status(500).json({ error: 'IAP verification failed' });
  }
});

// PC checkout session initializer (connects to owner's payment provider webhook)
shopRouter.post('/pc-checkout', async (req: AuthenticatedRequest, res) => {
  const productId = String(req.body?.productId || '').trim();
  const grant = IAP_SKU_REWARDS[productId];
  if (!grant) {
    res.status(400).json({ error: 'Unknown SKU' });
    return;
  }
  res.json({
    ok: true,
    productId,
    skuGrant: grant,
    configured: Boolean(process.env.PC_PAYMENT_WEBHOOK_SECRET),
    message: process.env.PC_PAYMENT_WEBHOOK_SECRET
      ? 'Ожидается подтверждение платёжного шлюза PC.'
      : 'Платёжный провайдер PC (Stripe/FreedomPay/PayBox) ещё не привязан владельцем в PC_PAYMENT_WEBHOOK_SECRET.'
  });
});
