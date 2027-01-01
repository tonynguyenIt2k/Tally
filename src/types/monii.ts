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
export type MoniiTab = 'CALENDAR' | 'BILLS' | 'STATS' | 'PROFILE';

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

export type SubscriptionTier = 'FREE' | 'VIP_YEARLY';
export type SubscriptionSource = 'TRIAL' | 'PROMO' | 'ADMIN';
export type EntitlementStatus = 'VIP' | 'TRIAL' | 'EXPIRED';

export interface SubscriptionInfo {
  uid: string;
  tier: SubscriptionTier;
  vipUntilMs: number;
  trialEndsAtMs: number;
  source: SubscriptionSource;
  lastPromoCode?: string;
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

export const VIP_YEARLY_PRICE_VND = 89_000;
export const TRIAL_DURATION_DAYS = 3;
export const ADMIN_EMAIL = 'teahonglove2608@gmail.com';

