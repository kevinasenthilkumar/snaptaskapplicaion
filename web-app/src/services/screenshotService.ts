import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  DuplicateGroupsResponse,
  Screenshot,
  ScreenshotListResponse,
  ScreenshotSearchResponse,
  ScreenshotStats,
  UpdateScreenshotRequest,
} from '@/types/api'

export interface ListScreenshotsParams {
  category?: string
  status?: string
  is_kept?: boolean
  page?: number
  limit?: number
}

export interface UploadScreenshotOptions {
  localMediaId?: string
  capturedAt?: string
  onUploadProgress?: (percent: number) => void
}

export const screenshotService = {
  async upload(file: File, options?: UploadScreenshotOptions): Promise<Screenshot> {
    const formData = new FormData()
    formData.append('file', file)
    if (options?.localMediaId) {
      formData.append('local_media_id', options.localMediaId)
    }
    if (options?.capturedAt) {
      formData.append('captured_at', options.capturedAt)
    }

    const data = await unwrapApi<{ screenshot: Screenshot }>(
      apiClient.post('/screenshots/upload', formData, {
        onUploadProgress: (event) => {
          if (options?.onUploadProgress && event.total) {
            options.onUploadProgress(Math.round((event.loaded * 100) / event.total))
          }
        },
      })
    )
    return data.screenshot
  },

  list(params?: ListScreenshotsParams): Promise<ScreenshotListResponse> {
    return unwrapApi(apiClient.get('/screenshots', { params }))
  },

  async getById(id: number): Promise<Screenshot> {
    const data = await unwrapApi<{ screenshot: Screenshot }>(apiClient.get(`/screenshots/${id}`))
    return data.screenshot
  },

  async update(id: number, payload: UpdateScreenshotRequest): Promise<Screenshot> {
    const data = await unwrapApi<{ screenshot: Screenshot }>(
      apiClient.put(`/screenshots/${id}`, payload)
    )
    return data.screenshot
  },

  moveToTrash(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/screenshots/${id}`))
  },

  async analyze(id: number): Promise<Screenshot> {
    const data = await unwrapApi<{ screenshot: Screenshot }>(
      apiClient.post(`/screenshots/${id}/analyze`)
    )
    return data.screenshot
  },

  bulkAnalyze(
    screenshotIds: number[]
  ): Promise<{ analyzed_count: number; screenshots: Screenshot[] }> {
    return unwrapApi(apiClient.post('/screenshots/bulk-analyze', { screenshot_ids: screenshotIds }))
  },

  search(query: string): Promise<ScreenshotSearchResponse> {
    return unwrapApi(apiClient.get('/screenshots/search', { params: { query } }))
  },

  searchSemantic(query: string): Promise<ScreenshotSearchResponse> {
    return unwrapApi(apiClient.get('/screenshots/search/semantic', { params: { query } }))
  },

  getDuplicates(): Promise<DuplicateGroupsResponse> {
    return unwrapApi(apiClient.get('/screenshots/duplicates'))
  },

  async correctCategory(id: number, category: string): Promise<Screenshot> {
    const data = await unwrapApi<{ screenshot: Screenshot }>(
      apiClient.post(`/screenshots/${id}/correction`, { category })
    )
    return data.screenshot
  },

  async getStats(): Promise<ScreenshotStats> {
    const data = await unwrapApi<{ stats: ScreenshotStats }>(apiClient.get('/screenshots/stats'))
    return data.stats
  },
}
