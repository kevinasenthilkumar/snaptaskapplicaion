import { apiClient, unwrapApi } from '@/services/apiClient'
import type { NotificationListResponse } from '@/types/api'

export const notificationService = {
  list(unreadOnly = false, limit = 50): Promise<NotificationListResponse> {
    return unwrapApi(
      apiClient.get('/notifications', {
        params: { unread_only: unreadOnly, limit },
      })
    )
  },

  async getUnreadCount(): Promise<number> {
    const data = await unwrapApi<{ unread_count: number }>(
      apiClient.get('/notifications/unread-count')
    )
    return data.unread_count
  },

  markRead(id: number): Promise<unknown> {
    return unwrapApi(apiClient.post(`/notifications/${id}/read`))
  },

  markAllRead(): Promise<unknown> {
    return unwrapApi(apiClient.post('/notifications/read-all'))
  },

  remove(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/notifications/${id}`))
  },
}
