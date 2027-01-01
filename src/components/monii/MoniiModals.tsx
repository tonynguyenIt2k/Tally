import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Camera,
  Check,
  Image as ImageIcon,
  Mic,
  MicOff,
  Plus,
  Trash2,
  X,
} from 'lucide-react';
import type {
  BudgetSettings,
  Transaction,
  TransactionCategory,
  TransactionType,
} from '../../types/monii';
import {
  CATEGORY_LIST,
  CATEGORY_MAP,
  formatDisplayDateVi,
  formatVnd,
  parseVietnameseExpense,
} from '../../data/seedData';
import { MealPhotoArtwork } from './MoniiArtwork';
import { useI18n } from '../../lib/i18n';

const PHOTO_PRESETS: Array<{ id: NonNullable<Transaction['photoPreset']>; label: string }> = [
  { id: 'kimbap', label: 'Kimbap' },
  { id: 'noodle', label: 'Mì cay' },
  { id: 'pho', label: 'Phở bò' },
  { id: 'comtam', label: 'Cơm tấm' },
  { id: 'bento', label: 'Bento' },
];

function SheetFrame({
  title,
  subtitle,
  onClose,
  children,
}: {
  title: string;
  subtitle?: string;
  onClose: () => void;
  children: React.ReactNode;
}) {
  return (
    <div className="absolute inset-0 z-50 flex flex-col justify-end bg-black/45 backdrop-blur-[2px]">
      <div className="flex-1" onClick={onClose} aria-hidden="true" />
      <div className="max-h-[82%] flex flex-col rounded-t-[28px] bg-[#FAFDF9] dark:bg-[#161F1B] text-[#1D2F26] dark:text-[#E7F2EB] shadow-2xl border-t border-[#E3ECE4] dark:border-[#2B3A33]">
        <div className="w-10 h-1 rounded-full bg-[#C8D5C9] dark:bg-[#3A4D43] mx-auto mt-2.5" />
        <div className="px-4 py-3 flex items-center justify-between gap-2 border-b border-[#ECF2EC] dark:border-[#24322B]">
          <div className="min-w-0">
            <h3 className="text-[15px] font-extrabold truncate">{title}</h3>
            {subtitle && (
              <p className="text-[11.5px] text-[#6B7E74] dark:text-[#96ABA0] tabular-nums">
                {subtitle}
              </p>
            )}
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="w-8 h-8 rounded-full bg-[#EDF3ED] dark:bg-[#23302A] hover:bg-[#DDE7DE] flex items-center justify-center shrink-0 cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>
        <div className="overflow-y-auto soft-scroll p-4">{children}</div>
      </div>
    </div>
  );
}

