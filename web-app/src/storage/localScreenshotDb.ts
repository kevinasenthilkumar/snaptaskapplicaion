import { computeSha256Hex, readImageDimensions, runInBrowserOcr } from '@/ai/localOcrProcessor'
import { getOnDeviceClassifier } from '@/ai/onDeviceClassifier'
import type { AlternativePrediction, CleanupJob, Screenshot } from '@/types/api'

const DB_NAME = 'snaptask_local_db'
const DB_VERSION = 1
const STORE_SCREENSHOTS = 'screenshots'
const STORE_FOLDERS = 'folders'
const STORE_CLEANUP_JOBS = 'cleanup_jobs'
const ACTIVE_USER_KEY = 'snaptask_local_active_user_id'

export interface BrowserFileHandle {
  kind: 'file'
  name: string
  getFile(): Promise<File>
  queryPermission?(desc?: { mode?: 'read' | 'readwrite' }): Promise<'granted' | 'denied' | 'prompt'>
  requestPermission?(desc?: { mode?: 'read' | 'readwrite' }): Promise<'granted' | 'denied' | 'prompt'>
  remove?(): Promise<void>
}

export interface BrowserDirectoryHandle {
  kind: 'directory'
  name: string
  values(): AsyncIterable<BrowserFileHandle | BrowserDirectoryHandle>
  getDirectoryHandle?(name: string): Promise<BrowserDirectoryHandle>
  queryPermission?(desc?: { mode?: 'read' | 'readwrite' }): Promise<'granted' | 'denied' | 'prompt'>
  requestPermission?(desc?: { mode?: 'read' | 'readwrite' }): Promise<'granted' | 'denied' | 'prompt'>
  removeEntry?(name: string): Promise<void>
}

export interface WebLocalImageCandidate {
  id: number
  fileName: string
  mimeType: string
  sizeBytes: number
  lastModified: number
  relativeFolder: string
  file?: File
  fileHandle?: BrowserFileHandle
  parentDirHandle?: BrowserDirectoryHandle
}

export interface WebFolderPreview {
  folderName: string
  images: WebLocalImageCandidate[]
  skippedUnsupportedCount: number
  subfoldersScanned: number
  usingDirectoryHandle: boolean
  permissionError?: string | null
}

interface StoredScreenshotRecord {
  id: number
  userId: number
  folderName: string
  fileName: string
  mimeType: string
  fileSize: number
  fileHash: string
  width: number | null
  height: number | null
  category: string
  userCorrectedCategory: string | null
  userCorrectedAt: string | null
  confidence: number
  alternatives: AlternativePrediction[]
  ocrText: null // Intentionally always null on-device, matching Android AppDatabase
  extractedTitle: string | null
  extractedDate: string | null
  isKept: boolean
  status: 'active' | 'trashed'
  capturedAt: string
  createdAt: string
  updatedAt: string
  deletedAt: string | null
  fileHandle?: BrowserFileHandle
  parentDirHandle?: BrowserDirectoryHandle
  localBlob?: Blob
}

interface StoredFolderRecord {
  userId: number
  folderName: string
  treeHandle?: BrowserDirectoryHandle
  updatedAt: string
}

const SUPPORTED_EXTENSIONS = new Set(['png', 'jpg', 'jpeg', 'webp'])
const SUPPORTED_MIME = new Set(['image/png', 'image/jpeg', 'image/jpg', 'image/webp'])
const MAX_FOLDER_DEPTH = 10

let cachedTreeHandle: BrowserDirectoryHandle | null = null

let inMemoryUserId: number | null = (() => {
  try {
    const raw = sessionStorage.getItem(ACTIVE_USER_KEY)
    const parsed = raw ? Number(raw) : NaN
    return Number.isFinite(parsed) && parsed > 0 ? parsed : null
  } catch {
    return null
  }
})()

export function setCurrentLocalUserId(userId: number | null): void {
  inMemoryUserId = userId
  try {
    if (userId && userId > 0) {
      sessionStorage.setItem(ACTIVE_USER_KEY, String(userId))
    } else {
      sessionStorage.removeItem(ACTIVE_USER_KEY)
    }
  } catch {
    // Ignore storage restriction
  }
}

export function getCurrentLocalUserId(): number {
  return inMemoryUserId && inMemoryUserId > 0 ? inMemoryUserId : 1
}

