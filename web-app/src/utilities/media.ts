import { apiClient } from '@/services/apiClient'
import { ENV } from '@/utilities/env'

/**
 * Resolves a backend API media endpoint (`http://localhost:8000/api/v1/screenshots/{id}/file`)
 * through the Vite dev `/api` proxy in development, or to the configured API base in production.
 */
export function resolveProtectedMediaEndpoint(screenshotId: number): string {
  return `${ENV.API_BASE_URL}/screenshots/${screenshotId}/file`
}

/**
 * Fetches an authenticated screenshot binary using Axios Bearer auth headers
 * and returns a browser Object URL (revokable via URL.revokeObjectURL).
 */
export async function fetchProtectedMediaBlobUrl(screenshotId: number): Promise<string> {
  const response = await apiClient.get<Blob>(`/screenshots/${screenshotId}/file`, {
    responseType: 'blob',
  })
  return URL.createObjectURL(response.data)
}
