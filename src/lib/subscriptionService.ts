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
  PUBLIC_APP_URL,
  TRIAL_DURATION_DAYS,
  VIP_LIFETIME_PRICE_VND,
  VIP_LIFETIME_SENTINEL_MS,
  VIP_MONTHLY_PRICE_VND,
  type AdminManagedUser,
  type BillingConfig,
  type EntitlementStatus,
  type PaymentOrderInfo,
  type PaymentOrderStatus,
  type PaymentPlanTier,
  type PromoCodeInfo,
  type SubscriptionInfo,
  type SubscriptionSource,
  type SubscriptionTier,
} from '../types/monii';
import { OperationType, db, handleFirestoreError, sanitizeId } from './firebase';
import { getWebDeviceId } from './deviceIdentity';

const GUEST_TRIAL_KEY = 'tally-guest-trial-started-v1';
const DAY_MS = 24 * 60 * 60 * 1000;
const PROMO_CODE_RE = /^[A-Z0-9_-]{4,32}$/;
const DEVICE_LOCK_DAYS = 3;
const DEVICE_LOCK_REASON_3D =
  'Tạm khóa 3 ngày do phát hiện 3 tài khoản đăng nhập trên cùng 1 thiết bị. Nếu tái phạm sẽ bị khóa vĩnh viễn.';
const DEVICE_LOCK_REASON_PERM =
  'Khóa vĩnh viễn do tái phạm đăng nhập nhiều tài khoản trên cùng 1 thiết bị.';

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

export function buildPromoQrPayload(code: string): string {
  const normalized = normalizePromoCode(code);
  return `${PUBLIC_APP_URL}/?redeem=${encodeURIComponent(normalized)}`;
}

