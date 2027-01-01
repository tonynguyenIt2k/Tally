import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { TransactionCategory } from '../types/monii';

export type AppLanguage = 'vi' | 'en';

const LANG_STORAGE_KEY = 'tally-lang-v1';

export const CATEGORY_LABELS_EN: Record<TransactionCategory, string> = {
  FOOD: 'Food & Dining',
  DRINK: 'Coffee & Drinks',
  TRANSPORT: 'Transport',
  SHOPPING: 'Shopping',
  HOUSING: 'Housing & Bills',
  ENTERTAINMENT: 'Entertainment',
  HEALTH: 'Health',
  SALARY: 'Salary',
  BONUS: 'Bonus',
  OTHER: 'Other',
};

const EN_MONTHS = [
  'Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun',
  'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec',
];

export function loadSavedLanguage(): AppLanguage {
  try {
    const raw = localStorage.getItem(LANG_STORAGE_KEY);
    if (raw === 'en' || raw === 'vi') return raw;
  } catch {
    // ignore storage errors
  }
  return 'vi';
}

export function saveLanguage(lang: AppLanguage): void {
  try {
    localStorage.setItem(LANG_STORAGE_KEY, lang);
  } catch {
    // ignore storage errors
  }
}

export function formatMonthByLang(year: number, monthIndex: number, lang: AppLanguage): string {
  if (lang === 'en') {
    return `${EN_MONTHS[monthIndex] ?? 'Jan'} ${year}`;
  }
  return `Thg ${monthIndex + 1}, ${year}`;
}

export function formatDateByLang(dateKey: string, lang: AppLanguage): string {
  const parts = dateKey.split('-');
  if (parts.length !== 3) return dateKey;
  const [y, m, d] = parts;
  if (lang === 'en') {
    const mIdx = Math.max(0, Math.min(11, Number(m) - 1));
    return `${EN_MONTHS[mIdx]} ${Number(d)}, ${y}`;
  }
  return `${d}/${m}/${y}`;
}

export function getCategoryLabel(category: TransactionCategory, viFallback: string, lang: AppLanguage): string {
  return lang === 'en' ? CATEGORY_LABELS_EN[category] ?? viFallback : viFallback;
}

interface I18nContextValue {
  lang: AppLanguage;
  isEn: boolean;
  setLang: (lang: AppLanguage) => void;
  tr: (vi: string, en: string) => string;
  catLabel: (category: TransactionCategory, viFallback: string) => string;
  formatMonth: (year: number, monthIndex: number) => string;
  formatDate: (dateKey: string) => string;
}

const I18nContext = createContext<I18nContextValue>({
  lang: 'vi',
  isEn: false,
  setLang: () => undefined,
  tr: (vi) => vi,
  catLabel: (_c, vi) => vi,
  formatMonth: (y, m) => formatMonthByLang(y, m, 'vi'),
  formatDate: (d) => formatDateByLang(d, 'vi'),
});

export function I18nProvider({ children }: { children: React.ReactNode }) {
  const [lang, setLangState] = useState<AppLanguage>(() => loadSavedLanguage());

  const setLang = useCallback((next: AppLanguage) => {
    setLangState(next);
    saveLanguage(next);
  }, []);

  useEffect(() => {
    if (typeof document !== 'undefined') {
      document.documentElement.lang = lang;
    }
  }, [lang]);

  const value = useMemo<I18nContextValue>(
    () => ({
      lang,
      isEn: lang === 'en',
      setLang,
      tr: (vi, en) => (lang === 'en' ? en : vi),
      catLabel: (cat, viFallback) => getCategoryLabel(cat, viFallback, lang),
      formatMonth: (y, m) => formatMonthByLang(y, m, lang),
      formatDate: (d) => formatDateByLang(d, lang),
    }),
    [lang, setLang]
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nContextValue {
  return useContext(I18nContext);
}
