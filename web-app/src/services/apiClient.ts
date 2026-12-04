import axios, {
  type AxiosError,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { normalizeApiError, ApiError } from '@/services/apiError'
import type { ApiResponse, AuthTokensPayload } from '@/types/api'
import { ENV } from '@/utilities/env'
import { tokenStorage } from '@/utilities/storage'

interface RetryableConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

type SessionExpiredListener = () => void
const sessionExpiredListeners = new Set<SessionExpiredListener>()

export function onSessionExpired(listener: SessionExpiredListener): () => void {
  sessionExpiredListeners.add(listener)
  return () => {
    sessionExpiredListeners.delete(listener)
  }
}

function notifySessionExpired(): void {
  tokenStorage.clear()
  sessionExpiredListeners.forEach((listener) => {
    listener()
  })
}

export const apiClient = axios.create({
  baseURL: ENV.API_BASE_URL,
  timeout: 30000,
  // Browser CORS compatibility: PHP backend returns Access-Control-Allow-Origin: *,
  // so keep credentials disabled and authenticate strictly via Bearer JWT headers.
  withCredentials: false,
  headers: {
    Accept: 'application/json',
    'Content-Type': 'application/json',
  },
})

apiClient.interceptors.request.use((config) => {
  const token = tokenStorage.getAccessToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }

  // Let the browser generate the multipart boundary automatically for FormData uploads
  if (config.data instanceof FormData) {
    delete config.headers['Content-Type']
  }

  return config
})

let refreshPromise: Promise<string | null> | null = null

async function refreshAccessToken(): Promise<string | null> {
  const refreshToken = tokenStorage.getRefreshToken()
  if (!refreshToken) {
    notifySessionExpired()
    return null
  }

  try {
    const response = await axios.post<ApiResponse<AuthTokensPayload>>(
      `${ENV.API_BASE_URL}/auth/refresh`,
      { refresh_token: refreshToken },
      {
        withCredentials: false,
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
        },
      }
    )

    const tokens = response.data?.data
    if (tokens?.access_token && tokens?.refresh_token) {
      tokenStorage.setTokens(tokens.access_token, tokens.refresh_token)
      return tokens.access_token
    }

    notifySessionExpired()
    return null
  } catch {
    notifySessionExpired()
    return null
  }
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalConfig = error.config as RetryableConfig | undefined
    const status = error.response?.status
    const url = originalConfig?.url ?? ''
    const isAuthEndpoint =
      url.includes('/auth/login') || url.includes('/auth/register') || url.includes('/auth/refresh')

    if (status === 401 && originalConfig && !originalConfig._retry && !isAuthEndpoint) {
      originalConfig._retry = true
      if (!refreshPromise) {
        refreshPromise = refreshAccessToken().finally(() => {
          refreshPromise = null
        })
      }

      const nextToken = await refreshPromise
      if (nextToken) {
        originalConfig.headers.Authorization = `Bearer ${nextToken}`
        return apiClient(originalConfig)
      }
    }

    return Promise.reject(normalizeApiError(error))
  }
)

export async function unwrapApi<T>(request: Promise<AxiosResponse<ApiResponse<T>>>): Promise<T> {
  try {
    const response = await request
    const payload = response.data

    if (!payload.success) {
      const validationErrors =
        payload.errors && !Array.isArray(payload.errors) ? payload.errors : undefined
      throw new ApiError(payload.message || 'API error', response.status, payload.error_code, validationErrors)
    }

    return payload.data
  } catch (error) {
    throw normalizeApiError(error)
  }
}
