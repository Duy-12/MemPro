import axios from 'axios'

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

const HTTP_ERROR_MESSAGES: Record<number, string> = {
  400: 'Yêu cầu không hợp lệ.',
  401: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
  403: 'Bạn không có quyền thực hiện thao tác này.',
  404: 'Không tìm thấy dữ liệu yêu cầu.',
  409: 'Dữ liệu đang xung đột với trạng thái hiện tại.',
  413: 'File vượt quá giới hạn dung lượng cho phép (tối đa 25 MB).',
  429: 'Quá nhiều yêu cầu. Vui lòng chờ một lát rồi thử lại.',
  500: 'Máy chủ gặp lỗi nội bộ.',
  502: 'Máy chủ tạm thời không phản hồi.',
  503: 'Dịch vụ tạm thời không khả dụng.',
  504: 'Máy chủ phản hồi quá lâu.',
}

/**
 * Lấy message lỗi từ ProblemDetail của Spring. Khi response không phải JSON
 * (vd trang HTML 413 của nginx) thì suy ra thông điệp từ HTTP status,
 * không hiển thị HTML thô và không che nguyên nhân bằng fallback chung chung.
 */
export function errorMessage(error: unknown, fallback = 'Đã xảy ra lỗi. Vui lòng thử lại.'): string {
  if (axios.isAxiosError<{ detail?: string; title?: string }>(error)) {
    if (!error.response) return 'Không thể kết nối máy chủ. Kiểm tra backend đang chạy rồi thử lại.'
    const { status, data } = error.response
    const detail = typeof data === 'object' && data !== null ? (data.detail ?? data.title) : undefined
    if (detail) return detail
    const known = HTTP_ERROR_MESSAGES[status]
    return known ? `${known} (HTTP ${status})` : `${fallback} (HTTP ${status})`
  }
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

/**
 * SSE qua fetch streaming để gửi JWT bằng header (EventSource không hỗ trợ
 * header tùy chỉnh; không đưa token vào URL theo api-specification).
 */
export async function streamIngestion(
  streamUrl: string,
  onProgress: (event: IngestionProgress) => void,
  signal: AbortSignal,
): Promise<void> {
  const token = localStorage.getItem(TOKEN_KEY)
  const response = await fetch(streamUrl, {
    headers: { Accept: 'text/event-stream', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    signal,
  })
  if (!response.ok || !response.body) {
    throw new Error(`Không mở được luồng tiến độ (HTTP ${response.status}).`)
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  for (;;) {
    const { done, value } = await reader.read()
    if (done) break
    buffer += decoder.decode(value, { stream: true })
    let boundary = buffer.indexOf('\n\n')
    while (boundary >= 0) {
      const rawEvent = buffer.slice(0, boundary)
      buffer = buffer.slice(boundary + 2)
      const dataLine = rawEvent.split('\n').find((line) => line.startsWith('data:'))
      if (dataLine) {
        try {
          onProgress(JSON.parse(dataLine.slice(5).trim()) as IngestionProgress)
        } catch {
          // Bỏ qua event không phải JSON (heartbeat/comment).
        }
      }
      boundary = buffer.indexOf('\n\n')
    }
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
