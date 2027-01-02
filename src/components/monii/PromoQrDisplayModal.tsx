import React, { useCallback, useEffect, useState } from 'react';
import QRCode from 'qrcode';
import { Check, Copy, Download, Share2, X } from 'lucide-react';
import type { PromoCodeInfo } from '../../types/monii';
import { buildPromoQrPayload } from '../../lib/subscriptionService';
import { useI18n } from '../../lib/i18n';

interface PromoQrDisplayModalProps {
  promo: PromoCodeInfo;
  onClose: () => void;
}

type GiftCardStyle = 'porcelain' | 'obsidian' | 'blush';

interface StyleSpec {
  id: GiftCardStyle;
  labelVi: string;
  labelEn: string;
  swatch: string;
  bgStart: string;
  bgEnd: string;
  sheen: string;
  border: string;
  ink: string;
  inkMuted: string;
  accent: string;
  accentLight: string;
  divider: string;
  qrBg: string;
  qrBorder: string;
  qrDark: string;
  codeBg: string;
  brandBg: string;
  brandFg: string;
  shadowColor: string;
  notchFill: string;
}

const CARD_STYLES: Record<GiftCardStyle, StyleSpec> = {
  porcelain: {
    id: 'porcelain',
    labelVi: 'Trắng ngà',
    labelEn: 'Silver',
    swatch: '#F3F2EE',
    bgStart: '#FFFFFF',
    bgEnd: '#F2F3EE',
    sheen: 'rgba(46, 93, 64, 0.06)',
    border: '#E2E4DE',
    ink: '#15201B',
    inkMuted: '#68736D',
    accent: '#1F4D37',
    accentLight: '#5CA578',
    divider: '#DCE0D9',
    qrBg: '#FFFFFF',
    qrBorder: '#E5E8E2',
    qrDark: '#15201B',
    codeBg: '#F4F6F3',
    brandBg: '#1F4D37',
    brandFg: '#FFFFFF',
    shadowColor: 'rgba(21, 32, 27, 0.08)',
    notchFill: '#1A2420',
  },
  obsidian: {
    id: 'obsidian',
    labelVi: 'Đen nhám',
    labelEn: 'Obsidian',
    swatch: '#1A1C1B',
    bgStart: '#1D211F',
    bgEnd: '#0F1211',
    sheen: 'rgba(232, 198, 122, 0.14)',
    border: 'rgba(255, 255, 255, 0.12)',
    ink: '#F8F6F1',
    inkMuted: '#9BA39E',
    accent: '#E2BD6B',
    accentLight: '#F7E1A8',
    divider: 'rgba(255, 255, 255, 0.14)',
    qrBg: '#FFFFFF',
    qrBorder: 'rgba(255, 255, 255, 0.18)',
    qrDark: '#141716',
    codeBg: 'rgba(255, 255, 255, 0.07)',
    brandBg: '#E2BD6B',
    brandFg: '#141716',
    shadowColor: 'rgba(0, 0, 0, 0.45)',
    notchFill: '#0B0D0C',
  },
  blush: {
    id: 'blush',
    labelVi: 'Hồng phấn',
    labelEn: 'Rose',
    swatch: '#F3DFE5',
    bgStart: '#FFF9FA',
    bgEnd: '#F3E4E8',
    sheen: 'rgba(138, 61, 88, 0.08)',
    border: '#E5CFD6',
    ink: '#311A22',
    inkMuted: '#7E616B',
    accent: '#8B3E59',
    accentLight: '#D88AA5',
    divider: '#E2CAD2',
    qrBg: '#FFFFFF',
    qrBorder: '#E5CFD6',
    qrDark: '#311A22',
    codeBg: '#FAF0F3',
    brandBg: '#8B3E59',
    brandFg: '#FFFFFF',
    shadowColor: 'rgba(49, 26, 34, 0.10)',
    notchFill: '#1A2420',
  },
};

