import React, { useState } from 'react';
import {
  Check,
  Clock,
  Copy,
  Crown,
  Infinity as InfinityIcon,
  QrCode,
  RefreshCw,
} from 'lucide-react';
import {
  VIP_LIFETIME_PRICE_VND,
  VIP_MONTHLY_PRICE_VND,
  type BillingConfig,
  type PaymentOrderInfo,
  type PaymentPlanTier,
} from '../../types/monii';
import { formatVnd } from '../../data/seedData';
import { buildVietQrUrl } from '../../lib/subscriptionService';
import { useI18n } from '../../lib/i18n';

interface BillingCheckoutPanelProps {
  billingConfig: BillingConfig | null;
  myOrders: PaymentOrderInfo[];
  isCloudVerified: boolean;
  onCreateOrder: (planTier: PaymentPlanTier) => Promise<PaymentOrderInfo>;
  onCheckStatus: () => Promise<void>;
}

function formatDateVi(ms: number): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

export function BillingCheckoutPanel({
  billingConfig,
  myOrders,
  isCloudVerified,
  onCreateOrder,
  onCheckStatus,
}: BillingCheckoutPanelProps) {
  const { tr } = useI18n();
  const [selectedPlan, setSelectedPlan] = useState<PaymentPlanTier>('VIP_LIFETIME');
  const [creating, setCreating] = useState(false);
  const [checking, setChecking] = useState(false);
  const [copiedKey, setCopiedKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const pendingOrder = myOrders.find((o) => o.status === 'PENDING') ?? null;

  const copyText = async (key: string, value: string) => {
    try {
      await navigator.clipboard.writeText(value);
      setCopiedKey(key);
      setTimeout(() => setCopiedKey((prev) => (prev === key ? null : prev)), 1500);
    } catch {
      // ignore clipboard errors
    }
  };

  const handleCreate = async () => {
    setCreating(true);
    setError(null);
    try {
      await onCreateOrder(selectedPlan);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không thể tạo đơn chuyển khoản.');
    } finally {
      setCreating(false);
    }
  };

  const handleCheck = async () => {
    setChecking(true);
    try {
      await onCheckStatus();
    } finally {
      setChecking(false);
    }
  };

  const hasBankConfig = Boolean(
    billingConfig && billingConfig.bankCode && billingConfig.accountNumber && billingConfig.accountName
  );

  return (
    <div className="space-y-2.5 pt-1 border-t border-[#EDF2EE] dark:border-[#283630]">
      <div className="flex items-center justify-between gap-2">
        <p className="text-[11.5px] font-bold text-[#1F3128] dark:text-[#E7F2EB] flex items-center gap-1.5">
          <QrCode className="w-3.5 h-3.5 text-[#2E5D40] dark:text-[#8ED19C]" />
          <span>{tr('Đăng ký gói VIP bằng chuyển khoản', 'Upgrade to VIP via bank transfer')}</span>
        </p>
      </div>

      {/* Plan Picker */}
      <div className="grid grid-cols-2 gap-2">
        <button
          type="button"
          onClick={() => setSelectedPlan('VIP_MONTHLY')}
          className={`rounded-2xl p-2.5 text-left border transition cursor-pointer ${
            selectedPlan === 'VIP_MONTHLY'
              ? 'border-[#2E4C3B] bg-[#EEF4EF] dark:bg-[#243B2E] dark:border-[#8ED19C]'
              : 'border-[#E6EFE6] dark:border-[#2B3B33] bg-[#F8FAF8] dark:bg-[#202B26]'
          }`}
        >
          <p className="text-[10.5px] font-bold text-[#5B6E64] dark:text-[#9CB2A5]">{tr('1 tháng', '1 month')}</p>
          <p className="text-[15px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
            {formatVnd(VIP_MONTHLY_PRICE_VND)}
          </p>
          <p className="text-[9.5px] text-[#6D7E75] dark:text-[#8FA599]">{tr('Gia hạn 30 ngày', '30 days access')}</p>
        </button>

        <button
          type="button"
          onClick={() => setSelectedPlan('VIP_LIFETIME')}
          className={`rounded-2xl p-2.5 text-left border transition cursor-pointer relative ${
            selectedPlan === 'VIP_LIFETIME'
              ? 'border-[#A2741E] bg-[#FBF2DA] dark:bg-[#3A301A] dark:border-[#F6D16C]'
              : 'border-[#E6EFE6] dark:border-[#2B3B33] bg-[#F8FAF8] dark:bg-[#202B26]'
          }`}
        >
          <span className="absolute -top-2 right-2 px-1.5 py-0.5 rounded-full bg-[#A2741E] text-white text-[8.5px] font-extrabold">
            {tr('TIẾT KIỆM', 'BEST VALUE')}
          </span>
          <p className="text-[10.5px] font-bold text-[#8E6212] dark:text-[#F6D16C] flex items-center gap-1">
            <InfinityIcon className="w-3 h-3" />
            <span>{tr('Vĩnh viễn', 'Lifetime')}</span>
          </p>
          <p className="text-[15px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] tabular-nums">
            {formatVnd(VIP_LIFETIME_PRICE_VND)}
          </p>
          <p className="text-[9.5px] text-[#6D7E75] dark:text-[#C9B37C]">{tr('Trả 1 lần dùng mãi', 'One-time payment')}</p>
        </button>
      </div>

      {!hasBankConfig ? (
        <div className="rounded-xl bg-[#FAF6F0] dark:bg-[#232018] border border-[#E6DCD0] dark:border-[#3A352A] px-3 py-2 text-[11px] text-[#7A6136] dark:text-[#E0C890]">
          {tr(
            'Quản lý chưa thiết lập tài khoản ngân hàng nhận chuyển khoản. Bạn vẫn có thể nhập mã khuyến mại ở bên dưới.',
            'Admin has not configured a receiving bank account yet. You can still redeem a promo code below.'
          )}
        </div>
      ) : (
        <>
          <button
            type="button"
            disabled={creating || !isCloudVerified}
            onClick={() => void handleCreate()}
            className="w-full py-2.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12px] font-bold flex items-center justify-center gap-1.5 cursor-pointer disabled:opacity-50"
          >
            <Crown className="w-4 h-4" />
            <span>
              {creating
                ? tr('Đang tạo đơn...', 'Creating order...')
                : `${tr('Tạo mã VietQR', 'Generate VietQR')} · ${
                    selectedPlan === 'VIP_LIFETIME'
                      ? formatVnd(VIP_LIFETIME_PRICE_VND)
                      : formatVnd(VIP_MONTHLY_PRICE_VND)
                  }`}
            </span>
          </button>

          {error && (
            <p className="text-[11px] font-semibold text-[#B91C1C] dark:text-[#FCA5A5]">{error}</p>
          )}

          {/* Active Pending Order VietQR Box */}
          {pendingOrder && billingConfig && (
            <div className="rounded-2xl bg-[#F5F8F5] dark:bg-[#222F29] border border-[#D4E2D6] dark:border-[#30453A] p-3 space-y-2.5">
              <div className="flex items-center justify-between gap-2">
                <span className="text-[11px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] flex items-center gap-1">
                  <Clock className="w-3.5 h-3.5 text-[#B45309]" />
                  <span>
                    {tr('Chờ thanh toán', 'Pending')} ·{' '}
                    {pendingOrder.planTier === 'VIP_LIFETIME' ? tr('VIP Vĩnh viễn', 'Lifetime VIP') : tr('VIP 1 tháng', '1-month VIP')}
                  </span>
                </span>
                <button
                  type="button"
                  disabled={checking}
                  onClick={() => void handleCheck()}
                  className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10px] font-bold text-[#2E4C3B] dark:text-[#A8DFBA] flex items-center gap-1 cursor-pointer disabled:opacity-60"
                >
                  <RefreshCw className={`w-3 h-3 ${checking ? 'animate-spin' : ''}`} />
                  <span>{tr('Kiểm tra', 'Check')}</span>
                </button>
              </div>

              <div className="flex justify-center bg-white rounded-xl p-2">
                <img
                  src={buildVietQrUrl(billingConfig, pendingOrder.amountVnd, pendingOrder.transferCode)}
                  alt="VietQR payment code for Tally VIP"
                  className="w-48 h-48 object-contain"
                />
              </div>

              <div className="space-y-1.5 text-[11px]">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[#66786F] dark:text-[#96ACA0]">{tr('Ngân hàng', 'Bank')}</span>
                  <span className="font-bold text-[#1F3128] dark:text-[#E7F2EB]">
                    {billingConfig.bankName} ({billingConfig.bankCode})
                  </span>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[#66786F] dark:text-[#96ACA0]">{tr('Số tài khoản', 'Account no.')}</span>
                  <button
                    type="button"
                    onClick={() => void copyText('acc', billingConfig.accountNumber)}
                    className="font-extrabold tabular-nums text-[#1F3128] dark:text-[#E7F2EB] flex items-center gap-1 cursor-pointer"
                  >
                    <span>{billingConfig.accountNumber}</span>
                    {copiedKey === 'acc' ? <Check className="w-3 h-3 text-[#16A34A]" /> : <Copy className="w-3 h-3" />}
                  </button>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[#66786F] dark:text-[#96ACA0]">{tr('Chủ tài khoản', 'Account name')}</span>
                  <span className="font-bold text-[#1F3128] dark:text-[#E7F2EB]">
                    {billingConfig.accountName}
                  </span>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[#66786F] dark:text-[#96ACA0]">{tr('Số tiền', 'Amount')}</span>
                  <button
                    type="button"
                    onClick={() => void copyText('amt', String(pendingOrder.amountVnd))}
                    className="font-extrabold tabular-nums text-[#2E5D40] dark:text-[#8ED19C] flex items-center gap-1 cursor-pointer"
                  >
                    <span>{formatVnd(pendingOrder.amountVnd)}</span>
                    {copiedKey === 'amt' ? <Check className="w-3 h-3 text-[#16A34A]" /> : <Copy className="w-3 h-3" />}
                  </button>
                </div>
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[#66786F] dark:text-[#96ACA0]">{tr('Nội dung CK', 'Transfer memo')}</span>
                  <button
                    type="button"
                    onClick={() => void copyText('code', pendingOrder.transferCode)}
                    className="px-2 py-0.5 rounded-lg bg-[#FBF2DA] text-[#8E6212] font-extrabold tracking-wide flex items-center gap-1 cursor-pointer"
                  >
                    <span>{pendingOrder.transferCode}</span>
                    {copiedKey === 'code' ? <Check className="w-3 h-3 text-[#16A34A]" /> : <Copy className="w-3 h-3" />}
                  </button>
                </div>
              </div>

              <p className="text-[10px] text-[#5B6E64] dark:text-[#9CB2A5] leading-relaxed">
                {tr(
                  'Giữ nguyên đúng nội dung CK và số tiền.',
                  'Keep the exact transfer memo and amount.'
                )}{' '}
                {billingConfig.autoApproveEnabled
                  ? tr(
                      'Hệ thống sẽ tự động duyệt & gia hạn VIP ngay khi nhận được biến động số dư.',
                      'VIP activates automatically once the transfer notification arrives.'
                    )
                  : tr(
                      'Quản lý sẽ duyệt và kích hoạt VIP sau khi xác nhận chuyển khoản.',
                      'Admin will review and activate VIP after verifying payment.'
                    )}
              </p>
            </div>
          )}
        </>
      )}

      {/* User order history */}
      {myOrders.length > 0 && (
        <div className="space-y-1.5 pt-1">
          <p className="text-[10.5px] font-bold text-[#66786F] dark:text-[#96ACA0]">
            {tr('Lịch sử đơn của bạn', 'Your order history')} ({myOrders.length})
          </p>
          <div className="space-y-1.5 max-h-36 overflow-y-auto pr-0.5">
            {myOrders.map((ord) => (
              <div
                key={ord.orderId}
                className="rounded-xl bg-[#F5F8F5] dark:bg-[#222F29] px-2.5 py-1.5 flex items-center justify-between gap-2 text-[10.5px]"
              >
                <div className="min-w-0">
                  <p className="font-bold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                    {ord.planTier === 'VIP_LIFETIME' ? tr('Vĩnh viễn', 'Lifetime') : tr('1 tháng', '1 month')} · {formatVnd(ord.amountVnd)}
                  </p>
                  <p className="text-[9.5px] text-[#6D7E75] dark:text-[#96ACA0]">
                    {ord.transferCode} · {formatDateVi(ord.createdAtMs)}
                  </p>
                </div>
                <span
                  className={`px-2 py-0.5 rounded-full text-[9px] font-bold shrink-0 ${
                    ord.status === 'PAID'
                      ? 'bg-[#DCFCE7] text-[#166534]'
                      : ord.status === 'REJECTED'
                      ? 'bg-[#FEE2E2] text-[#991B1B]'
                      : 'bg-[#FEF3C7] text-[#92400E]'
                  }`}
                >
                  {ord.status === 'PAID'
                    ? tr('Đã duyệt', 'Approved')
                    : ord.status === 'REJECTED'
                    ? tr('Từ chối', 'Rejected')
                    : tr('Chờ duyệt', 'Pending')}
                </span>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
