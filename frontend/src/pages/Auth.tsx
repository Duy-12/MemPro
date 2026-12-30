import { useState, type FormEvent, type ReactNode } from 'react'
import { ArrowLeft, ArrowRight, CheckCircle2, FunctionSquare, GraduationCap, LoaderCircle, Lock, Mail, ShieldCheck, Sparkles, Trophy, User } from 'lucide-react'
import { authenticate, errorMessage, TOKEN_KEY } from '../api/client'
import type { Navigate } from '../lib/nav'

function AuthShell({ eyebrow, headline, copy, children }: { eyebrow: string; headline: ReactNode; copy: string; children: ReactNode }) {
  return (
    <main className="grid min-h-screen bg-surface lg:grid-cols-[1.05fr_1fr]">
      <section className="relative hidden flex-col justify-between overflow-hidden bg-spotlight p-12 text-white lg:flex">
        <div className="flex items-center gap-3">
          <span className="grid h-10 w-10 place-items-center rounded-lg bg-primary text-white">
            <GraduationCap size={22} />
          </span>
          <span>
            <span className="block text-[17px] leading-tight font-extrabold tracking-tight">EduPath AI</span>
            <span className="block text-[10px] font-bold tracking-[0.14em] text-white/60 uppercase">Study workspace</span>
          </span>
        </div>
        <div className="max-w-[520px]">
          <p className="text-xs font-bold tracking-[0.14em] text-primary-glow uppercase">{eyebrow}</p>
          <h1 className="mt-4 text-[34px] leading-[40px] font-bold tracking-tight">{headline}</h1>
          <p className="mt-4 text-[15px] leading-relaxed text-white/70">{copy}</p>
          <div className="mt-8 grid gap-3 text-sm">
            <p className="flex items-center gap-3"><Sparkles size={18} className="text-primary-glow" /> Tạo cây kỹ năng tự động từ PDF, DOCX, PPTX</p>
            <p className="flex items-center gap-3"><FunctionSquare size={18} className="text-primary-glow" /> Nhận diện công thức LaTeX, ôn tập SM-2</p>
            <p className="flex items-center gap-3"><ShieldCheck size={18} className="text-primary-glow" /> Hỗ trợ Ollama Local bảo mật, chấm Feynman bằng AI</p>
            <p className="flex items-center gap-3"><Trophy size={18} className="text-primary-glow" /> Chinh phục boss node cuối mỗi chương</p>
          </div>
        </div>
        <p className="flex items-center gap-2 text-sm text-white/60">
          <CheckCircle2 size={16} className="text-success-bright" /> Miễn phí cho sinh viên · Thiết lập trong 30 giây
        </p>
      </section>
      <section className="grid place-items-center p-5 lg:p-10">
        <div className="enter w-full max-w-[420px]">{children}</div>
      </section>
    </main>
  )
}

function ModeTabs({ active, navigate }: { active: 'sign-in' | 'sign-up'; navigate: Navigate }) {
  const tab = (selected: boolean) =>
    `flex-1 rounded-[8px] py-2.5 text-sm font-semibold transition duration-150 ${selected ? 'bg-white text-on-surface shadow-sm' : 'text-on-surface-variant'}`
  return (
    <div className="mb-7 flex gap-1 rounded-md bg-surface-low p-1" role="tablist">
      <button className={tab(active === 'sign-in')} onClick={() => navigate({ name: 'sign-in' })} role="tab" aria-selected={active === 'sign-in'}>
        Đăng nhập
      </button>
      <button className={tab(active === 'sign-up')} onClick={() => navigate({ name: 'sign-up' })} role="tab" aria-selected={active === 'sign-up'}>
        Đăng ký tài khoản
      </button>
    </div>
  )
}

