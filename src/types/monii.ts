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
