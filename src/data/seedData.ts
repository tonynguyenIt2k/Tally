import type {
  Bill,
  BudgetSettings,
  CategoryMeta,
  MoniiStoreState,
  Transaction,
  TransactionCategory,
} from '../types/monii';

export const CATEGORY_LIST: CategoryMeta[] = [
  { id: 'FOOD', label: 'Ăn uống', color: '#2F6F4E', softBg: '#E3F0E6' },
  { id: 'DRINK', label: 'Cà phê & Nước', color: '#B45309', softBg: '#FEF3C7' },
  { id: 'TRANSPORT', label: 'Di chuyển', color: '#1D4ED8', softBg: '#DBEAFE' },
  { id: 'SHOPPING', label: 'Mua sắm', color: '#BE185D', softBg: '#FCE7F3' },
  { id: 'HOUSING', label: 'Nhà cửa & Hóa đơn', color: '#DC2626', softBg: '#FEE2E2' },
  { id: 'ENTERTAINMENT', label: 'Giải trí', color: '#6D28D9', softBg: '#EDE9FE' },
  { id: 'HEALTH', label: 'Sức khỏe', color: '#0F766E', softBg: '#CCFBF1' },
  { id: 'SALARY', label: 'Lương', color: '#15803D', softBg: '#DCFCE7' },
  { id: 'BONUS', label: 'Thưởng & Phụ cấp', color: '#047857', softBg: '#D1FAE5' },
  { id: 'OTHER', label: 'Khác', color: '#475569', softBg: '#F1F5F9' },
];

export const CATEGORY_MAP: Record<TransactionCategory, CategoryMeta> = CATEGORY_LIST.reduce(
  (acc, item) => {
    acc[item.id] = item;
    return acc;
  },
  {} as Record<TransactionCategory, CategoryMeta>
);

export const DEFAULT_SETTINGS: BudgetSettings = {
  userName: 'Minh Anh',
  monthlyLimit: 20_000_000,
  thresholdLow: 100_000,
  thresholdHigh: 500_000,
  currency: '₫',
  darkMode: false,
};

/**
 * Seeded December 2026 transactions matching the reference MONii screenshot:
 * Income:  +20.000.000 ₫
 * Expense: -6.125.000 ₫
 * Available: 13.875.000 ₫ (31% of 20.000.000 ₫ monthly limit)
 * Photos: 5 meal entries (days 3, 4, 5, 15, 19)
 * Bill highlight: day 20 (4M rent)
 */
