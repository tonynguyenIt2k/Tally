import React, { useMemo, useState } from 'react';
import {
  Crown,
  Lock,
  RefreshCw,
  Search,
  Unlock,
  UserX,
  Users,
} from 'lucide-react';
import type { AdminManagedUser, SubscriptionInfo } from '../../types/monii';
import { evaluateEntitlement, isSubscriptionCurrentlyLocked } from '../../lib/subscriptionService';
import { useI18n } from '../../lib/i18n';

type UserFilter = 'ALL' | 'VIP' | 'TRIAL' | 'EXPIRED' | 'LOCKED';

interface AdminUsersPanelProps {
  currentAdminUid: string;
  users: AdminManagedUser[];
  loading: boolean;
  onRefresh: () => Promise<void>;
  onSetUserLock: (
    targetUid: string,
    existingSub: SubscriptionInfo | null,
    isLocked: boolean,
    reason?: string
  ) => Promise<void>;
  onGrantUserVip: (
    targetUid: string,
    existingSub: SubscriptionInfo | null,
    durationDays: number
  ) => Promise<void>;
  onGrantUserLifetime: (
    targetUid: string,
    existingSub: SubscriptionInfo | null
  ) => Promise<void>;
  onRevokeUserVip: (
    targetUid: string,
    existingSub: SubscriptionInfo | null
  ) => Promise<void>;
}

