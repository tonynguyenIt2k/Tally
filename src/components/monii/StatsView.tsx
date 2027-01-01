import React, { useMemo } from 'react';
import { TrendingDown, TrendingUp } from 'lucide-react';
import type { BudgetSettings, Transaction } from '../../types/monii';
import { CATEGORY_MAP, formatCompactVnd, formatVnd, monthKey } from '../../data/seedData';
import { useI18n } from '../../lib/i18n';

interface StatsViewProps {
  year: number;
  monthIndex: number;
  transactions: Transaction[];
  settings: BudgetSettings;
}

export function StatsView({ year, monthIndex, transactions, settings }: StatsViewProps) {
  const { tr, catLabel, isEn } = useI18n();
  const activeMonth = monthKey(year, monthIndex);

  const analysis = useMemo(() => {
    const monthTxs = transactions.filter((t) => t.date.startsWith(activeMonth));
    const expenses = monthTxs.filter((t) => t.type === 'EXPENSE');
    const totalExpense = expenses.reduce((s, t) => s + t.amount, 0);
    const totalIncome = monthTxs
      .filter((t) => t.type === 'INCOME')
      .reduce((s, t) => s + t.amount, 0);

    const catTotals = new Map<string, number>();
    const dayTotals = new Map<number, number>();
    for (const tx of expenses) {
      catTotals.set(tx.category, (catTotals.get(tx.category) || 0) + tx.amount);
      const d = Number(tx.date.split('-')[2]);
      dayTotals.set(d, (dayTotals.get(d) || 0) + tx.amount);
    }

    const categories = Array.from(catTotals.entries())
      .map(([catId, amount]) => {
        const meta = CATEGORY_MAP[catId as keyof typeof CATEGORY_MAP] || CATEGORY_MAP.OTHER;
        return {
          id: catId,
          label: catLabel(meta.id, meta.label),
          color: meta.color,
          amount,
          pct: totalExpense > 0 ? Math.round((amount / totalExpense) * 100) : 0,
        };
      })
      .sort((a, b) => b.amount - a.amount);

    const topDays = Array.from(dayTotals.entries())
      .map(([day, amount]) => ({ day, amount }))
      .sort((a, b) => b.amount - a.amount)
      .slice(0, 5);

    const maxDay = topDays[0]?.amount || 1;
    const avgPerDay = expenses.length > 0 ? totalExpense / Math.max(1, dayTotals.size) : 0;

    return { totalExpense, totalIncome, categories, topDays, maxDay, avgPerDay };
  }, [transactions, activeMonth, isEn]);

  // SVG Donut math
  const radius = 52;
  const circumference = 2 * Math.PI * radius;
  let offsetAcc = 0;

  return (
    <div className="px-4 pb-28 space-y-4">
      {/* KPI Duo */}
      <div className="grid grid-cols-2 gap-3">
        <div className="rounded-[22px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-3.5">
          <div className="flex items-center gap-1.5 text-[11px] font-bold text-[#6A7B72] dark:text-[#94AA9E]">
            <TrendingDown className="w-3.5 h-3.5 text-[#D92D20]" />
            <span>{tr('Tổng chi tiêu', 'Total spent')}</span>
          </div>
          <p className="mt-1.5 text-[17px] font-extrabold text-[#D92D20] dark:text-[#F97066] tabular-nums">
            {formatVnd(analysis.totalExpense, settings.currency)}
          </p>
          <p className="mt-1 text-[10.5px] text-[#788A81] dark:text-[#8CA296] tabular-nums">
            {tr(`TB ${formatCompactVnd(analysis.avgPerDay)} / ngày có chi`, `Avg ${formatCompactVnd(analysis.avgPerDay)} / active day`)}
          </p>
        </div>

        <div className="rounded-[22px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-3.5">
          <div className="flex items-center gap-1.5 text-[11px] font-bold text-[#6A7B72] dark:text-[#94AA9E]">
            <TrendingUp className="w-3.5 h-3.5 text-[#16A34A]" />
            <span>{tr('Tổng thu nhập', 'Total income')}</span>
          </div>
          <p className="mt-1.5 text-[17px] font-extrabold text-[#16A34A] dark:text-[#4ADE80] tabular-nums">
            {formatVnd(analysis.totalIncome, settings.currency)}
          </p>
          <p className="mt-1 text-[10.5px] text-[#788A81] dark:text-[#8CA296] tabular-nums">
            {tr('Tiết kiệm', 'Saved')}{' '}
            {analysis.totalIncome > 0
              ? `${Math.max(
                  0,
                  Math.round(
                    ((analysis.totalIncome - analysis.totalExpense) / analysis.totalIncome) * 100
                  )
                )}%`
              : '0%'}
          </p>
        </div>
      </div>

      {/* Category Donut Breakdown */}
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4">
        <h3 className="text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          {tr('Cơ cấu chi theo danh mục', 'Spending by category')}
        </h3>

        {analysis.categories.length === 0 ? (
          <p className="py-8 text-center text-[12px] text-[#7A8C83]">
            {tr('Chưa có dữ liệu chi tiêu tháng này.', 'No spending data for this month yet.')}
          </p>
        ) : (
          <div className="mt-3 flex items-center gap-4">
            <div className="relative w-[132px] h-[132px] shrink-0">
              <svg viewBox="0 0 132 132" className="w-full h-full -rotate-90">
                <circle
                  cx="66"
                  cy="66"
                  r={radius}
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="16"
                  className="text-[#EEF3EE] dark:text-[#25332C]"
                />
                {analysis.categories.map((cat) => {
                  const ratio = analysis.totalExpense > 0 ? cat.amount / analysis.totalExpense : 0;
                  const dash = ratio * circumference;
                  const dashOffset = -offsetAcc;
                  offsetAcc += dash;
                  return (
                    <circle
                      key={cat.id}
                      cx="66"
                      cy="66"
                      r={radius}
                      fill="none"
                      stroke={cat.color}
                      strokeWidth="16"
                      strokeDasharray={`${dash} ${circumference - dash}`}
                      strokeDashoffset={dashOffset}
                    />
                  );
                })}
              </svg>
              <div className="absolute inset-0 flex flex-col items-center justify-center text-center">
                <span className="text-[10px] font-semibold text-[#7A8C83] dark:text-[#94AA9E]">
                  {tr('Tổng chi', 'Total')}
                </span>
                <span className="text-[15px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
                  {formatCompactVnd(analysis.totalExpense)}
                </span>
              </div>
            </div>

            <div className="flex-1 min-w-0 space-y-2">
              {analysis.categories.slice(0, 5).map((cat) => (
                <div key={cat.id} className="flex items-center justify-between gap-2 text-[12px]">
                  <div className="flex items-center gap-2 min-w-0">
                    <span
                      className="w-2.5 h-2.5 rounded-full shrink-0"
                      style={{ backgroundColor: cat.color }}
                    />
                    <span className="text-[#31443A] dark:text-[#D9E7DF] truncate">
                      {cat.label}
                    </span>
                  </div>
                  <span className="font-bold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums shrink-0">
                    {cat.pct}%
                  </span>
                </div>
              ))}
            </div>
          </div>
        )}
      </section>

      {/* Top Spending Days */}
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4 space-y-3">
        <h3 className="text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          {tr('Top ngày chi tiêu cao nhất', 'Top spending days')}
        </h3>
        {analysis.topDays.length === 0 ? (
          <p className="py-4 text-center text-[12px] text-[#7A8C83]">{tr('Không có dữ liệu.', 'No data.')}</p>
        ) : (
          <div className="space-y-2.5">
            {analysis.topDays.map((item) => {
              const widthPct = Math.max(8, Math.round((item.amount / analysis.maxDay) * 100));
              return (
                <div key={item.day} className="space-y-1">
                  <div className="flex items-center justify-between text-[12px]">
                    <span className="font-semibold text-[#31443A] dark:text-[#D9E7DF] tabular-nums">
                      {tr(`Ngày ${item.day}/${monthIndex + 1}`, `${monthIndex + 1}/${item.day}`)}
                    </span>
                    <span className="font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
                      {formatVnd(item.amount, settings.currency)}
                    </span>
                  </div>
                  <div className="h-2 rounded-full bg-[#EDF3EE] dark:bg-[#25332C] overflow-hidden">
                    <div
                      className="h-full rounded-full bg-[#3A6B4E] dark:bg-[#6AB084]"
                      style={{ width: `${widthPct}%` }}
                    />
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}
