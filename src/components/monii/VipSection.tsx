import React, { useState } from 'react';
import {
  Check,
  Copy,
  Crown,
  Gift,
  KeyRound,
  Plus,
  QrCode,
  ScanLine,
  ShieldCheck,
  Sparkles,
  Trash2,
} from 'lucide-react';
import {
  VIP_LIFETIME_PRICE_VND,
  VIP_MONTHLY_PRICE_VND,
  type AdminManagedUser,
  type BillingConfig,
  type PaymentOrderInfo,
  type PaymentPlanTier,
  type PromoCodeInfo,
  type SubscriptionInfo,
} from '../../types/monii';
import { formatVnd } from '../../data/seedData';
import { evaluateEntitlement, normalizePromoCode } from '../../lib/subscriptionService';
import { useI18n } from '../../lib/i18n';
import { AdminUsersPanel } from './AdminUsersPanel';
import { BillingCheckoutPanel } from './BillingCheckoutPanel';
import { AdminBillingPanel } from './AdminBillingPanel';
import { PromoQrScannerModal } from './PromoQrScannerModal';
import { PromoQrDisplayModal } from './PromoQrDisplayModal';
import { PromoRedeemModal } from './PromoRedeemModal';

interface VipSectionProps {
  subscription: SubscriptionInfo | null;
  isAdmin: boolean;
  currentAdminUid: string;
  isCloudVerified: boolean;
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
  onRedeemCode: (code: string) => Promise<string>;
  onCreatePromoCode: (input: {
    code: string;
    durationDays: number;
    maxUses: number;
    validDays: number;
    note?: string;
  }) => Promise<void>;
  onTogglePromoActive: (code: string, active: boolean) => Promise<void>;
  onDeletePromoCode: (code: string) => Promise<void>;
}

function generateRandomCode(): string {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let suffix = '';
  for (let i = 0; i < 6; i += 1) {
    suffix += chars[Math.floor(Math.random() * chars.length)];
  }
  return `TALLY-${suffix}`;
}

function formatExpiryVi(ms: number): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

export function SponsoredAdBanner({ onUpgradeClick }: { onUpgradeClick: () => void }) {
  const { tr } = useI18n();
  return (
    <div className="mx-4 mt-1 mb-3 rounded-2xl border border-[#E6DCD0] dark:border-[#3A352A] bg-[#FAF6F0] dark:bg-[#232018] px-3.5 py-2.5 flex items-center justify-between gap-3">
      <div className="min-w-0">
        <p className="text-[10px] font-bold uppercase tracking-wider text-[#8C7448] dark:text-[#D8BA7C]">
          {tr('Quảng cáo', 'Sponsored')}
        </p>
        <p className="text-[11.5px] font-semibold text-[#3C3325] dark:text-[#EFE6D2] leading-snug">
          {tr(
            `Nâng cấp Tally VIP (${formatVnd(VIP_MONTHLY_PRICE_VND)}/tháng · ${formatVnd(VIP_LIFETIME_PRICE_VND)} vĩnh viễn) để tắt quảng cáo & tự ghi chuyển khoản.`,
            `Upgrade to Tally VIP (${formatVnd(VIP_MONTHLY_PRICE_VND)}/mo · ${formatVnd(VIP_LIFETIME_PRICE_VND)} lifetime) to remove ads & auto-log transfers.`
          )}
        </p>
      </div>
      <button
        type="button"
        onClick={onUpgradeClick}
        className="px-3 py-1.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[11px] font-bold shrink-0 cursor-pointer"
      >
        {tr('Nâng cấp', 'Upgrade')}
      </button>
    </div>
  );
}

export interface AdminConsoleSectionProps {
  currentAdminUid: string;
  adminOrders: PaymentOrderInfo[];
  adminOrdersLoading: boolean;
  adminPromoCodes: PromoCodeInfo[];
  adminUsers: AdminManagedUser[];
  adminUsersLoading: boolean;
  billingConfig: BillingConfig | null;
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
  onCreatePromoCode: (input: {
    code: string;
    durationDays: number;
    maxUses: number;
    validDays: number;
    note?: string;
  }) => Promise<void>;
  onTogglePromoActive: (code: string, active: boolean) => Promise<void>;
  onDeletePromoCode: (code: string) => Promise<void>;
}

