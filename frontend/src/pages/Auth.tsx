import { useState, type FormEvent, type ReactNode } from 'react'
import { ArrowLeft, ArrowRight, CheckCircle2, FunctionSquare, GraduationCap, LoaderCircle, Lock, Mail, ShieldCheck, Sparkles, Trophy, User } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { authenticate, errorMessage, TOKEN_KEY } from '../api/client'
import LanguageSwitcher from '../components/LanguageSwitcher'
import type { Navigate } from '../lib/nav'

function AuthShell({ eyebrow, headline, copy, children }: { eyebrow: string; headline: ReactNode; copy: string; children: ReactNode }) {
  const { t } = useTranslation()
  return (
    <main className="grid min-h-screen bg-surface lg:grid-cols-[1.05fr_1fr]">
      <section className="relative hidden flex-col justify-between overflow-hidden bg-spotlight p-12 text-white lg:flex">
        <div className="flex items-center gap-3">
          <span className="grid h-10 w-10 place-items-center rounded-lg bg-primary text-white">
            <GraduationCap size={22} />
          </span>
          <span>
            <span className="block text-[17px] leading-tight font-extrabold tracking-tight">EduPath AI</span>
            <span className="block text-[10px] font-bold tracking-[0.14em] text-white/60 uppercase">{t('common.studyWorkspace')}</span>
          </span>
        </div>
        <div className="max-w-[520px]">
          <p className="text-xs font-bold tracking-[0.14em] text-primary-glow uppercase">{eyebrow}</p>
          <h1 className="mt-4 text-[34px] leading-[40px] font-bold tracking-tight">{headline}</h1>
          <p className="mt-4 text-[15px] leading-relaxed text-white/70">{copy}</p>
          <div className="mt-8 grid gap-3 text-sm">
            <p className="flex items-center gap-3"><Sparkles size={18} className="text-primary-glow" /> {t('auth.featureSkillTree')}</p>
            <p className="flex items-center gap-3"><FunctionSquare size={18} className="text-primary-glow" /> {t('auth.featureLatex')}</p>
            <p className="flex items-center gap-3"><ShieldCheck size={18} className="text-primary-glow" /> {t('auth.featureOllama')}</p>
            <p className="flex items-center gap-3"><Trophy size={18} className="text-primary-glow" /> {t('auth.featureBoss')}</p>
          </div>
        </div>
        <p className="flex items-center gap-2 text-sm text-white/60">
          <CheckCircle2 size={16} className="text-success-bright" /> {t('auth.freeNote')}
        </p>
      </section>
      <section className="grid place-items-center p-5 lg:p-10">
        <div className="enter w-full max-w-[420px]">
          <div className="mb-6 flex justify-end">
            <LanguageSwitcher />
          </div>
          {children}
        </div>
      </section>
    </main>
  )
}

function ModeTabs({ active, navigate }: { active: 'sign-in' | 'sign-up'; navigate: Navigate }) {
  const { t } = useTranslation()
  const tab = (selected: boolean) =>
    `flex-1 rounded-[8px] py-2.5 text-sm font-semibold transition duration-150 ${selected ? 'bg-white text-on-surface shadow-sm' : 'text-on-surface-variant'}`
  return (
    <div className="mb-7 flex gap-1 rounded-md bg-surface-low p-1" role="tablist">
      <button className={tab(active === 'sign-in')} onClick={() => navigate({ name: 'sign-in' })} role="tab" aria-selected={active === 'sign-in'}>
        {t('auth.signInTab')}
      </button>
      <button className={tab(active === 'sign-up')} onClick={() => navigate({ name: 'sign-up' })} role="tab" aria-selected={active === 'sign-up'}>
        {t('auth.signUpTab')}
      </button>
    </div>
  )
}