export function DayDetailSheet({
  dateKey,
  transactions,
  settings,
  onClose,
  onDeleteTx,
  onAddForDay,
}: {
  dateKey: string;
  transactions: Transaction[];
  settings: BudgetSettings;
  onClose: () => void;
  onDeleteTx: (id: string) => void;
  onAddForDay: (dateKey: string) => void;
}) {
  const { tr, catLabel, formatDate } = useI18n();
  const dayTxs = useMemo(
    () =>
      transactions
        .filter((t) => t.date === dateKey)
        .sort((a, b) => b.createdAt - a.createdAt),
    [transactions, dateKey]
  );

  const dayExpense = dayTxs.filter((t) => t.type === 'EXPENSE').reduce((s, t) => s + t.amount, 0);
  const dayIncome = dayTxs.filter((t) => t.type === 'INCOME').reduce((s, t) => s + t.amount, 0);

  return (
    <SheetFrame
      title={tr(`Ngày ${formatDate(dateKey)}`, formatDate(dateKey))}
      subtitle={`${tr('Chi', 'Exp')} -${formatVnd(dayExpense, settings.currency)} · ${tr('Thu', 'Inc')} +${formatVnd(
        dayIncome,
        settings.currency
      )}`}
      onClose={onClose}
    >
      <div className="space-y-3">
        {dayTxs.length === 0 ? (
          <div className="rounded-2xl bg-white dark:bg-[#1E2924] border border-[#ECF2EC] dark:border-[#2A3932] py-8 text-center text-[13px] text-[#73857C]">
            {tr('Chưa có giao dịch nào trong ngày này.', 'No transactions on this day.')}
          </div>
        ) : (
          dayTxs.map((tx) => {
            const cat = CATEGORY_MAP[tx.category];
            const hasPhoto = Boolean(tx.photoDataUrl || tx.photoPreset);
            return (
              <div
                key={tx.id}
                className="rounded-2xl bg-white dark:bg-[#1E2924] border border-[#ECF2EC] dark:border-[#2A3932] p-3 flex items-center gap-3"
              >
                {hasPhoto ? (
                  <div className="w-12 h-12 rounded-xl overflow-hidden shrink-0 border border-[#E5ECE6] dark:border-[#2D3E36]">
                    <MealPhotoArtwork
                      preset={tx.photoPreset}
                      dataUrl={tx.photoDataUrl}
                      alt={tx.title}
                    />
                  </div>
                ) : (
                  <div
                    className="w-11 h-11 rounded-xl flex items-center justify-center shrink-0 text-[12px] font-extrabold"
                    style={{ backgroundColor: cat.softBg, color: cat.color }}
                  >
                    {cat.label.slice(0, 2).toUpperCase()}
                  </div>
                )}

                <div className="flex-1 min-w-0">
                  <p className="text-[13px] font-bold truncate">{tx.title}</p>
                  <p className="text-[11px] text-[#72847B] dark:text-[#96ABA0] truncate">
                    {catLabel(cat.id, cat.label)}
                    {tx.note ? ` · ${tx.note}` : ''}
                  </p>
                </div>

                <div className="flex items-center gap-1.5 shrink-0">
                  <span
                    className={`text-[13px] font-extrabold tabular-nums ${
                      tx.type === 'EXPENSE'
                        ? 'text-[#D92D20] dark:text-[#F97066]'
                        : 'text-[#16A34A] dark:text-[#4ADE80]'
                    }`}
                  >
                    {tx.type === 'EXPENSE' ? '-' : '+'}
                    {formatVnd(tx.amount, settings.currency)}
                  </span>
                  <button
                    type="button"
                    onClick={() => onDeleteTx(tx.id)}
                    aria-label={tr('Xóa giao dịch', 'Delete transaction')}
                    className="p-1.5 rounded-full text-[#9AA9A1] hover:text-[#DC2626] hover:bg-[#FEE2E2] dark:hover:bg-[#492226] cursor-pointer"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              </div>
            );
          })
        )}

        <button
          type="button"
          onClick={() => onAddForDay(dateKey)}
          className="w-full py-3 rounded-2xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[13px] font-bold flex items-center justify-center gap-2 transition cursor-pointer"
        >
          <Plus className="w-4 h-4" />
          <span>{tr(`Thêm giao dịch ngày ${Number(dateKey.split('-')[2])}`, `Add transaction for day ${Number(dateKey.split('-')[2])}`)}</span>
        </button>
      </div>
    </SheetFrame>
  );
}

