import { createWorker, type Worker } from 'tesseract.js'

export interface WebOcrResult {
  fullText: string
  confidence: number
  success: boolean
  errorMessage?: string
}

let workerPromise: Promise<Worker> | null = null

async function getOcrWorker(): Promise<Worker> {
  if (!workerPromise) {
    workerPromise = createWorker('eng').catch((err) => {
      workerPromise = null
      throw err
    })
  }
  return workerPromise
}

/**
 * Extracts text completely inside the browser using Tesseract.js (WebAssembly in RAM).
 * Zero image bytes or OCR strings are transmitted to any external server.
 */
export async function runInBrowserOcr(
  file: Blob,
  onProgress?: (percent: number) => void
): Promise<WebOcrResult> {
  try {
    onProgress?.(20)
    const worker = await getOcrWorker()
    onProgress?.(55)
    const result = await worker.recognize(file)
    onProgress?.(90)
    const fullText = (result.data.text || '').trim()
    const confidence =
      typeof result.data.confidence === 'number'
        ? Math.max(0, Math.min(1, result.data.confidence / 100))
        : 0.8

    return {
      fullText,
      confidence,
      success: true,
    }
  } catch (error) {
    return {
      fullText: '',
      confidence: 0,
      success: false,
      errorMessage: error instanceof Error ? error.message : 'Browser OCR failed',
    }
  }
}

export async function computeSha256Hex(file: Blob): Promise<string> {
  try {
    const buffer = await file.arrayBuffer()
    const hashBuffer = await crypto.subtle.digest('SHA-256', buffer)
    const hashArray = Array.from(new Uint8Array(hashBuffer))
    return hashArray.map((b) => b.toString(16).padStart(2, '0')).join('')
  } catch {
    return `local-${file.size}-${Date.now()}`
  }
}

export async function readImageDimensions(
  file: Blob
): Promise<{ width: number | null; height: number | null }> {
  try {
    if (typeof createImageBitmap === 'function') {
      const bitmap = await createImageBitmap(file)
      const dims = { width: bitmap.width, height: bitmap.height }
      bitmap.close()
      return dims
    }
  } catch {
    // Fallback below
  }

  return new Promise((resolve) => {
    const url = URL.createObjectURL(file)
    const img = new Image()
    img.onload = () => {
      URL.revokeObjectURL(url)
      resolve({ width: img.naturalWidth || null, height: img.naturalHeight || null })
    }
    img.onerror = () => {
      URL.revokeObjectURL(url)
      resolve({ width: null, height: null })
    }
    img.src = url
  })
}
