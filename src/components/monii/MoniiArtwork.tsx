import React from 'react';
import type { Transaction } from '../../types/monii';

/**
 * Tally geometric app icon: deep forest-green squircle with a crisp calendar frame,
 * diagonal sage tally marks, and a warm gold dot representing daily logged balance.
 */
export function TallyIcon({ className = 'w-8 h-8' }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 64 64"
      className={className}
      fill="none"
      role="img"
      aria-label="Tally logo"
    >
      <defs>
        <linearGradient id="tallyBgGrad" x1="0" y1="0" x2="64" y2="64" gradientUnits="userSpaceOnUse">
          <stop offset="0%" stopColor="#355C47" />
          <stop offset="100%" stopColor="#1F392C" />
        </linearGradient>
      </defs>
      {/* App icon squircle */}
      <rect width="64" height="64" rx="16" fill="url(#tallyBgGrad)" />
      <rect
        x="1"
        y="1"
        width="62"
        height="62"
        rx="15"
        stroke="#FFFFFF"
        strokeOpacity="0.14"
        strokeWidth="1.5"
      />
      {/* Calendar top pegs */}
      <rect x="21" y="13" width="4.5" height="9" rx="2.25" fill="#DCEBD9" />
      <rect x="38.5" y="13" width="4.5" height="9" rx="2.25" fill="#DCEBD9" />
      {/* Minimal calendar frame */}
      <rect
        x="14"
        y="18"
        width="36"
        height="32"
        rx="9"
        fill="#FFFFFF"
        fillOpacity="0.11"
        stroke="#F4F9F5"
        strokeWidth="3.2"
      />
      {/* Clean geometric tally bars (3 rising vertical ticks + diagonal slash check) */}
      <rect x="22" y="30" width="3.8" height="12" rx="1.9" fill="#DCEBD9" />
      <rect x="29.5" y="27" width="3.8" height="15" rx="1.9" fill="#8ED19C" />
      <rect x="37" y="25" width="3.8" height="17" rx="1.9" fill="#8ED19C" />
      <path
        d="M19.5 39.5 L44.5 29"
        stroke="#F6D16C"
        strokeWidth="3"
        strokeLinecap="round"
      />
    </svg>
  );
}

/**
 * Tally brand lockup for the mobile app header.
 */
export function MoniiLogo({ compact = false }: { compact?: boolean }) {
  return (
    <div className="flex items-center gap-2 select-none">
      <TallyIcon className={compact ? 'w-7 h-7 shrink-0' : 'w-8.5 h-8.5 shrink-0'} />
      <div className="flex flex-col leading-none">
        <span
          className={`font-extrabold tracking-[-0.03em] text-[#213A2D] dark:text-[#E5F2EA] ${
            compact ? 'text-[17px]' : 'text-[20px]'
          }`}
        >
          Tally
        </span>
        <span className="text-[9.5px] font-semibold text-[#6F8278] dark:text-[#96ACA0] tracking-[0.02em] mt-0.5 whitespace-nowrap">
          Money Calendar
        </span>
      </div>
    </div>
  );
}

/**
 * Cute cream sprout-head mascot hugging a mini calendar with a golden coin.
 */
