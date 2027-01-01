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
import { AdminUsersPanel } from './AdminUsersPanel';
import { BillingCheckoutPanel } from './BillingCheckoutPanel';
import { AdminBillingPanel } from './AdminBillingPanel';
import { PromoQrScannerModal } from './PromoQrScannerModal';
import { PromoQrDisplayModal } from './PromoQrDisplayModal';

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
  return (
    <div className="mx-4 mt-1 mb-3 rounded-2xl border border-[#E6DCD0] dark:border-[#3A352A] bg-[#FAF6F0] dark:bg-[#232018] px-3.5 py-2.5 flex items-center justify-between gap-3">
      <div className="min-w-0">
        <p className="text-[10px] font-bold uppercase tracking-wider text-[#8C7448] dark:text-[#D8BA7C]">
          Quảng cáo
        </p>
        <p className="text-[11.5px] font-semibold text-[#3C3325] dark:text-[#EFE6D2] leading-snug">
          Nâng cấp Tally VIP ({formatVnd(VIP_MONTHLY_PRICE_VND)}/tháng · {formatVnd(VIP_LIFETIME_PRICE_VND)} vĩnh viễn) để tắt quảng cáo & tự ghi chuyển khoản.
        </p>
      </div>
      <button
        type="button"
        onClick={onUpgradeClick}
        className="px-3 py-1.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[11px] font-bold shrink-0 cursor-pointer"
      >
        Nâng cấp
      </button>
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
}: VipSectionProps) {
  const entitlement = evaluateEntitlement(subscription);

  const [promoInput, setPromoInput] = useState('');
  const [redeemBusy, setRedeemBusy] = useState(false);
  const [redeemFeedback, setRedeemFeedback] = useState<{ ok: boolean; text: string } | null>(null);
  const [showQrScanner, setShowQrScanner] = useState(false);
  const [qrDisplayPromo, setQrDisplayPromo] = useState<PromoCodeInfo | null>(null);

  const [adminTab, setAdminTab] = useState<'USERS' | 'ORDERS' | 'PROMOS'>('USERS');
  const [newCode, setNewCode] = useState(() => generateRandomCode());
  const [durationDays, setDurationDays] = useState(365);
  const [maxUses, setMaxUses] = useState(1);
  const [validDays, setValidDays] = useState(30);
  const [note, setNote] = useState('');
  const [adminBusy, setAdminBusy] = useState(false);
  const [adminFeedback, setAdminFeedback] = useState<string | null>(null);
  const [copiedCode, setCopiedCode] = useState<string | null>(null);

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
    if (!isCloudVerified) {
      setRedeemFeedback({
        ok: false,
        text: `Đã quét mã ${code}. Vui lòng đăng nhập & xác minh email để quy đổi.`,
      });
      return;
    }
    void redeemCodeValue(code);
  };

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
      setAdminFeedback(`Đã tạo mã ${normalizePromoCode(newCode)}.`);
      setNewCode(generateRandomCode());
      setNote('');
    } catch (err) {
      setAdminFeedback(err instanceof Error ? err.message : 'Không thể tạo mã khuyến mại.');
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

  const badgeLabel = isAdmin
    ? 'Quản lý · Trọn đời'
    : entitlement.isLifetime
    ? 'VIP · Vĩnh viễn'
    : entitlement.status === 'VIP'
    ? `VIP · Còn ${entitlement.daysLeft} ngày`
    : entitlement.status === 'TRIAL'
    ? `Dùng thử · Còn ${entitlement.daysLeft} ngày`
    : 'Gói Miễn phí';

  return (
    <div className="space-y-4">
      {/* VIP Plan & Trial Card */}
      <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#EDF2EE] dark:border-[#283630] p-4 space-y-3">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="w-9 h-9 rounded-xl bg-[#FBF2DA] dark:bg-[#3A301A] text-[#A2741E] dark:text-[#F6D16C] flex items-center justify-center shrink-0">
              <Crown className="w-4.5 h-4.5" />
            </div>
            <div className="min-w-0">
              <h3 className="text-[13.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                {isAdmin ? 'Tài khoản Quản lý' : 'Tally VIP · 89k/tháng · 299k trọn đời'}
              </h3>
              <p className="text-[11px] text-[#66786F] dark:text-[#96ACA0]">
                {isAdmin
                  ? 'Toàn quyền sử dụng miễn phí vĩnh viễn · Không cần gia hạn'
                  : entitlement.isLifetime
                  ? 'Đã kích hoạt gói VIP Vĩnh viễn'
                  : entitlement.status === 'VIP'
                  ? `Hiệu lực đến ${formatExpiryVi(entitlement.expiresAtMs)}`
                  : entitlement.status === 'TRIAL'
                  ? `Dùng thử miễn phí 3 ngày đến ${formatExpiryVi(entitlement.expiresAtMs)}`
                  : 'Hết hạn dùng thử — chuyển khoản hoặc nhập mã'}
              </p>
            </div>
          </div>
          <span
            className={`px-2.5 py-1 rounded-full text-[10px] font-bold shrink-0 ${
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
            <span>Không quảng cáo trên toàn bộ ứng dụng</span>
          </li>
          <li className="flex items-center gap-2">
            <Check className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
            <span>Tự động ghi chuyển khoản ngân hàng & ví điện tử (Android)</span>
          </li>
          <li className="flex items-center gap-2">
            <Check className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
            <span>Tự học người nhận & vị trí chi tiêu thông minh</span>
          </li>
          <li className="flex items-center gap-2">
            <Gift className="w-3.5 h-3.5 text-[#A2741E] dark:text-[#F6D16C] shrink-0" />
            <span>Tài khoản mới được dùng thử miễn phí trọn vẹn 3 ngày</span>
          </li>
        </ul>

        {isAdmin ? (
          <div className="rounded-xl bg-[#EEF4EF] dark:bg-[#222F29] px-3 py-2.5 text-[11px] text-[#28543A] dark:text-[#A8DFBA] font-semibold">
            Tài khoản quản trị được mở sẵn toàn bộ tính năng VIP không quảng cáo & tự ghi chuyển khoản — không cần gia hạn hay nhập mã kích hoạt.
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
                Nhập mã khuyến mại / kích hoạt VIP
              </label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={promoInput}
                  onChange={(e) => setPromoInput(e.target.value.toUpperCase())}
                  maxLength={32}
                  placeholder="VD: TALLY-XXXXXX"
                  className="flex-1 min-w-0 px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12.5px] font-bold tracking-wide text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
                />
                <button
                  type="button"
                  onClick={() => setShowQrScanner(true)}
                  disabled={redeemBusy}
                  title="Quét QR mã quà tặng"
                  aria-label="Quét QR mã quà tặng"
                  className="px-2.5 py-2 rounded-xl bg-[#EEF4EF] dark:bg-[#24322B] text-[#28543A] dark:text-[#A8DFBA] text-[12px] font-bold flex items-center justify-center gap-1 shrink-0 cursor-pointer disabled:opacity-50"
                >
                  <ScanLine className="w-4 h-4" />
                  <span className="hidden sm:inline">Quét QR</span>
                </button>
                <button
                  type="submit"
                  disabled={redeemBusy || !isCloudVerified || !promoInput.trim()}
                  className="px-3.5 py-2 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12px] font-bold flex items-center gap-1.5 shrink-0 cursor-pointer disabled:opacity-50"
                >
                  <KeyRound className="w-3.5 h-3.5" />
                  <span>{redeemBusy ? '...' : 'Áp dụng'}</span>
                </button>
              </div>
              {!isCloudVerified && (
                <p className="text-[10.5px] text-[#B45309] dark:text-[#FCD34D]">
                  Đăng nhập & xác minh email để nhập mã khuyến mại VIP đồng bộ đám mây.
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

      {/* Manager Console (Admin only): Users & Promo Codes */}
      {isAdmin && (
        <section className="rounded-[24px] bg-white dark:bg-[#1A2420] border border-[#DCE5DC] dark:border-[#2E3F36] p-4 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C]" />
              <h3 className="text-[13.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB]">
                Trang quản lý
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
              User ({adminUsers.length})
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
              Đơn CK ({adminOrders.filter((o) => o.status === 'PENDING').length})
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
              Mã ({adminPromoCodes.length})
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
                Ngẫu nhiên
              </button>
            </div>

            <div className="grid grid-cols-3 gap-2">
              <label className="space-y-1">
                <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
                  Số ngày VIP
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
                  Số lượt dùng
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
                  Hạn mã (ngày)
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
                { label: '30 ngày', days: 30 },
                { label: '90 ngày', days: 90 },
                { label: '1 năm (89k)', days: 365 },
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
              placeholder="Ghi chú (VD: Khách chuyển khoản 89k ngày 01/01)"
              className="w-full px-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] text-[#1F3128] dark:text-[#E7F2EB]"
            />

            <button
              type="submit"
              disabled={adminBusy}
              className="w-full py-2.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer disabled:opacity-60"
            >
              <Plus className="w-4 h-4" />
              <span>{adminBusy ? 'Đang tạo mã...' : 'Cấp mã khuyến mại mới'}</span>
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
              Mã đã cấp ({adminPromoCodes.length})
            </p>
            {adminPromoCodes.length === 0 ? (
              <p className="text-[11px] text-[#73847B] dark:text-[#94AA9E]">
                Chưa có mã khuyến mại nào.
              </p>
            ) : (
              <div className="space-y-2 max-h-60 overflow-y-auto pr-0.5">
                {adminPromoCodes.map((item) => (
                  <div
                    key={item.code}
                    className="rounded-xl bg-[#F5F8F5] dark:bg-[#222F29] px-3 py-2 flex items-center justify-between gap-2"
                  >
                    <div className="min-w-0">
                      <div className="flex items-center gap-1.5">
                        <span className="text-[12px] font-extrabold tracking-wide text-[#1F3128] dark:text-[#E7F2EB] truncate">
                          {item.code}
                        </span>
                        <span
                          className={`text-[9.5px] font-bold px-1.5 py-0.5 rounded-full ${
                            item.active
                              ? 'bg-[#DCFCE7] text-[#166534]'
                              : 'bg-[#FEE2E2] text-[#991B1B]'
                          }`}
                        >
                          {item.active ? 'Bật' : 'Khóa'}
                        </span>
                      </div>
                      <p className="text-[10.5px] text-[#66786F] dark:text-[#96ACA0] tabular-nums">
                        +{item.durationDays} ngày · Dùng {item.usedCount}/{item.maxUses} · Hạn {formatExpiryVi(item.expiresAtMs)}
                      </p>
                      {item.note && (
                        <p className="text-[10px] text-[#73847B] dark:text-[#94AA9E] truncate">
                          {item.note}
                        </p>
                      )}
                    </div>
                    <div className="flex items-center gap-1 shrink-0">
                      <button
                        type="button"
                        onClick={() => setQrDisplayPromo(item)}
                        title="Hiện mã QR quà tặng"
                        aria-label={`Hiện mã QR ${item.code}`}
                        className="w-7 h-7 rounded-lg bg-white dark:bg-[#1A2420] flex items-center justify-center text-[#2E5D40] dark:text-[#8ED19C] cursor-pointer"
                      >
                        <QrCode className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => void handleCopy(item.code)}
                        title="Sao chép mã"
                        className="w-7 h-7 rounded-lg bg-white dark:bg-[#1A2420] flex items-center justify-center text-[#31443A] dark:text-[#CFE1D6] cursor-pointer"
                      >
                        {copiedCode === item.code ? (
                          <Check className="w-3.5 h-3.5 text-[#16A34A]" />
                        ) : (
                          <Copy className="w-3.5 h-3.5" />
                        )}
                      </button>
                      <button
                        type="button"
                        onClick={() => void onTogglePromoActive(item.code, !item.active)}
                        className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10px] font-bold text-[#31443A] dark:text-[#CFE1D6] cursor-pointer"
                      >
                        {item.active ? 'Khóa' : 'Mở'}
                      </button>
                      <button
                        type="button"
                        onClick={() => void onDeletePromoCode(item.code)}
                        title="Xóa mã"
                        className="w-7 h-7 rounded-lg bg-[#FDF4F4] dark:bg-[#352124] flex items-center justify-center text-[#B91C1C] dark:text-[#FCA5A5] cursor-pointer"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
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

      {qrDisplayPromo && (
        <PromoQrDisplayModal
          promo={qrDisplayPromo}
          onClose={() => setQrDisplayPromo(null)}
        />
      )}
    </div>
  );
}
