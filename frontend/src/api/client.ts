import axios from 'axios'

export const api = axios.create({
  baseURL: '/api/v1',
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('edupath_access_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export interface AuthResponse {
  accessToken: string
  tokenType: 'Bearer'
  email: string
}

export interface AiSettings {
  preferredAiProvider: 'OLLAMA' | 'OPENAI_COMPATIBLE'
  ollamaModel: string
  cloudBaseUrl: string | null
  cloudModel: string | null
  hasCloudApiKey: boolean
  ingestionAiProvider: 'OLLAMA' | 'OPENAI_COMPATIBLE'
  ingestionAiBaseUrl: string | null
  ingestionAiModel: string | null
  ingestionVisionModel: string | null
  hasIngestionAiApiKey: boolean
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

export async function getAiSettings(): Promise<AiSettings> {
  const response = await api.get<AiSettings>('/users/me/ai-settings')
  return response.data
}

export async function updateAiSettings(settings: {
  preferredAiProvider: AiSettings['preferredAiProvider']
  ollamaModel: string
  cloudBaseUrl?: string
  cloudModel?: string
  cloudApiKey?: string
  clearCloudApiKey?: boolean
  ingestionAiProvider?: AiSettings['ingestionAiProvider']
  ingestionAiBaseUrl?: string
  ingestionAiModel?: string
  ingestionVisionModel?: string
  ingestionAiApiKey?: string
  clearIngestionAiApiKey?: boolean
}): Promise<AiSettings> {
  const response = await api.put<AiSettings>('/users/me/ai-settings', settings)
  return response.data
}
