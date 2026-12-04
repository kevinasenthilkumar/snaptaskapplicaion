export interface ApiResponse<T = unknown> {
  success: boolean
  message: string
  data: T
  errors?: Record<string, string[]>
  error_code?: string
  meta?: Record<string, unknown>
}

export interface User {
  id: number
  email: string
  name: string
  avatar_url: string | null
  status: string
  created_at: string | null
  updated_at?: string | null
}

export interface AuthTokensPayload {
  user: User
  access_token: string
  refresh_token: string
  token_type: string
  expires_in: number
}
