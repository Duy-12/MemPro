import { useEffect, useState, type FormEvent } from 'react'
import { CheckCircle2, Cloud, Cpu, KeyRound, LoaderCircle } from 'lucide-react'
import {
  errorMessage,
  getAiSettings,
  updateAiSettings,
  type AiProvider,
  type AiSettings as AiSettingsData,
} from '../api/client'
import { Trans, useTranslation } from 'react-i18next'
import { ErrorState, Loading } from '../components/ui'
import i18n from '../i18n'

/** Màn hình 04 · AI provider settings — GET/PUT /users/me/ai-settings. */
export default function AiSettings() {
  const { t } = useTranslation()
  const [settings, setSettings] = useState<AiSettingsData | null>(null)
  const [error, setError] = useState('')
  const [saved, setSaved] = useState(false)
  const [busy, setBusy] = useState(false)

  const [provider, setProvider] = useState<AiProvider>('OLLAMA')
  const [ollamaModel, setOllamaModel] = useState('qwen3:8b')
  const [cloudBaseUrl, setCloudBaseUrl] = useState('')
  const [cloudModel, setCloudModel] = useState('')
  const [cloudApiKey, setCloudApiKey] = useState('')
  const [clearCloudApiKey, setClearCloudApiKey] = useState(false)
  const [ingestionProvider, setIngestionProvider] = useState<AiProvider>('OPENAI_COMPATIBLE')
  const [ingestionBaseUrl, setIngestionBaseUrl] = useState('')
  const [ingestionModel, setIngestionModel] = useState('')
  const [ingestionVisionModel, setIngestionVisionModel] = useState('')
  const [ingestionApiKey, setIngestionApiKey] = useState('')
  const [clearIngestionApiKey, setClearIngestionApiKey] = useState(false)

  function apply(data: AiSettingsData) {
    setSettings(data)
    setProvider(data.preferredAiProvider)
    setOllamaModel(data.ollamaModel)
    setCloudBaseUrl(data.cloudBaseUrl ?? '')
    setCloudModel(data.cloudModel ?? '')
    setIngestionProvider(data.ingestionAiProvider)
    setIngestionBaseUrl(data.ingestionAiBaseUrl ?? '')
    setIngestionModel(data.ingestionAiModel ?? '')
    setIngestionVisionModel(data.ingestionVisionModel ?? '')
    setCloudApiKey('')
    setIngestionApiKey('')
    setClearCloudApiKey(false)
    setClearIngestionApiKey(false)
  }

  useEffect(() => {
    getAiSettings()
      .then(apply)
      .catch((e) => setError(errorMessage(e, i18n.t('aiSettings.loadFailed'))))
  }, [])

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    setSaved(false)
    try {
      // Semantics backend (AiSettingsService): field null/thiếu = giữ giá trị
      // cũ, chuỗi rỗng "" -> trimToNull -> xóa thật. Vì vậy field text gửi
      // nguyên giá trị đã trim (kể cả "") để xóa trắng trên UI là xóa trên DB.
      // Riêng API key: để trống = giữ key cũ, chỉ xóa qua cờ clear*; khi đã
      // tick clear thì không gửi key mới (ô nhập bị disable, backend ưu tiên clear).
      const updated = await updateAiSettings({
        preferredAiProvider: provider,
        ollamaModel: ollamaModel.trim(),
        cloudBaseUrl: cloudBaseUrl.trim(),
        cloudModel: cloudModel.trim(),
        cloudApiKey: clearCloudApiKey ? undefined : cloudApiKey.trim() || undefined,
        clearCloudApiKey,
        ingestionAiProvider: ingestionProvider,
        ingestionAiBaseUrl: ingestionBaseUrl.trim(),
        ingestionAiModel: ingestionModel.trim(),
        ingestionVisionModel: ingestionVisionModel.trim(),
        ingestionAiApiKey: clearIngestionApiKey ? undefined : ingestionApiKey.trim() || undefined,
        clearIngestionAiApiKey: clearIngestionApiKey,
      })
      apply(updated)
      setSaved(true)
    } catch (e) {
      setError(errorMessage(e, t('aiSettings.saveFailed')))
    } finally {
      setBusy(false)
    }
  }

  if (error && !settings) return <ErrorState message={error} onRetry={() => window.location.reload()} />
  if (!settings) return <Loading label={t('aiSettings.loadingSettings')} />

  const providerCard = (selected: boolean) =>
    `card cursor-pointer p-5 transition duration-150 ${selected ? 'border-primary ring-4 ring-primary/10' : 'hover:border-primary-border'}`

  return (
    <div className="enter mx-auto max-w-[820px]">
      <p className="eyebrow">{t('aiSettings.eyebrow')}</p>
      <h1 className="mt-2 text-[34px] leading-[40px] font-bold tracking-tight">{t('aiSettings.title')}</h1>
      <p className="mt-1 text-sm text-on-surface-variant">
        {t('aiSettings.subtitle')}
      </p>

      <form onSubmit={submit} className="mt-8 grid gap-6">
        <section className="card p-6">
          <h2 className="text-lg font-bold">{t('aiSettings.providerSectionTitle')}</h2>
          <p className="mt-1 text-sm text-on-surface-variant">{t('aiSettings.providerSectionHint')}</p>
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <label className={providerCard(provider === 'OLLAMA')}>
              <input type="radio" name="provider" className="sr-only" checked={provider === 'OLLAMA'} onChange={() => setProvider('OLLAMA')} />
              <Cpu size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">{t('aiSettings.localLlm')}</span>
              <span className="block text-sm text-on-surface-variant">{t('aiSettings.ollamaWithModel', { model: ollamaModel || 'qwen3:8b' })}</span>
            </label>
            <label className={providerCard(provider === 'OPENAI_COMPATIBLE')}>
              <input type="radio" name="provider" className="sr-only" checked={provider === 'OPENAI_COMPATIBLE'} onChange={() => setProvider('OPENAI_COMPATIBLE')} />
              <Cloud size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">{t('aiSettings.cloudApi')}</span>
              <span className="block text-sm text-on-surface-variant">{t('aiSettings.cloudProviders')}</span>
            </label>
          </div>

          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <div>
              <label className="label" htmlFor="ollama-model">{t('aiSettings.ollamaModel')}</label>
              <input id="ollama-model" className="input font-mono" value={ollamaModel} onChange={(e) => setOllamaModel(e.target.value)} required placeholder="qwen3:8b" />
            </div>
            <div>
              <label className="label" htmlFor="cloud-model">{t('aiSettings.cloudModel')}</label>
              <input id="cloud-model" className="input font-mono" value={cloudModel} onChange={(e) => setCloudModel(e.target.value)} placeholder="gemini-2.5-flash" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="cloud-base-url">{t('aiSettings.cloudBaseUrl')}</label>
              <input id="cloud-base-url" className="input font-mono" type="url" value={cloudBaseUrl} onChange={(e) => setCloudBaseUrl(e.target.value)} placeholder="https://generativelanguage.googleapis.com/v1beta/openai" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="cloud-api-key">
                {t('aiSettings.cloudApiKey')} {settings.hasCloudApiKey && <span className="pill ml-1 bg-success-container text-success">{t('aiSettings.savedBadge')}</span>}
              </label>
              <div className="relative">
                <KeyRound size={16} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
                <input id="cloud-api-key" className="input pl-10 disabled:cursor-not-allowed disabled:opacity-60" type="password" autoComplete="off" value={cloudApiKey} disabled={clearCloudApiKey} onChange={(e) => setCloudApiKey(e.target.value)} placeholder={t(clearCloudApiKey ? 'aiSettings.keyWillBeDeleted' : settings.hasCloudApiKey ? 'aiSettings.keepSavedKey' : 'aiSettings.enterApiKey')} />
              </div>
              {settings.hasCloudApiKey && (
                <label className="mt-2 flex items-center gap-2 text-sm text-on-surface-variant">
                  <input
                    type="checkbox"
                    checked={clearCloudApiKey}
                    onChange={(e) => {
                      setClearCloudApiKey(e.target.checked)
                      if (e.target.checked) setCloudApiKey('')
                    }}
                  />
                  {t('aiSettings.deleteSavedKey')}
                </label>
              )}
            </div>
          </div>
        </section>

        <section className="card p-6">
          <h2 className="text-lg font-bold">{t('aiSettings.ingestionSectionTitle')}</h2>
          <p className="mt-1 text-sm text-on-surface-variant">
            <Trans i18nKey="aiSettings.ingestionSectionHint" components={{ code: <span className="font-mono" /> }} />
          </p>
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <label className={providerCard(ingestionProvider === 'OPENAI_COMPATIBLE')}>
              <input type="radio" name="ingestion-provider" className="sr-only" checked={ingestionProvider === 'OPENAI_COMPATIBLE'} onChange={() => setIngestionProvider('OPENAI_COMPATIBLE')} />
              <Cloud size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">{t('aiSettings.cloudApi')}</span>
              <span className="block text-sm text-on-surface-variant">{t('aiSettings.ingestionCloudHint')}</span>
            </label>
            <label className={providerCard(ingestionProvider === 'OLLAMA')}>
              <input type="radio" name="ingestion-provider" className="sr-only" checked={ingestionProvider === 'OLLAMA'} onChange={() => setIngestionProvider('OLLAMA')} />
              <Cpu size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">{t('aiSettings.offline')}</span>
              <span className="block text-sm text-on-surface-variant">{t('aiSettings.ollamaWithModel', { model: 'qwen2.5vl:7b' })}</span>
            </label>
          </div>
          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="label" htmlFor="ingestion-base-url">{t('aiSettings.ingestionBaseUrl')}</label>
              <input id="ingestion-base-url" className="input font-mono" type="url" value={ingestionBaseUrl} onChange={(e) => setIngestionBaseUrl(e.target.value)} placeholder={t('aiSettings.serverDefaultPlaceholder')} />
            </div>
            <div>
              <label className="label" htmlFor="ingestion-model">{t('aiSettings.skillTreeModel')}</label>
              <input id="ingestion-model" className="input font-mono" value={ingestionModel} onChange={(e) => setIngestionModel(e.target.value)} placeholder="gemini-2.5-flash" />
            </div>
            <div>
              <label className="label" htmlFor="ingestion-vision-model">{t('aiSettings.visionModel')}</label>
              <input id="ingestion-vision-model" className="input font-mono" value={ingestionVisionModel} onChange={(e) => setIngestionVisionModel(e.target.value)} placeholder="qwen2.5vl:7b" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="ingestion-api-key">
                {t('aiSettings.ingestionApiKey')} {settings.hasIngestionAiApiKey && <span className="pill ml-1 bg-success-container text-success">{t('aiSettings.savedBadge')}</span>}
              </label>
              <div className="relative">
                <KeyRound size={16} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
                <input id="ingestion-api-key" className="input pl-10 disabled:cursor-not-allowed disabled:opacity-60" type="password" autoComplete="off" value={ingestionApiKey} disabled={clearIngestionApiKey} onChange={(e) => setIngestionApiKey(e.target.value)} placeholder={t(clearIngestionApiKey ? 'aiSettings.keyWillBeDeleted' : settings.hasIngestionAiApiKey ? 'aiSettings.keepSavedKey' : 'aiSettings.ingestionKeyPlaceholder')} />
              </div>
              {settings.hasIngestionAiApiKey && (
                <label className="mt-2 flex items-center gap-2 text-sm text-on-surface-variant">
                  <input
                    type="checkbox"
                    checked={clearIngestionApiKey}
                    onChange={(e) => {
                      setClearIngestionApiKey(e.target.checked)
                      if (e.target.checked) setIngestionApiKey('')
                    }}
                  />
                  {t('aiSettings.deleteSavedKey')}
                </label>
              )}
            </div>
          </div>
        </section>

        {error && <p className="rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
        {saved && (
          <p className="flex items-center gap-2 rounded-md bg-success-container px-4 py-3 text-sm font-semibold text-success" role="status">
            <CheckCircle2 size={17} /> {t('aiSettings.savedMessage')}
          </p>
        )}
        <div className="flex justify-end">
          <button type="submit" className="btn-primary" disabled={busy}>
            {busy ? <LoaderCircle className="spin" size={17} /> : null} {t('aiSettings.saveSettings')}
          </button>
        </div>
      </form>
    </div>
  )
}