export function extractPromoCodeFromQr(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed || trimmed.length > 512) return null;

  // 1. tally://promo/CODE
  const schemeMatch = trimmed.match(/^tally:\/\/promo\/([A-Za-z0-9_-]{4,32})(?:[/?#]|$)/i);
  if (schemeMatch?.[1]) {
    const code = normalizePromoCode(schemeMatch[1]);
    return isValidPromoCodeFormat(code) ? code : null;
  }

  // 2. URL with ?promo=CODE or ?code=CODE or /promo/CODE (never navigated to)
  if (/^https?:\/\//i.test(trimmed)) {
    try {
      const url = new URL(trimmed);
      const param =
        url.searchParams.get('promo') ||
        url.searchParams.get('code') ||
        url.searchParams.get('redeem');
      if (param) {
        const code = normalizePromoCode(param);
        if (isValidPromoCodeFormat(code)) return code;
      }
      const pathMatch = url.pathname.match(/\/promo\/([A-Za-z0-9_-]{4,32})(?:\/|$)/i);
      if (pathMatch?.[1]) {
        const code = normalizePromoCode(pathMatch[1]);
        if (isValidPromoCodeFormat(code)) return code;
      }
    } catch {
      return null;
    }
    return null;
  }

  // 3. Plain raw promo code (strict match so random text isn't accepted)
  if (/^[A-Za-z0-9_-]{4,32}$/.test(trimmed)) {
    const code = normalizePromoCode(trimmed);
    return isValidPromoCodeFormat(code) ? code : null;
  }

  return null;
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

export function isSubscriptionCurrentlyLocked(
  sub: SubscriptionInfo | null,
  nowMs: number = Date.now()
): boolean {
  if (!sub || !sub.isLocked) return false;
  if (sub.isPermanentLock) return true;
  if (sub.lockedUntilMs && sub.lockedUntilMs > 0) {
    return sub.lockedUntilMs > nowMs;
  }
  return true; // Manual admin lock without expiration
}

export function evaluateEntitlement(
  sub: SubscriptionInfo | null,
  nowMs: number = Date.now()
): {
  status: EntitlementStatus;
  hasAccess: boolean;
  isLifetime: boolean;
  daysLeft: number;
  hoursLeft: number;
  expiresAtMs: number;
} {
  if (!sub || isSubscriptionCurrentlyLocked(sub, nowMs)) {
    return { status: 'EXPIRED', hasAccess: false, isLifetime: false, daysLeft: 0, hoursLeft: 0, expiresAtMs: 0 };
  }
  if (sub.tier === 'VIP_LIFETIME') {
    return {
      status: 'VIP',
      hasAccess: true,
      isLifetime: true,
      daysLeft: 9999,
      hoursLeft: 9999,
      expiresAtMs: VIP_LIFETIME_SENTINEL_MS,
    };
  }
  if ((sub.tier === 'VIP_YEARLY' || sub.tier === 'VIP_MONTHLY') && sub.vipUntilMs > nowMs) {
    const diff = sub.vipUntilMs - nowMs;
    return {
      status: 'VIP',
      hasAccess: true,
      isLifetime: false,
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
      isLifetime: false,
      daysLeft: Math.max(1, Math.ceil(diff / DAY_MS)),
      hoursLeft: Math.max(1, Math.ceil(diff / (60 * 60 * 1000))),
      expiresAtMs: sub.trialEndsAtMs,
    };
  }
  return { status: 'EXPIRED', hasAccess: false, isLifetime: false, daysLeft: 0, hoursLeft: 0, expiresAtMs: 0 };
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

function parseSubscriptionDoc(safeUid: string, data: Record<string, unknown>): SubscriptionInfo {
  const rawTier = String(data.tier || 'FREE');
  const tier: SubscriptionTier =
    rawTier === 'VIP_LIFETIME' || rawTier === 'VIP_MONTHLY' || rawTier === 'VIP_YEARLY'
      ? rawTier
      : 'FREE';
  const rawSource = String(data.source || 'TRIAL');
  const source: SubscriptionSource =
    rawSource === 'PROMO' || rawSource === 'ADMIN' || rawSource === 'BANK_TRANSFER'
      ? rawSource
      : 'TRIAL';
  return {
    uid: safeUid,
    tier,
    vipUntilMs: tsToMs(data.vipUntil),
    trialEndsAtMs: tsToMs(data.trialEndsAt),
    source,
    lastPromoCode: typeof data.lastPromoCode === 'string' ? data.lastPromoCode : undefined,
    isLocked: Boolean(data.isLocked),
    lockReason: typeof data.lockReason === 'string' && data.lockReason.trim() ? data.lockReason.trim() : undefined,
    lockedUntilMs: tsToMs(data.lockedUntil) || undefined,
    isPermanentLock: Boolean(data.isPermanentLock),
    lastDeviceId: typeof data.lastDeviceId === 'string' ? data.lastDeviceId : undefined,
    trialEligible: typeof data.trialEligible === 'boolean' ? data.trialEligible : undefined,
  };
}

function uniqueCappedUids(list: unknown, addUid?: string): string[] {
  const out: string[] = [];
  if (Array.isArray(list)) {
    for (const item of list) {
      if (typeof item === 'string' && item.trim() && !out.includes(item.trim()) && out.length < 10) {
        out.push(item.trim());
      }
    }
  }
  if (addUid && !out.includes(addUid) && out.length < 10) {
    out.push(addUid);
  }
  return out;
}

export async function ensureSubscription(user: User): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(user.uid);
  const path = `subscriptions/${safeUid}`;
  const subRef = doc(db, 'subscriptions', safeUid);
  const isAdminAccount = Boolean(user.email && user.email.toLowerCase() === ADMIN_EMAIL);

  try {
    const snap = await getDoc(subRef);
    const existingSub = snap.exists()
      ? parseSubscriptionDoc(safeUid, snap.data() as Record<string, unknown>)
      : null;

    const nowMs = Date.now();

    // Admin account is exempt from multi-account device penalties & locking.
    if (isAdminAccount) {
      if (existingSub) return existingSub;
      if (user.emailVerified) {
        await setDoc(subRef, {
          uid: safeUid,
          tier: 'VIP_LIFETIME',
          vipUntil: Timestamp.fromMillis(VIP_LIFETIME_SENTINEL_MS),
          trialEndsAt: Timestamp.fromMillis(nowMs),
          source: 'ADMIN',
          isLocked: false,
          lockReason: '',
          isPermanentLock: false,
          trialEligible: true,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      }
      return {
        uid: safeUid,
        tier: 'VIP_LIFETIME',
        vipUntilMs: VIP_LIFETIME_SENTINEL_MS,
        trialEndsAtMs: nowMs,
        source: 'ADMIN',
        isLocked: false,
        isPermanentLock: false,
        trialEligible: true,
      };
    }

    // If unverified, return provisional read-only view without writing Firestore.
    if (!user.emailVerified) {
      if (existingSub) return existingSub;
      return {
        uid: safeUid,
        tier: 'FREE',
        vipUntilMs: nowMs,
        trialEndsAtMs: nowMs + TRIAL_DURATION_DAYS * DAY_MS,
        source: 'TRIAL',
        trialEligible: true,
      };
    }

    // Permanently locked or actively temp-locked on its existing subscription stays locked.
    if (existingSub?.isLocked && existingSub.isPermanentLock) {
      return existingSub;
    }

    const deviceId = await getWebDeviceId();
    const deviceRef = doc(db, 'deviceRegistries', deviceId);
    const devSnap = await getDoc(deviceRef);

    if (!devSnap.exists()) {
      // First verified account ever seen on this device claims the single 3-day new-user trial.
      const trialEndsAtMs = nowMs + TRIAL_DURATION_DAYS * DAY_MS;
      const batch = writeBatch(db);
      batch.set(deviceRef, {
        deviceId,
        trialClaimedByUid: safeUid,
        accountUids: [safeUid],
        postUnlockUids: [safeUid],
        strikeCount: 0,
        lockedUntil: serverTimestamp(),
        isPermanentLock: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });

      if (!existingSub) {
        batch.set(subRef, {
          uid: safeUid,
          tier: 'FREE',
          vipUntil: serverTimestamp(),
          trialEndsAt: Timestamp.fromMillis(trialEndsAtMs),
          source: 'TRIAL',
          isLocked: false,
          lockReason: '',
          isPermanentLock: false,
          lastDeviceId: deviceId,
          trialEligible: true,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        await batch.commit();
        return {
          uid: safeUid,
          tier: 'FREE',
          vipUntilMs: nowMs,
          trialEndsAtMs,
          source: 'TRIAL',
          isLocked: false,
          isPermanentLock: false,
          lastDeviceId: deviceId,
          trialEligible: true,
        };
      }

      // Check if an expired temporary lock on another device can now auto-unlock.
      const canUnlockExpiredTemp =
        existingSub.isLocked &&
        !existingSub.isPermanentLock &&
        Boolean(existingSub.lockedUntilMs && existingSub.lockedUntilMs <= nowMs);

      if (canUnlockExpiredTemp) {
        batch.update(subRef, {
          isLocked: false,
          lockReason: '',
          updatedAt: serverTimestamp(),
        });
      }
      if (existingSub.lastDeviceId !== deviceId) {
        batch.update(subRef, {
          lastDeviceId: deviceId,
          updatedAt: serverTimestamp(),
        });
      }
      await batch.commit();
      return {
        ...existingSub,
        isLocked: canUnlockExpiredTemp ? false : existingSub.isLocked,
        lockReason: canUnlockExpiredTemp ? undefined : existingSub.lockReason,
        lastDeviceId: deviceId,
      };
    }

    // Device already registered in Firestore.
    const dev = devSnap.data() as Record<string, unknown>;
    const trialClaimedByUid = String(dev.trialClaimedByUid || '');
    const isTrialOwner = trialClaimedByUid === safeUid;
    const prevAccountUids = uniqueCappedUids(dev.accountUids);
    const nextAccountUids = uniqueCappedUids(prevAccountUids, safeUid);
    const prevStrike = Number(dev.strikeCount) || 0;
    const prevLockedUntilMs = tsToMs(dev.lockedUntil);
    const prevPermanent = Boolean(dev.isPermanentLock);
    const prevUpdatedAtMs = tsToMs(dev.updatedAt);

    let nextPostUnlockUids = uniqueCappedUids(dev.postUnlockUids);
    let nextStrike = prevStrike;
    let nextLockedUntilMs = prevLockedUntilMs;
    let nextPermanent = prevPermanent;
    let violationJustTriggered = false;

    if (prevPermanent) {
      nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid);
    } else if (prevStrike === 0) {
      nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid);
      if (nextAccountUids.length >= 3) {
        // Strike 1: 3 distinct accounts on same device -> lock ALL 3 for 3 days.
        nextStrike = 1;
        nextPermanent = false;
        nextLockedUntilMs = nowMs + DEVICE_LOCK_DAYS * DAY_MS;
        violationJustTriggered = true;
      }
    } else if (prevStrike === 1) {
      if (prevLockedUntilMs > nowMs) {
        // Currently inside 3-day lock window; adding another account escalates to permanent.
        nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid);
        if (nextAccountUids.length > prevAccountUids.length && nextAccountUids.length >= 4) {
          nextStrike = 2;
          nextPermanent = true;
          nextLockedUntilMs = VIP_LIFETIME_SENTINEL_MS;
          violationJustTriggered = true;
        }
      } else {
        // 3-day temporary lock expired.
        if (prevUpdatedAtMs < prevLockedUntilMs) {
          // First login after the 3-day unlock: reset active post-unlock tracking to this account.
          nextPostUnlockUids = [safeUid];
        } else {
          nextPostUnlockUids = uniqueCappedUids(nextPostUnlockUids, safeUid);
        }
        // Repeat offense: a 4th new account OR logging into 3+ accounts again after unlock.
        if (nextAccountUids.length >= 4 || nextPostUnlockUids.length >= 3) {
          nextStrike = 2;
          nextPermanent = true;
          nextLockedUntilMs = VIP_LIFETIME_SENTINEL_MS;
          violationJustTriggered = true;
        }
      }
    }

    const deviceCurrentlyLocked = nextPermanent || (nextStrike >= 1 && nextLockedUntilMs > nowMs);
    const lockReason = nextPermanent ? DEVICE_LOCK_REASON_PERM : DEVICE_LOCK_REASON_3D;
    const lockUntilTs = Timestamp.fromMillis(nextLockedUntilMs || nowMs);

    const deviceNeedsUpdate =
      nextAccountUids.length !== prevAccountUids.length ||
      JSON.stringify(nextPostUnlockUids) !== JSON.stringify(uniqueCappedUids(dev.postUnlockUids)) ||
      nextStrike !== prevStrike ||
      nextPermanent !== prevPermanent ||
      violationJustTriggered;

    const batch = writeBatch(db);

    if (deviceNeedsUpdate) {
      const devPatch: Record<string, unknown> = {
        accountUids: nextAccountUids,
        postUnlockUids: nextPostUnlockUids,
        strikeCount: nextStrike,
        lockedUntil: lockUntilTs,
        isPermanentLock: nextPermanent,
        updatedAt: serverTimestamp(),
      };
      if (violationJustTriggered) {
        devPatch.lastViolationAt = serverTimestamp();
      }
      batch.update(deviceRef, devPatch);
    }

    let resultSub: SubscriptionInfo;
    if (!existingSub) {
      const trialEligible = isTrialOwner;
      const trialEndsAtMs = trialEligible ? nowMs + TRIAL_DURATION_DAYS * DAY_MS : nowMs;
      const subPayload: Record<string, unknown> = {
        uid: safeUid,
        tier: 'FREE',
        vipUntil: serverTimestamp(),
        trialEndsAt: trialEligible ? Timestamp.fromMillis(trialEndsAtMs) : serverTimestamp(),
        source: 'TRIAL',
        isLocked: deviceCurrentlyLocked,
        lockReason: deviceCurrentlyLocked ? lockReason : '',
        isPermanentLock: deviceCurrentlyLocked ? nextPermanent : false,
        lastDeviceId: deviceId,
        trialEligible,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (deviceCurrentlyLocked) {
        subPayload.lockedUntil = lockUntilTs;
      }
      batch.set(subRef, subPayload);
      resultSub = {
        uid: safeUid,
        tier: 'FREE',
        vipUntilMs: nowMs,
        trialEndsAtMs,
        source: 'TRIAL',
        isLocked: deviceCurrentlyLocked,
        lockReason: deviceCurrentlyLocked ? lockReason : undefined,
        lockedUntilMs: deviceCurrentlyLocked ? nextLockedUntilMs : undefined,
        isPermanentLock: deviceCurrentlyLocked ? nextPermanent : false,
        lastDeviceId: deviceId,
        trialEligible,
      };
    } else {
      resultSub = { ...existingSub, lastDeviceId: deviceId };

      if (existingSub.lastDeviceId !== deviceId) {
        batch.update(subRef, {
          lastDeviceId: deviceId,
          updatedAt: serverTimestamp(),
        });
      }

      if (deviceCurrentlyLocked) {
        const canPropagate = existingSub.lastDeviceId === deviceId;
        if (canPropagate && (!existingSub.isLocked || violationJustTriggered || existingSub.isPermanentLock !== nextPermanent || existingSub.lockedUntilMs !== nextLockedUntilMs)) {
          batch.update(subRef, {
            isLocked: true,
            lockReason,
            lockedUntil: lockUntilTs,
            isPermanentLock: nextPermanent,
            updatedAt: serverTimestamp(),
          });
        }
        resultSub = {
          ...resultSub,
          isLocked: true,
          lockReason,
          lockedUntilMs: nextLockedUntilMs,
          isPermanentLock: nextPermanent,
        };
      } else if (
        existingSub.isLocked &&
        !existingSub.isPermanentLock &&
        existingSub.lockedUntilMs &&
        existingSub.lockedUntilMs <= nowMs
      ) {
        batch.update(subRef, {
          isLocked: false,
          lockReason: '',
          updatedAt: serverTimestamp(),
        });
        resultSub = {
          ...resultSub,
          isLocked: false,
          lockReason: undefined,
        };
      }
    }

    // Lock ALL companion accounts registered on this same device when a violation is active/triggered.
    if (violationJustTriggered && nextAccountUids.length >= 3) {
      const otherUids = nextAccountUids.filter((u) => u !== safeUid);
      const otherSnaps = await Promise.all(
        otherUids.map((u) => getDoc(doc(db, 'subscriptions', sanitizeId(u))).catch(() => null))
      );
      otherSnaps.forEach((otherSnap, idx) => {
        if (!otherSnap || !otherSnap.exists()) return;
        const otherData = otherSnap.data() as Record<string, unknown>;
        if (String(otherData.lastDeviceId || '') !== deviceId) return;
        const alreadyPerm = Boolean(otherData.isPermanentLock);
        if (alreadyPerm && !nextPermanent) return;
        batch.update(doc(db, 'subscriptions', sanitizeId(otherUids[idx])), {
          isLocked: true,
          lockReason,
          lockedUntil: lockUntilTs,
          isPermanentLock: nextPermanent,
          updatedAt: serverTimestamp(),
        });
      });
    }

    if (deviceNeedsUpdate || !existingSub || resultSub.isLocked !== existingSub.isLocked || existingSub.lastDeviceId !== deviceId) {
      await batch.commit();
    }

    return resultSub;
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
      const freshData = freshSub.data();
      if (freshData.isLocked) {
        throw new Error('Tài khoản đang bị tạm khóa, không thể kích hoạt mã.');
      }
      existingVipUntilMs = tsToMs(freshData.vipUntil);
      existingTrialEndsAtMs = tsToMs(freshData.trialEndsAt);
    }
  } else {
    const subData = subSnap.data();
    if (subData.isLocked) {
      throw new Error('Tài khoản đang bị tạm khóa, không thể kích hoạt mã.');
    }
    existingVipUntilMs = tsToMs(subData.vipUntil);
    existingTrialEndsAtMs = tsToMs(subData.trialEndsAt);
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

export async function listAdminManagedUsers(): Promise<AdminManagedUser[]> {
  try {
    const [usersSnap, subsSnap] = await Promise.all([
      getDocs(query(collection(db, 'users'), limit(100))),
      getDocs(query(collection(db, 'subscriptions'), limit(100))),
    ]);

    const subMap = new Map<string, SubscriptionInfo>();
    subsSnap.forEach((docSnap) => {
      const data = docSnap.data() as Record<string, unknown>;
      const uid = typeof data.uid === 'string' ? data.uid : docSnap.id;
      subMap.set(uid, parseSubscriptionDoc(uid, data));
    });

    const users: AdminManagedUser[] = [];
    const seen = new Set<string>();

    usersSnap.forEach((docSnap) => {
      const data = docSnap.data() as Record<string, unknown>;
      const uid = typeof data.uid === 'string' ? data.uid : docSnap.id;
      seen.add(uid);
      users.push({
        uid,
        userName: typeof data.userName === 'string' && data.userName.trim() ? data.userName.trim() : 'Người dùng',
        email: typeof data.email === 'string' ? data.email : '',
        monthlyLimit: Number(data.monthlyLimit) || 0,
        createdAtMs: tsToMs(data.createdAt),
        subscription: subMap.get(uid) ?? null,
      });
    });

    // Include any subscription-only records not yet synced into /users
    subMap.forEach((sub, uid) => {
      if (seen.has(uid)) return;
      users.push({
        uid,
        userName: 'Người dùng chưa tạo hồ sơ',
        email: '',
        monthlyLimit: 0,
        createdAtMs: 0,
        subscription: sub,
      });
    });

    return users.sort((a, b) => {
      const aLocked = a.subscription?.isLocked ? 1 : 0;
      const bLocked = b.subscription?.isLocked ? 1 : 0;
      if (aLocked !== bLocked) return bLocked - aLocked;
      return b.createdAtMs - a.createdAtMs;
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'users');
  }
}

export async function adminSetUserLock(
  targetUid: string,
  existingSub: SubscriptionInfo | null,
  isLocked: boolean,
  reason?: string
): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(targetUid);
  const ref = doc(db, 'subscriptions', safeUid);
  const cleanReason = isLocked ? (reason?.trim().slice(0, 160) || '') : '';
  const nowMs = Date.now();

  try {
    if (!existingSub) {
      await setDoc(ref, {
        uid: safeUid,
        tier: 'FREE',
        vipUntil: serverTimestamp(),
        trialEndsAt: Timestamp.fromMillis(nowMs),
        source: 'ADMIN',
        isLocked,
        lockReason: cleanReason,
        isPermanentLock: isLocked,
        lockedUntil: Timestamp.fromMillis(isLocked ? VIP_LIFETIME_SENTINEL_MS : nowMs),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      return {
        uid: safeUid,
        tier: 'FREE',
        vipUntilMs: nowMs,
        trialEndsAtMs: nowMs,
        source: 'ADMIN',
        isLocked,
        lockReason: cleanReason || undefined,
        isPermanentLock: isLocked,
        lockedUntilMs: isLocked ? VIP_LIFETIME_SENTINEL_MS : undefined,
      };
    }

    await updateDoc(ref, {
      isLocked,
      lockReason: cleanReason,
      isPermanentLock: isLocked,
      lockedUntil: Timestamp.fromMillis(isLocked ? VIP_LIFETIME_SENTINEL_MS : nowMs),
      updatedAt: serverTimestamp(),
    });
    return {
      ...existingSub,
      isLocked,
      lockReason: cleanReason || undefined,
      isPermanentLock: isLocked,
      lockedUntilMs: isLocked ? VIP_LIFETIME_SENTINEL_MS : undefined,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `subscriptions/${safeUid}`);
  }
}

export async function adminGrantUserVip(
  targetUid: string,
  existingSub: SubscriptionInfo | null,
  durationDays: number
): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(targetUid);
  const ref = doc(db, 'subscriptions', safeUid);
  const safeDays = Math.max(1, Math.min(3650, Math.round(durationDays)));
  const nowMs = Date.now();
  const baseMs = existingSub ? Math.max(existingSub.vipUntilMs, nowMs) : nowMs;
  const newVipUntilMs = baseMs + safeDays * DAY_MS;

  try {
    if (!existingSub) {
      await setDoc(ref, {
        uid: safeUid,
        tier: 'VIP_YEARLY',
        vipUntil: Timestamp.fromMillis(newVipUntilMs),
        trialEndsAt: Timestamp.fromMillis(nowMs),
        source: 'ADMIN',
        isLocked: false,
        lockReason: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      return {
        uid: safeUid,
        tier: 'VIP_YEARLY',
        vipUntilMs: newVipUntilMs,
        trialEndsAtMs: nowMs,
        source: 'ADMIN',
        isLocked: false,
      };
    }

    await updateDoc(ref, {
      tier: 'VIP_YEARLY',
      vipUntil: Timestamp.fromMillis(newVipUntilMs),
      source: 'ADMIN',
      updatedAt: serverTimestamp(),
    });
    return {
      ...existingSub,
      tier: 'VIP_YEARLY',
      vipUntilMs: newVipUntilMs,
      source: 'ADMIN',
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `subscriptions/${safeUid}`);
  }
}

export async function adminRevokeUserVip(
  targetUid: string,
  existingSub: SubscriptionInfo | null
): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(targetUid);
  const ref = doc(db, 'subscriptions', safeUid);
  const nowMs = Date.now();

  try {
    if (!existingSub) {
      await setDoc(ref, {
        uid: safeUid,
        tier: 'FREE',
        vipUntil: Timestamp.fromMillis(nowMs),
        trialEndsAt: Timestamp.fromMillis(nowMs),
        source: 'ADMIN',
        isLocked: false,
        lockReason: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      return {
        uid: safeUid,
        tier: 'FREE',
        vipUntilMs: nowMs,
        trialEndsAtMs: nowMs,
        source: 'ADMIN',
        isLocked: false,
      };
    }

    await updateDoc(ref, {
      tier: 'FREE',
      vipUntil: Timestamp.fromMillis(nowMs),
      trialEndsAt: Timestamp.fromMillis(Math.min(existingSub.trialEndsAtMs, nowMs)),
      source: 'ADMIN',
      updatedAt: serverTimestamp(),
    });
    return {
      ...existingSub,
      tier: 'FREE',
      vipUntilMs: nowMs,
      trialEndsAtMs: Math.min(existingSub.trialEndsAtMs, nowMs),
      source: 'ADMIN',
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `subscriptions/${safeUid}`);
  }
}

export async function adminGrantUserLifetime(
  targetUid: string,
  existingSub: SubscriptionInfo | null
): Promise<SubscriptionInfo> {
  const safeUid = sanitizeId(targetUid);
  const ref = doc(db, 'subscriptions', safeUid);
  const nowMs = Date.now();

  try {
    if (!existingSub) {
      await setDoc(ref, {
        uid: safeUid,
        tier: 'VIP_LIFETIME',
        vipUntil: Timestamp.fromMillis(VIP_LIFETIME_SENTINEL_MS),
        trialEndsAt: Timestamp.fromMillis(nowMs),
        source: 'ADMIN',
        isLocked: false,
        lockReason: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      return {
        uid: safeUid,
        tier: 'VIP_LIFETIME',
        vipUntilMs: VIP_LIFETIME_SENTINEL_MS,
        trialEndsAtMs: nowMs,
        source: 'ADMIN',
        isLocked: false,
      };
    }

    await updateDoc(ref, {
      tier: 'VIP_LIFETIME',
      vipUntil: Timestamp.fromMillis(VIP_LIFETIME_SENTINEL_MS),
      source: 'ADMIN',
      updatedAt: serverTimestamp(),
    });
    return {
      ...existingSub,
      tier: 'VIP_LIFETIME',
      vipUntilMs: VIP_LIFETIME_SENTINEL_MS,
      source: 'ADMIN',
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `subscriptions/${safeUid}`);
  }
}

export function buildVietQrUrl(config: BillingConfig, amountVnd: number, transferCode: string): string {
  const bank = encodeURIComponent(config.bankCode.trim().toUpperCase());
  const acc = encodeURIComponent(config.accountNumber.trim());
  const info = encodeURIComponent(transferCode.trim().toUpperCase());
  const name = encodeURIComponent(config.accountName.trim());
  return `https://img.vietqr.io/image/${bank}-${acc}-compact2.png?amount=${Math.round(amountVnd)}&addInfo=${info}&accountName=${name}`;
}

export async function fetchBillingConfig(): Promise<BillingConfig | null> {
  try {
    const snap = await getDoc(doc(db, 'appConfig', 'billing'));
    if (!snap.exists()) return null;
    const data = snap.data();
    return {
      bankCode: String(data.bankCode || ''),
      bankName: String(data.bankName || ''),
      accountNumber: String(data.accountNumber || ''),
      accountName: String(data.accountName || ''),
      transferPrefix: String(data.transferPrefix || 'TALLY'),
      autoApproveEnabled: Boolean(data.autoApproveEnabled),
      updatedBy: typeof data.updatedBy === 'string' ? data.updatedBy : undefined,
      updatedAtMs: tsToMs(data.updatedAt),
    };
  } catch {
    return null;
  }
}

export async function saveBillingConfig(adminUid: string, input: BillingConfig): Promise<BillingConfig> {
  const bankCode = input.bankCode.trim().toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 16);
  const bankName = input.bankName.trim().slice(0, 64);
  const accountNumber = input.accountNumber.trim().replace(/[^A-Za-z0-9]/g, '').slice(0, 32);
  const accountName = input.accountName.trim().toUpperCase().slice(0, 80);
  const transferPrefix = (input.transferPrefix.trim().toUpperCase().replace(/[^A-Z0-9]/g, '') || 'TALLY').slice(0, 12);
  const safeUid = sanitizeId(adminUid);

  if (bankCode.length < 2 || bankName.length < 2) {
    throw new Error('Vui lòng chọn ngân hàng nhận tiền.');
  }
  if (accountNumber.length < 6) {
    throw new Error('Số tài khoản cần tối thiểu 6 ký tự.');
  }
  if (accountName.length < 2) {
    throw new Error('Vui lòng nhập tên chủ tài khoản.');
  }
  if (transferPrefix.length < 2) {
    throw new Error('Tiền tố nội dung chuyển khoản tối thiểu 2 ký tự.');
  }

  try {
    await setDoc(doc(db, 'appConfig', 'billing'), {
      bankCode,
      bankName,
      accountNumber,
      accountName,
      transferPrefix,
      autoApproveEnabled: Boolean(input.autoApproveEnabled),
      updatedBy: safeUid,
      updatedAt: serverTimestamp(),
    });
    return {
      bankCode,
      bankName,
      accountNumber,
      accountName,
      transferPrefix,
      autoApproveEnabled: Boolean(input.autoApproveEnabled),
      updatedBy: safeUid,
      updatedAtMs: Date.now(),
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, 'appConfig/billing');
  }
}

function parsePaymentOrderDoc(orderId: string, data: Record<string, unknown>): PaymentOrderInfo {
  const planTier: PaymentPlanTier = data.planTier === 'VIP_LIFETIME' ? 'VIP_LIFETIME' : 'VIP_MONTHLY';
  const rawStatus = String(data.status || 'PENDING');
  const status: PaymentOrderStatus =
    rawStatus === 'PAID' || rawStatus === 'REJECTED' ? rawStatus : 'PENDING';
  return {
    orderId: typeof data.orderId === 'string' ? data.orderId : orderId,
    uid: String(data.uid || ''),
    userName: String(data.userName || 'Người dùng'),
    userEmail: String(data.userEmail || ''),
    planTier,
    amountVnd: Number(data.amountVnd) || (planTier === 'VIP_LIFETIME' ? VIP_LIFETIME_PRICE_VND : VIP_MONTHLY_PRICE_VND),
    durationDays: planTier === 'VIP_LIFETIME' ? 0 : 30,
    transferCode: String(data.transferCode || ''),
    status,
    bankRefNote: typeof data.bankRefNote === 'string' && data.bankRefNote.trim() ? data.bankRefNote.trim() : undefined,
    approvedBy: typeof data.approvedBy === 'string' ? data.approvedBy : undefined,
    approvedAtMs: tsToMs(data.approvedAt) || undefined,
    createdAtMs: tsToMs(data.createdAt),
  };
}

function generateTransferCode(prefix: string): string {
  const cleanPrefix = (prefix.toUpperCase().replace(/[^A-Z0-9]/g, '') || 'TALLY').slice(0, 10);
  const rand = Math.floor(100000 + Math.random() * 900000).toString();
  return `${cleanPrefix}${rand}`.slice(0, 24);
}

export async function createPaymentOrder(
  user: User,
  userName: string,
  planTier: PaymentPlanTier,
  billingConfig: BillingConfig
): Promise<PaymentOrderInfo> {
  if (!user.emailVerified) {
    throw new Error('Vui lòng xác minh email trước khi tạo đơn chuyển khoản.');
  }
  const safeUid = sanitizeId(user.uid);
  const orderId = `ord-${Date.now()}-${Math.floor(100 + Math.random() * 900)}`;
  const amountVnd = planTier === 'VIP_LIFETIME' ? VIP_LIFETIME_PRICE_VND : VIP_MONTHLY_PRICE_VND;
  const durationDays = planTier === 'VIP_LIFETIME' ? 0 : 30;
  const transferCode = generateTransferCode(billingConfig.transferPrefix);
  const cleanName = (userName.trim() || user.displayName || 'Người dùng').slice(0, 80);
  const cleanEmail = (user.email || 'user@tally.local').slice(0, 160);

  try {
    await setDoc(doc(db, 'paymentOrders', orderId), {
      orderId,
      uid: safeUid,
      userName: cleanName,
      userEmail: cleanEmail,
      planTier,
      amountVnd,
      durationDays,
      transferCode,
      status: 'PENDING',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    return {
      orderId,
      uid: safeUid,
      userName: cleanName,
      userEmail: cleanEmail,
      planTier,
      amountVnd,
      durationDays,
      transferCode,
      status: 'PENDING',
      createdAtMs: Date.now(),
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, `paymentOrders/${orderId}`);
  }
}

export async function listMyPaymentOrders(uid: string): Promise<PaymentOrderInfo[]> {
  const safeUid = sanitizeId(uid);
  try {
    const q = query(
      collection(db, 'paymentOrders'),
      where('uid', '==', safeUid),
      limit(20)
    );
    const snap = await getDocs(q);
    const rows: PaymentOrderInfo[] = [];
    snap.forEach((docSnap) => {
      rows.push(parsePaymentOrderDoc(docSnap.id, docSnap.data() as Record<string, unknown>));
    });
    return rows.sort((a, b) => b.createdAtMs - a.createdAtMs);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'paymentOrders');
  }
}

export async function listAllPaymentOrders(): Promise<PaymentOrderInfo[]> {
  try {
    const q = query(
      collection(db, 'paymentOrders'),
      limit(100)
    );
    const snap = await getDocs(q);
    const rows: PaymentOrderInfo[] = [];
    snap.forEach((docSnap) => {
      rows.push(parsePaymentOrderDoc(docSnap.id, docSnap.data() as Record<string, unknown>));
    });
    return rows.sort((a, b) => {
      if (a.status === 'PENDING' && b.status !== 'PENDING') return -1;
      if (a.status !== 'PENDING' && b.status === 'PENDING') return 1;
      return b.createdAtMs - a.createdAtMs;
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, 'paymentOrders');
  }
}

export async function adminApprovePaymentOrder(
  adminUid: string,
  order: PaymentOrderInfo,
  bankRefNote?: string
): Promise<SubscriptionInfo> {
  const safeOrderId = sanitizeId(order.orderId);
  const safeTargetUid = sanitizeId(order.uid);
  const orderRef = doc(db, 'paymentOrders', safeOrderId);
  const subRef = doc(db, 'subscriptions', safeTargetUid);
  const nowMs = Date.now();

  try {
    const subSnap = await getDoc(subRef);
    const existingSub = subSnap.exists()
      ? parseSubscriptionDoc(safeTargetUid, subSnap.data() as Record<string, unknown>)
      : null;

    const newTier: SubscriptionTier =
      order.planTier === 'VIP_LIFETIME' ? 'VIP_LIFETIME' : 'VIP_MONTHLY';
    const newVipUntilMs =
      order.planTier === 'VIP_LIFETIME'
        ? VIP_LIFETIME_SENTINEL_MS
        : Math.max(existingSub?.vipUntilMs ?? nowMs, nowMs) + 30 * DAY_MS;

    const batch = writeBatch(db);
    const orderPatch: Record<string, unknown> = {
      status: 'PAID',
      approvedBy: sanitizeId(adminUid),
      approvedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    const cleanNote = bankRefNote?.trim().slice(0, 160);
    if (cleanNote) orderPatch.bankRefNote = cleanNote;
    batch.update(orderRef, orderPatch);

    if (!existingSub) {
      batch.set(subRef, {
        uid: safeTargetUid,
        tier: newTier,
        vipUntil: Timestamp.fromMillis(newVipUntilMs),
        trialEndsAt: Timestamp.fromMillis(nowMs),
        source: 'BANK_TRANSFER',
        isLocked: false,
        lockReason: '',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    } else {
      batch.update(subRef, {
        tier: newTier,
        vipUntil: Timestamp.fromMillis(newVipUntilMs),
        source: 'BANK_TRANSFER',
        updatedAt: serverTimestamp(),
      });
    }
    await batch.commit();

    return {
      uid: safeTargetUid,
      tier: newTier,
      vipUntilMs: newVipUntilMs,
      trialEndsAtMs: existingSub?.trialEndsAtMs ?? nowMs,
      source: 'BANK_TRANSFER',
      lastPromoCode: existingSub?.lastPromoCode,
      isLocked: existingSub?.isLocked ?? false,
      lockReason: existingSub?.lockReason,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `paymentOrders/${safeOrderId}`);
  }
}

export async function adminRejectPaymentOrder(
  adminUid: string,
  orderId: string,
  reason?: string
): Promise<void> {
  const safeOrderId = sanitizeId(orderId);
  const patch: Record<string, unknown> = {
    status: 'REJECTED',
    approvedBy: sanitizeId(adminUid),
    approvedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  const cleanNote = reason?.trim().slice(0, 160);
  if (cleanNote) patch.bankRefNote = cleanNote;
  try {
    await updateDoc(doc(db, 'paymentOrders', safeOrderId), patch);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, `paymentOrders/${safeOrderId}`);
  }
}
