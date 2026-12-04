import { apiClient, unwrapApi } from '@/services/apiClient'

export const aiService = {
  getHealth(): Promise<Record<string, unknown>> {
    return unwrapApi(apiClient.get('/ai/health'))
  },

  analyzeScreenshot(file: File): Promise<Record<string, unknown>> {
    const formData = new FormData()
    formData.append('file', file)
    return unwrapApi(apiClient.post('/ai/analyze-screenshot', formData))
  },

  classifyText(ocrText: string): Promise<Record<string, unknown>> {
    return unwrapApi(apiClient.post('/ai/classify-screenshot', { ocr_text: ocrText }))
  },

  extractDates(ocrText: string): Promise<Record<string, unknown>> {
    return unwrapApi(apiClient.post('/ai/extract-dates', { ocr_text: ocrText }))
  },

  extractTask(ocrText: string, category = 'unclassified'): Promise<Record<string, unknown>> {
    return unwrapApi(apiClient.post('/ai/extract-task', { ocr_text: ocrText, category }))
  },

  recommendCleanup(payload: {
    screenshot_id: number
    category: string
    event_date?: string | null
    captured_at?: string | null
    file_size?: number
  }): Promise<Record<string, unknown>> {
    return unwrapApi(apiClient.post('/ai/recommend-cleanup', payload))
  },
}
