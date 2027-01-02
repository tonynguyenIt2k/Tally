import React, { useEffect, useState } from 'react';
import {
  ArrowRight,
  Calendar,
  Camera,
  Check,
  Copy,
  Download,
  MapPin,
  Mic,
  RefreshCw,
} from 'lucide-react';
import { TallyIcon } from '../monii/MoniiArtwork';
import { MoniiApp } from '../monii/MoniiApp';
import { ErrorBoundary } from '../monii/ErrorBoundary';
import { AppScreenshotShowcase } from './AppScreenshotShowcase';
import {
  FaqSection,
  LegalModal,
  PrivacyPillarsSection,
  type LegalDocType,
} from './LandingSections';
import heroIphoneImg from '../../assets/images/tally_iphone_hero_1798626802251.jpg';
import camReceiptImg from '../../assets/images/tally_cam_receipt_1798626185678.jpg';
import deskMapImg from '../../assets/images/tally_desk_map_1798626186760.jpg';

const REPO_STORAGE_KEY = 'tally_github_repo';
const DEFAULT_VERSION = typeof __APP_VERSION__ !== 'undefined' ? __APP_VERSION__ : '1.15.1';
const DEFAULT_VERSION_CODE = typeof __APP_BUILD_CODE__ !== 'undefined' ? __APP_BUILD_CODE__ : 25;
const ANDROID_PACKAGE_ID = 'com.tally.moneycalendar';
const ENV_REPO = (import.meta.env.VITE_GITHUB_REPO as string | undefined)?.trim() ?? '';

interface ReleaseInfo {
  tagName: string;
  name: string;
  publishedAt: string;
  notes: string;
  apkName: string;
  apkUrl: string;
  apkSizeBytes: number;
  sha1: string | null;
}

interface TallyLandingPageProps {
  onOpenWebApp: () => void;
}

