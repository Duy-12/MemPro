import { useCallback, useEffect, useState } from 'react'
import {
  DndContext,
  PointerSensor,
  closestCenter,
  useSensor,
  useSensors,
  type DragEndEvent,
} from '@dnd-kit/core'
import { SortableContext, arrayMove, useSortable, verticalListSortingStrategy } from '@dnd-kit/sortable'
import { CSS } from '@dnd-kit/utilities'
import { Check, Crown, HeartCrack, GripVertical, LoaderCircle, Lock, Play, Star, Upload } from 'lucide-react'
import {
  errorMessage,
  getSkillTree,
  reorderSkillTree,
  type LessonNode,
  type SkillTree as SkillTreeData,
  type UnitTree,
} from '../api/client'
import { useTranslation } from 'react-i18next'
import { EmptyState, ErrorState, Loading, ProgressBar } from '../components/ui'
import i18n, { formatDate, formatNumber } from '../i18n'
import type { Navigate } from '../lib/nav'

/** Màn hình 03 · Course learning path — GET skill-tree + PATCH reorder (@dnd-kit). */
export default function SkillTree({ courseId, navigate }: { courseId: string; navigate: Navigate }) {
  const { t } = useTranslation()
  const [tree, setTree] = useState<SkillTreeData | null>(null)
  const [error, setError] = useState('')
  const [editing, setEditing] = useState(false)
  const [saving, setSaving] = useState(false)
  const [saveError, setSaveError] = useState('')
  const sensors = useSensors(useSensor(PointerSensor, { activationConstraint: { distance: 6 } }))

  const load = useCallback(() => {
    setError('')
    getSkillTree(courseId)
      .then(setTree)
      .catch((e) => setError(errorMessage(e, i18n.t('skillTree.loadFailed'))))
  }, [courseId])

  useEffect(load, [load])

  async function persist(next: SkillTreeData) {
    setTree(next)
    setSaving(true)
    setSaveError('')
    try {
      const saved = await reorderSkillTree(
        courseId,
        next.units.map((u) => ({ unitId: u.id, nodeIds: u.nodes.map((n) => n.id) })),
      )
      setTree(saved)
    } catch (e) {
      setSaveError(errorMessage(e, t('skillTree.saveOrderFailed')))
      load()
    } finally {
      setSaving(false)
    }
  }

  function onDragEnd(event: DragEndEvent) {
    if (!tree || saving) return
    const { active, over } = event
    if (!over || active.id === over.id) return
    const activeType = active.data.current?.type as string | undefined

    if (activeType === 'unit') {
      const from = tree.units.findIndex((u) => u.id === active.id)
      const to = tree.units.findIndex((u) => u.id === over.id)
      if (from < 0 || to < 0) return
      void persist({ ...tree, units: arrayMove(tree.units, from, to) })
      return
    }

    // Kéo node: tìm unit nguồn/đích (over có thể là node hoặc chính unit).
    const sourceUnit = tree.units.find((u) => u.nodes.some((n) => n.id === active.id))
    const targetUnit =
      tree.units.find((u) => u.id === over.id) ?? tree.units.find((u) => u.nodes.some((n) => n.id === over.id))
    if (!sourceUnit || !targetUnit) return
    const node = sourceUnit.nodes.find((n) => n.id === active.id)!
    const units = tree.units.map((u) => ({ ...u, nodes: u.nodes.filter((n) => n.id !== node.id) }))
    const target = units.find((u) => u.id === targetUnit.id)!
    const overIndex = target.nodes.findIndex((n) => n.id === over.id)
    target.nodes.splice(overIndex >= 0 ? overIndex : target.nodes.length, 0, node)
    void persist({ ...tree, units })
  }

  if (error) return <ErrorState message={error} onRetry={load} />
  if (!tree) return <Loading label={t('skillTree.loadingPath')} />

  const totalNodes = tree.units.reduce((sum, u) => sum + u.nodes.length, 0)
  const completed = tree.units.reduce((sum, u) => sum + u.nodes.filter((n) => n.status === 'COMPLETED').length, 0)

  return (
    <div className="enter mx-auto max-w-[820px]">
      <p className="eyebrow">{t('skillTree.eyebrow')}</p>
      <div className="mt-2 flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-[34px] leading-[40px] font-bold tracking-tight">
            {tree.title}
            {tree.courseCode ? <span className="text-on-surface-variant"> - {tree.courseCode}</span> : null}
          </h1>
          <p className="mt-1 text-sm text-on-surface-variant">{t('skillTree.subtitle')}</p>
        </div>
        <div className="flex gap-2">
          <button className="btn-secondary" onClick={() => navigate({ name: 'upload', courseId })}>
            <Upload size={16} /> {t('nav.uploadMaterial')}
          </button>
          {totalNodes > 0 && (
            <button className={editing ? 'btn-primary' : 'btn-secondary'} onClick={() => setEditing(!editing)} disabled={saving}>
              {saving ? <LoaderCircle className="spin" size={16} /> : <GripVertical size={16} />}
              {t(editing ? 'skillTree.doneEditing' : 'skillTree.editOrder')}
            </button>
          )}
        </div>
      </div>

      {totalNodes > 0 && (
        <div className="card mt-6 flex items-center gap-4 p-5">
          <div className="flex-1">
            <div className="mb-1.5 flex justify-between text-xs font-semibold text-on-surface-variant">
              <span>{t('skillTree.courseProgress')}</span>
              <span className="tabular-nums">{t('skillTree.progressSummary', { completed, total: totalNodes, percent: formatNumber(Math.round((completed / totalNodes) * 100)) })}</span>
            </div>
            <ProgressBar value={(completed / totalNodes) * 100} tone="success" />
          </div>
        </div>
      )}
      {saveError && <p className="mt-4 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{saveError}</p>}
      {editing && (
        <p className="mt-4 rounded-md bg-primary-container px-4 py-3 text-sm text-on-primary-container">
          {t('skillTree.editingHint')}
        </p>
      )}

      {tree.units.length === 0 ? (
        <div className="mt-8">
          <EmptyState
            title={t('skillTree.emptyTitle')}
            hint={t('skillTree.emptyHint')}
            action={
              <button className="btn-primary" onClick={() => navigate({ name: 'upload', courseId })}>
                <Upload size={16} /> {t('nav.uploadMaterial')}
              </button>
            }
          />
        </div>
      ) : (
        <DndContext sensors={sensors} collisionDetection={closestCenter} onDragEnd={onDragEnd}>
          <SortableContext items={tree.units.map((u) => u.id)} strategy={verticalListSortingStrategy}>
            <div className="mt-8 grid gap-10">
              {tree.units.map((unit, unitIndex) => (
                <UnitSection key={unit.id} unit={unit} unitIndex={unitIndex} editing={editing} navigate={navigate} />
              ))}
            </div>
          </SortableContext>
        </DndContext>
      )}
    </div>
  )
}

function UnitSection({ unit, unitIndex, editing, navigate }: { unit: UnitTree; unitIndex: number; editing: boolean; navigate: Navigate }) {
  const { t } = useTranslation()
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: unit.id,
    data: { type: 'unit' },
    disabled: !editing,
  })
  const mastered = unit.nodes.filter((n) => n.status === 'COMPLETED').length

  return (
    <section ref={setNodeRef} style={{ transform: CSS.Transform.toString(transform), transition, opacity: isDragging ? 0.6 : 1 }}>
      <header className="card flex items-center gap-3 bg-spotlight px-5 py-4 text-white">
        {editing && (
          <button className="cursor-grab touch-none text-white/60 hover:text-white" aria-label={t('skillTree.dragUnitAria')} {...attributes} {...listeners}>
            <GripVertical size={19} />
          </button>
        )}
        <div className="min-w-0 flex-1">
          <p className="text-[11px] font-bold tracking-[0.14em] text-primary-glow uppercase">{t('common.unitLabel', { index: unitIndex + 1 })}</p>
          <h2 className="truncate text-lg font-bold">{unit.title}</h2>
          {unit.description && <p className="truncate text-sm text-white/60">{unit.description}</p>}
        </div>
        <span className="pill bg-white/10 text-white tabular-nums">{t('skillTree.mastered', { mastered, total: unit.nodes.length })}</span>
      </header>

      <SortableContext items={unit.nodes.map((n) => n.id)} strategy={verticalListSortingStrategy}>
        <ol className="relative mt-2 grid">
          {unit.nodes.map((node, nodeIndex) => (
            <NodeRow key={node.id} node={node} offset={nodeIndex % 2 === 0 ? 0 : 56} editing={editing} navigate={navigate} />
          ))}
          {unit.nodes.length === 0 && <li className="py-6 text-center text-sm text-on-surface-variant">{t('skillTree.unitEmpty')}</li>}
        </ol>
      </SortableContext>
    </section>
  )
}