/** Màn hình 11 (sign in) + 12 (sign up) — nối POST /auth/login|register. */
export function AuthPage({ mode, navigate, onAuthenticated }: { mode: 'sign-in' | 'sign-up'; navigate: Navigate; onAuthenticated: (email: string) => void }) {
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
      setError(errorMessage(requestError, isRegister ? 'Không tạo được tài khoản.' : 'Đăng nhập thất bại.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <AuthShell
      eyebrow={isRegister ? 'Khởi tạo không gian học tập' : 'Spaced repetition & Feynman AI'}
      headline={isRegister ? 'Xây dựng lộ trình học tập cá nhân hóa.' : 'Học sâu hơn, nhớ lâu hơn mỗi ngày.'}
      copy={
        isRegister
          ? 'Tạo tài khoản miễn phí để tải lên slide bài giảng, luyện tập flashcard SM-2 và nhận phản hồi Feynman tức thì.'
          : 'Biến giáo trình PDF và ghi chú bài giảng thành lộ trình kỹ năng tương tác, thẻ ghi nhớ SM-2 và bài tập chấm điểm bằng AI.'
      }
    >
      <ModeTabs active={mode} navigate={navigate} />
      <p className="eyebrow">{isRegister ? 'Tài khoản mới' : 'Chào mừng trở lại'}</p>
      <h2 className="mt-2 text-[25px] leading-[30px] font-bold tracking-tight">
        {isRegister ? 'Tạo tài khoản EduPath AI' : 'Đăng nhập vào EduPath AI'}
      </h2>
      <p className="mt-2 text-sm text-on-surface-variant">
        {isRegister ? 'Bắt đầu hành trình chinh phục các môn học đại học của bạn.' : 'Tiếp tục chuỗi học tập và hàng đợi ôn tập SM-2 của bạn.'}
      </p>
      <form onSubmit={submit} className="mt-7">
        {isRegister && (
          <>
            <label className="label" htmlFor="fullName">Họ và tên</label>
            <div className="relative mb-4">
              <User size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
              <input id="fullName" className="input pl-10" type="text" autoComplete="name" placeholder="Tên của bạn" value={fullName} onChange={(e) => setFullName(e.target.value)} required maxLength={150} />
            </div>
          </>
        )}
        <label className="label" htmlFor="email">Email sinh viên</label>
        <div className="relative mb-4">
          <Mail size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="email" className="input pl-10" type="email" autoComplete="email" placeholder="ban@student.edu.vn" value={email} onChange={(e) => setEmail(e.target.value)} required maxLength={255} />
        </div>
        <div className="flex items-baseline justify-between">
          <label className="label" htmlFor="password">Mật khẩu</label>
          {!isRegister && (
            <button type="button" className="text-[13px] font-semibold text-primary hover:underline" onClick={() => navigate({ name: 'forgot-password' })}>
              Quên mật khẩu?
            </button>
          )}
        </div>
        <div className="relative">
          <Lock size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="password" className="input pl-10" type="password" autoComplete={isRegister ? 'new-password' : 'current-password'} placeholder="Tối thiểu 8 ký tự" value={password} onChange={(e) => setPassword(e.target.value)} required minLength={8} maxLength={72} />
        </div>
        {error && <p className="mt-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
        <button className="btn-primary mt-6 w-full" type="submit" disabled={busy}>
          {busy ? <LoaderCircle className="spin" size={18} /> : <>{isRegister ? 'Tạo tài khoản' : 'Đăng nhập'} <ArrowRight size={17} /></>}
        </button>
      </form>
      <p className="mt-6 text-center text-xs text-outline">Bằng cách tiếp tục, bạn đồng ý sử dụng EduPath AI có trách nhiệm.</p>
    </AuthShell>
  )
}

/**
 * Màn hình 13 (forgot password). Backend hiện CHƯA có endpoint đặt lại mật
 * khẩu/OTP (xem api-specification.md) nên UI giữ đúng quy trình 3 bước của
 * Stitch nhưng không gọi API bịa; báo rõ trạng thái cho người dùng.
 */
export function ForgotPasswordPage({ navigate }: { navigate: Navigate }) {
  const [email, setEmail] = useState('')
  const [submitted, setSubmitted] = useState(false)

  return (
    <AuthShell
      eyebrow="Khôi phục tài khoản"
      headline="Lấy lại quyền truy cập nhanh chóng."
      copy="Toàn bộ lộ trình môn học, chuỗi ngày ôn tập và dữ liệu thẻ ghi nhớ SM-2 của bạn vẫn được bảo toàn an toàn."
    >
      <button className="mb-6 inline-flex items-center gap-2 text-sm font-semibold text-on-surface-variant hover:text-primary" onClick={() => navigate({ name: 'sign-in' })}>
        <ArrowLeft size={16} /> Quay lại đăng nhập
      </button>
      <p className="eyebrow">Bước 1 / 3 · Xác minh email</p>
      <h2 className="mt-2 text-[25px] leading-[30px] font-bold tracking-tight">Quên mật khẩu?</h2>
      <p className="mt-2 text-sm text-on-surface-variant">Nhập email đã đăng ký để nhận mã xác thực 6 chữ số.</p>

      <ol className="mt-6 grid gap-2 text-sm text-on-surface-variant">
        {['Xác nhận email sinh viên đã đăng ký', 'Nhập mã OTP 6 chữ số từ hộp thư', 'Đặt mật khẩu mới và tiếp tục học'].map((step, i) => (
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
        <label className="label" htmlFor="forgot-email">Email sinh viên</label>
        <div className="relative">
          <Mail size={17} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
          <input id="forgot-email" className="input pl-10" type="email" autoComplete="email" placeholder="ban@student.edu.vn" value={email} onChange={(e) => setEmail(e.target.value)} required maxLength={255} />
        </div>
        {submitted && (
          <p className="mt-4 rounded-md bg-warning-container px-4 py-3 text-sm text-warning" role="status">
            Tính năng gửi mã OTP đặt lại mật khẩu chưa được backend hỗ trợ trong bản hiện tại nên chưa có email nào được gửi.
            Vui lòng đăng nhập bằng mật khẩu hiện tại hoặc liên hệ quản trị viên để được hỗ trợ khôi phục tài khoản.
          </p>
        )}
        <button className="btn-primary mt-6 w-full" type="submit">
          Gửi mã xác nhận <ArrowRight size={17} />
        </button>
      </form>
      <p className="mt-6 text-center text-xs text-outline">Mã OTP hiệu lực trong 10 phút khi tính năng được kích hoạt.</p>
    </AuthShell>
  )
}
