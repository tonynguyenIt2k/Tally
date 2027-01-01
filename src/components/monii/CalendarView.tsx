import React, { useMemo } from 'react';
import {
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  CalendarCheck2,
  Camera,
  Check,
  FileText,
  Flame,
  Lightbulb,
  Wallet,
} from 'lucide-react';
import type { BalanceMode, Bill, BudgetSettings, Transaction } from '../../types/monii';
import {
  CATEGORY_MAP,
  formatCompactVnd,
  formatDisplayDateVi,
  formatVnd,
  monthKey,
  toDateKey,
} from '../../data/seedData';
import { MealPhotoArtwork, MoniiMascot } from './MoniiArtwork';
import { SponsoredAdBanner } from './VipSection';
import { useI18n } from '../../lib/i18n';

interface CalendarViewProps {
  year: number;
  monthIndex: number;
  selectedDay: number;
  transactions: Transaction[];
  bills: Bill[];
  settings: BudgetSettings;
  balanceMode: BalanceMode;
  onCycleBalanceMode: () => void;
  onSelectDay: (day: number) => void;
  onOpenGallery: () => void;
  onToggleBillPaid: (billId: string) => void;
  onOpenBillsTab: () => void;
  hasVipAccess?: boolean;
  onOpenVip?: () => void;
}

const WEEKDAYS_VI = ['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'];
const WEEKDAYS_EN = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

