import React from 'react';
import {
  ArrowLeft,
  ArrowRight,
  CalendarDays,
  Camera,
  FileText,
  PieChart,
  Wallet,
  X,
} from 'lucide-react';
import type { MoniiTab } from '../../types/monii';

export interface TourStep {
  tab: MoniiTab;
  title: string;
  description: string;
  tip: string;
  icon: React.ComponentType<{ className?: string }>;
  placement: 'BOTTOM' | 'TOP';
}

export const TOUR_STEPS: TourStep[] = [
  {
    tab: 'CALENDAR',
    title: 'Thẻ số dư & Hạn mức thông minh',
    description:
      'Chạm vào nhãn KHẢ DỰNG THÁNG hoặc biểu tượng ví để chuyển đổi nhanh giữa Số dư khả dụng, Hạn mức còn lại và Tiết kiệm tháng.',
    tip: 'Thanh gợi ý phía dưới tự cảnh báo % ngân sách đã sử dụng.',
    icon: Wallet,
    placement: 'BOTTOM',
  },
  {
    tab: 'CALENDAR',
    title: 'Lịch chi tiêu nhiệt màu',
    description:
      'Các ngày được tô màu tự động theo mức chi (<100k xanh, 100k–500k cam, >500k hồng). Chạm bất kỳ ngày nào để xem chi tiết hoặc thêm giao dịch.',
    tip: 'Nút Ảnh ở góc phải mở nhanh toàn bộ ảnh bữa ăn/hóa đơn trong tháng.',
    icon: CalendarDays,
    placement: 'TOP',
  },
  {
    tab: 'CALENDAR',
    title: 'Ghi nhanh bằng Camera & Giọng nói',
    description:
      'Dùng 2 nút tròn ở góc phải dưới để tải ảnh hóa đơn hoặc đọc tiếng Việt tự nhiên như “Ăn sáng bánh mì 35k”.',
    tip: 'Hệ thống tự tách số tiền, tiêu đề và chọn danh mục phù hợp.',
    icon: Camera,
    placement: 'TOP',
  },
  {
    tab: 'BILLS',
    title: 'Quản lý hóa đơn định kỳ',
    description:
      'Theo dõi tiền nhà, internet, điện nước sắp đến hạn. Đánh dấu đã trả để tự động ghi nhận khoản chi vào đúng ngày trên lịch.',
    tip: 'Có thể lọc nhanh theo Chưa trả / Đã trả.',
    icon: FileText,
    placement: 'BOTTOM',
  },
  {
    tab: 'STATS',
    title: 'Thống kê & Cá nhân hóa',
    description:
      'Xem cơ cấu chi tiêu theo biểu đồ tròn, top ngày chi cao nhất và tùy chỉnh hạn mức / ngưỡng màu trong tab Cá nhân.',
    tip: 'Bạn có thể mở lại hướng dẫn này bất cứ lúc nào trong tab Cá nhân.',
    icon: PieChart,
    placement: 'BOTTOM',
  },
];

interface GuidedTourProps {
  stepIndex: number;
  onPrev: () => void;
  onNext: () => void;
  onClose: () => void;
}

export function GuidedTourOverlay({
  stepIndex,
  onPrev,
  onNext,
  onClose,
}: GuidedTourProps) {
  const step = TOUR_STEPS[stepIndex] ?? TOUR_STEPS[0];
  const Icon = step.icon;
  const isFirst = stepIndex === 0;
  const isLast = stepIndex === TOUR_STEPS.length - 1;
  const progressPct = Math.round(((stepIndex + 1) / TOUR_STEPS.length) * 100);

  return (
    <div
      className={`absolute inset-0 z-50 flex flex-col px-4 py-5 bg-[#0E1813]/42 backdrop-blur-[1.5px] ${
        step.placement === 'TOP' ? 'justify-start pt-16' : 'justify-end pb-24'
      }`}
    >
      <div className="rounded-[24px] bg-white dark:bg-[#18221E] text-[#1D2F26] dark:text-[#E7F2EB] p-4 shadow-[0_24px_48px_-16px_rgba(14,24,19,0.5)] border border-[#E2EBE3] dark:border-[#2C3D35] space-y-3">
        {/* Progress Header */}
        <div className="flex items-center justify-between gap-2">
          <div className="inline-flex items-center gap-2">
            <span className="w-8 h-8 rounded-xl bg-[#E5F0E5] dark:bg-[#274032] text-[#285038] dark:text-[#9EE0AC] flex items-center justify-center">
              <Icon className="w-4 h-4" />
            </span>
            <span className="text-[11px] font-bold text-[#4D6E59] dark:text-[#9FD3AC] tabular-nums">
              Hướng dẫn {stepIndex + 1} / {TOUR_STEPS.length}
            </span>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng hướng dẫn"
            className="w-7 h-7 rounded-full hover:bg-[#EFF4EF] dark:hover:bg-[#25332C] text-[#6B7E74] flex items-center justify-center cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        {/* Thin progress track */}
        <div className="h-1 rounded-full bg-[#EDF3ED] dark:bg-[#24322B] overflow-hidden">
          <div
            className="h-full rounded-full bg-[#2E553E] dark:bg-[#8ED19C] transition-all duration-200"
            style={{ width: `${progressPct}%` }}
          />
        </div>

        {/* Copy */}
        <div className="space-y-1.5">
          <h3 className="text-[15.5px] font-extrabold tracking-tight">{step.title}</h3>
          <p className="text-[12.5px] leading-[1.55] text-[#566A5F] dark:text-[#A9BEB2]">
            {step.description}
          </p>
          <p className="text-[11.5px] font-semibold text-[#2E6245] dark:text-[#8ED19C]">
            Mẹo: {step.tip}
          </p>
        </div>

        {/* Actions */}
        <div className="pt-1 flex items-center justify-between gap-2">
          <button
            type="button"
            onClick={onClose}
            className="text-[12px] font-semibold text-[#6F8278] dark:text-[#93A89C] hover:text-[#1F352A] px-2 py-1.5 cursor-pointer"
          >
            Bỏ qua
          </button>

          <div className="flex items-center gap-2">
            {!isFirst && (
              <button
                type="button"
                onClick={onPrev}
                className="inline-flex items-center gap-1 px-3 py-2 rounded-xl bg-[#EEF3EE] dark:bg-[#24322B] text-[#223E2F] dark:text-[#D9ECE0] text-[12px] font-bold hover:brightness-95 transition cursor-pointer"
              >
                <ArrowLeft className="w-3.5 h-3.5" />
                <span>Trước</span>
              </button>
            )}
            <button
              type="button"
              onClick={isLast ? onClose : onNext}
              className="inline-flex items-center gap-1 px-4 py-2 rounded-xl bg-[#2B4A38] hover:bg-[#213A2B] text-white text-[12px] font-bold transition cursor-pointer"
            >
              <span>{isLast ? 'Hoàn tất' : 'Tiếp theo'}</span>
              {!isLast && <ArrowRight className="w-3.5 h-3.5" />}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