export function AddTransactionSheet({
  defaultDate,
  openPhotoPickerInitially,
  onClose,
  onSave,
}: {
  defaultDate: string;
  openPhotoPickerInitially?: boolean;
  onClose: () => void;
  onSave: (tx: Omit<Transaction, 'id' | 'createdAt'>) => void;
}) {
  const { tr, catLabel, formatDate } = useI18n();
  const [type, setType] = useState<TransactionType>('EXPENSE');
  const [title, setTitle] = useState('');
  const [amount, setAmount] = useState('');
  const [date, setDate] = useState(defaultDate);
  const [category, setCategory] = useState<TransactionCategory>('FOOD');
  const [note, setNote] = useState('');
  const [photoPreset, setPhotoPreset] = useState<Transaction['photoPreset']>(undefined);
  const [photoDataUrl, setPhotoDataUrl] = useState<string | undefined>(undefined);
  const fileInputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (openPhotoPickerInitially && fileInputRef.current) {
      // Ready for user tap without surprising blocked file dialog on some browsers
      fileInputRef.current.focus();
    }
  }, [openPhotoPickerInitially]);

  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setPhotoDataUrl(reader.result);
        setPhotoPreset(undefined);
      }
    };
    reader.readAsDataURL(file);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    const numeric = Number(amount.replace(/[^\d]/g, ''));
    if (!numeric || !title.trim()) return;
    onSave({
      title: title.trim(),
      amount: numeric,
      type,
      category,
      date,
      note: note.trim() || undefined,
      photoPreset,
      photoDataUrl,
    });
    onClose();
  };

  const availableCategories = CATEGORY_LIST.filter((c) =>
    type === 'INCOME' ? c.id === 'SALARY' || c.id === 'BONUS' || c.id === 'OTHER' : c.id !== 'SALARY' && c.id !== 'BONUS'
  );

  return (
    <SheetFrame
      title={openPhotoPickerInitially ? tr('Chụp / Ghi nhanh có ảnh', 'Quick add with photo') : tr('Thêm giao dịch mới', 'Add transaction')}
      subtitle={formatDate(date)}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-3.5">
        {/* Expense / Income toggle */}
        <div className="flex gap-1 p-1 rounded-2xl bg-[#EBF2EB] dark:bg-[#222F29]">
          <button
            type="button"
            onClick={() => {
              setType('EXPENSE');
              setCategory('FOOD');
            }}
            className={`flex-1 py-2 rounded-xl text-[12.5px] font-bold transition cursor-pointer ${
              type === 'EXPENSE'
                ? 'bg-white dark:bg-[#31423A] text-[#D92D20] dark:text-[#F97066] shadow-xs'
                : 'text-[#6A7C72]'
            }`}
          >
            {tr('Chi tiêu', 'Expense')}
          </button>
          <button
            type="button"
            onClick={() => {
              setType('INCOME');
              setCategory('SALARY');
            }}
            className={`flex-1 py-2 rounded-xl text-[12.5px] font-bold transition cursor-pointer ${
              type === 'INCOME'
                ? 'bg-white dark:bg-[#31423A] text-[#16A34A] dark:text-[#4ADE80] shadow-xs'
                : 'text-[#6A7C72]'
            }`}
          >
            {tr('Thu nhập', 'Income')}
          </button>
        </div>

        {/* Amount */}
        <div className="grid grid-cols-2 gap-2.5">
          <input
            type="text"
            inputMode="numeric"
            placeholder={tr('Số tiền (VD: 55000)', 'Amount (e.g. 55000)')}
            value={amount}
            onChange={(e) => setAmount(e.target.value)}
            required
            className="w-full px-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1E2924] border border-[#DCE5DD] dark:border-[#2E3F36] text-[14px] font-bold tabular-nums focus:outline-none focus:ring-2 focus:ring-[#31503F]"
          />
          <input
            type="date"
            value={date}
            onChange={(e) => setDate(e.target.value)}
            required
            className="w-full px-3 py-2.5 rounded-xl bg-white dark:bg-[#1E2924] border border-[#DCE5DD] dark:border-[#2E3F36] text-[12.5px] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
          />
        </div>

        {/* Title */}
        <input
          type="text"
          placeholder={tr('Nội dung (VD: Bún bò Huế, Cà phê muối...)', 'Description (e.g. Lunch, Coffee...)')}
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          required
          className="w-full px-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1E2924] border border-[#DCE5DD] dark:border-[#2E3F36] text-[13px] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
        />

        {/* Quick Category Chips */}
        <div className="flex flex-wrap gap-1.5">
          {availableCategories.map((c) => {
            const active = category === c.id;
            return (
              <button
                key={c.id}
                type="button"
                onClick={() => setCategory(c.id)}
                className={`px-2.5 py-1.5 rounded-full text-[11.5px] font-semibold transition cursor-pointer ${
                  active
                    ? 'bg-[#2E4C3B] text-white'
                    : 'bg-[#EEF3EE] dark:bg-[#23302A] text-[#4C6055] dark:text-[#AFC4B8]'
                }`}
              >
                {catLabel(c.id, c.label)}
              </button>
            );
          })}
        </div>

        {/* Photo Attachment (Upload real image or pick preset) */}
        <div className="rounded-2xl bg-white dark:bg-[#1E2924] border border-[#E2EAE3] dark:border-[#2C3C34] p-3 space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="text-[11.5px] font-bold text-[#4C6055] dark:text-[#B5CBBF] flex items-center gap-1.5">
              <ImageIcon className="w-3.5 h-3.5" />
              {tr('Ảnh bữa ăn / hóa đơn', 'Meal / receipt photo')}
            </span>
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="inline-flex items-center gap-1 text-[11.5px] font-bold text-[#2E6245] dark:text-[#9ED1B0] hover:underline cursor-pointer"
            >
              <Camera className="w-3.5 h-3.5" />
              {tr('Tải ảnh từ máy', 'Upload photo')}
            </button>
            <input
              ref={fileInputRef}
              type="file"
              accept="image/*"
              capture="environment"
              onChange={handleFileChange}
              className="hidden"
            />
          </div>

          {photoDataUrl ? (
            <div className="relative w-20 h-20 rounded-xl overflow-hidden border border-[#DCE5DD]">
              <img
                src={photoDataUrl}
                alt="Ảnh đã chọn"
                className="w-full h-full object-cover"
              />
              <button
                type="button"
                onClick={() => setPhotoDataUrl(undefined)}
                aria-label="Xóa ảnh"
                className="absolute top-1 right-1 w-5 h-5 rounded-full bg-black/65 text-white flex items-center justify-center cursor-pointer"
              >
                <X className="w-3 h-3" />
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
              {PHOTO_PRESETS.map((p) => {
                const active = photoPreset === p.id;
                return (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => setPhotoPreset(active ? undefined : p.id)}
                    className={`relative w-12 h-12 rounded-full overflow-hidden shrink-0 border-2 transition cursor-pointer ${
                      active ? 'border-[#2E4C3B] scale-105' : 'border-transparent opacity-80'
                    }`}
                    title={p.label}
                  >
                    <MealPhotoArtwork preset={p.id} alt={p.label} />
                    {active && (
                      <span className="absolute inset-0 bg-[#2E4C3B]/45 flex items-center justify-center text-white">
                        <Check className="w-4 h-4" />
                      </span>
                    )}
                  </button>
                );
              })}
            </div>
          )}
        </div>

        {/* Note */}
        <input
          type="text"
          placeholder={tr('Ghi chú thêm (không bắt buộc)', 'Note (optional)')}
          value={note}
          onChange={(e) => setNote(e.target.value)}
          className="w-full px-3.5 py-2 rounded-xl bg-white dark:bg-[#1E2924] border border-[#DCE5DD] dark:border-[#2E3F36] text-[12.5px] focus:outline-none focus:ring-2 focus:ring-[#31503F]"
        />

        <button
          type="submit"
          className="w-full py-3 rounded-2xl bg-[#2E4C3B] hover:bg-[#233B2E] text-white text-[13.5px] font-bold transition cursor-pointer"
        >
          {tr('Lưu giao dịch', 'Save transaction')}
        </button>
      </form>
    </SheetFrame>
  );
}

