import { useTranslation } from 'react-i18next'
import { currentLanguage, setLanguage, type AppLanguage } from '../i18n'

const OPTIONS: { value: AppLanguage; label: string }[] = [
  { value: 'vi', label: 'VI' },
  { value: 'en', label: 'EN' },
]

/** Nút chuyển ngôn ngữ VI/EN — dùng trên topbar (Layout) và màn hình auth. */
export default function LanguageSwitcher() {
  // useTranslation subscribe languageChanged nên component tự re-render khi đổi ngôn ngữ.
  const { t } = useTranslation()
  const active = currentLanguage()

  return (
    <div
      className="inline-flex shrink-0 items-center gap-0.5 rounded-full border border-outline-variant bg-white p-0.5"
      role="group"
      aria-label={t('common.language')}
    >
      {OPTIONS.map((option) => (
        <button
          key={option.value}
          type="button"
          aria-pressed={active === option.value}
          onClick={() => setLanguage(option.value)}
          className={`rounded-full px-2.5 py-1 text-xs font-bold transition duration-150 ${
            active === option.value
              ? 'bg-primary text-white'
              : 'text-on-surface-variant hover:text-on-surface'
          }`}
        >
          {option.label}
        </button>
      ))}
    </div>
  )
}