export function CalendarView({
  year,
  monthIndex,
  selectedDay,
  transactions,
  bills,
  settings,
  balanceMode,
  onCycleBalanceMode,
  onSelectDay,
  onOpenGallery,
  onToggleBillPaid,
  onOpenBillsTab,
  hasVipAccess = true,
  onOpenVip,
}: CalendarViewProps) {
  const { isEn, tr, catLabel, formatDate } = useI18n();
  const weekdays = isEn ? WEEKDAYS_EN : WEEKDAYS_VI;
  const activeMonth = monthKey(year, monthIndex);

  const monthData = useMemo(() => {
    const monthTxs = transactions.filter((t) => t.date.startsWith(activeMonth));
    const totalExpense = monthTxs
      .filter((t) => t.type === 'EXPENSE')
      .reduce((sum, t) => sum + t.amount, 0);
    const totalIncome = monthTxs
      .filter((t) => t.type === 'INCOME')
      .reduce((sum, t) => sum + t.amount, 0);

    const byDay = new Map<number, { expense: number; income: number; photo?: Transaction; hasBill: boolean; count: number }>();

    for (const tx of monthTxs) {
      const day = Number(tx.date.split('-')[2]);
      const current = byDay.get(day) || { expense: 0, income: 0, hasBill: false, count: 0 };
      if (tx.type === 'EXPENSE') current.expense += tx.amount;
      else current.income += tx.amount;
      if ((tx.photoPreset || tx.photoDataUrl) && !current.photo) current.photo = tx;
      if (tx.isBillPayment) current.hasBill = true;
      current.count += 1;
      byDay.set(day, current);
    }

    for (const bill of bills) {
      if (bill.dueDate.startsWith(activeMonth)) {
        const day = Number(bill.dueDate.split('-')[2]);
        const current = byDay.get(day) || { expense: 0, income: 0, hasBill: false, count: 0 };
        current.hasBill = true;
        byDay.set(day, current);
      }
    }

    const photoCount = monthTxs.filter((t) => t.photoPreset || t.photoDataUrl).length;

    return { totalExpense, totalIncome, byDay, photoCount };
  }, [transactions, bills, activeMonth]);

  const availableBalance = monthData.totalIncome - monthData.totalExpense;
  const remainingBudget = settings.monthlyLimit - monthData.totalExpense;
  const usagePct =
    settings.monthlyLimit > 0 ? Math.round((monthData.totalExpense / settings.monthlyLimit) * 100) : 0;

  const balanceConfig = useMemo(() => {
    if (balanceMode === 'REMAINING_BUDGET') {
      return { label: tr('HẠN MỨC CÒN LẠI', 'BUDGET LEFT'), value: remainingBudget };
    }
    if (balanceMode === 'NET_SAVING') {
      return { label: tr('TIẾT KIỆM THÁNG', 'MONTHLY SAVING'), value: Math.max(0, availableBalance) };
    }
    return { label: tr('KHẢ DỰNG THÁNG', 'AVAILABLE'), value: availableBalance };
  }, [balanceMode, availableBalance, remainingBudget, isEn]);

  const insightText = useMemo(() => {
    if (monthData.totalExpense === 0) {
      return tr('Chưa có chi tiêu trong tháng này. Bắt đầu ghi ngay!', 'No expenses yet this month. Start logging now!');
    }
    if (usagePct <= 40) {
      return tr(
        `Chi tiêu ở mức vừa phải. Đã dùng hết ${usagePct}% hạn mức...`,
        `Moderate spending. ${usagePct}% of monthly budget used...`
      );
    }
    if (usagePct <= 75) {
      return tr(
        `Cân đối tốt! Đã dùng ${usagePct}% hạn mức tháng này.`,
        `Well balanced! ${usagePct}% of monthly budget used.`
      );
    }
    if (usagePct <= 100) {
      return tr(
        `Sắp chạm hạn mức! Đã dùng ${usagePct}% ngân sách.`,
        `Close to budget limit! ${usagePct}% used.`
      );
    }
    return tr(
      `Đã vượt hạn mức (${usagePct}%). Hãy rà soát các khoản lớn.`,
      `Over budget (${usagePct}%). Review large expenses.`
    );
  }, [monthData.totalExpense, usagePct, isEn]);

  // Monday-first grid offset
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate();
  const jsFirstDay = new Date(year, monthIndex, 1).getDay(); // 0=Sun..6=Sat
  const leadingBlanks = (jsFirstDay + 6) % 7;

  const upcomingBills = useMemo(
    () =>
      [...bills]
        .filter((b) => !b.isPaid)
        .sort((a, b) => a.dueDate.localeCompare(b.dueDate))
        .slice(0, 3),
    [bills]
  );

  return (
    <div className="px-4 pb-28 space-y-4">
      {/* Hero Forest Green Balance Card */}
      <section className="relative overflow-hidden rounded-[26px] bg-gradient-to-br from-[#345443] via-[#2C4839] to-[#233A2E] text-white p-4 shadow-[0_14px_30px_-14px_rgba(35,58,46,0.55)]">
        {/* Subtle organic radial glow */}
        <div
          className="pointer-events-none absolute -right-6 -top-6 w-40 h-40 rounded-full bg-[#5C896E]/25 blur-2xl"
          aria-hidden="true"
        />

        <div className="relative z-10 flex items-start justify-between">
          <div className="flex-1 min-w-0 pr-24">
            <button
              type="button"
              onClick={onCycleBalanceMode}
              className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-white/15 hover:bg-white/22 active:scale-[0.98] transition text-[10px] font-bold tracking-[0.06em] uppercase text-[#EBF4EE] whitespace-nowrap cursor-pointer"
            >
              <Wallet className="w-3 h-3 shrink-0" />
              <span>{balanceConfig.label}</span>
              <ArrowLeftRight className="w-3 h-3 shrink-0 opacity-85" />
            </button>

            <div className="mt-3 flex items-baseline gap-1.5 tabular-nums">
              <span className="text-[28px] font-extrabold tracking-tight leading-none text-white">
                {balanceConfig.value < 0 ? '-' : ''}
                {formatVnd(balanceConfig.value, '')}
              </span>
              <span className="text-[20px] font-bold text-[#E6F1E9] underline decoration-2 underline-offset-4">
                {settings.currency}
              </span>
            </div>
          </div>

          <button
            type="button"
            onClick={onCycleBalanceMode}
            title={tr('Đổi chế độ hiển thị số dư', 'Switch balance display mode')}
            className="w-9 h-9 rounded-full bg-white/15 hover:bg-white/25 transition flex items-center justify-center shrink-0 cursor-pointer"
          >
            <Wallet className="w-4 h-4 text-[#E6F1E9]" />
          </button>
        </div>

        {/* Mascot overlapping bottom-right inside card */}
        <MoniiMascot className="pointer-events-none w-[124px] h-[118px] absolute -right-1 bottom-1 z-10 drop-shadow-md" />

        {/* Insight pill bar */}
        <div className="relative z-20 mt-4 inline-flex max-w-[92%] items-center gap-1.5 px-3 py-1.5 rounded-full bg-[#1C2F25]/70 backdrop-blur-sm border border-white/10">
          <Lightbulb className="w-3.5 h-3.5 text-[#F6D66E] shrink-0" />
          <span className="text-[11px] font-medium text-[#EEF5F0] truncate">
            {insightText}
          </span>
        </div>
      </section>

      {/* Section Header */}
      <div className="flex items-center justify-between px-0.5 pt-0.5">
        <div className="flex items-center gap-1.5 text-[#66796F] dark:text-[#9CB2A5]">
          <Flame className="w-4 h-4 text-[#E36B5D]" />
          <h2 className="text-[12px] font-bold tracking-[0.09em] uppercase">
            {tr('Lịch tài chính', 'Money calendar')}
          </h2>
        </div>

        <button
          type="button"
          onClick={onOpenGallery}
          className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white dark:bg-[#1D2823] border border-[#DCE5DC] dark:border-[#2E3F36] text-[12px] font-semibold text-[#2E6245] dark:text-[#9ED1B0] shadow-xs hover:bg-[#F1F6F1] dark:hover:bg-[#24322B] transition cursor-pointer whitespace-nowrap"
        >
          <Camera className="w-3.5 h-3.5" />
          <span>{monthData.photoCount} {tr('Ảnh', 'Photos')}</span>
        </button>
      </div>

      {/* Main Calendar Card */}
      <section className="rounded-[26px] bg-white dark:bg-[#1A2420] p-3.5 shadow-[0_12px_32px_-16px_rgba(40,65,52,0.16)] border border-[#EEF2EE] dark:border-[#283630]">
        {/* Expense & Income Summary Boxes */}
        <div className="grid grid-cols-2 gap-2.5 mb-3.5">
          <div className="rounded-[18px] bg-[#F7F9F8] dark:bg-[#222F29] px-3 py-2.5 border border-[#EDF2EE] dark:border-[#2D3E36]">
            <div className="flex items-center gap-1 text-[10px] font-bold tracking-[0.06em] uppercase text-[#66756D] dark:text-[#96ACA0]">
              <ArrowUpRight className="w-3.5 h-3.5 text-[#DC2626]" />
              <span>{tr('Chi', 'Expense')}</span>
            </div>
            <div className="mt-1 text-[15px] font-extrabold text-[#D92D20] dark:text-[#F97066] tabular-nums tracking-tight truncate">
              {monthData.totalExpense > 0 ? '-' : ''}
              {formatVnd(monthData.totalExpense, settings.currency)}
            </div>
          </div>

          <div className="rounded-[18px] bg-[#F7F9F8] dark:bg-[#222F29] px-3 py-2.5 border border-[#EDF2EE] dark:border-[#2D3E36]">
            <div className="flex items-center gap-1 text-[10px] font-bold tracking-[0.06em] uppercase text-[#66756D] dark:text-[#96ACA0]">
              <ArrowDownLeft className="w-3.5 h-3.5 text-[#16A34A]" />
              <span>{tr('Thu', 'Income')}</span>
            </div>
            <div className="mt-1 text-[15px] font-extrabold text-[#16A34A] dark:text-[#4ADE80] tabular-nums tracking-tight truncate">
              {monthData.totalIncome > 0 ? '+' : ''}
              {formatVnd(monthData.totalIncome, settings.currency)}
            </div>
          </div>
        </div>

        {/* Weekday Headers */}
        <div className="grid grid-cols-7 gap-1.5 mb-2">
          {weekdays.map((dayLabel) => (
            <div
              key={dayLabel}
              className="text-center text-[11px] font-bold text-[#7C8B83] dark:text-[#8CA296] py-0.5"
            >
              {dayLabel}
            </div>
          ))}
        </div>

        {/* 7-column Calendar Grid */}
        <div className="grid grid-cols-7 gap-1.5">
          {Array.from({ length: leadingBlanks }).map((_, idx) => (
            <div key={`blank-${idx}`} className="aspect-[1/1.03]" />
          ))}

          {Array.from({ length: daysInMonth }).map((_, idx) => {
            const day = idx + 1;
            const info = monthData.byDay.get(day);
            const expense = info?.expense ?? 0;
            const hasPhoto = Boolean(info?.photo);
            const isSelected = selectedDay === day;
            const isLow = expense > 0 && expense < settings.thresholdLow;
            const isMid = expense >= settings.thresholdLow && expense <= settings.thresholdHigh;
            const isHigh = expense > settings.thresholdHigh;

            let cellBg = 'bg-[#F2F4F7] dark:bg-[#232E29] text-[#5B6862] dark:text-[#90A399]';
            if (!hasPhoto) {
              if (isLow) {
                cellBg = 'bg-[#C9DFC7] dark:bg-[#2C4A38] text-[#1D3528] dark:text-[#E0F2E5]';
              } else if (isMid) {
                cellBg = 'bg-[#FFE2C9] dark:bg-[#573A26] text-[#4C2A10] dark:text-[#FDE4CF]';
              } else if (isHigh) {
                cellBg = 'bg-[#FFD6DF] dark:bg-[#5A2936] text-[#541827] dark:text-[#FFD8E2]';
              }
            }

            const dateStr = toDateKey(year, monthIndex, day);
            const compactAmt = formatCompactVnd(expense);

            return (
              <button
                key={dateStr}
                type="button"
                onClick={() => onSelectDay(day)}
                aria-label={tr(
                  `Ngày ${day}, chi tiêu ${formatVnd(expense, settings.currency)}`,
                  `Day ${day}, spent ${formatVnd(expense, settings.currency)}`
                )}
                className={`relative aspect-[1/1.03] w-full rounded-[13px] overflow-hidden transition-transform active:scale-[0.94] cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#31503F] ${
                  hasPhoto ? 'rounded-full shadow-xs' : cellBg
                } ${
                  isSelected
                    ? 'ring-[2.5px] ring-[#2C4A3B] dark:ring-[#9ED1B0] ring-offset-1 ring-offset-white dark:ring-offset-[#1A2420]'
                    : ''
                }`}
              >
                {hasPhoto && info?.photo ? (
                  <>
                    <MealPhotoArtwork
                      preset={info.photo.photoPreset}
                      dataUrl={info.photo.photoDataUrl}
                      alt={info.photo.title}
                      className="absolute inset-0 w-full h-full object-cover"
                    />
                    <div className="absolute inset-0 bg-gradient-to-t from-black/55 via-black/10 to-black/15" />
                    <span className="absolute bottom-1 left-1.5 text-[10px] font-bold text-white leading-none drop-shadow">
                      {day}
                    </span>
                    {compactAmt && (
                      <span className="absolute top-1 right-0.5 px-1.5 py-[1.5px] rounded-full bg-white/95 text-[#1E3B2B] text-[8.5px] font-extrabold leading-none shadow-sm tabular-nums">
                        {compactAmt}
                      </span>
                    )}
                  </>
                ) : (
                  <>
                    {expense > 0 ? (
                      <>
                        <div className="absolute top-1 left-1 right-1 flex items-center justify-end gap-0.5">
                          {info?.hasBill && (
                            <span className="w-3.5 h-3.5 rounded-[5px] bg-[#E3EBFF] dark:bg-[#2F3E6E] flex items-center justify-center shrink-0">
                              <FileText className="w-2 h-2 text-[#4F6AF5] dark:text-[#A5B4FC]" />
                            </span>
                          )}
                          <span className="px-1.5 py-[1.5px] rounded-full bg-white/95 dark:bg-[#131C18]/90 text-[8.5px] font-extrabold leading-none tabular-nums shadow-[0_1px_2px_rgba(0,0,0,0.08)]">
                            <span
                              className={
                                isHigh
                                  ? 'text-[#BE123C] dark:text-[#FDA4AF]'
                                  : isMid
                                  ? 'text-[#B45309] dark:text-[#FCD34D]'
                                  : 'text-[#204D34] dark:text-[#A7E0BA]'
                              }
                            >
                              {compactAmt}
                            </span>
                          </span>
                        </div>
                        <span className="absolute bottom-1 left-1.5 text-[10.5px] font-bold leading-none tabular-nums">
                          {day}
                        </span>
                      </>
                    ) : (
                      <div className="w-full h-full flex items-center justify-center text-[11px] font-semibold tabular-nums">
                        {day}
                      </div>
                    )}
                  </>
                )}
              </button>
            );
          })}
        </div>

        {/* Expense Level Legend */}
        <div className="mt-3.5 pt-2.5 border-t border-[#F0F4F0] dark:border-[#26342D] flex items-center justify-center gap-1.5 flex-wrap">
          <span className="text-[11px] font-medium text-[#6B7A72] dark:text-[#96ABA0] mr-0.5">
            {tr('Mức chi tiêu:', 'Spending level:')}
          </span>
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[#DCEBD9] dark:bg-[#284233] text-[#28543A] dark:text-[#A8DFBA] text-[10px] font-bold tabular-nums">
            <span className="w-1.5 h-1.5 rounded-full bg-[#3A7D52]" />
            &lt;{formatCompactVnd(settings.thresholdLow)}
          </span>
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[#FFE6CF] dark:bg-[#4F3523] text-[#B45309] dark:text-[#FCD34D] text-[10px] font-bold tabular-nums">
            <span className="w-1.5 h-1.5 rounded-full bg-[#D97706]" />
            {formatCompactVnd(settings.thresholdLow)}–{formatCompactVnd(settings.thresholdHigh)}
          </span>
          <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-[#FFDDE4] dark:bg-[#522734] text-[#BE123C] dark:text-[#FDA4AF] text-[10px] font-bold tabular-nums">
            <span className="w-1.5 h-1.5 rounded-full bg-[#E11D48]" />
            &gt;{formatCompactVnd(settings.thresholdHigh)}
          </span>
        </div>
      </section>

      {/* Upcoming Bills Section */}
      <section className="pt-1 space-y-2.5">
        <div className="flex items-center justify-between px-0.5">
          <div className="flex items-center gap-1.5 text-[#66796F] dark:text-[#9CB2A5]">
            <CalendarCheck2 className="w-4 h-4 text-[#4C78D4]" />
            <h2 className="text-[12px] font-bold tracking-[0.09em] uppercase">
              {tr('Hóa đơn sắp đến hạn', 'Upcoming bills')}
            </h2>
          </div>
          <button
            type="button"
            onClick={onOpenBillsTab}
            className="text-[11px] font-semibold text-[#315441] dark:text-[#9ED1B0] hover:underline cursor-pointer"
          >
            {tr('Xem tất cả', 'View all')}
          </button>
        </div>

        <div className="space-y-2">
          {upcomingBills.length === 0 ? (
            <div className="rounded-[20px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] px-4 py-4 text-center text-[12px] text-[#6B7A72] dark:text-[#96ABA0]">
              {tr('Tuyệt vời! Bạn đã thanh toán hết hóa đơn tháng này.', 'Great! All bills are paid for this month.')}
            </div>
          ) : (
            upcomingBills.map((bill) => {
              const cat = CATEGORY_MAP[bill.category];
              return (
                <div
                  key={bill.id}
                  className="rounded-[20px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] px-3.5 py-3 flex items-center justify-between gap-3 shadow-[0_6px_18px_-14px_rgba(35,58,46,0.22)]"
                >
                  <div className="min-w-0">
                    <p className="text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                      {bill.title}
                    </p>
                    <p className="text-[11px] text-[#73847B] dark:text-[#94AA9E] mt-0.5 tabular-nums">
                      {tr(`Hạn ${formatDisplayDateVi(bill.dueDate)}`, `Due ${formatDate(bill.dueDate)}`)} · {catLabel(bill.category, cat.label)}
                    </p>
                  </div>

                  <div className="flex items-center gap-2 shrink-0">
                    <span className="text-[13px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
                      {formatVnd(bill.amount, settings.currency)}
                    </span>
                    <button
                      type="button"
                      onClick={() => onToggleBillPaid(bill.id)}
                      title={tr('Đánh dấu đã thanh toán', 'Mark as paid')}
                      className="w-8 h-8 rounded-full border border-[#D4DFD5] dark:border-[#34463D] text-[#315441] dark:text-[#9ED1B0] hover:bg-[#315441] hover:text-white hover:border-[#315441] transition flex items-center justify-center cursor-pointer"
                    >
                      <Check className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              );
            })
          )}
        </div>
      </section>

      {!hasVipAccess && onOpenVip && (
        <SponsoredAdBanner onUpgradeClick={onOpenVip} />
      )}
    </div>
  );
}
