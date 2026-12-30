import { AlertTriangle, Heart, HeartCrack, LoaderCircle } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { formatNumber } from '../i18n'

export function Loading({ label }: { label?: string }) {
  const { t } = useTranslation()
  return (
    <div className="flex items-center justify-center gap-3 py-16 text-sm font-medium text-on-surface-variant">
      <LoaderCircle className="spin text-primary" size={22} /> {label ?? t('common.loading')}
    </div>
  )
}

export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  const { t } = useTranslation()
  return (
    <div className="card enter flex flex-col items-center gap-3 px-6 py-12 text-center" role="alert">
      <span className="grid h-12 w-12 place-items-center rounded-full bg-error-container text-error">
        <AlertTriangle size={22} />
      </span>
      <p className="max-w-md text-sm text-on-surface-variant">{message}</p>
      {onRetry && (
        <button className="btn-secondary" onClick={onRetry}>
          {t('common.retry')}
        </button>
      )}
    </div>
  )
}

export function EmptyState({ title, hint, action }: { title: string; hint: string; action?: ReactNode }) {
  return (
    <div className="card enter flex flex-col items-center gap-2 border-dashed px-6 py-14 text-center">
      <p className="text-base font-bold text-on-surface">{title}</p>
      <p className="max-w-md text-sm text-on-surface-variant">{hint}</p>
      {action && <div className="mt-3">{action}</div>}
    </div>
  )
}

/** 5 tim theo Stitch màn hình học (05–10). */
export function Hearts({ remaining }: { remaining: number }) {
  const { t } = useTranslation()
  return (
    <span className="inline-flex items-center gap-1" aria-label={t('common.heartsAria', { remaining })}>
      {Array.from({ length: 5 }, (_, i) =>
        i < remaining ? (
          <Heart key={i} size={20} className="fill-error-bright text-error-bright" />
        ) : (
          <HeartCrack key={i} size={20} className="text-outline-strong" />
        ),
      )}
      <span className="ml-1 text-sm font-bold text-on-surface tabular-nums">{formatNumber(remaining)} / 5</span>
    </span>
  )
}

export function ProgressBar({ value, tone = 'primary' }: { value: number; tone?: 'primary' | 'success' | 'warning' }) {
  const color = tone === 'success' ? 'bg-success-bright' : tone === 'warning' ? 'bg-warning-bright' : 'bg-primary'
  return (
    <div className="h-2.5 w-full overflow-hidden rounded-full bg-surface-container" role="progressbar" aria-valuenow={Math.round(value)} aria-valuemin={0} aria-valuemax={100}>
      <div className={`h-full rounded-full ${color} transition-all duration-300`} style={{ width: `${Math.min(100, Math.max(0, value))}%` }} />
    </div>
  )
}
