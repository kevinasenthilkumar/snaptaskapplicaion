import type { BrowserFileHandle } from '@/storage/localScreenshotDb'
import { getCurrentLocalUserId } from '@/storage/localScreenshotDb'

const ASSISTANT_DB_NAME = 'snaptask_assistant_index_db'
const ASSISTANT_DB_VERSION = 1
const STORE_INDEXED_PHOTOS = 'indexed_photos'

export type PhotoIndexingStatus =
  | 'PENDING'
  | 'PROCESSING'
  | 'INDEXED'
  | 'FAILED'
  | 'ACCESS_LOST'

export interface IndexedPhotoRecord {
  imageId: number
  userId: number
  displayName: string
  mimeType: string
  width: number
  height: number
  capturedAtMs: number
  sizeBytes: number
  contentFingerprint: string
  ocrText: string
  predictedCategory: string
  categoryConfidence: number
  extractedTitle: string | null
  extractedDate: string | null
  extractedLocation: string | null
  extractedAmount: number | null
  textEmbedding: ArrayBuffer | null
  imageEmbedding: ArrayBuffer | null
  embeddingDim: number
  indexingStatus: PhotoIndexingStatus
  errorMessage: string | null
  lastIndexedAtMs: number
  fileHandle?: BrowserFileHandle
  localBlob?: Blob
}

export function encodeFloat32ToBuffer(vec: Float32Array | number[] | null): ArrayBuffer | null {
  if (!vec || vec.length === 0) return null
  const arr = vec instanceof Float32Array ? new Float32Array(vec) : Float32Array.from(vec)
  return arr.buffer
}

export function decodeBufferToFloat32(buf: ArrayBuffer | null | undefined): Float32Array | null {
  if (!buf || buf.byteLength < 4 || buf.byteLength % 4 !== 0) return null
  return new Float32Array(buf)
}

export function l2Normalize(vec: Float32Array | number[]): Float32Array {
  const out = vec instanceof Float32Array ? new Float32Array(vec) : Float32Array.from(vec)
  let sumSq = 0
  for (let i = 0; i < out.length; i += 1) {
    sumSq += out[i] * out[i]
  }
  const norm = Math.sqrt(sumSq)
  if (norm <= 1e-12) return out
  for (let i = 0; i < out.length; i += 1) {
    out[i] /= norm
  }
  return out
}

export function cosineSimilarity(
  a: Float32Array | null | undefined,
  b: Float32Array | null | undefined
): number {
  if (!a || !b || a.length === 0 || a.length !== b.length) return 0
  let dot = 0
  let normA = 0
  let normB = 0
  for (let i = 0; i < a.length; i += 1) {
    dot += a[i] * b[i]
    normA += a[i] * a[i]
    normB += b[i] * b[i]
  }
  const denom = Math.sqrt(normA) * Math.sqrt(normB)
  if (denom <= 1e-12) return 0
  return Math.max(-1, Math.min(1, dot / denom))
}

function openAssistantDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(ASSISTANT_DB_NAME, ASSISTANT_DB_VERSION)
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains(STORE_INDEXED_PHOTOS)) {
        const store = db.createObjectStore(STORE_INDEXED_PHOTOS, { keyPath: 'imageId' })
        store.createIndex('userId', 'userId', { unique: false })
        store.createIndex('indexingStatus', 'indexingStatus', { unique: false })
      }
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error ?? new Error('Failed opening AI index IndexedDB'))
  })
}

export async function getAllIndexedPhotosForUser(
  userId = getCurrentLocalUserId()
): Promise<IndexedPhotoRecord[]> {
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readonly')
    const idx = tx.objectStore(STORE_INDEXED_PHOTOS).index('userId')
    const req = idx.getAll(IDBKeyRange.only(userId))
    req.onsuccess = () => {
      const rows = (req.result as IndexedPhotoRecord[]) ?? []
      rows.sort((a, b) => b.capturedAtMs - a.capturedAtMs)
      resolve(rows)
    }
    req.onerror = () => reject(req.error ?? new Error('Failed reading AI photo index'))
  })
}

export async function getIndexedPhotoById(imageId: number): Promise<IndexedPhotoRecord | null> {
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readonly')
    const req = tx.objectStore(STORE_INDEXED_PHOTOS).get(imageId)
    req.onsuccess = () => {
      const rec = (req.result as IndexedPhotoRecord | undefined) ?? null
      if (rec && rec.userId !== getCurrentLocalUserId()) {
        resolve(null)
        return
      }
      resolve(rec)
    }
    req.onerror = () => reject(req.error ?? new Error('Failed reading indexed record'))
  })
}

export async function upsertIndexedPhoto(record: IndexedPhotoRecord): Promise<void> {
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readwrite')
    tx.objectStore(STORE_INDEXED_PHOTOS).put(record)
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed saving AI indexed photo'))
  })
}

export async function upsertIndexedPhotosBatch(records: IndexedPhotoRecord[]): Promise<void> {
  if (records.length === 0) return
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readwrite')
    const store = tx.objectStore(STORE_INDEXED_PHOTOS)
    for (const r of records) {
      store.put(r)
    }
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed saving AI batch records'))
  })
}

export async function deleteIndexedPhotosByIds(ids: number[]): Promise<void> {
  if (ids.length === 0) return
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readwrite')
    const store = tx.objectStore(STORE_INDEXED_PHOTOS)
    for (const id of ids) {
      store.delete(id)
    }
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed removing stale indexed photos'))
  })
}

export async function clearUserAssistantIndex(userId = getCurrentLocalUserId()): Promise<void> {
  const rows = await getAllIndexedPhotosForUser(userId)
  await deleteIndexedPhotosByIds(rows.map((r) => r.imageId))
}

export async function clearAllAssistantIndex(): Promise<void> {
  const db = await openAssistantDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_INDEXED_PHOTOS, 'readwrite')
    tx.objectStore(STORE_INDEXED_PHOTOS).clear()
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed clearing AI photo index'))
  })
}
