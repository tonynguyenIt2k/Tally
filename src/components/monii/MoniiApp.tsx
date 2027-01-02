import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  onAuthStateChanged,
  sendEmailVerification,
  signOut,
  type User as FirebaseUser,
} from 'firebase/auth';
import {
  Calendar,
  Camera,
  ChevronLeft,
  ChevronRight,
  Cloud,
  FileText,
  Loader2,
  Lock,
  LogOut,
  MailCheck,
  Mic,
  Moon,
  PieChart,
  RefreshCw,
  ShieldCheck,
  Sun,
  User,
} from 'lucide-react';
import type {
  AdminManagedUser,
  BalanceMode,
  Bill,
  BillingConfig,
  BudgetSettings,
  MoniiStoreState,
  MoniiTab,
  PaymentOrderInfo,
  PromoCodeInfo,
  SubscriptionInfo,
  Transaction,
} from '../../types/monii';
import {
  DEFAULT_SETTINGS,
  INITIAL_STORE,
  monthKey,
  toDateKey,
} from '../../data/seedData';
import { useI18n } from '../../lib/i18n';
import { auth } from '../../lib/firebase';
import {
  ensureUserProfile,
  fetchUserBills,
  fetchUserTransactions,
  importSampleDataToFirestore,
  removeBillRemote,
  removeTransactionRemote,
  saveBillRemote,
  saveTransactionRemote,
  toggleBillPaidRemote,
  updateUserProfileRemote,
} from '../../lib/firestoreService';
import {
  adminApprovePaymentOrder,
  adminGrantUserLifetime,
  adminGrantUserVip,
  adminRejectPaymentOrder,
  adminRevokeUserVip,
  adminSetUserLock,
  checkIsAdmin,
  createAdminPromoCode,
  createPaymentOrder,
  deleteAdminPromoCode,
  ensureSubscription,
  evaluateEntitlement,
  extractPromoCodeFromQr,
  fetchBillingConfig,
  getGuestTrialSubscription,
  isSubscriptionCurrentlyLocked,
  listAdminManagedUsers,
  listAdminPromoCodes,
  listAllPaymentOrders,
  listMyPaymentOrders,
  redeemPromoCode,
  saveBillingConfig,
  toggleAdminPromoActive,
} from '../../lib/subscriptionService';
import { MoniiLogo, TallyIcon } from './MoniiArtwork';
import { CalendarView } from './CalendarView';
import { BillsView } from './BillsView';
import { StatsView } from './StatsView';
import { ProfileView } from './ProfileView';
import { AdminConsoleSection } from './VipSection';
import { PromoRedeemModal } from './PromoRedeemModal';
import {
  AddTransactionSheet,
  DayDetailSheet,
  PhotoGallerySheet,
  VoiceEntrySheet,
} from './MoniiModals';
import { OnboardingFlow, type TallySessionInfo } from './OnboardingFlow';
import { GuidedTourOverlay, TOUR_STEPS } from './GuidedTour';

const STORAGE_KEY = 'tally-money-calendar-v1';
const GUEST_KEY = 'tally-guest-session-v1';
const TOUR_DONE_KEY = 'tally-tour-done-v1';
const LEGACY_STORAGE_KEYS = [
  'verdant-money-calendar-v1',
  'anchi-money-calendar-v1',
  'monii-money-calendar-v1',
];

function loadStore(): MoniiStoreState {
  try {
    const raw =
      localStorage.getItem(STORAGE_KEY) ??
      LEGACY_STORAGE_KEYS.map((k) => localStorage.getItem(k)).find(Boolean) ??
      null;
    if (!raw) return INITIAL_STORE;
    const parsed = JSON.parse(raw) as MoniiStoreState;
    if (!Array.isArray(parsed.transactions) || !Array.isArray(parsed.bills) || !parsed.settings) {
      return INITIAL_STORE;
    }
    return parsed;
  } catch {
    return INITIAL_STORE;
  }
}

function getProviderType(user: FirebaseUser): 'google' | 'password' {
  return user.providerData.some((p) => p.providerId === 'google.com') ? 'google' : 'password';
}

interface MoniiAppProps {
  onOpenDownloadApk?: () => void;
}

