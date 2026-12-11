import {
  formatBytes,
  listTrashedRecords,
  permanentDeleteWithOsPermissionLocal,
  restoreFromTrashLocal,
} from '@/storage/localScreenshotDb'
import type { TrashItem, TrashListResponse } from '@/types/api'

/**
 * Local IndexedDB recovery / trash service matching Android's RecentlyDeletedScreen.
 */
export const trashService = {
  async list(page = 1, limit = 30): Promise<TrashListResponse> {
    const trashed = await listTrashedRecords()
    const offset = (page - 1) * limit
    const slice = trashed.slice(offset, offset + limit)
    const totalBytes = trashed.reduce((sum, r) => sum + (r.fileSize || 0), 0)

    const items: TrashItem[] = slice.map((r) => {
      const trashedAt = r.deletedAt || r.updatedAt
      return {
        id: r.id,
        user_id: r.userId,
        screenshot_id: r.id,
        original_category: r.category,
        original_title: r.extractedTitle || r.fileName,
        file_size: r.fileSize,
        file_size_formatted: formatBytes(r.fileSize),
        trashed_at: trashedAt,
        purge_due_at: trashedAt,
        days_left: 30,
        is_restored: false,
        restored_at: null,
        image_url: null,
        created_at: r.createdAt,
      }
    })

    return {
      items,
      total: trashed.length,
      total_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
      page,
      total_pages: Math.max(1, Math.ceil(trashed.length / limit)),
    }
  },

  async restore(screenshotId: number): Promise<{ success: true }> {
    await restoreFromTrashLocal(screenshotId)
    return { success: true }
  },

  async restoreAll(): Promise<{ restored_count: number }> {
    const trashed = await listTrashedRecords()
    for (const rec of trashed) {
      await restoreFromTrashLocal(rec.id)
    }
    return { restored_count: trashed.length }
  },

  async permanentDelete(screenshotId: number): Promise<{ success: true }> {
    await permanentDeleteWithOsPermissionLocal(screenshotId)
    return { success: true }
  },

  async emptyTrash(): Promise<{ deleted_count: number }> {
    const trashed = await listTrashedRecords()
    let deletedCount = 0
    for (const rec of trashed) {
      await permanentDeleteWithOsPermissionLocal(rec.id)
      deletedCount += 1
    }
    return { deleted_count: deletedCount }
  },
}
