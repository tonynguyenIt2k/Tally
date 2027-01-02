import React, { useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import { TallyIcon } from './components/monii/MoniiArtwork';
import { MoniiApp } from './components/monii/MoniiApp';
import { ErrorBoundary } from './components/monii/ErrorBoundary';
import { TallyLandingPage } from './components/landing/TallyLandingPage';
import { useI18n } from './lib/i18n';
import { extractPromoCodeFromQr } from './lib/subscriptionService';
import { PromoRedeemModal } from './components/monii/PromoRedeemModal';

type RootView = 'LANDING' | 'WEB_APP';

function getInitialView(): RootView {
  if (typeof window === 'undefined') return 'LANDING';
  return window.location.hash.toLowerCase() === '#app' ? 'WEB_APP' : 'LANDING';
}

function getInitialGiftCode(): string | null {
  if (typeof window === 'undefined') return null;
  try {
    return extractPromoCodeFromQr(window.location.href);
  } catch {
    return null;
  }
}

export default function App() {
  const { lang, setLang, tr } = useI18n();
  const [view, setView] = useState<RootView>(getInitialView);
  const [pendingGiftCode, setPendingGiftCode] = useState<string | null>(getInitialGiftCode);

  const dismissGiftCode = () => {
    setPendingGiftCode(null);
    try {
      const url = new URL(window.location.href);
      url.searchParams.delete('promo');
      url.searchParams.delete('code');
      url.searchParams.delete('redeem');
      window.history.replaceState({}, '', url.pathname + url.search + url.hash);
    } catch {
      // ignore
    }
  };

  useEffect(() => {
    const onHashChange = () => {
      const hash = window.location.hash.toLowerCase();
      if (hash === '#app') {
        setView('WEB_APP');
      } else if (
        hash === '' ||
        hash === '#dau-trang' ||
        hash === '#anh-man-hinh' ||
        hash === '#tinh-nang' ||
        hash === '#xem-thu' ||
        hash === '#bao-mat' ||
        hash === '#tai-apk' ||
        hash === '#cai-dat' ||
        hash === '#hoi-dap'
      ) {
        setView('LANDING');
      }
    };
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);

  const openLandingSection = (sectionHash = '#dau-trang') => {
    setView('LANDING');
    window.history.replaceState(null, '', sectionHash);
    if (sectionHash === '#dau-trang') {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } else {
      requestAnimationFrame(() => {
        document.querySelector(sectionHash)?.scrollIntoView({ behavior: 'smooth' });
      });
    }
  };

  const openWebApp = () => {
    setView('WEB_APP');
    window.history.replaceState(null, '', '#app');
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  if (view === 'LANDING') {
    return (
      <>
        <TallyLandingPage onOpenWebApp={openWebApp} />
        {pendingGiftCode && (
          <PromoRedeemModal
            code={pendingGiftCode}
            onDownloadApp={() => {
              dismissGiftCode();
              openLandingSection('#tai-apk');
            }}
            onClose={dismissGiftCode}
          />
        )}
      </>
    );
  }

  return (
    <div className="min-h-screen bg-[#F5F8F5] text-[#172A21] flex flex-col">
      {/* Clean 3-Zone Top Bar */}
      <header className="w-full border-b border-[#DDE6DD] bg-[#F5F8F5]">
        <div className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 h-16 flex items-center justify-between gap-8">
          <button
            type="button"
            onClick={() => openLandingSection('#dau-trang')}
            className="inline-flex items-center gap-2 text-[19px] font-bold tracking-[-0.025em] text-[#172A21] whitespace-nowrap shrink-0 cursor-pointer"
          >
            <TallyIcon className="w-7 h-7 shrink-0" />
            <span>Tally</span>
          </button>

          <nav className="hidden md:flex items-center gap-7 text-[14px] font-medium text-[#52665B]">
            <button
              type="button"
              onClick={() => openLandingSection('#dau-trang')}
              className="hover:text-[#172A21] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {tr('Trang chủ', 'Home')}
            </button>
            <button
              type="button"
              onClick={() => openLandingSection('#anh-man-hinh')}
              className="hover:text-[#172A21] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {tr('Ảnh màn hình', 'Screenshots')}
            </button>
            <button
              type="button"
              onClick={() => openLandingSection('#tinh-nang')}
              className="hover:text-[#172A21] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {tr('Tính năng', 'Features')}
            </button>
            <button
              type="button"
              onClick={() => openLandingSection('#cai-dat')}
              className="hover:text-[#172A21] transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {tr('Cài đặt', 'Setup')}
            </button>
          </nav>

          <div className="flex items-center gap-2 shrink-0">
            <button
              type="button"
              onClick={() => setLang(lang === 'vi' ? 'en' : 'vi')}
              aria-label={tr('Đổi sang tiếng Anh', 'Switch to Vietnamese')}
              className="px-2.5 py-2 rounded-lg border border-[#CFD9D0] bg-white hover:bg-[#EAF1EB] text-[#234031] text-[12px] font-bold transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              {lang === 'vi' ? 'VI' : 'EN'}
            </button>
            <button
              type="button"
              onClick={() => openLandingSection('#tai-apk')}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-[#234031] hover:bg-[#193024] text-white text-[13px] font-semibold transition-colors whitespace-nowrap shrink-0 cursor-pointer"
            >
              <Download className="w-3.5 h-3.5" />
              <span>{tr('Tải APK', 'Get APK')}</span>
            </button>
          </div>
        </div>
      </header>

      <main className="flex-1 w-full max-w-[1200px] mx-auto px-4 sm:px-8 py-8 flex flex-col items-center">
        <div className="w-full max-w-[420px]">
          <ErrorBoundary>
            <MoniiApp onOpenDownloadApk={() => openLandingSection('#tai-apk')} />
          </ErrorBoundary>
        </div>
      </main>

      {pendingGiftCode && (
        <PromoRedeemModal
          code={pendingGiftCode}
          onDownloadApp={() => {
            dismissGiftCode();
            openLandingSection('#tai-apk');
          }}
          onClose={dismissGiftCode}
        />
      )}
    </div>
  );
}