export function MoniiMascot({ className = '' }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 156 150"
      className={className}
      fill="none"
      role="img"
      aria-label="MONii mascot"
    >
      {/* Sparkle star */}
      <path
        d="M18 35 L20.5 42.5 L28 45 L20.5 47.5 L18 55 L15.5 47.5 L8 45 L15.5 42.5 Z"
        fill="#F4D37C"
      />
      <circle cx="29" cy="27" r="2.2" fill="#E8F3E8" opacity="0.7" />

      {/* Sprout leaves on mascot head */}
      <path
        d="M78 36 C78 23 61 11 49 16 C48 28 63 36 78 36 Z"
        fill="#7EB57F"
      />
      <path
        d="M78 36 C78 20 96 7 110 13 C109 27 94 36 78 36 Z"
        fill="#5F9A66"
      />
      <path
        d="M78 39 C78 34 78 28 79 25"
        stroke="#4D7F54"
        strokeWidth="3"
        strokeLinecap="round"
      />

      {/* Mascot soft round body/head */}
      <ellipse cx="77" cy="67" rx="37" ry="33" fill="#FCF6EA" />
      <ellipse cx="77" cy="70" rx="34" ry="28" fill="#F6EBD8" opacity="0.45" />

      {/* Little hands hugging the calendar */}
      <ellipse cx="38" cy="75" rx="9" ry="12" transform="rotate(-14 38 75)" fill="#FCF6EA" />
      <ellipse cx="116" cy="72" rx="9.5" ry="13" transform="rotate(14 116 72)" fill="#FCF6EA" />

      {/* Cute winking face */}
      {/* Left eye (round dark bean) */}
      <ellipse cx="64" cy="65" rx="3.4" ry="4.2" fill="#2A3A32" />
      <circle cx="63" cy="63.3" r="1.2" fill="#FFFFFF" />
      {/* Right eye (happy wink arc) */}
      <path
        d="M84 65 Q89 60 94 65"
        stroke="#2A3A32"
        strokeWidth="3"
        strokeLinecap="round"
      />
      {/* Happy smile */}
      <path
        d="M71 70 Q77 76 83 70"
        stroke="#2A3A32"
        strokeWidth="2.8"
        strokeLinecap="round"
      />
      {/* Rosy cheeks */}
      <ellipse cx="56" cy="71" rx="4.5" ry="2.6" fill="#F2B8B0" opacity="0.7" />
      <ellipse cx="98" cy="71" rx="4.5" ry="2.6" fill="#F2B8B0" opacity="0.7" />

      {/* Mini calendar body */}
      <rect x="27" y="83" width="96" height="58" rx="14" fill="#F9FBF8" />
      <rect x="27" y="83" width="96" height="19" rx="9" fill="#527B60" />
      <rect x="27" y="94" width="96" height="8" fill="#527B60" />

      {/* Calendar binding rings */}
      <rect x="44" y="77" width="8" height="14" rx="4" fill="#D5E3D4" />
      <rect x="72" y="77" width="8" height="14" rx="4" fill="#D5E3D4" />
      <rect x="99" y="77" width="8" height="14" rx="4" fill="#D5E3D4" />

      {/* Calendar date squares */}
      <rect x="38" y="109" width="13" height="10" rx="3" fill="#E1EAE1" />
      <rect x="57" y="109" width="13" height="10" rx="3" fill="#E1EAE1" />
      <rect x="76" y="109" width="13" height="10" rx="3" fill="#E1EAE1" />
      <rect x="95" y="109" width="13" height="10" rx="3" fill="#DCE8DF" />
      <rect x="38" y="124" width="13" height="10" rx="3" fill="#E1EAE1" />
      <rect x="57" y="124" width="13" height="10" rx="3" fill="#E1EAE1" />
      {/* Heart highlight date */}
      <rect x="76" y="124" width="13" height="10" rx="3" fill="#FFE6E2" />
      <path
        d="M82.5 132.2 C82.5 132.2 78.6 129.6 78.6 127.6 C78.6 126.4 79.6 125.6 80.7 125.6 C81.5 125.6 82.1 126 82.5 126.7 C82.9 126 83.5 125.6 84.3 125.6 C85.4 125.6 86.4 126.4 86.4 127.6 C86.4 129.6 82.5 132.2 82.5 132.2 Z"
        fill="#E97E73"
      />
      <rect x="95" y="124" width="13" height="10" rx="3" fill="#E1EAE1" />

      {/* Golden coin */}
      <circle cx="122" cy="121" r="21" fill="#EBB44A" />
      <circle cx="122" cy="121" r="16.5" fill="#F8D674" stroke="#D99B2D" strokeWidth="2" />
      <text
        x="122"
        y="128"
        textAnchor="middle"
        fontSize="21"
        fontWeight="800"
        fill="#B97B16"
        fontFamily="Plus Jakarta Sans, sans-serif"
      >
        $
      </text>
    </svg>
  );
}

/**
 * Renders either a user-uploaded meal/receipt photo OR a rich appetizing preset SVG artwork.
 */
