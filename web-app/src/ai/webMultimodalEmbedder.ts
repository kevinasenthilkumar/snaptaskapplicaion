import { FilesetResolver, UniversalEmbedder } from '@mediapipe/tasks-retrieval'
import { webModelManager } from '@/ai/webModelManager'
import { l2Normalize } from '@/storage/assistantIndexDb'

export interface QueryTextEmbedderWeb {
  readonly isAvailable: boolean
  embedQuery(query: string): Promise<Float32Array | null>
}

export interface WebEmbedderMetrics {
  modelLoadMs: number
  lastTextEmbedMs: number
  lastImageEmbedMs: number
  isInitialized: boolean
}

const MAX_VISION_EDGE_PX = 768
const QUERY_PROMPT_PREFIX = 'task: search result | query: '

/**
 * Browser-side multimodal embedding engine backed by EmbeddingGemma 2 Text-Vision 440M
 * (`embeddinggemma-2-text-vision-440m.litertlm`, Apache 2.0) and `@mediapipe/tasks-retrieval`.
 * Executes strictly in the user's browser tab (WASM/WebGPU) with zero remote AI calls.
 */
class WebMultimodalEmbedder implements QueryTextEmbedderWeb {
  private embedder: UniversalEmbedder | null = null
  private initPromise: Promise<UniversalEmbedder | null> | null = null
  private availableCached = false

  lastInitError: string | null = null
  metrics: WebEmbedderMetrics = {
    modelLoadMs: 0,
    lastTextEmbedMs: 0,
    lastImageEmbedMs: 0,
    isInitialized: false,
  }

  get isAvailable(): boolean {
    return this.availableCached || this.embedder !== null
  }

  async refreshAvailability(): Promise<boolean> {
    const blob = await webModelManager.getInstalledModelBlob()
    this.availableCached = blob !== null
    return this.availableCached
  }

  private async getOrCreateEmbedder(): Promise<UniversalEmbedder | null> {
    if (this.embedder) return this.embedder
    if (this.initPromise) return this.initPromise

    this.initPromise = (async () => {
      const modelBlob = await webModelManager.getInstalledModelBlob()
      if (!modelBlob) {
        this.availableCached = false
        this.lastInitError = 'EmbeddingGemma 2 weights are not downloaded yet.'
        return null
      }

      const start = performance.now()
      try {
        const fileset = await FilesetResolver.forRetrievalTasks('/mediapipe/wasm')
        const modelBytes = new Uint8Array(await modelBlob.arrayBuffer())
        const instance = await UniversalEmbedder.createFromOptions(fileset, {
          baseOptions: {
            modelAssetBuffer: modelBytes,
          },
          l2Normalize: true,
        })
        this.embedder = instance
        this.availableCached = true
        this.lastInitError = null
        this.metrics = {
          ...this.metrics,
          modelLoadMs: Math.round(performance.now() - start),
          isInitialized: true,
        }
        return instance
      } catch (err) {
        this.lastInitError =
          err instanceof Error
            ? `Failed initializing EmbeddingGemma 2 in browser: ${err.message}`
            : 'Failed initializing EmbeddingGemma 2 in browser.'
        return null
      } finally {
        this.initPromise = null
      }
    })()

    return this.initPromise
  }

  async embedQuery(query: string): Promise<Float32Array | null> {
    const trimmed = query.trim()
    if (!trimmed) return null
    const instance = await this.getOrCreateEmbedder()
    if (!instance) return null

    const t0 = performance.now()
    try {
      const res = await instance.embedText(QUERY_PROMPT_PREFIX + trimmed.slice(0, 512))
      const raw = res.embeddings?.[0]?.floatEmbedding
      if (!raw || raw.length === 0) return null
      this.metrics = {
        ...this.metrics,
        lastTextEmbedMs: Math.round(performance.now() - t0),
      }
      return l2Normalize(raw)
    } catch {
      return null
    }
  }

  async embedDocumentText(title: string | null, content: string): Promise<Float32Array | null> {
    const cleaned = content.trim()
    if (!cleaned) return null
    const instance = await this.getOrCreateEmbedder()
    if (!instance) return null

    const cleanTitle = title?.trim() || 'none'
    const t0 = performance.now()
    try {
      const res = await instance.embedText(`title: ${cleanTitle} | text: ${cleaned.slice(0, 1800)}`)
      const raw = res.embeddings?.[0]?.floatEmbedding
      if (!raw || raw.length === 0) return null
      this.metrics = {
        ...this.metrics,
        lastTextEmbedMs: Math.round(performance.now() - t0),
      }
      return l2Normalize(raw)
    } catch {
      return null
    }
  }

  async embedImageBlob(blob: Blob): Promise<Float32Array | null> {
    const instance = await this.getOrCreateEmbedder()
    if (!instance) return null

    const imageBytes = await downscaleImageToPngBytes(blob, MAX_VISION_EDGE_PX)
    if (!imageBytes) return null

    const t0 = performance.now()
    try {
      const res = await instance.embedImage(imageBytes)
      const raw = res.embeddings?.[0]?.floatEmbedding
      if (!raw || raw.length === 0) return null
      this.metrics = {
        ...this.metrics,
        lastImageEmbedMs: Math.round(performance.now() - t0),
      }
      return l2Normalize(raw)
    } catch {
      return null
    }
  }

  close(): void {
    try {
      this.embedder?.close()
    } catch {
      // Ignore close error
    }
    this.embedder = null
    this.metrics = { ...this.metrics, isInitialized: false }
  }
}

async function downscaleImageToPngBytes(blob: Blob, maxEdge: number): Promise<Uint8Array | null> {
  try {
    const bitmap = await createImageBitmap(blob)
    const longest = Math.max(bitmap.width, bitmap.height)
    const scale = longest > maxEdge ? maxEdge / longest : 1
    const w = Math.max(1, Math.round(bitmap.width * scale))
    const h = Math.max(1, Math.round(bitmap.height * scale))

    const canvas = document.createElement('canvas')
    canvas.width = w
    canvas.height = h
    const ctx = canvas.getContext('2d')
    if (!ctx) {
      bitmap.close()
      return null
    }
    ctx.drawImage(bitmap, 0, 0, w, h)
    bitmap.close()

    const encodedBlob = await new Promise<Blob | null>((resolve) =>
      canvas.toBlob((out) => resolve(out), 'image/jpeg', 0.9)
    )
    if (!encodedBlob) return null
    return new Uint8Array(await encodedBlob.arrayBuffer())
  } catch {
    return null
  }
}

export const webMultimodalEmbedder = new WebMultimodalEmbedder()
