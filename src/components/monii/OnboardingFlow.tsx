import React, { useState } from 'react';
import {
  createUserWithEmailAndPassword,
  sendEmailVerification,
  sendPasswordResetEmail,
  signInWithEmailAndPassword,
  signInWithPopup,
  updateProfile,
} from 'firebase/auth';
import {
  ArrowLeft,
  ArrowRight,
  CalendarDays,
  Camera,
  CheckCircle2,
  ExternalLink,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  Mail,
  Mic,
  ShieldCheck,
  User,
} from 'lucide-react';
import {
  FIREBASE_CONSOLE_AUTH_URL,
  FIELD_LIMITS,
  auth,
  googleProvider,
  mapFirebaseAuthErrorVi,
} from '../../lib/firebase';
import { TallyIcon } from './MoniiArtwork';

export interface TallySessionInfo {
  name: string;
  email: string;
  monthlyLimit?: number;
  isGuest?: boolean;
  provider?: 'google' | 'password' | 'guest';
  emailVerified?: boolean;
  uid?: string;
}

const SLIDES = [
  {
    key: 'calendar',
    eyebrow: '01 · Lịch tài chính trực quan',
    title: 'Nhìn rõ dòng tiền mỗi ngày',
    description:
      'Mọi khoản thu chi được tô màu nhiệt theo hạn mức trên lịch tháng, giúp bạn nhận ra ngay ngày chi nhiều mà không cần đọc bảng số phức tạp.',
    accent: '#2E4C3B',
  },
  {
    key: 'capture',
    eyebrow: '02 · Ghi chép siêu tốc',
    title: 'Chụp ảnh hoặc nói tiếng Việt',
    description:
      'Lưu ảnh bữa ăn, hóa đơn trực tiếp lên từng ô ngày hoặc đọc câu tự nhiên như “Cơm trưa 45k” để tự tách số tiền và phân loại.',
    accent: '#3C6E52',
  },
  {
    key: 'control',
    eyebrow: '03 · Bảo mật với Firebase',
    title: 'Đồng bộ đám mây riêng tư',
    description:
      'Đăng nhập bằng Google hoặc Email/Mật khẩu. Dữ liệu được tách riêng theo tài khoản với Cloud Firestore và vẫn dùng mượt khi ngoại tuyến.',
    accent: '#233A2E',
  },
] as const;

function GoogleGIcon() {
  return (
    <svg viewBox="0 0 24 24" className="w-4.5 h-4.5 shrink-0" aria-hidden="true">
      <path
        fill="#4285F4"
        d="M23.52 12.27c0-.85-.08-1.68-.22-2.48H12v4.69h6.46a5.52 5.52 0 0 1-2.4 3.62v3.01h3.88c2.27-2.09 3.58-5.17 3.58-8.84Z"
      />
      <path
        fill="#34A853"
        d="M12 24c3.24 0 5.95-1.07 7.94-2.89l-3.88-3.01c-1.07.72-2.45 1.15-4.06 1.15-3.12 0-5.77-2.11-6.72-4.95H1.27v3.1A12 12 0 0 0 12 24Z"
      />
      <path
        fill="#FBBC05"
        d="M5.28 14.3a7.2 7.2 0 0 1 0-4.6V6.6H1.27a12 12 0 0 0 0 10.8l4.01-3.1Z"
      />
      <path
        fill="#EA4335"
        d="M12 4.75c1.76 0 3.34.61 4.58 1.8l3.44-3.44C17.95 1.19 15.24 0 12 0A12 12 0 0 0 1.27 6.6l4.01 3.1c.95-2.84 3.6-4.95 6.72-4.95Z"
      />
    </svg>
  );
}

