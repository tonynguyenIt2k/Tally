import React, { useEffect, useMemo, useState } from 'react';
import {
  Calendar,
  Camera,
  ChevronLeft,
  ChevronRight,
  FileText,
  Mic,
  Moon,
  PieChart,
  Sun,
  User,
} from 'lucide-react';
import type {
  BalanceMode,
  Bill,
  BudgetSettings,
  MoniiStoreState,
  MoniiTab,
  Transaction,
} from '../../types/monii';
import {
  INITIAL_STORE,
  formatMonthLabel,
  monthKey,
  toDateKey,
} from '../../data/seedData';
import { MoniiLogo } from './MoniiArtwork';
import { CalendarView } from './CalendarView';
import { BillsView } from './BillsView';
import { StatsView } from './StatsView';
import { ProfileView } from './ProfileView';
import {
  AddTransactionSheet,
  DayDetailSheet,
  PhotoGallerySheet,
  VoiceEntrySheet,
} from './MoniiModals';

const STORAGE_KEY = 'tally-money-calendar-v1';
const LEGACY_STORAGE_KEYS = [
  'verdant-money-calendar-v1',
  'anchi-money-calendar-v1',
  'monii-money-calendar-v1',
];

function loadStore(): MoniiStoreState {
  try {
    const raw =
      localStorage.getItem(STORAGE_KEY) ??
      LEGACY_STORAGE_KEYS.map((k) => localStorage.getItem(k)).find(Boolean) ??
      null;
    if (!raw) return INITIAL_STORE;
    const parsed = JSON.parse(raw) as MoniiStoreState;
    if (!Array.isArray(parsed.transactions) || !Array.isArray(parsed.bills) || !parsed.settings) {
      return INITIAL_STORE;
    }
    return parsed;
  } catch {
    return INITIAL_STORE;
  }
}