export function isDirectoryPickerSupported(): boolean {
  return typeof window !== 'undefined' && 'showDirectoryPicker' in window
}

export function isSupportedWebImage(mimeType: string | undefined, fileName: string): boolean {
  if (mimeType && SUPPORTED_MIME.has(mimeType.toLowerCase())) {
    return true
  }
  const ext = fileName.split('.').pop()?.toLowerCase() ?? ''
  return SUPPORTED_EXTENSIONS.has(ext)
}

export function formatBytes(bytes: number): string {
  if (!bytes || bytes <= 0) return '0 B'
  const kb = bytes / 1024
  const mb = kb / 1024
  const gb = mb / 1024
  if (gb >= 1) return `${gb.toFixed(1)} GB`
  if (mb >= 1) return `${mb.toFixed(1)} MB`
  if (kb >= 1) return `${kb.toFixed(1)} KB`
  return `${bytes} B`
}

async function stableIdFromKey(key: string): Promise<number> {
  const hash = await computeSha256Hex(new Blob([key]))
  const slice = hash.slice(0, 12)
  const num = Number.parseInt(slice, 16)
  return Number.isFinite(num) && num > 0 ? num : Date.now()
}

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION)
    req.onupgradeneeded = () => {
      const db = req.result
      if (!db.objectStoreNames.contains(STORE_SCREENSHOTS)) {
        const store = db.createObjectStore(STORE_SCREENSHOTS, { keyPath: 'id' })
        store.createIndex('userId', 'userId', { unique: false })
      }
      if (!db.objectStoreNames.contains(STORE_FOLDERS)) {
        db.createObjectStore(STORE_FOLDERS, { keyPath: 'userId' })
      }
      if (!db.objectStoreNames.contains(STORE_CLEANUP_JOBS)) {
        const jobs = db.createObjectStore(STORE_CLEANUP_JOBS, {
          keyPath: 'id',
          autoIncrement: true,
        })
        jobs.createIndex('userId', 'userId', { unique: false })
      }
    }
    req.onsuccess = () => resolve(req.result)
    req.onerror = () => reject(req.error ?? new Error('Failed to open local IndexedDB'))
  })
}

async function getAllRecordsForUser(userId = getCurrentLocalUserId()): Promise<StoredScreenshotRecord[]> {
  const db = await openDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_SCREENSHOTS, 'readonly')
    const store = tx.objectStore(STORE_SCREENSHOTS)
    const idx = store.index('userId')
    const req = idx.getAll(IDBKeyRange.only(userId))
    req.onsuccess = () => resolve((req.result as StoredScreenshotRecord[]) ?? [])
    req.onerror = () => reject(req.error ?? new Error('Failed reading local IndexedDB'))
  })
}

async function getRecordById(id: number): Promise<StoredScreenshotRecord | null> {
  const db = await openDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_SCREENSHOTS, 'readonly')
    const req = tx.objectStore(STORE_SCREENSHOTS).get(id)
    req.onsuccess = () => {
      const rec = (req.result as StoredScreenshotRecord | undefined) ?? null
      if (rec && rec.userId !== getCurrentLocalUserId()) {
        resolve(null)
        return
      }
      resolve(rec)
    }
    req.onerror = () => reject(req.error ?? new Error('Failed reading photo record'))
  })
}

async function putRecord(record: StoredScreenshotRecord): Promise<void> {
  const db = await openDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_SCREENSHOTS, 'readwrite')
    tx.objectStore(STORE_SCREENSHOTS).put(record)
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed saving photo record'))
  })
}

async function deleteRecordById(id: number): Promise<void> {
  const db = await openDb()
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE_SCREENSHOTS, 'readwrite')
    tx.objectStore(STORE_SCREENSHOTS).delete(id)
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed deleting photo record'))
  })
}

export async function clearUserLocalData(userId = getCurrentLocalUserId()): Promise<void> {
  cachedTreeHandle = null
  void import('@/storage/assistantIndexDb')
    .then((m) => m.clearUserAssistantIndex(userId))
    .catch(() => {})
  const db = await openDb()
  const records = await getAllRecordsForUser(userId)
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction([STORE_SCREENSHOTS, STORE_FOLDERS, STORE_CLEANUP_JOBS], 'readwrite')
    const sStore = tx.objectStore(STORE_SCREENSHOTS)
    for (const r of records) {
      sStore.delete(r.id)
    }
    tx.objectStore(STORE_FOLDERS).delete(userId)
    const jStore = tx.objectStore(STORE_CLEANUP_JOBS)
    const jReq = jStore.index('userId').getAllKeys(IDBKeyRange.only(userId))
    jReq.onsuccess = () => {
      for (const key of jReq.result ?? []) {
        jStore.delete(key)
      }
    }
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed clearing local IndexedDB'))
  })
}

