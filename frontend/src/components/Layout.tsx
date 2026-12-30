import { useEffect, useState, type ReactNode } from 'react'
import { BookOpen, Flame, GraduationCap, LogOut, Route as RouteIcon, Settings2, Layers, Zap } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { getAiSettings, listCourses, type AiProvider, type CourseSummary } from '../api/client'
import { formatNumber } from '../i18n'
import type { Navigate, Route } from '../lib/nav'
import LanguageSwitcher from './LanguageSwitcher'

interface Props {
  route: Route
  navigate: Navigate
  email: string
  onSignOut: () => void
  breadcrumb: string
  children: ReactNode
}

/** Khung workspace Stitch: sidebar 232px + topbar 73px, nội dung padding 32px. */
export default function Layout({ route, navigate, email, onSignOut, breadcrumb, children }: Props) {
  const { t } = useTranslation()
  const [reviewDue, setReviewDue] = useState<number | null>(null)
  const [courses, setCourses] = useState<CourseSummary[]>([])
  // Lưu provider/model thô, render nhãn qua t() để đổi ngôn ngữ áp dụng ngay.
  const [providerInfo, setProviderInfo] = useState<{ provider: AiProvider; model: string } | null>(null)

  useEffect(() => {
    listCourses()
      .then((list) => {
        setCourses(list)
        setReviewDue(list.reduce((sum, c) => sum + c.crackedNodeCount, 0))
      })
      .catch(() => setReviewDue(null))
    getAiSettings()
      .then((s) =>
        setProviderInfo({
          provider: s.preferredAiProvider,
          model: s.preferredAiProvider === 'OLLAMA' ? s.ollamaModel : (s.cloudModel ?? ''),
        }),
      )
      .catch(() => undefined)
  }, [route.name])

  const navItem = (active: boolean) =>
    `flex w-full items-center gap-3 rounded-md px-3.5 py-2.5 text-sm font-semibold transition duration-150 ${
      active ? 'bg-primary-container text-on-primary-container' : 'text-on-surface-variant hover:bg-surface-low hover:text-on-surface'
    }`

  return (
    <div className="min-h-screen bg-surface lg:grid lg:grid-cols-[232px_1fr]">
      <aside className="border-b border-outline-variant bg-white lg:sticky lg:top-0 lg:flex lg:h-screen lg:flex-col lg:border-r lg:border-b-0">
        <div className="flex items-center gap-3 px-5 py-5">
          <span className="grid h-10 w-10 place-items-center rounded-lg bg-primary text-white">
            <GraduationCap size={22} />
          </span>
          <span>
            <span className="block text-[17px] leading-tight font-extrabold tracking-tight">EduPath AI</span>
            <span className="block text-[10px] font-bold tracking-[0.14em] text-outline uppercase">{t('common.studyWorkspace')}</span>
          </span>
        </div>
        <nav className="flex gap-1 overflow-x-auto px-3 pb-4 lg:flex-1 lg:flex-col lg:overflow-visible" aria-label={t('nav.ariaLabel')}>
          <p className="hidden px-3.5 pt-2 pb-1 text-[10px] font-bold tracking-[0.14em] text-outline uppercase lg:block">{t('common.workspace')}</p>
          <button className={navItem(route.name === 'dashboard' || route.name === 'upload')} onClick={() => navigate({ name: 'dashboard' })}>
            <BookOpen size={18} /> {t('nav.myCourses')}
          </button>
          <button
            className={navItem(route.name === 'skill-tree')}
            onClick={() => {
              // Course đang mở nếu route có courseId; chưa chọn thì mở course
              // gần nhất; chưa có course nào thì về dashboard để tạo mới.
              const currentCourseId =
                route.name === 'skill-tree' || route.name === 'upload' ? route.courseId : undefined
              const recent = [...courses].sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))[0]
              const targetId = currentCourseId ?? recent?.id
              navigate(targetId ? { name: 'skill-tree', courseId: targetId } : { name: 'dashboard' })
            }}
          >
            <RouteIcon size={18} /> {t('nav.learningPath')}
          </button>
          <button className={navItem(route.name === 'review-queue')} onClick={() => navigate({ name: 'review-queue' })}>
            <Layers size={18} /> {t('nav.reviewQueue')}
            {reviewDue !== null && reviewDue > 0 && (
              <span className="ml-auto rounded-full bg-warning-container px-2 py-0.5 text-xs font-bold text-warning">{formatNumber(reviewDue)}</span>
            )}
          </button>
          <button className={navItem(route.name === 'ai-settings')} onClick={() => navigate({ name: 'ai-settings' })}>
            <Settings2 size={18} /> {t('nav.aiSettings')}
          </button>
        </nav>
        <div className="hidden border-t border-outline-variant px-5 py-4 lg:block">
          <p className="truncate text-sm font-semibold">{email}</p>
          <p className="text-xs text-on-surface-variant">{t('common.universityLearner')}</p>
          <button onClick={onSignOut} className="mt-3 inline-flex items-center gap-2 text-sm font-semibold text-error hover:underline">
            <LogOut size={16} /> {t('common.signOut')}
          </button>
        </div>
      </aside>

      <div className="min-w-0">
        <header className="sticky top-0 z-20 flex h-[73px] items-center gap-4 border-b border-outline-variant bg-white/90 px-5 backdrop-blur lg:px-8">
          <p className="min-w-0 flex-1 truncate text-sm text-on-surface-variant">
            <span className="font-semibold tracking-wide uppercase">{t('common.workspace')}</span>
            <span className="mx-2 text-outline">/</span>
            <span className="font-semibold text-on-surface">{breadcrumb}</span>
          </p>
          <LanguageSwitcher />
          <span className="pill hidden bg-warning-container text-warning sm:inline-flex">
            <Flame size={14} /> {t('common.streak')}
          </span>
          <span className="pill hidden bg-primary-container text-on-primary-container sm:inline-flex">
            <Zap size={14} /> {t('common.xp')}
          </span>
          <button className="pill border border-outline-variant bg-white text-on-surface-variant hover:border-primary-border" onClick={() => navigate({ name: 'ai-settings' })}>
            <Settings2 size={14} />{' '}
            {providerInfo
              ? t(providerInfo.provider === 'OLLAMA' ? 'nav.providerOllama' : 'nav.providerCloud', {
                  model: providerInfo.model,
                })
              : t('nav.aiSettings')}
          </button>
          <button onClick={onSignOut} className="text-error lg:hidden" aria-label={t('common.signOut')}>
            <LogOut size={20} />
          </button>
        </header>
        <main className="mx-auto w-full max-w-[1100px] p-5 lg:p-8">{children}</main>
      </div>
    </div>
  )
}