export function MoniiApp() {
  const [store, setStore] = useState<MoniiStoreState>(() => loadStore());
  const [year, setYear] = useState(2026);
  const [monthIndex, setMonthIndex] = useState(11); // December (0-indexed)
  const [selectedDay, setSelectedDay] = useState(29);
  const [tab, setTab] = useState<MoniiTab>('CALENDAR');
  const [balanceMode, setBalanceMode] = useState<BalanceMode>('AVAILABLE');

  // Bottom sheets
  const [detailDateKey, setDetailDateKey] = useState<string | null>(null);
  const [addSheetState, setAddSheetState] = useState<{ dateKey: string; photoMode?: boolean } | null>(
    null
  );
  const [showVoiceSheet, setShowVoiceSheet] = useState(false);
  const [showGallerySheet, setShowGallerySheet] = useState(false);

  // Persist to localStorage (mirrors offline-first Room DB)
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
    } catch {
      // Ignore storage quota issues with large uploaded photos
    }
  }, [store]);

  const activeMonth = monthKey(year, monthIndex);
  const monthTransactions = useMemo(
    () => store.transactions.filter((t) => t.date.startsWith(activeMonth)),
    [store.transactions, activeMonth]
  );

  const selectedDateKey = toDateKey(
    year,
    monthIndex,
    Math.min(selectedDay, new Date(year, monthIndex + 1, 0).getDate())
  );

  const shiftMonth = (delta: number) => {
    const next = new Date(year, monthIndex + delta, 1);
    setYear(next.getFullYear());
    setMonthIndex(next.getMonth());
    setSelectedDay(1);
  };

  const handleCycleBalance = () => {
    setBalanceMode((prev) =>
      prev === 'AVAILABLE'
        ? 'REMAINING_BUDGET'
        : prev === 'REMAINING_BUDGET'
        ? 'NET_SAVING'
        : 'AVAILABLE'
    );
  };

  const handleAddTransaction = (tx: Omit<Transaction, 'id' | 'createdAt'>) => {
    const newTx: Transaction = {
      ...tx,
      id: `tx-${Date.now()}`,
      createdAt: Date.now(),
    };
    setStore((prev) => ({
      ...prev,
      transactions: [newTx, ...prev.transactions],
    }));
    const [y, m, d] = tx.date.split('-').map(Number);
    setYear(y);
    setMonthIndex(m - 1);
    setSelectedDay(d);
  };

  const handleDeleteTransaction = (id: string) => {
    setStore((prev) => ({
      ...prev,
      transactions: prev.transactions.filter((t) => t.id !== id),
    }));
  };

  const handleAddBill = (bill: Omit<Bill, 'id' | 'isPaid'>) => {
    const newBill: Bill = {
      ...bill,
      id: `bill-${Date.now()}`,
      isPaid: false,
    };
    setStore((prev) => ({ ...prev, bills: [newBill, ...prev.bills] }));
  };

  const handleToggleBillPaid = (billId: string) => {
    setStore((prev) => {
      const target = prev.bills.find((b) => b.id === billId);
      if (!target) return prev;
      const nextPaid = !target.isPaid;
      const bills = prev.bills.map((b) => (b.id === billId ? { ...b, isPaid: nextPaid } : b));

      // When marking paid, optionally add matching expense if not already present for same day/title
      let transactions = prev.transactions;
      if (nextPaid) {
        const exists = prev.transactions.some(
          (t) => t.isBillPayment && t.title === target.title && t.date === target.dueDate
        );
        if (!exists) {
          transactions = [
            {
              id: `tx-bill-${Date.now()}`,
              title: target.title,
              amount: target.amount,
              type: 'EXPENSE',
              category: target.category,
              date: target.dueDate,
              note: 'Thanh toán hóa đơn',
              isBillPayment: true,
              createdAt: Date.now(),
            },
            ...prev.transactions,
          ];
        }
      }

      return { ...prev, bills, transactions };
    });
  };

  const handleDeleteBill = (billId: string) => {
    setStore((prev) => ({
      ...prev,
      bills: prev.bills.filter((b) => b.id !== billId),
    }));
  };

  const handleUpdateSettings = (patch: Partial<BudgetSettings>) => {
    setStore((prev) => ({
      ...prev,
      settings: { ...prev.settings, ...patch },
    }));
  };

  const handleSyncNow = () => {
    setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() }));
  };

  const handleResetSeed = () => {
    setStore(INITIAL_STORE);
    setYear(2026);
    setMonthIndex(11);
    setSelectedDay(29);
    setTab('CALENDAR');
  };

  const navItems: Array<{ id: MoniiTab; label: string; icon: React.ComponentType<{ className?: string }> }> = [
    { id: 'CALENDAR', label: 'Lịch', icon: Calendar },
    { id: 'BILLS', label: 'Hóa đơn', icon: FileText },
    { id: 'STATS', label: 'Thống kê', icon: PieChart },
    { id: 'PROFILE', label: 'Cá nhân', icon: User },
  ];

  const isDark = store.settings.darkMode;

  return (
    <div className={isDark ? 'dark' : ''}>
      <div className="relative w-full h-[760px] max-h-[calc(100vh-110px)] min-h-[600px] lg:h-[790px] lg:max-h-[820px] rounded-[36px] bg-[#F7FAF7] dark:bg-[#111815] text-[#1D2F26] dark:text-[#E7F2EB] overflow-hidden shadow-[0_28px_70px_-24px_rgba(24,42,33,0.35)] border-[6px] border-[#1F2D26] dark:border-[#2C3E35] flex flex-col">
        {/* Subtle Phone Status Bar */}
        <div className="px-6 pt-2.5 pb-1 flex items-center justify-between text-[11px] font-bold text-[#1C2822] dark:text-[#D5E4DB] shrink-0 select-none">
          <span className="tabular-nums">15:29</span>
          <div className="w-20 h-4 rounded-full bg-[#1C2722]/90 dark:bg-black/70" aria-hidden="true" />
          <div className="flex items-center gap-1.5 text-[10px]">
            <span>4G</span>
            <span className="px-1.5 py-[1px] rounded bg-[#F5D94E] text-[#1D2822] font-extrabold tabular-nums">
              43
            </span>
          </div>
        </div>

        {/* App Top Header */}
        <header className="px-4 py-2.5 flex items-center justify-between gap-2 shrink-0">
          <MoniiLogo />

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => handleUpdateSettings({ darkMode: !isDark })}
              aria-label="Chuyển giao diện sáng tối"
              className="w-9 h-9 rounded-full bg-white dark:bg-[#1D2823] border border-[#E6EFE6] dark:border-[#2D3E36] shadow-xs flex items-center justify-center text-[#2B4337] dark:text-[#E2EFE6] hover:bg-[#EFF5EF] dark:hover:bg-[#25332C] transition cursor-pointer shrink-0"
            >
              {isDark ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            </button>

            <div className="inline-flex items-center gap-1 px-1.5 py-1 rounded-full bg-white dark:bg-[#1D2823] border border-[#E6EFE6] dark:border-[#2D3E36] shadow-xs">
              <button
                type="button"
                onClick={() => shiftMonth(-1)}
                aria-label="Tháng trước"
                className="w-6.5 h-6.5 rounded-full bg-[#DFEBDD] dark:bg-[#2B4235] text-[#2B4A38] dark:text-[#B9E2C4] flex items-center justify-center hover:brightness-95 transition cursor-pointer"
              >
                <ChevronLeft className="w-3.5 h-3.5" />
              </button>
              <span className="px-1.5 text-[12px] font-bold text-[#243B2E] dark:text-[#E5F2EA] tabular-nums whitespace-nowrap">
                {formatMonthLabel(year, monthIndex)}
              </span>
              <button
                type="button"
                onClick={() => shiftMonth(1)}
                aria-label="Tháng sau"
                className="w-6.5 h-6.5 rounded-full bg-[#DFEBDD] dark:bg-[#2B4235] text-[#2B4A38] dark:text-[#B9E2C4] flex items-center justify-center hover:brightness-95 transition cursor-pointer"
              >
                <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        </header>

        {/* Scrollable Screen Body */}
        <main className="flex-1 overflow-y-auto soft-scroll pt-1">
          {tab === 'CALENDAR' && (
            <CalendarView
              year={year}
              monthIndex={monthIndex}
              selectedDay={selectedDay}
              transactions={store.transactions}
              bills={store.bills}
              settings={store.settings}
              balanceMode={balanceMode}
              onCycleBalanceMode={handleCycleBalance}
              onSelectDay={(day) => {
                setSelectedDay(day);
                setDetailDateKey(toDateKey(year, monthIndex, day));
              }}
              onOpenGallery={() => setShowGallerySheet(true)}
              onToggleBillPaid={handleToggleBillPaid}
              onOpenBillsTab={() => setTab('BILLS')}
            />
          )}

          {tab === 'BILLS' && (
            <BillsView
              bills={store.bills}
              settings={store.settings}
              defaultDate={selectedDateKey}
              onAddBill={handleAddBill}
              onTogglePaid={handleToggleBillPaid}
              onDeleteBill={handleDeleteBill}
            />
          )}

          {tab === 'STATS' && (
            <StatsView
              year={year}
              monthIndex={monthIndex}
              transactions={store.transactions}
              settings={store.settings}
            />
          )}

          {tab === 'PROFILE' && (
            <ProfileView
              settings={store.settings}
              transactions={store.transactions}
              lastSyncedAt={store.lastSyncedAt}
              onUpdateSettings={handleUpdateSettings}
              onSyncNow={handleSyncNow}
              onResetSeed={handleResetSeed}
            />
          )}
        </main>

        {/* Floating Dual Quick-Add Buttons (Camera & Mic) */}
        <div className="absolute right-3.5 bottom-[84px] z-30 flex flex-col gap-2.5">
          <button
            type="button"
            onClick={() => setAddSheetState({ dateKey: selectedDateKey, photoMode: true })}
            title="Chụp ảnh hóa đơn / bữa ăn"
            aria-label="Ghi nhanh kèm ảnh"
            className="w-12 h-12 rounded-full bg-[#365443] hover:bg-[#294234] text-white shadow-[0_10px_22px_-6px_rgba(32,56,43,0.65)] ring-4 ring-[#F7FAF7]/80 dark:ring-[#111815]/80 flex items-center justify-center transition active:scale-95 cursor-pointer"
          >
            <Camera className="w-5 h-5" />
          </button>

          <button
            type="button"
            onClick={() => setShowVoiceSheet(true)}
            title="Ghi nhanh bằng giọng nói"
            aria-label="Ghi nhanh bằng giọng nói"
            className="w-12 h-12 rounded-full bg-[#365443] hover:bg-[#294234] text-white shadow-[0_10px_22px_-6px_rgba(32,56,43,0.65)] ring-4 ring-[#F7FAF7]/80 dark:ring-[#111815]/80 flex items-center justify-center transition active:scale-95 cursor-pointer"
          >
            <Mic className="w-5 h-5" />
          </button>
        </div>

        {/* Floating Pill Bottom Navigation Bar */}
        <nav
          aria-label="Điều hướng chính"
          className="absolute bottom-3 left-3 right-3 z-30 h-[62px] rounded-full bg-white/92 dark:bg-[#19231F]/92 backdrop-blur-md border border-[#E6EFE6] dark:border-[#2B3B33] shadow-[0_14px_30px_-10px_rgba(24,42,33,0.22)] px-2 grid grid-cols-4 items-center"
        >
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = tab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setTab(item.id)}
                className={`h-[46px] rounded-full flex flex-col items-center justify-center gap-0.5 transition cursor-pointer ${
                  active
                    ? 'bg-[#D3E2D2] dark:bg-[#2B4736] text-[#1E3B2B] dark:text-[#D5F0DD]'
                    : 'text-[#66766E] dark:text-[#8CA296] hover:text-[#2B4A38] dark:hover:text-[#D0E7D7]'
                }`}
              >
                <Icon className="w-[18px] h-[18px]" />
                <span className="text-[10.5px] font-bold leading-none whitespace-nowrap">
                  {item.label}
                </span>
              </button>
            );
          })}
        </nav>

        {/* Modals / Bottom Sheets */}
        {detailDateKey && (
          <DayDetailSheet
            dateKey={detailDateKey}
            transactions={store.transactions}
            settings={store.settings}
            onClose={() => setDetailDateKey(null)}
            onDeleteTx={handleDeleteTransaction}
            onAddForDay={(dk) => {
              setDetailDateKey(null);
              setAddSheetState({ dateKey: dk });
            }}
          />
        )}

        {addSheetState && (
          <AddTransactionSheet
            defaultDate={addSheetState.dateKey}
            openPhotoPickerInitially={addSheetState.photoMode}
            onClose={() => setAddSheetState(null)}
            onSave={handleAddTransaction}
          />
        )}

        {showVoiceSheet && (
          <VoiceEntrySheet
            defaultDate={selectedDateKey}
            settings={store.settings}
            onClose={() => setShowVoiceSheet(false)}
            onSave={handleAddTransaction}
          />
        )}

        {showGallerySheet && (
          <PhotoGallerySheet
            monthLabel={formatMonthLabel(year, monthIndex)}
            transactions={monthTransactions}
            settings={store.settings}
            onClose={() => setShowGallerySheet(false)}
            onSelectDate={(dk) => {
              setShowGallerySheet(false);
              setSelectedDay(Number(dk.split('-')[2]));
              setDetailDateKey(dk);
            }}
          />
        )}
      </div>
    </div>
  );
}
