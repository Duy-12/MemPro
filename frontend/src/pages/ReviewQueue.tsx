import { useCallback, useEffect, useState } from 'react'
import { Crown, HeartCrack, Layers, Play } from 'lucide-react'
import { errorMessage, getSkillTree, listCourses, type LessonNode } from '../api/client'
import { EmptyState, ErrorState, Loading } from '../components/ui'
import type { Navigate } from '../lib/nav'

interface DueNode {
  node: LessonNode
  courseId: string
  courseTitle: string
  unitTitle: string
}

/**
 * Hàng đợi ôn tập: node đã hoàn thành nhưng quá hạn nextReviewAt (isCracked)
 * trên mọi môn học, quá hạn lâu nhất lên đầu. Dữ liệu từ GET /courses
 * (crackedNodeCount) + GET /courses/{id}/skill-tree (isCracked/nextReviewAt).
 */
export default function ReviewQueue({ navigate }: { navigate: Navigate }) {
  const [due, setDue] = useState<DueNode[] | null>(null)
  const [error, setError] = useState('')

  const load = useCallback(() => {
    setError('')
    setDue(null)
    listCourses()
      .then(async (courses) => {
        const now = Date.now()
        const trees = await Promise.all(
          courses
            .filter((course) => course.crackedNodeCount > 0)
            .map((course) => getSkillTree(course.id)),
        )
        const items: DueNode[] = []
        for (const tree of trees) {
          for (const unit of tree.units) {
            for (const node of unit.nodes) {
              const overdue =
                node.isCracked ||
                (node.status === 'COMPLETED' && node.nextReviewAt !== null && Date.parse(node.nextReviewAt) <= now)
              if (overdue) {
                items.push({ node, courseId: tree.courseId, courseTitle: tree.title, unitTitle: unit.title })
              }
            }
          }
        }
        items.sort(
          (a, b) =>
            Date.parse(a.node.nextReviewAt ?? '9999-12-31') - Date.parse(b.node.nextReviewAt ?? '9999-12-31'),
        )
        setDue(items)
      })
      .catch((e) => setError(errorMessage(e, 'Không tải được hàng đợi ôn tập.')))
  }, [])

  useEffect(load, [load])

  return (
    <div className="enter">
      <p className="eyebrow">Spaced repetition</p>
      <div className="mt-2 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-[34px] leading-[40px] font-bold tracking-tight">Review queue</h1>
          <p className="mt-1 text-sm text-on-surface-variant">
            Các node đã tới hạn ôn theo lịch SM-2. Ôn lại để hàn gắn node nứt và giữ streak.
          </p>
        </div>
        {due !== null && due.length > 0 && (
          <span className="pill bg-warning-container text-warning">
            <Layers size={14} /> {due.length} node đến hạn
          </span>
        )}
      </div>

      <section className="mt-8">
        {error ? (
          <ErrorState message={error} onRetry={load} />
        ) : due === null ? (
          <Loading label="Đang tải hàng đợi ôn tập…" />
        ) : due.length === 0 ? (
          <EmptyState
            title="Chưa có node nào đến hạn ôn"
            hint="Khi một node đã hoàn thành vượt quá lịch ôn SM-2, nó sẽ xuất hiện ở đây để bạn hàn gắn."
            action={
              <button className="btn-primary" onClick={() => navigate({ name: 'dashboard' })}>
                Về My courses
              </button>
            }
          />
        ) : (
          <ul className="flex flex-col gap-3">
            {due.map(({ node, courseId, courseTitle, unitTitle }) => {
              const overdueDays = node.nextReviewAt
                ? Math.max(0, Math.floor((Date.now() - Date.parse(node.nextReviewAt)) / 86_400_000))
                : 0
              return (
                <li key={node.id} className="card flex flex-wrap items-center gap-4 px-5 py-4">
                  <span className="grid h-11 w-11 shrink-0 place-items-center rounded-full bg-warning-container text-warning">
                    <HeartCrack size={20} />
                  </span>
                  <div className="min-w-0 flex-1">
                    <p className="flex items-center gap-2 font-bold text-on-surface">
                      <span className="truncate">{node.title}</span>
                      {node.isBossNode && (
                        <span className="pill shrink-0 bg-primary-container text-on-primary-container">
                          <Crown size={12} /> Boss
                        </span>
                      )}
                    </p>
                    <p className="mt-0.5 truncate text-sm text-on-surface-variant">
                      {courseTitle} · {unitTitle} · {node.questionCount} câu hỏi · Mastery {Math.min(5, Math.max(0, node.masteryLevel))}/5
                    </p>
                    <p className="mt-0.5 text-xs font-semibold text-warning">
                      {overdueDays > 0 ? `Quá hạn ôn ${overdueDays} ngày` : 'Đến hạn ôn hôm nay'}
                      {node.nextReviewAt &&
                        ` · hạn ${new Date(node.nextReviewAt).toLocaleDateString('vi-VN')}`}
                    </p>
                  </div>
                  <div className="flex shrink-0 gap-2">
                    <button
                      className="btn-secondary"
                      onClick={() => navigate({ name: 'skill-tree', courseId })}
                    >
                      Learning path
                    </button>
                    <button className="btn-primary" onClick={() => navigate({ name: 'learn', nodeId: node.id })}>
                      <Play size={16} /> Ôn ngay
                    </button>
                  </div>
                </li>
              )
            })}
          </ul>
        )}
      </section>
    </div>
  )
}
