import axios from 'axios'
import i18n from '../i18n'

export const TOKEN_KEY = 'edupath_access_token'

export const api = axios.create({
  baseURL: '/api/v1',
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

/** App lắng nghe event này để xóa state đăng nhập (tránh route guard đá ngược). */
export const UNAUTHORIZED_EVENT = 'edupath:unauthorized'

const PUBLIC_HASHES = ['#/sign-in', '#/sign-up', '#/forgot-password']

/**
 * Token hết hạn/không còn hợp lệ: xóa token và đưa về sign-in đúng một lần.
 * Nếu đã ở trang public thì không đổi hash nữa (tránh vòng lặp redirect);
 * App nhận event để setEmail(null) nên guard không đẩy ngược về dashboard.
 */
export function handleUnauthorized(): void {
  localStorage.removeItem(TOKEN_KEY)
  window.dispatchEvent(new Event(UNAUTHORIZED_EVENT))
  if (!PUBLIC_HASHES.includes(window.location.hash)) {
    window.location.hash = '#/sign-in'
  }
}

api.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    if (axios.isAxiosError(error) && error.response?.status === 401) {
      // 401 của chính login/register là "sai thông tin đăng nhập", không phải
      // phiên hết hạn: để form auth tự hiển thị lỗi, không redirect.
      const url = error.config?.url ?? ''
      if (!url.includes('/auth/login') && !url.includes('/auth/register')) {
        handleUnauthorized()
      }
    }
    return Promise.reject(error)
  },
)

const HTTP_ERROR_KEYS = {
  400: 'errors.status400',
  401: 'errors.status401',
  403: 'errors.status403',
  404: 'errors.status404',
  409: 'errors.status409',
  413: 'errors.status413',
  429: 'errors.status429',
  500: 'errors.status500',
  502: 'errors.status502',
  503: 'errors.status503',
  504: 'errors.status504',
} as const

/**
 * Mã lỗi backend (field `code` trong ProblemDetail) -> key i18n errors.<code>.
 * Backend chưa gửi code thì errorMessage fallback message/status như cũ.
 */
const ERROR_CODE_KEYS = {
  VALIDATION_ERROR: 'errors.VALIDATION_ERROR',
  UNAUTHORIZED: 'errors.UNAUTHORIZED',
  FORBIDDEN: 'errors.FORBIDDEN',
  NOT_FOUND: 'errors.NOT_FOUND',
  CONFLICT: 'errors.CONFLICT',
  INTERNAL_ERROR: 'errors.INTERNAL_ERROR',
  INGESTION_CONTENT_FILTER: 'errors.INGESTION_CONTENT_FILTER',
  INGESTION_RATE_LIMIT: 'errors.INGESTION_RATE_LIMIT',
  INGESTION_AUTH: 'errors.INGESTION_AUTH',
  INGESTION_MODEL_NOT_FOUND: 'errors.INGESTION_MODEL_NOT_FOUND',
  INGESTION_CONNECTION: 'errors.INGESTION_CONNECTION',
  INGESTION_UNREADABLE_FILE: 'errors.INGESTION_UNREADABLE_FILE',
  INGESTION_TOO_LARGE: 'errors.INGESTION_TOO_LARGE',
  INGESTION_UNKNOWN: 'errors.INGESTION_UNKNOWN',
  INGESTION_QUEUE_FULL: 'errors.INGESTION_QUEUE_FULL',
  INVALID_CREDENTIALS: 'errors.INVALID_CREDENTIALS',
  EMAIL_ALREADY_EXISTS: 'errors.EMAIL_ALREADY_EXISTS',
  PAYLOAD_TOO_LARGE: 'errors.PAYLOAD_TOO_LARGE',
  SERVICE_UNAVAILABLE: 'errors.SERVICE_UNAVAILABLE',
} as const

export type BackendErrorCode = keyof typeof ERROR_CODE_KEYS

