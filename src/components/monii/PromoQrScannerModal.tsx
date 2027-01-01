import React, { useEffect, useRef, useState } from 'react';
import jsQR from 'jsqr';
import { Camera, ImagePlus, QrCode, X } from 'lucide-react';
import { extractPromoCodeFromQr } from '../../lib/subscriptionService';

interface PromoQrScannerModalProps {
  onClose: () => void;
  onDetected: (code: string) => void;
}

export function PromoQrScannerModal({ onClose, onDetected }: PromoQrScannerModalProps) {
  const videoRef = useRef<HTMLVideoElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const rafRef = useRef<number | null>(null);
  const handledRef = useRef(false);

  const [cameraError, setCameraError] = useState<string | null>(null);
  const [cameraReady, setCameraReady] = useState(false);
  const [scanNotice, setScanNotice] = useState<string | null>(null);

  const stopCamera = () => {
    if (rafRef.current !== null) {
      cancelAnimationFrame(rafRef.current);
      rafRef.current = null;
    }
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
  };

  const handleRawPayload = (raw: string): boolean => {
    if (handledRef.current) return true;
    const code = extractPromoCodeFromQr(raw);
    if (!code) {
      setScanNotice('Mã QR không phải mã quà tặng Tally hợp lệ.');
      return false;
    }
    handledRef.current = true;
    stopCamera();
    onDetected(code);
    return true;
  };

  useEffect(() => {
    let cancelled = false;

    const startCamera = async () => {
      if (!navigator.mediaDevices?.getUserMedia) {
        setCameraError('Trình duyệt này không hỗ trợ mở camera trực tiếp. Hãy chọn ảnh mã QR từ thiết bị.');
        return;
      }
      try {
        const stream = await navigator.mediaDevices.getUserMedia({
          video: { facingMode: { ideal: 'environment' } },
          audio: false,
        });
        if (cancelled) {
          stream.getTracks().forEach((t) => t.stop());
          return;
        }
        streamRef.current = stream;
        const video = videoRef.current;
        if (!video) return;
        video.srcObject = stream;
        await video.play();
        setCameraReady(true);

        const tick = () => {
          if (cancelled || handledRef.current) return;
          const v = videoRef.current;
          const c = canvasRef.current;
          if (v && c && v.readyState >= 2 && v.videoWidth > 0 && v.videoHeight > 0) {
            const maxDim = 640;
            const scale = Math.min(1, maxDim / Math.max(v.videoWidth, v.videoHeight));
            const w = Math.floor(v.videoWidth * scale);
            const h = Math.floor(v.videoHeight * scale);
            c.width = w;
            c.height = h;
            const ctx = c.getContext('2d', { willReadFrequently: true });
            if (ctx) {
              ctx.drawImage(v, 0, 0, w, h);
              const imgData = ctx.getImageData(0, 0, w, h);
              const result = jsQR(imgData.data, w, h, { inversionAttempts: 'attemptBoth' });
              if (result?.data && handleRawPayload(result.data)) {
                return;
              }
            }
          }
          rafRef.current = requestAnimationFrame(tick);
        };
        rafRef.current = requestAnimationFrame(tick);
      } catch {
        if (!cancelled) {
          setCameraError('Không thể mở camera (chưa cấp quyền hoặc thiết bị không có camera). Bạn có thể chọn ảnh mã QR bên dưới.');
        }
      }
    };

    void startCamera();

    return () => {
      cancelled = true;
      stopCamera();
    };
  }, []);

  const handleImagePick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    setScanNotice(null);

    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const c = canvasRef.current || document.createElement('canvas');
        const maxDim = 1280;
        const scale = Math.min(1, maxDim / Math.max(img.width, img.height));
        const w = Math.max(1, Math.floor(img.width * scale));
        const h = Math.max(1, Math.floor(img.height * scale));
        c.width = w;
        c.height = h;
        const ctx = c.getContext('2d', { willReadFrequently: true });
        if (!ctx) return;
        ctx.drawImage(img, 0, 0, w, h);
        const imgData = ctx.getImageData(0, 0, w, h);
        const result = jsQR(imgData.data, w, h, { inversionAttempts: 'attemptBoth' });
        if (!result?.data) {
          setScanNotice('Không tìm thấy mã QR trong ảnh này. Hãy thử ảnh rõ nét hơn.');
          return;
        }
        handleRawPayload(result.data);
      };
      img.onerror = () => {
        setScanNotice('Không đọc được định dạng ảnh này.');
      };
      img.src = String(reader.result || '');
    };
    reader.readAsDataURL(file);
  };

  return (
    <div
      className="fixed inset-0 z-50 bg-black/70 backdrop-blur-xs flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      aria-label="Quét QR quy đổi mã quà tặng"
    >
      <div className="w-full max-w-sm rounded-[28px] bg-white dark:bg-[#1A2420] border border-[#DCE5DC] dark:border-[#2E3F36] p-4 space-y-3 shadow-2xl">
        <div className="flex items-center justify-between gap-2">
          <div className="flex items-center gap-2">
            <div className="w-8 h-8 rounded-xl bg-[#E7F1E8] dark:bg-[#243B2E] text-[#28543A] dark:text-[#A8DFBA] flex items-center justify-center">
              <QrCode className="w-4 h-4" />
            </div>
            <div>
              <h3 className="text-[14px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB]">
                Quét QR mã quà tặng
              </h3>
              <p className="text-[10.5px] text-[#66786F] dark:text-[#96ACA0]">
                Đưa mã QR vào khung hoặc chọn ảnh từ máy
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={() => {
              stopCamera();
              onClose();
            }}
            aria-label="Đóng"
            className="w-8 h-8 rounded-full bg-[#F2F5F3] dark:bg-[#24302B] flex items-center justify-center text-[#31443A] dark:text-[#CFE1D6] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="relative aspect-square w-full overflow-hidden rounded-2xl bg-[#0F1713] flex items-center justify-center">
          <video
            ref={videoRef}
            playsInline
            muted
            className={`w-full h-full object-cover ${cameraError ? 'hidden' : 'block'}`}
          />
          {!cameraError && (
            <div className="pointer-events-none absolute inset-0 flex items-center justify-center">
              <div className="w-52 h-52 rounded-2xl border-2 border-white/90 shadow-[0_0_0_999px_rgba(0,0,0,0.35)] relative">
                <span className="absolute -top-0.5 -left-0.5 w-6 h-6 border-t-4 border-l-4 border-[#8ED19C] rounded-tl-xl" />
                <span className="absolute -top-0.5 -right-0.5 w-6 h-6 border-t-4 border-r-4 border-[#8ED19C] rounded-tr-xl" />
                <span className="absolute -bottom-0.5 -left-0.5 w-6 h-6 border-b-4 border-l-4 border-[#8ED19C] rounded-bl-xl" />
                <span className="absolute -bottom-0.5 -right-0.5 w-6 h-6 border-b-4 border-r-4 border-[#8ED19C] rounded-br-xl" />
              </div>
            </div>
          )}
          {!cameraError && !cameraReady && (
            <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 text-white/85 text-[11.5px] font-semibold">
              <Camera className="w-6 h-6 animate-pulse" />
              <span>Đang mở camera...</span>
            </div>
          )}
          {cameraError && (
            <div className="px-5 text-center space-y-2 text-[#DCE8E0]">
              <Camera className="w-7 h-7 mx-auto opacity-70" />
              <p className="text-[11.5px] leading-relaxed">{cameraError}</p>
            </div>
          )}
          <canvas ref={canvasRef} className="hidden" />
        </div>

        {scanNotice && (
          <p className="text-[11px] font-semibold text-[#B91C1C] dark:text-[#FCA5A5] text-center">
            {scanNotice}
          </p>
        )}

        <input
          ref={fileInputRef}
          type="file"
          accept="image/*"
          className="hidden"
          onChange={handleImagePick}
        />

        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            className="py-2.5 px-3 rounded-xl bg-[#EEF4EF] dark:bg-[#24322B] text-[#28543A] dark:text-[#A8DFBA] text-[12px] font-bold flex items-center justify-center gap-1.5 cursor-pointer"
          >
            <ImagePlus className="w-4 h-4" />
            <span>Chọn ảnh QR</span>
          </button>
          <button
            type="button"
            onClick={() => {
              stopCamera();
              onClose();
            }}
            className="py-2.5 px-3 rounded-xl bg-[#F5F7F6] dark:bg-[#232D28] text-[#4C5F55] dark:text-[#B4C8BC] text-[12px] font-bold cursor-pointer"
          >
            Đóng
          </button>
        </div>
      </div>
    </div>
  );
}