interface SpeechRecognitionLike {
  lang: string;
  interimResults: boolean;
  onresult: ((e: { results: ArrayLike<{ 0: { transcript: string } }> }) => void) | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
  start: () => void;
  stop: () => void;
}

export function VoiceEntrySheet({
  defaultDate,
  settings,
  onClose,
  onSave,
}: {
  defaultDate: string;
  settings: BudgetSettings;
  onClose: () => void;
  onSave: (tx: Omit<Transaction, 'id' | 'createdAt'>) => void;
}) {
  const { tr, catLabel, formatDate } = useI18n();
  const [transcript, setTranscript] = useState('Ăn trưa bún chả 45k');
  const [listening, setListening] = useState(false);
  const [micNote, setMicNote] = useState<string | null>(null);
  const recognitionRef = useRef<SpeechRecognitionLike | null>(null);

  const parsed = useMemo(() => parseVietnameseExpense(transcript), [transcript]);

  const toggleMic = () => {
    if (listening && recognitionRef.current) {
      recognitionRef.current.stop();
      setListening(false);
      return;
    }

    const win = window as unknown as {
      SpeechRecognition?: new () => SpeechRecognitionLike;
      webkitSpeechRecognition?: new () => SpeechRecognitionLike;
    };
    const SpeechRec = win.SpeechRecognition || win.webkitSpeechRecognition;
    if (!SpeechRec) {
      setMicNote('Trình duyệt không hỗ trợ ghi âm trực tiếp — hãy nhập hoặc chọn mẫu bên dưới.');
      return;
    }

    try {
      const rec = new SpeechRec();
      rec.lang = 'vi-VN';
      rec.interimResults = true;
      rec.onresult = (event) => {
        const text = Array.from(event.results)
          .map((r) => r[0].transcript)
          .join(' ');
        setTranscript(text);
      };
      rec.onerror = () => {
        setListening(false);
        setMicNote('Không truy cập được microphone — bạn vẫn có thể nhập nhanh câu lệnh.');
      };
      rec.onend = () => setListening(false);
      recognitionRef.current = rec;
      setMicNote(null);
      setListening(true);
      rec.start();
    } catch {
      setListening(false);
      setMicNote('Không thể bật microphone trong môi trường hiện tại.');
    }
  };

  useEffect(() => {
    return () => {
      recognitionRef.current?.stop();
    };
  }, []);

  const handleConfirm = () => {
    if (!parsed) return;
    onSave({
      title: parsed.title,
      amount: parsed.amount,
      type: parsed.type,
      category: parsed.category,
      date: defaultDate,
      note: 'Ghi nhanh bằng giọng nói',
    });
    onClose();
  };

  const quickExamples = [
    'Cà phê muối 35k',
    'Đổ xăng 70 nghìn',
    'Thưởng dự án 2 triệu',
  ];

  return (
    <SheetFrame
      title={tr('Ghi chép bằng giọng nói', 'Voice quick entry')}
      subtitle={tr(`Sẽ lưu vào ngày ${formatDate(defaultDate)}`, `Will be saved on ${formatDate(defaultDate)}`)}
      onClose={onClose}
    >
      <div className="space-y-4">
        <div className="flex flex-col items-center py-2">
          <button
            type="button"
            onClick={toggleMic}
            className={`w-16 h-16 rounded-full flex items-center justify-center shadow-lg transition active:scale-95 cursor-pointer ${
              listening
                ? 'bg-[#DC2626] text-white'
                : 'bg-[#2E4C3B] text-white hover:bg-[#233B2E]'
            }`}
            aria-label={listening ? tr('Dừng ghi âm', 'Stop recording') : tr('Bắt đầu ghi âm', 'Start recording')}
          >
            {listening ? <MicOff className="w-7 h-7" /> : <Mic className="w-7 h-7" />}
          </button>
          <p className="mt-2 text-[12px] font-medium text-[#607369] dark:text-[#9CB2A5]">
            {listening
              ? tr('Đang nghe tiếng Việt...', 'Listening...')
              : tr('Chạm micro để nói hoặc chỉnh sửa câu bên dưới', 'Tap mic to speak or edit below')}
          </p>
          {micNote && (
            <p className="mt-1 text-[11px] text-[#B45309] dark:text-[#FCD34D] text-center">
              {micNote}
            </p>
          )}
        </div>

        <input
          type="text"
          value={transcript}
          onChange={(e) => setTranscript(e.target.value)}
          placeholder="Ví dụ: Cơm trưa 50k"
          className="w-full px-3.5 py-2.5 rounded-xl bg-white dark:bg-[#1E2924] border border-[#DCE5DD] dark:border-[#2E3F36] text-[13.5px] font-semibold focus:outline-none focus:ring-2 focus:ring-[#31503F]"
        />

        <div className="flex flex-wrap gap-1.5">
          {quickExamples.map((ex) => (
            <button
              key={ex}
              type="button"
              onClick={() => setTranscript(ex)}
              className="px-2.5 py-1 rounded-full bg-[#EEF3EE] dark:bg-[#23302A] text-[11px] font-semibold text-[#3C5647] dark:text-[#B9D3C3] cursor-pointer"
            >
              {ex}
            </button>
          ))}
        </div>

        {parsed ? (
          <div className="rounded-2xl bg-[#EEF5EE] dark:bg-[#22332A] p-3.5 flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-bold text-[#4B6B58] dark:text-[#9AC9AA]">
                {tr('Nhận diện tự động', 'Detected')} · {catLabel(parsed.category, CATEGORY_MAP[parsed.category].label)}
              </p>
              <p className="text-[14px] font-extrabold text-[#1F3128] dark:text-[#E7F2EB] mt-0.5">
                {parsed.title}
              </p>
            </div>
            <span
              className={`text-[15px] font-extrabold tabular-nums ${
                parsed.type === 'EXPENSE'
                  ? 'text-[#D92D20] dark:text-[#F97066]'
                  : 'text-[#16A34A] dark:text-[#4ADE80]'
              }`}
            >
              {parsed.type === 'EXPENSE' ? '-' : '+'}
              {formatVnd(parsed.amount, settings.currency)}
            </span>
          </div>
        ) : (
          <p className="text-[12px] text-[#B91C1C] text-center">
            {tr('Hãy kèm số tiền (VD: 45k, 100 nghìn, 2 triệu).', 'Please include an amount (e.g. 45k, 100 nghìn, 2 triệu).')}
          </p>
        )}

        <button
          type="button"
          disabled={!parsed}
          onClick={handleConfirm}
          className="w-full py-3 rounded-2xl bg-[#2E4C3B] hover:bg-[#233B2E] disabled:opacity-45 text-white text-[13.5px] font-bold transition cursor-pointer"
        >
          {tr('Xác nhận ghi giao dịch', 'Confirm transaction')}
        </button>
      </div>
    </SheetFrame>
  );
}

