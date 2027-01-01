import React, { useEffect, useState } from 'react';
import {
  CheckCircle2,
  Cloud,
  Download,
  Globe,
  HelpCircle,
  LogOut,
  Moon,
  RefreshCw,
  RotateCcw,
  Save,
  ShieldAlert,
  Sun,
} from 'lucide-react';
import type {
  AdminManagedUser,
  BillingConfig,
  BudgetSettings,
  PaymentOrderInfo,
  PaymentPlanTier,
  PromoCodeInfo,
  SubscriptionInfo,
  Transaction,
} from '../../types/monii';
import { formatVnd } from '../../data/seedData';
import { VipSection } from './VipSection';
import { useI18n } from '../../lib/i18n';

interface ProfileViewProps {
  settings: BudgetSettings;
  userEmail?: string;
  authProvider?: 'google' | 'password' | 'guest';
  emailVerified?: boolean;
  transactions: Transaction[];
  lastSyncedAt: number | null;
  subscription: SubscriptionInfo | null;
  isAdmin: boolean;
  currentAdminUid: string;
  billingConfig: BillingConfig | null;
  myOrders: PaymentOrderInfo[];
  adminOrders: PaymentOrderInfo[];
  adminOrdersLoading: boolean;
  adminPromoCodes: PromoCodeInfo[];
  adminUsers: AdminManagedUser[];
  adminUsersLoading: boolean;
  onCreateOrder: (planTier: PaymentPlanTier) => Promise<PaymentOrderInfo>;
  onCheckOrderStatus: () => Promise<void>;
  onSaveBillingConfig: (config: BillingConfig) => Promise<void>;
  onRefreshAdminOrders: () => Promise<void>;
  onApproveOrder: (order: PaymentOrderInfo) => Promise<void>;
  onRejectOrder: (orderId: string, reason?: string) => Promise<void>;
  onRefreshAdminUsers: () => Promise<void>;
  onSetUserLock: (
    targetUid: string,
    existingSub: SubscriptionInfo | null,
    isLocked: boolean,
    reason?: string
  ) => Promise<void>;
  onGrantUserVip: (
    targetUid: string,
    existingSub: SubscriptionInfo | null,
    durationDays: number
  ) => Promise<void>;
  onGrantUserLifetime: (
    targetUid: string,
    existingSub: SubscriptionInfo | null
  ) => Promise<void>;
  onRevokeUserVip: (
    targetUid: string,
    existingSub: SubscriptionInfo | null
  ) => Promise<void>;
  onRedeemPromoCode: (code: string) => Promise<string>;
  onCreatePromoCode: (input: {
    code: string;
    durationDays: number;
    maxUses: number;
    validDays: number;
    note?: string;
  }) => Promise<void>;
  onTogglePromoActive: (code: string, active: boolean) => Promise<void>;
  onDeletePromoCode: (code: string) => Promise<void>;
  onUpdateSettings: (patch: Partial<BudgetSettings>) => void;
  onSyncNow: () => Promise<void> | void;
  onResetSeed: () => Promise<void> | void;
  onReplayTour: () => void;
  onSignOut: () => void;
}

