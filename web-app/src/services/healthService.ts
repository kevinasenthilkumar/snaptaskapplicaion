import type { ApiResponse } from '@/types/api'
import { apiClient } from '@/services/apiClient'

export interface BackendHealthStatus {
  reachable: boolean
  message: string
}

export async function checkBackendHealth(): Promise<BackendHealthStatus> {
  try {
    const response = await apiClient.get<ApiResponse<unknown>>('/health')
    return {
      reachable: Boolean(response.data?.success ?? true),
      message: response.data?.message || 'PHP backend online',
    }
  } catch {
    return {
      reachable: false,
      message: 'Backend not running or unreachable on configured URL',
    }
  }
}
