import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { BookOpen, HeartCrack, Flame, LoaderCircle, Pencil, Plus, Route as RouteIcon, Trash2, Upload, X } from 'lucide-react'
import {
  createCourse,
  deleteCourse,
  errorMessage,
  listCourses,
  updateCourse,
  type CourseInput,
  type CourseSummary,
} from '../api/client'
import { EmptyState, ErrorState, Loading, ProgressBar } from '../components/ui'
import type { Navigate } from '../lib/nav'

/** Màn hình 01 · Course dashboard — GET/POST/PUT/DELETE /courses. */
export default function Dashboard({ navigate }: { navigate: Navigate }) {
  const [courses, setCourses] = useState<CourseSummary[] | null>(null)
  const [error, setError] = useState('')
  const [editing, setEditing] = useState<CourseSummary | 'new' | null>(null)
  const [deleting, setDeleting] = useState<CourseSummary | null>(null)

  const load = useCallback(() => {
    setError('')
    listCourses()
      .then(setCourses)
      .catch((e) => setError(errorMessage(e, 'Không tải được danh sách môn học.')))
  }, [])

  useEffect(load, [load])

  const reviewDue = courses?.reduce((sum, c) => sum + c.crackedNodeCount, 0) ?? 0
  const firstCourse = courses?.[0]

  return (
    <div className="enter">
      <p className="eyebrow">Your study workspace</p>
      <div className="mt-2 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-[34px] leading-[40px] font-bold tracking-tight">My courses</h1>
          <p className="mt-1 text-sm text-on-surface-variant">Pick up where you left off, or turn new material into a learning path.</p>
        </div>
        <div className="flex gap-2">
          <button className="btn-secondary" disabled={!firstCourse} onClick={() => firstCourse && navigate({ name: 'upload', courseId: firstCourse.id })}>
            <Upload size={17} /> Upload material
          </button>
          <button className="btn-primary" onClick={() => setEditing('new')}>
            <Plus size={17} /> New course
          </button>
        </div>
      </div>

      {reviewDue > 0 && (
        <section className="mt-8 overflow-hidden rounded-xl bg-spotlight p-6 text-white sm:p-8">
          <p className="text-xs font-bold tracking-[0.14em] text-primary-glow uppercase">Daily review / Spaced repetition</p>
          <h2 className="mt-2 text-[25px] leading-[30px] font-bold">A little practice goes a long way.</h2>
          <p className="mt-2 flex items-center gap-2 text-sm text-white/70">
            <Flame size={16} className="text-warning-bright" />
            {reviewDue} kỹ năng đã tới hạn ôn tập (node nứt). Strengthen what you&apos;ve already learned.
          </p>
          <button
            className="btn-primary mt-5"
            onClick={() => {
              const target = courses?.find((c) => c.crackedNodeCount > 0)
              if (target) navigate({ name: 'skill-tree', courseId: target.id })
            }}
          >
            Review due skills
          </button>
        </section>
      )}

      <section className="mt-8">
        {error ? (
          <ErrorState message={error} onRetry={load} />
        ) : courses === null ? (
          <Loading label="Đang tải môn học…" />
        ) : courses.length === 0 ? (
          <EmptyState
            title="Chưa có môn học nào"
            hint="Tạo môn học đầu tiên, rồi tải lên PDF/DOCX/PPTX để AI dựng Skill Tree cho bạn."
            action={
              <button className="btn-primary" onClick={() => setEditing('new')}>
                <Plus size={17} /> Tạo môn học
              </button>
            }
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2">
            {courses.map((course) => {
              const percent = course.nodeCount > 0 ? (course.completedNodeCount / course.nodeCount) * 100 : 0
              return (
                <article key={course.id} className="card flex flex-col p-5 transition duration-150 hover:border-primary-border">
                  <div className="flex items-start justify-between gap-3">
                    <span className="grid h-11 w-11 shrink-0 place-items-center rounded-lg bg-primary-container text-primary">
                      <BookOpen size={21} />
                    </span>
                    <div className="flex gap-1">
                      <button className="rounded-md p-2 text-on-surface-variant hover:bg-surface-low hover:text-primary" aria-label={`Sửa ${course.title}`} onClick={() => setEditing(course)}>
                        <Pencil size={16} />
                      </button>
                      <button className="rounded-md p-2 text-on-surface-variant hover:bg-error-container hover:text-error" aria-label={`Xóa ${course.title}`} onClick={() => setDeleting(course)}>
                        <Trash2 size={16} />
                      </button>
                    </div>
                  </div>
                  <h2 className="mt-4 text-lg leading-snug font-bold">{course.title}</h2>
                  {course.courseCode && <p className="mt-0.5 font-mono text-xs text-outline">{course.courseCode}</p>}
                  {course.description && <p className="mt-2 line-clamp-2 text-sm text-on-surface-variant">{course.description}</p>}
                  <div className="mt-4">
                    <div className="mb-1.5 flex justify-between text-xs font-semibold text-on-surface-variant">
                      <span>{course.completedNodeCount} / {course.nodeCount} node hoàn thành</span>
                      <span className="tabular-nums">{Math.round(percent)}%</span>
                    </div>
                    <ProgressBar value={percent} tone={percent === 100 ? 'success' : 'primary'} />
                  </div>
                  <p className="mt-3 flex flex-wrap gap-2 text-xs text-on-surface-variant">
                    <span className="pill bg-surface-low">{course.unitCount} chương</span>
                    {course.crackedNodeCount > 0 && (
                      <span className="pill bg-warning-container font-bold text-warning">
                        <HeartCrack size={13} /> {course.crackedNodeCount} node cần ôn lại
                      </span>
                    )}
                  </p>
                  <div className="mt-5 flex gap-2 pt-1 mt-auto">
                    <button className="btn-primary flex-1" onClick={() => navigate({ name: 'skill-tree', courseId: course.id })}>
                      <RouteIcon size={16} /> Learning path
                    </button>
                    <button className="btn-secondary" onClick={() => navigate({ name: 'upload', courseId: course.id })}>
                      <Upload size={16} /> Upload
                    </button>
                  </div>
                </article>
              )
            })}
          </div>
        )}
      </section>

      {editing && (
        <CourseDialog
          course={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null)
            load()
          }}
        />
      )}
      {deleting && (
        <DeleteDialog
          course={deleting}
          onClose={() => setDeleting(null)}
          onDeleted={() => {
            setDeleting(null)
            load()
          }}
        />
      )}
    </div>
  )
}