function formatExpiry(ms: number, isEn: boolean): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleDateString(isEn ? 'en-US' : 'vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

function formatDurationHeadline(days: number, isEn: boolean): string {
  if (days >= 3650) return isEn ? 'Lifetime VIP' : 'VIP Trọn đời';
  if (days % 365 === 0 && days >= 365) {
    const yrs = days / 365;
    return isEn ? `${yrs} Year${yrs > 1 ? 's' : ''} VIP` : `${yrs} năm VIP`;
  }
  if (days % 30 === 0 && days >= 30) {
    const mos = days / 30;
    return isEn ? `${mos} Month${mos > 1 ? 's' : ''} VIP` : `${mos} tháng VIP`;
  }
  return isEn ? `${days} Days VIP` : `${days} ngày VIP`;
}

function roundRectPath(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number
) {
  const rad = Math.min(r, w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + rad, y);
  ctx.arcTo(x + w, y, x + w, y + h, rad);
  ctx.arcTo(x + w, y + h, x, y + h, rad);
  ctx.arcTo(x, y + h, x, y, rad);
  ctx.arcTo(x, y, x + w, y, rad);
  ctx.closePath();
}

function drawGiftEmblem(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  size: number,
  spec: StyleSpec
) {
  const s = size;
  // Soft radial halo behind the gift emblem
  const halo = ctx.createRadialGradient(cx, cy, s * 0.1, cx, cy, s * 0.92);
  halo.addColorStop(0, spec.id === 'obsidian' ? 'rgba(226,189,107,0.22)' : spec.sheen);
  halo.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = halo;
  ctx.beginPath();
  ctx.arc(cx, cy, s * 0.92, 0, Math.PI * 2);
  ctx.fill();

  const ribbonGrad = ctx.createLinearGradient(cx - s * 0.45, cy - s * 0.45, cx + s * 0.45, cy + s * 0.45);
  ribbonGrad.addColorStop(0, spec.accentLight);
  ribbonGrad.addColorStop(1, spec.accent);

  ctx.save();
  // Gift box body
  const bodyW = s * 0.66;
  const bodyH = s * 0.44;
  const bodyX = cx - bodyW / 2;
  const bodyY = cy - s * 0.02;
  roundRectPath(ctx, bodyX, bodyY, bodyW, bodyH, s * 0.09);
  ctx.fillStyle = spec.id === 'obsidian' ? '#262B28' : '#FFFFFF';
  ctx.fill();
  ctx.lineWidth = s * 0.028;
  ctx.strokeStyle = spec.accent;
  ctx.stroke();

  // Vertical ribbon across body
  const ribW = s * 0.13;
  ctx.fillStyle = ribbonGrad;
  ctx.fillRect(cx - ribW / 2, bodyY + 1, ribW, bodyH - 2);

  // Gift lid
  const lidW = s * 0.78;
  const lidH = s * 0.17;
  const lidX = cx - lidW / 2;
  const lidY = bodyY - lidH + s * 0.02;
  roundRectPath(ctx, lidX, lidY, lidW, lidH, s * 0.065);
  ctx.fillStyle = spec.id === 'obsidian' ? '#2F3632' : '#FFFFFF';
  ctx.fill();
  ctx.lineWidth = s * 0.028;
  ctx.strokeStyle = spec.accent;
  ctx.stroke();

  // Vertical ribbon across lid
  ctx.fillStyle = ribbonGrad;
  ctx.fillRect(cx - ribW / 2, lidY + 1, ribW, lidH - 2);

  // Crisp bow loops (Apple-style balanced curves)
  ctx.lineWidth = s * 0.065;
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  ctx.strokeStyle = ribbonGrad;

  // Left loop
  ctx.beginPath();
  ctx.moveTo(cx, lidY + s * 0.01);
  ctx.bezierCurveTo(
    cx - s * 0.12,
    lidY - s * 0.25,
    cx - s * 0.34,
    lidY - s * 0.18,
    cx - s * 0.22,
    lidY - s * 0.02
  );
  ctx.bezierCurveTo(cx - s * 0.14, lidY + s * 0.03, cx - s * 0.06, lidY + s * 0.02, cx, lidY + s * 0.01);
  ctx.stroke();

  // Right loop
  ctx.beginPath();
  ctx.moveTo(cx, lidY + s * 0.01);
  ctx.bezierCurveTo(
    cx + s * 0.12,
    lidY - s * 0.25,
    cx + s * 0.34,
    lidY - s * 0.18,
    cx + s * 0.22,
    lidY - s * 0.02
  );
  ctx.bezierCurveTo(cx + s * 0.14, lidY + s * 0.03, cx + s * 0.06, lidY + s * 0.02, cx, lidY + s * 0.01);
  ctx.stroke();

  // Center bow knot
  ctx.fillStyle = spec.accent;
  ctx.beginPath();
  ctx.arc(cx, lidY + s * 0.01, s * 0.065, 0, Math.PI * 2);
  ctx.fill();

  ctx.restore();
}

function drawTallyLogoMark(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  size: number,
  spec: StyleSpec
) {
  roundRectPath(ctx, x, y, size, size, size * 0.28);
  ctx.fillStyle = spec.brandBg;
  ctx.fill();

  // Minimal calendar grid mark inside logo
  const pad = size * 0.25;
  ctx.strokeStyle = spec.brandFg;
  ctx.lineWidth = size * 0.07;
  ctx.lineCap = 'round';
  roundRectPath(ctx, x + pad, y + pad * 1.15, size - pad * 2, size - pad * 2.1, size * 0.12);
  ctx.stroke();

  // Top bar ticks
  ctx.beginPath();
  ctx.moveTo(x + size * 0.36, y + size * 0.19);
  ctx.lineTo(x + size * 0.36, y + size * 0.32);
  ctx.moveTo(x + size * 0.64, y + size * 0.19);
  ctx.lineTo(x + size * 0.64, y + size * 0.32);
  ctx.stroke();

  // Minimal diagonal slash (Tally mark)
  ctx.beginPath();
  ctx.moveTo(x + size * 0.36, y + size * 0.68);
  ctx.lineTo(x + size * 0.64, y + size * 0.48);
  ctx.stroke();
}

async function renderGiftCardPng(
  promo: PromoCodeInfo,
  style: GiftCardStyle,
  isEn: boolean
): Promise<string> {
  const spec = CARD_STYLES[style];
  const W = 900;
  const H = 1320;
  const canvas = document.createElement('canvas');
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext('2d');
  if (!canvas || !ctx) throw new Error('Canvas unavailable');

  // Generate QR canvas first with high error correction for effortless scanning
  const qrCanvas = document.createElement('canvas');
  await QRCode.toCanvas(qrCanvas, buildPromoQrPayload(promo.code), {
    width: 440,
    margin: 2,
    errorCorrectionLevel: 'H',
    color: { dark: spec.qrDark, light: '#FFFFFF' },
  });

  // Card base gradient
  const grad = ctx.createLinearGradient(0, 0, W, H);
  grad.addColorStop(0, spec.bgStart);
  grad.addColorStop(1, spec.bgEnd);

  ctx.save();
  roundRectPath(ctx, 0, 0, W, H, 64);
  ctx.clip();

  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, W, H);

  // Subtle Apple-style diagonal satin sheen
  const sheenGrad = ctx.createRadialGradient(W * 0.85, H * 0.08, 40, W * 0.85, H * 0.08, W * 0.85);
  sheenGrad.addColorStop(0, spec.sheen);
  sheenGrad.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = sheenGrad;
  ctx.fillRect(0, 0, W, H);

  const sheenBottom = ctx.createRadialGradient(W * 0.15, H * 0.92, 40, W * 0.15, H * 0.92, W * 0.72);
  sheenBottom.addColorStop(0, spec.sheen);
  sheenBottom.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.fillStyle = sheenBottom;
  ctx.fillRect(0, 0, W, H);

  // Top Header Row: Tally mark + wordmark | Gift Card
  drawTallyLogoMark(ctx, 64, 60, 56, spec);
  ctx.font = '700 32px -apple-system, BlinkMacSystemFont, "SF Pro Display", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.ink;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.fillText('Tally', 136, 88);

  ctx.font = '600 26px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.inkMuted;
  ctx.textAlign = 'right';
  ctx.fillText(isEn ? 'Gift Card' : 'Gift Card', W - 64, 88);

  // Hero Gift Emblem
  drawGiftEmblem(ctx, W / 2, 290, 210, spec);

  // Gift Card Title & Hero Duration
  ctx.textAlign = 'center';
  ctx.font = '600 24px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.inkMuted;
  ctx.fillText(isEn ? 'Tally VIP Gift Card' : 'Thẻ quà tặng Tally VIP', W / 2, 444);

  const headline = formatDurationHeadline(promo.durationDays, isEn);
  ctx.font = '800 66px -apple-system, BlinkMacSystemFont, "SF Pro Display", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.ink;
  ctx.fillText(headline, W / 2, 520);

  if (promo.note?.trim()) {
    const cleanNote = promo.note.trim().slice(0, 56);
    ctx.font = '500 24px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
    ctx.fillStyle = spec.inkMuted;
    ctx.fillText(`“${cleanNote}”`, W / 2, 578);
  } else {
    ctx.font = '500 24px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
    ctx.fillStyle = spec.inkMuted;
    ctx.fillText(
      isEn ? 'Ad-free & auto bank transfer logging' : 'Không quảng cáo & tự ghi chuyển khoản',
      W / 2,
      578
    );
  }

  // Pass / Gift Card Perforation Divider
  const divY = 640;
  ctx.save();
  ctx.strokeStyle = spec.divider;
  ctx.lineWidth = 3;
  ctx.setLineDash([12, 12]);
  ctx.beginPath();
  ctx.moveTo(64, divY);
  ctx.lineTo(W - 64, divY);
  ctx.stroke();
  ctx.restore();

  // Crisp White QR Frame
  const qrBoxSize = 376;
  const qrBoxX = (W - qrBoxSize) / 2;
  const qrBoxY = 696;
  ctx.save();
  ctx.shadowColor = spec.shadowColor;
  ctx.shadowBlur = 28;
  ctx.shadowOffsetY = 10;
  roundRectPath(ctx, qrBoxX, qrBoxY, qrBoxSize, qrBoxSize, 36);
  ctx.fillStyle = spec.qrBg;
  ctx.fill();
  ctx.restore();

  roundRectPath(ctx, qrBoxX, qrBoxY, qrBoxSize, qrBoxSize, 36);
  ctx.lineWidth = 2;
  ctx.strokeStyle = spec.qrBorder;
  ctx.stroke();

  const innerQrSize = 336;
  ctx.drawImage(
    qrCanvas,
    qrBoxX + (qrBoxSize - innerQrSize) / 2,
    qrBoxY + (qrBoxSize - innerQrSize) / 2,
    innerQrSize,
    innerQrSize
  );

  // Redemption Code Container
  const codeW = 580;
  const codeH = 82;
  const codeX = (W - codeW) / 2;
  const codeY = 1112;
  roundRectPath(ctx, codeX, codeY, codeW, codeH, 24);
  ctx.fillStyle = spec.codeBg;
  ctx.fill();
  ctx.lineWidth = 1.5;
  ctx.strokeStyle = spec.divider;
  ctx.stroke();

  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.font = '800 38px "SF Mono", "JetBrains Mono", ui-monospace, Menlo, monospace';
  ctx.fillStyle = spec.ink;
  ctx.fillText(promo.code, W / 2, codeY + codeH / 2 + 1);

  // Subtle unboxed instruction & expiry metadata
  ctx.font = '500 21px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.inkMuted;
  ctx.fillText(
    isEn
      ? 'Scan QR with Camera or Zalo to redeem'
      : 'Quét QR bằng Camera hoặc Zalo để quy đổi',
    W / 2,
    1228
  );

  const meta = `${isEn ? 'Uses' : 'Lượt'} ${promo.usedCount}/${promo.maxUses}  ·  ${
    isEn ? 'Valid until' : 'Hạn'
  } ${formatExpiry(promo.expiresAtMs, isEn)}`;
  ctx.font = '600 20px -apple-system, BlinkMacSystemFont, "SF Pro Text", "Segoe UI", sans-serif';
  ctx.fillStyle = spec.accent;
  ctx.fillText(meta, W / 2, 1266);

  // Subtle outer card border
  roundRectPath(ctx, 1.5, 1.5, W - 3, H - 3, 62.5);
  ctx.lineWidth = 3;
  ctx.strokeStyle = spec.border;
  ctx.stroke();

  ctx.restore();

  // Ticket side notches drawn softly using destination-out for genuine transparency
  ctx.save();
  ctx.globalCompositeOperation = 'destination-out';
  ctx.beginPath();
  ctx.arc(0, divY, 26, 0, Math.PI * 2);
  ctx.arc(W, divY, 26, 0, Math.PI * 2);
  ctx.fill();
  ctx.restore();

  return canvas.toDataURL('image/png', 1.0);
}

