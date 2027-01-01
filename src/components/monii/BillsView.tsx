import React, { useMemo, useState } from 'react';
import { CalendarDays, Check, Plus, RefreshCw, Trash2 } from 'lucide-react';
import type { Bill, BudgetSettings, TransactionCategory } from '../../types/monii';
import { CATEGORY_LIST, CATEGORY_MAP, formatDisplayDateVi, formatVnd } from '../../data/seedData';
import { useI18n } from '../../lib/i18n';

interface BillsViewProps {
  bills: Bill[];
  settings: BudgetSettings;
  defaultDate: string;
  onAddBill: (bill: Omit<Bill, 'id' | 'isPaid'>) => void;
  onTogglePaid: (billId: string) => void;
  onDeleteBill: (billId: string) => void;
}

export function BillsView({
  bills,
  settings,
  defaultDate,
  onAddBill,
  onTogglePaid,
  onDeleteBill,
}: BillsViewProps) {
  const { tr, catLabel, formatDate, isEn } = useI18n();
  const [filter, setFilter] = useState<'ALL' | 'UNPAID' | 'PAID'>('ALL');
  const [showForm, setShowForm] = useState(false);
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [dueDate, setDueDate] = useState(defaultDate);
  const [category, setCategory] = useState<TransactionCategory>('HOUSING');
  const [recurring, setRecurring] = useState(true);

  const stats = useMemo(() => {
    const unpaid = bills.filter((b) => !b.isPaid).reduce((s, b) => s + b.amount, 0);
    const paid = bills.filter((b) => b.isPaid).reduce((s, b) => s + b.amount, 0);
    return { unpaid, paid, unpaidCount: bills.filter((b) => !b.isPaid).length };
  }, [bills]);

  const filtered = useMemo(() => {
    return [...bills]
      .filter((b) => {
        if (filter === 'UNPAID') return !b.isPaid;
        if (filter === 'PAID') return b.isPaid;
        return true;
      })
      .sort((a, b) => Number(a.isPaid) - Number(b.isPaid) || a.dueDate.localeCompare(b.dueDate));
  }, [bills, filter]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const numeric = Number(amount.replace(/[^\d]/g, ''));
    if (!title.trim() || !numeric) return;
    onAddBill({
      title: title.trim(),
      amount: numeric,
      dueDate,
      category,
      recurringMonthly: recurring,
      note: recurring ? tr('Định kỳ hàng tháng', 'Monthly recurring') : tr('Thanh toán một lần', 'One-time payment'),
    });
    setTitle('');
    setAmount('');
    setShowForm(false);
  };

  return (
    <div className="px-4 pb-28 space-y-4">
      {/* Summary Header Card */}
      <div className="rounded-[24px] bg-gradient-to-br from-[#345443] to-[#233A2E] text-white p-4 shadow-[0_12px_28px_-14px_rgba(35,58,46,0.5)]">
        <div className="flex items-center justify-between">
          <div>
            <p className="text-[10px] font-bold tracking-[0.08em] uppercase text-[#CFE3D5]">
              {tr(`Cần thanh toán (${stats.unpaidCount})`, `Amount due (${stats.unpaidCount})`)}
            </p>
            <p className="mt-1 text-[24px] font-extrabold tabular-nums">
              {formatVnd(stats.unpaid, settings.currency)}
            </p>
            <p className="text-[11px] text-[#BBD2C3] mt-1 tabular-nums">
              {tr('Đã trả trong kỳ:', 'Paid this cycle:')} {formatVnd(stats.paid, settings.currency)}
            </p>
          </div>

          <button
            type="button"
            onClick={() => setShowForm((v) => !v)}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-white text-[#233A2E] text-[12px] font-bold hover:bg-[#EAF3EB] transition cursor-pointer shrink-0"
          >
            <Plus className="w-4 h-4" />
            <span>{tr('Thêm', 'Add')}</span>
          </button>
        </div>
      </div>

      {/* Add Bill Inline Form */}
      {showForm && (
        <form
          onSubmit={handleSubmit}
          className="rounded-[22px] bg-white dark:bg-[#1A2420] border border-[#E2EAE3] dark:border-[#2B3A33] p-4 space-y-3"
        >
          <h3 className="text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
            {tr('Hóa đơn mới', 'New bill')}
          </h3>
          <input
            type="text"
            placeholder={tr('Tên hóa đơn (VD: Tiền điện, Internet...)', 'Bill name (e.g. Electricity, Internet...)')}
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            required
            className="w-full px-3.5 py-2.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] placeholder:text-[#84958C] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
          />
          <div className="grid grid-cols-2 gap-2.5">
            <input
              type="text"
              inputMode="numeric"
              placeholder={tr('Số tiền (VND)', 'Amount (VND)')}
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              required
              className="w-full px-3.5 py-2.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] placeholder:text-[#84958C] tabular-nums focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
            <input
              type="date"
              value={dueDate}
              onChange={(e) => setDueDate(e.target.value)}
              required
              className="w-full px-3 py-2.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
          </div>
          <div className="flex items-center justify-between gap-2">
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value as TransactionCategory)}
              className="px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            >
              {CATEGORY_LIST.filter((c) => c.id !== 'SALARY' && c.id !== 'BONUS').map((c) => (
                <option key={c.id} value={c.id}>
                  {catLabel(c.id, c.label)}
                </option>
              ))}
            </select>
            <label className="inline-flex items-center gap-1.5 text-[12px] text-[#4C5F55] dark:text-[#A5BAAF] cursor-pointer">
              <input
                type="checkbox"
                checked={recurring}
                onChange={(e) => setRecurring(e.target.checked)}
                className="accent-[#31503F] w-4 h-4 rounded"
              />
              {tr('Hàng tháng', 'Monthly')}
            </label>
          </div>
          <div className="flex justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => setShowForm(false)}
              className="px-3.5 py-2 rounded-xl text-[12px] font-semibold text-[#5C6F65] dark:text-[#9CB2A5] hover:bg-[#F2F5F2] dark:hover:bg-[#24322B] cursor-pointer"
            >
              {tr('Hủy', 'Cancel')}
            </button>
            <button
              type="submit"
              className="px-4 py-2 rounded-xl bg-[#2E4C3B] text-white text-[12px] font-bold hover:bg-[#233B2E] cursor-pointer"
            >
              {tr('Lưu hóa đơn', 'Save bill')}
            </button>
          </div>
        </form>
      )}

      {/* Segmented Filter */}
      <div className="flex items-center gap-1 p-1 rounded-2xl bg-[#EBF1EB] dark:bg-[#1A2420]">
        {([
          ['ALL', tr('Tất cả', 'All')],
          ['UNPAID', tr('Chưa trả', 'Unpaid')],
          ['PAID', tr('Đã trả', 'Paid')],
        ] as const).map(([key, label]) => (
          <button
            key={key}
            type="button"
            onClick={() => setFilter(key)}
            className={`flex-1 py-2 rounded-xl text-[12px] font-bold transition cursor-pointer ${
              filter === key
                ? 'bg-white dark:bg-[#293A32] text-[#244032] dark:text-[#E5F2EA] shadow-xs'
                : 'text-[#6A7D73] dark:text-[#8CA296]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {/* Bills List */}
      <div className="space-y-2.5">
        {filtered.length === 0 ? (
          <div className="rounded-[20px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-8 text-center text-[13px] text-[#73847B]">
            {tr('Không có hóa đơn nào trong mục này.', 'No bills found in this tab.')}
          </div>
        ) : (
          filtered.map((bill) => {
            const cat = CATEGORY_MAP[bill.category];
            return (
              <div
                key={bill.id}
                className={`rounded-[20px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-3.5 flex items-center justify-between gap-3 transition ${
                  bill.isPaid ? 'opacity-70' : ''
                }`}
              >
                <div className="flex items-start gap-3 min-w-0">
                  <button
                    type="button"
                    onClick={() => onTogglePaid(bill.id)}
                    aria-label={bill.isPaid ? tr('Đánh dấu chưa trả', 'Mark unpaid') : tr('Đánh dấu đã trả', 'Mark paid')}
                    className={`mt-0.5 w-9 h-9 rounded-full flex items-center justify-center shrink-0 transition cursor-pointer ${
                      bill.isPaid
                        ? 'bg-[#2E6245] text-white'
                        : 'bg-[#F0F5F0] dark:bg-[#24322B] text-[#5C7366] dark:text-[#98AEA2] hover:bg-[#DCE8DD]'
                    }`}
                  >
                    <Check className="w-4 h-4" />
                  </button>

                  <div className="min-w-0">
                    <p
                      className={`text-[13.5px] font-bold truncate ${
                        bill.isPaid
                          ? 'line-through text-[#6D7E75] dark:text-[#869B90]'
                          : 'text-[#1F3128] dark:text-[#E7F2EB]'
                      }`}
                    >
                      {bill.title}
                    </p>
                    <div className="mt-0.5 flex items-center gap-1.5 text-[11px] text-[#73847B] dark:text-[#94AA9E]">
                      <CalendarDays className="w-3 h-3 shrink-0" />
                      <span className="tabular-nums">{isEn ? formatDate(bill.dueDate) : formatDisplayDateVi(bill.dueDate)}</span>
                      <span>·</span>
                      <span>{catLabel(bill.category, cat.label)}</span>
                      {bill.recurringMonthly && (
                        <>
                          <span>·</span>
                          <RefreshCw className="w-2.5 h-2.5" />
                        </>
                      )}
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  <span className="text-[13.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
                    {formatVnd(bill.amount, settings.currency)}
                  </span>
                  <button
                    type="button"
                    onClick={() => onDeleteBill(bill.id)}
                    aria-label={tr('Xóa hóa đơn', 'Delete bill')}
                    className="p-1.5 rounded-full text-[#9AA8A0] hover:text-[#DC2626] hover:bg-[#FEE2E2] dark:hover:bg-[#492226] transition cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            );
          })
        )}
      </div>
    </div>
  );
}