/** Màn hình 11 (sign in) + 12 (sign up) — nối POST /auth/login|register. */
export function AuthPage({ mode, navigate, onAuthenticated }: { mode: 'sign-in' | 'sign-up'; navigate: Navigate; onAuthenticated: (email: string) => void }) {
  const { t } = useTranslation()
  const isRegister = mode === 'sign-up'
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const result = await authenticate(isRegister ? 'register' : 'login', email.trim(), password, fullName.trim())
      localStorage.setItem(TOKEN_KEY, result.accessToken)
      onAuthenticated(result.email)
    } catch (requestError) {
      setError(errorMessage(requestError, t(isRegister ? 'auth.registerFailed' : 'auth.loginFailed')))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthShell
      eyebrow={t(isRegister ? 'auth.signUpEyebrow' : 'auth.signInEyebrow')}
      headline={t(isRegister ? 'auth.signUpHeadline' : 'auth.signInHeadline')}
      copy={t(isRegister ? 'auth.signUpCopy' : 'auth.signInCopy')}
    >
      <ModeTabs active={mode} navigate={navigate} />
      <p className="eyebrow">{t(isRegister ? 'auth.newAccount' : 'auth.welcomeBack')}</p>
      <h2 className="mt-2 text-[25px] leading-[30px] font-bold tracking-tight">
        {t(isRegister ? 'auth.createAccountTitle' : 'auth.signInTitle')}
      </h2>
      <p className="mt-2 text-sm text-on-surface-variant">
        {t(isRegister ? 'auth.createAccountSubtitle' : 'auth.signInSubtitle')}
      </p>
      <form onSubmit={submit} className="mt-7">
        {isRegister && (
          <>
            <label className="label" htmlFor="fullName">{t('auth.fullName')}</label>
            <div className="relative mb-4">
              <User size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
              <input id="fullName" className="input pl-10" type="text" autoComplete="name" placeholder={t('auth.fullNamePlaceholder')} value={fullName} onChange={(e) => setFullName(e.target.value)} required maxLength={150} />
            </div>
          </>
        )}
        <label className="label" htmlFor="email">{t('auth.studentEmail')}</label>
        <div className="relative mb-4">
          <Mail size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="email" className="input pl-10" type="email" autoComplete="email" placeholder={t('auth.emailPlaceholder')} value={email} onChange={(e) => setEmail(e.target.value)} required maxLength={255} />
        </div>
        <div className="flex items-baseline justify-between">
          <label className="label" htmlFor="password">{t('auth.password')}</label>
          {!isRegister && (
            <button type="button" className="text-[13px] font-semibold text-primary hover:underline" onClick={() => navigate({ name: 'forgot-password' })}>
              {t('auth.forgotPassword')}
            </button>
          )}
        </div>
        <div className="relative">
          <Lock size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="password" className="input pl-10" type="password" autoComplete={isRegister ? 'new-password' : 'current-password'} placeholder={t('auth.passwordPlaceholder')} value={password} onChange={(e) => setPassword(e.target.value)} required minLength={8} maxLength={72} />
        </div>
        {error && <p className="mt-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
        <button className="btn-primary mt-6 w-full" type="submit" disabled={busy}>
          {busy ? <LoaderCircle className="spin" size={18} /> : <>{t(isRegister ? 'auth.createAccount' : 'auth.signIn')} <ArrowRight size={17} /></>}
        </button>
      </form>
      <p className="mt-6 text-center text-xs text-outline">{t('auth.terms')}</p>
    </AuthShell>
  )
}

/**
 * Màn hình 13 (forgot password). Backend hiện CHƯA có endpoint đặt lại mật
 * khẩu/OTP (xem api-specification.md) nên UI giữ đúng quy trình 3 bước của
 * Stitch nhưng không gọi API bịa; báo rõ trạng thái cho người dùng.
 */
export function ForgotPasswordPage({ navigate }: { navigate: Navigate }) {
  const { t } = useTranslation()
  const [email, setEmail] = useState('')
  const [submitted, setSubmitted] = useState(false)

  return (
    <AuthShell eyebrow={t('auth.forgotEyebrow')} headline={t('auth.forgotHeadline')} copy={t('auth.forgotCopy')}>
      <button className="mb-6 inline-flex items-center gap-2 text-sm font-semibold text-on-surface-variant hover:text-primary" onClick={() => navigate({ name: 'sign-in' })}>
        <ArrowLeft size={16} /> {t('auth.backToSignIn')}
      </button>
      <p className="eyebrow">{t('auth.forgotStepLabel')}</p>
      <h2 className="mt-2 text-[25px] leading-[30px] font-bold tracking-tight">{t('auth.forgotTitle')}</h2>
      <p className="mt-2 text-sm text-on-surface-variant">{t('auth.forgotSubtitle')}</p>

      <ol className="mt-6 grid gap-2 text-sm text-on-surface-variant">
        {[t('auth.forgotStep1'), t('auth.forgotStep2'), t('auth.forgotStep3')].map((step, i) => (
          <li key={step} className="flex items-center gap-3">
            <span className={`grid h-6 w-6 place-items-center rounded-full text-xs font-bold ${i === 0 ? 'bg-primary text-white' : 'bg-surface-container text-on-surface-variant'}`}>{i + 1}</span>
            {step}
          </li>
        ))}
      </ol>

      <form
        className="mt-7"
        onSubmit={(event) => {
          event.preventDefault()
          setSubmitted(true)
        }}
      >
        <label className="label" htmlFor="forgot-email">{t('auth.studentEmail')}</label>
        <div className="relative">
          <Mail size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="forgot-email" className="input pl-10" type="email" autoComplete="email" placeholder={t('auth.emailPlaceholder')} value={email} onChange={(e) => setEmail(e.target.value)} required maxLength={255} />
        </div>
        {submitted && (
          <p className="mt-4 rounded-md bg-warning-container px-4 py-3 text-sm text-warning" role="status">
            {t('auth.forgotNotSupported')}
          </p>
        )}
        <button className="btn-primary mt-6 w-full" type="submit">
          {t('auth.sendCode')} <ArrowRight size={17} />
        </button>
      </form>
      <p className="mt-6 text-center text-xs text-outline">{t('auth.otpValidity')}</p>
    </AuthShell>
  )
}
