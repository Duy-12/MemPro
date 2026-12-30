import { useCallback, useEffect, useMemo, useState } from 'react'
import {
  ArrowRight,
  CheckCircle2,
  Crown,
  Flame,
  HeartCrack,
  LoaderCircle,
  RefreshCw,
  RotateCcw,
  Trophy,
  X,
  XCircle,
  Zap,
} from 'lucide-react'
import {
  completeSession,
  errorMessage,
  mcqChoices,
  startSession,
  submitAttempt,
  type AttemptResult,
  type CompleteResult,
  type LearningSession,
  type Question,
} from '../api/client'
import Markdown from '../components/Markdown'
import { ErrorState, Hearts, Loading, ProgressBar } from '../components/ui'
import type { Navigate } from '../lib/nav'

const TYPE_LABEL: Record<Question['questionType'], string> = {
  FLASHCARD: 'Flashcard · Recall the concept',
  MCQ: 'Multiple choice · Pick the correct answer',
  CLOZE: 'Fill in the blanks · Complete the statement',
  FEYNMAN_SHORT: 'Feynman mode · Explain in your own words',
}

/**
 * Màn hình 05–10: phiên học 5 tim đủ 4 loại câu hỏi.
 * POST /nodes/{id}/sessions, /sessions/{id}/attempts, /sessions/{id}/complete.
 * Chỉ hoàn thành được khi pass toàn bộ câu hỏi (rule backend Gói 3).
 */