export function PhotoGallerySheet({
  monthLabel,
  transactions,
  settings,
  onClose,
  onSelectDate,
}: {
  monthLabel: string;
  transactions: Transaction[];
  settings: BudgetSettings;
  onClose: () => void;
  onSelectDate: (dateKey: string) => void;
}) {
  const { tr } = useI18n();
  const photos = transactions.filter((t) => t.photoPreset || t.photoDataUrl);

  return (
    <SheetFrame
      title={`${tr('Thư viện ảnh', 'Photo gallery')} (${photos.length})`}
      subtitle={monthLabel}
      onClose={onClose}
    >
      {photos.length === 0 ? (
        <div className="py-10 text-center text-[13px] text-[#73857C]">
          {tr('Chưa có ảnh hóa đơn hay bữa ăn nào trong tháng này.', 'No receipt or meal photos this month.')}
        </div>
      ) : (
        <div className="grid grid-cols-2 gap-3">
          {photos.map((tx) => (
            <button
              key={tx.id}
              type="button"
              onClick={() => onSelectDate(tx.date)}
              className="group relative aspect-square rounded-2xl overflow-hidden text-left shadow-sm border border-[#E6ECE6] dark:border-[#2C3C34] cursor-pointer"
            >
              <MealPhotoArtwork
                preset={tx.photoPreset}
                dataUrl={tx.photoDataUrl}
                alt={tx.title}
                className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-200"
              />
              <div className="absolute inset-0 bg-gradient-to-t from-black/75 via-black/15 to-transparent" />
              <div className="absolute top-2 right-2 px-2 py-0.5 rounded-full bg-white/95 text-[#1F3A2A] text-[10px] font-extrabold tabular-nums">
                {formatVnd(tx.amount, settings.currency)}
              </div>
              <div className="absolute bottom-2 left-2 right-2 text-white">
                <p className="text-[12px] font-bold truncate">{tx.title}</p>
                <p className="text-[10px] text-white/80 tabular-nums">
                  {formatDisplayDateVi(tx.date)}
                </p>
              </div>
            </button>
          ))}
        </div>
      )}
    </SheetFrame>
  );
}
