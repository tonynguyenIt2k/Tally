import React from 'react';

export type TitaniumFinish = 'NATURAL' | 'BLACK';

interface IPhoneMockupProps {
  finish?: TitaniumFinish;
  darkScreen?: boolean;
  className?: string;
  children: React.ReactNode;
}

const FRAME_OUTER: Record<TitaniumFinish, string> = {
  NATURAL:
    'bg-[linear-gradient(145deg,#DAD6CE_0%,#9A968F_20%,#EAE6DE_48%,#7C7871_78%,#C8C4BC_100%)]',
  BLACK:
    'bg-[linear-gradient(145deg,#4A4F4D_0%,#1F2321_22%,#595F5C_48%,#171A18_78%,#3E4340_100%)]',
};

const SIDE_BUTTON: Record<TitaniumFinish, string> = {
  NATURAL: 'bg-[#A6A29A]',
  BLACK: 'bg-[#3A3F3D]',
};

function StatusIcons({ light }: { light: boolean }) {
  const color = light ? '#FFFFFF' : '#111815';
  return (
    <div className="flex items-center gap-1.5" aria-hidden="true">
      {/* Signal bars */}
      <svg width="13" height="9" viewBox="0 0 13 9" fill="none">
        <rect x="0.5" y="5.5" width="2" height="3" rx="0.6" fill={color} />
        <rect x="3.5" y="4" width="2" height="4.5" rx="0.6" fill={color} />
        <rect x="6.5" y="2.2" width="2" height="6.3" rx="0.6" fill={color} />
        <rect x="9.5" y="0.5" width="2" height="8" rx="0.6" fill={color} />
      </svg>
      {/* Wi-Fi */}
      <svg width="12" height="9" viewBox="0 0 12 9" fill="none">
        <path
          d="M1 3.1C3.8 0.6 8.2 0.6 11 3.1"
          stroke={color}
          strokeWidth="1.2"
          strokeLinecap="round"
        />
        <path
          d="M3 5.3C4.7 3.8 7.3 3.8 9 5.3"
          stroke={color}
          strokeWidth="1.2"
          strokeLinecap="round"
        />
        <circle cx="6" cy="7.6" r="1" fill={color} />
      </svg>
      {/* Battery */}
      <svg width="19" height="9" viewBox="0 0 19 9" fill="none">
        <rect
          x="0.5"
          y="0.7"
          width="15.5"
          height="7.6"
          rx="2.1"
          stroke={color}
          strokeOpacity="0.45"
          strokeWidth="1"
        />
        <rect x="2.2" y="2.2" width="10.8" height="4.6" rx="1" fill={color} />
        <path d="M17.2 3V6" stroke={color} strokeOpacity="0.45" strokeWidth="1.3" strokeLinecap="round" />
      </svg>
    </div>
  );
}

export function IPhoneMockup({
  finish = 'NATURAL',
  darkScreen = false,
  className = '',
  children,
}: IPhoneMockupProps) {
  return (
    <div
      className={`relative select-none ${className}`}
      style={{
        filter:
          'drop-shadow(0 28px 46px rgba(16, 30, 23, 0.22)) drop-shadow(0 8px 16px rgba(16, 30, 23, 0.1))',
      }}
    >
      {/* Left hardware buttons (Action + Volume Up/Down) */}
      <span
        aria-hidden="true"
        className={`absolute -left-[2.5px] top-[18%] w-[3px] h-[18px] rounded-l-sm ${SIDE_BUTTON[finish]}`}
      />
      <span
        aria-hidden="true"
        className={`absolute -left-[2.5px] top-[25%] w-[3px] h-[34px] rounded-l-sm ${SIDE_BUTTON[finish]}`}
      />
      <span
        aria-hidden="true"
        className={`absolute -left-[2.5px] top-[34%] w-[3px] h-[34px] rounded-l-sm ${SIDE_BUTTON[finish]}`}
      />
      {/* Right hardware button (Power) */}
      <span
        aria-hidden="true"
        className={`absolute -right-[2.5px] top-[28%] w-[3px] h-[52px] rounded-r-sm ${SIDE_BUTTON[finish]}`}
      />

      {/* Titanium outer frame */}
      <div className={`relative rounded-[44px] p-[3.5px] ${FRAME_OUTER[finish]}`}>
        {/* Inner black glass bezel */}
        <div className="relative rounded-[40.5px] bg-[#0B0D0C] p-[6px] ring-1 ring-white/15">
          {/* Active display viewport */}
          <div
            className={`relative w-full aspect-[9/19.2] rounded-[34.5px] overflow-hidden flex flex-col ${
              darkScreen ? 'bg-[#0C120F] text-white' : 'bg-[#F6F9F6] text-[#14251D]'
            }`}
          >
            {/* iOS Status Bar + Dynamic Island */}
            <div className="relative h-8 px-5 pt-1 flex items-center justify-between shrink-0 z-10">
              <span
                className={`text-[10.5px] font-bold tracking-tight tabular-nums ${
                  darkScreen ? 'text-white' : 'text-[#111815]'
                }`}
              >
                9:41
              </span>

              {/* Dynamic Island */}
              <div
                aria-hidden="true"
                className="w-[68px] h-[20px] rounded-full bg-[#090B0A] flex items-center justify-end px-2 shadow-[inset_0_0_0_0.5px_rgba(255,255,255,0.08)]"
              >
                <span className="w-[6px] h-[6px] rounded-full bg-[#1C2833] ring-1 ring-white/10" />
              </div>

              <StatusIcons light={darkScreen} />
            </div>

            {/* Screen Content */}
            <div className="flex-1 min-h-0 flex flex-col relative z-0">
              {children}
            </div>

            {/* Home indicator */}
            <div className="h-4 flex items-center justify-center shrink-0 z-10">
              <span
                aria-hidden="true"
                className={`w-[86px] h-[3.5px] rounded-full ${
                  darkScreen ? 'bg-white/60' : 'bg-[#172A21]/28'
                }`}
              />
            </div>

            {/* Subtle glass sheen */}
            <div
              aria-hidden="true"
              className="pointer-events-none absolute inset-0 bg-[linear-gradient(125deg,rgba(255,255,255,0.12)_0%,rgba(255,255,255,0)_32%,rgba(255,255,255,0)_100%)]"
            />
          </div>
        </div>
      </div>
    </div>
  );
}
