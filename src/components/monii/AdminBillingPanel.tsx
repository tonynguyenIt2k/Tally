import React, { useEffect, useState } from 'react';
import {
  Building2,
  Check,
  RefreshCw,
  Save,
  X,
} from 'lucide-react';
import {
  VIETQR_BANKS,
  type BillingConfig,
  type PaymentOrderInfo,
} from '../../types/monii';
import { formatVnd } from '../../data/seedData';
import { useI18n } from '../../lib/i18n';

interface AdminBillingPanelProps {
  billingConfig: BillingConfig | null;
  orders: PaymentOrderInfo[];
  loading: boolean;
  onSaveBillingConfig: (config: BillingConfig) => Promise<void>;
  onRefreshOrders: () => Promise<void>;
  onApproveOrder: (order: PaymentOrderInfo) => Promise<void>;
  onRejectOrder: (orderId: string, reason?: string) => Promise<void>;
}

function formatDateVi(ms: number): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function AdminBillingPanel({
  billingConfig,
  orders,
  loading,
  onSaveBillingConfig,
  onRefreshOrders,
  onApproveOrder,
  onRejectOrder,
}: AdminBillingPanelProps) {
  const { tr } = useI18n();
  const [bankCode, setBankCode] = useState(billingConfig?.bankCode || 'MB');
  const [accountNumber, setAccountNumber] = useState(billingConfig?.accountNumber || '');
  const [accountName, setAccountName] = useState(billingConfig?.accountName || '');
  const [transferPrefix, setTransferPrefix] = useState(billingConfig?.transferPrefix || 'TALLY');
  const [autoApproveEnabled, setAutoApproveEnabled] = useState(
    billingConfig?.autoApproveEnabled ?? true
  );
  const [saving, setSaving] = useState(false);
  const [busyOrderId, setBusyOrderId] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(null);

  useEffect(() => {
    if (!billingConfig) return;
    setBankCode(billingConfig.bankCode || 'MB');
    setAccountNumber(billingConfig.accountNumber || '');
    setAccountName(billingConfig.accountName || '');
    setTransferPrefix(billingConfig.transferPrefix || 'TALLY');
    setAutoApproveEnabled(billingConfig.autoApproveEnabled);
  }, [billingConfig]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    const bank = VIETQR_BANKS.find((b) => b.code === bankCode) ?? {
      code: bankCode,
      name: bankCode,
    };
    setSaving(true);
    setFeedback(null);
    try {
      await onSaveBillingConfig({
        bankCode: bank.code,
        bankName: bank.name,
        accountNumber,
        accountName,
        transferPrefix,
        autoApproveEnabled,
      });
      setFeedback({ ok: true, text: 'Đã lưu tài khoản ngân hàng nhận tiền.' });
    } catch (err) {
      setFeedback({
        ok: false,
        text: err instanceof Error ? err.message : 'Không thể lưu cấu hình ngân hàng.',
      });
    } finally {
      setSaving(false);
    }
  };

  const pendingCount = orders.filter((o) => o.status === 'PENDING').length;

  return (
    <div className="space-y-3">
      {/* Bank Account Config Form */}
      <form
        onSubmit={(e) => void handleSave(e)}
        className="rounded-2xl bg-[#F5F8F5] dark:bg-[#222F29] p-3 space-y-2.5"
      >
        <div className="flex items-center gap-1.5 text-[12px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          <Building2 className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C]" />
          <span>{tr('Ngân hàng nhận chuyển khoản', 'Receiving bank account')}</span>
        </div>

        <label className="block space-y-1">
          <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
            {tr('Chọn ngân hàng (VietQR)', 'Select bank (VietQR)')}
          </span>
          <select
            value={bankCode}
            onChange={(e) => setBankCode(e.target.value)}
            className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#1A2420] text-[12px] text-[#1F3128] dark:text-[#E7F2EB]"
          >
            {VIETQR_BANKS.map((bank) => (
              <option key={bank.code} value={bank.code}>
                {bank.name} ({bank.code})
              </option>
            ))}
          </select>
        </label>

        <div className="grid grid-cols-2 gap-2">
          <label className="space-y-1">
            <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
              {tr('Số tài khoản', 'Account number')}
            </span>
            <input
              type="text"
              value={accountNumber}
              onChange={(e) => setAccountNumber(e.target.value.replace(/[^A-Za-z0-9]/g, ''))}
              maxLength={32}
              placeholder="0123456789"
              className="w-full px-2.5 py-2 rounded-xl bg-white dark:bg-[#1A2420] text-[12px] tabular-nums text-[#1F3128] dark:text-[#E7F2EB]"
            />
          </label>
          <label className="space-y-1">
            <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
              {tr('Tiền tố nội dung', 'Memo prefix')}
            </span>
            <input
              type="text"
              value={transferPrefix}
              onChange={(e) =>
                setTransferPrefix(e.target.value.toUpperCase().replace(/[^A-Z0-9]/g, ''))
              }
              maxLength={12}
              placeholder="TALLY"
              className="w-full px-2.5 py-2 rounded-xl bg-white dark:bg-[#1A2420] text-[12px] font-bold text-[#1F3128] dark:text-[#E7F2EB]"
            />
          </label>
        </div>

        <label className="block space-y-1">
          <span className="text-[10px] font-semibold text-[#66786F] dark:text-[#96ACA0]">
            {tr('Tên chủ tài khoản', 'Account holder name')}
          </span>
          <input
            type="text"
            value={accountName}
            onChange={(e) => setAccountName(e.target.value.toUpperCase())}
            maxLength={80}
            placeholder="NGUYEN VAN A"
            className="w-full px-3 py-2 rounded-xl bg-white dark:bg-[#1A2420] text-[12px] font-semibold text-[#1F3128] dark:text-[#E7F2EB]"
          />
        </label>

        <label className="flex items-start gap-2 cursor-pointer pt-0.5">
          <input
            type="checkbox"
            checked={autoApproveEnabled}
            onChange={(e) => setAutoApproveEnabled(e.target.checked)}
            className="mt-0.5 accent-[#2E4C3B]"
          />
          <span className="text-[10.5px] text-[#4C5F55] dark:text-[#B4C8BC] leading-snug">
            {tr(
              'Tự động duyệt đơn khi điện thoại Android của quản lý nhận thông báo ngân hàng đúng số tiền & mã nội dung.',
              'Auto-approve orders when admin Android phone receives a matching bank notification.'
            )}
          </span>
        </label>

        <button
          type="submit"
          disabled={saving}
          className="w-full py-2 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12px] font-bold flex items-center justify-center gap-1.5 cursor-pointer disabled:opacity-60"
        >
          <Save className="w-3.5 h-3.5" />
          <span>{saving ? tr('Đang lưu...', 'Saving...') : tr('Lưu thông tin ngân hàng', 'Save bank details')}</span>
        </button>

        {feedback && (
          <p
            className={`text-[11px] font-semibold ${
              feedback.ok ? 'text-[#15803D] dark:text-[#86EFAC]' : 'text-[#B91C1C] dark:text-[#FCA5A5]'
            }`}
          >
            {feedback.text}
          </p>
        )}
      </form>

      {/* Payment Orders Queue */}
      <div className="space-y-2">
        <div className="flex items-center justify-between gap-2">
          <p className="text-[11.5px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
            {tr('Đơn chuyển khoản', 'Transfer orders')} ({orders.length} · {tr('Chờ', 'Pending')} {pendingCount})
          </p>
          <button
            type="button"
            disabled={loading}
            onClick={() => void onRefreshOrders()}
            className="px-2 py-1 rounded-lg bg-[#EEF4EF] dark:bg-[#222F29] text-[10px] font-bold text-[#2E4C3B] dark:text-[#B9E2C4] flex items-center gap-1 cursor-pointer disabled:opacity-60"
          >
            <RefreshCw className={`w-3 h-3 ${loading ? 'animate-spin' : ''}`} />
            <span>{tr('Tải lại', 'Refresh')}</span>
          </button>
        </div>

        {orders.length === 0 ? (
          <p className="text-[11px] text-[#73847B] text-center py-3">{tr('Chưa có đơn chuyển khoản nào.', 'No payment orders yet.')}</p>
        ) : (
          <div className="space-y-2 max-h-72 overflow-y-auto pr-0.5">
            {orders.map((ord) => {
              const busy = busyOrderId === ord.orderId;
              return (
                <div
                  key={ord.orderId}
                  className="rounded-xl bg-[#F5F8F5] dark:bg-[#222F29] p-2.5 space-y-1.5"
                >
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="text-[12px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                        {ord.userName} · {ord.planTier === 'VIP_LIFETIME' ? 'Vĩnh viễn' : '1 tháng'}
                      </p>
                      <p className="text-[10px] text-[#66786F] dark:text-[#96ACA0] truncate">
                        {ord.userEmail}
                      </p>
                      <p className="text-[10px] text-[#4C5F55] dark:text-[#B4C8BC] tabular-nums">
                        <strong className="text-[#2E5D40] dark:text-[#8ED19C]">
                          {formatVnd(ord.amountVnd)}
                        </strong>{' '}
                        · Mã: <strong>{ord.transferCode}</strong> · {formatDateVi(ord.createdAtMs)}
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
                        ? ord.approvedBy === 'AUTO_BANK_NOTIF'
                          ? tr('Tự duyệt', 'Auto')
                          : tr('Đã duyệt', 'Paid')
                        : ord.status === 'REJECTED'
                        ? tr('Từ chối', 'Rejected')
                        : tr('Chờ duyệt', 'Pending')}
                    </span>
                  </div>

                  {ord.status === 'PENDING' && (
                    <div className="flex gap-1.5 pt-0.5">
                      <button
                        type="button"
                        disabled={busy}
                        onClick={async () => {
                          setBusyOrderId(ord.orderId);
                          try {
                            await onApproveOrder(ord);
                          } finally {
                            setBusyOrderId(null);
                          }
                        }}
                        className="flex-1 py-1.5 rounded-lg bg-[#2E4C3B] text-white text-[10.5px] font-bold flex items-center justify-center gap-1 cursor-pointer disabled:opacity-50"
                      >
                        <Check className="w-3.5 h-3.5" />
                        <span>{tr('Duyệt & Kích hoạt VIP', 'Approve & Activate VIP')}</span>
                      </button>
                      <button
                        type="button"
                        disabled={busy}
                        onClick={async () => {
                          setBusyOrderId(ord.orderId);
                          try {
                            await onRejectOrder(ord.orderId, tr('Chưa nhận được chuyển khoản', 'Transfer not received'));
                          } finally {
                            setBusyOrderId(null);
                          }
                        }}
                        className="px-3 py-1.5 rounded-lg bg-[#FEE2E2] dark:bg-[#3B2124] text-[#991B1B] dark:text-[#FCA5A5] text-[10.5px] font-bold flex items-center gap-1 cursor-pointer disabled:opacity-50"
                      >
                        <X className="w-3.5 h-3.5" />
                        <span>{tr('Từ chối', 'Reject')}</span>
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
