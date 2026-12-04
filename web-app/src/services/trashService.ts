import { apiClient, unwrapApi } from '@/services/apiClient'
import type { TrashListResponse } from '@/types/api'

export const trashService = {
  list(page = 1, limit = 30): Promise<TrashListResponse> {
    return unwrapApi(apiClient.get('/trash', { params: { page, limit } }))
  },

  restore(screenshotId: number): Promise<unknown> {
    return unwrapApi(apiClient.post(`/trash/${screenshotId}/restore`))
  },

  restoreAll(): Promise<{ restored_count: number }> {
    return unwrapApi(apiClient.post('/trash/restore-all'))
  },

  permanentDelete(screenshotId: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/trash/${screenshotId}`))
  },

  emptyTrash(): Promise<{ deleted_count: number }> {
    return unwrapApi(apiClient.post('/trash/empty'))
  },
}
