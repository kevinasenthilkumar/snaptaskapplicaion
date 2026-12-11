import {
  checkCategoryDeletePermissionLocal,
  checkPermanentDeletePermissionLocal,
  correctCategoryLocal,
  getAllRecordsForUserExport,
  getScreenshotByIdLocal,
  listActiveScreenshots,
  moveToTrashLocal,
  permanentDeleteCategoryWithOsPermissionLocal,
  permanentDeleteWithOsPermissionLocal,
  processAndStoreCandidate,
  processStandaloneFile,
  reanalyzeLocalScreenshot,
  updateScreenshotLocal,
  type WebLocalImageCandidate,
} from '@/storage/localScreenshotDb'
import type {
  DuplicateGroup,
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

/**
 * Strictly client-side screenshot service backed by browser IndexedDB,
 * File System Access API / local file picker, Tesseract.js OCR, and OnDeviceModelClassifier.
 * Holds zero reference to `apiClient` so no photo bytes, URIs, or OCR text ever leave the browser.
 */
export const screenshotService = {
  async upload(file: File, options?: UploadScreenshotOptions): Promise<Screenshot> {
    return processStandaloneFile(file, options?.onUploadProgress)
  },

  async scanCandidate(
    candidate: WebLocalImageCandidate,
    onProgress?: (percent: number) => void
  ): Promise<Screenshot> {
    return processAndStoreCandidate(candidate, onProgress)
  },

  async list(params?: ListScreenshotsParams): Promise<ScreenshotListResponse> {
    let items = await listActiveScreenshots()
    if (params?.category && params.category !== 'all' && params.category !== 'All') {
      items = items.filter((s) => s.category.toLowerCase() === params.category!.toLowerCase())
    }
    if (params?.is_kept !== undefined) {
      items = items.filter((s) => s.is_kept === params.is_kept)
    }
    const limit = params?.limit ?? 20
    const page = params?.page ?? 1
    const total = items.length
    const totalPages = Math.max(1, Math.ceil(total / limit))
    const offset = (page - 1) * limit
    return {
      items: items.slice(offset, offset + limit),
      total,
      page,
      limit,
      total_pages: totalPages,
    }
  },

  async getById(id: number): Promise<Screenshot> {
    return getScreenshotByIdLocal(id)
  },

  async update(id: number, payload: UpdateScreenshotRequest): Promise<Screenshot> {
    return updateScreenshotLocal(id, payload)
  },

  async moveToTrash(id: number): Promise<{ success: true }> {
    await moveToTrashLocal(id)
    return { success: true }
  },

  async analyze(id: number): Promise<Screenshot> {
    return reanalyzeLocalScreenshot(id)
  },

  async bulkAnalyze(
    screenshotIds: number[]
  ): Promise<{ analyzed_count: number; screenshots: Screenshot[] }> {
    const out: Screenshot[] = []
    for (const id of screenshotIds) {
      out.push(await reanalyzeLocalScreenshot(id))
    }
    return { analyzed_count: out.length, screenshots: out }
  },

  async search(query: string): Promise<ScreenshotSearchResponse> {
    const q = query.trim().toLowerCase()
    const active = await listActiveScreenshots()
    if (!q) {
      return { total: active.length, screenshots: active }
    }
    const matches = active.filter((s) =>
      [s.extracted_title, s.file_name, s.category, s.extracted_date, s.file_path]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
        .includes(q)
    )
    return { total: matches.length, screenshots: matches }
  },

  async searchSemantic(query: string): Promise<ScreenshotSearchResponse> {
    const tokens = query
      .trim()
      .toLowerCase()
      .split(/\s+/)
      .filter((t) => t.length >= 2)
    const active = await listActiveScreenshots()
    if (tokens.length === 0) {
      return { total: 0, screenshots: [] }
    }

    const scored = active
      .map((shot) => {
        const hay = [shot.extracted_title, shot.file_name, shot.category, shot.extracted_date]
          .filter(Boolean)
          .join(' ')
          .toLowerCase()
        let hits = 0
        for (const tok of tokens) {
          if (hay.includes(tok)) hits += 1
        }
        const score = hits / tokens.length
        return { ...shot, similarity_score: score }
      })
      .filter((s) => (s.similarity_score ?? 0) > 0)
      .sort((a, b) => (b.similarity_score ?? 0) - (a.similarity_score ?? 0))

    return { total: scored.length, screenshots: scored }
  },

  async getDuplicates(): Promise<DuplicateGroupsResponse> {
    const allRecords = (await getAllRecordsForUserExport()).filter((r) => r.status === 'active')
    const activeScreenshots = await listActiveScreenshots()
    const shotById = new Map(activeScreenshots.map((s) => [s.id, s]))

    const byHash = new Map<string, number[]>()
    for (const rec of allRecords) {
      if (!rec.fileHash) continue
      const list = byHash.get(rec.fileHash) ?? []
      list.push(rec.id)
      byHash.set(rec.fileHash, list)
    }

    const exactGroups: DuplicateGroup[] = []
    for (const [hash, ids] of byHash.entries()) {
      if (ids.length > 1) {
        const shots = ids.map((id) => shotById.get(id)).filter(Boolean) as Screenshot[]
        exactGroups.push({
          canonical_id: ids[0],
          file_hash: hash,
          ids,
          duplicate_ids: ids.slice(1),
          screenshots: shots,
        })
      }
    }

    return {
      exact_duplicate_groups: exactGroups,
      near_duplicate_groups: [],
    }
  },

  async correctCategory(id: number, category: string): Promise<Screenshot> {
    return correctCategoryLocal(id, category)
  },

  async checkPermanentDeletePermission(
    id: number
  ): Promise<{ hasFsAccess: boolean; priorGranted: boolean }> {
    return checkPermanentDeletePermissionLocal(id)
  },

  async permanentDeleteWithOsPermission(
    id: number
  ): Promise<{ usedOsPermission: boolean; deletedFromDisk: boolean }> {
    return permanentDeleteWithOsPermissionLocal(id)
  },

  async checkCategoryDeletePermission(
    category: string
  ): Promise<{ count: number; hasFsAccess: boolean; priorGranted: boolean }> {
    return checkCategoryDeletePermissionLocal(category)
  },

  async permanentDeleteCategoryWithOsPermission(
    category: string
  ): Promise<{ deletedCount: number; deletedFromDiskCount: number; usedOsPermission: boolean }> {
    return permanentDeleteCategoryWithOsPermissionLocal(category)
  },

  async getStats(): Promise<ScreenshotStats> {
    const active = await listActiveScreenshots()
    const categories: Record<string, number> = {}
    let totalBytes = 0
    let keptCount = 0

    for (const s of active) {
      const cat = s.category || 'Other'
      categories[cat] = (categories[cat] ?? 0) + 1
      totalBytes += s.file_size || 0
      if (s.is_kept) keptCount += 1
    }

    return {
      total_screenshots: active.length,
      categories,
      kept_count: keptCount,
      total_bytes: totalBytes,
      total_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
    }
  },
}
