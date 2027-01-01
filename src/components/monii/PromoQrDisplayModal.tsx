import React, { useEffect, useState } from 'react';
import QRCode from 'qrcode';
import { Check, Copy, Download, Gift, X } from 'lucide-react';
import type { PromoCodeInfo } from '../../types/monii';
import { buildPromoQrPayload } from '../../lib/subscriptionService';

interface PromoQrDisplayModalProps {
  promo: PromoCodeInfo;
  onClose: () => void;
}

function formatExpiryVi(ms: number): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

export function PromoQrDisplayModal({ promo, onClose }: PromoQrDisplayModalProps) {
  const [dataUrl, setDataUrl] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let active = true;
    const payload = buildPromoQrPayload(promo.code);
    QRCode.toDataURL(payload, {
      width: 512,
      margin: 2,
      errorCorrectionLevel: 'M',
      color: { dark: '#1F3128', light: '#FFFFFF' },
    })
      .then((url) => {
        if (active) setDataUrl(url);
      })
      .catch(() => {
        if (active) setDataUrl(null);
      });
    return () => {
      active = false;
    };
  }, [promo.code]);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(promo.code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      // ignore clipboard errors
    }
  };

  const handleDownload = () => {
    if (!dataUrl) return;
    const a = document.createElement('a');
    a.href = dataUrl;
    a.download = `tally-gift-${promo.code}.png`;
    document.body.appendChild(a);
    a.click();
    a.remove();
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label={`Mã QR quà tặng ${promo.code}`}
    >
      <div className="w-full max-w-xs rounded-[28px] bg-white dark:bg-[#1A2420] border border-[#DCE5DC] dark:border-[#2E3F36] p-5 space-y-3.5 shadow-2xl">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2 min-w-0">
            <div className="w-8 h-8 rounded-xl bg-[#FBF2DA] dark:bg-[#3A301A] text-[#A2741E] dark:text-[#F6D16C] flex items-center justify-center shrink-0">
              <Gift className="w-4 h-4" />
            </div>
            <div className="min-w-0">
              <h3 className="text-[13.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                QR quà tặng VIP
              </h3>
              <p className="text-[10.5px] text-[#66786F] dark:text-[#96ACA0] tabular-nums">
                +{promo.durationDays} ngày · {promo.usedCount}/{promo.maxUses} lượt · Hạn {formatExpiryVi(promo.expiresAtMs)}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="w-8 h-8 rounded-full bg-[#F2F5F3] dark:bg-[#24302B] flex items-center justify-center text-[#31443A] dark:text-[#CFE1D6] cursor-pointer shrink-0"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="mx-auto w-56 h-56 rounded-2xl bg-white border border-[#E5ECE6] p-2.5 flex items-center justify-center">
          {dataUrl ? (
            <img
              src={dataUrl}
              alt={`Mã QR quà tặng ${promo.code}`}
              className="w-full h-full object-contain"
            />
          ) : (
            <p className="text-[11px] text-[#66786F]">Đang tạo mã QR...</p>
          )}
        </div>

        <div className="rounded-xl bg-[#F5F8F5] dark:bg-[#222F29] px-3 py-2 text-center">
          <p className="text-[15px] font-extrabold tracking-wider text-[#1F3128] dark:text-[#E7F2EB]">
            {promo.code}
          </p>
          {promo.note && (
            <p className="text-[10.5px] text-[#66786F] dark:text-[#96ACA0] mt-0.5 truncate">
              {promo.note}
            </p>
          )}
        </div>

        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => void handleCopy()}
            className="py-2.5 rounded-xl bg-[#EEF4EF] dark:bg-[#24322B] text-[#28543A] dark:text-[#A8DFBA] text-[12px] font-bold flex items-center justify-center gap-1.5 cursor-pointer"
          >
            {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
            <span>{copied ? 'Đã chép' : 'Sao chép'}</span>
          </button>
          <button
            type="button"
            onClick={handleDownload}
            disabled={!dataUrl}
            className="py-2.5 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12px] font-bold flex items-center justify-center gap-1.5 cursor-pointer disabled:opacity-50"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Tải PNG</span>
          </button>
        </div>
      </div>
    </div>
  );
}
