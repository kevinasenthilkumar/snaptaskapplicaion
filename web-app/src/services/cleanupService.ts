import {
  formatBytes,
  getLocalCleanupJobs,
  listActiveScreenshots,
  moveToTrashLocal,
  recordLocalCleanupJob,
} from '@/storage/localScreenshotDb'
import type {
  CleanupConfirmResponse,
  CleanupJob,
  CleanupRecommendationsResponse,
  CleanupReviewResponse,
  CleanupStats,
  EligibleCleanupItem,
} from '@/types/api'

function toEligibleItem(shot: Awaited<ReturnType<typeof listActiveScreenshots>>[number]): EligibleCleanupItem {
  return {
    id: shot.id,
    file_path: shot.file_path,
    file_size: shot.file_size,
    file_size_formatted: formatBytes(shot.file_size),
    image_url: shot.file_url,
    category: shot.category,
    extracted_title: shot.extracted_title || shot.file_name,
    event_date: shot.extracted_date,
    reason: shot.extracted_date
      ? `Event/record date ${shot.extracted_date}`
      : `Stored in ${shot.category}`,
    risk_level: 'low',
    confidence: shot.confidence,
  }
}

/**
 * Local IndexedDB cleanup recommendation and execution service (zero server communication).
 */
export const cleanupService = {
  async getRecommendations(): Promise<CleanupRecommendationsResponse> {
    const active = await listActiveScreenshots()
    const eligibleShots = active.filter((s) => !s.is_kept)
    const items = eligibleShots.map(toEligibleItem)
    const dated_items = items.filter((i) => Boolean(i.event_date))
    const non_dated_items = items.filter((i) => !i.event_date)
    const total_bytes = items.reduce((sum, i) => sum + (i.file_size || 0), 0)

    return {
      total_eligible: items.length,
      total_bytes,
      total_mb: Number((total_bytes / (1024 * 1024)).toFixed(2)),
      dated_items,
      non_dated_items,
      items,
    }
  },

  async review(screenshotIds: number[]): Promise<CleanupReviewResponse> {
    const idSet = new Set(screenshotIds)
    const active = await listActiveScreenshots()
    const items = active.filter((s) => idSet.has(s.id)).map(toEligibleItem)
    const total_bytes = items.reduce((sum, i) => sum + (i.file_size || 0), 0)
    return {
      selected_count: items.length,
      total_bytes,
      total_mb: Number((total_bytes / (1024 * 1024)).toFixed(2)),
      items,
    }
  },

  async confirm(
    screenshotIds: number[],
    _mode: 'manual' | 'auto' = 'manual'
  ): Promise<CleanupConfirmResponse> {
    const idSet = new Set(screenshotIds)
    const active = await listActiveScreenshots()
    const targets = active.filter((s) => idSet.has(s.id))
    let spaceBytes = 0

    for (const target of targets) {
      spaceBytes += target.file_size || 0
      await moveToTrashLocal(target.id)
    }

    const job = await recordLocalCleanupJob(targets.length, spaceBytes)

    return {
      job_id: job.id,
      deleted_count: targets.length,
      space_reclaimed_bytes: spaceBytes,
      space_reclaimed_mb: Number((spaceBytes / (1024 * 1024)).toFixed(2)),
    }
  },

  async cancel(): Promise<{ success: true }> {
    return { success: true }
  },

  async getHistory(limit = 20): Promise<CleanupJob[]> {
    return getLocalCleanupJobs(limit)
  },

  async getStats(): Promise<CleanupStats> {
    const jobs = await getLocalCleanupJobs(100)
    const totalCleaned = jobs.reduce((sum, j) => sum + (j.total_screenshots || 0), 0)
    const totalBytes = jobs.reduce((sum, j) => sum + (j.space_reclaimed_bytes || 0), 0)
    return {
      total_cleanup_runs: jobs.length,
      total_screenshots_cleaned: totalCleaned,
      total_reclaimed_bytes: totalBytes,
      total_reclaimed_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
    }
  },
}