function normalizeRepoSlug(raw: string): string {
  const cleaned = raw
    .trim()
    .replace(/^https?:\/\/(www\.)?github\.com\//i, '')
    .replace(/\.git$/i, '')
    .replace(/\/releases.*$/i, '')
    .replace(/^\/+|\/+$/g, '');
  const parts = cleaned.split('/').filter(Boolean);
  if (parts.length < 2) return '';
  const owner = parts[0].replace(/[^a-zA-Z0-9-]/g, '');
  const repo = parts[1].replace(/[^a-zA-Z0-9._-]/g, '');
  return owner && repo ? `${owner}/${repo}` : '';
}

function formatBytesMb(bytes: number): string {
  if (!bytes || bytes <= 0) return '';
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}

function formatViDate(iso: string): string {
  if (!iso) return '';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return '';
  return d.toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

function extractSha1(body: string): string | null {
  const match = body.match(/SHA-1:\**\s*`?([0-9A-Fa-f]{2}(?::[0-9A-Fa-f]{2}){19})`?/);
  return match ? match[1].toUpperCase() : null;
}

function extractCleanNotes(body: string): string {
  const beforeDivider = body.split('\n---')[0] ?? body;
  const lines = beforeDivider
    .split('\n')
    .map((line) => line.replace(/^###\s*/, '').replace(/^-\s*/, '').trim())
    .filter((line) => line.length > 0 && !line.startsWith('_Unit tests:'));
  return lines.slice(0, 5).join('\n');
}

const HEAT_SAMPLE: Array<{ day: number; amount: string; level: 0 | 1 | 2 | 3 | 4 }> = [
  { day: 1, amount: '—', level: 0 },
  { day: 2, amount: '120k', level: 1 },
  { day: 3, amount: '45k', level: 1 },
  { day: 4, amount: '340k', level: 2 },
  { day: 5, amount: '95k', level: 1 },
  { day: 6, amount: '1,2tr', level: 4 },
  { day: 7, amount: '210k', level: 2 },
  { day: 8, amount: '—', level: 0 },
  { day: 9, amount: '85k', level: 1 },
  { day: 10, amount: '520k', level: 3 },
  { day: 11, amount: '60k', level: 1 },
  { day: 12, amount: '185k', level: 2 },
  { day: 13, amount: '410k', level: 2 },
  { day: 14, amount: '780k', level: 3 },
];

const HEAT_BG: Record<0 | 1 | 2 | 3 | 4, string> = {
  0: 'bg-[#F4F7F4] text-[#6B7E74]',
  1: 'bg-[#E5F1E6] text-[#1F4A2D]',
  2: 'bg-[#C9E3CD] text-[#1B3F26]',
  3: 'bg-[#F6DFB0] text-[#6F4607]',
  4: 'bg-[#F2C7C3] text-[#7A201B]',
};

const SUPPORTED_BANKS = [
  'Vietcombank',
  'MB Bank',
  'Techcombank',
  'BIDV',
  'ACB',
  'TPBank',
  'VPBank',
  'Sacombank',
  'HDBank',
  'OCB',
  'VIB',
  'MSB',
  'Timo',
  'Cake',
  'MoMo',
  'ZaloPay',
  'ShopeePay',
  'VNPay',
];

function EditorialImage({
  src,
  alt,
  className,
  fallbackLabel,
  fallbackIcon,
}: {
  src: string;
  alt: string;
  className: string;
  fallbackLabel: string;
  fallbackIcon: React.ReactNode;
}) {
  const [failed, setFailed] = useState(false);

  if (failed) {
    return (
      <div
        className={`flex flex-col items-center justify-center gap-3 bg-[#E7EEE8] text-[#234031] ${className}`}
      >
        <div className="opacity-70">{fallbackIcon}</div>
        <span className="text-xs font-medium text-[#465C50]">{fallbackLabel}</span>
      </div>
    );
  }

  return (
    <img
      src={src}
      alt={alt}
      referrerPolicy="no-referrer"
      onError={() => setFailed(true)}
      className={className}
    />
  );
}

export function TallyLandingPage({
  onOpenWebApp,
}: TallyLandingPageProps) {
  const [repoSlug, setRepoSlug] = useState<string>(() => {
    if (ENV_REPO) return normalizeRepoSlug(ENV_REPO);
    try {
      return normalizeRepoSlug(localStorage.getItem(REPO_STORAGE_KEY) ?? '');
    } catch {
      return '';
    }
  });
  const [repoInput, setRepoInput] = useState<string>(repoSlug);
  const [editingRepo, setEditingRepo] = useState<boolean>(false);
  const [inputError, setInputError] = useState<string>('');

  const [release, setRelease] = useState<ReleaseInfo | null>(null);
  const [loadingRelease, setLoadingRelease] = useState<boolean>(false);
  const [releaseError, setReleaseError] = useState<string>('');
  const [releaseRetryTick, setReleaseRetryTick] = useState<number>(0);
  const [copiedSha1, setCopiedSha1] = useState<boolean>(false);
  const [copiedPageUrl, setCopiedPageUrl] = useState<boolean>(false);
  const [showOwnerConfig, setShowOwnerConfig] = useState<boolean>(false);
  const [legalDoc, setLegalDoc] = useState<LegalDocType>(null);

  useEffect(() => {
    if (!repoSlug) {
      setRelease(null);
      setReleaseError('');
      return;
    }

    let cancelled = false;
    const fetchLatest = async () => {
      setLoadingRelease(true);
      setReleaseError('');
      try {
        type GhRelease = {
          tag_name?: string;
          name?: string;
          published_at?: string;
          body?: string;
          html_url?: string;
          draft?: boolean;
          assets?: Array<{
            name?: string;
            browser_download_url?: string;
            size?: number;
          }>;
        };

        let data: GhRelease | null = null;
        const res = await fetch(`https://api.github.com/repos/${repoSlug}/releases/latest`, {
          headers: { Accept: 'application/vnd.github+json' },
          cache: 'no-store',
        });

        if (res.ok) {
          data = (await res.json()) as GhRelease;
        } else if (res.status === 404) {
          // Fall back to /releases in case latest release is marked pre-release or /latest lags behind
          const listRes = await fetch(
            `https://api.github.com/repos/${repoSlug}/releases?per_page=5`,
            {
              headers: { Accept: 'application/vnd.github+json' },
              cache: 'no-store',
            }
          );
          if (listRes.ok) {
            const list = (await listRes.json()) as GhRelease[];
            const published = Array.isArray(list) ? list.filter((r) => !r.draft) : [];
            data =
              published.find((r) =>
                r.assets?.some((a) => (a.name ?? '').toLowerCase().endsWith('.apk'))
              ) ??
              published[0] ??
              null;
            if (!data) {
              throw new Error(
                'Repository chưa có bản phát hành (Release) công khai kèm tệp APK. Hãy kiểm tra GitHub Actions hoặc đặt kho ở chế độ Public.'
              );
            }
          } else if (listRes.status === 404) {
            throw new Error(
              'Không tìm thấy bản phát hành công khai cho repository này. Nếu kho GitHub đang để Private, hãy chuyển sang Public hoặc kiểm tra lại biến VITE_GITHUB_REPO (dạng owner/repo).'
            );
          } else if (listRes.status === 403) {
            throw new Error('GitHub tạm giới hạn lượt truy vấn. Vui lòng thử lại sau ít phút.');
          } else {
            throw new Error(`Không tải được thông tin bản phát hành (HTTP ${listRes.status}).`);
          }
        } else if (res.status === 403) {
          throw new Error('GitHub tạm giới hạn lượt truy vấn. Vui lòng thử lại sau ít phút.');
        } else {
          throw new Error(`Không tải được thông tin bản phát hành (HTTP ${res.status}).`);
        }

        const apkAsset = data.assets?.find((a) =>
          (a.name ?? '').toLowerCase().endsWith('.apk')
        );
        const body = data.body ?? '';
        if (!cancelled) {
          setRelease({
            tagName: data.tag_name || `v${DEFAULT_VERSION}`,
            name: data.name || `Tally ${data.tag_name ?? ''}`.trim(),
            publishedAt: data.published_at ?? '',
            notes: extractCleanNotes(body),
            apkName: apkAsset?.name ?? '',
            apkUrl: apkAsset?.browser_download_url ?? '',
            apkSizeBytes: apkAsset?.size ?? 0,
            sha1: extractSha1(body),
          });
        }
      } catch (err) {
        if (!cancelled) {
          setRelease(null);
          setReleaseError(
            err instanceof Error
              ? err.message
              : 'Không kết nối được GitHub để lấy link APK mới nhất.'
          );
        }
      } finally {
        if (!cancelled) setLoadingRelease(false);
      }
    };

    void fetchLatest();
    return () => {
      cancelled = true;
    };
  }, [repoSlug, releaseRetryTick]);

  const handleConnectRepo = (e: React.FormEvent) => {
    e.preventDefault();
    const normalized = normalizeRepoSlug(repoInput);
    if (!normalized) {
      setInputError('Nhập đúng định dạng chủ-tài-khoản/tên-repo (ví dụ: username/Tally).');
      return;
    }
    setInputError('');
    setRepoSlug(normalized);
    setRepoInput(normalized);
    setEditingRepo(false);
    try {
      localStorage.setItem(REPO_STORAGE_KEY, normalized);
    } catch {
      // Ignore storage quota errors
    }
  };

  const handleCopySha1 = async (sha1: string) => {
    try {
      await navigator.clipboard.writeText(sha1);
      setCopiedSha1(true);
      setTimeout(() => setCopiedSha1(false), 1800);
    } catch {
      // Clipboard blocked in non-HTTPS contexts
    }
  };

  const activeVersionLabel = release?.tagName || `v${DEFAULT_VERSION}`;
  const apkSizeLabel = release ? formatBytesMb(release.apkSizeBytes) : '';

  return (
    <div className="min-h-screen bg-[#F5F8F5] text-[#172A21] flex flex-col">
      {/* Strict 3-Zone Top Bar */}
      <header className="sticky top-0 z-30 w-full bg-[#F5F8F5]/95 backdrop-blur-sm border-b border-[#DDE6DD]">
        <div className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 h-16 flex items-center justify-between gap-8">
          {/* Zone 1: Brand wordmark only */}
          <a
            href="#dau-trang"
            className="inline-flex items-center gap-2 text-[19px] font-bold tracking-[-0.025em] text-[#172A21] whitespace-nowrap shrink-0"
          >
            <TallyIcon className="w-7 h-7 shrink-0" />
            <span>Tally</span>
          </a>

          {/* Zone 2: 5 concise single-line nav links */}
          <nav className="hidden md:flex items-center gap-7 text-[14px] font-medium text-[#52665B]">
            <a
              href="#anh-man-hinh"
              className="hover:text-[#172A21] transition-colors duration-150 whitespace-nowrap shrink-0"
            >
              Ảnh màn hình
            </a>
            <a
              href="#tinh-nang"
              className="hover:text-[#172A21] transition-colors duration-150 whitespace-nowrap shrink-0"
            >
              Tính năng
            </a>
            <a
              href="#bao-mat"
              className="hover:text-[#172A21] transition-colors duration-150 whitespace-nowrap shrink-0"
            >
              Bảo mật
            </a>
            <a
              href="#hoi-dap"
              className="hover:text-[#172A21] transition-colors duration-150 whitespace-nowrap shrink-0"
            >
              Hỏi đáp
            </a>
            <button
              type="button"
              onClick={onOpenWebApp}
              className="hover:text-[#172A21] transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
            >
              Bản web
            </button>
          </nav>

          {/* Zone 3: Single primary action */}
          <div className="flex items-center shrink-0">
            <a
              href="#tai-apk"
              className="inline-flex items-center gap-2 px-4 py-2 rounded-lg bg-[#234031] hover:bg-[#193024] text-white text-[13px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0"
            >
              <Download className="w-3.5 h-3.5" />
              <span>Tải APK</span>
            </a>
          </div>
        </div>
      </header>

      <main id="dau-trang" className="flex-1 w-full">
        {/* Section 1: Hero (2-column balanced split + 4-column summary strip) */}
        <section className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 pt-10 sm:pt-14 pb-12 lg:pb-16">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 lg:gap-12 items-stretch">
            <div className="lg:col-span-6 flex flex-col justify-center">
              <p className="text-[13px] font-semibold text-[#234031] mb-4">
                Ứng dụng lịch tài chính cá nhân cho Android
              </p>
              <h1
                className="font-bold tracking-[-0.03em] text-[#14251D] leading-[1.08] mb-5"
                style={{
                  fontSize: 'clamp(2.25rem, 4.1vw, 3.6rem)',
                  textWrap: 'balance',
                }}
              >
                Nhìn rõ từng ngày chi tiêu trên một tờ lịch duy nhất.
              </h1>
              <p className="text-[16px] leading-[1.65] text-[#4C6055] max-w-[52ch] mb-8">
                Tally gom toàn bộ khoản thu chi, hóa đơn định kỳ, ảnh chụp hóa đơn
                vuông và biến động số dư ngân hàng về đúng ô ngày của nó. Lưu mượt
                ngay cả khi mất mạng và đồng bộ riêng tư qua tài khoản của bạn.
              </p>

              <div className="flex flex-wrap items-center gap-4 mb-8">
                <a
                  href="#tai-apk"
                  className="inline-flex items-center gap-2 px-6 py-3 rounded-lg bg-[#234031] hover:bg-[#193024] text-white text-[14.5px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0"
                >
                  <Download className="w-4 h-4" />
                  <span>Tải APK {activeVersionLabel}</span>
                </a>
                <button
                  type="button"
                  onClick={onOpenWebApp}
                  className="inline-flex items-center gap-1.5 px-2 py-3 text-[14.5px] font-semibold text-[#234031] hover:text-[#14251D] underline-offset-4 hover:underline transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <span>Dùng thử bản web</span>
                  <ArrowRight className="w-4 h-4" />
                </button>
              </div>

              <p className="text-[12.5px] text-[#5D7066] font-mono tabular-nums">
                Android 8.0+ · Miễn phí · Không quảng cáo · {ANDROID_PACKAGE_ID}
              </p>
            </div>

            <div className="lg:col-span-6 flex">
              <div className="w-full rounded-[28px] overflow-hidden border border-[#DCE4DC] bg-[#E8ECF0] shadow-[0_24px_60px_-28px_rgba(16,30,23,0.22)]">
                <EditorialImage
                  src={heroIphoneImg}
                  alt="Mockup iPhone titan tự nhiên hiển thị giao diện lịch chi tiêu tối giản Tally"
                  className="w-full aspect-[16/10] lg:aspect-auto lg:h-full object-cover"
                  fallbackLabel="Tally — Lịch chi tiêu trên di động"
                  fallbackIcon={<Calendar className="w-10 h-10" />}
                />
              </div>
            </div>
          </div>

          {/* 4-column summary strip separated by hairlines */}
          <div className="mt-12 lg:mt-16 pt-7 pb-7 border-y border-[#DCE5DC] grid grid-cols-2 lg:grid-cols-4 gap-6 lg:gap-8">
            <div>
              <p className="text-[24px] font-bold tracking-[-0.02em] text-[#14251D] tabular-nums">
                {activeVersionLabel}
              </p>
              <p className="text-[13px] text-[#55695E] mt-1 tabular-nums">
                Bản phát hành Android · Build {DEFAULT_VERSION_CODE}
              </p>
            </div>
            <div>
              <p className="text-[24px] font-bold tracking-[-0.02em] text-[#14251D] tabular-nums">
                18+
              </p>
              <p className="text-[13px] text-[#55695E] mt-1">
                Ngân hàng & ví điện tử tự nhận diện
              </p>
            </div>
            <div>
              <p className="text-[24px] font-bold tracking-[-0.02em] text-[#14251D]">
                3 góc nhìn
              </p>
              <p className="text-[13px] text-[#55695E] mt-1">
                Danh mục · Lịch nhiệt · Bản đồ
              </p>
            </div>
            <div>
              <p className="text-[24px] font-bold tracking-[-0.02em] text-[#14251D]">
                Riêng tư
              </p>
              <p className="text-[13px] text-[#55695E] mt-1">
                Lưu trên máy, đồng bộ khi bạn đăng nhập
              </p>
            </div>
          </div>
        </section>

        {/* Section 2: Real-Proportion 4-Screen Android App Showcase */}
        <AppScreenshotShowcase />

        {/* Section 3: Capabilities (Asymmetric Bento Grid) */}
        <section
          id="tinh-nang"
          className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-12 lg:py-16 scroll-mt-20"
        >
          <div className="max-w-2xl mb-10">
            <h2
              className="font-bold tracking-[-0.025em] text-[#14251D] leading-[1.18] mb-3"
              style={{
                fontSize: 'clamp(1.75rem, 3vw, 2.35rem)',
                textWrap: 'balance',
              }}
            >
              Thiết kế để ghi chép nhanh trong vài giây mỗi ngày
            </h2>
            <p className="text-[15.5px] leading-[1.6] text-[#4C6055]">
              Mọi công cụ xoay quanh một mục tiêu duy nhất: biết hôm nay tiêu bao
              nhiêu, sắp tới hạn hóa đơn nào và tiền thực sự chảy đi đâu.
            </p>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
            {/* 01. Wide Calendar Heat Card */}
            <article className="lg:col-span-2 bg-white rounded-2xl border border-[#DDE6DD] p-6 sm:p-8 flex flex-col justify-between gap-6">
              <div>
                <h3 className="text-[19px] font-bold tracking-[-0.015em] text-[#14251D] mb-2">
                  01. Lịch nhiệt chi tiêu & hóa đơn định kỳ
                </h3>
                <p className="text-[15px] leading-[1.6] text-[#4C6055] max-w-[60ch]">
                  Mỗi ô ngày tự đổi sắc độ xanh, vàng hoặc đỏ theo hạn mức bạn đặt
                  sẵn. Hóa đơn thuê nhà, điện nước, internet được ghim trước ngày
                  tới hạn để không bao giờ đóng trễ.
                </p>
              </div>

              <div className="grid grid-cols-7 gap-2 pt-2">
                {HEAT_SAMPLE.map((cell) => (
                  <div
                    key={cell.day}
                    className={`rounded-lg px-2 py-2.5 flex flex-col justify-between min-h-[58px] ${HEAT_BG[cell.level]}`}
                  >
                    <span className="text-[11px] font-semibold tabular-nums opacity-80">
                      {cell.day}
                    </span>
                    <span className="text-[11px] sm:text-[12px] font-bold tabular-nums truncate">
                      {cell.amount}
                    </span>
                  </div>
                ))}
              </div>

              <div className="flex flex-wrap items-center gap-x-4 gap-y-1 text-[12.5px] text-[#5D7066]">
                <span>Xanh: Trong mức ổn</span>
                <span aria-hidden="true">·</span>
                <span>Vàng: Gần chạm ngưỡng</span>
                <span aria-hidden="true">·</span>
                <span>Đỏ: Vượt hạn mức ngày</span>
              </div>
            </article>

            {/* 02. Square Receipt Camera */}
            <article className="bg-white rounded-2xl border border-[#DDE6DD] overflow-hidden flex flex-col">
              <div className="aspect-[4/3] w-full overflow-hidden bg-[#E7EEE8]">
                <EditorialImage
                  src={camReceiptImg}
                  alt="Chụp ảnh ly cà phê và hóa đơn khung vuông ngay trên điện thoại"
                  className="w-full h-full object-cover"
                  fallbackLabel="Camera hóa đơn khung vuông"
                  fallbackIcon={<Camera className="w-8 h-8" />}
                />
              </div>
              <div className="p-6 flex-1 flex flex-col">
                <h3 className="text-[18px] font-bold tracking-[-0.015em] text-[#14251D] mb-2">
                  02. Chụp ảnh hóa đơn vuông
                </h3>
                <p className="text-[14.5px] leading-[1.6] text-[#4C6055]">
                  Camera tích hợp sẵn khung vuông 1:1 với đèn flash, zoom 1×/2×
                  và đổi cam trước sau. Gắn thẳng ảnh bữa ăn hay biên lai vào đúng
                  ô ngày trên lịch.
                </p>
              </div>
            </article>

            {/* 03. Spending Bubble Map */}
            <article className="bg-white rounded-2xl border border-[#DDE6DD] overflow-hidden flex flex-col">
              <div className="aspect-[4/3] w-full overflow-hidden bg-[#E7EEE8]">
                <EditorialImage
                  src={deskMapImg}
                  alt="Bản đồ chi tiêu tối giản trên điện thoại bên cạnh ví da xanh rêu"
                  className="w-full h-full object-cover"
                  fallbackLabel="Bản đồ chi tiêu theo khu vực"
                  fallbackIcon={<MapPin className="w-8 h-8" />}
                />
              </div>
              <div className="p-6 flex-1 flex flex-col">
                <h3 className="text-[18px] font-bold tracking-[-0.015em] text-[#14251D] mb-2">
                  03. Bản đồ chi tiêu khu vực
                </h3>
                <p className="text-[14.5px] leading-[1.6] text-[#4C6055]">
                  Tự động gom cụm các khoản chi có vị trí lên bản đồ trực quan,
                  giúp bạn nhìn ra ngay khu vực nào tốn tiền nhiều nhất trong
                  tháng.
                </p>
              </div>
            </article>

            {/* 04. Wide Auto Bank Listener & Voice */}
            <article className="lg:col-span-2 bg-white rounded-2xl border border-[#DDE6DD] p-6 sm:p-8 flex flex-col justify-between gap-6">
              <div className="grid grid-cols-1 md:grid-cols-2 gap-6 items-start">
                <div>
                  <h3 className="text-[19px] font-bold tracking-[-0.015em] text-[#14251D] mb-2">
                    04. Tự ghi biến động số dư & giọng nói
                  </h3>
                  <p className="text-[14.5px] leading-[1.6] text-[#4C6055]">
                    Bật quyền đọc thông báo ngân hàng để Tally tự bắt giao dịch
                    chuyển khoản, tách số tiền và xếp nhóm chi tiêu như đổ xăng,
                    ăn uống, cà phê, mua sắm hay hóa đơn.
                  </p>
                </div>

                <div className="rounded-xl bg-[#F4F8F4] p-4 border border-[#E2EAE2]">
                  <div className="flex items-center gap-2 text-[12.5px] font-semibold text-[#234031] mb-1.5">
                    <Mic className="w-3.5 h-3.5" />
                    <span>Ví dụ nhập bằng giọng nói</span>
                  </div>
                  <p className="text-[14px] text-[#172A21] leading-[1.5]">
                    “Đổ xăng năm mươi nghìn sáng nay”
                  </p>
                  <p className="text-[12.5px] font-mono tabular-nums text-[#4E6357] mt-2">
                    → 50.000₫ · Di chuyển · Hôm nay
                  </p>
                </div>
              </div>

              <div className="pt-4 border-t border-[#E6ECE6]">
                <p className="text-[12.5px] font-semibold text-[#234031] mb-2">
                  Các ngân hàng & ví được hỗ trợ tự nhận diện
                </p>
                <p className="text-[13.5px] leading-[1.7] text-[#52665B]">
                  {SUPPORTED_BANKS.join(' · ')}
                </p>
              </div>
            </article>
          </div>
        </section>

        {/* Section 3: Live Interactive App Preview */}
        <section
          id="xem-thu"
          className="w-full bg-white border-y border-[#DDE6DD] py-14 lg:py-20 scroll-mt-16"
        >
          <div className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-14 items-center">
            <div className="lg:col-span-5 flex flex-col items-start">
              <h2
                className="font-bold tracking-[-0.025em] text-[#14251D] leading-[1.18] mb-4"
                style={{
                  fontSize: 'clamp(1.75rem, 3vw, 2.3rem)',
                  textWrap: 'balance',
                }}
              >
                Chạm thử ngay trước khi cài lên điện thoại
              </h2>
              <p className="text-[15.5px] leading-[1.65] text-[#4C6055] mb-6">
                Khung bên cạnh là bản xem trước hoạt động thật: bạn có thể bấm vào
                từng ngày trên lịch, xem biểu đồ thống kê, thử thêm giao dịch mới
                hoặc bật chế độ tối.
              </p>
              <ul className="space-y-3 text-[14.5px] text-[#3B5045] mb-8">
                <li className="flex items-start gap-2.5">
                  <Check className="w-4 h-4 text-[#234031] shrink-0 mt-1" />
                  <span>Tài khoản mới đăng nhập bắt đầu trống hoàn toàn, không nhồi dữ liệu mẫu.</span>
                </li>
                <li className="flex items-start gap-2.5">
                  <Check className="w-4 h-4 text-[#234031] shrink-0 mt-1" />
                  <span>Tự động kiểm tra và tải bản cập nhật APK ngay bên trong ứng dụng.</span>
                </li>
                <li className="flex items-start gap-2.5">
                  <Check className="w-4 h-4 text-[#234031] shrink-0 mt-1" />
                  <span>Hỗ trợ đăng nhập Google, Email/Mật khẩu hoặc dùng Offline hoàn toàn.</span>
                </li>
              </ul>

              <div className="flex flex-wrap items-center gap-4">
                <button
                  type="button"
                  onClick={onOpenWebApp}
                  className="inline-flex items-center gap-2 px-5 py-2.5 rounded-lg bg-[#234031] hover:bg-[#193024] text-white text-[13.5px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
                >
                  <span>Mở toàn bộ bản web</span>
                  <ArrowRight className="w-4 h-4" />
                </button>
              </div>
            </div>

            <div className="lg:col-span-7 flex justify-center lg:justify-end">
              <div className="w-full max-w-[404px]">
                <ErrorBoundary>
                  <MoniiApp />
                </ErrorBoundary>
              </div>
            </div>
          </div>
        </section>

        {/* Section 4: Privacy & Security Commitments */}
        <PrivacyPillarsSection />

        {/* Section 5: Executive Deep-Forest APK Download & 3-Step Installation */}
        <section
          id="tai-apk"
          className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-14 lg:py-20 scroll-mt-20"
        >
          <div className="rounded-[28px] bg-[linear-gradient(145deg,#12241C_0%,#1D382A_100%)] text-white p-7 sm:p-10 lg:p-12 shadow-[0_28px_60px_-30px_rgba(16,30,23,0.45)] grid grid-cols-1 lg:grid-cols-12 gap-10 lg:gap-14 items-start">
            {/* Left: Direct APK Download Portal */}
            <div className="lg:col-span-7 flex flex-col">
              <h2
                className="font-bold tracking-[-0.03em] text-white leading-[1.12] mb-3"
                style={{
                  fontSize: 'clamp(1.85rem, 3.2vw, 2.5rem)',
                  textWrap: 'balance',
                }}
              >
                Tải file APK Tally cho Android
              </h2>
              <p className="text-[13.5px] font-mono tabular-nums text-[#B4C9BC] mb-7">
                Phiên bản {activeVersionLabel}
                {apkSizeLabel ? ` · ${apkSizeLabel}` : ''}
                {release?.publishedAt ? ` · Phát hành ${formatViDate(release.publishedAt)}` : ` · Build ${DEFAULT_VERSION_CODE}`}
                {` · ${ANDROID_PACKAGE_ID}`}
              </p>

              {/* Live APK download state (no external Release page links) */}
              {repoSlug && !editingRepo ? (
                <div className="space-y-4">
                  {loadingRelease ? (
                    <div className="py-5 px-4 rounded-xl bg-white/8 border border-white/12 flex items-center gap-3 text-[14px] text-[#DCE8E0]">
                      <RefreshCw className="w-4 h-4 animate-spin text-white" />
                      <span>Đang kiểm tra bản APK mới nhất...</span>
                    </div>
                  ) : release?.apkUrl ? (
                    <div className="space-y-4">
                      <div className="flex flex-wrap items-center gap-3">
                        <a
                          href={release.apkUrl}
                          download={release.apkName || undefined}
                          className="inline-flex items-center gap-2.5 px-6 py-3.5 rounded-lg bg-white hover:bg-[#EAF1EC] text-[#14251D] text-[15px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0"
                        >
                          <Download className="w-4 h-4" />
                          <span>
                            Tải {release.apkName || `Tally-${release.tagName}.apk`}
                            {apkSizeLabel ? ` (${apkSizeLabel})` : ''}
                          </span>
                        </a>
                        <button
                          type="button"
                          onClick={async () => {
                            try {
                              await navigator.clipboard.writeText(window.location.href);
                              setCopiedPageUrl(true);
                              setTimeout(() => setCopiedPageUrl(false), 1800);
                            } catch {
                              // Ignore clipboard restriction
                            }
                          }}
                          className="inline-flex items-center gap-1.5 px-2 py-3 text-[13.5px] font-semibold text-[#D5E4DA] hover:text-white hover:underline underline-offset-4 whitespace-nowrap shrink-0 cursor-pointer"
                        >
                          {copiedPageUrl ? (
                            <>
                              <Check className="w-3.5 h-3.5" />
                              <span>Đã chép link tải</span>
                            </>
                          ) : (
                            <>
                              <Copy className="w-3.5 h-3.5" />
                              <span>Sao chép link tải</span>
                            </>
                          )}
                        </button>
                      </div>

                      {release.notes && (
                        <div className="pt-4 border-t border-white/12">
                          <p className="text-[12.5px] font-semibold text-white mb-1.5">
                            Điểm mới trong {release.tagName}
                          </p>
                          <p className="text-[13.5px] leading-[1.65] text-[#C4D6CB] whitespace-pre-line">
                            {release.notes}
                          </p>
                        </div>
                      )}

                      {release.sha1 && (
                        <div className="pt-3 border-t border-white/12 flex flex-wrap items-center justify-between gap-2 text-[12px] font-mono text-[#B4C9BC]">
                          <span className="truncate">SHA-1: {release.sha1}</span>
                          <button
                            type="button"
                            onClick={() => void handleCopySha1(release.sha1!)}
                            className="inline-flex items-center gap-1 font-sans text-[12px] font-semibold text-white hover:underline shrink-0 cursor-pointer"
                          >
                            {copiedSha1 ? (
                              <>
                                <Check className="w-3.5 h-3.5" />
                                <span>Đã chép</span>
                              </>
                            ) : (
                              <>
                                <Copy className="w-3.5 h-3.5" />
                                <span>Chép SHA-1</span>
                              </>
                            )}
                          </button>
                        </div>
                      )}
                    </div>
                  ) : (
                    <div className="p-4 rounded-xl bg-white/8 border border-[#F0A89E]/35 space-y-3">
                      <p className="text-[13.5px] leading-[1.55] text-[#FFD8D2]">
                        {releaseError ||
                          `Bản ${release?.tagName ?? ''} hiện chưa sẵn sàng tệp APK tải trực tiếp. Vui lòng thử lại sau ít phút.`}
                      </p>
                      <button
                        type="button"
                        onClick={() => setReleaseRetryTick((t) => t + 1)}
                        className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-white/12 hover:bg-white/20 text-white text-[12.5px] font-semibold cursor-pointer transition-colors"
                      >
                        <RefreshCw className="w-3.5 h-3.5" />
                        <span>Thử lại</span>
                      </button>
                    </div>
                  )}

                  {!ENV_REPO && (
                    <p className="text-[12.5px] text-[#9EB5A7]">
                      <button
                        type="button"
                        onClick={() => {
                          setRepoInput(repoSlug);
                          setEditingRepo(true);
                        }}
                        className="font-semibold text-[#DCE8E0] hover:text-white hover:underline cursor-pointer"
                      >
                        Đổi nguồn phát hành
                      </button>
                    </p>
                  )}
                </div>
              ) : (
                <div className="space-y-4">
                  <div className="flex flex-wrap items-center gap-3">
                    <button
                      type="button"
                      onClick={() => setShowOwnerConfig((v) => !v)}
                      className="inline-flex items-center gap-2.5 px-6 py-3.5 rounded-lg bg-white hover:bg-[#EAF1EC] text-[#14251D] text-[15px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
                    >
                      <Download className="w-4 h-4" />
                      <span>Tải Tally {activeVersionLabel} (.apk)</span>
                    </button>
                    <button
                      type="button"
                      onClick={async () => {
                        try {
                          await navigator.clipboard.writeText(window.location.href);
                          setCopiedPageUrl(true);
                          setTimeout(() => setCopiedPageUrl(false), 1800);
                        } catch {
                          // Ignore clipboard restriction
                        }
                      }}
                      className="inline-flex items-center gap-1.5 px-2 py-3 text-[13.5px] font-semibold text-[#D5E4DA] hover:text-white hover:underline underline-offset-4 whitespace-nowrap shrink-0 cursor-pointer"
                    >
                      {copiedPageUrl ? (
                        <>
                          <Check className="w-3.5 h-3.5" />
                          <span>Đã chép link trang tải</span>
                        </>
                      ) : (
                        <>
                          <Copy className="w-3.5 h-3.5" />
                          <span>Sao chép link tải</span>
                        </>
                      )}
                    </button>
                  </div>

                  {!showOwnerConfig && !editingRepo ? (
                    <p className="text-[13px] text-[#B4C9BC]">
                      Miễn phí cho Android 8.0+ · Không quảng cáo{' '}
                      <span aria-hidden="true">·</span>{' '}
                      <button
                        type="button"
                        onClick={() => setShowOwnerConfig(true)}
                        className="text-[#DCE8E0] hover:text-white underline underline-offset-2 cursor-pointer"
                      >
                        Gắn nguồn phát hành APK
                      </button>
                    </p>
                  ) : (
                    <div className="pt-2 space-y-3">
                      <p className="text-[13.5px] leading-[1.55] text-[#C8D9CE]">
                        Dành cho chủ ứng dụng: nhập tên kho phát hành (ví dụ{' '}
                        <span className="font-mono text-white">ten-ban/Tally</span>)
                        để nút tải trỏ thẳng tới file <span className="font-mono text-white">.apk</span> mới nhất.
                      </p>
                      <form
                        onSubmit={handleConnectRepo}
                        className="flex flex-col sm:flex-row gap-2.5"
                      >
                        <input
                          type="text"
                          value={repoInput}
                          onChange={(e) => {
                            setRepoInput(e.target.value);
                            if (inputError) setInputError('');
                          }}
                          placeholder="owner/Tally hoặc link phát hành"
                          aria-label="Nguồn phát hành APK"
                          className="flex-1 min-w-0 px-3.5 py-2.5 rounded-lg border border-white/20 bg-white/10 focus:bg-white/15 text-[14px] text-white placeholder:text-[#9CB3A5] focus:outline-none focus-visible:ring-2 focus-visible:ring-white/40 focus:border-white/50"
                        />
                        <button
                          type="submit"
                          className="inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-lg bg-white hover:bg-[#EAF1EC] text-[#14251D] text-[13.5px] font-semibold transition-colors duration-150 whitespace-nowrap shrink-0 cursor-pointer"
                        >
                          <span>Lưu nguồn tải</span>
                        </button>
                      </form>
                      {inputError && (
                        <p className="text-[12.5px] font-medium text-[#FFC9C1]">
                          {inputError}
                        </p>
                      )}
                      <button
                        type="button"
                        onClick={() => {
                          setEditingRepo(false);
                          setShowOwnerConfig(false);
                        }}
                        className="text-[12.5px] font-semibold text-[#B4C9BC] hover:text-white cursor-pointer"
                      >
                        Đóng
                      </button>
                    </div>
                  )}
                </div>
              )}

              {/* In-app auto-update note */}
              <div className="mt-7 pt-6 border-t border-white/12 text-[13.5px] text-[#B4C9BC]">
                Sau khi cài đặt, các bản cập nhật mới sẽ tự động thông báo và tải
                ngay bên trong ứng dụng Tally.
              </div>
            </div>

            {/* Right: Clean 3-Step Install Guide */}
            <div id="cai-dat" className="lg:col-span-5 lg:pl-8 lg:border-l lg:border-white/12 scroll-mt-24">
              <h3 className="text-[17px] font-bold tracking-[-0.015em] text-white mb-5">
                Cách cài đặt trên điện thoại
              </h3>
              <ol className="divide-y divide-white/10">
                <li className="pb-4">
                  <p className="text-[14.5px] font-semibold text-white mb-1">
                    01. Tải tệp Tally.apk về máy
                  </p>
                  <p className="text-[13.5px] leading-[1.6] text-[#B9CEC1]">
                    Bấm nút tải APK ngay bên cạnh trên trình duyệt Chrome của điện
                    thoại Android (Android 8.0 trở lên).
                  </p>
                </li>
                <li className="py-4">
                  <p className="text-[14.5px] font-semibold text-white mb-1">
                    02. Cho phép cài đặt từ nguồn này
                  </p>
                  <p className="text-[13.5px] leading-[1.6] text-[#B9CEC1]">
                    Mở file vừa tải. Nếu máy hỏi quyền cài ứng dụng ngoài Play
                    Store, bật công tắc cho trình duyệt (hoặc cho Tally ở các lần
                    tự cập nhật sau).
                  </p>
                </li>
                <li className="pt-4">
                  <p className="text-[14.5px] font-semibold text-white mb-1">
                    03. Mở Tally và bắt đầu ghi chép
                  </p>
                  <p className="text-[13.5px] leading-[1.6] text-[#B9CEC1]">
                    Đăng nhập Google/Email để đồng bộ dữ liệu riêng, hoặc chọn
                    chế độ Offline nếu chỉ muốn lưu cục bộ trên máy.
                  </p>
                </li>
              </ol>
            </div>
          </div>
        </section>

        {/* Section 6: Interactive FAQ */}
        <FaqSection />
      </main>

      {/* Commercial Multi-Column Footer */}
      <footer className="w-full border-t border-[#DCE5DC] bg-white">
        <div className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-12 lg:py-14 grid grid-cols-1 md:grid-cols-12 gap-10">
          <div className="md:col-span-5">
            <a
              href="#dau-trang"
              className="inline-flex items-center gap-2 text-[18px] font-bold tracking-[-0.025em] text-[#14251D]"
            >
              <TallyIcon className="w-6.5 h-6.5 shrink-0" />
              <span>Tally</span>
            </a>
            <p className="text-[14px] leading-[1.65] text-[#52665B] mt-3 max-w-[36ch]">
              Ứng dụng lịch chi tiêu cá nhân tối giản cho người Việt trên Android.
              Theo dõi thu chi rõ ràng, không quảng cáo và tôn trọng quyền riêng tư.
            </p>
          </div>

          <div className="md:col-span-7 grid grid-cols-2 sm:grid-cols-3 gap-8 text-[13.5px]">
            <div>
              <p className="font-bold text-[#14251D] mb-3">Sản phẩm</p>
              <ul className="space-y-2.5 text-[#52665B]">
                <li>
                  <a href="#anh-man-hinh" className="hover:text-[#14251D] transition-colors">
                    Ảnh màn hình
                  </a>
                </li>
                <li>
                  <a href="#tinh-nang" className="hover:text-[#14251D] transition-colors">
                    Tính năng
                  </a>
                </li>
                <li>
                  <button
                    type="button"
                    onClick={onOpenWebApp}
                    className="hover:text-[#14251D] transition-colors cursor-pointer"
                  >
                    Bản web dùng thử
                  </button>
                </li>
                <li>
                  <a href="#tai-apk" className="hover:text-[#14251D] transition-colors">
                    Tải APK {activeVersionLabel}
                  </a>
                </li>
              </ul>
            </div>

            <div>
              <p className="font-bold text-[#14251D] mb-3">Hỗ trợ</p>
              <ul className="space-y-2.5 text-[#52665B]">
                <li>
                  <a href="#cai-dat" className="hover:text-[#14251D] transition-colors">
                    Cách cài đặt
                  </a>
                </li>
                <li>
                  <a href="#bao-mat" className="hover:text-[#14251D] transition-colors">
                    Bảo mật dữ liệu
                  </a>
                </li>
                <li>
                  <a href="#hoi-dap" className="hover:text-[#14251D] transition-colors">
                    Câu hỏi thường gặp
                  </a>
                </li>
              </ul>
            </div>

            <div>
              <p className="font-bold text-[#14251D] mb-3">Pháp lý</p>
              <ul className="space-y-2.5 text-[#52665B]">
                <li>
                  <button
                    type="button"
                    onClick={() => setLegalDoc('PRIVACY')}
                    className="hover:text-[#14251D] transition-colors cursor-pointer text-left"
                  >
                    Chính sách bảo mật
                  </button>
                </li>
                <li>
                  <button
                    type="button"
                    onClick={() => setLegalDoc('TERMS')}
                    className="hover:text-[#14251D] transition-colors cursor-pointer text-left"
                  >
                    Điều khoản sử dụng
                  </button>
                </li>
              </ul>
            </div>
          </div>
        </div>

        <div className="w-full border-t border-[#EAEFEA]">
          <div className="w-full max-w-[1200px] mx-auto px-5 sm:px-8 py-5 flex flex-col sm:flex-row items-start sm:items-center justify-between gap-2 text-[12.5px] text-[#64776D]">
            <span>© 2026 Tally. Bảo lưu mọi quyền.</span>
            <span className="font-mono tabular-nums">
              {ANDROID_PACKAGE_ID} · {activeVersionLabel}
            </span>
          </div>
        </div>
      </footer>

      <LegalModal doc={legalDoc} onClose={() => setLegalDoc(null)} />
    </div>
  );
}