/** Dịch một mã lỗi backend sang ngôn ngữ hiện tại; code lạ/thiếu -> null. */
export function translateErrorCode(code: string | null | undefined): string | null {
  if (!code) return null
  const key = ERROR_CODE_KEYS[code as BackendErrorCode]
  return key ? i18n.t(key) : null
}

/**
 * document.errorMessage từ ingestion có thể kèm mã lỗi dạng tiền tố
 * (vd "INGESTION_RATE_LIMIT: ..." hoặc "[INGESTION_AUTH] ..."). Nhận diện
 * tiền tố là một mã đã biết thì dịch theo mã; không thì giữ nguyên message.
 */
export function translateDocumentError(message: string | null | undefined): string | null {
  if (!message) return null
  const match = /^\[?([A-Z][A-Z0-9_]+)\]?\s*[:\-–]?\s*/.exec(message)
  return translateErrorCode(match?.[1]) ?? message
}

/**
 * Lấy message lỗi từ ProblemDetail của Spring, ưu tiên field `code`
 * (dịch theo ngôn ngữ hiện tại), rồi detail/title của backend. Khi response
 * không phải JSON (vd trang HTML 413 của nginx) thì suy ra thông điệp từ
 * HTTP status, không hiển thị HTML thô và không che nguyên nhân bằng
 * fallback chung chung.
 */
export function errorMessage(error: unknown, fallback = i18n.t('errors.generic')): string {
  if (axios.isAxiosError<{ code?: string; detail?: string; title?: string }>(error)) {
    if (!error.response) return i18n.t('errors.network')
    const { status, data } = error.response
    const body = typeof data === 'object' && data !== null ? data : undefined
    const byCode = translateErrorCode(body?.code)
    if (byCode) return byCode
    const detail = body?.detail ?? body?.title
    if (detail) return detail
    const knownKey = HTTP_ERROR_KEYS[status as keyof typeof HTTP_ERROR_KEYS]
    return i18n.t('errors.withStatus', {
      message: knownKey ? i18n.t(knownKey) : fallback,
      status,
    })
  }
  // Lỗi plain Error do chính client ném (vd mất kết nối SSE) đã có message rõ ràng.
  if (error instanceof Error && error.message) return error.message
  return fallback
}

export function isUnauthorized(error: unknown): boolean {
  return axios.isAxiosError(error) && error.response?.status === 401
}

// ---------- Auth ----------
export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  email: string
}

export async function authenticate(
  mode: 'login' | 'register',
  email: string,
  password: string,
  fullName?: string,
): Promise<AuthResponse> {
  const response = await api.post<AuthResponse>(`/auth/${mode}`, {
    email,
    password,
    ...(mode === 'register' ? { fullName } : {}),
  })
  return response.data
}

export async function getCurrentUser(): Promise<{ email: string }> {
  const response = await api.get<{ email: string }>('/auth/me')
  return response.data
}

// ---------- AI settings ----------
export type AiProvider = 'OLLAMA' | 'OPENAI_COMPATIBLE'

export interface AiSettings {
  preferredAiProvider: AiProvider
  ollamaModel: string
  cloudBaseUrl: string | null
  cloudModel: string | null
  hasCloudApiKey: boolean
  ingestionAiProvider: AiProvider
  ingestionAiBaseUrl: string | null
  ingestionAiModel: string | null
  ingestionVisionModel: string | null
  hasIngestionAiApiKey: boolean
}

export interface AiSettingsUpdate {
  preferredAiProvider: AiProvider
  ollamaModel: string
  cloudBaseUrl?: string
  cloudModel?: string
  cloudApiKey?: string
  clearCloudApiKey?: boolean
  ingestionAiProvider?: AiProvider
  ingestionAiBaseUrl?: string
  ingestionAiModel?: string
  ingestionVisionModel?: string
  ingestionAiApiKey?: string
  clearIngestionAiApiKey?: boolean
}

export async function getAiSettings(): Promise<AiSettings> {
  return (await api.get<AiSettings>('/users/me/ai-settings')).data
}

export async function updateAiSettings(settings: AiSettingsUpdate): Promise<AiSettings> {
  return (await api.put<AiSettings>('/users/me/ai-settings', settings)).data
}