function SlideIllustration({ slideKey }: { slideKey: (typeof SLIDES)[number]['key'] }) {
  if (slideKey === 'calendar') {
    return (
      <div className="relative w-full h-[188px] rounded-[26px] bg-gradient-to-br from-[#2B4938] to-[#1D3327] p-4 flex flex-col justify-between overflow-hidden shadow-[0_18px_36px_-18px_rgba(29,51,39,0.55)]">
        <div className="flex items-center justify-between text-white/90 text-[11px] font-bold">
          <span>Thg 12, 2026</span>
          <span className="text-[#9EE0AC] tabular-nums">+13.875.000 ₫</span>
        </div>
        <div className="grid grid-cols-7 gap-1.5 my-2">
          {[
            ['1', '#C9DFC7', '25k'],
            ['2', '#C9DFC7', '50k'],
            ['3', '#8ED19C', '50k'],
            ['4', '#FFE2C9', '120k'],
            ['5', '#C9DFC7', '30k'],
            ['6', '#FFD6DF', '650k'],
            ['7', '#C9DFC7', '45k'],
            ['8', '#FFE2C9', '160k'],
            ['9', '#C9DFC7', '20k'],
            ['10', '#C9DFC7', '58k'],
            ['11', '#C9DFC7', '69k'],
            ['12', '#FFE2C9', '125k'],
            ['13', '#C9DFC7', '5k'],
            ['14', '#C9DFC7', '89k'],
          ].map(([d, bg, amt]) => (
            <div
              key={d}
              style={{ backgroundColor: bg }}
              className="aspect-square rounded-[9px] p-1 flex flex-col justify-between text-[#1D3528]"
            >
              <span className="text-[7px] font-extrabold bg-white/85 rounded-full px-1 self-end tabular-nums leading-tight">
                {amt}
              </span>
              <span className="text-[8px] font-bold leading-none">{d}</span>
            </div>
          ))}
        </div>
        <div className="flex items-center gap-2 text-[10px] font-semibold text-white/80">
          <CalendarDays className="w-3.5 h-3.5 text-[#8ED19C]" />
          <span>Phân ngưỡng màu tự động theo hạn mức cá nhân</span>
        </div>
      </div>
    );
  }

  if (slideKey === 'capture') {
    return (
      <div className="relative w-full h-[188px] rounded-[26px] bg-gradient-to-br from-[#355A45] to-[#1F372B] p-5 flex flex-col justify-between overflow-hidden shadow-[0_18px_36px_-18px_rgba(29,51,39,0.55)]">
        <div className="flex items-center gap-3">
          <div className="w-12 h-12 rounded-2xl bg-white/15 border border-white/15 flex items-center justify-center text-[#9CE0AA]">
            <Camera className="w-6 h-6" />
          </div>
          <div className="flex-1 rounded-2xl bg-white/12 px-3.5 py-2.5 text-white">
            <p className="text-[10px] text-[#CFE6D4] font-semibold">Ảnh hóa đơn · Ngày 15</p>
            <p className="text-[13px] font-extrabold tabular-nums">Cơm tấm · 56.000 ₫</p>
          </div>
        </div>

        <div className="flex items-center gap-3">
          <div className="flex-1 rounded-2xl bg-white text-[#1E3629] px-3.5 py-2.5 shadow-sm">
            <p className="text-[10px] text-[#4C735B] font-bold">Nhận diện giọng nói tiếng Việt</p>
            <p className="text-[12.5px] font-extrabold mt-0.5">“Cà phê muối 35k” → -35.000 ₫</p>
          </div>
          <div className="w-12 h-12 rounded-2xl bg-[#F6D16C] flex items-center justify-center text-[#243B2E] shrink-0">
            <Mic className="w-6 h-6" />
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="relative w-full h-[188px] rounded-[26px] bg-gradient-to-br from-[#233B2E] to-[#17281F] p-5 flex flex-col justify-between overflow-hidden shadow-[0_18px_36px_-18px_rgba(29,51,39,0.55)]">
      <div className="space-y-2">
        {[
          { label: 'Tiền thuê nhà', due: 'Ngày 20', amount: '4.000.000 ₫', paid: true },
          { label: 'Internet cáp quang', due: 'Ngày 30', amount: '250.000 ₫', paid: false },
          { label: 'Điện nước sinh hoạt', due: 'Ngày 31', amount: '480.000 ₫', paid: false },
        ].map((item) => (
          <div
            key={item.label}
            className="rounded-xl bg-white/10 border border-white/10 px-3 py-2 flex items-center justify-between text-white"
          >
            <div className="flex items-center gap-2 min-w-0">
              <CheckCircle2
                className={`w-4 h-4 shrink-0 ${item.paid ? 'text-[#8ED19C]' : 'text-white/40'}`}
              />
              <div className="min-w-0">
                <p className="text-[12px] font-bold truncate">{item.label}</p>
                <p className="text-[9.5px] text-white/65">{item.due}</p>
              </div>
            </div>
            <span className="text-[11.5px] font-extrabold tabular-nums shrink-0">{item.amount}</span>
          </div>
        ))}
      </div>
      <div className="flex items-center gap-2 text-[10.5px] font-semibold text-[#C9E3CF]">
        <ShieldCheck className="w-3.5 h-3.5 text-[#F6D16C]" />
        <span>Firebase Auth & Firestore · Bảo mật theo tài khoản</span>
      </div>
    </div>
  );
}

interface OnboardingFlowProps {
  onCompleteAuth: (session: TallySessionInfo) => void;
  onPendingProfilePrefs?: (prefs: { userName: string; monthlyLimit: number }) => void;
}

export function OnboardingFlow({
  onCompleteAuth,
  onPendingProfilePrefs,
}: OnboardingFlowProps) {
  const [phase, setPhase] = useState<'INTRO' | 'AUTH'>('INTRO');
  const [slideIndex, setSlideIndex] = useState(0);
  const [authMode, setAuthMode] = useState<'LOGIN' | 'SIGNUP'>('LOGIN');

  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [budgetInput, setBudgetInput] = useState('20000000');
  const [showPassword, setShowPassword] = useState(false);

  const [busyAction, setBusyAction] = useState<'GOOGLE' | 'EMAIL' | 'RESET' | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [needsProviderEnable, setNeedsProviderEnable] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  const slide = SLIDES[slideIndex];
  const isBusy = busyAction !== null;

  const handleNextSlide = () => {
    if (slideIndex < SLIDES.length - 1) {
      setSlideIndex((i) => i + 1);
    } else {
      setPhase('AUTH');
    }
  };

  const handleGoogleSignIn = async () => {
    setError(null);
    setNotice(null);
    setNeedsProviderEnable(false);
    setBusyAction('GOOGLE');
    try {
      const cred = await signInWithPopup(auth, googleProvider);
      onCompleteAuth({
        uid: cred.user.uid,
        name: cred.user.displayName || cred.user.email?.split('@')[0] || 'Minh Anh',
        email: cred.user.email || '',
        provider: 'google',
        emailVerified: cred.user.emailVerified,
        isGuest: false,
      });
    } catch (err) {
      const mapped = mapFirebaseAuthErrorVi(err);
      setError(mapped.message);
      setNeedsProviderEnable(Boolean(mapped.needsProviderEnable));
    } finally {
      setBusyAction(null);
    }
  };

  const handleEmailSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setNeedsProviderEnable(false);

    const trimmedEmail = email.trim().toLowerCase();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      setError('Vui lòng nhập địa chỉ email hợp lệ.');
      return;
    }
    if (password.length < 6) {
      setError('Mật khẩu cần tối thiểu 6 ký tự.');
      return;
    }

    setBusyAction('EMAIL');
    try {
      if (authMode === 'SIGNUP') {
        const cleanName = name.trim().slice(0, FIELD_LIMITS.userNameMax);
        if (!cleanName) {
          setError('Vui lòng nhập họ tên hiển thị.');
          setBusyAction(null);
          return;
        }
        const parsedLimit = Math.max(
          100_000,
          Math.min(10_000_000_000, Number(budgetInput.replace(/[^\d]/g, '')) || 20_000_000)
        );
        onPendingProfilePrefs?.({ userName: cleanName, monthlyLimit: parsedLimit });

        const cred = await createUserWithEmailAndPassword(auth, trimmedEmail, password);
        await updateProfile(cred.user, { displayName: cleanName });
        try {
          await sendEmailVerification(cred.user);
        } catch {
          // Non-blocking: user can resend verification inside the app.
        }
        onCompleteAuth({
          uid: cred.user.uid,
          name: cleanName,
          email: cred.user.email || trimmedEmail,
          monthlyLimit: parsedLimit,
          provider: 'password',
          emailVerified: cred.user.emailVerified,
          isGuest: false,
        });
      } else {
        const cred = await signInWithEmailAndPassword(auth, trimmedEmail, password);
        onCompleteAuth({
          uid: cred.user.uid,
          name: cred.user.displayName || cred.user.email?.split('@')[0] || 'Minh Anh',
          email: cred.user.email || trimmedEmail,
          provider: 'password',
          emailVerified: cred.user.emailVerified,
          isGuest: false,
        });
      }
    } catch (err) {
      const mapped = mapFirebaseAuthErrorVi(err);
      setError(mapped.message);
      setNeedsProviderEnable(Boolean(mapped.needsProviderEnable));
    } finally {
      setBusyAction(null);
    }
  };

  const handlePasswordReset = async () => {
    setError(null);
    setNotice(null);
    setNeedsProviderEnable(false);

    const trimmedEmail = email.trim().toLowerCase();
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail)) {
      setError('Nhập email của bạn trước để nhận liên kết đặt lại mật khẩu.');
      return;
    }

    setBusyAction('RESET');
    try {
      await sendPasswordResetEmail(auth, trimmedEmail);
      setNotice('Đã gửi email đặt lại mật khẩu. Vui lòng kiểm tra hộp thư (cả mục Spam).');
    } catch (err) {
      const mapped = mapFirebaseAuthErrorVi(err);
      setError(mapped.message);
      setNeedsProviderEnable(Boolean(mapped.needsProviderEnable));
    } finally {
      setBusyAction(null);
    }
  };

  const handleGuestStart = () => {
    onCompleteAuth({
      name: 'Minh Anh',
      email: 'guest@tally.local',
      isGuest: true,
      provider: 'guest',
    });
  };

  if (phase === 'INTRO') {
    return (
      <div className="flex-1 flex flex-col justify-between px-5 pt-3 pb-6 bg-[#F7FAF7] dark:bg-[#111815]">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <TallyIcon className="w-8 h-8 shrink-0" />
            <span className="text-[19px] font-extrabold tracking-[-0.03em] text-[#1F382B] dark:text-[#E5F2EA]">
              Tally
            </span>
          </div>
          <button
            type="button"
            onClick={() => setPhase('AUTH')}
            className="text-[12.5px] font-bold text-[#5A7265] dark:text-[#9CB5A6] hover:text-[#1F382B] dark:hover:text-white px-2 py-1 cursor-pointer"
          >
            Bỏ qua
          </button>
        </div>

        <div className="my-auto py-4 space-y-6">
          <SlideIllustration slideKey={slide.key} />

          <div className="space-y-2.5 text-left">
            <p className="text-[11px] font-bold uppercase tracking-[0.08em] text-[#3F7052] dark:text-[#8ED19C]">
              {slide.eyebrow}
            </p>
            <h1 className="text-[26px] font-extrabold tracking-[-0.03em] leading-[1.18] text-[#1B3125] dark:text-[#E7F2EB] text-balance">
              {slide.title}
            </h1>
            <p className="text-[13.5px] leading-[1.6] text-[#5B7065] dark:text-[#A3B9AC]">
              {slide.description}
            </p>
          </div>
        </div>

        <div className="space-y-4">
          <div className="flex items-center justify-center gap-2">
            {SLIDES.map((s, idx) => (
              <button
                key={s.key}
                type="button"
                aria-label={`Slide ${idx + 1}`}
                onClick={() => setSlideIndex(idx)}
                className={`h-1.5 rounded-full transition-all cursor-pointer ${
                  idx === slideIndex
                    ? 'w-7 bg-[#2B4A38] dark:bg-[#8ED19C]'
                    : 'w-2 bg-[#CBD8CC] dark:bg-[#31443A]'
                }`}
              />
            ))}
          </div>

          <div className="flex items-center gap-2.5">
            {slideIndex > 0 && (
              <button
                type="button"
                onClick={() => setSlideIndex((i) => i - 1)}
                aria-label="Quay lại"
                className="w-12 h-12 rounded-2xl bg-[#E5EFE5] dark:bg-[#22312A] text-[#213B2D] dark:text-[#D5ECDD] flex items-center justify-center shrink-0 hover:brightness-95 transition cursor-pointer"
              >
                <ArrowLeft className="w-5 h-5" />
              </button>
            )}
            <button
              type="button"
              onClick={handleNextSlide}
              className="flex-1 h-12 rounded-2xl bg-[#2B4A38] hover:bg-[#213A2B] text-white text-[14px] font-bold flex items-center justify-center gap-2 shadow-[0_12px_24px_-12px_rgba(33,58,43,0.7)] transition active:scale-[0.98] cursor-pointer"
            >
              <span>{slideIndex === SLIDES.length - 1 ? 'Bắt đầu ngay' : 'Tiếp tục'}</span>
              <ArrowRight className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex-1 flex flex-col justify-between px-5 pt-3 pb-5 overflow-y-auto soft-scroll bg-[#F7FAF7] dark:bg-[#111815]">
      <div className="space-y-3.5">
        <div className="flex items-center justify-between">
          <button
            type="button"
            onClick={() => setPhase('INTRO')}
            className="inline-flex items-center gap-1.5 text-[12px] font-bold text-[#5A7265] dark:text-[#9CB5A6] hover:text-[#1F382B] cursor-pointer"
          >
            <ArrowLeft className="w-4 h-4" />
            <span>Giới thiệu</span>
          </button>
          <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-[#3F6B51] dark:text-[#8ED19C]">
            <ShieldCheck className="w-3.5 h-3.5" />
            <span>Firebase Auth</span>
          </span>
        </div>

        <div className="pt-0.5 flex flex-col items-center text-center">
          <TallyIcon className="w-12 h-12 shadow-lg rounded-[16px]" />
          <h1 className="mt-2.5 text-[22px] font-extrabold tracking-[-0.03em] text-[#1B3125] dark:text-[#E7F2EB]">
            {authMode === 'LOGIN' ? 'Đăng nhập Tally' : 'Tạo tài khoản Tally'}
          </h1>
          <p className="mt-0.5 text-[12px] text-[#64786D] dark:text-[#9CB2A5]">
            Đồng bộ lịch chi tiêu riêng tư qua Google hoặc Email.
          </p>
        </div>

        {/* Google Sign-In */}
        <button
          type="button"
          onClick={handleGoogleSignIn}
          disabled={isBusy}
          className="w-full h-11 rounded-2xl bg-white dark:bg-[#1A2420] border border-[#D4E0D5] dark:border-[#2D3E36] hover:bg-[#EFF5EF] dark:hover:bg-[#23302A] text-[#1D3127] dark:text-[#E7F2EB] text-[13px] font-bold flex items-center justify-center gap-2.5 shadow-xs transition active:scale-[0.99] disabled:opacity-60 cursor-pointer"
        >
          {busyAction === 'GOOGLE' ? (
            <Loader2 className="w-4 h-4 animate-spin" />
          ) : (
            <GoogleGIcon />
          )}
          <span>Tiếp tục với Google</span>
        </button>

        <div className="flex items-center gap-3 text-[11px] text-[#83968C]">
          <div className="flex-1 h-px bg-[#DCE5DC] dark:bg-[#26342D]" />
          <span>hoặc dùng email</span>
          <div className="flex-1 h-px bg-[#DCE5DC] dark:bg-[#26342D]" />
        </div>

        {/* Segmented Tabs */}
        <div className="grid grid-cols-2 gap-1 p-1 rounded-2xl bg-[#E8F0E8] dark:bg-[#1C2722]">
          {(['LOGIN', 'SIGNUP'] as const).map((mode) => (
            <button
              key={mode}
              type="button"
              disabled={isBusy}
              onClick={() => {
                setAuthMode(mode);
                setError(null);
                setNotice(null);
                setNeedsProviderEnable(false);
              }}
              className={`py-2 rounded-xl text-[12.5px] font-bold transition cursor-pointer ${
                authMode === mode
                  ? 'bg-white dark:bg-[#2A3B32] text-[#1D3528] dark:text-[#E7F2EB] shadow-xs'
                  : 'text-[#62766C] dark:text-[#8FA599]'
              }`}
            >
              {mode === 'LOGIN' ? 'Đăng nhập' : 'Đăng ký'}
            </button>
          ))}
        </div>

        {/* Email / Password Form */}
        <form onSubmit={handleEmailSubmit} className="space-y-2.5">
          {authMode === 'SIGNUP' && (
            <label className="relative block">
              <User className="w-4 h-4 text-[#7A8E83] absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={name}
                maxLength={FIELD_LIMITS.userNameMax}
                onChange={(e) => setName(e.target.value)}
                placeholder="Họ tên hiển thị (VD: Minh Anh)"
                className="w-full pl-10 pr-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1A2420] border border-[#DCE6DD] dark:border-[#2C3C34] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] placeholder:text-[#8A9B92] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
              />
            </label>
          )}

          <label className="relative block">
            <Mail className="w-4 h-4 text-[#7A8E83] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="email"
              value={email}
              maxLength={FIELD_LIMITS.emailMax}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="Địa chỉ email"
              autoComplete="email"
              required
              className="w-full pl-10 pr-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1A2420] border border-[#DCE6DD] dark:border-[#2C3C34] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] placeholder:text-[#8A9B92] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
          </label>

          <label className="relative block">
            <Lock className="w-4 h-4 text-[#7A8E83] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type={showPassword ? 'text' : 'password'}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Mật khẩu (tối thiểu 6 ký tự)"
              autoComplete={authMode === 'LOGIN' ? 'current-password' : 'new-password'}
              required
              className="w-full pl-10 pr-10 py-2.5 rounded-xl bg-white dark:bg-[#1A2420] border border-[#DCE6DD] dark:border-[#2C3C34] text-[13px] text-[#1F3128] dark:text-[#E7F2EB] placeholder:text-[#8A9B92] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
            />
            <button
              type="button"
              onClick={() => setShowPassword((s) => !s)}
              aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
              className="absolute right-3 top-1/2 -translate-y-1/2 text-[#7A8E83] hover:text-[#2B4A38] cursor-pointer"
            >
              {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
            </button>
          </label>

          {authMode === 'SIGNUP' ? (
            <label className="block space-y-1">
              <span className="text-[11px] font-semibold text-[#66786F] dark:text-[#96ACA0] px-0.5">
                Hạn mức chi tiêu tháng (VND)
              </span>
              <input
                type="text"
                inputMode="numeric"
                value={budgetInput}
                onChange={(e) => setBudgetInput(e.target.value)}
                className="w-full px-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1A2420] border border-[#DCE6DD] dark:border-[#2C3C34] text-[13px] font-bold tabular-nums text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
              />
            </label>
          ) : (
            <div className="flex justify-end px-0.5">
              <button
                type="button"
                onClick={handlePasswordReset}
                disabled={isBusy}
                className="text-[11.5px] font-semibold text-[#365D46] dark:text-[#8ED19C] hover:underline cursor-pointer disabled:opacity-60"
              >
                {busyAction === 'RESET' ? 'Đang gửi email...' : 'Quên mật khẩu?'}
              </button>
            </div>
          )}

          {error && (
            <div className="rounded-xl bg-[#FDF2F2] dark:bg-[#341E20] border border-[#F8CFCF] dark:border-[#5D3035] px-3 py-2 text-[11.5px] font-semibold text-[#B91C1C] dark:text-[#FCA5A5] space-y-1.5">
              <p>{error}</p>
              {needsProviderEnable && (
                <a
                  href={FIREBASE_CONSOLE_AUTH_URL}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="inline-flex items-center gap-1 underline font-bold text-[#991B1B] dark:text-[#FECACA]"
                >
                  <span>Mở Firebase Console để bật</span>
                  <ExternalLink className="w-3 h-3" />
                </a>
              )}
            </div>
          )}

          {notice && (
            <div className="rounded-xl bg-[#ECF7EE] dark:bg-[#1D3226] border border-[#C6E6CB] dark:border-[#2E553D] px-3 py-2 text-[11.5px] font-semibold text-[#235436] dark:text-[#A9E3B5]">
              {notice}
            </div>
          )}

          <button
            type="submit"
            disabled={isBusy}
            className="w-full h-11 rounded-2xl bg-[#2B4A38] hover:bg-[#213A2B] text-white text-[13.5px] font-bold flex items-center justify-center gap-2 shadow-[0_10px_22px_-12px_rgba(33,58,43,0.75)] transition active:scale-[0.98] disabled:opacity-60 cursor-pointer"
          >
            {busyAction === 'EMAIL' && <Loader2 className="w-4 h-4 animate-spin" />}
            <span>{authMode === 'LOGIN' ? 'Đăng nhập bằng Email' : 'Đăng ký & Gửi xác nhận'}</span>
          </button>
        </form>
      </div>

      {/* Offline Guest Preview */}
      <div className="pt-3 space-y-2">
        <button
          type="button"
          onClick={handleGuestStart}
          disabled={isBusy}
          className="w-full h-10 rounded-2xl bg-transparent border border-[#D4E0D5] dark:border-[#2D3E36] hover:bg-[#EFF5EF] dark:hover:bg-[#23302A] text-[#355042] dark:text-[#C8DFD0] text-[12.5px] font-bold transition cursor-pointer disabled:opacity-60"
        >
          Khám phá ngay với dữ liệu mẫu (Offline)
        </button>
      </div>
    </div>
  );
}