function NodeRow({ node, offset, editing, navigate }: { node: LessonNode; offset: number; editing: boolean; navigate: Navigate }) {
  const { t } = useTranslation()
  const { attributes, listeners, setNodeRef, transform, transition, isDragging } = useSortable({
    id: node.id,
    data: { type: 'node' },
    disabled: !editing,
  })
  const locked = node.status === 'LOCKED'
  const completedNode = node.status === 'COMPLETED'
  const playable = !locked && node.questionCount > 0

  const circle = node.isCracked
    ? 'bg-warning-bright text-white'
    : completedNode
      ? 'bg-success-bright text-white'
      : locked
        ? 'bg-surface-container text-outline'
        : 'bg-primary text-white'

  return (
    <li
      ref={setNodeRef}
      style={{ transform: CSS.Transform.toString(transform), transition, opacity: isDragging ? 0.6 : 1, marginLeft: offset }}
      className="flex items-center gap-4 py-3"
    >
      {editing && (
        <button className="cursor-grab touch-none text-outline hover:text-primary" aria-label={t('skillTree.dragNodeAria', { title: node.title })} {...attributes} {...listeners}>
          <GripVertical size={19} />
        </button>
      )}
      <button
        className={`node-3d grid h-[68px] w-[68px] shrink-0 place-items-center rounded-full ${circle} ${!locked && !completedNode ? 'node-active-ring' : ''}`}
        disabled={!playable || editing}
        onClick={() => navigate({ name: 'learn', nodeId: node.id })}
        aria-label={t(locked ? 'skillTree.nodeLockedAria' : 'skillTree.learnNodeAria', { title: node.title })}
        title={locked ? t('skillTree.unlockHint') : node.questionCount === 0 ? t('skillTree.noQuestionsTitle') : t('skillTree.learnNodeTitle', { title: node.title })}
      >
        {node.isBossNode ? <Crown size={28} /> : node.isCracked ? <HeartCrack size={27} /> : completedNode ? <Check size={28} strokeWidth={3} /> : locked ? <Lock size={24} /> : <Play size={26} className="fill-current" />}
      </button>
      <div className="min-w-0">
        <p className={`font-bold ${locked ? 'text-outline' : 'text-on-surface'}`}>
          {node.title}
          {node.isBossNode && <span className="pill ml-2 bg-warning-container text-warning">{t('common.unitBoss')}</span>}
          {node.isCracked && <span className="pill ml-2 bg-warning-container text-warning">{t('skillTree.needsReview')}</span>}
        </p>
        <p className="mt-0.5 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-on-surface-variant">
          <span>{t('common.questions', { count: node.questionCount })}</span>
          {completedNode && (
            <span className="inline-flex items-center gap-0.5 text-warning" aria-label={t('skillTree.masteryAria', { level: Math.min(5, Math.max(0, node.masteryLevel)) })}>
              {Array.from({ length: 5 }, (_, i) => (
                <Star key={i} size={13} className={i < node.masteryLevel ? 'fill-warning-bright text-warning-bright' : 'text-outline-strong'} />
              ))}
              <span className="ml-1 font-semibold text-on-surface-variant">{Math.min(5, Math.max(0, node.masteryLevel))}/5</span>
            </span>
          )}
          {node.nextReviewAt && completedNode && (
            <span>{t('skillTree.reviewOn', { date: formatDate(node.nextReviewAt) })}</span>
          )}
          {locked && <span>{t('skillTree.unlockHint')}</span>}
        </p>
      </div>
    </li>
  )
}
