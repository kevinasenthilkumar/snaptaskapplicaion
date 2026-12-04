import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  CleanupConfirmResponse,
  CleanupJob,
  CleanupRecommendationsResponse,
  CleanupReviewResponse,
  CleanupStats,
} from '@/types/api'

export const cleanupService = {
  getRecommendations(): Promise<CleanupRecommendationsResponse> {
    return unwrapApi(apiClient.get('/cleanup/recommendations'))
  },

  review(screenshotIds: number[]): Promise<CleanupReviewResponse> {
    return unwrapApi(apiClient.post('/cleanup/review', { screenshot_ids: screenshotIds }))
  },

  confirm(screenshotIds: number[], mode: 'manual' | 'auto' = 'manual'): Promise<CleanupConfirmResponse> {
    return unwrapApi(
      apiClient.post('/cleanup/confirm', { screenshot_ids: screenshotIds, mode })
    )
  },

  cancel(): Promise<unknown> {
    return unwrapApi(apiClient.post('/cleanup/cancel'))
  },

  async getHistory(limit = 20): Promise<CleanupJob[]> {
    const data = await unwrapApi<{ jobs: CleanupJob[] }>(
      apiClient.get('/cleanup/history', { params: { limit } })
    )
    return data.jobs
  },

  async getStats(): Promise<CleanupStats> {
    const data = await unwrapApi<{ stats: CleanupStats }>(apiClient.get('/cleanup/stats'))
    return data.stats
  },
}
