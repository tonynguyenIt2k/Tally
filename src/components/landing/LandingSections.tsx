import React, { useEffect, useState } from 'react';
import { ChevronDown, X } from 'lucide-react';

export type LegalDocType = 'PRIVACY' | 'TERMS' | null;

const PRIVACY_PILLARS = [
  {
    index: '01',
    title: 'Dữ liệu thuộc về bạn',
    description:
      'Mọi khoản thu chi được lưu cục bộ ngay trên điện thoại. Chỉ đồng bộ đám mây riêng tư khi bạn chủ động đăng nhập tài khoản Google hoặc Email.',
  },
  {
    index: '02',
    title: 'Không quảng cáo, không bán dữ liệu',
    description:
      'Không gắn mạng quảng cáo bên thứ ba, không theo dõi thói quen mua sắm và không chèn banner làm phiền trong lúc ghi chép hàng ngày.',
  },
  {
    index: '03',
    title: 'Không bao giờ hỏi mật khẩu ngân hàng',
    description:
      'Tính năng tự ghi chỉ đọc thông báo biến động số dư do chính điện thoại của bạn nhận được khi bạn chủ động cấp quyền — không kết nối tài khoản ngân hàng.',
  },
];

const FAQ_ITEMS = [
  {
    question: 'Tally có miễn phí hoàn toàn không?',
    answer:
      'Có. Toàn bộ tính năng chính gồm lịch chi tiêu nhiệt màu, chụp ảnh hóa đơn vuông, ghi chép giọng nói, bản đồ chi tiêu và tự ghi biến động số dư đều miễn phí và không có quảng cáo.',
  },
  {
    question: 'Cài đặt tệp APK ngoài Play Store có an toàn không?',
    answer:
      'Tệp APK được đóng gói và ký chính thức từ hệ thống phát hành của Tally, đi kèm mã kiểm tra SHA-1 công khai. Bạn chỉ cần cấp quyền cài đặt từ trình duyệt một lần duy nhất trên Android 8.0 trở lên.',
  },
  {
    question: 'Tally có cần mình đăng nhập vào ứng dụng ngân hàng không?',
    answer:
      'Không. Tally tuyệt đối không yêu cầu mật khẩu, mã OTP hay quyền truy cập tài khoản ngân hàng. Khi bạn bật tính năng tự ghi, ứng dụng chỉ phân tích nội dung thông báo giao dịch hiển thị trên máy.',
  },
  {
    question: 'Không đăng nhập tài khoản có dùng được không?',
    answer:
      'Có. Bạn có thể dùng chế độ Offline hoàn toàn — dữ liệu lưu an toàn ngay trên thiết bị. Khi muốn đồng bộ sang máy khác hoặc sao lưu riêng tư, chỉ cần đăng nhập bằng Google hoặc Email bất kỳ lúc nào.',
  },
  {
    question: 'Khi có phiên bản mới mình có phải tự lên web tải lại không?',
    answer:
      'Không cần. Ứng dụng Tally sẽ tự kiểm tra bản cập nhật mới, hiển thị thông báo kèm thay đổi chính và tải thẳng bản cài đặt ngay bên trong ứng dụng.',
  },
];

export function PrivacyPillarsSection() {
  return (
    <section
      id="bao-mat"
      className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-14 lg:py-20 scroll-mt-20"
    >
      <div className="max-w-xl mb-10 lg:mb-12">
        <h2
          className="font-bold tracking-[-0.03em] text-[#101E17] leading-[1.12] mb-3"
          style={{
            fontSize: 'clamp(1.8rem, 3vw, 2.4rem)',
            textWrap: 'balance',
          }}
        >
          Thiết kế xoay quanh sự riêng tư của tài chính cá nhân
        </h2>
        <p className="text-[15.5px] leading-[1.6] text-[#4C6055]">
          Chi tiêu hàng ngày là dữ liệu nhạy cảm. Tally chỉ xin đúng những quyền
          bạn thực sự bật và không chia sẻ thông tin với bất kỳ bên quảng cáo nào.
        </p>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-3 gap-8 lg:gap-10">
        {PRIVACY_PILLARS.map((pillar) => (
          <div
            key={pillar.index}
            className="pt-6 border-t border-[#CDD9CE] flex flex-col"
          >
            <span className="text-[12.5px] font-mono tabular-nums text-[#52665B] mb-2">
              {pillar.index}
            </span>
            <h3 className="text-[18px] font-bold tracking-[-0.015em] text-[#14251D] mb-2.5">
              {pillar.title}
            </h3>
            <p className="text-[14.5px] leading-[1.65] text-[#4C6055]">
              {pillar.description}
            </p>
          </div>
        ))}
      </div>
    </section>
  );
}