/**
 * Completely clears all locally cached photos, trashed records, folder grants,
 * and cleanup job logs in this browser (used by Dismiss without touching disk files).
 */
export async function clearAllSnapTaskLocalData(): Promise<number> {
  cachedTreeHandle = null
  const db = await openDb()
  return new Promise<number>((resolve, reject) => {
    const tx = db.transaction([STORE_SCREENSHOTS, STORE_FOLDERS, STORE_CLEANUP_JOBS], 'readwrite')
    const sStore = tx.objectStore(STORE_SCREENSHOTS)
    const countReq = sStore.count()
    let total = 0
    countReq.onsuccess = () => {
      total = countReq.result ?? 0
    }
    sStore.clear()
    tx.objectStore(STORE_FOLDERS).clear()
    tx.objectStore(STORE_CLEANUP_JOBS).clear()
    tx.oncomplete = () => resolve(total)
    tx.onerror = () => reject(tx.error ?? new Error('Failed clearing SnapTask IndexedDB'))
  })
}

export async function saveSelectedFolder(
  folderName: string,
  treeHandle?: BrowserDirectoryHandle
): Promise<void> {
  cachedTreeHandle = treeHandle ?? null
  const db = await openDb()
  const userId = getCurrentLocalUserId()
  const rec: StoredFolderRecord = {
    userId,
    folderName,
    treeHandle,
    updatedAt: new Date().toISOString(),
  }
  await new Promise<void>((resolve, reject) => {
    const tx = db.transaction(STORE_FOLDERS, 'readwrite')
    tx.objectStore(STORE_FOLDERS).put(rec)
    tx.oncomplete = () => resolve()
    tx.onerror = () => reject(tx.error ?? new Error('Failed saving folder grant'))
  })
}

export async function getSelectedFolderInfo(): Promise<StoredFolderRecord | null> {
  const db = await openDb()
  const userId = getCurrentLocalUserId()
  return new Promise((resolve) => {
    const tx = db.transaction(STORE_FOLDERS, 'readonly')
    const req = tx.objectStore(STORE_FOLDERS).get(userId)
    req.onsuccess = () => {
      const rec = (req.result as StoredFolderRecord | undefined) ?? null
      if (rec?.treeHandle) {
        cachedTreeHandle = rec.treeHandle
      }
      resolve(rec)
    }
    req.onerror = () => resolve(null)
  })
}

export async function disconnectSelectedFolder(): Promise<void> {
  await clearUserLocalData(getCurrentLocalUserId())
}

async function traverseDirectoryHandle(
  root: BrowserDirectoryHandle
): Promise<WebFolderPreview> {
  const images: WebLocalImageCandidate[] = []
  let skippedUnsupportedCount = 0
  let subfoldersScanned = 0

  async function walk(dir: BrowserDirectoryHandle, relPath: string, depth: number) {
    if (depth > MAX_FOLDER_DEPTH) return
    for await (const entry of dir.values()) {
      if (entry.name.startsWith('.')) continue
      if (entry.kind === 'directory') {
        subfoldersScanned += 1
        const nextRel = relPath ? `${relPath}/${entry.name}` : entry.name
        await walk(entry, nextRel, depth + 1)
      } else if (entry.kind === 'file') {
        try {
          const file = await entry.getFile()
          if (isSupportedWebImage(file.type, file.name) && file.size > 0) {
            const folderLabel = relPath ? `${root.name}/${relPath}` : root.name
            const id = await stableIdFromKey(`${folderLabel}/${file.name}/${file.size}`)
            images.push({
              id,
              fileName: file.name,
              mimeType: file.type || 'image/png',
              sizeBytes: file.size,
              lastModified: file.lastModified || Date.now(),
              relativeFolder: folderLabel,
              file,
              fileHandle: entry,
              parentDirHandle: dir,
            })
          } else {
            skippedUnsupportedCount += 1
          }
        } catch {
          skippedUnsupportedCount += 1
        }
      }
    }
  }

  await walk(root, '', 0)
  images.sort((a, b) => b.lastModified - a.lastModified)

  return {
    folderName: root.name,
    images,
    skippedUnsupportedCount,
    subfoldersScanned,
    usingDirectoryHandle: true,
    permissionError: null,
  }
}

