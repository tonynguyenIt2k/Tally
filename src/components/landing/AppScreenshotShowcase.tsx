import React, { useState } from 'react';
import {
  Bell,
  Calendar,
  Camera,
  Check,
  ChevronLeft,
  ChevronRight,
  FileText,
  FlashlightOff,
  Image as ImageIcon,
  MapPin,
  Mic,
  PieChart,
  RefreshCw,
  User,
} from 'lucide-react';
import { IPhoneMockup, type TitaniumFinish } from './IPhoneMockup';
import camReceiptImg from '../../assets/images/tally_cam_receipt_1798626185678.jpg';
import deskMapImg from '../../assets/images/tally_desk_map_1798626186760.jpg';

type ScreenKey = 'CALENDAR' | 'CAMERA' | 'STATS' | 'BILLS';

const SCREENS: Array<{
  key: ScreenKey;
  index: string;
  label: string;
  caption: string;
}> = [
  {
    key: 'CALENDAR',
    index: '01',
    label: 'Lịch chi tiêu',
    caption: 'Ô ngày đổi màu theo hạn mức tháng, thao tác nhanh ảnh & giọng nói.',
  },
  {
    key: 'CAMERA',
    index: '02',
    label: 'Tally Cam',
    caption: 'Chụp hóa đơn khung vuông 1:1, flash, zoom 1×/2× lưu thẳng lên lịch.',
  },
  {
    key: 'STATS',
    index: '03',
    label: 'Thống kê & Bản đồ',
    caption: 'Gom cụm chi tiêu theo khu vực GPS và phân bổ theo từng nhóm.',
  },
  {
    key: 'BILLS',
    index: '04',
    label: 'Hóa đơn & Tự ghi',
    caption: 'Nhắc lịch đóng định kỳ và tự bắt biến động số dư từ ngân hàng.',
  },
];

const CALENDAR_CELLS: Array<{
  day: number;
  amt?: string;
  tone: 'empty' | 'low' | 'mid' | 'high' | 'today';
}> = [
  { day: 1, amt: '-120k', tone: 'low' },
  { day: 2, amt: '-45k', tone: 'low' },
  { day: 3, amt: '-380k', tone: 'mid' },
  { day: 4, tone: 'empty' },
  { day: 5, amt: '-95k', tone: 'low' },
  { day: 6, amt: '-1,2tr', tone: 'high' },
  { day: 7, amt: '-210k', tone: 'mid' },
  { day: 8, amt: '-65k', tone: 'low' },
  { day: 9, tone: 'empty' },
  { day: 10, amt: '-520k', tone: 'mid' },
  { day: 11, amt: '-40k', tone: 'low' },
  { day: 12, amt: '-185k', tone: 'low' },
  { day: 13, amt: '-850k', tone: 'high' },
  { day: 14, amt: '-130k', tone: 'low' },
  { day: 15, amt: '+12tr', tone: 'low' },
  { day: 16, amt: '-290k', tone: 'mid' },
  { day: 17, amt: '-75k', tone: 'low' },
  { day: 18, amt: '-150k', tone: 'low' },
  { day: 19, tone: 'empty' },
  { day: 20, amt: '-410k', tone: 'mid' },
  { day: 21, amt: '-55k', tone: 'today' },
];

const TONE_CLASS: Record<'empty' | 'low' | 'mid' | 'high' | 'today', string> = {
  empty: 'bg-[#F2F5F2] text-[#83948B]',
  low: 'bg-[#E2F1E5] text-[#194729]',
  mid: 'bg-[#F8E4B7] text-[#6E4506]',
  high: 'bg-[#F5CAC5] text-[#7A1E19]',
  today: 'bg-[#1D382A] text-white',
};

