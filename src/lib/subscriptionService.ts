import type { User } from 'firebase/auth';
import {
  Timestamp,
  collection,
  deleteDoc,
  doc,
  getDoc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import {
  ADMIN_EMAIL,
  TRIAL_DURATION_DAYS,
  type EntitlementStatus,
  type PromoCodeInfo,
  type SubscriptionInfo,
  type SubscriptionSource,
  type SubscriptionTier,
} from '../types/monii';
import { OperationType, db, handleFirestoreError, sanitizeId } from './firebase';

const GUEST_TRIAL_KEY = 'tally-guest-trial-started-v1';
const DAY_MS = 24 * 60 * 60 * 1000;
const PROMO_CODE_RE = /^[A-Z0-9_-]{4,32}$/;

function tsToMs(val: unknown): number {
  if (val instanceof Timestamp) return val.toMillis();
  if (typeof val === 'number' && Number.isFinite(val)) return val;
  return 0;
}

export function normalizePromoCode(raw: string): string {
  return raw.trim().toUpperCase().replace(/[^A-Z0-9_-]/g, '');
}

export function isValidPromoCodeFormat(code: string): boolean {
  return PROMO_CODE_RE.test(code);
}

export function getGuestTrialSubscription(): SubscriptionInfo {
  let startedAt = Date.now();
  try {
    const saved = Number(localStorage.getItem(GUEST_TRIAL_KEY));
    if (Number.isFinite(saved) && saved > 0) {
      startedAt = saved;
    } else {
      localStorage.setItem(GUEST_TRIAL_KEY, String(startedAt));
    }
  } catch {
    // ignore storage errors
  }
  return {
    uid: 'guest',
    tier: 'FREE',
    vipUntilMs: startedAt,
    trialEndsAtMs: startedAt + TRIAL_DURATION_DAYS * DAY_MS,
    source: 'TRIAL',
  };
}

export function evaluateEntitlement(
  sub: SubscriptionInfo | null,
  nowMs: number = Date.now()
): { status: EntitlementStatus; hasAccess: boolean; daysLeft: number; hoursLeft: number; expiresAtMs: number } {
  if (!sub) {
    return { status: 'EXPIRED', hasAccess: false, daysLeft: 0, hoursLeft: 0, expiresAtMs: 0 };
  }
  if (sub.tier === 'VIP_YEARLY' && sub.vipUntilMs > nowMs) {
    const diff = sub.vipUntilMs - nowMs;
    return {
      status: 'VIP',
      hasAccess: true,
      daysLeft: Math.max(1, Math.ceil(diff / DAY_MS)),
      hoursLeft: Math.max(1, Math.ceil(diff / (60 * 60 * 1000))),
      expiresAtMs: sub.vipUntilMs,
    };
  }
  if (sub.trialEndsAtMs > nowMs) {
    const diff = sub.trialEndsAtMs - nowMs;
    return {
      status: 'TRIAL',
      hasAccess: true,
      daysLeft: Math.max(1, Math.ceil(diff / DAY_MS)),
      hoursLeft: Math.max(1, Math.ceil(diff / (60 * 60 * 1000))),
      expiresAtMs: sub.trialEndsAtMs,
    };
  }
  return { status: 'EXPIRED', hasAccess: false, daysLeft: 0, hoursLeft: 0, expiresAtMs: 0 };
}

export async function checkIsAdmin(user: User | null): Promise<boolean> {
  if (!user || !user.emailVerified) return false;
  if (user.email && user.email.toLowerCase() === ADMIN_EMAIL) return true;
  try {
    const safeUid = sanitizeId(user.uid);
    const snap = await getDoc(doc(db, 'admins', safeUid));
    return snap.exists();
  } catch {
    return false;
  }
}

export async function ensureSubscription(user: User): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(user.uid);
  const path = `subscriptions/${safeUid}`;
  const ref = doc(db, 'subscriptions', safeUid);

  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const data = snap.data();
      return {
        uid: safeUid,
        tier: (data.tier === 'VIP_YEARLY' ? 'VIP_YEARLY' : 'FREE') as SubscriptionTier,
        vipUntilMs: tsToMs(data.vipUntil),
        trialEndsAtMs: tsToMs(data.trialEndsAt),
        source: (data.source === 'PROMO' || data.source === 'ADMIN' ? data.source : 'TRIAL') as SubscriptionSource,
        lastPromoCode: typeof data.lastPromoCode === 'string' ? data.lastPromoCode : undefined,
      };
    }

    const nowMs = Date.now();
    const trialEndsAtMs = nowMs + TRIAL_DURATION_DAYS * DAY_MS;
    if (user.emailVerified) {
      await setDoc(ref, {
        uid: safeUid,
        tier: 'FREE',
        vipUntil: serverTimestamp(),
        trialEndsAt: Timestamp.fromMillis(trialEndsAtMs),
        source: 'TRIAL',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }

    return {
      uid: safeUid,
      tier: 'FREE',
      vipUntilMs: nowMs,
      trialEndsAtMs,
      source: 'TRIAL',
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function redeemPromoCode(
  user: User,
  rawCode: string
): Promise<{ subscription: SubscriptionInfo; message: string }> {
  if (!user.emailVerified) {
    throw new Error('Vui lòng xác minh email trước khi kích hoạt mã khuyến mại.');
  }
  const code = normalizePromoCode(rawCode);
  if (!isValidPromoCodeFormat(code)) {
    throw new Error('Mã khuyến mại gồm 4–32 ký tự in hoa, số, gạch ngang (-) hoặc gạch dưới (_).');
  }

  const safeUid = sanitizeId(user.uid);
  const subRef = doc(db, 'subscriptions', safeUid);
  const promoRef = doc(db, 'promoCodes', code);
  const redemptionRef = doc(db, 'promoCodes', code, 'redemptions', safeUid);

  const [promoSnap, redemptionSnap, subSnap] = await Promise.all([
    getDoc(promoRef),
    getDoc(redemptionRef),
    getDoc(subRef),
  ]);

  if (!promoSnap.exists()) {
    throw new Error('Không tìm thấy mã khuyến mại này.');
  }
  if (redemptionSnap.exists()) {
    throw new Error('Tài khoản của bạn đã sử dụng mã này rồi.');
  }

  const promoData = promoSnap.data();
  const active = Boolean(promoData.active);
  const usedCount = Number(promoData.usedCount) || 0;
  const maxUses = Number(promoData.maxUses) || 0;
  const durationDays = Math.max(1, Math.min(3650, Number(promoData.durationDays) || 365));
  const expiresAtMs = tsToMs(promoData.expiresAt);
  const planTier = promoData.planTier === 'VIP_YEARLY' ? 'VIP_YEARLY' : 'VIP_YEARLY';
  const nowMs = Date.now();

  if (!active) {
    throw new Error('Mã khuyến mại này đã tạm khóa.');
  }
  if (expiresAtMs <= nowMs) {
    throw new Error('Mã khuyến mại này đã hết hạn.');
  }
  if (usedCount >= maxUses) {
    throw new Error('Mã khuyến mại này đã hết lượt sử dụng.');
  }

  let existingVipUntilMs = nowMs;
  let existingTrialEndsAtMs = nowMs + TRIAL_DURATION_DAYS * DAY_MS;

  if (!subSnap.exists()) {
    await ensureSubscription(user);
    const freshSub = await getDoc(subRef);
    if (freshSub.exists()) {
      existingVipUntilMs = tsToMs(freshSub.data().vipUntil);
      existingTrialEndsAtMs = tsToMs(freshSub.data().trialEndsAt);
    }
  } else {
    existingVipUntilMs = tsToMs(subSnap.data().vipUntil);
    existingTrialEndsAtMs = tsToMs(subSnap.data().trialEndsAt);
  }

  const baseMs = Math.max(existingVipUntilMs, nowMs);
  const newVipUntilMs = baseMs + durationDays * DAY_MS;

  try {
    const batch = writeBatch(db);
    batch.update(subRef, {
      tier: planTier,
      vipUntil: Timestamp.fromMillis(newVipUntilMs),
      lastPromoCode: code,
      source: 'PROMO',
      updatedAt: serverTimestamp(),
    });
    batch.update(promoRef, {
      usedCount: usedCount + 1,
      updatedAt: serverTimestamp(),
    });
    batch.set(redemptionRef, {
      uid: safeUid,
      code,
      redeemedAt: serverTimestamp(),
    });
    await batch.commit();

    return {
      subscription: {
        uid: safeUid,
        tier: planTier,
        vipUntilMs: newVipUntilMs,
        trialEndsAtMs: existingTrialEndsAtMs,
        source: 'PROMO',
        lastPromoCode: code,
      },
      message: `Đã kích hoạt VIP ${durationDays} ngày từ mã ${code}!`,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `promoCodes/${code}`);
  }
}

export async function listAdminPromoCodes(adminUid: string): Promise<PromoCodeInfo[]> {
  const safeUid = sanitizeId(adminUid);
  const path = 'promoCodes';
  try {
    const q = query(
      collection(db, 'promoCodes'),
      where('createdBy', '==', safeUid),
      limit(50)
    );
    const snap = await getDocs(q);
    const rows: PromoCodeInfo[] = [];
    snap.forEach((docSnap) => {
      const data = docSnap.data();
      rows.push({
        code: String(data.code || docSnap.id),
        planTier: 'VIP_YEARLY',
        durationDays: Number(data.durationDays) || 365,
        maxUses: Number(data.maxUses) || 1,
        usedCount: Number(data.usedCount) || 0,
        active: Boolean(data.active),
        expiresAtMs: tsToMs(data.expiresAt),
        note: typeof data.note === 'string' ? data.note : undefined,
        createdBy: String(data.createdBy || ''),
      });
    });
    return rows.sort((a, b) => b.expiresAtMs - a.expiresAtMs);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function createAdminPromoCode(
  adminUid: string,
  input: {
    code: string;
    durationDays: number;
    maxUses: number;
    validDays: number;
    note?: string;
  }
): Promise<PromoCodeInfo> {
  const code = normalizePromoCode(input.code);
  if (!isValidPromoCodeFormat(code)) {
    throw new Error('Mã phải dài 4–32 ký tự (A–Z, 0–9, -, _).');
  }
  const durationDays = Math.max(1, Math.min(3650, Math.round(input.durationDays)));
  const maxUses = Math.max(1, Math.min(10000, Math.round(input.maxUses)));
  const validDays = Math.max(1, Math.min(365, Math.round(input.validDays)));
  const expiresAtMs = Date.now() + validDays * DAY_MS;
  const safeUid = sanitizeId(adminUid);
  const cleanNote = input.note?.trim().slice(0, 120);

  const ref = doc(db, 'promoCodes', code);
  const existing = await getDoc(ref);
  if (existing.exists()) {
    throw new Error(`Mã ${code} đã tồn tại. Hãy chọn mã khác.`);
  }

  const payload: Record<string, unknown> = {
    code,
    planTier: 'VIP_YEARLY',
    durationDays,
    maxUses,
    usedCount: 0,
    active: true,
    expiresAt: Timestamp.fromMillis(expiresAtMs),
    createdBy: safeUid,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  if (cleanNote) {
    payload.note = cleanNote;
  }

  try {
    await setDoc(ref, payload);
    return {
      code,
      planTier: 'VIP_YEARLY',
      durationDays,
      maxUses,
      usedCount: 0,
      active: true,
      expiresAtMs,
      note: cleanNote,
      createdBy: safeUid,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `promoCodes/${code}`);
  }
}

export async function toggleAdminPromoActive(code: string, active: boolean): Promise<void> {
  const normalized = normalizePromoCode(code);
  try {
    await updateDoc(doc(db, 'promoCodes', normalized), {
      active: Boolean(active),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `promoCodes/${normalized}`);
  }
}

export async function deleteAdminPromoCode(code: string): Promise<void> {
  const normalized = normalizePromoCode(code);
  try {
    await deleteDoc(doc(db, 'promoCodes', normalized));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, `promoCodes/${normalized}`);
  }
}