export async function pickFolderViaBrowserSaf(): Promise<WebFolderPreview | null> {
  const win = window as unknown as {
    showDirectoryPicker?: (opts?: { mode?: 'read' | 'readwrite' }) => Promise<BrowserDirectoryHandle>
  }
  if (!win.showDirectoryPicker) {
    return null
  }
  const dirHandle = await win.showDirectoryPicker({ mode: 'read' })
  await saveSelectedFolder(dirHandle.name, dirHandle)
  return traverseDirectoryHandle(dirHandle)
}

export async function buildPreviewFromFileList(files: File[]): Promise<WebFolderPreview> {
  const firstRel = (files[0] as File & { webkitRelativePath?: string })?.webkitRelativePath || ''
  const inferredFolder = firstRel.includes('/') ? firstRel.split('/')[0] : 'Selected Photos'
  const images: WebLocalImageCandidate[] = []
  let skippedUnsupportedCount = 0

  for (const file of files) {
    if (file.name.startsWith('.')) continue
    if (isSupportedWebImage(file.type, file.name) && file.size > 0) {
      const rel = (file as File & { webkitRelativePath?: string }).webkitRelativePath || file.name
      const folderPart = rel.includes('/') ? rel.slice(0, rel.lastIndexOf('/')) : inferredFolder
      const id = await stableIdFromKey(`${folderPart}/${file.name}/${file.size}/${file.lastModified}`)
      images.push({
        id,
        fileName: file.name,
        mimeType: file.type || 'image/png',
        sizeBytes: file.size,
        lastModified: file.lastModified || Date.now(),
        relativeFolder: folderPart,
        file,
      })
    } else {
      skippedUnsupportedCount += 1
    }
  }

  await saveSelectedFolder(inferredFolder)
  images.sort((a, b) => b.lastModified - a.lastModified)

  return {
    folderName: inferredFolder,
    images,
    skippedUnsupportedCount,
    subfoldersScanned: 0,
    usingDirectoryHandle: false,
    permissionError: null,
  }
}

export async function refreshSavedFolderPreview(): Promise<WebFolderPreview | null> {
  const folder = await getSelectedFolderInfo()
  if (!folder?.treeHandle) return null
  try {
    if (folder.treeHandle.queryPermission) {
      const perm = await folder.treeHandle.queryPermission({ mode: 'read' })
      if (perm !== 'granted') {
        if (folder.treeHandle.requestPermission) {
          const requested = await folder.treeHandle.requestPermission({ mode: 'read' })
          if (requested !== 'granted') {
            return {
              folderName: folder.folderName,
              images: [],
              skippedUnsupportedCount: 0,
              subfoldersScanned: 0,
              usingDirectoryHandle: true,
              permissionError: 'Folder read permission was revoked. Please select the folder again.',
            }
          }
        }
      }
    }
    return await traverseDirectoryHandle(folder.treeHandle)
  } catch {
    return {
      folderName: folder.folderName,
      images: [],
      skippedUnsupportedCount: 0,
      subfoldersScanned: 0,
      usingDirectoryHandle: true,
      permissionError: 'Unable to open saved folder. Please choose the folder again.',
    }
  }
}