export function MealPhotoArtwork({
  preset,
  dataUrl,
  alt,
  className = 'w-full h-full object-cover',
}: {
  preset?: Transaction['photoPreset'];
  dataUrl?: string;
  alt: string;
  className?: string;
}) {
  if (dataUrl) {
    return (
      <img
        src={dataUrl}
        alt={alt}
        referrerPolicy="no-referrer"
        className={className}
      />
    );
  }

  switch (preset) {
    case 'kimbap':
      return (
        <svg viewBox="0 0 100 100" className={className} aria-label={alt}>
          <rect width="100" height="100" fill="#B8C3B8" />
          <circle cx="50" cy="52" r="42" fill="#F4F6F3" stroke="#D8DFD8" strokeWidth="3" />
          {[
            [35, 39],
            [63, 39],
            [35, 65],
            [63, 65],
            [49, 52],
          ].map(([cx, cy], idx) => (
            <g key={idx} transform={`translate(${cx},${cy})`}>
              <circle r="13.5" fill="#232B26" />
              <circle r="10.5" fill="#FAF7EE" />
              <circle cx="-3" cy="-2" r="3" fill="#E39D46" />
              <circle cx="3" cy="-2" r="2.8" fill="#4D9B5E" />
              <circle cx="0" cy="3" r="3.2" fill="#DE634A" />
            </g>
          ))}
        </svg>
      );

    case 'noodle':
      return (
        <svg viewBox="0 0 100 100" className={className} aria-label={alt}>
          <rect width="100" height="100" fill="#636B70" />
          {/* Bowl */}
          <circle cx="42" cy="50" r="33" fill="#2D3338" />
          <circle cx="42" cy="50" r="29" fill="#C9642D" />
          {/* Noodles */}
          <path d="M22 48 Q38 30 58 46 Q40 62 24 55" stroke="#F4D58D" strokeWidth="4.5" fill="none" strokeLinecap="round" />
          <path d="M26 42 Q42 54 60 39" stroke="#F6DE9D" strokeWidth="3.5" fill="none" strokeLinecap="round" />
          <circle cx="36" cy="40" r="6" fill="#FAF7EE" />
          <circle cx="36" cy="40" r="3.2" fill="#E7A132" />
          {/* Green herbs */}
          <circle cx="52" cy="54" r="3.5" fill="#5A9A52" />
          <circle cx="48" cy="58" r="2.8" fill="#427A3C" />
          {/* Iced tea glass */}
          <circle cx="82" cy="64" r="16" fill="#3D4648" />
          <circle cx="82" cy="64" r="13" fill="#C59D2C" />
          <rect x="76" y="57" width="6" height="6" rx="1.5" fill="#FFF3C4" opacity="0.7" />
          <rect x="83" y="63" width="5" height="5" rx="1.2" fill="#FFF3C4" opacity="0.6" />
        </svg>
      );

    case 'pho':
      return (
        <svg viewBox="0 0 100 100" className={className} aria-label={alt}>
          <rect width="100" height="100" fill="#B6ADA3" />
          <circle cx="50" cy="52" r="40" fill="#F2F0EB" stroke="#CCC5BC" strokeWidth="3" />
          <circle cx="50" cy="52" r="34" fill="#D4AC72" />
          {/* Broth noodles & meat */}
          <path d="M26 48 Q48 34 72 52" stroke="#FCF8EE" strokeWidth="5" fill="none" strokeLinecap="round" />
          <path d="M28 58 Q50 42 70 60" stroke="#F8F2E2" strokeWidth="4.5" fill="none" strokeLinecap="round" />
          <ellipse cx="38" cy="42" rx="10" ry="6" transform="rotate(-20 38 42)" fill="#9E6248" />
          <ellipse cx="62" cy="45" rx="9" ry="5.5" transform="rotate(24 62 45)" fill="#8B5138" />
          {/* Scallions & lime */}
          <circle cx="48" cy="50" r="3" fill="#468A47" />
          <circle cx="53" cy="56" r="2.6" fill="#5CA358" />
          <circle cx="42" cy="60" r="2.6" fill="#468A47" />
          <circle cx="63" cy="63" r="5" fill="#DC4C3E" />
        </svg>
      );

    case 'comtam':
      return (
        <svg viewBox="0 0 100 100" className={className} aria-label={alt}>
          <rect width="100" height="100" fill="#C9D0C6" />
          <circle cx="50" cy="52" r="42" fill="#FFFFFF" stroke="#DFE5DC" strokeWidth="2.5" />
          {/* Rice scoop */}
          <circle cx="38" cy="56" r="19" fill="#FAF8F0" />
          {/* Grilled pork chop */}
          <ellipse cx="63" cy="43" rx="18" ry="12" transform="rotate(-15 63 43)" fill="#9C5732" />
          <ellipse cx="62" cy="41" rx="13" ry="6" transform="rotate(-15 62 41)" fill="#BC7241" />
          {/* Fried egg */}
          <circle cx="43" cy="36" r="12" fill="#FFFFFF" stroke="#EDE6D6" strokeWidth="1" />
          <circle cx="44" cy="35" r="5.5" fill="#F19B26" />
          {/* Cucumber & pickled carrot */}
          <circle cx="68" cy="67" r="9" fill="#77B567" />
          <circle cx="68" cy="67" r="6" fill="#C7E6BE" />
          <path d="M51 69 Q57 76 62 66" stroke="#EE7F3B" strokeWidth="3.5" fill="none" strokeLinecap="round" />
          {/* Scallion oil */}
          <circle cx="35" cy="54" r="3" fill="#4E9648" />
        </svg>
      );

    case 'bento':
    default:
      return (
        <svg viewBox="0 0 100 100" className={className} aria-label={alt}>
          <rect width="100" height="100" fill="#CFD3CF" />
          <rect x="14" y="16" width="72" height="68" rx="14" fill="#F7F8F5" stroke="#D5DBD5" strokeWidth="3" />
          {/* Seaweed sushi triangle onigiri */}
          <path d="M26 70 L46 30 L66 70 Z" fill="#28312B" />
          <path d="M35 66 L46 44 L57 66 Z" fill="#FAF7F0" />
          <circle cx="46" cy="59" r="4.5" fill="#DF714B" />
          {/* Side roll */}
          <rect x="59" y="29" width="18" height="36" rx="6" fill="#2C3530" />
          <circle cx="68" cy="39" r="5" fill="#FAF7F0" />
          <circle cx="68" cy="55" r="5" fill="#73A864" />
        </svg>
      );
  }
}
