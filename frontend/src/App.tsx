import { useCallback, useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import i18n from './i18n'
import { errorMessage, getCurrentUser, isUnauthorized, TOKEN_KEY, UNAUTHORIZED_EVENT } from './api/client'
import Layout from './components/Layout'
import { ErrorState, Loading } from './components/ui'
import { parseHash, routeToHash, type Navigate, type Route } from './lib/nav'
import AiSettings from './pages/AiSettings'
import { AuthPage, ForgotPasswordPage } from './pages/Auth'
import Dashboard from './pages/Dashboard'
import Learn from './pages/Learn'
import ReviewQueue from './pages/ReviewQueue'
import SkillTree from './pages/SkillTree'
import Upload from './pages/Upload'

const PUBLIC_ROUTES: Route['name'][] = ['sign-in', 'sign-up', 'forgot-password']

export default function App() {
  const { t } = useTranslation()
  const [route, setRoute] = useState<Route>(() => parseHash(window.location.hash))
  const [email, setEmail] = useState<string | null>(null)
  const [checkingAuth, setCheckingAuth] = useState(true)
  // Lỗi kiểm tra phiên không phải 401 (mạng/500): giữ token, hiện lỗi + thử lại.
  const [authError, setAuthError] = useState('')

  const navigate: Navigate = useCallback((next) => {
    window.location.hash = routeToHash(next)
  }, [])

  useEffect(() => {
    const onHashChange = () => setRoute(parseHash(window.location.hash))
    window.addEventListener('hashchange', onHashChange)
    return () => window.removeEventListener('hashchange', onHashChange)
  }, [])

  const checkAuth = useCallback(() => {
    if (!localStorage.getItem(TOKEN_KEY)) {
      setCheckingAuth(false)
      return
    }
    setCheckingAuth(true)
    setAuthError('')
    getCurrentUser()
      .then((user) => setEmail(user.email))
      .catch((e) => {
        if (isUnauthorized(e)) {
          // Đúng 401 mới xóa token (interceptor cũng đã xử lý + redirect).
          localStorage.removeItem(TOKEN_KEY)
          setEmail(null)
        } else {
          // Mạng/500: token có thể vẫn tốt, không đá user ra khỏi phiên.
          setAuthError(errorMessage(e, i18n.t('app.sessionCheckFailed')))
        }
      })
      .finally(() => setCheckingAuth(false))
  }, [])

  useEffect(checkAuth, [checkAuth])

  // 401 giữa phiên (axios interceptor / SSE): xóa state đăng nhập tại đây để
  // route guard không đẩy ngược từ sign-in về dashboard.
  useEffect(() => {
    const onUnauthorized = () => {
      setEmail(null)
      setAuthError('')
      setCheckingAuth(false)
      navigate({ name: 'sign-in' })
    }
    window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
  }, [navigate])

  // Route guard: chưa đăng nhập thì về sign-in, đã đăng nhập thì rời trang auth.
  useEffect(() => {
    if (checkingAuth || authError) return
    if (!email && !PUBLIC_ROUTES.includes(route.name)) navigate({ name: 'sign-in' })
    if (email && PUBLIC_ROUTES.includes(route.name)) navigate({ name: 'dashboard' })
  }, [checkingAuth, authError, email, route.name, navigate])

  function signOut() {
    localStorage.removeItem(TOKEN_KEY)
    setEmail(null)
    setAuthError('')
    navigate({ name: 'sign-in' })
  }

  if (checkingAuth) {
    return (
      <main className="grid min-h-screen place-items-center bg-surface">
        <Loading label={t('app.checkingSession')} />
      </main>
    )
  }

  if (authError && !email) {
    return (
      <main className="grid min-h-screen place-items-center bg-surface px-5">
        <div className="w-full max-w-[560px]">
          <ErrorState
            message={t('app.sessionKept', { error: authError })}
            onRetry={checkAuth}
          />
          <p className="mt-4 text-center">
            <button className="text-sm font-semibold text-on-surface-variant hover:text-primary" onClick={signOut}>
              {t('app.signInOtherAccount')}
            </button>
          </p>
        </div>
      </main>
    )
  }

  if (!email) {
    if (route.name === 'sign-up') return <AuthPage mode="sign-up" navigate={navigate} onAuthenticated={setEmail} />
    if (route.name === 'forgot-password') return <ForgotPasswordPage navigate={navigate} />
    return <AuthPage mode="sign-in" navigate={navigate} onAuthenticated={setEmail} />
  }

  // Phiên học dùng study header riêng (Stitch 05–10), không sidebar.
  if (route.name === 'learn') {
    return <Learn nodeId={route.nodeId} navigate={navigate} />
  }

  const breadcrumb =
    route.name === 'ai-settings'
      ? t('nav.aiSettings')
      : route.name === 'skill-tree'
        ? t('nav.learningPath')
        : route.name === 'upload'
          ? t('nav.uploadMaterial')
          : route.name === 'review-queue'
            ? t('nav.reviewQueue')
            : t('nav.myCourses')

  return (
    <Layout route={route} navigate={navigate} email={email} onSignOut={signOut} breadcrumb={breadcrumb}>
      {route.name === 'ai-settings' ? (
        <AiSettings />
      ) : route.name === 'skill-tree' ? (
        <SkillTree courseId={route.courseId} navigate={navigate} />
      ) : route.name === 'upload' ? (
        <Upload courseId={route.courseId} navigate={navigate} />
      ) : route.name === 'review-queue' ? (
        <ReviewQueue navigate={navigate} />
      ) : (
        <Dashboard navigate={navigate} />
      )}
    </Layout>
  )
}