function recordToScreenshot(rec: StoredScreenshotRecord): Screenshot {
  return {
    id: rec.id,
    user_id: rec.userId,
    local_media_id: rec.folderName,
    file_name: rec.fileName,
    file_path: rec.folderName,
    file_url: `local-indexeddb://${rec.id}`,
    file_size: rec.fileSize,
    file_size_formatted: formatBytes(rec.fileSize),
    mime_type: rec.mimeType,
    width: rec.width,
    height: rec.height,
    category: rec.category,
    user_corrected_category: rec.userCorrectedCategory,
    user_corrected_at: rec.userCorrectedAt,
    classification_confidence: rec.confidence,
    confidence: rec.confidence,
    alternatives: rec.alternatives,
    ocr_text: null, // Intentionally never retained, matching Android
    extracted_title: rec.extractedTitle ?? rec.fileName,
    extracted_description: null,
    extracted_date: rec.extractedDate,
    extracted_time: null,
    extracted_location: null,
    extracted_amount: null,
    extracted_currency: null,
    extracted_metadata: { on_device: true, engine: 'tesseract.js+tf-idf' },
    summary: null,
    is_sensitive: false,
    sensitive_types: [],
    duplicate_group_id: null,
    source_app: 'Browser SAF / File Picker',
    status: rec.status === 'trashed' ? 'trashed' : 'classified',
    is_kept: rec.isKept,
    ai_metadata: { on_device: true },
    captured_at: rec.capturedAt,
    uploaded_at: rec.createdAt,
    deleted_at: rec.deletedAt,
    created_at: rec.createdAt,
    updated_at: rec.updatedAt,
  }
}

export async function processAndStoreCandidate(
  candidate: WebLocalImageCandidate,
  onProgress?: (percent: number) => void
): Promise<Screenshot> {
  const file = candidate.file ?? (candidate.fileHandle ? await candidate.fileHandle.getFile() : null)
  if (!file) {
    throw new Error(`Could not read ${candidate.fileName}`)
  }

  const userId = getCurrentLocalUserId()
  onProgress?.(10)

  const [ocrRes, classifier, fileHash, dims] = await Promise.all([
    runInBrowserOcr(file, onProgress),
    getOnDeviceClassifier(),
    computeSha256Hex(file),
    readImageDimensions(file),
  ])

  const classification = ocrRes.success
    ? classifier.classify(ocrRes.fullText, file.name)
    : classifier.classify('', file.name)

  onProgress?.(98)

  const nowIso = new Date().toISOString()
  const existing = await getRecordById(candidate.id)

  const record: StoredScreenshotRecord = {
    id: candidate.id,
    userId,
    folderName: candidate.relativeFolder,
    fileName: file.name,
    mimeType: file.type || candidate.mimeType || 'image/png',
    fileSize: file.size,
    fileHash,
    width: dims.width,
    height: dims.height,
    category: existing?.userCorrectedCategory ?? classification.category,
    userCorrectedCategory: existing?.userCorrectedCategory ?? null,
    userCorrectedAt: existing?.userCorrectedAt ?? null,
    confidence: existing?.userCorrectedCategory ? 1.0 : classification.confidence,
    alternatives: classification.alternatives,
    ocrText: null, // Discard raw OCR text immediately after classification
    extractedTitle: existing?.extractedTitle ?? classification.title ?? file.name,
    extractedDate: existing?.extractedDate ?? classification.eventDate,
    isKept: existing?.isKept ?? false,
    status: 'active',
    capturedAt: new Date(file.lastModified || Date.now()).toISOString(),
    createdAt: existing?.createdAt ?? nowIso,
    updatedAt: nowIso,
    deletedAt: null,
    fileHandle: candidate.fileHandle,
    parentDirHandle: candidate.parentDirHandle,
    // Keep local Blob only in browser IndexedDB when fileHandle isn't present (or as offline thumb fallback)
    localBlob: file,
  }

  await putRecord(record)
  onProgress?.(100)
  return recordToScreenshot(record)
}

export async function processStandaloneFile(
  file: File,
  onProgress?: (percent: number) => void
): Promise<Screenshot> {
  const id = await stableIdFromKey(`${file.name}/${file.size}/${file.lastModified}`)
  return processAndStoreCandidate(
    {
      id,
      fileName: file.name,
      mimeType: file.type || 'image/png',
      sizeBytes: file.size,
      lastModified: file.lastModified || Date.now(),
      relativeFolder: 'Selected Photos',
      file,
    },
    onProgress
  )
}

export async function resolveLocalImageBlob(screenshotId: number): Promise<Blob> {
  const rec = await getRecordById(screenshotId)
  if (!rec) {
    throw new Error('Local photo not found in IndexedDB')
  }
  if (rec.fileHandle) {
    try {
      return await rec.fileHandle.getFile()
    } catch {
      // Fallback to IndexedDB blob if handle permission expired
    }
  }
  if (rec.localBlob) {
    return rec.localBlob
  }
  throw new Error('Photo file handle unavailable')
}

