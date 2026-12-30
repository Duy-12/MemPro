import { useCallback, useEffect, useState } from 'react'
import { getCurrentUser, TOKEN_KEY } from './api/client'
import Layout from './components/Layout'
import { Loading } from './components/ui'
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
  const [route, setRoute] = useState<Route>(() => parseHash(window.location.hash))
  const [email, setEmail] = useState<string | null>(null)
  const [checkingAuth, setCheckingAuth] = useState(true)

  const navigate: Navigate = useCallback((next) => {
    window.location.hash = routeToHash(next)
  }, [])

  useEffect(() => {
    const onHashChange = () => setRoute(parseHash(window.location.hash))
    window.addEventListener('hashchange', onHashChange)
    return () => window.removeEventListener('hashchange', onHashChange)
  }, [])

  useEffect(() => {
    if (!localStorage.getItem(TOKEN_KEY)) {
      setCheckingAuth(false)
      return
    }
    getCurrentUser()
      .then((user) => setEmail(user.email))
      .catch(() => localStorage.removeItem(TOKEN_KEY))
      .finally(() => setCheckingAuth(false))
  }, [])

  // Route guard: chưa đăng nhập thì về sign-in, đã đăng nhập thì rời trang auth.
  useEffect(() => {
    if (checkingAuth) return
    if (!email && !PUBLIC_ROUTES.includes(route.name)) navigate({ name: 'sign-in' })
    if (email && PUBLIC_ROUTES.includes(route.name)) navigate({ name: 'dashboard' })
  }, [checkingAuth, email, route.name, navigate])

  function signOut() {
    localStorage.removeItem(TOKEN_KEY)
    setEmail(null)
    navigate({ name: 'sign-in' })
  }

  if (checkingAuth) {
    return (
      <main className="grid min-h-screen place-items-center bg-surface">
        <Loading label="Đang kiểm tra phiên đăng nhập…" />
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
      ? 'AI settings'
      : route.name === 'skill-tree'
        ? 'Learning path'
        : route.name === 'upload'
          ? 'Upload material'
          : route.name === 'review-queue'
            ? 'Review queue'
            : 'My courses'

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