export function MoniiApp({ onOpenDownloadApk }: MoniiAppProps = {}) {
  const { tr, formatMonth, lang } = useI18n();
  const [store, setStore] = useState<MoniiStoreState>(() => loadStore());
  const [year, setYear] = useState(2026);
  const [monthIndex, setMonthIndex] = useState(11); // December (0-indexed)
  const [selectedDay, setSelectedDay] = useState(29);
  const [tab, setTab] = useState<MoniiTab>('CALENDAR');
  const [balanceMode, setBalanceMode] = useState<BalanceMode>('AVAILABLE');

  // Firebase Auth Readiness Gate
  const [authReady, setAuthReady] = useState(false);
  const [fbUser, setFbUser] = useState<FirebaseUser | null>(null);
  const [isGuest, setIsGuest] = useState<boolean>(() => {
    try {
      return localStorage.getItem(GUEST_KEY) === 'true';
    } catch {
      return false;
    }
  });
  const [emailVerifiedFlag, setEmailVerifiedFlag] = useState(false);
  const [cloudLoading, setCloudLoading] = useState(false);
  const [bannerMessage, setBannerMessage] = useState<string | null>(null);
  const [verifyBusy, setVerifyBusy] = useState<'RESEND' | 'CHECK' | null>(null);
  const [importingEmpty, setImportingEmpty] = useState(false);
  const [subscription, setSubscription] = useState<SubscriptionInfo | null>(() =>
    getGuestTrialSubscription()
  );
  const [isAdmin, setIsAdmin] = useState(false);
  const [adminPromoCodes, setAdminPromoCodes] = useState<PromoCodeInfo[]>([]);
  const [adminUsers, setAdminUsers] = useState<AdminManagedUser[]>([]);
  const [adminUsersLoading, setAdminUsersLoading] = useState(false);
  const [billingConfig, setBillingConfig] = useState<BillingConfig | null>(null);
  const [myOrders, setMyOrders] = useState<PaymentOrderInfo[]>([]);
  const [adminOrders, setAdminOrders] = useState<PaymentOrderInfo[]>([]);
  const [adminOrdersLoading, setAdminOrdersLoading] = useState(false);
  const [checkingLock, setCheckingLock] = useState(false);
  const [pendingDeepLinkCode, setPendingDeepLinkCode] = useState<string | null>(() => {
    try {
      const code = extractPromoCodeFromQr(window.location.href);
      return code;
    } catch {
      return null;
    }
  });
  const [deferRedeemModal, setDeferRedeemModal] = useState(false);

  const pendingPrefsRef = useRef<{ userName: string; monthlyLimit: number } | null>(null);
  const loadedUidRef = useRef<string | null>(null);

  const [tourStep, setTourStep] = useState<number | null>(null);

  // Bottom sheets
  const [detailDateKey, setDetailDateKey] = useState<string | null>(null);
  const [addSheetState, setAddSheetState] = useState<{ dateKey: string; photoMode?: boolean } | null>(
    null
  );
  const [showVoiceSheet, setShowVoiceSheet] = useState(false);
  const [showGallerySheet, setShowGallerySheet] = useState(false);

  const isCloudVerified = Boolean(fbUser && emailVerifiedFlag);
  const isSignedIn = Boolean(fbUser || isGuest);

  const showToast = useCallback((msg: string) => {
    setBannerMessage(msg);
    setTimeout(() => {
      setBannerMessage((prev) => (prev === msg ? null : prev));
    }, 3200);
  }, []);

  const maybeStartTour = useCallback(() => {
    const hasSeenTour = (() => {
      try {
        return localStorage.getItem(TOUR_DONE_KEY) === 'true';
      } catch {
        return false;
      }
    })();
    if (!hasSeenTour) {
      setTourStep(0);
    }
  }, []);

  const hydrateFromFirestore = useCallback(
    async (user: FirebaseUser) => {
      setCloudLoading(true);
      try {
        const preferred: Partial<BudgetSettings> = pendingPrefsRef.current
          ? {
              userName: pendingPrefsRef.current.userName,
              monthlyLimit: pendingPrefsRef.current.monthlyLimit,
            }
          : {
              userName: user.displayName || user.email?.split('@')[0] || DEFAULT_SETTINGS.userName,
            };

        const [profile, transactions, bills, sub, adminFlag, billCfg, userOrders] = await Promise.all([
          ensureUserProfile(user, preferred),
          fetchUserTransactions(user.uid),
          fetchUserBills(user.uid),
          ensureSubscription(user),
          checkIsAdmin(user),
          fetchBillingConfig(),
          listMyPaymentOrders(user.uid).catch(() => [] as PaymentOrderInfo[]),
        ]);
        pendingPrefsRef.current = null;

        setStore({
          settings: profile,
          transactions,
          bills,
          lastSyncedAt: Date.now(),
        });
        setSubscription(sub);
        setIsAdmin(adminFlag);
        setBillingConfig(billCfg);
        setMyOrders(userOrders);
        if (adminFlag) {
          setAdminUsersLoading(true);
          setAdminOrdersLoading(true);
          try {
            const [codes, users, allOrders] = await Promise.all([
              listAdminPromoCodes(user.uid),
              listAdminManagedUsers(),
              listAllPaymentOrders(),
            ]);
            setAdminPromoCodes(codes);
            setAdminUsers(users);
            setAdminOrders(allOrders);
          } finally {
            setAdminUsersLoading(false);
            setAdminOrdersLoading(false);
          }
        } else {
          setAdminPromoCodes([]);
          setAdminUsers([]);
          setAdminOrders([]);
        }
      } catch {
        showToast(tr('Không thể đồng bộ dữ liệu Firestore. Vui lòng thử lại.', 'Could not sync Firestore data. Please try again.'));
      } finally {
        setCloudLoading(false);
      }
    },
    [showToast, tr]
  );

  // Listen to Firebase Auth state changes
  useEffect(() => {
    const unsub = onAuthStateChanged(auth, (user) => {
      setFbUser(user);
      setEmailVerifiedFlag(Boolean(user?.emailVerified));
      setAuthReady(true);

      if (user) {
        setIsGuest(false);
        try {
          localStorage.removeItem(GUEST_KEY);
        } catch {
          // ignore
        }

        if (user.emailVerified && loadedUidRef.current !== user.uid) {
          loadedUidRef.current = user.uid;
          void hydrateFromFirestore(user);
        } else if (!user.emailVerified) {
          loadedUidRef.current = null;
          setStore((prev) => ({
            ...prev,
            settings: {
              ...prev.settings,
              userName:
                pendingPrefsRef.current?.userName ||
                user.displayName ||
                user.email?.split('@')[0] ||
                prev.settings.userName,
              monthlyLimit:
                pendingPrefsRef.current?.monthlyLimit ?? prev.settings.monthlyLimit,
            },
          }));
        }
      } else {
        loadedUidRef.current = null;
        setIsAdmin(false);
        setAdminPromoCodes([]);
        setAdminUsers([]);
        setMyOrders([]);
        setAdminOrders([]);
        setBillingConfig(null);
        setSubscription(getGuestTrialSubscription());
      }
    });
    return unsub;
  }, [hydrateFromFirestore]);

  // Persist local cache / offline guest data
  useEffect(() => {
    if (!authReady) return;
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
    } catch {
      // Ignore storage quota issues with large uploaded photos
    }
  }, [store, authReady]);

  const handleCompleteAuth = (session: TallySessionInfo) => {
    if (session.isGuest) {
      setIsGuest(true);
      setStore(loadStore());
      try {
        localStorage.setItem(GUEST_KEY, 'true');
      } catch {
        // ignore
      }
    } else {
      setIsGuest(false);
      if (session.monthlyLimit || session.name) {
        setStore((prev) => ({
          ...prev,
          settings: {
            ...prev.settings,
            userName: session.name || prev.settings.userName,
            monthlyLimit: session.monthlyLimit ?? prev.settings.monthlyLimit,
          },
        }));
      }
    }
    setTab('CALENDAR');
    maybeStartTour();
  };

  const handleResendVerification = async () => {
    if (!fbUser) return;
    setVerifyBusy('RESEND');
    try {
      await sendEmailVerification(fbUser);
      showToast(tr('Đã gửi lại email xác nhận. Vui lòng kiểm tra hộp thư.', 'Verification email resent. Please check your inbox.'));
    } catch {
      showToast(tr('Chưa thể gửi lại email xác nhận. Hãy đợi ít phút rồi thử lại.', 'Could not resend verification email. Please try again shortly.'));
    } finally {
      setVerifyBusy(null);
    }
  };

  const handleCheckVerified = async () => {
    if (!fbUser) return;
    setVerifyBusy('CHECK');
    try {
      await fbUser.reload();
      await fbUser.getIdToken(true);
      const nowVerified = Boolean(auth.currentUser?.emailVerified);
      setEmailVerifiedFlag(nowVerified);
      if (nowVerified && auth.currentUser) {
        loadedUidRef.current = auth.currentUser.uid;
        await hydrateFromFirestore(auth.currentUser);
        showToast(tr('Email đã xác nhận! Đồng bộ Firestore đã bật.', 'Email verified! Cloud Firestore sync enabled.'));
      } else {
        showToast(tr('Email chưa được xác nhận. Hãy bấm vào liên kết trong hộp thư.', 'Email not verified yet. Please click the link in your inbox.'));
      }
    } catch {
      showToast(tr('Không thể kiểm tra trạng thái xác minh lúc này.', 'Could not check verification status right now.'));
    } finally {
      setVerifyBusy(null);
    }
  };

  const handleCloseTour = () => {
    setTourStep(null);
    setTab('CALENDAR');
    try {
      localStorage.setItem(TOUR_DONE_KEY, 'true');
    } catch {
      // ignore
    }
  };

  const handleTourStepChange = (nextIndex: number) => {
    const clamped = Math.max(0, Math.min(TOUR_STEPS.length - 1, nextIndex));
    setTourStep(clamped);
    setTab(TOUR_STEPS[clamped].tab);
  };

  const handleSignOut = async () => {
    setTourStep(null);
    loadedUidRef.current = null;
    pendingPrefsRef.current = null;
    setIsGuest(false);
    try {
      localStorage.removeItem(GUEST_KEY);
    } catch {
      // ignore
    }
    if (auth.currentUser) {
      try {
        await signOut(auth);
      } catch {
        showToast('Không thể đăng xuất lúc này.');
      }
    }
    setStore(INITIAL_STORE);
  };

  const activeMonth = monthKey(year, monthIndex);
  const monthTransactions = useMemo(
    () => store.transactions.filter((t) => t.date.startsWith(activeMonth)),
    [store.transactions, activeMonth]
  );

  const selectedDateKey = toDateKey(
    year,
    monthIndex,
    Math.min(selectedDay, new Date(year, monthIndex + 1, 0).getDate())
  );

  const shiftMonth = (delta: number) => {
    const next = new Date(year, monthIndex + delta, 1);
    setYear(next.getFullYear());
    setMonthIndex(next.getMonth());
    setSelectedDay(1);
  };

  const handleCycleBalance = () => {
    setBalanceMode((prev) =>
      prev === 'AVAILABLE'
        ? 'REMAINING_BUDGET'
        : prev === 'REMAINING_BUDGET'
        ? 'NET_SAVING'
        : 'AVAILABLE'
    );
  };

  const handleAddTransaction = (tx: Omit<Transaction, 'id' | 'createdAt'>) => {
    const newTx: Transaction = {
      ...tx,
      id: `tx-${Date.now()}`,
      createdAt: Date.now(),
    };
    setStore((prev) => ({
      ...prev,
      transactions: [newTx, ...prev.transactions],
    }));
    const [y, m, d] = tx.date.split('-').map(Number);
    setYear(y);
    setMonthIndex(m - 1);
    setSelectedDay(d);

    if (isCloudVerified && fbUser) {
      saveTransactionRemote(fbUser.uid, newTx)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Đã lưu cục bộ nhưng chưa đồng bộ được lên Firestore.'));
    }
  };

  const handleDeleteTransaction = (id: string) => {
    setStore((prev) => ({
      ...prev,
      transactions: prev.transactions.filter((t) => t.id !== id),
    }));

    if (isCloudVerified && fbUser) {
      removeTransactionRemote(fbUser.uid, id)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Không thể xóa giao dịch trên Firestore.'));
    }
  };

  const handleAddBill = (bill: Omit<Bill, 'id' | 'isPaid'>) => {
    const newBill: Bill = {
      ...bill,
      id: `bill-${Date.now()}`,
      isPaid: false,
    };
    setStore((prev) => ({ ...prev, bills: [newBill, ...prev.bills] }));

    if (isCloudVerified && fbUser) {
      saveBillRemote(fbUser.uid, newBill)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Đã lưu hóa đơn cục bộ nhưng chưa đồng bộ Firestore.'));
    }
  };

  const handleToggleBillPaid = (billId: string) => {
    const target = store.bills.find((b) => b.id === billId);
    if (!target) return;
    const nextPaid = !target.isPaid;

    let createdTx: Transaction | null = null;
    if (nextPaid) {
      const exists = store.transactions.some(
        (t) => t.isBillPayment && t.title === target.title && t.date === target.dueDate
      );
      if (!exists) {
        createdTx = {
          id: `tx-bill-${Date.now()}`,
          title: target.title,
          amount: target.amount,
          type: 'EXPENSE',
          category: target.category,
          date: target.dueDate,
          note: 'Thanh toán hóa đơn',
          isBillPayment: true,
          createdAt: Date.now(),
        };
      }
    }

    setStore((prev) => ({
      ...prev,
      bills: prev.bills.map((b) => (b.id === billId ? { ...b, isPaid: nextPaid } : b)),
      transactions: createdTx ? [createdTx, ...prev.transactions] : prev.transactions,
    }));

    if (isCloudVerified && fbUser) {
      const tasks: Promise<unknown>[] = [toggleBillPaidRemote(fbUser.uid, billId, nextPaid)];
      if (createdTx) tasks.push(saveTransactionRemote(fbUser.uid, createdTx));
      Promise.all(tasks)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Chưa đồng bộ được trạng thái hóa đơn lên Firestore.'));
    }
  };

  const handleDeleteBill = (billId: string) => {
    setStore((prev) => ({
      ...prev,
      bills: prev.bills.filter((b) => b.id !== billId),
    }));

    if (isCloudVerified && fbUser) {
      removeBillRemote(fbUser.uid, billId)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Không thể xóa hóa đơn trên Firestore.'));
    }
  };

  const handleUpdateSettings = (patch: Partial<BudgetSettings>) => {
    setStore((prev) => ({
      ...prev,
      settings: { ...prev.settings, ...patch },
    }));

    if (isCloudVerified && fbUser) {
      updateUserProfileRemote(fbUser.uid, patch)
        .then(() => setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() })))
        .catch(() => showToast('Chưa lưu được cài đặt lên Firestore.'));
    }
  };

  const handleSyncNow = async () => {
    if (isCloudVerified && fbUser) {
      await hydrateFromFirestore(fbUser);
      showToast('Đã đồng bộ dữ liệu mới nhất từ Firestore.');
    } else {
      setStore((prev) => ({ ...prev, lastSyncedAt: Date.now() }));
      showToast(
        fbUser
          ? 'Hãy xác nhận email để bật đồng bộ Cloud Firestore.'
          : 'Đang dùng chế độ Offline cục bộ.'
      );
    }
  };

  const handleResetSeed = async () => {
    if (isCloudVerified && fbUser) {
      setImportingEmpty(true);
      try {
        const imported = await importSampleDataToFirestore(fbUser.uid);
        setStore((prev) => {
          const existingTxIds = new Set(prev.transactions.map((t) => t.id));
          const existingBillIds = new Set(prev.bills.map((b) => b.id));
          return {
            ...prev,
            transactions: [
              ...imported.transactions.filter((t) => !existingTxIds.has(t.id)),
              ...prev.transactions,
            ],
            bills: [...imported.bills.filter((b) => !existingBillIds.has(b.id)), ...prev.bills],
            lastSyncedAt: Date.now(),
          };
        });
        setYear(2026);
        setMonthIndex(11);
        setSelectedDay(29);
        setTab('CALENDAR');
        showToast('Đã nhập dữ liệu mẫu tháng 12/2026 lên Firestore.');
      } catch {
        showToast('Không thể nhập dữ liệu mẫu lên Firestore.');
      } finally {
        setImportingEmpty(false);
      }
      return;
    }

    setStore(INITIAL_STORE);
    setYear(2026);
    setMonthIndex(11);
    setSelectedDay(29);
    setTab('CALENDAR');
  };

  useEffect(() => {
    if (tab === 'ADMIN' && !isAdmin) {
      setTab('CALENDAR');
    }
  }, [tab, isAdmin]);

  const dismissDeepLinkCode = useCallback(() => {
    setPendingDeepLinkCode(null);
    setDeferRedeemModal(false);
    try {
      const url = new URL(window.location.href);
      url.searchParams.delete('promo');
      url.searchParams.delete('code');
      url.searchParams.delete('redeem');
      window.history.replaceState({}, '', url.pathname + url.search + url.hash);
    } catch {
      // ignore
    }
  }, []);

  useEffect(() => {
    if (fbUser && deferRedeemModal) {
      setDeferRedeemModal(false);
    }
  }, [fbUser, deferRedeemModal]);

  const navItems: Array<{
    id: MoniiTab;
    label: string;
    icon: React.ComponentType<{ className?: string }>;
  }> = [
    { id: 'CALENDAR', label: tr('Lịch', 'Calendar'), icon: Calendar },
    { id: 'BILLS', label: tr('Hóa đơn', 'Bills'), icon: FileText },
    { id: 'STATS', label: tr('Thống kê', 'Stats'), icon: PieChart },
    ...(isAdmin ? [{ id: 'ADMIN' as MoniiTab, label: tr('Quản lý', 'Admin'), icon: ShieldCheck }] : []),
    { id: 'PROFILE', label: tr('Cá nhân', 'Profile'), icon: User },
  ];

  const isDark = store.settings.darkMode;
  const authProvider: 'google' | 'password' | 'guest' = fbUser
    ? getProviderType(fbUser)
    : 'guest';
  const showEmptyCloudPrompt =
    isCloudVerified &&
    !cloudLoading &&
    tab === 'CALENDAR' &&
    store.transactions.length === 0 &&
    store.bills.length === 0;

  return (
    <div className={isDark ? 'dark' : ''}>
      <div className="relative w-full h-[760px] max-h-[calc(100vh-110px)] min-h-[600px] lg:h-[790px] lg:max-h-[820px] rounded-[36px] bg-[#F7FAF7] dark:bg-[#111815] text-[#1D2F26] dark:text-[#E7F2EB] overflow-hidden shadow-[0_28px_70px_-24px_rgba(24,42,33,0.35)] border-[6px] border-[#1F2D26] dark:border-[#2C3E35] flex flex-col">
        {/* Subtle Phone Status Bar */}
        <div className="px-6 pt-2.5 pb-1 flex items-center justify-between text-[11px] font-bold text-[#1C2822] dark:text-[#D5E4DB] shrink-0 select-none">
          <span className="tabular-nums">15:29</span>
          <div className="w-20 h-4 rounded-full bg-[#1C2722]/90 dark:bg-black/70" aria-hidden="true" />
          <div className="flex items-center gap-1.5 text-[10px]">
            <span>4G</span>
            <span className="px-1.5 py-[1px] rounded bg-[#F5D94E] text-[#1D2822] font-extrabold tabular-nums">
              43
            </span>
          </div>
        </div>

        {/* Auth Loading Splash */}
        {!authReady ? (
          <div className="flex-1 flex flex-col items-center justify-center gap-3 bg-[#F7FAF7] dark:bg-[#111815]">
            <TallyIcon className="w-12 h-12" />
            <Loader2 className="w-5 h-5 animate-spin text-[#2E4C3B] dark:text-[#8ED19C]" />
          </div>
        ) : !isSignedIn ? (
          <OnboardingFlow
            onCompleteAuth={handleCompleteAuth}
            onPendingProfilePrefs={(prefs) => {
              pendingPrefsRef.current = prefs;
            }}
          />
        ) : fbUser && !isAdmin && isSubscriptionCurrentlyLocked(subscription) ? (
          <div className="flex-1 flex flex-col items-center justify-center p-6 text-center bg-[#F7FAF7] dark:bg-[#111815]">
            <div className="w-full max-w-[320px] rounded-[28px] bg-white dark:bg-[#1A2420] border border-[#F0C8C8] dark:border-[#5C3135] p-6 space-y-4 shadow-sm">
              <div className="w-14 h-14 mx-auto rounded-2xl bg-[#FEE2E2] dark:bg-[#3B2124] text-[#991B1B] dark:text-[#FCA5A5] flex items-center justify-center">
                <Lock className="w-7 h-7" />
              </div>
              <div className="space-y-1.5">
                <h2 className="text-[17px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB]">
                  {subscription?.isPermanentLock
                    ? tr('Tài khoản đã bị khóa vĩnh viễn', 'Account permanently locked')
                    : tr('Tài khoản đã bị tạm khóa', 'Account temporarily locked')}
                </h2>
                <p className="text-[12px] text-[#5A6D63] dark:text-[#9CB2A5] leading-relaxed">
                  {subscription?.lockReason
                    ? subscription.lockReason
                    : tr(
                        'Tài khoản của bạn hiện đang tạm ngưng bởi quản lý. Vui lòng liên hệ để được mở lại.',
                        'Your account is currently suspended by the administrator. Please contact support.'
                      )}
                </p>
                {!subscription?.isPermanentLock && subscription?.lockedUntilMs && subscription.lockedUntilMs > Date.now() && (
                  <p className="text-[11px] font-bold text-[#991B1B] dark:text-[#FCA5A5] tabular-nums">
                    {tr('Tự mở lại lúc:', 'Unlocks at:')}{' '}
                    {new Date(subscription.lockedUntilMs).toLocaleString(lang === 'en' ? 'en-US' : 'vi-VN', {
                      day: '2-digit',
                      month: '2-digit',
                      year: 'numeric',
                      hour: '2-digit',
                      minute: '2-digit',
                    })}
                  </p>
                )}
              </div>
              <div className="space-y-2 pt-1">
                <button
                  type="button"
                  disabled={checkingLock}
                  onClick={async () => {
                    if (!fbUser) return;
                    setCheckingLock(true);
                    try {
                      const fresh = await ensureSubscription(fbUser);
                      setSubscription(fresh);
                      if (!isSubscriptionCurrentlyLocked(fresh)) {
                        await hydrateFromFirestore(fbUser);
                      }
                    } finally {
                      setCheckingLock(false);
                    }
                  }}
                  className="w-full py-2.5 rounded-xl bg-[#2E4C3B] text-white text-[12.5px] font-bold flex items-center justify-center gap-2 cursor-pointer disabled:opacity-60"
                >
                  <RefreshCw className={`w-4 h-4 ${checkingLock ? 'animate-spin' : ''}`} />
                  <span>{checkingLock ? tr('Đang kiểm tra...', 'Checking...') : tr('Kiểm tra lại trạng thái', 'Recheck status')}</span>
                </button>
                <button
                  type="button"
                  onClick={() => void handleSignOut()}
                  className="w-full py-2.5 rounded-xl border border-[#DCE5DC] dark:border-[#2E3F36] text-[#4C5F55] dark:text-[#B4C8BC] text-[12.5px] font-semibold flex items-center justify-center gap-2 cursor-pointer"
                >
                  <LogOut className="w-4 h-4" />
                  <span>{tr('Đăng xuất', 'Sign out')}</span>
                </button>
              </div>
            </div>
          </div>
        ) : (
          <>
            {/* App Top Header */}
            <header className="px-4 py-2.5 flex items-center justify-between gap-2 shrink-0">
              <MoniiLogo />

              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => handleUpdateSettings({ darkMode: !isDark })}
                  aria-label="Chuyển giao diện sáng tối"
                  className="w-9 h-9 rounded-full bg-white dark:bg-[#1D2823] border border-[#E6EFE6] dark:border-[#2D3E36] shadow-xs flex items-center justify-center text-[#2B4337] dark:text-[#E2EFE6] hover:bg-[#EFF5EF] dark:hover:bg-[#25332C] transition cursor-pointer shrink-0"
                >
                  {isDark ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
                </button>

                <div className="inline-flex items-center gap-1 px-1.5 py-1 rounded-full bg-white dark:bg-[#1D2823] border border-[#E6EFE6] dark:border-[#2D3E36] shadow-xs">
                  <button
                    type="button"
                    onClick={() => shiftMonth(-1)}
                    aria-label={tr('Tháng trước', 'Previous month')}
                    className="w-6.5 h-6.5 rounded-full bg-[#DFEBDD] dark:bg-[#2B4235] text-[#2B4A38] dark:text-[#B9E2C4] flex items-center justify-center hover:brightness-95 transition cursor-pointer"
                  >
                    <ChevronLeft className="w-3.5 h-3.5" />
                  </button>
                  <span className="px-1.5 text-[12px] font-bold text-[#243B2E] dark:text-[#E5F2EA] tabular-nums whitespace-nowrap">
                    {formatMonth(year, monthIndex)}
                  </span>
                  <button
                    type="button"
                    onClick={() => shiftMonth(1)}
                    aria-label={tr('Tháng sau', 'Next month')}
                    className="w-6.5 h-6.5 rounded-full bg-[#DFEBDD] dark:bg-[#2B4235] text-[#2B4A38] dark:text-[#B9E2C4] flex items-center justify-center hover:brightness-95 transition cursor-pointer"
                  >
                    <ChevronRight className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            </header>

            {/* Unverified Email Banner */}
            {fbUser && !emailVerifiedFlag && (
              <div className="mx-4 mb-2 rounded-2xl bg-[#FFF6DF] dark:bg-[#332A17] border border-[#F2D58C] dark:border-[#5D4B22] px-3 py-2 flex items-center justify-between gap-2 text-[11px] text-[#6E4F0E] dark:text-[#F6DC92] shrink-0">
                <div className="flex items-center gap-1.5 min-w-0">
                  <MailCheck className="w-4 h-4 shrink-0" />
                  <span className="font-semibold truncate">{tr('Xác nhận email để đồng bộ đám mây', 'Verify email for cloud sync')}</span>
                </div>
                <div className="flex items-center gap-1.5 shrink-0">
                  <button
                    type="button"
                    disabled={verifyBusy !== null}
                    onClick={() => void handleResendVerification()}
                    className="px-2 py-1 rounded-lg bg-white/80 dark:bg-black/25 font-bold hover:brightness-95 cursor-pointer disabled:opacity-60"
                  >
                    {verifyBusy === 'RESEND' ? '...' : tr('Gửi lại', 'Resend')}
                  </button>
                  <button
                    type="button"
                    disabled={verifyBusy !== null}
                    onClick={() => void handleCheckVerified()}
                    className="px-2 py-1 rounded-lg bg-[#2E4C3B] text-white font-bold hover:brightness-110 cursor-pointer disabled:opacity-60"
                  >
                    {verifyBusy === 'CHECK' ? '...' : tr('Đã xác nhận', 'Verified')}
                  </button>
                </div>
              </div>
            )}

            {/* Transient Notice Toast */}
            {bannerMessage && (
              <div className="mx-4 mb-2 rounded-xl bg-[#233A2E] text-white px-3 py-2 text-[11.5px] font-semibold text-center shrink-0">
                {bannerMessage}
              </div>
            )}

            {/* Scrollable Screen Body */}
            <main className="flex-1 overflow-y-auto soft-scroll pt-1">
              {cloudLoading ? (
                <div className="flex flex-col items-center justify-center py-20 gap-2.5 text-[#587063] dark:text-[#9AB3A4]">
                  <Loader2 className="w-5 h-5 animate-spin" />
                  <span className="text-[12px] font-semibold">{tr('Đang tải dữ liệu từ Firestore...', 'Loading data from cloud...')}</span>
                </div>
              ) : (
                <>
                  {showEmptyCloudPrompt && (
                    <div className="mx-4 mb-2.5 rounded-2xl bg-[#EBF4EC] dark:bg-[#1D2D24] border border-[#CEE2D1] dark:border-[#2C4636] p-3 flex items-center justify-between gap-2">
                      <div className="min-w-0 flex items-center gap-2">
                        <Cloud className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C] shrink-0" />
                        <p className="text-[11px] font-semibold text-[#234231] dark:text-[#D5ECDD] leading-snug">
                          {tr(
                            'Tài khoản mới chưa có giao dịch. Nhập nhanh dữ liệu mẫu tháng 12/2026?',
                            'No transactions yet. Load sample data for Dec 2026?'
                          )}
                        </p>
                      </div>
                      <button
                        type="button"
                        disabled={importingEmpty}
                        onClick={() => void handleResetSeed()}
                        className="px-2.5 py-1.5 rounded-xl bg-[#2E4C3B] text-white text-[11px] font-bold shrink-0 cursor-pointer disabled:opacity-60"
                      >
                        {importingEmpty ? '...' : tr('Nhập mẫu', 'Load sample')}
                      </button>
                    </div>
                  )}

                  {tab === 'CALENDAR' && (
                    <CalendarView
                      year={year}
                      monthIndex={monthIndex}
                      selectedDay={selectedDay}
                      transactions={store.transactions}
                      bills={store.bills}
                      settings={store.settings}
                      balanceMode={balanceMode}
                      onCycleBalanceMode={handleCycleBalance}
                      onSelectDay={(day) => {
                        setSelectedDay(day);
                        setDetailDateKey(toDateKey(year, monthIndex, day));
                      }}
                      onOpenGallery={() => setShowGallerySheet(true)}
                      onToggleBillPaid={handleToggleBillPaid}
                      onOpenBillsTab={() => setTab('BILLS')}
                      hasVipAccess={isAdmin || evaluateEntitlement(subscription).hasAccess}
                      onOpenVip={() => setTab('PROFILE')}
                    />
                  )}

                  {tab === 'BILLS' && (
                    <BillsView
                      bills={store.bills}
                      settings={store.settings}
                      defaultDate={selectedDateKey}
                      onAddBill={handleAddBill}
                      onTogglePaid={handleToggleBillPaid}
                      onDeleteBill={handleDeleteBill}
                    />
                  )}

                  {tab === 'STATS' && (
                    <StatsView
                      year={year}
                      monthIndex={monthIndex}
                      transactions={store.transactions}
                      settings={store.settings}
                    />
                  )}

                  {tab === 'PROFILE' && (
                    <ProfileView
                      settings={store.settings}
                      userEmail={
                        fbUser ? fbUser.email || '' : 'Chế độ Offline (Dữ liệu mẫu)'
                      }
                      authProvider={authProvider}
                      emailVerified={emailVerifiedFlag}
                      transactions={store.transactions}
                      lastSyncedAt={store.lastSyncedAt}
                      subscription={subscription}
                      isAdmin={isAdmin}
                      currentAdminUid={fbUser?.uid || ''}
                      billingConfig={billingConfig}
                      myOrders={myOrders}
                      adminOrders={adminOrders}
                      adminOrdersLoading={adminOrdersLoading}
                      adminPromoCodes={adminPromoCodes}
                      adminUsers={adminUsers}
                      adminUsersLoading={adminUsersLoading}
                      onCreateOrder={async (planTier) => {
                        if (!fbUser || !billingConfig) {
                          throw new Error('Cần đăng nhập và thiết lập ngân hàng nhận trước khi tạo đơn.');
                        }
                        const created = await createPaymentOrder(
                          fbUser,
                          store.settings.userName,
                          planTier,
                          billingConfig
                        );
                        setMyOrders((prev) => [created, ...prev]);
                        if (isAdmin) {
                          setAdminOrders((prev) => [created, ...prev]);
                        }
                        showToast(`Đã tạo đơn ${created.transferCode}. Vui lòng quét VietQR.`);
                        return created;
                      }}
                      onCheckOrderStatus={async () => {
                        if (!fbUser) return;
                        const [freshSub, orders] = await Promise.all([
                          ensureSubscription(fbUser),
                          listMyPaymentOrders(fbUser.uid).catch(() => myOrders),
                        ]);
                        setSubscription(freshSub);
                        setMyOrders(orders);
                        showToast('Đã cập nhật trạng thái thanh toán mới nhất.');
                      }}
                      onSaveBillingConfig={async (cfg) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấu hình ngân hàng.');
                        }
                        const saved = await saveBillingConfig(fbUser.uid, cfg);
                        setBillingConfig(saved);
                        showToast('Đã lưu thông tin ngân hàng nhận chuyển khoản.');
                      }}
                      onRefreshAdminOrders={async () => {
                        if (!fbUser || !isAdmin) return;
                        setAdminOrdersLoading(true);
                        try {
                          setAdminOrders(await listAllPaymentOrders());
                        } finally {
                          setAdminOrdersLoading(false);
                        }
                      }}
                      onApproveOrder={async (order) => {
                        if (!fbUser || !isAdmin) return;
                        const updatedSub = await adminApprovePaymentOrder(
                          fbUser.uid,
                          order,
                          'Duyệt thủ công bởi quản lý'
                        );
                        setAdminOrders((prev) =>
                          prev.map((o) =>
                            o.orderId === order.orderId
                              ? { ...o, status: 'PAID', approvedBy: fbUser.uid }
                              : o
                          )
                        );
                        setAdminUsers((prev) =>
                          prev.map((u) =>
                            u.uid === order.uid ? { ...u, subscription: updatedSub } : u
                          )
                        );
                        if (order.uid === fbUser.uid) {
                          setSubscription(updatedSub);
                          setMyOrders((prev) =>
                            prev.map((o) =>
                              o.orderId === order.orderId ? { ...o, status: 'PAID' } : o
                            )
                          );
                        }
                        showToast(`Đã duyệt đơn ${order.transferCode} & kích hoạt VIP.`);
                      }}
                      onRejectOrder={async (orderId, reason) => {
                        if (!fbUser || !isAdmin) return;
                        await adminRejectPaymentOrder(fbUser.uid, orderId, reason);
                        setAdminOrders((prev) =>
                          prev.map((o) =>
                            o.orderId === orderId ? { ...o, status: 'REJECTED' } : o
                          )
                        );
                        showToast('Đã từ chối đơn chuyển khoản.');
                      }}
                      onRefreshAdminUsers={async () => {
                        if (!fbUser || !isAdmin) return;
                        setAdminUsersLoading(true);
                        try {
                          setAdminUsers(await listAdminManagedUsers());
                        } catch (err) {
                          showToast(err instanceof Error ? err.message : 'Không tải được danh sách người dùng.');
                        } finally {
                          setAdminUsersLoading(false);
                        }
                      }}
                      onSetUserLock={async (targetUid, existingSub, isLocked, reason) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được khóa/mở khóa.');
                        }
                        if (targetUid === fbUser.uid && isLocked) {
                          throw new Error('Không thể tự khóa tài khoản quản lý của chính bạn.');
                        }
                        const updated = await adminSetUserLock(targetUid, existingSub, isLocked, reason);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        showToast(isLocked ? 'Đã khóa tài khoản.' : 'Đã mở khóa tài khoản.');
                      }}
                      onGrantUserVip={async (targetUid, existingSub, durationDays) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp VIP.');
                        }
                        const updated = await adminGrantUserVip(targetUid, existingSub, durationDays);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast(`Đã cấp +${durationDays} ngày VIP.`);
                      }}
                      onGrantUserLifetime={async (targetUid, existingSub) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp VIP Vĩnh viễn.');
                        }
                        const updated = await adminGrantUserLifetime(targetUid, existingSub);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast('Đã cấp VIP Vĩnh viễn.');
                      }}
                      onRevokeUserVip={async (targetUid, existingSub) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được thay đổi gói.');
                        }
                        const updated = await adminRevokeUserVip(targetUid, existingSub);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast('Đã hạ về gói Miễn phí.');
                      }}
                      onRedeemPromoCode={async (code) => {
                        if (!fbUser) {
                          throw new Error('Vui lòng đăng nhập tài khoản để nhập mã khuyến mại.');
                        }
                        const res = await redeemPromoCode(fbUser, code);
                        setSubscription(res.subscription);
                        if (isAdmin) {
                          const [codes, users] = await Promise.all([
                            listAdminPromoCodes(fbUser.uid),
                            listAdminManagedUsers(),
                          ]);
                          setAdminPromoCodes(codes);
                          setAdminUsers(users);
                        }
                        showToast(res.message);
                        return res.message;
                      }}
                      onCreatePromoCode={async (input) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp mã.');
                        }
                        await createAdminPromoCode(fbUser.uid, input);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                        showToast('Đã cấp mã khuyến mại VIP mới.');
                      }}
                      onTogglePromoActive={async (code, active) => {
                        if (!fbUser || !isAdmin) return;
                        await toggleAdminPromoActive(code, active);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                      }}
                      onDeletePromoCode={async (code) => {
                        if (!fbUser || !isAdmin) return;
                        await deleteAdminPromoCode(code);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                      }}
                      onUpdateSettings={handleUpdateSettings}
                      onSyncNow={handleSyncNow}
                      onResetSeed={handleResetSeed}
                      onReplayTour={() => handleTourStepChange(0)}
                      onSignOut={() => void handleSignOut()}
                    />
                  )}
                  {tab === 'ADMIN' && isAdmin && (
                    <AdminConsoleSection
                      currentAdminUid={fbUser?.uid || ''}
                      billingConfig={billingConfig}
                      adminOrders={adminOrders}
                      adminOrdersLoading={adminOrdersLoading}
                      adminPromoCodes={adminPromoCodes}
                      adminUsers={adminUsers}
                      adminUsersLoading={adminUsersLoading}
                      onSaveBillingConfig={async (cfg) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấu hình ngân hàng.');
                        }
                        const saved = await saveBillingConfig(fbUser.uid, cfg);
                        setBillingConfig(saved);
                        showToast('Đã lưu thông tin ngân hàng nhận chuyển khoản.');
                      }}
                      onRefreshAdminOrders={async () => {
                        if (!fbUser || !isAdmin) return;
                        setAdminOrdersLoading(true);
                        try {
                          setAdminOrders(await listAllPaymentOrders());
                        } finally {
                          setAdminOrdersLoading(false);
                        }
                      }}
                      onApproveOrder={async (order) => {
                        if (!fbUser || !isAdmin) return;
                        const updatedSub = await adminApprovePaymentOrder(
                          fbUser.uid,
                          order,
                          'Duyệt thủ công bởi quản lý'
                        );
                        setAdminOrders((prev) =>
                          prev.map((o) =>
                            o.orderId === order.orderId
                              ? { ...o, status: 'PAID', approvedBy: fbUser.uid }
                              : o
                          )
                        );
                        setAdminUsers((prev) =>
                          prev.map((u) =>
                            u.uid === order.uid ? { ...u, subscription: updatedSub } : u
                          )
                        );
                        if (order.uid === fbUser.uid) {
                          setSubscription(updatedSub);
                          setMyOrders((prev) =>
                            prev.map((o) =>
                              o.orderId === order.orderId ? { ...o, status: 'PAID' } : o
                            )
                          );
                        }
                        showToast(`Đã duyệt đơn ${order.transferCode} & kích hoạt VIP.`);
                      }}
                      onRejectOrder={async (orderId, reason) => {
                        if (!fbUser || !isAdmin) return;
                        await adminRejectPaymentOrder(fbUser.uid, orderId, reason);
                        setAdminOrders((prev) =>
                          prev.map((o) =>
                            o.orderId === orderId ? { ...o, status: 'REJECTED' } : o
                          )
                        );
                        showToast('Đã từ chối đơn chuyển khoản.');
                      }}
                      onRefreshAdminUsers={async () => {
                        if (!fbUser || !isAdmin) return;
                        setAdminUsersLoading(true);
                        try {
                          setAdminUsers(await listAdminManagedUsers());
                        } catch (err) {
                          showToast(err instanceof Error ? err.message : 'Không tải được danh sách người dùng.');
                        } finally {
                          setAdminUsersLoading(false);
                        }
                      }}
                      onSetUserLock={async (targetUid, existingSub, isLocked, reason) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được khóa/mở khóa.');
                        }
                        if (targetUid === fbUser.uid && isLocked) {
                          throw new Error('Không thể tự khóa tài khoản quản lý của chính bạn.');
                        }
                        const updated = await adminSetUserLock(targetUid, existingSub, isLocked, reason);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        showToast(isLocked ? 'Đã khóa tài khoản.' : 'Đã mở khóa tài khoản.');
                      }}
                      onGrantUserVip={async (targetUid, existingSub, durationDays) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp VIP.');
                        }
                        const updated = await adminGrantUserVip(targetUid, existingSub, durationDays);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast(`Đã cấp +${durationDays} ngày VIP.`);
                      }}
                      onGrantUserLifetime={async (targetUid, existingSub) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp VIP Vĩnh viễn.');
                        }
                        const updated = await adminGrantUserLifetime(targetUid, existingSub);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast('Đã cấp VIP Vĩnh viễn.');
                      }}
                      onRevokeUserVip={async (targetUid, existingSub) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được thay đổi gói.');
                        }
                        const updated = await adminRevokeUserVip(targetUid, existingSub);
                        setAdminUsers((prev) =>
                          prev.map((u) => (u.uid === targetUid ? { ...u, subscription: updated } : u))
                        );
                        if (targetUid === fbUser.uid) setSubscription(updated);
                        showToast('Đã hạ về gói Miễn phí.');
                      }}
                      onCreatePromoCode={async (input) => {
                        if (!fbUser || !isAdmin) {
                          throw new Error('Chỉ tài khoản quản lý mới được cấp mã.');
                        }
                        await createAdminPromoCode(fbUser.uid, input);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                        showToast('Đã cấp mã khuyến mại VIP mới.');
                      }}
                      onTogglePromoActive={async (code, active) => {
                        if (!fbUser || !isAdmin) return;
                        await toggleAdminPromoActive(code, active);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                      }}
                      onDeletePromoCode={async (code) => {
                        if (!fbUser || !isAdmin) return;
                        await deleteAdminPromoCode(code);
                        setAdminPromoCodes(await listAdminPromoCodes(fbUser.uid));
                      }}
                    />
                  )}
                </>
              )}
            </main>

            {/* Floating Dual Quick-Add Buttons (Camera & Mic) */}
            {tab !== 'PROFILE' && tab !== 'ADMIN' && (
            <div className="absolute right-3.5 bottom-[84px] z-30 flex flex-col gap-2.5">
              <button
                type="button"
                onClick={() => setAddSheetState({ dateKey: selectedDateKey, photoMode: true })}
                title={tr('Chụp ảnh hóa đơn / bữa ăn', 'Snap receipt / meal photo')}
                aria-label={tr('Ghi nhanh kèm ảnh', 'Quick add with photo')}
                className="w-12 h-12 rounded-full bg-[#365443] hover:bg-[#294234] text-white shadow-[0_10px_22px_-6px_rgba(32,56,43,0.65)] ring-4 ring-[#F7FAF7]/80 dark:ring-[#111815]/80 flex items-center justify-center transition active:scale-95 cursor-pointer"
              >
                <Camera className="w-5 h-5" />
              </button>

              <button
                type="button"
                onClick={() => setShowVoiceSheet(true)}
                title={tr('Ghi nhanh bằng giọng nói', 'Quick voice entry')}
                aria-label={tr('Ghi nhanh bằng giọng nói', 'Quick voice entry')}
                className="w-12 h-12 rounded-full bg-[#365443] hover:bg-[#294234] text-white shadow-[0_10px_22px_-6px_rgba(32,56,43,0.65)] ring-4 ring-[#F7FAF7]/80 dark:ring-[#111815]/80 flex items-center justify-center transition active:scale-95 cursor-pointer"
              >
                <Mic className="w-5 h-5" />
              </button>
            </div>
            )}

            {/* Floating Pill Bottom Navigation Bar */}
            <nav
              aria-label={tr('Điều hướng chính', 'Main navigation')}
              className={`absolute bottom-3 left-3 right-3 z-30 h-[62px] rounded-full bg-white/92 dark:bg-[#19231F]/92 backdrop-blur-md border border-[#E6EFE6] dark:border-[#2B3B33] shadow-[0_14px_30px_-10px_rgba(24,42,33,0.22)] px-1.5 grid ${
                isAdmin ? 'grid-cols-5' : 'grid-cols-4'
              } items-center`}
            >
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = tab === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => setTab(item.id)}
                    className={`h-[46px] rounded-full flex flex-col items-center justify-center gap-0.5 transition cursor-pointer ${
                      active
                        ? 'bg-[#D3E2D2] dark:bg-[#2B4736] text-[#1E3B2B] dark:text-[#D5F0DD]'
                        : 'text-[#66766E] dark:text-[#8CA296] hover:text-[#2B4A38] dark:hover:text-[#D0E7D7]'
                    }`}
                  >
                    <Icon className="w-[18px] h-[18px]" />
                    <span className={`${isAdmin ? 'text-[9.5px]' : 'text-[10.5px]'} font-bold leading-none whitespace-nowrap`}>
                      {item.label}
                    </span>
                  </button>
                );
              })}
            </nav>

            {/* Modals / Bottom Sheets */}
            {detailDateKey && (
              <DayDetailSheet
                dateKey={detailDateKey}
                transactions={store.transactions}
                settings={store.settings}
                onClose={() => setDetailDateKey(null)}
                onDeleteTx={handleDeleteTransaction}
                onAddForDay={(dk) => {
                  setDetailDateKey(null);
                  setAddSheetState({ dateKey: dk });
                }}
              />
            )}

            {addSheetState && (
              <AddTransactionSheet
                defaultDate={addSheetState.dateKey}
                openPhotoPickerInitially={addSheetState.photoMode}
                onClose={() => setAddSheetState(null)}
                onSave={handleAddTransaction}
              />
            )}

            {showVoiceSheet && (
              <VoiceEntrySheet
                defaultDate={selectedDateKey}
                settings={store.settings}
                onClose={() => setShowVoiceSheet(false)}
                onSave={handleAddTransaction}
              />
            )}

            {showGallerySheet && (
              <PhotoGallerySheet
                monthLabel={formatMonth(year, monthIndex)}
                transactions={monthTransactions}
                settings={store.settings}
                onClose={() => setShowGallerySheet(false)}
                onSelectDate={(dk) => {
                  setShowGallerySheet(false);
                  setSelectedDay(Number(dk.split('-')[2]));
                  setDetailDateKey(dk);
                }}
              />
            )}

            {tourStep !== null && (
              <GuidedTourOverlay
                stepIndex={tourStep}
                onPrev={() => handleTourStepChange(tourStep - 1)}
                onNext={() => handleTourStepChange(tourStep + 1)}
                onClose={handleCloseTour}
              />
            )}

          </>
        )}

        {pendingDeepLinkCode && !deferRedeemModal && (
          <PromoRedeemModal
            code={pendingDeepLinkCode}
            isSignedIn={Boolean(fbUser)}
            isCloudVerified={isCloudVerified}
            isDeepLink
            onDownloadApp={
              onOpenDownloadApk
                ? () => {
                    dismissDeepLinkCode();
                    onOpenDownloadApk();
                  }
                : undefined
            }
            onSignInRequest={!fbUser ? () => setDeferRedeemModal(true) : undefined}
            onRedeem={async (c) => {
              if (!fbUser) {
                throw new Error(
                  tr('Vui lòng đăng nhập để quy đổi mã.', 'Please sign in to redeem this code.')
                );
              }
              const res = await redeemPromoCode(fbUser, c);
              setSubscription(res.subscription);
              if (isAdmin) {
                const [codes, users] = await Promise.all([
                  listAdminPromoCodes(fbUser.uid),
                  listAdminManagedUsers(),
                ]);
                setAdminPromoCodes(codes);
                setAdminUsers(users);
              }
              showToast(res.message);
              return res.message;
            }}
            onClose={dismissDeepLinkCode}
          />
        )}
      </div>
    </div>
  );
}