export async function listActiveScreenshots(): Promise<Screenshot[]> {
  const all = await getAllRecordsForUser()
  return all
    .filter((r) => r.status === 'active')
    .sort((a, b) => new Date(b.capturedAt).getTime() - new Date(a.capturedAt).getTime())
    .map(recordToScreenshot)
}

export async function listTrashedRecords(): Promise<StoredScreenshotRecord[]> {
  const all = await getAllRecordsForUser()
  return all
    .filter((r) => r.status === 'trashed')
    .sort((a, b) => new Date(b.deletedAt || b.updatedAt).getTime() - new Date(a.deletedAt || a.updatedAt).getTime())
}

export async function getScreenshotByIdLocal(id: number): Promise<Screenshot> {
  const rec = await getRecordById(id)
  if (!rec) {
    throw new Error(`Photo #${id} not found on this device.`)
  }
  return recordToScreenshot(rec)
}

export async function updateScreenshotLocal(
  id: number,
  patch: {
    is_kept?: boolean
    extracted_title?: string
    extracted_date?: string
    category?: string
  }
): Promise<Screenshot> {
  const rec = await getRecordById(id)
  if (!rec) throw new Error(`Photo #${id} not found`)
  const updated: StoredScreenshotRecord = {
    ...rec,
    isKept: patch.is_kept ?? rec.isKept,
    extractedTitle: patch.extracted_title ?? rec.extractedTitle,
    extractedDate: patch.extracted_date !== undefined ? patch.extracted_date || null : rec.extractedDate,
    category: patch.category ?? rec.category,
    updatedAt: new Date().toISOString(),
  }
  await putRecord(updated)
  return recordToScreenshot(updated)
}

export async function correctCategoryLocal(id: number, newCategory: string): Promise<Screenshot> {
  const rec = await getRecordById(id)
  if (!rec) throw new Error(`Photo #${id} not found`)
  const now = new Date().toISOString()
  const updated: StoredScreenshotRecord = {
    ...rec,
    category: newCategory,
    userCorrectedCategory: newCategory,
    userCorrectedAt: now,
    confidence: 1.0,
    updatedAt: now,
  }
  await putRecord(updated)
  return recordToScreenshot(updated)
}

export async function reanalyzeLocalScreenshot(id: number): Promise<Screenshot> {
  const rec = await getRecordById(id)
  if (!rec) throw new Error(`Photo #${id} not found`)
  const blob = await resolveLocalImageBlob(id)
  const ocrRes = await runInBrowserOcr(blob)
  const classifier = await getOnDeviceClassifier()
  const res = ocrRes.success
    ? classifier.classify(ocrRes.fullText, rec.fileName)
    : classifier.classify('', rec.fileName)

  const updated: StoredScreenshotRecord = {
    ...rec,
    category: res.category,
    confidence: res.confidence,
    alternatives: res.alternatives,
    extractedTitle: res.title ?? rec.extractedTitle,
    extractedDate: res.eventDate ?? rec.extractedDate,
    ocrText: null,
    updatedAt: new Date().toISOString(),
  }
  await putRecord(updated)
  return recordToScreenshot(updated)
}

export async function moveToTrashLocal(id: number): Promise<void> {
  const rec = await getRecordById(id)
  if (!rec) return
  const now = new Date().toISOString()
  await putRecord({
    ...rec,
    status: 'trashed',
    deletedAt: now,
    updatedAt: now,
  })
}

export async function restoreFromTrashLocal(id: number): Promise<void> {
  const rec = await getRecordById(id)
  if (!rec) return
  await putRecord({
    ...rec,
    status: 'active',
    deletedAt: null,
    updatedAt: new Date().toISOString(),
  })
}

export async function permanentDeleteLocal(id: number): Promise<void> {
  await deleteRecordById(id)
}

export async function checkPermanentDeletePermissionLocal(
  id: number
): Promise<{ hasFsAccess: boolean; priorGranted: boolean }> {
  const [rec, folder] = await Promise.all([getRecordById(id), getSelectedFolderInfo()])
  const permHandle = folder?.treeHandle ?? rec?.parentDirHandle ?? rec?.fileHandle
  if (!permHandle?.requestPermission) {
    return { hasFsAccess: false, priorGranted: false }
  }
  const prior = permHandle.queryPermission
    ? await permHandle.queryPermission({ mode: 'readwrite' }).catch(() => 'prompt')
    : 'prompt'
  return {
    hasFsAccess: true,
    priorGranted: prior === 'granted',
  }
}

