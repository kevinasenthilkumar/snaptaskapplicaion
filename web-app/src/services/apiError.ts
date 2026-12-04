import axios from 'axios'
import type { ApiResponse } from '@/types/api'

export class ApiError extends Error {
  readonly status: number
  readonly errorCode?: string
  readonly validationErrors?: Record<string, string[]>

  constructor(
    message: string,
    status = 0,
    errorCode?: string,
    validationErrors?: Record<string, string[]>
  ) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.errorCode = errorCode
    this.validationErrors = validationErrors
  }
}

export function normalizeApiError(error: unknown): ApiError {
  if (error instanceof ApiError) {
    return error
  }

  if (axios.isAxiosError(error)) {
    const status = error.response?.status ?? 0
    const payload = error.response?.data as Partial<ApiResponse<unknown>> | undefined

    if (error.code === 'ECONNABORTED') {
      return new ApiError('Request timed out. Please try again.', 408, 'TIMEOUT')
    }

    if (!error.response) {
      return new ApiError(
        'Unable to reach the SnapTask PHP backend. Please ensure the server is running.',
        0,
        'NETWORK_ERROR'
      )
    }

    const validationErrors =
      payload?.errors && !Array.isArray(payload.errors) ? payload.errors : undefined

    const firstValidationMessage = validationErrors
      ? Object.values(validationErrors).flat()[0]
      : undefined

    const message =
      firstValidationMessage ||
      payload?.message ||
      error.message ||
      `Request failed with status ${status}`

    return new ApiError(message, status, payload?.error_code, validationErrors)
  }

  if (error instanceof Error) {
    return new ApiError(error.message)
  }

  return new ApiError('An unexpected error occurred.')
}