export const SEED_TRANSACTIONS: Transaction[] = [
  {
    id: 'tx-inc-1',
    title: 'Lương tháng 12',
    amount: 20_000_000,
    type: 'INCOME',
    category: 'SALARY',
    date: '2026-12-01',
    note: 'Chuyển khoản lương cố định',
    createdAt: 1764550800000,
  },
  { id: 'tx-01', title: 'Bánh mì ốp la', amount: 25_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-01', createdAt: 1764558000000 },
  { id: 'tx-02', title: 'Cơm trưa văn phòng', amount: 50_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-02', createdAt: 1764644400000 },
  { id: 'tx-03', title: 'Kimbap cuộn cá ngừ', amount: 50_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-03', note: 'Bữa trưa cùng đồng nghiệp', photoPreset: 'kimbap', createdAt: 1764730800000 },
  { id: 'tx-04', title: 'Mì cay & trà tắc', amount: 27_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-04', note: 'Quán quen gần công ty', photoPreset: 'noodle', createdAt: 1764817200000 },
  { id: 'tx-05', title: 'Phở bò tái nạm', amount: 30_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-05', note: 'Ăn sáng cuối tuần', photoPreset: 'pho', createdAt: 1764903600000 },
  { id: 'tx-06', title: 'Cà phê muối', amount: 30_000, type: 'EXPENSE', category: 'DRINK', date: '2026-12-06', createdAt: 1764990000000 },
  { id: 'tx-07', title: 'Xăng xe máy', amount: 75_000, type: 'EXPENSE', category: 'TRANSPORT', date: '2026-12-07', createdAt: 1765076400000 },
  { id: 'tx-08', title: 'Trà đá & bánh bao', amount: 20_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-08', createdAt: 1765162800000 },
  { id: 'tx-09', title: 'Đi siêu thị mini', amount: 100_000, type: 'EXPENSE', category: 'SHOPPING', date: '2026-12-09', createdAt: 1765249200000 },
  { id: 'tx-10', title: 'Mua áo khoác mùa đông', amount: 500_000, type: 'EXPENSE', category: 'SHOPPING', date: '2026-12-10', note: 'Đặt online freeship', createdAt: 1765335600000 },
  { id: 'tx-11', title: 'Gửi xe & nước suối', amount: 20_000, type: 'EXPENSE', category: 'TRANSPORT', date: '2026-12-11', createdAt: 1765422000000 },
  { id: 'tx-12', title: 'Ăn tối lẩu mini', amount: 100_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-12', createdAt: 1765508400000 },
  { id: 'tx-13', title: 'Xôi mặn sáng', amount: 25_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-13', createdAt: 1765594800000 },
  { id: 'tx-14', title: 'Sinh tố bơ', amount: 30_000, type: 'EXPENSE', category: 'DRINK', date: '2026-12-14', createdAt: 1765681200000 },
  { id: 'tx-15', title: 'Cơm tấm sườn bì chả', amount: 56_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-15', note: 'Thêm ốp la trứng đào', photoPreset: 'comtam', createdAt: 1765767600000 },
  { id: 'tx-16', title: 'Trà sữa ô long', amount: 60_000, type: 'EXPENSE', category: 'DRINK', date: '2026-12-16', createdAt: 1765854000000 },
  { id: 'tx-17', title: 'Sách kỹ năng Kotlin', amount: 100_000, type: 'EXPENSE', category: 'ENTERTAINMENT', date: '2026-12-17', createdAt: 1765940400000 },
  { id: 'tx-18', title: 'Khám răng định kỳ', amount: 160_000, type: 'EXPENSE', category: 'HEALTH', date: '2026-12-18', createdAt: 1766026800000 },
  { id: 'tx-19', title: 'Cơm cuộn rong biển', amount: 50_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-19', note: 'Tự làm mang theo', photoPreset: 'bento', createdAt: 1766113200000 },
  { id: 'tx-20', title: 'Tiền thuê nhà tháng 12', amount: 4_000_000, type: 'EXPENSE', category: 'HOUSING', date: '2026-12-20', note: 'Chuyển khoản chủ nhà', isBillPayment: true, createdAt: 1766199600000 },
  { id: 'tx-21', title: 'Cơm gà xối mỡ', amount: 63_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-21', createdAt: 1766286000000 },
  { id: 'tx-22', title: 'Phở cuốn & trà đào', amount: 58_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-22', createdAt: 1766372400000 },
  { id: 'tx-23', title: 'Grab đi làm trời mưa', amount: 69_000, type: 'EXPENSE', category: 'TRANSPORT', date: '2026-12-23', createdAt: 1766458800000 },
  { id: 'tx-24', title: 'Quà Noel bạn thân', amount: 125_000, type: 'EXPENSE', category: 'ENTERTAINMENT', date: '2026-12-24', createdAt: 1766545200000 },
  { id: 'tx-25', title: 'Gửi xe máy', amount: 5_000, type: 'EXPENSE', category: 'TRANSPORT', date: '2026-12-25', createdAt: 1766631600000 },
  { id: 'tx-26', title: 'Bún thịt nướng', amount: 50_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-26', createdAt: 1766718000000 },
  { id: 'tx-27', title: 'Mua trái cây tươi', amount: 89_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-27', createdAt: 1766804400000 },
  { id: 'tx-28', title: 'Đổ xăng & rửa xe', amount: 100_000, type: 'EXPENSE', category: 'TRANSPORT', date: '2026-12-28', createdAt: 1766890800000 },
  { id: 'tx-29', title: 'Cơm trưa & cà phê sữa', amount: 58_000, type: 'EXPENSE', category: 'FOOD', date: '2026-12-29', note: 'Ghi nhanh buổi trưa', createdAt: 1766977200000 },
];

export const SEED_BILLS: Bill[] = [
  {
    id: 'bill-rent',
    title: 'Tiền thuê nhà tháng 12',
    amount: 4_000_000,
    dueDate: '2026-12-20',
    category: 'HOUSING',
    recurringMonthly: true,
    isPaid: true,
    note: 'Phòng 402 · Thanh toán ngày 20 hàng tháng',
  },
  {
    id: 'bill-internet',
    title: 'Internet cáp quang FPT',
    amount: 250_000,
    dueDate: '2026-12-30',
    category: 'HOUSING',
    recurringMonthly: true,
    isPaid: false,
    note: 'Tự động gia hạn cuối tháng',
  },
  {
    id: 'bill-electric',
    title: 'Tiền điện & nước sinh hoạt',
    amount: 480_000,
    dueDate: '2026-12-31',
    category: 'HOUSING',
    recurringMonthly: true,
    isPaid: false,
    note: 'Chỉ số công tơ gửi qua Zalo',
  },
  {
    id: 'bill-cloud',
    title: 'Gói lưu trữ đám mây 200GB',
    amount: 69_000,
    dueDate: '2027-01-05',
    category: 'ENTERTAINMENT',
    recurringMonthly: true,
    isPaid: false,
    note: 'Sao lưu ảnh hóa đơn tự động',
  },
];

export const INITIAL_STORE: MoniiStoreState = {
  transactions: SEED_TRANSACTIONS,
  bills: SEED_BILLS,
  settings: DEFAULT_SETTINGS,
  lastSyncedAt: 1766996940000,
};

export function formatVnd(amount: number, currency = '₫'): string {
  const rounded = Math.round(Math.abs(amount));
  const formatted = rounded.toString().replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${formatted} ${currency}`;
}

export function formatCompactVnd(amount: number): string {
  const abs = Math.abs(amount);
  if (abs === 0) return '';
  if (abs >= 1_000_000) {
    const val = abs / 1_000_000;
    return `${Number.isInteger(val) ? val : val.toFixed(1).replace(/\.0$/, '')}M`;
  }
  if (abs >= 1_000) {
    const val = Math.round(abs / 1_000);
    return `${val}k`;
  }
  return `${abs}`;
}

export function toDateKey(year: number, monthIndex: number, day: number): string {
  const m = String(monthIndex + 1).padStart(2, '0');
  const d = String(day).padStart(2, '0');
  return `${year}-${m}-${d}`;
}

export function monthKey(year: number, monthIndex: number): string {
  return `${year}-${String(monthIndex + 1).padStart(2, '0')}`;
}

export function formatMonthLabel(year: number, monthIndex: number): string {
  return `Thg ${monthIndex + 1}, ${year}`;
}

export function formatDisplayDateVi(dateKey: string): string {
  const [y, m, d] = dateKey.split('-');
  return `${Number(d)}/${Number(m)}/${y}`;
}

/**
 * Simple Vietnamese natural-language parser for quick voice / text logging.
 * Examples:
 *  - "Ăn sáng bánh mì 35k"
 *  - "Cà phê sữa 45 nghìn"
 *  - "Nhận lương 18 triệu"
 *  - "Đổ xăng 100000"
 */
export function parseVietnameseExpense(input: string): {
  title: string;
  amount: number;
  type: 'EXPENSE' | 'INCOME';
  category: TransactionCategory;
} | null {
  const cleaned = input.trim();
  if (!cleaned) return null;

  const lower = cleaned.toLowerCase();
  const isIncome =
    lower.includes('lương') ||
    lower.includes('nhận') ||
    lower.includes('thưởng') ||
    lower.includes('thu ') ||
    lower.includes('hoàn tiền');

  const match = lower.match(/(\d+(?:[.,]\d+)?)\s*(tr|triệu|trieu|m|k|nghìn|nghin|ngàn|ngan|đ|vnd|d)?\b/);
  if (!match) return null;

  const num = parseFloat(match[1].replace(',', '.'));
  if (!Number.isFinite(num) || num <= 0) return null;

  const unit = match[2] || '';
  let amount = Math.round(num);
  if (unit === 'tr' || unit === 'triệu' || unit === 'trieu' || unit === 'm') {
    amount = Math.round(num * 1_000_000);
  } else if (unit === 'k' || unit === 'nghìn' || unit === 'nghin' || unit === 'ngàn' || unit === 'ngan') {
    amount = Math.round(num * 1_000);
  } else if (amount < 1_000) {
    amount = amount * 1_000;
  }

  let title = cleaned.replace(match[0], '').replace(/\s+/g, ' ').trim();
  if (!title) title = isIncome ? 'Khoản thu nhanh' : 'Chi tiêu nhanh';
  title = title.charAt(0).toUpperCase() + title.slice(1);

  let category: TransactionCategory = isIncome ? 'SALARY' : 'OTHER';
  if (isIncome && lower.includes('thưởng')) category = 'BONUS';
  else if (/ăn|phở|bún|cơm|bánh|lẩu|trưa|sáng|tối|đồ ăn/.test(lower)) category = 'FOOD';
  else if (/cà phê|cafe|trà|nước|sinh tố/.test(lower)) category = 'DRINK';
  else if (/xăng|grab|xe|taxi|gửi xe/.test(lower)) category = 'TRANSPORT';
  else if (/mua|áo|quần|siêu thị|shopee|lazada/.test(lower)) category = 'SHOPPING';
  else if (/nhà|điện|nước|internet|hóa đơn/.test(lower)) category = 'HOUSING';
  else if (/thuốc|khám|bệnh|nha khoa|gym/.test(lower)) category = 'HEALTH';
  else if (/phim|sách|game|nhạc|du lịch|quà/.test(lower)) category = 'ENTERTAINMENT';

  return {
    title,
    amount,
    type: isIncome ? 'INCOME' : 'EXPENSE',
    category,
  };
}