async function resolveSubdirHandle(
  root: BrowserDirectoryHandle,
  folderName: string
): Promise<BrowserDirectoryHandle | null> {
  if (folderName === root.name) return root
  if (!folderName.startsWith(`${root.name}/`) || !root.getDirectoryHandle) {
    return null
  }
  const parts = folderName.slice(root.name.length + 1).split('/').filter(Boolean)
  let current: BrowserDirectoryHandle = root
  for (const part of parts) {
    if (!current.getDirectoryHandle) return null
    current = await current.getDirectoryHandle(part)
  }
  return current
}

export async function permanentDeleteWithOsPermissionLocal(
  id: number
): Promise<{ usedOsPermission: boolean; deletedFromDisk: boolean }> {
  // Ask OS/browser write permission synchronously before any IndexedDB await
  // so Chromium keeps the button click's transient user activation intact.
  let usedOsPermission = false
  let writeGranted = false
  if (cachedTreeHandle?.requestPermission) {
    usedOsPermission = true
    let perm: 'granted' | 'denied' | 'prompt' = 'denied'
    try {
      perm = await cachedTreeHandle.requestPermission({ mode: 'readwrite' })
    } catch {
      perm = 'denied'
    }
    if (perm !== 'granted') {
      throw new Error('OS_PERMISSION_DENIED')
    }
    writeGranted = true
  }

  const [rec, folder] = await Promise.all([getRecordById(id), getSelectedFolderInfo()])
  if (!rec) {
    return { usedOsPermission, deletedFromDisk: false }
  }

  const permHandle = folder?.treeHandle ?? rec.parentDirHandle ?? rec.fileHandle
  if (!writeGranted && permHandle?.requestPermission) {
    usedOsPermission = true
    let perm: 'granted' | 'denied' | 'prompt' = 'denied'
    try {
      perm = await permHandle.requestPermission({ mode: 'readwrite' })
    } catch {
      perm = 'denied'
    }
    if (perm !== 'granted') {
      throw new Error('OS_PERMISSION_DENIED')
    }
    writeGranted = true
  }

  let deletedFromDisk = false
  if (writeGranted) {
    if (rec.parentDirHandle?.removeEntry) {
      await rec.parentDirHandle.removeEntry(rec.fileName)
      deletedFromDisk = true
    } else if (folder?.treeHandle) {
      const targetDir = await resolveSubdirHandle(folder.treeHandle, rec.folderName).catch(() => null)
      if (targetDir?.removeEntry) {
        await targetDir.removeEntry(rec.fileName)
        deletedFromDisk = true
      } else if (rec.fileHandle?.remove) {
        await rec.fileHandle.remove()
        deletedFromDisk = true
      }
    } else if (rec.fileHandle?.remove) {
      await rec.fileHandle.remove()
      deletedFromDisk = true
    }
  }

  await deleteRecordById(id)
  return { usedOsPermission, deletedFromDisk }
}

export async function checkCategoryDeletePermissionLocal(
  category: string
): Promise<{ count: number; hasFsAccess: boolean; priorGranted: boolean }> {
  const [all, folder] = await Promise.all([getAllRecordsForUser(), getSelectedFolderInfo()])
  const normalized = category.trim().toLowerCase()
  const targets = all.filter(
    (r) => r.status === 'active' && (r.category || 'Other').trim().toLowerCase() === normalized
  )
  const permHandle =
    folder?.treeHandle ??
    targets.find((t) => t.parentDirHandle)?.parentDirHandle ??
    targets.find((t) => t.fileHandle)?.fileHandle
  if (!permHandle?.requestPermission) {
    return { count: targets.length, hasFsAccess: false, priorGranted: false }
  }
  const prior = permHandle.queryPermission
    ? await permHandle.queryPermission({ mode: 'readwrite' }).catch(() => 'prompt')
    : 'prompt'
  return {
    count: targets.length,
    hasFsAccess: true,
    priorGranted: prior === 'granted',
  }
}

