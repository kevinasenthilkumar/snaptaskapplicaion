import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  CreateNonDatedItemRequest,
  ItemTag,
  NonDatedItem,
  UpdateNonDatedItemRequest,
} from '@/types/api'

export interface ListNonDatedItemsParams {
  category?: string
  is_favorite?: boolean
  sort?: 'newest' | 'oldest'
  page?: number
  limit?: number
}

export const nonDatedItemService = {
  list(params?: ListNonDatedItemsParams): Promise<NonDatedItem[]> {
    return unwrapApi(apiClient.get('/non-dated-items', { params }))
  },

  search(query: string): Promise<NonDatedItem[]> {
    return unwrapApi(apiClient.get('/non-dated-items/search', { params: { query } }))
  },

  getById(id: number): Promise<NonDatedItem> {
    return unwrapApi(apiClient.get(`/non-dated-items/${id}`))
  },

  create(payload: CreateNonDatedItemRequest): Promise<NonDatedItem> {
    return unwrapApi(apiClient.post('/non-dated-items', payload))
  },

  update(id: number, payload: UpdateNonDatedItemRequest): Promise<NonDatedItem> {
    return unwrapApi(apiClient.put(`/non-dated-items/${id}`, payload))
  },

  remove(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/non-dated-items/${id}`))
  },

  addFavorite(id: number): Promise<NonDatedItem> {
    return unwrapApi(apiClient.post(`/non-dated-items/${id}/favorite`))
  },

  removeFavorite(id: number): Promise<NonDatedItem> {
    return unwrapApi(apiClient.delete(`/non-dated-items/${id}/favorite`))
  },

  addTag(id: number, name: string, color?: string): Promise<ItemTag> {
    return unwrapApi(apiClient.post(`/non-dated-items/${id}/tags`, { name, color }))
  },

  removeTag(id: number, tagId: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/non-dated-items/${id}/tags/${tagId}`))
  },
}
