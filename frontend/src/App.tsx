import { useEffect, useState } from 'react'
import { ArrowRight, BookOpenCheck, BrainCircuit, LoaderCircle, Sparkles } from 'lucide-react'
import axios from 'axios'
import { authenticate, getCurrentUser } from './api/client'

type Mode = 'login' | 'register'

export default function App() {
  const [mode, setMode] = useState<Mode>('register')
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [userEmail, setUserEmail] = useState<string | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    if (!localStorage.getItem('edupath_access_token')) return
    getCurrentUser()
      .then((user) => setUserEmail(user.email))
      .catch(() => localStorage.removeItem('edupath_access_token'))
  }, [])

  async function submit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const result = await authenticate(mode, email, password, fullName)
      localStorage.setItem('edupath_access_token', result.accessToken)
      setUserEmail(result.email)
    } catch (requestError) {
      if (axios.isAxiosError<{ detail?: string }>(requestError)) {
        setError(requestError.response?.data?.detail ?? 'Không thể kết nối máy chủ. Vui lòng thử lại.')
      } else {
        setError('Đã xảy ra lỗi không mong muốn.')
      }
    } finally {
      setBusy(false)
    }
  }

  function signOut() {
    localStorage.removeItem('edupath_access_token')
    setUserEmail(null)
    setPassword('')
    setMode('login')
  }

  if (userEmail) {
    return (
      <main className="app-shell">
        <section className="welcome-card">
          <div className="brand-mark"><BookOpenCheck size={24} /></div>
          <span className="eyebrow">EDUPATH AI</span>
          <h1>Chào mừng bạn trở lại!</h1>
          <p className="welcome-email">{userEmail}</p>
          <p className="welcome-copy">Tài khoản đã sẵn sàng. Không gian môn học và lộ trình của bạn sẽ xuất hiện tại đây.</p>
          <button className="secondary-button" onClick={signOut}>Đăng xuất</button>
        </section>
      </main>
    )
  }

  return (
    <main className="app-shell">
      <section className="intro-panel">
        <a className="brand" href="/" aria-label="EduPath AI trang chủ">
          <span className="brand-mark"><BookOpenCheck size={23} /></span>
          <span>EduPath<span className="brand-ai"> AI</span></span>
        </a>
        <div className="intro-copy">
          <span className="eyebrow"><Sparkles size={14} /> HỌC CHỦ ĐỘNG, TIẾN BỘ MỖI NGÀY</span>
          <h1>Biến kiến thức<br />thành <span>năng lực</span></h1>
          <p>Tạo lộ trình học cá nhân từ chính tài liệu của bạn. Ôn tập đúng lúc, nhớ lâu hơn.</p>
        </div>
        <div className="feature-note">
          <span className="feature-icon"><BrainCircuit size={19} /></span>
          <div><strong>Học sâu cùng AI</strong><small>Chia nhỏ kiến thức thành chặng dễ chinh phục</small></div>
        </div>
        <span className="decor decor-one" />
        <span className="decor decor-two" />
      </section>

      <section className="form-panel">
        <div className="form-wrap">
          <span className="eyebrow mobile-brand">EDUPATH AI</span>
          <h2>{mode === 'register' ? 'Bắt đầu hành trình' : 'Chào mừng trở lại'}</h2>
          <p className="form-subtitle">{mode === 'register' ? 'Tạo tài khoản miễn phí để xây dựng lộ trình học.' : 'Đăng nhập để tiếp tục lộ trình của bạn.'}</p>
          <div className="mode-switch" role="tablist" aria-label="Chọn hình thức tài khoản">
            <button className={mode === 'register' ? 'active' : ''} onClick={() => { setMode('register'); setError('') }} role="tab" aria-selected={mode === 'register'}>Tạo tài khoản</button>
            <button className={mode === 'login' ? 'active' : ''} onClick={() => { setMode('login'); setError('') }} role="tab" aria-selected={mode === 'login'}>Đăng nhập</button>
          </div>
          <form onSubmit={submit}>
            {mode === 'register' && <>
              <label htmlFor="fullName">Họ và tên</label>
              <input id="fullName" type="text" autoComplete="name" placeholder="Tên của bạn" value={fullName} onChange={(event) => setFullName(event.target.value)} required maxLength={150} />
            </>}
            <label htmlFor="email">Email</label>
            <input id="email" type="email" autoComplete="email" placeholder="ban@example.com" value={email} onChange={(event) => setEmail(event.target.value)} required maxLength={255} />
            <label htmlFor="password">Mật khẩu</label>
            <input id="password" type="password" autoComplete={mode === 'register' ? 'new-password' : 'current-password'} placeholder="Tối thiểu 8 ký tự" value={password} onChange={(event) => setPassword(event.target.value)} required minLength={8} maxLength={72} />
            {error && <p className="form-error" role="alert">{error}</p>}
            <button className="primary-button" type="submit" disabled={busy}>
              {busy ? <LoaderCircle className="spin" size={18} /> : <>{mode === 'register' ? 'Tạo tài khoản' : 'Đăng nhập'} <ArrowRight size={17} /></>}
            </button>
          </form>
          <p className="form-footnote">Bằng cách tiếp tục, bạn đồng ý sử dụng EduPath AI có trách nhiệm.</p>
        </div>
      </section>
    </main>
  )
}