// ---------- Courses & Skill Tree ----------
export interface CourseSummary {
  id: string
  title: string
  courseCode: string | null
  description: string | null
  isPublic: boolean
  createdAt: string
  unitCount: number
  nodeCount: number
  completedNodeCount: number
  crackedNodeCount: number
}

export interface CourseInput {
  title: string
  courseCode?: string
  description?: string
}

export type NodeStatus = 'LOCKED' | 'UNLOCKED' | 'COMPLETED'

export interface LessonNode {
  id: string
  unitId: string
  prerequisiteNodeId: string | null
  title: string
  summaryMarkdown: string | null
  orderIndex: number
  isBossNode: boolean
  status: NodeStatus
  masteryLevel: number
  isCracked: boolean
  nextReviewAt: string | null
  questionCount: number
}

export interface UnitTree {
  id: string
  title: string
  description: string | null
  orderIndex: number
  nodes: LessonNode[]
}

export interface SkillTree {
  courseId: string
  title: string
  courseCode: string | null
  description: string | null
  units: UnitTree[]
}

export async function listCourses(): Promise<CourseSummary[]> {
  return (await api.get<CourseSummary[]>('/courses')).data
}
export async function createCourse(input: CourseInput): Promise<CourseSummary> {
  return (await api.post<CourseSummary>('/courses', input)).data
}
export async function updateCourse(courseId: string, input: CourseInput): Promise<CourseSummary> {
  return (await api.put<CourseSummary>(`/courses/${courseId}`, input)).data
}
export async function deleteCourse(courseId: string): Promise<void> {
  await api.delete(`/courses/${courseId}`)
}
export async function getSkillTree(courseId: string): Promise<SkillTree> {
  return (await api.get<SkillTree>(`/courses/${courseId}/skill-tree`)).data
}
export async function reorderSkillTree(
  courseId: string,
  units: { unitId: string; nodeIds: string[] }[],
): Promise<SkillTree> {
  return (await api.patch<SkillTree>(`/courses/${courseId}/skill-tree/reorder`, { units })).data
}

// ---------- Document ingestion ----------
export type IngestionMode = 'APPEND_NEW_UNITS' | 'MERGE_INTO_UNIT'

export interface DocumentUploadResponse {
  documentId: string
  status: string
  streamUrl: string
}

export interface IngestionProgress {
  documentId: string
  status: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED'
  progress: number
  message: string
  /** Mã lỗi backend (nếu có) để FE dịch message theo ngôn ngữ hiện tại. */
  code?: string | null
}

export async function uploadDocument(
  courseId: string,
  file: File,
  mode: IngestionMode,
  targetUnitId?: string,
): Promise<DocumentUploadResponse> {
  const form = new FormData()
  form.append('file', file)
  const params = new URLSearchParams({ ingestionMode: mode })
  if (mode === 'MERGE_INTO_UNIT' && targetUnitId) params.set('targetUnitId', targetUnitId)
  const response = await api.post<DocumentUploadResponse>(
    `/courses/${courseId}/documents?${params.toString()}`,
    form,
    { headers: { 'Content-Type': 'multipart/form-data' } },
  )
  return response.data
}

/** GET /documents/{documentId} — khớp DocumentStatusResponse của backend (không có progress). */
export interface DocumentStatus {
  documentId: string
  status: IngestionProgress['status']
  fileName: string
  fileType: string
  errorMessage: string | null
  createdAt: string
}

export async function getDocumentStatus(documentId: string, signal?: AbortSignal): Promise<DocumentStatus> {
  return (await api.get<DocumentStatus>(`/documents/${documentId}`, { signal })).data
}

const MAX_STREAM_RECONNECTS = 5

function isTerminal(status: IngestionProgress['status']): boolean {
  return status === 'COMPLETED' || status === 'FAILED'
}

function abortError(): Error {
  const error = new Error(i18n.t('errors.streamAborted'))
  error.name = 'AbortError'
  return error
}

