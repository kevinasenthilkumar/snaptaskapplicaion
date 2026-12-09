import { runInBrowserOcr } from '@/ai/localOcrProcessor'
import { getOnDeviceClassifier } from '@/ai/onDeviceClassifier'

/**
 * In-browser AI service running Tesseract.js OCR + OnDeviceModelClassifier
 * over `public/snaptask_classifier_model.json` without transmitting text or photos to Python/PHP.
 */
export const aiService = {
  async getHealth(): Promise<Record<string, unknown>> {
    await getOnDeviceClassifier()
    return {
      status: 'ok',
      online: true,
      ocr_engine: 'tesseract.js (WebAssembly in-browser)',
      classifier: 'OnDeviceModelClassifier (TF-IDF + 3-Fold Calibrated LR)',
      version: 'on-device-1.0',
    }
  },

  async analyzeScreenshot(file: File): Promise<Record<string, unknown>> {
    const [ocrRes, classifier] = await Promise.all([
      runInBrowserOcr(file),
      getOnDeviceClassifier(),
    ])
    const res = classifier.classify(ocrRes.fullText, file.name)
    return {
      category: res.category,
      classification_confidence: res.confidence,
      confidence: res.confidence,
      alternatives: res.alternatives,
      extracted_title: res.title,
      extracted_date: res.eventDate,
      ocr_engine: 'tesseract.js (on-device)',
    }
  },

  async classifyText(ocrText: string): Promise<Record<string, unknown>> {
    const classifier = await getOnDeviceClassifier()
    const res = classifier.classify(ocrText)
    return {
      category: res.category,
      confidence: res.confidence,
      alternatives: res.alternatives,
      reasons: [
        `Classified in-browser using exported model (${(res.confidence * 100).toFixed(1)}% confidence)`,
      ],
    }
  },

  async extractDates(ocrText: string): Promise<Record<string, unknown>> {
    const classifier = await getOnDeviceClassifier()
    const isoDate = classifier.extractIsoDate(ocrText)
    return {
      primary_date: isoDate,
      primary_time: null,
      dates: isoDate ? [{ date: isoDate, source: 'on-device regex' }] : [],
    }
  },

  async extractTask(ocrText: string, category = 'Other'): Promise<Record<string, unknown>> {
    const classifier = await getOnDeviceClassifier()
    const res = classifier.classify(ocrText)
    return {
      category: category || res.category,
      title: res.title,
      event_date: res.eventDate,
    }
  },

  async recommendCleanup(payload: {
    screenshot_id: number
    category: string
    event_date?: string | null
    captured_at?: string | null
    file_size?: number
  }): Promise<Record<string, unknown>> {
    return {
      screenshot_id: payload.screenshot_id,
      recommended: true,
      reason: payload.event_date ? `Event date ${payload.event_date}` : `Category ${payload.category}`,
    }
  },
}
