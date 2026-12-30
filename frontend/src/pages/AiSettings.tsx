import { useEffect, useState, type FormEvent } from 'react'
import { CheckCircle2, Cloud, Cpu, KeyRound, LoaderCircle } from 'lucide-react'
import {
  errorMessage,
  getAiSettings,
  updateAiSettings,
  type AiProvider,
  type AiSettings as AiSettingsData,
} from '../api/client'
import { ErrorState, Loading } from '../components/ui'

/** Màn hình 04 · AI provider settings — GET/PUT /users/me/ai-settings. */
export default function AiSettings() {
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
      .catch((e) => setError(errorMessage(e, 'Không tải được cấu hình AI.')))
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
      setError(errorMessage(e, 'Không lưu được cấu hình AI.'))
    } finally {
      setBusy(false)
    }
  }

  if (error && !settings) return <ErrorState message={error} onRetry={() => window.location.reload()} />
  if (!settings) return <Loading label="Đang tải cấu hình AI…" />

  const providerCard = (selected: boolean) =>
    `card cursor-pointer p-5 transition duration-150 ${selected ? 'border-primary ring-4 ring-primary/10' : 'hover:border-primary-border'}`

  return (
    <div className="enter mx-auto max-w-[820px]">
      <p className="eyebrow">Workspace preferences</p>
      <h1 className="mt-2 text-[34px] leading-[40px] font-bold tracking-tight">AI provider settings</h1>
      <p className="mt-1 text-sm text-on-surface-variant">
        Choose what powers lesson generation, math OCR, and Feynman feedback. API key được mã hóa phía server và không bao giờ hiển thị lại.
      </p>

      <form onSubmit={submit} className="mt-8 grid gap-6">
        <section className="card p-6">
          <h2 className="text-lg font-bold">Provider &amp; model — ôn tập / chấm Feynman</h2>
          <p className="mt-1 text-sm text-on-surface-variant">Select a provider for this workspace.</p>
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <label className={providerCard(provider === 'OLLAMA')}>
              <input type="radio" name="provider" className="sr-only" checked={provider === 'OLLAMA'} onChange={() => setProvider('OLLAMA')} />
              <Cpu size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">Local LLM</span>
              <span className="block text-sm text-on-surface-variant">Ollama · <span className="font-mono">{ollamaModel || 'qwen3:8b'}</span></span>
            </label>
            <label className={providerCard(provider === 'OPENAI_COMPATIBLE')}>
              <input type="radio" name="provider" className="sr-only" checked={provider === 'OPENAI_COMPATIBLE'} onChange={() => setProvider('OPENAI_COMPATIBLE')} />
              <Cloud size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">Cloud API</span>
              <span className="block text-sm text-on-surface-variant">Gemini / DeepSeek / OpenAI-compatible</span>
            </label>
          </div>

          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <div>
              <label className="label" htmlFor="ollama-model">Model Ollama</label>
              <input id="ollama-model" className="input font-mono" value={ollamaModel} onChange={(e) => setOllamaModel(e.target.value)} required placeholder="qwen3:8b" />
            </div>
            <div>
              <label className="label" htmlFor="cloud-model">Model Cloud</label>
              <input id="cloud-model" className="input font-mono" value={cloudModel} onChange={(e) => setCloudModel(e.target.value)} placeholder="gemini-2.5-flash" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="cloud-base-url">Cloud base URL (OpenAI-compatible)</label>
              <input id="cloud-base-url" className="input font-mono" type="url" value={cloudBaseUrl} onChange={(e) => setCloudBaseUrl(e.target.value)} placeholder="https://generativelanguage.googleapis.com/v1beta/openai" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="cloud-api-key">
                Cloud API key {settings.hasCloudApiKey && <span className="pill ml-1 bg-success-container text-success">Đã lưu</span>}
              </label>
              <div className="relative">
                <KeyRound size={16} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
                <input id="cloud-api-key" className="input pl-10 disabled:cursor-not-allowed disabled:opacity-60" type="password" autoComplete="off" value={cloudApiKey} disabled={clearCloudApiKey} onChange={(e) => setCloudApiKey(e.target.value)} placeholder={clearCloudApiKey ? 'Key đã lưu sẽ bị xóa khi lưu' : settings.hasCloudApiKey ? 'Để trống để giữ key đã lưu' : 'Nhập API key'} />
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
                  Xóa API key đã lưu
                </label>
              )}
            </div>
          </div>
        </section>

        <section className="card p-6">
          <h2 className="text-lg font-bold">Quét tài liệu &amp; Vision OCR</h2>
          <p className="mt-1 text-sm text-on-surface-variant">
            Dùng cho bóc tách PDF/ảnh và dựng Skill Tree. Để trống các trường Cloud để dùng cấu hình mặc định của server,
            hoặc chọn Ollama để chạy offline 100% (fallback Vision <span className="font-mono">qwen2.5vl:7b</span>).
          </p>
          <div className="mt-4 grid gap-3 sm:grid-cols-2">
            <label className={providerCard(ingestionProvider === 'OPENAI_COMPATIBLE')}>
              <input type="radio" name="ingestion-provider" className="sr-only" checked={ingestionProvider === 'OPENAI_COMPATIBLE'} onChange={() => setIngestionProvider('OPENAI_COMPATIBLE')} />
              <Cloud size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">Cloud API</span>
              <span className="block text-sm text-on-surface-variant">Gemini Vision OCR + Structured Output</span>
            </label>
            <label className={providerCard(ingestionProvider === 'OLLAMA')}>
              <input type="radio" name="ingestion-provider" className="sr-only" checked={ingestionProvider === 'OLLAMA'} onChange={() => setIngestionProvider('OLLAMA')} />
              <Cpu size={22} className="text-primary" />
              <span className="mt-2 block text-sm font-bold">Offline 100%</span>
              <span className="block text-sm text-on-surface-variant">Ollama · <span className="font-mono">qwen2.5vl:7b</span></span>
            </label>
          </div>
          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <label className="label" htmlFor="ingestion-base-url">Ingestion base URL</label>
              <input id="ingestion-base-url" className="input font-mono" type="url" value={ingestionBaseUrl} onChange={(e) => setIngestionBaseUrl(e.target.value)} placeholder="Để trống = mặc định của server" />
            </div>
            <div>
              <label className="label" htmlFor="ingestion-model">Model dựng Skill Tree</label>
              <input id="ingestion-model" className="input font-mono" value={ingestionModel} onChange={(e) => setIngestionModel(e.target.value)} placeholder="gemini-2.5-flash" />
            </div>
            <div>
              <label className="label" htmlFor="ingestion-vision-model">Model Vision OCR</label>
              <input id="ingestion-vision-model" className="input font-mono" value={ingestionVisionModel} onChange={(e) => setIngestionVisionModel(e.target.value)} placeholder="qwen2.5vl:7b" />
            </div>
            <div className="sm:col-span-2">
              <label className="label" htmlFor="ingestion-api-key">
                Ingestion API key {settings.hasIngestionAiApiKey && <span className="pill ml-1 bg-success-container text-success">Đã lưu</span>}
              </label>
              <div className="relative">
                <KeyRound size={16} className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-outline" />
                <input id="ingestion-api-key" className="input pl-10 disabled:cursor-not-allowed disabled:opacity-60" type="password" autoComplete="off" value={ingestionApiKey} disabled={clearIngestionApiKey} onChange={(e) => setIngestionApiKey(e.target.value)} placeholder={clearIngestionApiKey ? 'Key đã lưu sẽ bị xóa khi lưu' : settings.hasIngestionAiApiKey ? 'Để trống để giữ key đã lưu' : 'Để trống = dùng key mặc định của server'} />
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
                  Xóa API key đã lưu
                </label>
              )}
            </div>
          </div>
        </section>

        {error && <p className="rounded-md bg-error-container px-4 py-3 text-sm text-error" role="alert">{error}</p>}
        {saved && (
          <p className="flex items-center gap-2 rounded-md bg-success-container px-4 py-3 text-sm font-semibold text-success" role="status">
            <CheckCircle2 size={17} /> Đã lưu cấu hình AI.
          </p>
        )}
        <div className="flex justify-end">
          <button type="submit" className="btn-primary" disabled={busy}>
            {busy ? <LoaderCircle className="spin" size={17} /> : null} Lưu cài đặt
          </button>
        </div>
      </form>
    </div>
  )
}