// Nhận diện bằng name thay vì so message: message đổi theo ngôn ngữ hiện tại.
function unauthorizedStreamError(): Error {
  const error = new Error(i18n.t('errors.status401'))
  error.name = 'UnauthorizedStreamError'
  return error
}

function sleep(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve, reject) => {
    if (signal.aborted) {
      reject(abortError())
      return
    }
    const timer = setTimeout(() => {
      signal.removeEventListener('abort', onAbort)
      resolve()
    }, ms)
    const onAbort = () => {
      clearTimeout(timer)
      reject(abortError())
    }
    signal.addEventListener('abort', onAbort, { once: true })
  })
}

/**
 * SSE qua fetch streaming để gửi JWT bằng header (EventSource không hỗ trợ
 * header tùy chỉnh; không đưa token vào URL theo api-specification).
 *
 * Chỉ resolve khi nhận event terminal (COMPLETED/FAILED). Nếu luồng đứt giữa
 * chừng (proxy đóng, mạng chập, server restart) thì poll GET /documents/{id}
 * để biết trạng thái thật, rồi reconnect SSE với backoff, tối đa
 * MAX_STREAM_RECONNECTS lần — không để progress treo im lặng. Hết lượt mà tài
 * liệu vẫn chưa terminal thì throw lỗi rõ ràng để UI hiện nút kiểm tra lại
 * (không cần upload lại file). Abort (unmount) dừng ngay mọi vòng lặp.
 */