function MiniBottomNav({ active }: { active: 'CAL' | 'BILLS' | 'STATS' | 'PROFILE' }) {
  return (
    <div className="h-11 border-t border-[#E6ECE6] bg-white/95 px-2 grid grid-cols-4 items-center shrink-0">
      {[
        { id: 'CAL', label: 'Lịch', Icon: Calendar },
        { id: 'BILLS', label: 'Hóa đơn', Icon: FileText },
        { id: 'STATS', label: 'Thống kê', Icon: PieChart },
        { id: 'PROFILE', label: 'Cá nhân', Icon: User },
      ].map(({ id, label, Icon }) => {
        const isActive = active === id;
        return (
          <div
            key={id}
            className={`flex flex-col items-center gap-0.5 text-[8.5px] font-semibold ${
              isActive ? 'text-[#1D382A]' : 'text-[#7C8E84]'
            }`}
          >
            <Icon className="w-3.5 h-3.5" strokeWidth={isActive ? 2.4 : 1.75} />
            <span>{label}</span>
          </div>
        );
      })}
    </div>
  );
}

function CalendarScreen({ finish }: { finish: TitaniumFinish }) {
  return (
    <IPhoneMockup finish={finish}>
      <div className="px-3.5 pt-1 pb-2 flex items-center justify-between">
        <div>
          <p className="text-[13px] font-bold tracking-[-0.02em] text-[#152B20] leading-tight">
            Tally
          </p>
          <p className="text-[8.5px] text-[#64776D]">Tháng 12, 2026</p>
        </div>
        <div className="flex items-center gap-1 text-[#2E4639]">
          <ChevronLeft className="w-3.5 h-3.5" />
          <ChevronRight className="w-3.5 h-3.5" />
        </div>
      </div>

      <div className="mx-2.5 rounded-2xl bg-[linear-gradient(135deg,#1D382A_0%,#2C513D_100%)] text-white p-3 mb-2">
        <p className="text-[8.5px] opacity-75">Khả dụng tháng</p>
        <p className="text-[17px] font-bold tracking-tight tabular-nums mt-0.5">
          11.420.000 ₫
        </p>
        <div className="mt-2 pt-2 border-t border-white/15 flex items-center justify-between text-[8.5px] opacity-90 tabular-nums">
          <span>Chi: -3.580k</span>
          <span>Thu: +15.000k</span>
        </div>
      </div>

      <div className="relative mx-2.5 flex-1 min-h-0 rounded-2xl bg-white border border-[#E4EBE4] p-2 flex flex-col">
        <div className="grid grid-cols-7 text-center text-[8px] font-semibold text-[#7A8C82] mb-1">
          {['T2', 'T3', 'T4', 'T5', 'T6', 'T7', 'CN'].map((d) => (
            <span key={d}>{d}</span>
          ))}
        </div>
        <div className="grid grid-cols-7 gap-1 flex-1">
          {CALENDAR_CELLS.map((cell) => (
            <div
              key={cell.day}
              className={`rounded-md p-0.5 flex flex-col justify-between items-center ${TONE_CLASS[cell.tone]}`}
            >
              <span className="text-[8px] font-semibold tabular-nums leading-none mt-0.5">
                {cell.day}
              </span>
              <span className="text-[6.5px] font-bold tabular-nums leading-none mb-0.5 truncate max-w-full">
                {cell.amt ?? ''}
              </span>
            </div>
          ))}
        </div>

        <div className="absolute right-2 bottom-2 flex flex-col gap-1.5">
          <span className="w-6.5 h-6.5 rounded-full bg-[#1D382A] text-white flex items-center justify-center shadow-sm">
            <Camera className="w-3 h-3" />
          </span>
          <span className="w-6.5 h-6.5 rounded-full bg-[#3A604B] text-white flex items-center justify-center shadow-sm">
            <Mic className="w-3 h-3" />
          </span>
        </div>
      </div>

      <div className="h-1.5 shrink-0" />
      <MiniBottomNav active="CAL" />
    </IPhoneMockup>
  );
}