export function ProfileView({
  settings,
  userEmail,
  authProvider = 'guest',
  emailVerified = false,
  transactions,
  lastSyncedAt,
  subscription,
  isAdmin,
  currentAdminUid,
  billingConfig,
  myOrders,
  adminOrders,
  adminOrdersLoading,
  adminPromoCodes,
  adminUsers,
  adminUsersLoading,
  onCreateOrder,
  onCheckOrderStatus,
  onSaveBillingConfig,
  onRefreshAdminOrders,
  onApproveOrder,
  onRejectOrder,
  onRefreshAdminUsers,
  onSetUserLock,
  onGrantUserVip,
  onGrantUserLifetime,
  onRevokeUserVip,
  onRedeemPromoCode,
  onCreatePromoCode,
  onTogglePromoActive,
  onDeletePromoCode,
  onUpdateSettings,
  onSyncNow,
  onResetSeed,
  onReplayTour,
  onSignOut,
}: ProfileViewProps) {
  const { lang, setLang, isEn, tr } = useI18n();
  const [name, setName] = useState(settings.userName);
  const [limit, setLimit] = useState(String(settings.monthlyLimit));
  const [low, setLow] = useState(String(settings.thresholdLow));
  const [high, setHigh] = useState(String(settings.thresholdHigh));
  const [savedNotice, setSavedNotice] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [importing, setImporting] = useState(false);

  useEffect(() => {
    setName(settings.userName);
    setLimit(String(settings.monthlyLimit));
    setLow(String(settings.thresholdLow));
    setHigh(String(settings.thresholdHigh));
  }, [settings.userName, settings.monthlyLimit, settings.thresholdLow, settings.thresholdHigh]);

  const isCloudVerified = authProvider !== 'guest' && emailVerified;

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const parsedLimit = Math.max(
      100_000,
      Math.min(10_000_000_000, Number(limit.replace(/[^\d]/g, '')) || 20_000_000)
    );
    const parsedLow = Math.max(10_000, Number(low.replace(/[^\d]/g, '')) || 100_000);
    const parsedHigh = Math.max(parsedLow + 50_000, Number(high.replace(/[^\d]/g, '')) || 500_000);

    onUpdateSettings({
      userName: (name.trim() || 'Minh Anh').slice(0, 80),
      monthlyLimit: parsedLimit,
      thresholdLow: parsedLow,
      thresholdHigh: parsedHigh,
    });
    setSavedNotice(true);
    setTimeout(() => setSavedNotice(false), 1800);
  };

  const handleSync = async () => {
    setSyncing(true);
    try {
      await onSyncNow();
    } finally {
      setSyncing(false);
    }
  };

  const handleImportSample = async () => {
    setImporting(true);
    try {
      await onResetSeed();
    } finally {
      setImporting(false);
    }
  };

  const handleExportCsv = () => {
    const header = 'ID,Ngày,Loại,Danh mục,Tiêu đề,Số tiền (VND),Ghi chú';
    const rows = transactions.map((t) =>
      [
        t.id,
        t.date,
        t.type,
        t.category,
        `"${t.title.replace(/"/g, '""')}"`,
        t.amount,
        `"${(t.note || '').replace(/"/g, '""')}"`,
      ].join(',')
    );
    const blob = new Blob([[header, ...rows].join('\n')], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'tally-transactions.csv';
    a.click();
    URL.revokeObjectURL(url);
  };

  const syncLabel = lastSyncedAt
    ? new Date(lastSyncedAt).toLocaleString(isEn ? 'en-US' : 'vi-VN', {
        hour: '2-digit',
        minute: '2-digit',
        day: '2-digit',
        month: '2-digit',
      })
    : tr('Chưa đồng bộ', 'Not synced yet');

  const providerLabel =
    authProvider === 'google'
      ? 'Google'
      : authProvider === 'password'
      ? tr('Email / Mật khẩu', 'Email / Password')
      : 'Offline';

  return (
    <div className="px-4 pb-28 space-y-4">
      {/* User Summary */}
      <section className="rounded-[24px] bg-gradient-to-br from-[#345443] to-[#233A2E] text-white p-4 flex items-center gap-3.5">
        <div className="w-13 h-13 rounded-2xl bg-[#E9F3E9] text-[#233A2E] font-extrabold text-[18px] flex items-center justify-center shrink-0">
          {settings.userName.slice(0, 2).toUpperCase()}
        </div>
        <div className="min-w-0 flex-1">
          <p className="text-[16px] font-extrabold truncate">{settings.userName}</p>
          {userEmail && <p className="text-[10.5px] text-[#B8D2C0] truncate">{userEmail}</p>}
          <div className="flex items-center gap-1.5 mt-1 text-[10.5px] text-[#D8EBDD]">
            {isCloudVerified ? (
              <Cloud className="w-3 h-3 text-[#8ED19C] shrink-0" />
            ) : authProvider === 'password' && !emailVerified ? (
              <ShieldAlert className="w-3 h-3 text-[#F6D16C] shrink-0" />
            ) : null}
            <span className="truncate">
              {providerLabel}
              {authProvider === 'password' && !emailVerified ? tr(' · Chờ xác minh email', ' · Pending verification') : ''}
            </span>
          </div>
          <p className="text-[10.5px] text-[#CDE0D2] tabular-nums mt-0.5">
            {tr('Hạn mức:', 'Budget:')} {formatVnd(settings.monthlyLimit, settings.currency)} / {tr('tháng', 'month')}
          </p>
        </div>
        <button
          type="button"
          onClick={() => onUpdateSettings({ darkMode: !settings.darkMode })}
          aria-label={tr('Đổi giao diện sáng tối', 'Toggle dark mode')}
          className="w-10 h-10 rounded-full bg-white/15 hover:bg-white/25 transition flex items-center justify-center shrink-0 cursor-pointer"
        >
          {settings.darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
        </button>
      </section>

      {/* Language Picker Card */}
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4 space-y-2.5">
        <div className="flex items-center gap-2 text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          <Globe className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C]" />
          <span>{tr('Ngôn ngữ / Language', 'Language')}</span>
        </div>
        <div className="grid grid-cols-2 gap-2">
          {([
            { id: 'vi', label: 'Tiếng Việt' },
            { id: 'en', label: 'English' },
          ] as const).map((opt) => {
            const active = lang === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => setLang(opt.id)}
                className={`py-2 px-3 rounded-xl text-[12.5px] font-bold border transition cursor-pointer ${
                  active
                    ? 'bg-[#2E4C3B] text-white border-[#2E4C3B]'
                    : 'bg-[#F5F8F5] dark:bg-[#232E29] text-[#31443A] dark:text-[#CFE1D6] border-transparent'
                }`}
              >
                {opt.label}
              </button>
            );
          })}
        </div>
      </section>

      {!isAdmin && (
        <VipSection
          subscription={subscription}
          isAdmin={false}
          currentAdminUid={currentAdminUid}
          isCloudVerified={isCloudVerified}
          billingConfig={billingConfig}
          myOrders={myOrders}
          adminOrders={adminOrders}
          adminOrdersLoading={adminOrdersLoading}
          adminPromoCodes={adminPromoCodes}
          adminUsers={adminUsers}
          adminUsersLoading={adminUsersLoading}
          onCreateOrder={onCreateOrder}
          onCheckOrderStatus={onCheckOrderStatus}
          onSaveBillingConfig={onSaveBillingConfig}
          onRefreshAdminOrders={onRefreshAdminOrders}
          onApproveOrder={onApproveOrder}
          onRejectOrder={onRejectOrder}
          onRefreshAdminUsers={onRefreshAdminUsers}
          onSetUserLock={onSetUserLock}
          onGrantUserVip={onGrantUserVip}
          onGrantUserLifetime={onGrantUserLifetime}
          onRevokeUserVip={onRevokeUserVip}
          onRedeemCode={onRedeemPromoCode}
          onCreatePromoCode={onCreatePromoCode}
          onTogglePromoActive={onTogglePromoActive}
          onDeletePromoCode={onDeletePromoCode}
          showAdminConsole={false}
        />
      )}

      {/* Budget & Threshold Settings Form */}
      <form
        onSubmit={handleSave}
        className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4 space-y-3"
      >
        <h3 className="text-[13px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          {tr('Cài đặt hạn mức & màu lịch', 'Budget & heatmap thresholds')}
        </h3>

        <label className="block space-y-1">
          <span className="text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
            {tr('Tên hiển thị', 'Display name')}
          </span>
          <input
            type="text"
            maxLength={80}
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="w-full px-3.5 py-2.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
          />
        </label>

        <label className="block space-y-1">
          <span className="text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
            {tr('Hạn mức chi tiêu tháng (VND)', 'Monthly budget limit (VND)')}
          </span>
          <input
            type="text"
            inputMode="numeric"
            value={limit}
            onChange={(e) => setLimit(e.target.value)}
            className="w-full px-3.5 py-2.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] tabular-nums focus:outline-none focus:ring-2 focus:ring-[#31503F]"
          />
        </label>

        <div className="grid grid-cols-2 gap-2.5">
          <label className="block space-y-1">
            <span className="text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
              {tr('Ngưỡng thấp (<)', 'Low threshold (<)')}
            </span>
            <input
              type="text"
              inputMode="numeric"
              value={low}
              onChange={(e) => setLow(e.target.value)}
              className="w-full px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12.5px] text-[#1F3128] dark:text-[#E7F2EB] tabular-nums focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
          </label>
          <label className="block space-y-1">
            <span className="text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
              {tr('Ngưỡng cao (>)', 'High threshold (>)')}
            </span>
            <input
              type="text"
              inputMode="numeric"
              value={high}
              onChange={(e) => setHigh(e.target.value)}
              className="w-full px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12.5px] text-[#1F3128] dark:text-[#E7F2EB] tabular-nums focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
          </label>
        </div>

        <button
          type="submit"
          className="w-full py-2.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[13px] font-bold flex items-center justify-center gap-2 transition cursor-pointer"
        >
          {savedNotice ? (
            <>
              <CheckCircle2 className="w-4 h-4" />
              <span>{tr('Đã lưu cài đặt', 'Settings saved')}</span>
            </>
          ) : (
            <>
              <Save className="w-4 h-4" />
              <span>{tr('Lưu thay đổi', 'Save changes')}</span>
            </>
          )}
        </button>
      </form>

      {/* Data & Sync Actions */}
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-3.5 space-y-2">
        <div className="px-1 pb-1 flex items-center justify-between text-[11px] text-[#6D7E75] dark:text-[#96ACA0]">
          <span>{isCloudVerified ? 'Cloud Firestore Sync' : tr('Lưu cục bộ (Offline)', 'Local storage (Offline)')}</span>
          <span className="tabular-nums font-semibold">{syncLabel}</span>
        </div>

        <button
          type="button"
          onClick={() => void handleSync()}
          disabled={syncing}
          className="w-full py-2.5 px-3.5 rounded-xl bg-[#F1F6F1] dark:bg-[#24322B] hover:bg-[#E4EFE4] dark:hover:bg-[#2E3F36] text-[#244333] dark:text-[#C5E3CF] text-[12.5px] font-bold flex items-center justify-between transition disabled:opacity-60 cursor-pointer"
        >
          <span>
            {syncing
              ? tr('Đang đồng bộ dữ liệu...', 'Syncing data...')
              : isCloudVerified
              ? tr('Đồng bộ từ Firestore ngay', 'Sync from Firestore now')
              : tr('Cập nhật trạng thái đồng bộ', 'Refresh sync status')}
          </span>
          <RefreshCw className={`w-4 h-4 ${syncing ? 'animate-spin' : ''}`} />
        </button>

        <button
          type="button"
          onClick={handleExportCsv}
          className="w-full py-2.5 px-3.5 rounded-xl bg-[#F6F8F7] dark:bg-[#222D28] hover:bg-[#EAF0EC] dark:hover:bg-[#2B3A33] text-[#31443A] dark:text-[#D5E4DB] text-[12.5px] font-semibold flex items-center justify-between transition cursor-pointer"
        >
          <span>{tr(`Xuất dữ liệu CSV (${transactions.length} giao dịch)`, `Export CSV (${transactions.length} entries)`)}</span>
          <Download className="w-4 h-4" />
        </button>

        <button
          type="button"
          onClick={onReplayTour}
          className="w-full py-2.5 px-3.5 rounded-xl bg-[#F6F8F7] dark:bg-[#222D28] hover:bg-[#EAF0EC] dark:hover:bg-[#2B3A33] text-[#31443A] dark:text-[#D5E4DB] text-[12.5px] font-semibold flex items-center justify-between transition cursor-pointer"
        >
          <span>{tr('Xem lại hướng dẫn sử dụng', 'Replay guided tour')}</span>
          <HelpCircle className="w-4 h-4" />
        </button>

        <button
          type="button"
          onClick={() => void handleImportSample()}
          disabled={importing}
          className="w-full py-2.5 px-3.5 rounded-xl bg-[#FDF4F4] dark:bg-[#352124] hover:bg-[#FCE8E8] dark:hover:bg-[#43292D] text-[#B91C1C] dark:text-[#FCA5A5] text-[12.5px] font-semibold flex items-center justify-between transition disabled:opacity-60 cursor-pointer"
        >
          <span>
            {importing
              ? tr('Đang nhập dữ liệu mẫu...', 'Importing sample data...')
              : isCloudVerified
              ? tr('Nhập 10 mục mẫu tháng 12/2026 lên Firestore', 'Import Dec 2026 sample data to Firestore')
              : tr('Khôi phục dữ liệu mẫu tháng 12/2026', 'Restore Dec 2026 sample data')}
          </span>
          <RotateCcw className={`w-4 h-4 ${importing ? 'animate-spin' : ''}`} />
        </button>

        <button
          type="button"
          onClick={onSignOut}
          className="w-full py-2.5 px-3.5 rounded-xl border border-[#DCE5DC] dark:border-[#2E3F36] text-[#4C5F55] dark:text-[#B4C8BC] hover:bg-[#EFF4EF] dark:hover:bg-[#25332C] text-[12.5px] font-semibold flex items-center justify-between transition cursor-pointer"
        >
          <span>{tr('Đăng xuất & quay lại giới thiệu', 'Sign out & return to intro')}</span>
          <LogOut className="w-4 h-4" />
        </button>
      </section>
    </div>
  );
}