export async function streamIngestion(
  streamUrl: string,
  documentId: string,
  onProgress: (event: IngestionProgress) => void,
  signal: AbortSignal,
): Promise<void> {
  // Holder object: `last` chỉ được gán trong closure emit, để biến thường
  // TypeScript sẽ narrow thành null/never ở các điểm kiểm tra bên dưới.
  const state: { last: IngestionProgress | null } = { last: null }
  const emit = (event: IngestionProgress) => {
    const byCode = translateErrorCode(event.code)
    const localized =
      byCode !== null
        ? { ...event, message: byCode }
        : event.status === 'FAILED'
          ? { ...event, message: translateDocumentError(event.message) ?? event.message }
          : event
    state.last = localized
    onProgress(localized)
  }
  const reachedTerminal = () => state.last !== null && isTerminal(state.last.status)

  // Poll trạng thái thật từ DB; trả true nếu đã terminal (đã emit event tổng hợp).
  async function pollTerminal(): Promise<boolean> {
    try {
      const doc = await getDocumentStatus(documentId, signal)
      if (!isTerminal(doc.status)) return false
      emit({
        documentId: doc.documentId,
        status: doc.status,
        progress: 100,
        message:
          doc.status === 'COMPLETED'
            ? i18n.t('errors.streamCompleted')
            : (translateDocumentError(doc.errorMessage) ?? i18n.t('errors.ingestionFailed')),
      })
      return true
    } catch (e) {
      if (signal.aborted) throw abortError()
      // 401 đã được interceptor xử lý (xóa token + về sign-in); không reconnect nữa.
      if (isUnauthorized(e)) throw unauthorizedStreamError()
      return false
    }
  }

  for (let attempt = 0; ; attempt++) {
    if (signal.aborted) throw abortError()
    try {
      const token = localStorage.getItem(TOKEN_KEY)
      const response = await fetch(streamUrl, {
        headers: { Accept: 'text/event-stream', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        signal,
      })
      if (response.status === 401) {
        handleUnauthorized()
        throw unauthorizedStreamError()
      }
      if (!response.ok || !response.body) {
        throw new Error(i18n.t('errors.streamOpenFailed', { status: response.status }))
      }
      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      const handleRawEvent = (rawEvent: string) => {
        const data = rawEvent
          .split(/\r?\n/)
          .filter((line) => line.startsWith('data:'))
          .map((line) => line.slice(5).trim())
          .join('\n')
        if (!data) return
        try {
          emit(JSON.parse(data) as IngestionProgress)
        } catch {
          // Bỏ qua event không phải JSON (heartbeat/comment).
        }
      }
      for (;;) {
        const { done, value } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        let boundary = /\r?\n\r?\n/.exec(buffer)
        while (boundary) {
          handleRawEvent(buffer.slice(0, boundary.index))
          buffer = buffer.slice(boundary.index + boundary[0].length)
          boundary = /\r?\n\r?\n/.exec(buffer)
        }
        if (reachedTerminal()) return
      }
      // Luồng đóng: flush event cuối nếu server đóng mà thiếu dòng trống kết thúc.
      buffer += decoder.decode()
      if (buffer.trim()) handleRawEvent(buffer)
      if (reachedTerminal()) return
      // Đứt giữa chừng: rơi xuống nhánh reconnect/poll bên dưới.
    } catch (e) {
      if (signal.aborted || (e as Error).name === 'AbortError') throw abortError()
      if (e instanceof Error && e.name === 'UnauthorizedStreamError') throw e
      // Lỗi mạng/HTTP khi mở hoặc đọc luồng: cũng reconnect/poll như đứt giữa chừng.
    }

    if (await pollTerminal()) return
    if (attempt >= MAX_STREAM_RECONNECTS) {
      throw new Error(i18n.t('errors.streamLost'))
    }
    const waitMs = Math.min(1000 * 2 ** attempt, 10_000)
    emit({
      documentId,
      status: state.last?.status ?? 'PROCESSING',
      progress: state.last?.progress ?? 0,
      message: i18n.t('errors.streamReconnecting', { attempt: attempt + 1, max: MAX_STREAM_RECONNECTS }),
    })
    await sleep(waitMs, signal)
  }
}

// ---------- Learning Engine ----------
export type QuestionType = 'FLASHCARD' | 'MCQ' | 'CLOZE' | 'FEYNMAN_SHORT'

export interface Question {
  id: string
  questionType: QuestionType
  difficultyLevel: number
  promptMarkdown: string
  optionsJson: Record<string, unknown> | null
  flashcardBack: string | null
}

export interface LearningSession {
  sessionId: string
  nodeId: string
  courseId: string
  nodeTitle: string
  summaryMarkdown: string | null
  isBossNode: boolean
  heartsRemaining: number
  xpEarned: number
  status: 'ACTIVE' | 'COMPLETED' | 'FAILED_OUT_OF_HEARTS'
  questions: Question[]
}

export interface AttemptResult {
  attemptId: string
  questionId: string
  isPassed: boolean
  heartsRemaining: number
  xpEarned: number
  sessionStatus: string
  correctAnswer: string | null
  explanationMarkdown: string | null
  aiFeedbackCorrect: string | null
  aiFeedbackMissing: string | null
  summaryMarkdown: string | null
}

export interface CompleteResult {
  sessionId: string
  sessionStatus: string
  xpEarned: number
  totalXp: number
  currentStreak: number
  heartsRemaining: number
  masteryLevel: number
  nextReviewAt: string | null
  unlockedNodeId: string | null
}

export async function startSession(nodeId: string): Promise<LearningSession> {
  return (await api.post<LearningSession>(`/nodes/${nodeId}/sessions`)).data
}
export async function getSession(sessionId: string): Promise<LearningSession> {
  return (await api.get<LearningSession>(`/sessions/${sessionId}`)).data
}
export async function submitAttempt(
  sessionId: string,
  questionId: string,
  userResponse: string,
): Promise<AttemptResult> {
  return (await api.post<AttemptResult>(`/sessions/${sessionId}/attempts`, { questionId, userResponse })).data
}
export async function completeSession(sessionId: string): Promise<CompleteResult> {
  return (await api.post<CompleteResult>(`/sessions/${sessionId}/complete`)).data
}

/** Trích danh sách lựa chọn MCQ từ optionsJson.choices (backend quy định 4 choices). */
export function mcqChoices(question: Question): string[] {
  const choices = question.optionsJson?.choices
  if (Array.isArray(choices)) return choices.map((c) => String(c))
  return []
}
