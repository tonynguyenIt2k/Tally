import React, { useState } from 'react';
import { CheckCircle2, Download, ExternalLink, Gift, Loader2, LogIn, X } from 'lucide-react';
import { useI18n } from '../../lib/i18n';

interface PromoRedeemModalProps {
  code: string;
  isSignedIn: boolean;
  isCloudVerified: boolean;
  isDeepLink?: boolean;
  onRedeem: (code: string) => Promise<string>;
  onClose: () => void;
  onDownloadApp?: () => void;
  onSignInRequest?: () => void;
}

export function PromoRedeemModal({
  code,
  isSignedIn,
  isCloudVerified,
  isDeepLink = false,
  onRedeem,
  onClose,
  onDownloadApp,
  onSignInRequest,
}: PromoRedeemModalProps) {
  const { tr } = useI18n();
  const [busy, setBusy] = useState(false);
  const [successMessage, setSuccessMessage] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const isAndroid =
    typeof navigator !== 'undefined' && /android/i.test(navigator.userAgent || '');
  const deepLinkSchemeUrl = isAndroid
    ? `intent://promo/${encodeURIComponent(
        code
      )}#Intent;scheme=tally;package=com.tally.moneycalendar;S.browser_fallback_url=${encodeURIComponent(
        'https://tallymoneycalendar.vercel.app/#tai-apk'
      )};end`
    : `tally://promo/${encodeURIComponent(code)}`;

  const handleConfirm = async () => {
    setBusy(true);
    setErrorMessage(null);
    try {
      const msg = await onRedeem(code);
      setSuccessMessage(msg);
    } catch (err) {
      setErrorMessage(
        err instanceof Error
          ? err.message
          : tr('Không thể quy đổi mã quà tặng này.', 'Could not redeem this gift card code.')
      );
    } finally {
      setBusy(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-sm flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label={tr('Quy đổi thẻ quà tặng VIP', 'Redeem VIP Gift Card')}
    >
      <div className="relative w-full max-w-[336px] rounded-[28px] bg-gradient-to-b from-white to-[#F4F5F0] dark:from-[#1D2421] dark:to-[#121715] border border-[#E2E4DE] dark:border-white/10 p-6 shadow-[0_28px_60px_-14px_rgba(0,0,0,0.45)] text-center space-y-4">
        <button
          type="button"
          onClick={onClose}
          aria-label={tr('Đóng', 'Close')}
          className="absolute top-3.5 right-3.5 w-8 h-8 rounded-full bg-black/5 dark:bg-white/10 hover:bg-black/10 dark:hover:bg-white/20 flex items-center justify-center text-[#31443A] dark:text-[#CFE1D6] cursor-pointer transition"
        >
          <X className="w-4 h-4" />
        </button>

        <div className="w-16 h-16 mx-auto rounded-[20px] bg-[#E7F1E8] dark:bg-[#24392C] text-[#1F4D37] dark:text-[#98DEB0] flex items-center justify-center shadow-sm">
          {successMessage ? (
            <CheckCircle2 className="w-8 h-8" />
          ) : (
            <Gift className="w-8 h-8" />
          )}
        </div>

        <div className="space-y-1">
          <p className="text-[11px] font-bold uppercase tracking-wider text-[#68736D] dark:text-[#9BA39E]">
            {tr('Thẻ quà tặng Tally VIP', 'Tally VIP Gift Card')}
          </p>
          <h3 className="text-[20px] font-extrabold text-[#15201B] dark:text-[#F8F6F1]">
            {successMessage
              ? tr('Quy đổi thành công', 'Redeemed!')
              : tr('Quy đổi mã quà tặng', 'Redeem Gift Card')}
          </h3>
        </div>

        <div className="rounded-2xl bg-white dark:bg-white/5 border border-[#DCE0D9] dark:border-white/10 py-3 px-4">
          <p className="font-mono text-[18px] font-extrabold tracking-widest text-[#15201B] dark:text-[#F8F6F1]">
            {code}
          </p>
        </div>

        {successMessage ? (
          <p className="text-[12.5px] font-semibold text-[#15803D] dark:text-[#86EFAC] leading-relaxed">
            {successMessage}
          </p>
        ) : errorMessage ? (
          <p className="text-[12px] font-semibold text-[#B91C1C] dark:text-[#FCA5A5] leading-relaxed">
            {errorMessage}
          </p>
        ) : !isSignedIn ? (
          <p className="text-[12px] text-[#5B6E64] dark:text-[#9BA39E] leading-relaxed">
            {isDeepLink
              ? tr(
                  'Nếu bạn chưa tải ứng dụng Tally, vui lòng tải xuống để sử dụng khuyến mại. Hoặc mở trực tiếp trong ứng dụng nếu đã cài đặt.',
                  'If you have not downloaded Tally yet, please download the app to redeem this offer — or open it directly if installed.'
                )
              : tr(
                  'Vui lòng đăng nhập tài khoản Google hoặc Email để quy đổi mã quà tặng này.',
                  'Please sign in with Google or Email to redeem this gift card.'
                )}
          </p>
        ) : !isCloudVerified ? (
          <p className="text-[12px] text-[#B45309] dark:text-[#FCD34D] leading-relaxed">
            {tr(
              'Hãy xác minh email tài khoản của bạn trước khi bấm Quy đổi.',
              'Please verify your email address before redeeming.'
            )}
          </p>
        ) : (
          <p className="text-[12px] text-[#68736D] dark:text-[#9BA39E] leading-relaxed">
            {tr(
              'Chạm Quy đổi bên dưới để kích hoạt VIP ngay cho tài khoản của bạn.',
              'Tap Redeem below to activate VIP instantly on your account.'
            )}
          </p>
        )}

        {successMessage ? (
          <button
            type="button"
            onClick={onClose}
            className="w-full py-3 rounded-2xl bg-[#1F4D37] hover:bg-[#173A29] text-white text-[13.5px] font-extrabold cursor-pointer transition"
          >
            {tr('Xong', 'Done')}
          </button>
        ) : (
          <div className="space-y-2.5">
            {isSignedIn ? (
              <button
                type="button"
                disabled={busy || !isCloudVerified}
                onClick={() => void handleConfirm()}
                className="w-full py-3 rounded-2xl bg-[#1F4D37] hover:bg-[#173A29] text-white text-[14px] font-extrabold flex items-center justify-center gap-2 cursor-pointer transition disabled:opacity-50"
              >
                {busy ? <Loader2 className="w-4 h-4 animate-spin" /> : null}
                <span>{busy ? tr('Đang quy đổi...', 'Redeeming...') : tr('Quy đổi', 'Redeem')}</span>
              </button>
            ) : isDeepLink ? (
              <>
                <a
                  href={deepLinkSchemeUrl}
                  className="w-full py-3 rounded-2xl bg-[#1F4D37] hover:bg-[#173A29] text-white text-[14px] font-extrabold flex items-center justify-center gap-2 transition"
                >
                  <ExternalLink className="w-4 h-4" />
                  <span>{tr('Mở ứng dụng Tally', 'Open in Tally app')}</span>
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
                {onSignInRequest && (
                  <button
                    type="button"
                    onClick={onSignInRequest}
                    className="w-full py-2 rounded-2xl border border-[#DCE0D9] dark:border-white/15 text-[#31443A] dark:text-[#CFE1D6] hover:bg-black/5 dark:hover:bg-white/5 text-[12.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer transition"
                  >
                    <LogIn className="w-3.5 h-3.5" />
                    <span>{tr('Đăng nhập để quy đổi trên web', 'Sign in to redeem on web')}</span>
                  </button>
                )}
              </>
            ) : onSignInRequest ? (
              <button
                type="button"
                onClick={onSignInRequest}
                className="w-full py-3 rounded-2xl bg-[#1F4D37] hover:bg-[#173A29] text-white text-[14px] font-extrabold flex items-center justify-center gap-2 cursor-pointer transition"
              >
                <LogIn className="w-4 h-4" />
                <span>{tr('Đăng nhập để quy đổi', 'Sign in to redeem')}</span>
              </button>
            ) : (
              <button
                type="button"
                disabled
                className="w-full py-3 rounded-2xl bg-[#1F4D37] text-white text-[14px] font-extrabold opacity-50"
              >
                {tr('Quy đổi', 'Redeem')}
              </button>
            )}

            {isDeepLink && isSignedIn && (
              <div className="grid grid-cols-2 gap-2 pt-0.5">
                <a
                  href={deepLinkSchemeUrl}
                  className="py-2 px-2.5 rounded-xl bg-white dark:bg-white/5 border border-[#DCE0D9] dark:border-white/10 text-[#1F4D37] dark:text-[#98DEB0] text-[11.5px] font-bold flex items-center justify-center gap-1.5 hover:bg-[#F3F6F3] dark:hover:bg-white/10 transition"
                >
                  <ExternalLink className="w-3.5 h-3.5 shrink-0" />
                  <span className="truncate">{tr('Mở app Tally', 'Open app')}</span>
                </a>
                {onDownloadApp && (
                  <button
                    type="button"
                    onClick={onDownloadApp}
                    className="py-2 px-2.5 rounded-xl bg-white dark:bg-white/5 border border-[#DCE0D9] dark:border-white/10 text-[#1F4D37] dark:text-[#98DEB0] text-[11.5px] font-bold flex items-center justify-center gap-1.5 hover:bg-[#F3F6F3] dark:hover:bg-white/10 cursor-pointer transition"
                  >
                    <Download className="w-3.5 h-3.5 shrink-0" />
                    <span className="truncate">{tr('Tải ứng dụng', 'Get app')}</span>
                  </button>
                )}
              </div>
            )}

            <button
              type="button"
              onClick={onClose}
              className="w-full py-1.5 text-[12px] font-semibold text-[#68736D] dark:text-[#9BA39E] cursor-pointer"
            >
              {tr('Để sau', 'Not now')}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
