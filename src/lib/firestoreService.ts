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
import type { Bill, BudgetSettings, Transaction, TransactionCategory } from '../types/monii';
import { DEFAULT_SETTINGS, SEED_BILLS, SEED_TRANSACTIONS } from '../data/seedData';
import {
  FIELD_LIMITS,
  OperationType,
  db,
  handleFirestoreError,
  sanitizeId,
} from './firebase';

const VALID_PHOTO_PRESETS = new Set(['kimbap', 'noodle', 'pho', 'comtam', 'bento']);
const VALID_CATEGORIES = new Set<TransactionCategory>([
  'FOOD',
  'DRINK',
  'TRANSPORT',
  'SHOPPING',
  'HOUSING',
  'ENTERTAINMENT',
  'HEALTH',
  'SALARY',
  'BONUS',
  'OTHER',
]);

function clampInt(value: number, min: number, max: number): number {
  const rounded = Math.round(Number.isFinite(value) ? value : min);
  return Math.max(min, Math.min(max, rounded));
}

function normalizeDateIso(dateStr: string): string {
  if (FIELD_LIMITS.datePattern.test(dateStr)) return dateStr;
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function normalizeCategory(cat: TransactionCategory): TransactionCategory {
  return VALID_CATEGORIES.has(cat) ? cat : 'OTHER';
}

function timestampToMs(val: unknown): number {
  if (val instanceof Timestamp) return val.toMillis();
  if (typeof val === 'number' && Number.isFinite(val)) return val;
  return Date.now();
}

export async function ensureUserProfile(
  user: User,
  preferred?: Partial<BudgetSettings>
): Promise<BudgetSettings> {
  const safeUid = sanitizeId(user.uid);
  const path = `users/${safeUid}`;
  const ref = doc(db, 'users', safeUid);

  try {
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const data = snap.data();
      return {
        userName:
          typeof data.userName === 'string' && data.userName.trim()
            ? data.userName
            : DEFAULT_SETTINGS.userName,
        monthlyLimit:
          typeof data.monthlyLimit === 'number'
            ? data.monthlyLimit
            : DEFAULT_SETTINGS.monthlyLimit,
        thresholdLow:
          typeof data.thresholdLow === 'number'
            ? data.thresholdLow
            : DEFAULT_SETTINGS.thresholdLow,
        thresholdHigh:
          typeof data.thresholdHigh === 'number'
            ? data.thresholdHigh
            : DEFAULT_SETTINGS.thresholdHigh,
        currency:
          typeof data.currency === 'string' && data.currency.trim()
            ? data.currency
            : DEFAULT_SETTINGS.currency,
        darkMode: Boolean(data.darkMode),
      };
    }

    const monthlyLimit = clampInt(
      preferred?.monthlyLimit ?? DEFAULT_SETTINGS.monthlyLimit,
      100_000,
      10_000_000_000
    );
    const thresholdLow = clampInt(
      preferred?.thresholdLow ?? DEFAULT_SETTINGS.thresholdLow,
      1_000,
      100_000_000
    );
    const thresholdHigh = Math.max(
      thresholdLow + 1,
      clampInt(preferred?.thresholdHigh ?? DEFAULT_SETTINGS.thresholdHigh, 2_000, 1_000_000_000)
    );
    const rawName =
      preferred?.userName?.trim() ||
      user.displayName?.trim() ||
      user.email?.split('@')[0] ||
      DEFAULT_SETTINGS.userName;
    const userName = rawName.slice(0, FIELD_LIMITS.userNameMax);
    const email = (user.email || 'user@tally.local').slice(0, FIELD_LIMITS.emailMax);
    const currency = (preferred?.currency || DEFAULT_SETTINGS.currency).slice(
      0,
      FIELD_LIMITS.currencyMax
    );
    const darkMode = Boolean(preferred?.darkMode ?? DEFAULT_SETTINGS.darkMode);

    if (user.emailVerified) {
      await setDoc(ref, {
        uid: safeUid,
        userName,
        email,
        monthlyLimit,
        thresholdLow,
        thresholdHigh,
        currency,
        darkMode,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
    }

    return {
      userName,
      monthlyLimit,
      thresholdLow,
      thresholdHigh,
      currency,
      darkMode,
    };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, path);
  }
}

export async function updateUserProfileRemote(
  uid: string,
  patch: Partial<BudgetSettings>
): Promise<void> {
  const safeUid = sanitizeId(uid);
  const path = `users/${safeUid}`;
  const ref = doc(db, 'users', safeUid);

  const payload: Record<string, unknown> = {
    updatedAt: serverTimestamp(),
  };

  if (patch.userName !== undefined) {
    payload.userName = patch.userName.trim().slice(0, FIELD_LIMITS.userNameMax) || 'Minh Anh';
  }
  if (patch.monthlyLimit !== undefined) {
    payload.monthlyLimit = clampInt(patch.monthlyLimit, 100_000, 10_000_000_000);
  }
  if (patch.thresholdLow !== undefined) {
    payload.thresholdLow = clampInt(patch.thresholdLow, 1_000, 100_000_000);
  }
  if (patch.thresholdHigh !== undefined) {
    const low =
      typeof payload.thresholdLow === 'number'
        ? payload.thresholdLow
        : DEFAULT_SETTINGS.thresholdLow;
    payload.thresholdHigh = Math.max(
      low + 1,
      clampInt(patch.thresholdHigh, 2_000, 1_000_000_000)
    );
  }
  if (patch.currency !== undefined) {
    payload.currency = patch.currency.trim().slice(0, FIELD_LIMITS.currencyMax) || '₫';
  }
  if (patch.darkMode !== undefined) {
    payload.darkMode = Boolean(patch.darkMode);
  }

  try {
    await updateDoc(ref, payload);
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function fetchUserTransactions(uid: string): Promise<Transaction[]> {
  const safeUid = sanitizeId(uid);
  const path = `users/${safeUid}/transactions`;
  try {
    const q = query(
      collection(db, 'users', safeUid, 'transactions'),
      where('ownerId', '==', safeUid),
      limit(200)
    );
    const snap = await getDocs(q);
    const items: Transaction[] = [];
    snap.forEach((docSnap) => {
      const data = docSnap.data();
      items.push({
        id: docSnap.id,
        title: String(data.title || 'Giao dịch'),
        amount: Number(data.amount) || 0,
        type: data.type === 'INCOME' ? 'INCOME' : 'EXPENSE',
        category: normalizeCategory(data.category as TransactionCategory),
        date: typeof data.date === 'string' ? data.date : normalizeDateIso(''),
        note: typeof data.note === 'string' ? data.note : undefined,
        photoPreset: VALID_PHOTO_PRESETS.has(String(data.photoPreset))
          ? (data.photoPreset as Transaction['photoPreset'])
          : undefined,
        isBillPayment: Boolean(data.isBillPayment),
        createdAt: timestampToMs(data.createdAt),
      });
    });
    return items.sort((a, b) => b.createdAt - a.createdAt);
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveTransactionRemote(uid: string, tx: Transaction): Promise<void> {
  const safeUid = sanitizeId(uid);
  const safeTxId = sanitizeId(tx.id);
  const path = `users/${safeUid}/transactions/${safeTxId}`;
  const ref = doc(db, 'users', safeUid, 'transactions', safeTxId);

  const payload: Record<string, unknown> = {
    ownerId: safeUid,
    title: tx.title.trim().slice(0, FIELD_LIMITS.titleMax) || 'Giao dịch',
    amount: clampInt(tx.amount, 1, 10_000_000_000),
    type: tx.type === 'INCOME' ? 'INCOME' : 'EXPENSE',
    category: normalizeCategory(tx.category),
    date: normalizeDateIso(tx.date),
    createdAt: serverTimestamp(),
  };

  if (tx.note && tx.note.trim()) {
    payload.note = tx.note.trim().slice(0, FIELD_LIMITS.noteMax);
  }
  if (tx.photoPreset && VALID_PHOTO_PRESETS.has(tx.photoPreset)) {
    payload.photoPreset = tx.photoPreset;
  }
  if (tx.isBillPayment !== undefined) {
    payload.isBillPayment = Boolean(tx.isBillPayment);
  }
  // Never store photoDataUrl (base64 images) in Firestore documents.

  try {
    await setDoc(ref, payload);
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function removeTransactionRemote(uid: string, txId: string): Promise<void> {
  const safeUid = sanitizeId(uid);
  const safeTxId = sanitizeId(txId);
  const path = `users/${safeUid}/transactions/${safeTxId}`;
  try {
    await deleteDoc(doc(db, 'users', safeUid, 'transactions', safeTxId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

export async function fetchUserBills(uid: string): Promise<Bill[]> {
  const safeUid = sanitizeId(uid);
  const path = `users/${safeUid}/bills`;
  try {
    const q = query(
      collection(db, 'users', safeUid, 'bills'),
      where('ownerId', '==', safeUid),
      limit(100)
    );
    const snap = await getDocs(q);
    const items: Bill[] = [];
    snap.forEach((docSnap) => {
      const data = docSnap.data();
      items.push({
        id: docSnap.id,
        title: String(data.title || 'Hóa đơn'),
        amount: Number(data.amount) || 0,
        dueDate: typeof data.dueDate === 'string' ? data.dueDate : normalizeDateIso(''),
        category: normalizeCategory(data.category as TransactionCategory),
        recurringMonthly: Boolean(data.recurringMonthly),
        isPaid: Boolean(data.isPaid),
        note: typeof data.note === 'string' ? data.note : undefined,
      });
    });
    return items.sort((a, b) => a.dueDate.localeCompare(b.dueDate));
  } catch (error) {
    handleFirestoreError(error, OperationType.LIST, path);
  }
}

export async function saveBillRemote(uid: string, bill: Bill): Promise<void> {
  const safeUid = sanitizeId(uid);
  const safeBillId = sanitizeId(bill.id);
  const path = `users/${safeUid}/bills/${safeBillId}`;
  const ref = doc(db, 'users', safeUid, 'bills', safeBillId);

  const payload: Record<string, unknown> = {
    ownerId: safeUid,
    title: bill.title.trim().slice(0, FIELD_LIMITS.titleMax) || 'Hóa đơn',
    amount: clampInt(bill.amount, 1, 10_000_000_000),
    dueDate: normalizeDateIso(bill.dueDate),
    category: normalizeCategory(bill.category),
    recurringMonthly: Boolean(bill.recurringMonthly),
    isPaid: Boolean(bill.isPaid),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  if (bill.note && bill.note.trim()) {
    payload.note = bill.note.trim().slice(0, FIELD_LIMITS.noteMax);
  }

  try {
    await setDoc(ref, payload);
  } catch (error) {
    handleFirestoreError(error, OperationType.CREATE, path);
  }
}

export async function toggleBillPaidRemote(
  uid: string,
  billId: string,
  isPaid: boolean
): Promise<void> {
  const safeUid = sanitizeId(uid);
  const safeBillId = sanitizeId(billId);
  const path = `users/${safeUid}/bills/${safeBillId}`;
  try {
    await updateDoc(doc(db, 'users', safeUid, 'bills', safeBillId), {
      isPaid: Boolean(isPaid),
      updatedAt: serverTimestamp(),
    });
  } catch (error) {
    handleFirestoreError(error, OperationType.UPDATE, path);
  }
}

export async function removeBillRemote(uid: string, billId: string): Promise<void> {
  const safeUid = sanitizeId(uid);
  const safeBillId = sanitizeId(billId);
  const path = `users/${safeUid}/bills/${safeBillId}`;
  try {
    await deleteDoc(doc(db, 'users', safeUid, 'bills', safeBillId));
  } catch (error) {
    handleFirestoreError(error, OperationType.DELETE, path);
  }
}

/**
 * Explicit user-triggered import of compact sample data (10 documents total)
 * matching our quota-efficiency guideline.
 */
export async function importSampleDataToFirestore(uid: string): Promise<{
  transactions: Transaction[];
  bills: Bill[];
}> {
  const safeUid = sanitizeId(uid);
  const sampleTx = SEED_TRANSACTIONS.filter((t) =>
    ['tx-inc-1', 'tx-03', 'tx-04', 'tx-05', 'tx-15', 'tx-19', 'tx-20'].includes(t.id)
  );
  const sampleBills = SEED_BILLS.slice(0, 3);

  try {
    const batch = writeBatch(db);

    for (const tx of sampleTx) {
      const ref = doc(db, 'users', safeUid, 'transactions', sanitizeId(tx.id));
      const payload: Record<string, unknown> = {
        ownerId: safeUid,
        title: tx.title.slice(0, FIELD_LIMITS.titleMax),
        amount: clampInt(tx.amount, 1, 10_000_000_000),
        type: tx.type,
        category: normalizeCategory(tx.category),
        date: normalizeDateIso(tx.date),
        createdAt: serverTimestamp(),
      };
      if (tx.note) payload.note = tx.note.slice(0, FIELD_LIMITS.noteMax);
      if (tx.photoPreset) payload.photoPreset = tx.photoPreset;
      if (tx.isBillPayment !== undefined) payload.isBillPayment = tx.isBillPayment;
      batch.set(ref, payload);
    }

    for (const bill of sampleBills) {
      const ref = doc(db, 'users', safeUid, 'bills', sanitizeId(bill.id));
      const payload: Record<string, unknown> = {
        ownerId: safeUid,
        title: bill.title.slice(0, FIELD_LIMITS.titleMax),
        amount: clampInt(bill.amount, 1, 10_000_000_000),
        dueDate: normalizeDateIso(bill.dueDate),
        category: normalizeCategory(bill.category),
        recurringMonthly: bill.recurringMonthly,
        isPaid: bill.isPaid,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (bill.note) payload.note = bill.note.slice(0, FIELD_LIMITS.noteMax);
      batch.set(ref, payload);
    }

    await batch.commit();
    return { transactions: sampleTx, bills: sampleBills };
  } catch (error) {
    handleFirestoreError(error, OperationType.WRITE, `users/${safeUid}`);
  }
}
