export const MODEL_DISPLAY_NAME = 'EmbeddingGemma 2 Text-Vision 440M'
export const MODEL_FILENAME = 'embeddinggemma-2-text-vision-440m.litertlm'
export const MODEL_DOWNLOAD_URL =
  'https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm/resolve/main/embeddinggemma-2-text-vision-440m.litertlm'
export const EXPECTED_MODEL_BYTES = 387_710_976
export const EXPECTED_MODEL_SHA256 =
  '92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0'

const MODEL_STORE_DB = 'snaptask_ai_models_db'
const MODEL_STORE_NAME = 'model_weights'
const CACHE_BUCKET = 'snaptask-ai-models-v1'

export type WebModelState =
  | { status: 'not_installed' }
  | { status: 'checking' }
  | { status: 'downloading'; bytesDownloaded: number; totalBytes: number; progress: number }
  | { status: 'verifying' }
  | { status: 'ready'; sizeBytes: number; storageKind: 'opfs' | 'indexeddb' }
  | { status: 'error'; message: string; canResume: boolean; partialBytes: number }

export function formatModelMb(bytes: number): string {
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`
}

async function openModelIdb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(MODEL_STORE_DB, 1)
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains(MODEL_STORE_NAME)) {
        db.createObjectStore(MODEL_STORE_NAME, { keyPath: 'name' })
      }
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error ?? new Error('Failed to open local model storage'))
  })
}

async function idbSaveModelBlob(key: string, blob: Blob): Promise<void> {
  const db = await openModelIdb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(MODEL_STORE_NAME, 'readwrite')
    tx.objectStore(MODEL_STORE_NAME).put({ name: key, blob, updatedAt: Date.now() })
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed storing model in IndexedDB'))
  })
}

async function idbGetModelBlob(key: string): Promise<Blob | null> {
  const db = await openModelIdb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(MODEL_STORE_NAME, 'readonly')
    const req = tx.objectStore(MODEL_STORE_NAME).get(key)
    req.onsuccess = () => resolve((req.result as { blob?: Blob } | undefined)?.blob ?? null)
    req.onerror = () => reject(req.error ?? new Error('Failed reading model from IndexedDB'))
  })
}

async function idbDeleteModelBlob(key: string): Promise<void> {
  const db = await openModelIdb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(MODEL_STORE_NAME, 'readwrite')
    tx.objectStore(STORE_FIX(MODEL_STORE_NAME)).delete(key)
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed deleting model from IndexedDB'))
  })
}

function STORE_FIX(name: string): string {
  return name
}

async function isOpfsAvailable(): Promise<boolean> {
  return typeof navigator !== 'undefined' && typeof navigator.storage?.getDirectory === 'function'
}

async function readOpfsFile(filename: string): Promise<File | null> {
  try {
    if (!(await isOpfsAvailable())) return null
    const root = await navigator.storage.getDirectory()
    const handle = await root.getFileHandle(filename)
    return await handle.getFile()
  } catch {
    return null
  }
}

async function removeOpfsFile(filename: string): Promise<void> {
  try {
    if (!(await isOpfsAvailable())) return
    const root = await navigator.storage.getDirectory()
    await root.removeEntry(filename)
  } catch {
    // Ignore missing entry
  }
}

async function hasLiteRtMagicHeader(blob: Blob): Promise<boolean> {
  if (blob.size < 8) return false
  const slice = await blob.slice(0, 8).arrayBuffer()
  const text = new TextDecoder('ascii').decode(slice)
  return text === 'LITERTLM'
}

async function computeBlobSha256(blob: Blob): Promise<string> {
  const buffer = await blob.arrayBuffer()
  const digest = await crypto.subtle.digest('SHA-256', buffer)
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('')
}

export async function loadWebLicenseNotices(): Promise<string> {
  try {
    const res = await fetch('/MODEL_LICENSES.txt')
    if (res.ok) return await res.text()
  } catch {
    // Fallback below
  }
  return 'EmbeddingGemma 2 Text-Vision 440M (Apache License 2.0) + @mediapipe/tasks-retrieval 1.3.0 (Apache License 2.0).'
}

class WebModelManager {
  private abortController: AbortController | null = null

  async inspectInstalledState(): Promise<WebModelState> {
    const opfsFile = await readOpfsFile(MODEL_FILENAME)
    if (opfsFile && opfsFile.size === EXPECTED_MODEL_BYTES && (await hasLiteRtMagicHeader(opfsFile))) {
      return { status: 'ready', sizeBytes: opfsFile.size, storageKind: 'opfs' }
    }

    const idbBlob = await idbGetModelBlob(MODEL_FILENAME)
    if (idbBlob && idbBlob.size === EXPECTED_MODEL_BYTES && (await hasLiteRtMagicHeader(idbBlob))) {
      return { status: 'ready', sizeBytes: idbBlob.size, storageKind: 'indexeddb' }
    }

    const partialBlob = await idbGetModelBlob(`${MODEL_FILENAME}.part`)
    if (partialBlob && partialBlob.size > 0) {
      return {
        status: 'error',
        message: `Previous download incomplete (${formatModelMb(partialBlob.size)} / ${formatModelMb(EXPECTED_MODEL_BYTES)}).`,
        canResume: true,
        partialBytes: partialBlob.size,
      }
    }

    return { status: 'not_installed' }
  }

  async getInstalledModelBlob(): Promise<Blob | null> {
    const opfsFile = await readOpfsFile(MODEL_FILENAME)
    if (opfsFile && opfsFile.size === EXPECTED_MODEL_BYTES) {
      return opfsFile
    }
    const idbBlob = await idbGetModelBlob(MODEL_FILENAME)
    if (idbBlob && idbBlob.size === EXPECTED_MODEL_BYTES) {
      return idbBlob
    }
    return null
  }

  async downloadOrVerifyModel(onStateChange: (state: WebModelState) => void): Promise<Blob> {
    const existing = await this.inspectInstalledState()
    if (existing.status === 'ready') {
      const blob = await this.getInstalledModelBlob()
      if (blob) {
        onStateChange(existing)
        return blob
      }
    }

    this.abortController?.abort()
    const controller = new AbortController()
    this.abortController = controller

    let partialBlob = await idbGetModelBlob(`${MODEL_FILENAME}.part`)
    let existingBytes = partialBlob?.size ?? 0
    if (existingBytes > EXPECTED_MODEL_BYTES) {
      await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
      partialBlob = null
      existingBytes = 0
    }

    try {
      const headers: Record<string, string> = {}
      if (existingBytes > 0) {
        headers.Range = `bytes=${existingBytes}-`
      }

      const response = await fetch(MODEL_DOWNLOAD_URL, {
        headers,
        signal: controller.signal,
      })

      if (!response.ok && response.status !== 416) {
        throw new Error(`HTTP ${response.status} while downloading AI model`)
      }

      const appendMode = response.status === 206 && existingBytes > 0
      const chunks: BlobPart[] = appendMode && partialBlob ? [partialBlob] : []
      let downloaded = appendMode ? existingBytes : 0

      if (!appendMode && existingBytes > 0) {
        await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
      }

      const headerLen = Number(response.headers.get('content-length') ?? '0')
      const totalBytes =
        appendMode && headerLen > 0
          ? downloaded + headerLen
          : headerLen > 0
            ? headerLen
            : EXPECTED_MODEL_BYTES

      const reader = response.body?.getReader()
      if (!reader) {
        throw new Error('Browser did not return a readable download stream.')
      }

      onStateChange({
        status: 'downloading',
        bytesDownloaded: downloaded,
        totalBytes,
        progress: downloaded / totalBytes,
      })

      let lastSavedCheckpoint = downloaded
      while (true) {
        const { done, value } = await reader.read()
        if (done) break
        if (value && value.byteLength > 0) {
          chunks.push(value)
          downloaded += value.byteLength
          onStateChange({
            status: 'downloading',
            bytesDownloaded: downloaded,
            totalBytes,
            progress: Math.min(1, downloaded / totalBytes),
          })

          // Checkpoint partial progress every ~16 MB so interrupted downloads resume smoothly
          if (downloaded - lastSavedCheckpoint >= 16 * 1024 * 1024) {
            await idbSaveModelBlob(`${MODEL_FILENAME}.part`, new Blob(chunks))
            lastSavedCheckpoint = downloaded
          }
        }
      }

      const assembledBlob = new Blob(chunks, { type: 'application/octet-stream' })
      onStateChange({ status: 'verifying' })

      if (assembledBlob.size !== EXPECTED_MODEL_BYTES || !(await hasLiteRtMagicHeader(assembledBlob))) {
        await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
        throw new Error('Downloaded model size or LITERTLM header mismatch.')
      }

      const actualHash = await computeBlobSha256(assembledBlob)
      if (actualHash.toLowerCase() !== EXPECTED_MODEL_SHA256) {
        await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
        throw new Error('Downloaded model failed SHA-256 checksum verification.')
      }

      let storageKind: 'opfs' | 'indexeddb' = 'indexeddb'
      if (await isOpfsAvailable()) {
        try {
          const root = await navigator.storage.getDirectory()
          const fileHandle = await root.getFileHandle(MODEL_FILENAME, { create: true })
          const writable = await fileHandle.createWritable()
          await writable.write(assembledBlob)
          await writable.close()
          storageKind = 'opfs'
        } catch {
          await idbSaveModelBlob(MODEL_FILENAME, assembledBlob)
        }
      } else {
        await idbSaveModelBlob(MODEL_FILENAME, assembledBlob)
      }

      await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
      onStateChange({ status: 'ready', sizeBytes: assembledBlob.size, storageKind })
      return assembledBlob
    } catch (error) {
      const isAbort = error instanceof DOMException && error.name === 'AbortError'
      const savedPart = await idbGetModelBlob(`${MODEL_FILENAME}.part`).catch(() => null)
      const savedLen = savedPart?.size ?? 0
      const message = isAbort
        ? `Download paused (${formatModelMb(savedLen)} / ${formatModelMb(EXPECTED_MODEL_BYTES)} saved).`
        : error instanceof Error
          ? error.message
          : 'Could not download EmbeddingGemma 2.'
      onStateChange({
        status: 'error',
        message,
        canResume: savedLen > 0,
        partialBytes: savedLen,
      })
      throw error
    } finally {
      this.abortController = null
    }
  }

  cancelDownload(): void {
    this.abortController?.abort()
  }

  async deleteModel(): Promise<void> {
    this.cancelDownload()
    await removeOpfsFile(MODEL_FILENAME)
    await idbDeleteModelBlob(MODEL_FILENAME)
    await idbDeleteModelBlob(`${MODEL_FILENAME}.part`)
    if (typeof caches !== 'undefined') {
      await caches.delete(CACHE_BUCKET).catch(() => false)
    }
  }
}

export const webModelManager = new WebModelManager()