export default function Learn({ nodeId, navigate }: { nodeId: string; navigate: Navigate }) {
  const [session, setSession] = useState<LearningSession | null>(null)
  const [error, setError] = useState('')
  const [passed, setPassed] = useState<Set<string>>(new Set())
  const [currentId, setCurrentId] = useState<string | null>(null)
  const [hearts, setHearts] = useState(5)
  const [xp, setXp] = useState(0)
  const [feedback, setFeedback] = useState<AttemptResult | null>(null)
  const [busy, setBusy] = useState(false)
  // Boolean riêng: summary có thể null mà phiên vẫn FAILED_OUT_OF_HEARTS,
  // không dùng failedSummary làm điều kiện render (sẽ kẹt phiên khi null).
  const [failed, setFailed] = useState(false)
  const [failedSummary, setFailedSummary] = useState<string | null>(null)
  const [completed, setCompleted] = useState<CompleteResult | null>(null)

  const start = useCallback(() => {
    setError('')
    setFeedback(null)
    setFailed(false)
    setFailedSummary(null)
    setCompleted(null)
    setPassed(new Set())
    startSession(nodeId)
      .then((s) => {
        setSession(s)
        setHearts(s.heartsRemaining)
        setXp(s.xpEarned)
        setCurrentId(s.questions[0]?.id ?? null)
        if (s.status === 'FAILED_OUT_OF_HEARTS') {
          setFailed(true)
          setFailedSummary(s.summaryMarkdown ?? null)
        }
      })
      .catch((e) => setError(errorMessage(e, 'Không mở được phiên học.')))
  }, [nodeId])

  useEffect(start, [start])

  const questions = useMemo(() => session?.questions ?? [], [session])
  const current = questions.find((q) => q.id === currentId) ?? null
  const allPassed = questions.length > 0 && passed.size >= questions.length
  const currentNumber = current ? questions.findIndex((q) => q.id === current.id) + 1 : 0

  async function answer(userResponse: string) {
    if (!session || !current || busy) return
    setBusy(true)
    setError('')
    try {
      const result = await submitAttempt(session.sessionId, current.id, userResponse)
      setHearts(result.heartsRemaining)
      setXp(result.xpEarned)
      if (result.isPassed) {
        setPassed((prev) => new Set(prev).add(current.id))
      }
      setFeedback(result)
      if (result.sessionStatus === 'FAILED_OUT_OF_HEARTS') {
        setFailed(true)
        setFailedSummary(result.summaryMarkdown ?? session.summaryMarkdown ?? null)
      }
    } catch (e) {
      setError(errorMessage(e, 'Không gửi được câu trả lời.'))
    } finally {
      setBusy(false)
    }
  }

  function next() {
    setFeedback(null)
    const remaining = questions.filter((q) => !passed.has(q.id))
    if (remaining.length === 0) return
    const afterCurrent = remaining.find((q) => questions.indexOf(q) > questions.findIndex((x) => x.id === currentId))
    setCurrentId((afterCurrent ?? remaining[0]).id)
  }

  async function finish() {
    if (!session || busy) return
    setBusy(true)
    setError('')
    try {
      setCompleted(await completeSession(session.sessionId))
    } catch (e) {
      setError(errorMessage(e, 'Chưa thể hoàn thành phiên học.'))
    } finally {
      setBusy(false)
    }
  }

  if (error && !session) {
    return (
      <Shell onClose={() => navigate({ name: 'dashboard' })}>
        <ErrorState message={error} onRetry={start} />
      </Shell>
    )
  }
  if (!session) {
    return (
      <Shell onClose={() => navigate({ name: 'dashboard' })}>
        <Loading label="Đang mở phiên học…" />
      </Shell>
    )
  }

  const backToPath = () => navigate({ name: 'skill-tree', courseId: session.courseId })

  return (
    <Shell
      onClose={backToPath}
      title={session.nodeTitle}
      isBoss={session.isBossNode}
      progress={questions.length ? (passed.size / questions.length) * 100 : 0}
      counter={completed || failed ? undefined : `${Math.min(currentNumber, questions.length)} / ${questions.length}`}
      hearts={hearts}
    >
      {completed ? (
        <CompletedView result={completed} nodeTitle={session.nodeTitle} onBack={backToPath} />
      ) : failed ? (
        <OutOfHeartsView summary={failedSummary} onRetry={start} onBack={backToPath} />
      ) : allPassed && !feedback ? (
        <div className="card enter mx-auto max-w-[640px] p-8 text-center">
          <span className="mx-auto grid h-16 w-16 place-items-center rounded-full bg-success-container text-success">
            <Trophy size={30} />
          </span>
          <h2 className="mt-4 text-[25px] font-bold">Đã pass toàn bộ {questions.length} câu hỏi!</h2>
          <p className="mt-2 text-sm text-on-surface-variant">
            Bạn còn {hearts} tim và đã kiếm {xp} XP trong phiên này. Hoàn thành để cập nhật lịch ôn SM-2 và mở khóa node tiếp theo.
          </p>
          {error && <p className="mt-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
          <button className="btn-primary mt-6" onClick={finish} disabled={busy}>
            {busy ? <LoaderCircle className="spin" size={17} /> : <CheckCircle2 size={17} />} Hoàn thành bài học
          </button>
        </div>
      ) : current ? (
        <div className="mx-auto max-w-[760px]">
          <p className="eyebrow">
            {String(currentNumber).padStart(2, '0')} / {TYPE_LABEL[current.questionType]} · Cấp độ {current.difficultyLevel}
          </p>
          <div key={current.id} className="enter mt-4">
            {current.questionType === 'FLASHCARD' && (
              <Flashcard key={current.id} question={current} disabled={busy || feedback !== null} onRate={(remembered) => void answer(remembered ? 'REMEMBERED' : 'AGAIN')} />
            )}
            {current.questionType === 'MCQ' && (
              <Mcq key={current.id} question={current} disabled={busy || feedback !== null} onAnswer={(choice) => void answer(choice)} />
            )}
            {current.questionType === 'CLOZE' && (
              <Cloze key={current.id} question={current} disabled={busy || feedback !== null} onAnswer={(text) => void answer(text)} />
            )}
            {current.questionType === 'FEYNMAN_SHORT' && (
              <Feynman key={current.id} question={current} disabled={busy || feedback !== null} busy={busy} onAnswer={(text) => void answer(text)} />
            )}
          </div>

          {busy && current.questionType !== 'FEYNMAN_SHORT' && (
            <p className="mt-5 flex items-center gap-2 text-sm text-on-surface-variant">
              <LoaderCircle className="spin text-primary" size={17} /> Đang chấm…
            </p>
          )}
          {error && <p className="mt-5 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}

          {feedback && (
            <FeedbackPanel
              feedback={feedback}
              isFeynman={current.questionType === 'FEYNMAN_SHORT'}
              allPassedNow={passed.size >= questions.length}
              onNext={next}
            />
          )}
        </div>
      ) : (
        <ErrorState message="Node này chưa có câu hỏi nào để học." onRetry={backToPath} />
      )}
    </Shell>
  )
}

function Shell({
  children,
  onClose,
  title,
  isBoss,
  progress,
  counter,
  hearts,
}: {
  children: React.ReactNode
  onClose: () => void
  title?: string
  isBoss?: boolean
  progress?: number
  counter?: string
  hearts?: number
}) {
  return (
    <div className="min-h-screen bg-surface">
      <header className="sticky top-0 z-20 border-b border-outline-variant bg-white">
        <div className="mx-auto flex h-[88px] max-w-[980px] items-center gap-4 px-5">
          <button onClick={onClose} aria-label="Đóng phiên học" className="rounded-md p-2 text-on-surface-variant hover:bg-surface-low hover:text-on-surface">
            <X size={22} />
          </button>
          <div className="min-w-0 flex-1">
            <p className="flex items-center gap-2 truncate text-sm font-bold">
              {title ?? 'Phiên học'}
              {isBoss && (
                <span className="pill bg-warning-container text-warning">
                  <Crown size={13} /> Boss
                </span>
              )}
            </p>
            {progress !== undefined && (
              <div className="mt-2">
                <ProgressBar value={progress} tone="success" />
              </div>
            )}
          </div>
          {counter && <span className="text-sm font-bold text-on-surface-variant tabular-nums">{counter}</span>}
          {hearts !== undefined && <Hearts remaining={hearts} />}
        </div>
      </header>
      <main className="mx-auto max-w-[980px] px-5 py-10">{children}</main>
    </div>
  )
}

/** Màn hình 05 + 06: flashcard mặt trước/sau, tự đánh giá Again/Hard/Good/Easy. */
function Flashcard({ question, disabled, onRate }: { question: Question; disabled: boolean; onRate: (remembered: boolean) => void }) {
  const [flipped, setFlipped] = useState(false)
  return (
    <div>
      <p className="text-sm text-on-surface-variant">Try to answer from memory before revealing the definition.</p>
      <div className="flip-scene mt-5">
        <div className={`flip-inner ${flipped ? 'flipped' : ''}`}>
          <div className="flip-face card grid min-h-[300px] place-items-center p-8 text-center shadow-[6px_6px_0_0_var(--color-surface-container)]">
            <div>
              <p className="eyebrow">Front / Term</p>
              <Markdown className="mt-4 text-lg font-semibold">{question.promptMarkdown}</Markdown>
            </div>
          </div>
          <div className="flip-face flip-back card grid min-h-[300px] place-items-center border-primary-border bg-primary-container/40 p-8 text-center">
            <div>
              <p className="eyebrow">Back / Definition</p>
              <Markdown className="mt-4">{question.flashcardBack ?? '—'}</Markdown>
            </div>
          </div>
        </div>
      </div>
      {!flipped ? (
        <button className="btn-primary mt-6 w-full sm:w-auto" onClick={() => setFlipped(true)} disabled={disabled}>
          <RefreshCw size={16} /> Reveal answer
        </button>
      ) : (
        <div className="mt-6">
          <p className="text-sm font-bold">How well did you remember? · SM-2 rating</p>
          <div className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-4">
            <button className="btn-danger flex-col !py-3" disabled={disabled} onClick={() => onRate(false)}>
              Again <span className="text-xs font-medium opacity-75">&lt; 1 min</span>
            </button>
            <button className="btn-secondary flex-col !py-3" disabled={disabled} onClick={() => onRate(true)}>
              Hard <span className="text-xs font-medium text-on-surface-variant">&lt; 6 min</span>
            </button>
            <button className="btn-secondary flex-col !py-3" disabled={disabled} onClick={() => onRate(true)}>
              Good <span className="text-xs font-medium text-on-surface-variant">1 day</span>
            </button>
            <button className="btn-primary flex-col !py-3" disabled={disabled} onClick={() => onRate(true)}>
              Easy <span className="text-xs font-medium opacity-80">4 days</span>
            </button>
          </div>
          <button className="mt-3 text-sm font-semibold text-on-surface-variant hover:text-primary" onClick={() => setFlipped(false)}>
            Flip to front
          </button>
        </div>
      )}
    </div>
  )
}

/** Màn hình 07: trắc nghiệm 4 lựa chọn. */
function Mcq({ question, disabled, onAnswer }: { question: Question; disabled: boolean; onAnswer: (choice: string) => void }) {
  const [selected, setSelected] = useState<string | null>(null)
  const choices = mcqChoices(question)
  return (
    <div>
      <div className="card p-6">
        <Markdown className="text-base font-medium">{question.promptMarkdown}</Markdown>
      </div>
      {choices.length === 0 ? (
        <p className="mt-5 rounded-md bg-warning-container px-4 py-3 text-sm text-warning">
          Câu hỏi này thiếu dữ liệu lựa chọn (optionsJson.choices) nên không thể trả lời.
        </p>
      ) : (
        <div className="mt-5 grid gap-2.5" role="radiogroup" aria-label="Lựa chọn đáp án">
          {choices.map((choice, i) => (
            <button
              key={`${choice}-${i}`}
              role="radio"
              aria-checked={selected === choice}
              disabled={disabled}
              onClick={() => setSelected(choice)}
              className={`card flex items-center gap-3.5 px-5 py-4 text-left transition duration-150 ${
                selected === choice ? 'border-primary bg-primary-container ring-4 ring-primary/10' : 'hover:border-primary-border'
              }`}
            >
              <span className={`grid h-8 w-8 shrink-0 place-items-center rounded-full text-sm font-bold ${selected === choice ? 'bg-primary text-white' : 'bg-surface-low text-on-surface-variant'}`}>
                {String.fromCharCode(65 + i)}
              </span>
              <Markdown>{choice}</Markdown>
            </button>
          ))}
        </div>
      )}
      <button className="btn-primary mt-6" disabled={disabled || !selected} onClick={() => selected && onAnswer(selected)}>
        Check answer <ArrowRight size={16} />
      </button>
    </div>
  )
}

/** Màn hình 08: điền khuyết. */
function Cloze({ question, disabled, onAnswer }: { question: Question; disabled: boolean; onAnswer: (text: string) => void }) {
  const [text, setText] = useState('')
  return (
    <div>
      <p className="text-sm text-on-surface-variant">Recall the key term to complete the statement.</p>
      <div className="card mt-5 p-6">
        <p className="eyebrow mb-3">Theory check</p>
        <Markdown className="text-base font-medium">{question.promptMarkdown}</Markdown>
      </div>
      <label className="label mt-6" htmlFor="cloze-answer">Đáp án của bạn</label>
      <input
        id="cloze-answer"
        className="input"
        value={text}
        onChange={(e) => setText(e.target.value)}
        disabled={disabled}
        placeholder="Nhập thuật ngữ còn thiếu…"
        onKeyDown={(e) => {
          if (e.key === 'Enter' && text.trim()) onAnswer(text.trim())
        }}
      />
      <button className="btn-primary mt-5" disabled={disabled || !text.trim()} onClick={() => onAnswer(text.trim())}>
        Check answer <ArrowRight size={16} />
      </button>
    </div>
  )
}

/** Màn hình 09: Feynman — giải thích bằng lời của mình, AI chấm >= 75%. */
function Feynman({
  question,
  disabled,
  busy,
  onAnswer,
}: {
  question: Question
  disabled: boolean
  busy: boolean
  onAnswer: (text: string) => void
}) {
  const [text, setText] = useState('')
  return (
    <div>
      <p className="text-sm text-on-surface-variant">Teach the idea to someone who has never studied this topic.</p>
      <div className="card mt-5 p-6">
        <Markdown className="text-base font-medium">{question.promptMarkdown}</Markdown>
      </div>
      <label className="label mt-6" htmlFor="feynman-answer">Lời giải thích của bạn</label>
      <textarea
        id="feynman-answer"
        className="input"
        rows={7}
        value={text}
        onChange={(e) => setText(e.target.value)}
        disabled={disabled}
        placeholder="Giải thích khái niệm bằng ngôn ngữ của chính bạn, kèm ví dụ nếu có…"
      />
      <p className="mt-2 text-xs text-on-surface-variant">
        AI chấm theo ý chính, đạt khi ≥ 75%. {text.trim().length} ký tự.
      </p>
      <button className="btn-primary mt-4" disabled={disabled || text.trim().length < 10} onClick={() => onAnswer(text.trim())}>
        {busy ? <LoaderCircle className="spin" size={16} /> : null}
        {busy ? 'AI đang chấm…' : 'Gửi cho AI chấm'}
      </button>
    </div>
  )
}

function FeedbackPanel({
  feedback,
  isFeynman,
  allPassedNow,
  onNext,
}: {
  feedback: AttemptResult
  isFeynman: boolean
  allPassedNow: boolean
  onNext: () => void
}) {
  const passed = feedback.isPassed
  return (
    <section className={`enter mt-7 rounded-xl border p-6 ${passed ? 'border-success-bright/40 bg-success-container' : 'border-error-bright/30 bg-error-container'}`} role="status">
      <p className={`flex items-center gap-2 text-base font-bold ${passed ? 'text-success' : 'text-error'}`}>
        {passed ? <CheckCircle2 size={21} /> : <XCircle size={21} />}
        {isFeynman
          ? passed
            ? 'Passed (≥ 75%) · Concept understood'
            : 'Chưa đạt 75% ý chính — bổ sung phần còn thiếu rồi thử lại'
          : passed
            ? 'Chính xác!'
            : 'Chưa đúng — xem đáp án và thử lại câu này sau'}
      </p>

      {feedback.aiFeedbackCorrect && (
        <div className="mt-4">
          <p className="text-sm font-bold text-success">What you got right</p>
          <Markdown className="mt-1">{feedback.aiFeedbackCorrect}</Markdown>
        </div>
      )}
      {feedback.aiFeedbackMissing && (
        <div className="mt-4">
          <p className="text-sm font-bold text-warning">Ý cốt lõi còn thiếu / nhầm</p>
          <Markdown className="mt-1">{feedback.aiFeedbackMissing}</Markdown>
        </div>
      )}
      {!passed && feedback.correctAnswer && !isFeynman && (
        <p className="mt-3 text-sm">
          Đáp án đúng: <Markdown className="inline font-semibold">{feedback.correctAnswer}</Markdown>
        </p>
      )}
      {feedback.explanationMarkdown && (
        <div className="mt-3">
          <Markdown>{feedback.explanationMarkdown}</Markdown>
        </div>
      )}
      <button className="btn-primary mt-5" onClick={onNext}>
        {allPassedNow ? 'Tiếp tục' : passed ? 'Câu tiếp theo' : 'Thử câu khác'} <ArrowRight size={16} />
      </button>
    </section>
  )
}

/** Màn hình 10: hết tim — bắt buộc đọc summary_markdown trước khi thi lại. */
function OutOfHeartsView({ summary, onRetry, onBack }: { summary: string | null; onRetry: () => void; onBack: () => void }) {
  return (
    <div className="enter mx-auto max-w-[680px]">
      <div className="card border-error-bright/30 p-8 text-center">
        <span className="mx-auto grid h-16 w-16 place-items-center rounded-full bg-error-container text-error">
          <HeartCrack size={30} />
        </span>
        <h2 className="mt-4 text-[25px] font-bold">Out of Hearts (0/5)</h2>
        <p className="mt-2 text-sm text-on-surface-variant">Review the theory summary before retrying this lesson.</p>
      </div>
      <section className="card mt-5 p-6">
        <p className="eyebrow">Theory summary</p>
        {summary ? (
          <Markdown className="mt-3">{summary}</Markdown>
        ) : (
          <p className="mt-3 text-sm text-on-surface-variant">
            Node này chưa có tóm tắt lý thuyết để hiển thị. Bạn vẫn có thể thi lại ngay, hoặc quay về Learning path để ôn các node trước rồi thử lại.
          </p>
        )}
      </section>
      <div className="mt-6 flex flex-wrap justify-center gap-2">
        <button className="btn-secondary" onClick={onBack}>Về Learning path</button>
        <button className="btn-primary" onClick={onRetry}>
          <RotateCcw size={16} /> Đã đọc xong, thi lại
        </button>
      </div>
    </div>
  )
}

function CompletedView({ result, nodeTitle, onBack }: { result: CompleteResult; nodeTitle: string; onBack: () => void }) {
  return (
    <div className="card enter mx-auto max-w-[640px] p-8 text-center">
      <span className="mx-auto grid h-16 w-16 place-items-center rounded-full bg-warning-container text-warning">
        <Trophy size={30} />
      </span>
      <h2 className="mt-4 text-[25px] font-bold">Hoàn thành: {nodeTitle}</h2>
      <div className="mt-6 grid grid-cols-3 gap-3 text-center">
        <div className="rounded-lg bg-primary-container p-4">
          <Zap size={20} className="mx-auto text-primary" />
          <p className="mt-1 text-lg font-extrabold tabular-nums">+{result.xpEarned} XP</p>
          <p className="text-xs text-on-surface-variant">Tổng {result.totalXp} XP</p>
        </div>
        <div className="rounded-lg bg-warning-container p-4">
          <Flame size={20} className="mx-auto text-warning" />
          <p className="mt-1 text-lg font-extrabold tabular-nums">{result.currentStreak} ngày</p>
          <p className="text-xs text-on-surface-variant">Chuỗi học tập</p>
        </div>
        <div className="rounded-lg bg-success-container p-4">
          <CheckCircle2 size={20} className="mx-auto text-success" />
          <p className="mt-1 text-lg font-extrabold tabular-nums">{Math.min(5, Math.max(0, result.masteryLevel))}/5</p>
          <p className="text-xs text-on-surface-variant">Mastery</p>
        </div>
      </div>
      {result.nextReviewAt && (
        <p className="mt-5 text-sm text-on-surface-variant">
          Lịch ôn SM-2 tiếp theo: <strong className="text-on-surface">{new Date(result.nextReviewAt).toLocaleDateString('vi-VN')}</strong>
          {result.unlockedNodeId ? ' · Đã mở khóa node tiếp theo!' : ''}
        </p>
      )}
      <button className="btn-primary mt-6" onClick={onBack}>
        Về Learning path <ArrowRight size={16} />
      </button>
    </div>
  )
}