function CameraScreen({ finish }: { finish: TitaniumFinish }) {
  return (
    <IPhoneMockup finish={finish} darkScreen>
      <div className="px-3.5 pt-1 pb-2 flex items-center justify-between text-white/90">
        <span className="w-6.5 h-6.5 rounded-full bg-white/10 flex items-center justify-center">
          <FlashlightOff className="w-3 h-3" />
        </span>
        <span className="text-[9.5px] font-semibold tabular-nums">
          Tally Cam · 21/12
        </span>
        <span className="w-6.5 h-6.5 rounded-full bg-white/10 flex items-center justify-center text-[11px]">
          ×
        </span>
      </div>

      <div className="flex-1 flex flex-col items-center justify-center px-3 gap-2.5">
        <div className="relative w-full aspect-square rounded-[20px] overflow-hidden border border-white/15 bg-[#1B241F]">
          <img
            src={camReceiptImg}
            alt="Ảnh chụp ly cà phê và hóa đơn khung vuông trong Tally Cam"
            referrerPolicy="no-referrer"
            className="w-full h-full object-cover"
          />
          <div className="absolute bottom-2 left-1/2 -translate-x-1/2 flex items-center gap-0.5 p-0.5 rounded-full bg-black/55 text-[8.5px] font-bold">
            <span className="px-2 py-0.5 rounded-full bg-[#F5D275] text-[#172A21]">
              1×
            </span>
            <span className="px-2 py-0.5 text-white/85">2×</span>
          </div>
        </div>
        <p className="text-[8.5px] text-white/70 text-center">
          Chụp nhanh · Lưu thẳng vào ô ngày
        </p>
      </div>

      <div className="pb-3 pt-2 px-5 flex items-center justify-between">
        <span className="w-7.5 h-7.5 rounded-full bg-white/12 flex items-center justify-center text-white/90">
          <ImageIcon className="w-3.5 h-3.5" />
        </span>
        <span className="w-11.5 h-11.5 rounded-full border-[2.5px] border-[#F5D275] flex items-center justify-center">
          <span className="w-9 h-9 rounded-full bg-white" />
        </span>
        <span className="w-7.5 h-7.5 rounded-full bg-white/12 flex items-center justify-center text-white/90">
          <RefreshCw className="w-3.5 h-3.5" />
        </span>
      </div>
    </IPhoneMockup>
  );
}

function StatsMapScreen({ finish }: { finish: TitaniumFinish }) {
  return (
    <IPhoneMockup finish={finish}>
      <div className="px-3.5 pt-1 pb-2">
        <p className="text-[13px] font-bold tracking-[-0.02em] text-[#152B20]">
          Thống kê
        </p>
        <div className="mt-1.5 grid grid-cols-3 p-0.5 rounded-lg bg-[#E4ECE4] text-[8.5px] font-semibold">
          <span className="text-center py-1 text-[#586C61]">Danh mục</span>
          <span className="text-center py-1 text-[#586C61]">Lịch</span>
          <span className="text-center py-1 rounded-md bg-white text-[#152B20] shadow-xs">
            Bản đồ
          </span>
        </div>
      </div>

      <div className="mx-2.5 flex-1 min-h-0 rounded-2xl overflow-hidden border border-[#DCE5DC] bg-[#E3EBE4] relative flex flex-col">
        <img
          src={deskMapImg}
          alt="Bản đồ chi tiêu khu vực trong ứng dụng Tally"
          referrerPolicy="no-referrer"
          className="w-full h-full object-cover"
        />
        <div className="absolute inset-x-2 bottom-2 rounded-xl bg-white/95 backdrop-blur-sm p-2.5 border border-[#DCE5DC]">
          <div className="flex items-center gap-1 text-[9.5px] font-bold text-[#152B20]">
            <MapPin className="w-3 h-3 text-[#234031]" />
            <span>Khu vực chi nhiều nhất</span>
          </div>
          <div className="mt-1.5 space-y-1 text-[8.5px] tabular-nums">
            <div className="flex items-center justify-between text-[#364B40]">
              <span>Quận 1 · Ăn & Cà phê</span>
              <span className="font-bold text-[#152B20]">1.420k</span>
            </div>
            <div className="h-1 rounded-full bg-[#E6ECE6] overflow-hidden">
              <div className="h-full w-[72%] bg-[#1D382A] rounded-full" />
            </div>
            <div className="flex items-center justify-between text-[#364B40] pt-0.5">
              <span>Bình Thạnh · Di chuyển</span>
              <span className="font-bold text-[#152B20]">560k</span>
            </div>
            <div className="h-1 rounded-full bg-[#E6ECE6] overflow-hidden">
              <div className="h-full w-[38%] bg-[#5B8A68] rounded-full" />
            </div>
          </div>
        </div>
      </div>

      <div className="h-1.5 shrink-0" />
      <MiniBottomNav active="STATS" />
    </IPhoneMockup>
  );
}