export function FaqSection() {
  const [openIdx, setOpenIdx] = useState<number | null>(0);

  return (
    <section
      id="hoi-dap"
      className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-14 lg:py-20 scroll-mt-20"
    >
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-14 items-start">
        <div className="lg:col-span-4">
          <h2
            className="font-bold tracking-[-0.03em] text-[#101E17] leading-[1.12] mb-3"
            style={{
              fontSize: 'clamp(1.75rem, 2.8vw, 2.25rem)',
              textWrap: 'balance',
            }}
          >
            Câu hỏi thường gặp
          </h2>
          <p className="text-[15px] leading-[1.6] text-[#4C6055]">
            Mọi thông tin cần biết trước khi tải và bắt đầu dùng Tally trên điện
            thoại Android.
          </p>
        </div>

        <div className="lg:col-span-8 divide-y divide-[#DCE5DC] border-y border-[#DCE5DC]">
          {FAQ_ITEMS.map((item, idx) => {
            const isOpen = openIdx === idx;
            return (
              <div key={item.question}>
                <button
                  type="button"
                  aria-expanded={isOpen}
                  onClick={() => setOpenIdx(isOpen ? null : idx)}
                  className="w-full py-5 flex items-center justify-between gap-6 text-left cursor-pointer group"
                >
                  <span className="text-[15.5px] font-semibold text-[#14251D] group-hover:text-[#234031] transition-colors">
                    {item.question}
                  </span>
                  <ChevronDown
                    className={`w-4.5 h-4.5 text-[#52665B] shrink-0 transition-transform duration-200 ${
                      isOpen ? 'rotate-180 text-[#14251D]' : ''
                    }`}
                  />
                </button>
                {isOpen && (
                  <p className="pb-5 pr-8 text-[14.5px] leading-[1.65] text-[#4C6055]">
                    {item.answer}
                  </p>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
}

export function LegalModal({
  doc,
  onClose,
}: {
  doc: LegalDocType;
  onClose: () => void;
}) {
  useEffect(() => {
    if (!doc) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [doc, onClose]);

  if (!doc) return null;

  const isPrivacy = doc === 'PRIVACY';

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-[#0E1A14]/55 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="legal-modal-title"
      onClick={onClose}
    >
      <div
        className="w-full max-w-xl max-h-[82vh] bg-white rounded-2xl border border-[#DCE5DC] shadow-[0_24px_60px_-20px_rgba(16,30,23,0.35)] flex flex-col overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="px-6 py-4 border-b border-[#E6ECE6] flex items-center justify-between gap-4">
          <h3
            id="legal-modal-title"
            className="text-[17px] font-bold text-[#14251D]"
          >
            {isPrivacy ? 'Chính sách bảo mật' : 'Điều khoản sử dụng'}
          </h3>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng hộp thoại"
            className="w-8 h-8 rounded-lg flex items-center justify-center text-[#52665B] hover:bg-[#EEF3EE] hover:text-[#14251D] transition-colors cursor-pointer"
          >
            <X className="w-4.5 h-4.5" />
          </button>
        </div>

        <div className="px-6 py-5 overflow-y-auto space-y-4 text-[14.5px] leading-[1.65] text-[#4C6055] soft-scroll">
          {isPrivacy ? (
            <>
              <p>
                Tally tôn trọng quyền riêng tư tài chính của bạn. Chính sách này
                áp dụng cho cả ứng dụng Tally trên Android và trang giới thiệu
                trực tuyến.
              </p>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  1. Dữ liệu bạn chủ động lưu trữ
                </h4>
                <p>
                  Các khoản thu chi, hóa đơn, ảnh chụp biên lai và ghi chú được
                  lưu trực tiếp trên thiết bị. Nếu bạn đăng nhập bằng Google hoặc
                  Email, dữ liệu sẽ được đồng bộ riêng tư theo đúng tài khoản đó.
                </p>
              </div>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  2. Quyền truy cập trên thiết bị
                </h4>
                <p>
                  Camera chỉ hoạt động khi bạn mở màn chụp hóa đơn. Micro chỉ bật
                  khi bạn bấm nút nhập giọng nói. Quyền đọc thông báo ngân hàng và
                  vị trí hoàn toàn tùy chọn và có thể tắt bất kỳ lúc nào trong
                  Cài đặt Android.
                </p>
              </div>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  3. Không quảng cáo & không bán dữ liệu
                </h4>
                <p>
                  Tally không chia sẻ, cho thuê hoặc bán thông tin chi tiêu của
                  bạn cho bất kỳ bên thứ ba nào phục vụ mục đích quảng cáo.
                </p>
              </div>
            </>
          ) : (
            <>
              <p>
                Khi tải xuống và sử dụng ứng dụng Tally, bạn đồng ý với các điều
                khoản sử dụng cơ bản dưới đây.
              </p>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  1. Mục đích sử dụng
                </h4>
                <p>
                  Tally là công cụ hỗ trợ ghi chép và theo dõi chi tiêu cá nhân.
                  Ứng dụng không cung cấp dịch vụ ngân hàng, tín dụng hay tư vấn
                  đầu tư tài chính.
                </p>
              </div>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  2. Trách nhiệm với dữ liệu cá nhân
                </h4>
                <p>
                  Bạn chịu trách nhiệm bảo mật tài khoản Google/Email đã liên kết
                  và kiểm tra lại các khoản giao dịch do tính năng tự ghi hoặc
                  giọng nói nhận diện.
                </p>
              </div>
              <div>
                <h4 className="font-semibold text-[#14251D] mb-1">
                  3. Cập nhật ứng dụng
                </h4>
                <p>
                  Các phiên bản mới có thể được phát hành để sửa lỗi, tối ưu hiệu
                  năng hoặc bổ sung tính năng. Ứng dụng sẽ thông báo trước khi
                  bạn quyết định cập nhật.
                </p>
              </div>
            </>
          )}
          <p className="text-[12.5px] text-[#6B7E74] pt-2 border-t border-[#EAEFEA]">
            Cập nhật lần cuối: 30/12/2026
          </p>
        </div>
      </div>
    </div>
  );
}