function formatDateVi(ms: number): string {
  if (!ms) return '—';
  return new Date(ms).toLocaleDateString('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  });
}

function sourceLabelVi(source: SubscriptionInfo['source']): string {
  if (source === 'PROMO') return 'Mã KM';
  if (source === 'ADMIN') return 'Quản lý cấp';
  if (source === 'BANK_TRANSFER') return 'Chuyển khoản';
  return 'Dùng thử';
}

export function AdminUsersPanel({
  currentAdminUid,
  users,
  loading,
  onRefresh,
  onSetUserLock,
  onGrantUserVip,
  onGrantUserLifetime,
  onRevokeUserVip,
}: AdminUsersPanelProps) {
  const { tr } = useI18n();
  const [search, setSearch] = useState('');
  const [filter, setFilter] = useState<UserFilter>('ALL');
  const [busyUid, setBusyUid] = useState<string | null>(null);
  const [lockingUid, setLockingUid] = useState<string | null>(null);
  const [lockReasonInput, setLockReasonInput] = useState('');
  const [feedback, setFeedback] = useState<{ ok: boolean; text: string } | null>(null);

  const stats = useMemo(() => {
    let vip = 0;
    let trial = 0;
    let locked = 0;
    const nowMs = Date.now();
    for (const u of users) {
      if (u.uid === currentAdminUid) {
        vip += 1;
        continue;
      }
      if (isSubscriptionCurrentlyLocked(u.subscription, nowMs)) {
        locked += 1;
        continue;
      }
      const ent = evaluateEntitlement(u.subscription, nowMs);
      if (ent.status === 'VIP') vip += 1;
      else if (ent.status === 'TRIAL') trial += 1;
    }
    return { total: users.length, vip, trial, locked };
  }, [users, currentAdminUid]);

  const filteredUsers = useMemo(() => {
    const q = search.trim().toLowerCase();
    const nowMs = Date.now();
    return users.filter((u) => {
      const isLocked = isSubscriptionCurrentlyLocked(u.subscription, nowMs);
      const ent = evaluateEntitlement(u.subscription, nowMs);
      if (filter === 'LOCKED' && !isLocked) return false;
      if (filter === 'VIP' && (isLocked || ent.status !== 'VIP')) return false;
      if (filter === 'TRIAL' && (isLocked || ent.status !== 'TRIAL')) return false;
      if (filter === 'EXPIRED' && (isLocked || ent.status !== 'EXPIRED')) return false;
      if (!q) return true;
      return (
        u.userName.toLowerCase().includes(q) ||
        u.email.toLowerCase().includes(q) ||
        u.uid.toLowerCase().includes(q)
      );
    });
  }, [users, search, filter]);

  const runAction = async (uid: string, okMsg: string, action: () => Promise<void>) => {
    setBusyUid(uid);
    setFeedback(null);
    try {
      await action();
      setFeedback({ ok: true, text: okMsg });
    } catch (err) {
      setFeedback({
        ok: false,
        text: err instanceof Error ? err.message : 'Thao tác không thành công.',
      });
    } finally {
      setBusyUid(null);
    }
  };

  return (
    <div className="space-y-3">
      {/* Header + Refresh */}
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-1.5 text-[12px] font-bold text-[#1F3128] dark:text-[#E7F2EB]">
          <Users className="w-4 h-4 text-[#2E5D40] dark:text-[#8ED19C]" />
          <span>{tr('Danh sách người dùng', 'Users')} ({users.length})</span>
        </div>
        <button
          type="button"
          onClick={() => void onRefresh()}
          disabled={loading}
          className="px-2.5 py-1 rounded-xl bg-[#EEF4EF] dark:bg-[#222F29] text-[10.5px] font-bold text-[#2E4C3B] dark:text-[#B9E2C4] flex items-center gap-1 cursor-pointer disabled:opacity-60"
        >
          <RefreshCw className={`w-3 h-3 ${loading ? 'animate-spin' : ''}`} />
          <span>{tr('Tải lại', 'Refresh')}</span>
        </button>
      </div>

      {/* Summary Metrics */}
      <div className="grid grid-cols-4 gap-1.5">
        {[
          { label: tr('Tổng', 'Total'), value: stats.total, tone: 'bg-[#F5F8F5] dark:bg-[#222F29] text-[#1F3128] dark:text-[#E7F2EB]' },
          { label: 'VIP', value: stats.vip, tone: 'bg-[#FBF2DA] dark:bg-[#3A301A] text-[#8E6212] dark:text-[#F6D16C]' },
          { label: tr('Dùng thử', 'Trial'), value: stats.trial, tone: 'bg-[#E7F1E8] dark:bg-[#243B2E] text-[#28543A] dark:text-[#A8DFBA]' },
          { label: tr('Đã khóa', 'Locked'), value: stats.locked, tone: 'bg-[#FEE2E2] dark:bg-[#3B2124] text-[#991B1B] dark:text-[#FCA5A5]' },
        ].map((item) => (
          <div key={item.label} className={`rounded-xl px-2 py-2 text-center ${item.tone}`}>
            <p className="text-[15px] font-extrabold tabular-nums leading-tight">{item.value}</p>
            <p className="text-[9.5px] font-semibold opacity-80">{item.label}</p>
          </div>
        ))}
      </div>

      {/* Search */}
      <div className="relative">
        <Search className="w-3.5 h-3.5 text-[#73847B] absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder={tr('Tìm theo tên, email hoặc UID...', 'Search by name, email or UID...')}
          className="w-full pl-8 pr-3 py-2 rounded-xl bg-[#F5F8F5] dark:bg-[#232E29] text-[12px] text-[#1F3128] dark:text-[#E7F2EB] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
        />
      </div>

      {/* Filters */}
      <div className="flex gap-1.5 flex-wrap">
        {(
          [
            { id: 'ALL', label: tr('Tất cả', 'All') },
            { id: 'VIP', label: 'VIP' },
            { id: 'TRIAL', label: tr('Dùng thử', 'Trial') },
            { id: 'EXPIRED', label: tr('Hết hạn', 'Expired') },
            { id: 'LOCKED', label: tr('Đã khóa', 'Locked') },
          ] as Array<{ id: UserFilter; label: string }>
        ).map((chip) => (
          <button
            key={chip.id}
            type="button"
            onClick={() => setFilter(chip.id)}
            className={`px-2.5 py-1 rounded-full text-[10.5px] font-bold cursor-pointer ${
              filter === chip.id
                ? 'bg-[#2E4C3B] text-white'
                : 'bg-[#EEF4EF] dark:bg-[#222F29] text-[#31443A] dark:text-[#CFE1D6]'
            }`}
          >
            {chip.label}
          </button>
        ))}
      </div>

      {feedback && (
        <p
          className={`text-[11px] font-semibold ${
            feedback.ok ? 'text-[#15803D] dark:text-[#86EFAC]' : 'text-[#B91C1C] dark:text-[#FCA5A5]'
          }`}
        >
          {feedback.text}
        </p>
      )}

      {/* User List */}
      {loading && users.length === 0 ? (
        <p className="text-[11.5px] text-[#73847B] py-4 text-center">Đang tải danh sách người dùng...</p>
      ) : filteredUsers.length === 0 ? (
        <p className="text-[11.5px] text-[#73847B] py-4 text-center">
          Không tìm thấy người dùng phù hợp.
        </p>
      ) : (
        <div className="space-y-2.5 max-h-[380px] overflow-y-auto pr-0.5">
          {filteredUsers.map((user) => {
            const sub = user.subscription;
            const isLocked = isSubscriptionCurrentlyLocked(sub);
            const isSelf = user.uid === currentAdminUid;
            const ent = evaluateEntitlement(sub);
            const busy = busyUid === user.uid;
            const showLockForm = lockingUid === user.uid;

            const planBadge = isSelf
              ? { text: tr('Quản lý', 'Admin'), cls: 'bg-[#FBF2DA] text-[#8E6212] dark:bg-[#3A301A] dark:text-[#F6D16C]' }
              : !sub
              ? { text: tr('Chưa có gói', 'No plan'), cls: 'bg-[#EEF2F0] text-[#5B6862] dark:bg-[#26312C] dark:text-[#9BB0A5]' }
              : ent.isLifetime
              ? { text: tr('Vĩnh viễn', 'Lifetime'), cls: 'bg-[#FBF2DA] text-[#8E6212] dark:bg-[#3A301A] dark:text-[#F6D16C]' }
              : ent.status === 'VIP'
              ? { text: `VIP · ${ent.daysLeft}d`, cls: 'bg-[#FBF2DA] text-[#8E6212] dark:bg-[#3A301A] dark:text-[#F6D16C]' }
              : ent.status === 'TRIAL'
              ? { text: tr(`Thử · ${ent.daysLeft}d`, `Trial · ${ent.daysLeft}d`), cls: 'bg-[#E7F1E8] text-[#28543A] dark:bg-[#243B2E] dark:text-[#A8DFBA]' }
              : { text: tr('Hết hạn', 'Expired'), cls: 'bg-[#EEF2F0] text-[#5B6862] dark:bg-[#26312C] dark:text-[#9BB0A5]' };

            return (
              <div
                key={user.uid}
                className={`rounded-2xl p-3 border space-y-2 ${
                  isLocked
                    ? 'bg-[#FDF4F4] dark:bg-[#2B1D20] border-[#F3C8C8] dark:border-[#5C3135]'
                    : 'bg-[#F5F8F5] dark:bg-[#222F29] border-transparent'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0">
                    <div className="flex items-center gap-1.5 flex-wrap">
                      <span className="text-[12.5px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] truncate">
                        {user.userName}
                      </span>
                      {isSelf && (
                        <span className="text-[9px] font-bold px-1.5 py-0.5 rounded-full bg-[#DCE9DC] text-[#21422F]">
                          {tr('Bạn', 'You')}
                        </span>
                      )}
                      {isLocked && (
                        <span className="text-[9.5px] font-bold px-1.5 py-0.5 rounded-full bg-[#FEE2E2] text-[#991B1B]">
                          {sub?.isPermanentLock
                            ? tr('Khóa vĩnh viễn', 'Perm locked')
                            : sub?.lockedUntilMs && sub.lockedUntilMs > Date.now()
                            ? tr('Khóa 3 ngày', '3-day lock')
                            : tr('Đã khóa', 'Locked')}
                        </span>
                      )}
                      {sub?.trialEligible === false && (
                        <span className="text-[9px] font-bold px-1.5 py-0.5 rounded-full bg-[#FEF3C7] text-[#92400E]">
                          {tr('Không ưu đãi mới', 'No trial')}
                        </span>
                      )}
                    </div>
                    {user.email && (
                      <p className="text-[10.5px] text-[#5A6D63] dark:text-[#9CB2A5] truncate">
                        {user.email}
                      </p>
                    )}
                    <p className="text-[9.5px] text-[#7A8C82] dark:text-[#849B8E] font-mono truncate">
                      UID: {user.uid}
                    </p>
                  </div>

                  <span className={`px-2 py-0.5 rounded-full text-[9.5px] font-bold shrink-0 ${planBadge.cls}`}>
                    {planBadge.text}
                  </span>
                </div>

                {/* Subscription details */}
                <div className="flex flex-wrap gap-x-3 gap-y-0.5 text-[10px] text-[#5A6D63] dark:text-[#9CB2A5]">
                  <span>
                    Nguồn: <strong className="text-[#233A2E] dark:text-[#DCECE2]">{sub ? sourceLabelVi(sub.source) : '—'}</strong>
                  </span>
                  {sub?.lastPromoCode && (
                    <span>
                      Mã: <strong className="text-[#233A2E] dark:text-[#DCECE2]">{sub.lastPromoCode}</strong>
                    </span>
                  )}
                  {sub && ent.expiresAtMs > 0 && (
                    <span>
                      Hạn:{' '}
                      <strong className="tabular-nums text-[#233A2E] dark:text-[#DCECE2]">
                        {ent.isLifetime ? 'Trọn đời' : formatDateVi(ent.expiresAtMs)}
                      </strong>
                    </span>
                  )}
                </div>

                {isLocked && sub?.lockReason && (
                  <p className="text-[10.5px] font-semibold text-[#991B1B] dark:text-[#FCA5A5] bg-white/70 dark:bg-black/20 rounded-lg px-2 py-1">
                    Lý do khóa: {sub.lockReason}
                  </p>
                )}

                {/* Lock Reason Inline Form */}
                {showLockForm && !isLocked && (
                  <div className="rounded-xl bg-white dark:bg-[#1A2420] p-2 space-y-2 border border-[#F0C8C8] dark:border-[#5C3135]">
                    <input
                      type="text"
                      value={lockReasonInput}
                      onChange={(e) => setLockReasonInput(e.target.value)}
                      maxLength={160}
                      placeholder="Lý do khóa (tùy chọn, VD: Chưa gia hạn)"
                      className="w-full px-2.5 py-1.5 rounded-lg bg-[#F5F8F5] dark:bg-[#232E29] text-[11px] text-[#1F3128] dark:text-[#E7F2EB]"
                    />
                    <div className="flex gap-1.5">
                      <button
                        type="button"
                        disabled={busy}
                        onClick={() =>
                          void runAction(
                            user.uid,
                            `Đã khóa tài khoản ${user.userName}.`,
                            async () => {
                              await onSetUserLock(user.uid, sub, true, lockReasonInput);
                              setLockingUid(null);
                              setLockReasonInput('');
                            }
                          )
                        }
                        className="flex-1 py-1.5 rounded-lg bg-[#B91C1C] text-white text-[10.5px] font-bold cursor-pointer disabled:opacity-60"
                      >
                        Xác nhận khóa
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setLockingUid(null);
                          setLockReasonInput('');
                        }}
                        className="px-3 py-1.5 rounded-lg bg-[#EEF2F0] dark:bg-[#26312C] text-[10.5px] font-bold text-[#31443A] dark:text-[#CFE1D6] cursor-pointer"
                      >
                        Hủy
                      </button>
                    </div>
                  </div>
                )}

                {/* Actions */}
                <div className="flex flex-wrap gap-1.5 pt-0.5">
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() =>
                      void runAction(user.uid, `Đã cộng 30 ngày VIP cho ${user.userName}.`, () =>
                        onGrantUserVip(user.uid, sub, 30)
                      )
                    }
                    className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10px] font-bold text-[#2E5D40] dark:text-[#8ED19C] cursor-pointer disabled:opacity-50"
                  >
                    +30d
                  </button>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() =>
                      void runAction(user.uid, `Đã cộng 90 ngày VIP cho ${user.userName}.`, () =>
                        onGrantUserVip(user.uid, sub, 90)
                      )
                    }
                    className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10px] font-bold text-[#2E5D40] dark:text-[#8ED19C] cursor-pointer disabled:opacity-50"
                  >
                    +90d
                  </button>
                  <button
                    type="button"
                    disabled={busy}
                    onClick={() =>
                      void runAction(user.uid, tr(`Đã cấp VIP Vĩnh viễn cho ${user.userName}.`, `Granted lifetime VIP to ${user.userName}.`), () =>
                        onGrantUserLifetime(user.uid, sub)
                      )
                    }
                    className="px-2 py-1 rounded-lg bg-[#FBF2DA] dark:bg-[#3A301A] text-[10px] font-bold text-[#8E6212] dark:text-[#F6D16C] flex items-center gap-1 cursor-pointer disabled:opacity-50"
                  >
                    <Crown className="w-3 h-3" />
                    <span>{tr('Vĩnh viễn', 'Lifetime')}</span>
                  </button>
                  {!isSelf && sub && (ent.status === 'VIP' || ent.status === 'TRIAL') && (
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() =>
                        void runAction(user.uid, tr(`Đã hạ ${user.userName} về gói Miễn phí.`, `Downgraded ${user.userName} to Free.`), () =>
                          onRevokeUserVip(user.uid, sub)
                        )
                      }
                      className="px-2 py-1 rounded-lg bg-white dark:bg-[#1A2420] text-[10px] font-bold text-[#5B6862] dark:text-[#9BB0A5] flex items-center gap-1 cursor-pointer disabled:opacity-50"
                    >
                      <UserX className="w-3 h-3" />
                      <span>{tr('Hạ Free', 'Set Free')}</span>
                    </button>
                  )}

                  {isLocked ? (
                    <button
                      type="button"
                      disabled={busy}
                      onClick={() =>
                        void runAction(user.uid, tr(`Đã mở khóa tài khoản ${user.userName}.`, `Unlocked ${user.userName}.`), () =>
                          onSetUserLock(user.uid, sub, false)
                        )
                      }
                      className="ml-auto px-2.5 py-1 rounded-lg bg-[#2E4C3B] text-white text-[10px] font-bold flex items-center gap-1 cursor-pointer disabled:opacity-50"
                    >
                      <Unlock className="w-3 h-3" />
                      <span>{tr('Mở khóa', 'Unlock')}</span>
                    </button>
                  ) : (
                    <button
                      type="button"
                      disabled={busy || isSelf}
                      title={isSelf ? tr('Không thể tự khóa tài khoản quản lý của bạn', 'Cannot lock your own admin account') : tr('Khóa tài khoản', 'Lock account')}
                      onClick={() => {
                        setLockingUid(user.uid);
                        setLockReasonInput('');
                      }}
                      className="ml-auto px-2.5 py-1 rounded-lg bg-[#FEE2E2] dark:bg-[#3B2124] text-[#991B1B] dark:text-[#FCA5A5] text-[10px] font-bold flex items-center gap-1 cursor-pointer disabled:opacity-40"
                    >
                      <Lock className="w-3 h-3" />
                      <span>{tr('Khóa', 'Lock')}</span>
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
