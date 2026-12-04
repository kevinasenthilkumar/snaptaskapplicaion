import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  CreateDatedItemRequest,
  DatedItem,
  UpdateDatedItemRequest,
} from '@/types/api'

export interface ListDatedItemsParams {
  category?: string
  status?: string
  timeframe?: 'overdue' | 'today' | 'this_week' | 'upcoming'
  sort?: 'date_asc' | 'date_desc'
  page?: number
  limit?: number
}

export const datedItemService = {
  list(params?: ListDatedItemsParams): Promise<DatedItem[]> {
    return unwrapApi(apiClient.get('/dated-items', { params }))
  },

  getOverdue(): Promise<DatedItem[]> {
    return unwrapApi(apiClient.get('/dated-items/overdue'))
  },

  getThisWeek(): Promise<DatedItem[]> {
    return unwrapApi(apiClient.get('/dated-items/this-week'))
  },

  getUpcoming(): Promise<DatedItem[]> {
    return unwrapApi(apiClient.get('/dated-items/upcoming'))
  },

  getById(id: number): Promise<DatedItem> {
    return unwrapApi(apiClient.get(`/dated-items/${id}`))
  },

  create(payload: CreateDatedItemRequest): Promise<DatedItem> {
    return unwrapApi(apiClient.post('/dated-items', payload))
  },

  update(id: number, payload: UpdateDatedItemRequest): Promise<DatedItem> {
    return unwrapApi(apiClient.put(`/dated-items/${id}`, payload))
  },

  remove(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/dated-items/${id}`))
  },

  complete(id: number): Promise<DatedItem> {
    return unwrapApi(apiClient.post(`/dated-items/${id}/complete`))
  },

  snooze(id: number, snoozeUntil: string): Promise<DatedItem> {
    return unwrapApi(apiClient.post(`/dated-items/${id}/snooze`, { snooze_until: snoozeUntil }))
  },
}
