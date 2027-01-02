import React, { useState } from 'react';
import { Check, Copy, Download, ExternalLink, Gift, X } from 'lucide-react';
import { useI18n } from '../../lib/i18n';
import { PUBLIC_APP_URL } from '../../types/monii';

interface PromoRedeemModalProps {
  code: string;
  onClose: () => void;
  onDownloadApp?: () => void;
}

export function PromoRedeemModal({
  code,
  onClose,
  onDownloadApp,
}: PromoRedeemModalProps) {
  const { tr } = useI18n();
  const [copied, setCopied] = useState(false);

  const isAndroid =
    typeof navigator !== 'undefined' && /android/i.test(navigator.userAgent || '');
  const deepLinkSchemeUrl = isAndroid
    ? `intent://promo/${encodeURIComponent(
        code
      )}#Intent;scheme=tally;package=com.tally.moneycalendar;S.browser_fallback_url=${encodeURIComponent(
        `${PUBLIC_APP_URL}/#tai-apk`
      )};end`
    : `tally://promo/${encodeURIComponent(code)}`;

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // ignore clipboard errors
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label={tr('Quy đổi thẻ quà tặng VIP', 'Redeem VIP Gift Card')}
    >
      <div className="relative w-full max-w-[338px] rounded-[28px] bg-gradient-to-b from-white to-[#F4F5F0] dark:from-[#1D2421] dark:to-[#121715] border border-[#E2E4DE] dark:border-white/10 p-6 shadow-[0_28px_60px_-14px_rgba(0,0,0,0.45)] text-center space-y-4">
        <button
          type="button"
          onClick={onClose}
          aria-label={tr('Đóng', 'Close')}
          className="absolute top-3.5 right-3.5 w-8 h-8 rounded-full bg-black/5 dark:bg-white/10 hover:bg-black/10 dark:hover:bg-white/20 flex items-center justify-center text-[#31443A] dark:text-[#CFE1D6] cursor-pointer transition"
        >
          <X className="w-4 h-4" />
        </button>

        <div className="w-16 h-16 mx-auto rounded-[20px] bg-[#E7F1E8] dark:bg-[#24392C] text-[#1F4D37] dark:text-[#98DEB0] flex items-center justify-center shadow-sm">
          <Gift className="w-8 h-8" />
        </div>

        <div className="space-y-1">
          <p className="text-[11px] font-bold uppercase tracking-wider text-[#68736D] dark:text-[#9BA39E]">
            {tr('Thẻ quà tặng Tally VIP', 'Tally VIP Gift Card')}
          </p>
          <h3 className="text-[20px] font-extrabold text-[#15201B] dark:text-[#F8F6F1]">
            {tr('Quy đổi trên ứng dụng Tally', 'Redeem in Tally App')}
          </h3>
        </div>

        <div className="rounded-2xl bg-white dark:bg-white/5 border border-[#DCE0D9] dark:border-white/10 py-3 px-4">
          <p className="font-mono text-[18px] font-extrabold tracking-widest text-[#15201B] dark:text-[#F8F6F1]">
            {code}
          </p>
        </div>

        <p className="text-[12.5px] text-[#5B6E64] dark:text-[#9BA39E] leading-relaxed">
          {tr(
            'Mã quà tặng chỉ được quy đổi trong ứng dụng Tally trên Android. Nếu bạn chưa tải xuống, vui lòng cài đặt ứng dụng để sử dụng khuyến mại.',
            'Gift card codes can only be redeemed inside the Tally Android app. If you have not installed it yet, please download Tally to use this offer.'
          )}
        </p>

        <div className="space-y-2.5">
          <a
            href={deepLinkSchemeUrl}
            className="w-full py-3 rounded-2xl bg-[#1F4D37] hover:bg-[#173A29] text-white text-[14px] font-extrabold flex items-center justify-center gap-2 transition"
          >
            <ExternalLink className="w-4 h-4" />
            <span>{tr('Mở ứng dụng Tally', 'Open Tally App')}</span>
          </a>

          {onDownloadApp && (
            <button
              type="button"
              onClick={onDownloadApp}
              className="w-full py-2.5 rounded-2xl bg-[#E7F1E8] dark:bg-[#24392C] hover:bg-[#D7E8D9] dark:hover:bg-[#2D4737] text-[#1F4D37] dark:text-[#98DEB0] text-[13px] font-extrabold flex items-center justify-center gap-2 cursor-pointer transition"
            >
              <Download className="w-4 h-4" />
              <span>{tr('Tải xuống Tally để sử dụng khuyến mại', 'Download Tally to redeem')}</span>
            </button>
          )}

          <button
            type="button"
            onClick={() => void handleCopy()}
            className="w-full py-2 rounded-2xl border border-[#DCE0D9] dark:border-white/15 text-[#31443A] dark:text-[#CFE1D6] hover:bg-black/5 dark:hover:bg-white/5 text-[12.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer transition"
          >
            {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
            <span>{copied ? tr('Đã chép mã', 'Code copied') : tr('Chép mã quà tặng', 'Copy gift code')}</span>
          </button>

          <button
            type="button"
            onClick={onClose}
            className="w-full py-1.5 text-[12px] font-semibold text-[#68736D] dark:text-[#9BA39E] cursor-pointer"
          >
            {tr('Để sau', 'Not now')}
          </button>
        </div>
      </div>
    </div>
  );
}
