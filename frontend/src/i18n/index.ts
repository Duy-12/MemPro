import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import en from './locales/en.json'
import vi from './locales/vi.json'

export type AppLanguage = 'vi' | 'en'

export const LANG_STORAGE_KEY = 'edupath-lang'

declare module 'i18next' {
  interface CustomTypeOptions {
    defaultNS: 'translation'
    resources: {
      translation: typeof vi
    }
  }
}

function detectLanguage(): AppLanguage {
  const stored = localStorage.getItem(LANG_STORAGE_KEY)
  if (stored === 'vi' || stored === 'en') return stored
  return navigator.language.toLowerCase().startsWith('vi') ? 'vi' : 'en'
}

void i18n.use(initReactI18next).init({
  resources: {
    vi: { translation: vi },
    en: { translation: en },
  },
  lng: detectLanguage(),
  fallbackLng: 'vi',
  interpolation: { escapeValue: false },
  react: { useSuspense: false },
})

function applyLanguageSideEffects(lng: string) {
  document.documentElement.lang = lng
  document.title = i18n.t('common.documentTitle')
}

applyLanguageSideEffects(i18n.language)
i18n.on('languageChanged', (lng) => {
  localStorage.setItem(LANG_STORAGE_KEY, lng)
  applyLanguageSideEffects(lng)
})

/** Đổi ngôn ngữ ngay lập tức; lưu localStorage + cập nhật <html lang> qua listener trên. */
export function setLanguage(lng: AppLanguage): void {
  void i18n.changeLanguage(lng)
}

export function currentLanguage(): AppLanguage {
  return i18n.language === 'en' ? 'en' : 'vi'
}

/** Format ngày theo ngôn ngữ hiện tại (vi: dd/MM/yyyy, en: M/d/yyyy). */
export function formatDate(value: string | Date, options?: Intl.DateTimeFormatOptions): string {
  return new Intl.DateTimeFormat(i18n.language, options).format(new Date(value))
}

/** Format số theo ngôn ngữ hiện tại (dấu phân cách nghìn/thập phân). */
export function formatNumber(value: number, options?: Intl.NumberFormatOptions): string {
  return new Intl.NumberFormat(i18n.language, options).format(value)
}

export default i18n