export async function permanentDeleteCategoryWithOsPermissionLocal(
  category: string
): Promise<{ deletedCount: number; deletedFromDiskCount: number; usedOsPermission: boolean }> {
  // Ask OS/browser write permission synchronously before any IndexedDB await
  // so Chromium keeps the button click's transient user activation intact.
  let usedOsPermission = false
  let writeGranted = false
  if (cachedTreeHandle?.requestPermission) {
    usedOsPermission = true
    let perm: 'granted' | 'denied' | 'prompt' = 'denied'
    try {
      perm = await cachedTreeHandle.requestPermission({ mode: 'readwrite' })
    } catch {
      perm = 'denied'
    }
    if (perm !== 'granted') {
      throw new Error('OS_PERMISSION_DENIED')
    }
    writeGranted = true
  }

  const [all, folder] = await Promise.all([getAllRecordsForUser(), getSelectedFolderInfo()])
  const normalized = category.trim().toLowerCase()
  const targets = all.filter(
    (r) => r.status === 'active' && (r.category || 'Other').trim().toLowerCase() === normalized
  )
  if (targets.length === 0) {
    return { deletedCount: 0, deletedFromDiskCount: 0, usedOsPermission }
  }

  const permHandle =
    folder?.treeHandle ??
    targets.find((t) => t.parentDirHandle)?.parentDirHandle ??
    targets.find((t) => t.fileHandle)?.fileHandle

  if (!writeGranted && permHandle?.requestPermission) {
    usedOsPermission = true
    let perm: 'granted' | 'denied' | 'prompt' = 'denied'
    try {
      perm = await permHandle.requestPermission({ mode: 'readwrite' })
    } catch {
      perm = 'denied'
    }
    if (perm !== 'granted') {
      throw new Error('OS_PERMISSION_DENIED')
    }
    writeGranted = true
  }

  let deletedFromDiskCount = 0
  for (const rec of targets) {
    let removedFromDisk = false
    if (writeGranted) {
      if (rec.parentDirHandle?.removeEntry) {
        await rec.parentDirHandle.removeEntry(rec.fileName)
        removedFromDisk = true
      } else if (folder?.treeHandle) {
        const targetDir = await resolveSubdirHandle(folder.treeHandle, rec.folderName).catch(
          () => null
        )
        if (targetDir?.removeEntry) {
          await targetDir.removeEntry(rec.fileName)
          removedFromDisk = true
        } else if (rec.fileHandle?.remove) {
          await rec.fileHandle.remove()
          removedFromDisk = true
        }
      } else if (rec.fileHandle?.remove) {
        await rec.fileHandle.remove()
        removedFromDisk = true
      }
    }
    if (removedFromDisk) deletedFromDiskCount += 1
    await deleteRecordById(rec.id)
  }

  return {
    deletedCount: targets.length,
    deletedFromDiskCount,
    usedOsPermission,
  }
}

export async function getAllRecordsForUserExport() {
  return getAllRecordsForUser()
}

export async function recordLocalCleanupJob(
  totalScreenshots: number,
  spaceBytes: number
): Promise<CleanupJob> {
  const db = await openDb()
  const userId = getCurrentLocalUserId()
  const now = new Date().toISOString()
  const job: Omit<CleanupJob, 'id'> = {
    user_id: userId,
    status: 'completed',
    mode: 'manual',
    total_screenshots: totalScreenshots,
    space_reclaimed_bytes: spaceBytes,
    space_reclaimed_mb: Number((spaceBytes / (1024 * 1024)).toFixed(2)),
    started_at: now,
    completed_at: now,
    created_at: now,
  }
  const id = await new Promise<number>((resolve, reject) => {
    const tx = db.transaction(STORE_CLEANUP_JOBS, 'readwrite')
    const req = tx.objectStore(STORE_CLEANUP_JOBS).add(job)
    req.onsuccess = () => resolve(Number(req.result))
    req.onerror = () => reject(req.error ?? new Error('Failed logging cleanup job'))
  })
  return { id, ...job }
}

export async function getLocalCleanupJobs(limit = 20): Promise<CleanupJob[]> {
  const db = await openDb()
  const userId = getCurrentLocalUserId()
  return new Promise((resolve) => {
    const tx = db.transaction(STORE_CLEANUP_JOBS, 'readonly')
    const req = tx.objectStore(STORE_CLEANUP_JOBS).index('userId').getAll(IDBKeyRange.only(userId))
    req.onsuccess = () => {
      const list = ((req.result as CleanupJob[]) ?? []).sort((a, b) => b.id - a.id)
      resolve(list.slice(0, limit))
    }
    req.onerror = () => resolve([])
  })
}