export function AdminConsoleSection({
  currentAdminUid,
  adminOrders,
  adminOrdersLoading,
  adminPromoCodes,
  adminUsers,
  adminUsersLoading,
  billingConfig,
  onSaveBillingConfig,
  onRefreshAdminOrders,
  onApproveOrder,
  onRejectOrder,
  onRefreshAdminUsers,
  onSetUserLock,
  onGrantUserVip,
  onGrantUserLifetime,
  onRevokeUserVip,
  onCreatePromoCode,
  onTogglePromoActive,
  onDeletePromoCode,
}: AdminConsoleSectionProps) {
  const { tr } = useI18n();
  const [adminTab, setAdminTab] = useState<'USERS' | 'ORDERS' | 'PROMOS'>('USERS');
  const [newCode, setNewCode] = useState(() => generateRandomCode());
  const [durationDays, setDurationDays] = useState(365);
  const [maxUses, setMaxUses] = useState(1);
  const [validDays, setValidDays] = useState(30);
  const [note, setNote] = useState('');
  const [adminBusy, setAdminBusy] = useState(false);
  const [adminFeedback, setAdminFeedback] = useState<string | null>(null);
  const [copiedCode, setCopiedCode] = useState<string | null>(null);
  const [qrDisplayPromo, setQrDisplayPromo] = useState<PromoCodeInfo | null>(null);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setAdminBusy(true);
    setAdminFeedback(null);
    try {
      await onCreatePromoCode({
        code: newCode,
        durationDays,
        maxUses,
        validDays,
        note: note.trim() || undefined,
      });
      setAdminFeedback(tr(`Đã tạo mã ${normalizePromoCode(newCode)}.`, `Created code ${normalizePromoCode(newCode)}.`));
      setNewCode(generateRandomCode());
      setNote('');
    } catch (err) {
      setAdminFeedback(err instanceof Error ? err.message : tr('Không thể tạo mã khuyến mại.', 'Could not create promo code.'));
    } finally {
      setAdminBusy(false);
    }
  };

  const handleCopy = async (code: string) => {
    try {
      await navigator.clipboard.writeText(code);
      setCopiedCode(code);
      setTimeout(() => setCopiedCode((prev) => (prev === code ? null : prev)), 1500);
    } catch {
      // ignore clipboard errors
    }
  };

  return (
    <div className="px-4 pb-28 space-y-4">
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#DCE5DC] dark:border-[#2E3F36] p-4 space-y-3">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <ShieldCheck className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C]" />
            <h3 className="text-[14px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB]">
              {tr('Trang quản lý', 'Admin Console')}
            </h3>
          </div>
        </div>

        <div className="grid grid-cols-3 gap-1 p-1 rounded-xl bg-[#EEF4EF] dark:bg-[#222F29]">
          <button
            type="button"
            onClick={() => setAdminTab('USERS')}
            className={`py-1.5 rounded-lg text-[10.5px] font-bold transition cursor-pointer ${
              adminTab === 'USERS'
                ? 'bg-white dark:bg-[#1A2420] text-[#1F3128] dark:text-[#E7F2EB] shadow-xs'
                : 'text-[#5B6E64] dark:text-[#9AB0A4]'
            }`}
          >
            {tr('User', 'Users')} ({adminUsers.length})
          </button>
          <button
            type="button"
            onClick={() => setAdminTab('ORDERS')}
            className={`py-1.5 rounded-lg text-[10.5px] font-bold transition cursor-pointer ${
              adminTab === 'ORDERS'
                ? 'bg-white dark:bg-[#1A2420] text-[#1F3128] dark:text-[#E7F2EB] shadow-xs'
                : 'text-[#5B6E64] dark:text-[#9AB0A4]'
            }`}
          >
            {tr('Đơn CK', 'Orders')} ({adminOrders.filter((o) => o.status === 'PENDING').length})
          </button>
          <button
            type="button"
            onClick={() => setAdminTab('PROMOS')}
            className={`py-1.5 rounded-lg text-[10.5px] font-bold transition cursor-pointer ${
              adminTab === 'PROMOS'
                ? 'bg-white dark:bg-[#1A2420] text-[#1F3128] dark:text-[#E7F2EB] shadow-xs'
                : 'text-[#5B6E64] dark:text-[#9AB0A4]'
            }`}
          >
            {tr('Mã', 'Codes')} ({adminPromoCodes.length})
          </button>
        </div>

        {adminTab === 'USERS' ? (
          <AdminUsersPanel
            currentAdminUid={currentAdminUid}
            users={adminUsers}
            loading={adminUsersLoading}
            onRefresh={onRefreshAdminUsers}
            onSetUserLock={onSetUserLock}
            onGrantUserVip={onGrantUserVip}
            onGrantUserLifetime={onGrantUserLifetime}
            onRevokeUserVip={onRevokeUserVip}
          />
        ) : adminTab === 'ORDERS' ? (
          <AdminBillingPanel
            billingConfig={billingConfig}
            orders={adminOrders}
            loading={adminOrdersLoading}
            onSaveBillingConfig={onSaveBillingConfig}
            onRefreshOrders={onRefreshAdminOrders}
            onApproveOrder={onApproveOrder}
            onRejectOrder={onRejectOrder}
          />
        ) : (
          <>
            <form onSubmit={(e) => void handleCreate(e)} className="space-y-2.5">
              <div className="flex gap-2">
                <input
                  type="text"
                  value={newCode}
                  onChange={(e) => setNewCode(e.target.value.toUpperCase())}
                  maxLength={32}
                  placeholder="TALLY-VIP89K"
                  className="flex-1 min-w-0 px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12.5px] font-bold tracking-wide text-[#1F3128] dark:text-[#E7F2EB]"
                />
                <button
                  type="button"
                  onClick={() => setNewCode(generateRandomCode())}
                  className="px-3 py-2 rounded-xl border border-[#DCE5DC] dark:border-[#2E3F36] text-[11px] font-bold text-[#31443A] dark:text-[#CFE1D6] shrink-0 cursor-pointer"
                >
                  {tr('Ngẫu nhiên', 'Random')}
                </button>
              </div>

              <div className="grid grid-cols-3 gap-2">
                <label className="space-y-1">
                  <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
                    {tr('Số ngày VIP', 'VIP days')}
                  </span>
                  <input
                    type="number"
                    min={1}
                    max={3650}
                    value={durationDays}
                    onChange={(e) => setDurationDays(Number(e.target.value) || 365)}
                    className="w-full px-2.5 py-1.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] tabular-nums"
                  />
                </label>
                <label className="space-y-1">
                  <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
                    {tr('Số lượt dùng', 'Max uses')}
                  </span>
                  <input
                    type="number"
                    min={1}
                    max={10000}
                    value={maxUses}
                    onChange={(e) => setMaxUses(Number(e.target.value) || 1)}
                    className="w-full px-2.5 py-1.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] tabular-nums"
                  />
                </label>
                <label className="space-y-1">
                  <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
                    {tr('Hạn mã (ngày)', 'Valid (days)')}
                  </span>
                  <input
                    type="number"
                    min={1}
                    max={365}
                    value={validDays}
                    onChange={(e) => setValidDays(Number(e.target.value) || 30)}
                    className="w-full px-2.5 py-1.5 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] tabular-nums"
                  />
                </label>
              </div>

              <div className="flex gap-1.5 flex-wrap">
                {[
                  { label: tr('30 ngày', '30 days'), days: 30 },
                  { label: tr('90 ngày', '90 days'), days: 90 },
                  { label: tr('1 năm (89k)', '1 year (89k)'), days: 365 },
                ].map((preset) => (
                  <button
                    key={preset.days}
                    type="button"
                    onClick={() => setDurationDays(preset.days)}
                    className={`px-2.5 py-1 rounded-full text-[10.5px] font-bold cursor-pointer ${
                      durationDays === preset.days
                        ? 'bg-[#2E4C3B] text-white'
                        : 'bg-[#EEF4EF] dark:bg-[#222F29] text-[#31443A] dark:text-[#CFE1D6]'
                    }`}
                  >
                    {preset.label}
                  </button>
                ))}
              </div>

              <input
                type="text"
                value={note}
                onChange={(e) => setNote(e.target.value)}
                maxLength={120}
                placeholder={tr('Ghi chú (VD: Khách chuyển khoản 89k ngày 01/01)', 'Note (e.g. Paid 89k on Jan 1)')}
                className="w-full px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] text-[#1F3128] dark:text-[#E7F2EB]"
              />

              <button
                type="submit"
                disabled={adminBusy}
                className="w-full py-2.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer disabled:opacity-60"
              >
                <Plus className="w-4 h-4" />
                <span>{adminBusy ? tr('Đang tạo mã...', 'Creating...') : tr('Cấp mã khuyến mại mới', 'Issue new promo code')}</span>
              </button>

              {adminFeedback && (
                <p className="text-[11px] font-semibold text-[#2E5D40] dark:text-[#8ED19C]">
                  {adminFeedback}
                </p>
              )}
            </form>

            {/* Issued Promo Codes List */}
            <div className="space-y-2 pt-1 border-t border-[#EDF2EE] dark:border-[#283630]">
              <p className="text-[11px] font-bold text-[#66786F] dark:text-[#96ACA0]">
                {tr('Mã đã cấp', 'Issued codes')} ({adminPromoCodes.length})
              </p>
              {adminPromoCodes.length === 0 ? (
                <p className="text-[11px] text-[#73847B] dark:text-[#94AA9E]">
                  {tr('Chưa có mã khuyến mại nào.', 'No promo codes yet.')}
                </p>
              ) : (
                <div className="space-y-2">
                  {adminPromoCodes.map((item) => (
                    <div
                      key={item.code}
                      className="rounded-xl bg-[#F5F8F5] dark:bg-[#222F29] border border-[#E5ECE6] dark:border-[#2E3F36] px-3 py-2.5 flex flex-col gap-2"
                    >
                      <div className="min-w-0 space-y-0.5">
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-[12.5px] font-extrabold tracking-wide text-[#1F3128] dark:text-[#E7F2EB] truncate">
                            {item.code}
                          </span>
                          <span
                            className={`text-[10px] font-bold px-2 py-0.5 rounded-full whitespace-nowrap shrink-0 ${
                              item.active
                                ? 'bg-[#DCFCE7] text-[#166534]'
                                : 'bg-[#FEE2E2] text-[#991B1B]'
                            }`}
                          >
                            {item.active ? tr('Bật', 'On') : tr('Khóa', 'Off')}
                          </span>
                        </div>
                        <p className="text-[10.5px] text-[#66786F] dark:text-[#96ACA0] tabular-nums">
                          +{item.durationDays}d · {item.usedCount}/{item.maxUses} · {tr('Hạn', 'Exp')} {formatExpiryVi(item.expiresAtMs)}
                        </p>
                        {item.note && (
                          <p className="text-[10px] text-[#73847B] dark:text-[#94AA9E] truncate">
                            {item.note}
                          </p>
                        )}
                      </div>
                      <div className="flex items-center justify-between gap-2 pt-1.5 border-t border-[#E5ECE6] dark:border-[#2E3F36]">
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => setQrDisplayPromo(item)}
                            title={tr('Hiện thẻ Gift Card & QR', 'Show Gift Card & QR')}
                            aria-label={tr(`Hiện thẻ Gift Card ${item.code}`, `Show Gift Card ${item.code}`)}
                            className="px-2 py-1 rounded-lg bg-[#E7F1E8] dark:bg-[#283B30] text-[#2E5D40] dark:text-[#8ED19C] text-[10.5px] font-bold flex items-center gap-1 cursor-pointer whitespace-nowrap"
                          >
                            <QrCode className="w-3.5 h-3.5" />
                            <span>{tr('Thẻ quà', 'Gift card')}</span>
                          </button>
                          <button
                            type="button"
                            onClick={() => void handleCopy(item.code)}
                            title={tr('Sao chép mã', 'Copy code')}
                            className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[#31443A] dark:text-[#CFE1D6] text-[10.5px] font-bold flex items-center gap-1 cursor-pointer whitespace-nowrap"
                          >
                            {copiedCode === item.code ? (
                              <Check className="w-3.5 h-3.5 text-[#16A34A]" />
                            ) : (
                              <Copy className="w-3.5 h-3.5" />
                            )}
                            <span>{copiedCode === item.code ? tr('Đã chép', 'Copied') : tr('Chép', 'Copy')}</span>
                          </button>
                        </div>
                        <div className="flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => void onTogglePromoActive(item.code, !item.active)}
                            className="px-2.5 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10.5px] font-bold text-[#31443A] dark:text-[#CFE1D6] cursor-pointer whitespace-nowrap"
                          >
                            {item.active ? tr('Khóa', 'Disable') : tr('Mở', 'Enable')}
                          </button>
                          <button
                            type="button"
                            onClick={() => void onDeletePromoCode(item.code)}
                            title={tr('Xóa mã', 'Delete code')}
                            aria-label={tr(`Xóa mã ${item.code}`, `Delete code ${item.code}`)}
                            className="w-7 h-7 rounded-lg bg-[#FDF4F4] dark:bg-[#352124] flex items-center justify-center text-[#B91C1C] dark:text-[#FCA5A5] cursor-pointer shrink-0"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </>
        )}
      </section>

      {qrDisplayPromo && (
        <PromoQrDisplayModal
          promo={qrDisplayPromo}
          onClose={() => setQrDisplayPromo(null)}
        />
      )}
    </div>
  );
}

export function VipSection({
  subscription,
  isAdmin,
  currentAdminUid,
  isCloudVerified,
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
  onRedeemCode,
  onCreatePromoCode,
  onTogglePromoActive,
  onDeletePromoCode,
  showAdminConsole = true,
}: VipSectionProps & { showAdminConsole?: boolean }) {
  const { tr } = useI18n();
  const entitlement = evaluateEntitlement(subscription);

  const [promoInput, setPromoInput] = useState('');
  const [redeemBusy, setRedeemBusy] = useState(false);
  const [redeemFeedback, setRedeemFeedback] = useState<{ ok: boolean; text: string } | null>(null);
  const [showQrScanner, setShowQrScanner] = useState(false);
  const [pendingRedeemCode, setPendingRedeemCode] = useState<string | null>(null);

  const redeemCodeValue = async (rawCode: string) => {
    if (!rawCode.trim()) return;
    setRedeemBusy(true);
    setRedeemFeedback(null);
    try {
      const msg = await onRedeemCode(rawCode);
      setRedeemFeedback({ ok: true, text: msg });
      setPromoInput('');
    } catch (err) {
      setRedeemFeedback({
        ok: false,
        text: err instanceof Error ? err.message : 'Không thể kích hoạt mã.',
      });
    } finally {
      setRedeemBusy(false);
    }
  };

  const handleRedeem = async (e: React.FormEvent) => {
    e.preventDefault();
    await redeemCodeValue(promoInput);
  };

  const handleQrDetected = (code: string) => {
    setShowQrScanner(false);
    setPromoInput(code);
    setPendingRedeemCode(code);
  };

  const badgeLabel = isAdmin
    ? tr('Quản lý · Trọn đời', 'Admin · Lifetime')
    : entitlement.isLifetime
    ? tr('VIP · Vĩnh viễn', 'VIP · Lifetime')
    : entitlement.status === 'VIP'
    ? tr(`VIP · Còn ${entitlement.daysLeft} ngày`, `VIP · ${entitlement.daysLeft}d left`)
    : entitlement.status === 'TRIAL'
    ? tr(`Dùng thử · Còn ${entitlement.daysLeft} ngày`, `Trial · ${entitlement.daysLeft}d left`)
    : tr('Gói Miễn phí', 'Free plan');

  return (
    <div className="space-y-4">
      {/* VIP Plan & Trial Card */}
      {!isAdmin && (
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4 space-y-3">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-[#FBF2DA] dark:bg-[#3A301A] text-[#A2741E] dark:text-[#F6D16C] flex items-center justify-center shrink-0">
              <Crown className="w-4.5 h-4.5" />
            </div>
            <div className="min-w-0">
              <h3 className="text-[13.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                {isAdmin
                  ? tr('Tài khoản Quản lý', 'Admin Account')
                  : tr('Tally VIP · 89k/tháng · 299k trọn đời', 'Tally VIP · 89k/mo · 299k lifetime')}
              </h3>
              <p className="text-[11px] text-[#66786F] dark:text-[#96ACA0]">
                {isAdmin
                  ? tr('Toàn quyền sử dụng miễn phí vĩnh viễn · Không cần gia hạn', 'Full permanent access · No renewal required')
                  : entitlement.isLifetime
                  ? tr('Đã kích hoạt gói VIP Vĩnh viễn', 'Lifetime VIP activated')
                  : entitlement.status === 'VIP'
                  ? tr(`Hiệu lực đến ${formatExpiryVi(entitlement.expiresAtMs)}`, `Valid until ${formatExpiryVi(entitlement.expiresAtMs)}`)
                  : entitlement.status === 'TRIAL'
                  ? tr(`Dùng thử miễn phí 3 ngày đến ${formatExpiryVi(entitlement.expiresAtMs)}`, `3-day free trial until ${formatExpiryVi(entitlement.expiresAtMs)}`)
                  : subscription?.trialEligible === false
                  ? tr('Thiết bị đã dùng ưu đãi người mới — vui lòng nâng cấp VIP', 'Device already used its new-user trial — please upgrade')
                  : tr('Hết hạn dùng thử — chuyển khoản hoặc nhập mã', 'Trial ended — transfer or enter a promo code')}
              </p>
            </div>
          </div>
          <span
            className={`px-2.5 py-1 rounded-full text-[10px] font-bold shrink-0 whitespace-nowrap ${
              isAdmin || entitlement.status === 'VIP'
                ? 'bg-[#FBF2DA] text-[#8E6212] dark:bg-[#3A301A] dark:text-[#F6D16C]'
                : entitlement.status === 'TRIAL'
                ? 'bg-[#E7F1E8] text-[#28543A] dark:bg-[#243B2E] dark:text-[#A8DFBA]'
                : 'bg-[#F2F4F7] text-[#5B6862] dark:bg-[#26312C] dark:text-[#9BB0A5]'
            }`}
          >
            {badgeLabel}
          </span>
        </div>

        <ul className="space-y-1.5 text-[11.5px] text-[#31443A] dark:text-[#CFE1D6]">
          <li className="flex items-center gap-2">
            <Sparkles className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
            <span>{tr('Không quảng cáo trên toàn bộ ứng dụng', 'Ad-free across the entire app')}</span>
          </li>
          <li className="flex items-center gap-2">
            <Check className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
            <span>{tr('Tự động ghi chuyển khoản ngân hàng & ví điện tử (Android)', 'Auto-log bank & e-wallet transfers (Android)')}</span>
          </li>
          <li className="flex items-center gap-2">
            <Check className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
            <span>{tr('Tự học người nhận & vị trí chi tiêu thông minh', 'Smart payee & spending location memory')}</span>
          </li>
          <li className="flex items-center gap-2">
            <Gift className="w-3.5 h-3.5 text-[#A2741E] dark:text-[#F6D16C] shrink-0" />
            <span>{tr('Mỗi thiết bị chỉ 1 tài khoản nhận dùng thử miễn phí 3 ngày', '1 free 3-day trial per device (3 accounts = 3-day lock)')}</span>
          </li>
        </ul>

        {isAdmin ? (
          <div className="rounded-xl bg-[#EEF4EF] dark:bg-[#222F29] px-3 py-2.5 text-[11px] text-[#28543A] dark:text-[#A8DFBA] font-semibold">
            {tr(
              'Tài khoản quản trị được mở sẵn toàn bộ tính năng VIP không quảng cáo & tự ghi chuyển khoản — không cần gia hạn hay nhập mã kích hoạt.',
              'Admin account includes all VIP features permanently — no renewal or promo code needed.'
            )}
          </div>
        ) : (
          <>
            <BillingCheckoutPanel
              billingConfig={billingConfig}
              myOrders={myOrders}
              isCloudVerified={isCloudVerified}
              onCreateOrder={onCreateOrder}
              onCheckStatus={onCheckOrderStatus}
            />

            {/* Promo Code Redemption */}
            <form onSubmit={(e) => void handleRedeem(e)} className="space-y-2 pt-2 border-t border-[#EDF2EE] dark:border-[#283630]">
              <label className="block text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
                {tr('Nhập mã khuyến mại / kích hoạt VIP', 'Redeem promo / VIP code')}
              </label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={promoInput}
                  onChange={(e) => setPromoInput(e.target.value.toUpperCase())}
                  maxLength={32}
                  placeholder={tr('VD: TALLY-XXXXXX', 'e.g. TALLY-XXXXXX')}
                  className="flex-1 min-w-0 px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12.5px] font-bold tracking-wide text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
                />
                <button
                  type="button"
                  onClick={() => setShowQrScanner(true)}
                  disabled={redeemBusy}
                  title={tr('Quét QR mã quà tặng', 'Scan gift QR code')}
                  aria-label={tr('Quét QR mã quà tặng', 'Scan gift QR code')}
                  className="px-2.5 py-2 rounded-xl bg-[#EEF4EF] dark:bg-[#24322B] text-[#28543A] dark:text-[#A8DFBA] text-[12px] font-bold flex items-center justify-center gap-1 shrink-0 cursor-pointer disabled:opacity-50"
                >
                  <ScanLine className="w-4 h-4" />
                  <span className="hidden sm:inline">{tr('Quét QR', 'Scan QR')}</span>
                </button>
                <button
                  type="submit"
                  disabled={redeemBusy || !isCloudVerified || !promoInput.trim()}
                  className="px-3.5 py-2 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12px] font-bold flex items-center gap-1.5 shrink-0 cursor-pointer disabled:opacity-50"
                >
                  <KeyRound className="w-3.5 h-3.5" />
                  <span>{redeemBusy ? '...' : tr('Áp dụng', 'Apply')}</span>
                </button>
              </div>
              {!isCloudVerified && (
                <p className="text-[10.5px] text-[#B45309] dark:text-[#FCD34D]">
                  {tr(
                    'Đăng nhập & xác minh email để nhập mã khuyến mại VIP đồng bộ đám mây.',
                    'Sign in & verify your email to redeem cloud-synced VIP codes.'
                  )}
                </p>
              )}
              {redeemFeedback && (
                <p
                  className={`text-[11px] font-semibold ${
                    redeemFeedback.ok
                      ? 'text-[#15803D] dark:text-[#86EFAC]'
                      : 'text-[#B91C1C] dark:text-[#FCA5A5]'
                  }`}
                >
                  {redeemFeedback.text}
                </p>
              )}
            </form>
          </>
        )}
      </section>
      )}

      {showQrScanner && (
        <PromoQrScannerModal
          onClose={() => setShowQrScanner(false)}
          onDetected={handleQrDetected}
        />
      )}

      {pendingRedeemCode && (
        <PromoRedeemModal
          code={pendingRedeemCode}
          isSignedIn={true}
          isCloudVerified={isCloudVerified}
          onRedeem={async (c) => {
            const msg = await onRedeemCode(c);
            setPromoInput('');
            setRedeemFeedback({ ok: true, text: msg });
            return msg;
          }}
          onClose={() => setPendingRedeemCode(null)}
        />
      )}
    </div>
  );
}