function BillsAutoTrackScreen({ finish }: { finish: TitaniumFinish }) {
  const bills = [
    { title: 'Tiền thuê nhà', date: '05 hàng tháng', amt: '4.500k', paid: true },
    { title: 'Điện & Nước', date: '15 hàng tháng', amt: '620k', paid: false },
    { title: 'Internet', date: '22 hàng tháng', amt: '240k', paid: false },
  ];
  const parsed = [
    { bank: 'Vietcombank', note: 'Đổ xăng Petrolimex', amt: '-50.000₫' },
    { bank: 'MB Bank', note: 'Cà phê muối', amt: '-45.000₫' },
    { bank: 'MoMo', note: 'Siêu thị tiện lợi', amt: '-185.000₫' },
  ];

  return (
    <IPhoneMockup finish={finish}>
      <div className="px-3.5 pt-1 pb-2">
        <p className="text-[13px] font-bold tracking-[-0.02em] text-[#152B20]">
          Hóa đơn & Tự ghi
        </p>
        <p className="text-[8.5px] text-[#64776D]">
          Nhắc lịch cố định và đọc biến động số dư
        </p>
      </div>

      <div className="mx-2.5 rounded-2xl bg-white border border-[#E4EBE4] p-2.5 space-y-1.5">
        <p className="text-[9px] font-bold text-[#1D382A]">Hóa đơn tháng 12</p>
        <div className="divide-y divide-[#EEF3EE]">
          {bills.map((b) => (
            <div
              key={b.title}
              className="py-1.5 flex items-center justify-between gap-2"
            >
              <div className="min-w-0">
                <p className="text-[9.5px] font-semibold text-[#152B20] truncate">
                  {b.title}
                </p>
                <p className="text-[7.5px] text-[#6E8076]">{b.date}</p>
              </div>
              <div className="text-right shrink-0">
                <p className="text-[9.5px] font-bold tabular-nums text-[#152B20]">
                  {b.amt}
                </p>
                <p
                  className={`text-[7.5px] font-semibold ${
                    b.paid ? 'text-[#246638]' : 'text-[#995C0B]'
                  }`}
                >
                  {b.paid ? 'Đã đóng' : 'Sắp tới hạn'}
                </p>
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="mx-2.5 mt-2 flex-1 min-h-0 rounded-2xl bg-white border border-[#E4EBE4] p-2.5 flex flex-col gap-1 overflow-hidden">
        <div className="flex items-center gap-1 text-[9px] font-bold text-[#1D382A]">
          <Bell className="w-3 h-3" />
          <span>Vừa tự ghi từ thông báo</span>
        </div>
        <div className="divide-y divide-[#EEF3EE]">
          {parsed.map((item) => (
            <div
              key={item.bank}
              className="py-1.5 flex items-center justify-between gap-1.5"
            >
              <div className="min-w-0">
                <p className="text-[9px] font-semibold text-[#152B20] truncate">
                  {item.note}
                </p>
                <p className="text-[7.5px] text-[#6E8076]">{item.bank}</p>
              </div>
              <span className="text-[9px] font-bold tabular-nums text-[#B42318] shrink-0">
                {item.amt}
              </span>
            </div>
          ))}
        </div>
        <div className="mt-auto pt-1 flex items-center gap-1 text-[8px] font-medium text-[#246638]">
          <Check className="w-3 h-3" />
          <span>Đã xếp nhóm tự động</span>
        </div>
      </div>

      <div className="h-1.5 shrink-0" />
      <MiniBottomNav active="BILLS" />
    </IPhoneMockup>
  );
}

export function AppScreenshotShowcase() {
  const [selected, setSelected] = useState<ScreenKey>('CALENDAR');
  const [finish, setFinish] = useState<TitaniumFinish>('NATURAL');

  const renderScreen = (key: ScreenKey) => {
    switch (key) {
      case 'CALENDAR':
        return <CalendarScreen finish={finish} />;
      case 'CAMERA':
        return <CameraScreen finish={finish} />;
      case 'STATS':
        return <StatsMapScreen finish={finish} />;
      case 'BILLS':
        return <BillsAutoTrackScreen finish={finish} />;
    }
  };

  return (
    <section
      id="anh-man-hinh"
      className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-14 lg:py-20 scroll-mt-20"
    >
      <div className="flex flex-col md:flex-row md:items-end justify-between gap-6 mb-10 lg:mb-12">
        <div className="max-w-xl">
          <h2
            className="font-bold tracking-[-0.03em] text-[#101E17] leading-[1.12] mb-3"
            style={{
              fontSize: 'clamp(1.85rem, 3.2vw, 2.55rem)',
              textWrap: 'balance',
            }}
          >
            Trải nghiệm gọn gàng trên từng màn hình
          </h2>
          <p className="text-[15.5px] leading-[1.6] text-[#4C6055]">
            Bốn màn hình cốt lõi được tinh chỉnh để đọc nhanh trong một ánh nhìn
            và ghi chép mượt bằng một tay.
          </p>
        </div>

        {/* Interactive titanium finish selector */}
        <div
          className="inline-flex items-center gap-1 p-1 rounded-lg bg-[#E4EBE4] self-start md:self-auto"
          role="group"
          aria-label="Chọn màu khung iPhone minh họa"
        >
          <button
            type="button"
            onClick={() => setFinish('NATURAL')}
            className={`px-3 py-1.5 rounded-md text-[12.5px] font-semibold whitespace-nowrap shrink-0 transition cursor-pointer ${
              finish === 'NATURAL'
                ? 'bg-white text-[#14251D] shadow-xs'
                : 'text-[#52665B] hover:text-[#14251D]'
            }`}
          >
            Titan tự nhiên
          </button>
          <button
            type="button"
            onClick={() => setFinish('BLACK')}
            className={`px-3 py-1.5 rounded-md text-[12.5px] font-semibold whitespace-nowrap shrink-0 transition cursor-pointer ${
              finish === 'BLACK'
                ? 'bg-white text-[#14251D] shadow-xs'
                : 'text-[#52665B] hover:text-[#14251D]'
            }`}
          >
            Titan đen
          </button>
        </div>
      </div>

      {/* Mobile screen switcher */}
      <div
        className="flex md:hidden items-center gap-1 p-1 rounded-xl bg-[#E4EBE4] overflow-x-auto mb-6"
        role="tablist"
        aria-label="Chọn màn hình minh họa"
      >
        {SCREENS.map((s) => {
          const active = selected === s.key;
          return (
            <button
              key={s.key}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setSelected(s.key)}
              className={`px-3 py-1.5 rounded-lg text-[12px] font-semibold whitespace-nowrap shrink-0 transition cursor-pointer ${
                active ? 'bg-white text-[#14251D] shadow-xs' : 'text-[#52665B]'
              }`}
            >
              {s.label}
            </button>
          );
        })}
      </div>

      {/* Mobile: focused single titanium iPhone */}
      <div className="md:hidden max-w-[272px] mx-auto">
        {renderScreen(selected)}
        <div className="text-center mt-6">
          <p className="text-[14.5px] font-bold text-[#101E17]">
            {SCREENS.find((s) => s.key === selected)?.index}.{' '}
            {SCREENS.find((s) => s.key === selected)?.label}
          </p>
          <p className="text-[13.5px] leading-[1.55] text-[#4C6055] mt-1">
            {SCREENS.find((s) => s.key === selected)?.caption}
          </p>
        </div>
      </div>

      {/* Desktop / Tablet: Staggered 4-iPhone gallery */}
      <div className="hidden md:grid md:grid-cols-2 lg:grid-cols-4 gap-8 lg:gap-7 items-start">
        {SCREENS.map((screen, idx) => (
          <figure
            key={screen.key}
            className={`flex flex-col transition-transform duration-200 hover:-translate-y-1.5 ${
              idx % 2 === 1 ? 'lg:mt-8' : ''
            }`}
          >
            {renderScreen(screen.key)}
            <figcaption className="mt-6">
              <p className="text-[14.5px] font-bold text-[#101E17] tracking-[-0.01em]">
                {screen.index}. {screen.label}
              </p>
              <p className="text-[13px] leading-[1.55] text-[#52665B] mt-1">
                {screen.caption}
              </p>
            </figcaption>
          </figure>
        ))}
      </div>
    </section>
  );
}
