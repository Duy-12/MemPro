import { useCallback, useEffect, useState } from 'react'
import { Crown, HeartCrack, Layers, Play } from 'lucide-react'
import { errorMessage, getSkillTree, listCourses, type LessonNode } from '../api/client'
import { useTranslation } from 'react-i18next'
import { EmptyState, ErrorState, Loading } from '../components/ui'
import i18n, { formatDate } from '../i18n'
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
  const { t } = useTranslation()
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
      .catch((e) => setError(errorMessage(e, i18n.t('review.loadFailed'))))
  }, [])

  useEffect(load, [load])

  return (
    <div className="enter">
      <p className="eyebrow">{t('review.eyebrow')}</p>
      <div className="mt-2 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-[34px] leading-[40px] font-bold tracking-tight">{t('nav.reviewQueue')}</h1>
          <p className="mt-1 text-sm text-on-surface-variant">
            {t('review.subtitle')}
          </p>
        </div>
        {due !== null && due.length > 0 && (
          <span className="pill bg-warning-container text-warning">
            <Layers size={14} /> {t('review.dueCount', { count: due.length })}
          </span>
        )}
      </div>

      <section className="mt-8">
        {error ? (
          <ErrorState message={error} onRetry={load} />
        ) : due === null ? (
          <Loading label={t('review.loading')} />
        ) : due.length === 0 ? (
          <EmptyState
            title={t('review.emptyTitle')}
            hint={t('review.emptyHint')}
            action={
              <button className="btn-primary" onClick={() => navigate({ name: 'dashboard' })}>
                {t('review.backToCourses')}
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
                          <Crown size={12} /> {t('common.boss')}
                        </span>
                      )}
                    </p>
                    <p className="mt-0.5 truncate text-sm text-on-surface-variant">
                      {t('review.meta', { course: courseTitle, unit: unitTitle, questionCount: node.questionCount, mastery: Math.min(5, Math.max(0, node.masteryLevel)) })}
                    </p>
                    <p className="mt-0.5 text-xs font-semibold text-warning">
                      {overdueDays > 0 && node.nextReviewAt
                        ? t('review.overdueDays', { count: overdueDays, date: formatDate(node.nextReviewAt) })
                        : node.nextReviewAt
                          ? t('review.dueToday', { date: formatDate(node.nextReviewAt) })
                          : t('review.dueTodayNoDate')}
                    </p>
                  </div>
                  <div className="flex shrink-0 gap-2">
                    <button
                      className="btn-secondary"
                      onClick={() => navigate({ name: 'skill-tree', courseId })}
                    >
                      {t('nav.learningPath')}
                    </button>
                    <button className="btn-primary" onClick={() => navigate({ name: 'learn', nodeId: node.id })}>
                      <Play size={16} /> {t('review.reviewNow')}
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