export function PromoQrDisplayModal({ promo, onClose }: PromoQrDisplayModalProps) {
  const { isEn, tr } = useI18n();
  const [cardStyle, setCardStyle] = useState<GiftCardStyle>('porcelain');
  const [cardDataUrl, setCardDataUrl] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);
  const [shareHint, setShareHint] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setCardDataUrl(null);
    renderGiftCardPng(promo, cardStyle, isEn)
      .then((url) => {
        if (active) setCardDataUrl(url);
      })
      .catch(() => {
        if (active) setCardDataUrl(null);
      });
    return () => {
      active = false;
    };
  }, [promo, cardStyle, isEn]);

  const handleCopy = useCallback(async () => {
    try {
      await navigator.clipboard.writeText(promo.code);
      setCopied(true);
      setTimeout(() => setCopied(false), 1600);
    } catch {
      // ignore clipboard errors
    }
  }, [promo.code]);

  const handleDownload = useCallback(() => {
    if (!cardDataUrl) return;
    const a = document.createElement('a');
    a.href = cardDataUrl;
    a.download = `tally-giftcard-${promo.code}.png`;
    document.body.appendChild(a);
    a.click();
    a.remove();
  }, [cardDataUrl, promo.code]);

  const handleShare = useCallback(async () => {
    if (!cardDataUrl) return;
    setShareHint(null);
    try {
      const res = await fetch(cardDataUrl);
      const blob = await res.blob();
      const file = new File([blob], `tally-giftcard-${promo.code}.png`, {
        type: 'image/png',
      });
      const redeemUrl = buildPromoQrPayload(promo.code);
      if (navigator.canShare && navigator.canShare({ files: [file] })) {
        await navigator.share({
          title: tr('Thẻ quà tặng Tally VIP', 'Tally VIP Gift Card'),
          text: tr(
            `Tặng bạn thẻ quà tặng Tally VIP (${formatDurationHeadline(promo.durationDays, false)}). Mã: ${promo.code}\nMở hoặc tải Tally để quy đổi: ${redeemUrl}`,
            `Here is your Tally VIP Gift Card (${formatDurationHeadline(promo.durationDays, true)}). Code: ${promo.code}\nOpen or download Tally to redeem: ${redeemUrl}`
          ),
          files: [file],
        });
        return;
      }
      handleDownload();
      setShareHint(tr('Đã tải ảnh Gift Card để bạn gửi đi.', 'Gift Card image downloaded for sharing.'));
    } catch (err) {
      if (err instanceof Error && err.name === 'AbortError') return;
      handleDownload();
    }
  }, [cardDataUrl, handleDownload, promo.code, promo.durationDays, tr]);

  return (
    <div
      className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label={tr(`Thẻ quà tặng ${promo.code}`, `Gift Card ${promo.code}`)}
    >
      <div className="w-full max-w-[344px] space-y-3">
        {/* Minimal top bar above the floating Apple-style card */}
        <div className="flex items-center justify-between px-1">
          <div className="flex items-center gap-2">
            {(Object.keys(CARD_STYLES) as GiftCardStyle[]).map((styleId) => {
              const s = CARD_STYLES[styleId];
              const active = cardStyle === styleId;
              return (
                <button
                  key={styleId}
                  type="button"
                  onClick={() => setCardStyle(styleId)}
                  aria-label={isEn ? s.labelEn : s.labelVi}
                  title={isEn ? s.labelEn : s.labelVi}
                  style={{ backgroundColor: s.swatch }}
                  className={`w-6 h-6 rounded-full border transition cursor-pointer ${
                    active
                      ? 'border-white ring-2 ring-white/70 scale-110'
                      : 'border-white/30 opacity-80 hover:opacity-100'
                  }`}
                />
              );
            })}
            <span className="text-[11px] font-semibold text-white/80 ml-1">
              {isEn ? CARD_STYLES[cardStyle].labelEn : CARD_STYLES[cardStyle].labelVi}
            </span>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label={tr('Đóng', 'Close')}
            className="w-8 h-8 rounded-full bg-white/15 hover:bg-white/25 text-white flex items-center justify-center cursor-pointer transition"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Floating Gift Card Preview (WYSIWYG PNG) */}
        <div className="relative mx-auto w-full rounded-[26px] shadow-[0_24px_60px_-12px_rgba(0,0,0,0.55)] overflow-hidden aspect-[900/1320] flex items-center justify-center bg-transparent">
          {cardDataUrl ? (
            <img
              src={cardDataUrl}
              alt={tr(`Thẻ quà tặng Tally VIP ${promo.code}`, `Tally VIP Gift Card ${promo.code}`)}
              className="w-full h-full object-contain select-none"
            />
          ) : (
            <div className="w-full h-full rounded-[26px] bg-white/90 flex items-center justify-center text-[12px] font-semibold text-[#5B6E64]">
              {tr('Đang tạo thẻ quà tặng...', 'Rendering Gift Card...')}
            </div>
          )}
        </div>

        {/* Crisp Action Row */}
        <div className="grid grid-cols-3 gap-2 pt-0.5">
          <button
            type="button"
            onClick={() => void handleCopy()}
            className="py-2.5 px-2 rounded-2xl bg-white/15 hover:bg-white/25 backdrop-blur-md text-white text-[11.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer transition"
          >
            {copied ? <Check className="w-3.5 h-3.5" /> : <Copy className="w-3.5 h-3.5" />}
            <span className="truncate">{copied ? tr('Đã chép', 'Copied') : tr('Chép mã', 'Copy')}</span>
          </button>
          <button
            type="button"
            onClick={handleDownload}
            disabled={!cardDataUrl}
            className="py-2.5 px-2 rounded-2xl bg-white/15 hover:bg-white/25 backdrop-blur-md text-white text-[11.5px] font-bold flex items-center justify-center gap-1.5 cursor-pointer transition disabled:opacity-45"
          >
            <Download className="w-3.5 h-3.5" />
            <span className="truncate">{tr('Tải PNG', 'Save PNG')}</span>
          </button>
          <button
            type="button"
            onClick={() => void handleShare()}
            disabled={!cardDataUrl}
            className="py-2.5 px-2 rounded-2xl bg-white hover:bg-[#F3F4F2] text-[#15201B] text-[11.5px] font-extrabold flex items-center justify-center gap-1.5 cursor-pointer transition disabled:opacity-45"
          >
            <Share2 className="w-3.5 h-3.5" />
            <span className="truncate">{tr('Chia sẻ', 'Share')}</span>
          </button>
        </div>

        {shareHint && (
          <p className="text-center text-[11px] font-medium text-white/80">{shareHint}</p>
        )}
      </div>
    </div>
  );
}
