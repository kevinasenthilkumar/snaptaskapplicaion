import { screenshotService, trashService } from '@/services'
import type { Screenshot } from '@/types/api'

/**
 * Fetches every active screenshot in the authenticated user's SnapTask library.
 */
export async function listAllUserScreenshots(): Promise<Screenshot[]> {
  const firstPage = await screenshotService.list({ page: 1, limit: 100 })
  const items = [...firstPage.items]
  const totalPages = Math.max(1, firstPage.total_pages || 1)

  for (let page = 2; page <= totalPages; page += 1) {
    const nextPage = await screenshotService.list({ page, limit: 100 })
    items.push(...nextPage.items)
  }

  return items
}

/**
 * Removes all scanned screenshots from SnapTask folders, categories, and temporary
 * uploaded server copies (`moveToTrash` + `permanentDelete`) while keeping the user's
 * original device/gallery photos completely untouched.
 */
export async function dismissAllSnapTaskScreenshots(): Promise<number> {
  const screenshots = await listAllUserScreenshots()
  let clearedCount = 0

  for (const shot of screenshots) {
    try {
      await screenshotService.moveToTrash(shot.id)
    } catch {
      // Ignore if already soft-deleted and proceed to purge
    }
    try {
      await trashService.permanentDelete(shot.id)
      clearedCount += 1
    } catch {
      // Continue clearing remaining copies
    }
  }

  // Also ensure no temporary trash remnants from dismissed scans remain
  try {
    await trashService.emptyTrash()
  } catch {
    // Best-effort cleanup
  }

  return clearedCount
}
