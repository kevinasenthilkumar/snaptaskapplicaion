import { apiClient, unwrapApi } from '@/services/apiClient'
import { normalizeApiError } from '@/services/apiError'

export interface HealthPayload {
  status: string
  api_version: string
  timestamp: string
}

export interface BackendHealthStatus {
  reachable: boolean
  message: string
  apiVersion?: string
  timestamp?: string
}

export async function checkBackendHealth(): Promise<BackendHealthStatus> {
  try {
    const data = await unwrapApi<HealthPayload>(apiClient.get('/health'))
    return {
      reachable: data.status === 'healthy',
      message: `PHP API ${data.api_version} (${data.status})`,
      apiVersion: data.api_version,
      timestamp: data.timestamp,
    }
  } catch (error) {
    const apiError = normalizeApiError(error)
    return {
      reachable: false,
      message: apiError.message,
    }
  }
}