function Modal({ title, onClose, children }: { title: string; onClose: () => void; children: React.ReactNode }) {
  return (
    <div className="fixed inset-0 z-40 grid place-items-center bg-spotlight/50 p-4" role="dialog" aria-modal="true" aria-label={title}>
      <div className="enter card w-full max-w-[440px] rounded-xl p-6 shadow-xl">
        <div className="mb-5 flex items-center justify-between">
          <h2 className="text-lg font-bold">{title}</h2>
          <button onClick={onClose} aria-label="Đóng" className="rounded-md p-1.5 text-on-surface-variant hover:bg-surface-low">
            <X size={19} />
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}

function CourseDialog({ course, onClose, onSaved }: { course: CourseSummary | null; onClose: () => void; onSaved: () => void }) {
  const [title, setTitle] = useState(course?.title ?? '')
  const [courseCode, setCourseCode] = useState(course?.courseCode ?? '')
  const [description, setDescription] = useState(course?.description ?? '')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const input: CourseInput = {
      title: title.trim(),
      courseCode: courseCode.trim() || undefined,
      description: description.trim() || undefined,
    }
    try {
      if (course) await updateCourse(course.id, input)
      else await createCourse(input)
      onSaved()
    } catch (e) {
      setError(errorMessage(e, 'Không lưu được môn học.'))
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={course ? 'Chỉnh sửa môn học' : 'Tạo môn học mới'} onClose={onClose}>
      <form onSubmit={submit}>
        <label className="label" htmlFor="course-title">Tên môn học</label>
        <input id="course-title" className="input mb-4" value={title} onChange={(e) => setTitle(e.target.value)} required maxLength={200} placeholder="Ví dụ: Hệ điều hành" />
        <label className="label" htmlFor="course-code">Mã môn (không bắt buộc)</label>
        <input id="course-code" className="input mb-4" value={courseCode} onChange={(e) => setCourseCode(e.target.value)} maxLength={50} placeholder="Ví dụ: 841040" />
        <label className="label" htmlFor="course-desc">Mô tả</label>
        <textarea id="course-desc" className="input mb-4" rows={3} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Mục tiêu ôn tập của môn này…" />
        {error && <p className="mb-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
        <div className="flex justify-end gap-2">
          <button type="button" className="btn-secondary" onClick={onClose}>Hủy</button>
          <button type="submit" className="btn-primary" disabled={busy}>
            {busy ? <LoaderCircle className="spin" size={17} /> : course ? 'Lưu thay đổi' : 'Tạo môn học'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

function DeleteDialog({ course, onClose, onDeleted }: { course: CourseSummary; onClose: () => void; onDeleted: () => void }) {
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  return (
    <Modal title="Xóa môn học?" onClose={onClose}>
      <p className="text-sm text-on-surface-variant">
        Môn <strong className="text-on-surface">{course.title}</strong> cùng toàn bộ chương, node, câu hỏi và tiến độ học sẽ bị xóa vĩnh viễn.
      </p>
      {error && <p className="mt-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
      <div className="mt-6 flex justify-end gap-2">
        <button className="btn-secondary" onClick={onClose}>Giữ lại</button>
        <button
          className="btn-danger"
          disabled={busy}
          onClick={async () => {
            setBusy(true)
            setError('')
            try {
              await deleteCourse(course.id)
              onDeleted()
            } catch (e) {
              setError(errorMessage(e, 'Không xóa được môn học.'))
              setBusy(false)
            }
          }}
        >
          {busy ? <LoaderCircle className="spin" size={16} /> : <Trash2 size={16} />} Xóa vĩnh viễn
        </button>
      </div>
    </Modal>
  )
}
