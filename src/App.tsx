import React, { useState } from 'react';
import { Download } from 'lucide-react';
import { TallyIcon } from './components/monii/MoniiArtwork';
import { MoniiApp } from './components/monii/MoniiApp';
import { ErrorBoundary } from './components/monii/ErrorBoundary';
import {
  AndroidStudioPanel,
  downloadAndroidZip,
  type StudioSection,
} from './components/studio/AndroidStudioPanel';

export default function App() {
  const [studioSection, setStudioSection] = useState<StudioSection>('FILES');
  const [mobileMode, setMobileMode] = useState<'PREVIEW' | 'ANDROID'>('PREVIEW');

  const jumpTo = (section: StudioSection) => {
    setStudioSection(section);
    setMobileMode('ANDROID');
  };

  return (
    <div className="min-h-screen bg-[#EEF3EE] text-[#1D2F26] flex flex-col">
      {/* Clean 3-Zone Top Bar */}
      <header className="w-full max-w-[1440px] mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-8 border-b border-[#DCE5DC]">
        {/* Zone 1: Brand Icon + Wordmark */}
        <a
          href="#top"
          className="inline-flex items-center gap-2 text-[19px] font-extrabold tracking-[-0.03em] text-[#213A2D] whitespace-nowrap shrink-0"
        >
          <TallyIcon className="w-7.5 h-7.5 shrink-0" />
          <span>Tally</span>
        </a>

        {/* Zone 2: Clean Single-Line Nav Links */}
        <nav className="hidden md:flex items-center gap-6 text-[13.5px] font-semibold text-[#556A5F]">
          <button
            type="button"
            onClick={() => setMobileMode('PREVIEW')}
            className="hover:text-[#1D3528] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Interactive App
          </button>
          <button
            type="button"
            onClick={() => jumpTo('FILES')}
            className="hover:text-[#1D3528] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Kotlin Source
          </button>
          <button
            type="button"
            onClick={() => jumpTo('ARCHITECTURE')}
            className="hover:text-[#1D3528] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Architecture
          </button>
          <button
            type="button"
            onClick={() => jumpTo('TESTS')}
            className="hover:text-[#1D3528] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            MockK Tests
          </button>
          <button
            type="button"
            onClick={() => jumpTo('CICD')}
            className="hover:text-[#1D3528] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            Auto Release
          </button>
        </nav>

        {/* Zone 3: Primary Action */}
        <div className="flex items-center gap-3 shrink-0">
          <button
            type="button"
            onClick={() => void downloadAndroidZip()}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[12.5px] font-bold transition whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            <span>Download .zip</span>
          </button>
        </div>
      </header>

      {/* Mobile View Switcher (below header) */}
      <div className="lg:hidden px-4 pt-3">
        <div className="flex items-center gap-1 p-1 rounded-xl bg-[#DFE9DF] max-w-md mx-auto">
          <button
            type="button"
            onClick={() => setMobileMode('PREVIEW')}
            className={`flex-1 py-2 rounded-lg text-[12.5px] font-bold transition whitespace-nowrap cursor-pointer ${
              mobileMode === 'PREVIEW'
                ? 'bg-white text-[#1E382A] shadow-xs'
                : 'text-[#5A6E63]'
            }`}
          >
            Tally App
          </button>
          <button
            type="button"
            onClick={() => setMobileMode('ANDROID')}
            className={`flex-1 py-2 rounded-lg text-[12.5px] font-bold transition whitespace-nowrap cursor-pointer ${
              mobileMode === 'ANDROID'
                ? 'bg-white text-[#1E382A] shadow-xs'
                : 'text-[#5A6E63]'
            }`}
          >
            Kotlin & MockK
          </button>
        </div>
      </div>

      {/* Main Responsive Split Workspace */}
      <main
        id="top"
        className="flex-1 w-full max-w-[1440px] mx-auto px-4 sm:px-6 lg:px-8 py-5 lg:py-7 grid grid-cols-1 lg:grid-cols-[412px_1fr] gap-6 lg:gap-8 items-start"
      >
        {/* Left: Live Interactive MONii Money Calendar */}
        <div
          className={`w-full max-w-[412px] mx-auto lg:mx-0 ${
            mobileMode === 'PREVIEW' ? 'block' : 'hidden lg:block'
          }`}
        >
          <ErrorBoundary>
            <MoniiApp />
          </ErrorBoundary>
        </div>

        {/* Right: Native Android Kotlin Source Explorer & ZIP Export */}
        <div
          className={`min-w-0 ${
            mobileMode === 'ANDROID' ? 'block' : 'hidden lg:block'
          }`}
        >
          <AndroidStudioPanel
            activeSection={studioSection}
            onChangeSection={setStudioSection}
          />
        </div>
      </main>
    </div>
  );
}
