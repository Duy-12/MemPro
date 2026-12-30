import { useEffect, useRef, useState } from 'react'
import { CheckCircle2, CloudUpload, FileText, LoaderCircle, Route as RouteIcon, X } from 'lucide-react'
import {
  errorMessage,
  getSkillTree,
  streamIngestion,
  uploadDocument,
  type IngestionMode,
  type IngestionProgress,
  type SkillTree,
} from '../api/client'
import { Trans, useTranslation } from 'react-i18next'
import { ErrorState, Loading, ProgressBar } from '../components/ui'
import { formatNumber } from '../i18n'
import type { Navigate } from '../lib/nav'

const ACCEPT = '.pdf,.docx,.pptx,.png,.jpg,.jpeg,.bmp,.gif,.tif,.tiff'

/** Màn hình 02 · Upload material — POST /courses/{id}/documents + SSE stream. */
export default function Upload({ courseId, navigate }: { courseId: string; navigate: Navigate }) {
  const { t } = useTranslation()
  const [tree, setTree] = useState<SkillTree | null>(null)
  const [loadError, setLoadError] = useState('')
  const [file, setFile] = useState<File | null>(null)
  const [mode, setMode] = useState<IngestionMode>('APPEND_NEW_UNITS')
  const [targetUnitId, setTargetUnitId] = useState('')
  const [dragging, setDragging] = useState(false)
  const [progress, setProgress] = useState<IngestionProgress | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  // Tài liệu đã upload nhưng chưa xác nhận terminal: cho phép kiểm tra lại
  // trạng thái (reconnect SSE/poll) mà không upload file lần nữa.
  const [pendingDoc, setPendingDoc] = useState<{ documentId: string; streamUrl: string } | null>(null)
  const inputRef = useRef<HTMLInputElement>(null)
  const abortRef = useRef<AbortController | null>(null)

  useEffect(() => {
    getSkillTree(courseId)
      .then((t) => {
        setTree(t)
        if (t.units.length > 0) setTargetUnitId(t.units[0].id)
      })
      .catch((e) => setLoadError(errorMessage(e, t('upload.loadFailed'))))
    return () => abortRef.current?.abort()
  }, [courseId])

  async function submit() {
    if (!file) return
    if (mode === 'MERGE_INTO_UNIT' && !targetUnitId) {
      setError(t('upload.chooseTargetError'))
      return
    }
    setBusy(true)
    setError('')
    setProgress(null)
    setPendingDoc(null)
    try {
      const uploaded = await uploadDocument(courseId, file, mode, targetUnitId || undefined)
      setProgress({ documentId: uploaded.documentId, status: 'PENDING', progress: 0, message: t('upload.receivedMessage') })
      const doc = { documentId: uploaded.documentId, streamUrl: uploaded.streamUrl }
      setPendingDoc(doc)
      await watch(doc)
    } catch (e) {
      if ((e as Error).name !== 'AbortError') setError(errorMessage(e, t('upload.uploadFailed')))
    } finally {
      setBusy(false)
    }
  }

  // streamIngestion chỉ resolve ở trạng thái terminal; throw nghĩa là chưa
  // xác nhận được trạng thái -> giữ pendingDoc để bấm kiểm tra lại.
  async function watch(doc: { documentId: string; streamUrl: string }) {
    abortRef.current?.abort()
    const controller = new AbortController()
    abortRef.current = controller
    await streamIngestion(doc.streamUrl, doc.documentId, setProgress, controller.signal)
    setPendingDoc(null)
  }

  async function recheck() {
    if (!pendingDoc || busy) return
    setBusy(true)
    setError('')
    try {
      await watch(pendingDoc)
    } catch (e) {
      if ((e as Error).name !== 'AbortError') setError(errorMessage(e, t('upload.recheckFailed')))
    } finally {
      setBusy(false)
    }
  }

  if (loadError) return <ErrorState message={loadError} onRetry={() => window.location.reload()} />
  if (!tree) return <Loading label={t('upload.loadingCourse')} />

  const done = progress?.status === 'COMPLETED'
  const failed = progress?.status === 'FAILED'

  return (
    <div className="enter mx-auto max-w-[760px]">
      <p className="eyebrow">{t('upload.eyebrow')}</p>
      <div className="mt-2 flex items-start justify-between gap-4">
        <div>
          <h1 className="text-[34px] leading-[40px] font-bold tracking-tight">{t('nav.uploadMaterial')}</h1>
          <p className="mt-1 text-sm text-on-surface-variant">
            <Trans
              i18nKey={tree.courseCode ? 'upload.subtitleWithCode' : 'upload.subtitle'}
              values={{ title: tree.title, courseCode: tree.courseCode ?? '' }}
              components={{ strong: <strong className="text-on-surface" /> }}
            />
          </p>
        </div>
        <button className="rounded-md p-2 text-on-surface-variant hover:bg-surface-low" aria-label={t('common.close')} onClick={() => navigate({ name: 'skill-tree', courseId })}>
          <X size={20} />
        </button>
      </div>

      <div
        className={`card mt-8 flex flex-col items-center px-6 py-12 text-center transition duration-150 ${dragging ? 'border-primary bg-primary-container' : 'border-dashed'}`}
        onDragOver={(e) => {
          e.preventDefault()
          setDragging(true)
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={(e) => {
          e.preventDefault()
          setDragging(false)
          const dropped = e.dataTransfer.files[0]
          if (dropped) setFile(dropped)
        }}
      >
        <span className="grid h-14 w-14 place-items-center rounded-full bg-primary-container text-primary">
          <CloudUpload size={27} />
        </span>
        <p className="mt-4 text-base font-bold">{t('upload.dropHere')}</p>
        <p className="mt-1 text-sm text-on-surface-variant">{t('upload.fileTypes')}</p>
        <button className="btn-secondary mt-5" onClick={() => inputRef.current?.click()}>
          {t('upload.chooseFile')}
        </button>
        <input
          ref={inputRef}
          type="file"
          accept={ACCEPT}
          className="hidden"
          onChange={(e) => setFile(e.target.files?.[0] ?? null)}
        />
      </div>

      {file && (
        <div className="card mt-4 flex items-center gap-3 px-5 py-4">
          <FileText size={22} className="shrink-0 text-primary" />
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-semibold">{file.name}</p>
            <p className="text-xs text-on-surface-variant">{t('upload.fileReady', { size: formatNumber(file.size / 1024 / 1024, { minimumFractionDigits: 1, maximumFractionDigits: 1 }) })}</p>
          </div>
          <button className="rounded-md p-1.5 text-on-surface-variant hover:bg-surface-low" aria-label={t('upload.removeFile')} onClick={() => setFile(null)} disabled={busy}>
            <X size={17} />
          </button>
        </div>
      )}

      <fieldset className="mt-8">
        <legend className="text-base font-bold">{t('upload.modeLegend')}</legend>
        <div className="mt-3 grid gap-3 sm:grid-cols-2">
          <label className={`card cursor-pointer p-5 transition duration-150 ${mode === 'APPEND_NEW_UNITS' ? 'border-primary ring-4 ring-primary/10' : 'hover:border-primary-border'}`}>
            <input type="radio" name="ingestion-mode" className="sr-only" checked={mode === 'APPEND_NEW_UNITS'} onChange={() => setMode('APPEND_NEW_UNITS')} />
            <span className="block text-sm font-bold">{t('upload.appendTitle')}</span>
            <span className="mt-1 block text-sm text-on-surface-variant">{t('upload.appendHint')}</span>
          </label>
          <label className={`card p-5 transition duration-150 ${tree.units.length === 0 ? 'opacity-55' : 'cursor-pointer'} ${mode === 'MERGE_INTO_UNIT' ? 'border-primary ring-4 ring-primary/10' : 'hover:border-primary-border'}`}>
            <input type="radio" name="ingestion-mode" className="sr-only" checked={mode === 'MERGE_INTO_UNIT'} disabled={tree.units.length === 0} onChange={() => setMode('MERGE_INTO_UNIT')} />
            <span className="block text-sm font-bold">{t('upload.mergeTitle')}</span>
            <span className="mt-1 block text-sm text-on-surface-variant">
              {t(tree.units.length === 0 ? 'upload.mergeHintEmpty' : 'upload.mergeHint')}
            </span>
          </label>
        </div>
        {mode === 'MERGE_INTO_UNIT' && tree.units.length > 0 && (
          <div className="mt-4">
            <label className="label" htmlFor="target-unit">{t('upload.targetUnit')}</label>
            <select id="target-unit" className="input" value={targetUnitId} onChange={(e) => setTargetUnitId(e.target.value)}>
              {tree.units.map((unit, i) => (
                <option key={unit.id} value={unit.id}>
                  {t('common.unitOption', { index: i + 1, title: unit.title })}
                </option>
              ))}
            </select>
          </div>
        )}
      </fieldset>

      {progress && (
        <div className="card mt-8 p-5" role="status">
          <div className="flex items-center justify-between gap-3">
            <p className="flex items-center gap-2 text-sm font-bold">
              {done ? <CheckCircle2 size={18} className="text-success-bright" /> : failed ? <X size={18} className="text-error" /> : <LoaderCircle size={18} className="spin text-primary" />}
              {t(done ? 'upload.progressDone' : failed ? 'upload.progressFailed' : 'upload.progressProcessing')}
            </p>
            <span className="text-sm font-bold tabular-nums">{t('common.percent', { value: formatNumber(progress.progress) })}</span>
          </div>
          <div className="mt-3">
            <ProgressBar value={progress.progress} tone={done ? 'success' : failed ? 'warning' : 'primary'} />
          </div>
          <p className="mt-2 text-sm text-on-surface-variant">{progress.message}</p>
          {done && (
            <button className="btn-primary mt-4" onClick={() => navigate({ name: 'skill-tree', courseId })}>
              <RouteIcon size={16} /> {t('upload.viewPath')}
            </button>
          )}
        </div>
      )}

      {error && (
        <div className="mt-6 rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">
          <p>{error}</p>
          {pendingDoc && (
            <button className="btn-secondary mt-3" onClick={recheck} disabled={busy}>
              {busy ? <LoaderCircle className="spin" size={16} /> : null} {t('upload.recheckStatus')}
            </button>
          )}
        </div>
      )}

      <div className="mt-8 flex justify-end gap-2">
        <button className="btn-secondary" onClick={() => navigate({ name: 'skill-tree', courseId })} disabled={busy}>
          {t('common.cancel')}
        </button>
        <button className="btn-primary" onClick={submit} disabled={!file || busy}>
          {busy ? <LoaderCircle className="spin" size={17} /> : <CloudUpload size={17} />}
          {t(busy ? 'upload.processing' : 'upload.submit')}
        </button>
      </div>
    </div>
  )
}
