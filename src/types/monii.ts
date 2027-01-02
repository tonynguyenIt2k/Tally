export type TransactionType = 'EXPENSE' | 'INCOME';

export type TransactionCategory =
  | 'FOOD'
  | 'DRINK'
  | 'TRANSPORT'
  | 'SHOPPING'
  | 'HOUSING'
  | 'ENTERTAINMENT'
  | 'HEALTH'
  | 'SALARY'
  | 'BONUS'
  | 'OTHER';

export interface Transaction {
  id: string;
  title: string;
  amount: number; // Positive VND integer
  type: TransactionType;
  category: TransactionCategory;
  date: string; // YYYY-MM-DD
  note?: string;
  photoPreset?: 'kimbap' | 'noodle' | 'pho' | 'comtam' | 'bento';
  photoDataUrl?: string; // User uploaded photo
  isBillPayment?: boolean;
  createdAt: number;
}

export interface Bill {
  id: string;
  title: string;
  amount: number;
  dueDate: string; // YYYY-MM-DD
  category: TransactionCategory;
  recurringMonthly: boolean;
  isPaid: boolean;
  note?: string;
}

export interface BudgetSettings {
  userName: string;
  monthlyLimit: number;
  thresholdLow: number; // < 100k default
  thresholdHigh: number; // > 500k default
  currency: string;
  darkMode: boolean;
}

export type BalanceMode = 'AVAILABLE' | 'REMAINING_BUDGET' | 'NET_SAVING';
export type MoniiTab = 'CALENDAR' | 'BILLS' | 'STATS' | 'ADMIN' | 'PROFILE';

export interface CategoryMeta {
  id: TransactionCategory;
  label: string;
  color: string;
  softBg: string;
}

export interface MoniiStoreState {
  transactions: Transaction[];
  bills: Bill[];
  settings: BudgetSettings;
  lastSyncedAt: number | null;
}

export type SubscriptionTier = 'FREE' | 'VIP_MONTHLY' | 'VIP_YEARLY' | 'VIP_LIFETIME';
export type SubscriptionSource = 'TRIAL' | 'PROMO' | 'ADMIN' | 'BANK_TRANSFER';
export type EntitlementStatus = 'VIP' | 'TRIAL' | 'EXPIRED';
export type PaymentPlanTier = 'VIP_MONTHLY' | 'VIP_LIFETIME';
export type PaymentOrderStatus = 'PENDING' | 'PAID' | 'REJECTED';

export interface SubscriptionInfo {
  uid: string;
  tier: SubscriptionTier;
  vipUntilMs: number;
  trialEndsAtMs: number;
  source: SubscriptionSource;
  lastPromoCode?: string;
  isLocked?: boolean;
  lockReason?: string;
  lockedUntilMs?: number;
  isPermanentLock?: boolean;
  lastDeviceId?: string;
  trialEligible?: boolean;
}

export interface AdminManagedUser {
  uid: string;
  userName: string;
  email: string;
  monthlyLimit: number;
  createdAtMs: number;
  subscription: SubscriptionInfo | null;
}

export interface PromoCodeInfo {
  code: string;
  planTier: 'VIP_YEARLY';
  durationDays: number;
  maxUses: number;
  usedCount: number;
  active: boolean;
  expiresAtMs: number;
  note?: string;
  createdBy: string;
}

export interface BillingConfig {
  bankCode: string;
  bankName: string;
  accountNumber: string;
  accountName: string;
  transferPrefix: string;
  autoApproveEnabled: boolean;
  updatedBy?: string;
  updatedAtMs?: number;
}

export interface PaymentOrderInfo {
  orderId: string;
  uid: string;
  userName: string;
  userEmail: string;
  planTier: PaymentPlanTier;
  amountVnd: number;
  durationDays: number;
  transferCode: string;
  status: PaymentOrderStatus;
  bankRefNote?: string;
  approvedBy?: string;
  approvedAtMs?: number;
  createdAtMs: number;
}

export interface VietQrBankOption {
  code: string;
  name: string;
}

export const VIETQR_BANKS: VietQrBankOption[] = [
  { code: 'MB', name: 'MB Bank' },
  { code: 'VCB', name: 'Vietcombank' },
  { code: 'TCB', name: 'Techcombank' },
  { code: 'BIDV', name: 'BIDV' },
  { code: 'ICB', name: 'VietinBank' },
  { code: 'ACB', name: 'ACB' },
  { code: 'TPB', name: 'TPBank' },
  { code: 'VPB', name: 'VPBank' },
  { code: 'STB', name: 'Sacombank' },
  { code: 'VBA', name: 'Agribank' },
  { code: 'MSB', name: 'MSB' },
  { code: 'OCB', name: 'OCB' },
  { code: 'VIB', name: 'VIB' },
  { code: 'HDB', name: 'HDBank' },
  { code: 'SHB', name: 'SHB' },
  { code: 'CAKE', name: 'Cake by VPBank' },
  { code: 'TIMO', name: 'Timo' },
];

export const VIP_MONTHLY_PRICE_VND = 89_000;
export const VIP_YEARLY_PRICE_VND = 89_000;
export const VIP_LIFETIME_PRICE_VND = 299_000;
export const VIP_LIFETIME_SENTINEL_MS = Date.UTC(2099, 11, 31, 23, 59, 59);
export const TRIAL_DURATION_DAYS = 3;
export const ADMIN_EMAIL = 'hungboa5075@gmail.com';
export const PUBLIC_APP_URL =
  'https://ais-pre-iubv3ar442azkytudgnehm-928098287051.asia-southeast1.run.app';

