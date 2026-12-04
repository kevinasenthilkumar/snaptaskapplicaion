import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import type { ApiResponse, AuthTokensPayload } from '@/types/api'
import { ENV } from '@/utilities/env'
import { tokenStorage } from '@/utilities/storage'

interface RetryableConfig extends InternalAxiosRequestConfig {
  _retry?: boolean
}

export const apiClient = axios.create({
  baseURL: ENV.API_BASE_URL,
  timeout: 30000,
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
  return config
})

let refreshPromise: Promise<string | null> | null = null

async function refreshAccessToken(): Promise<string | null> {
  const refreshToken = tokenStorage.getRefreshToken()
  if (!refreshToken) return null

  try {
    const response = await axios.post<ApiResponse<AuthTokensPayload>>(
      `${ENV.API_BASE_URL}/auth/refresh`,
      { refresh_token: refreshToken },
      { headers: { Accept: 'application/json', 'Content-Type': 'application/json' } }
    )
    const tokens = response.data?.data
    if (tokens?.access_token && tokens?.refresh_token) {
      tokenStorage.setTokens(tokens.access_token, tokens.refresh_token)
      return tokens.access_token
    }
    return null
  } catch {
    tokenStorage.clear()
    return null
  }
}

apiClient.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const originalConfig = error.config as RetryableConfig | undefined
    const isUnauthorized = error.response?.status === 401
    const isAuthRoute = originalConfig?.url?.includes('/auth/login') || originalConfig?.url?.includes('/auth/refresh')

    if (isUnauthorized && originalConfig && !originalConfig._retry && !isAuthRoute) {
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

    return Promise.reject(error)
  }
)
