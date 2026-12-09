import { listActiveScreenshots } from '@/storage/localScreenshotDb'
import type {
  ActivityItem,
  CategoryBreakdown,
  CleanupInsights,
  DashboardPayload,
  DashboardSummary,
} from '@/types/api'

/**
 * Local client-side dashboard metrics computed strictly from browser IndexedDB.
 * Zero screenshot counts, titles, or category totals are queried from PHP/MySQL.
 */
export const dashboardService = {
  async getDashboard(): Promise<DashboardPayload> {
    const [summary, categories, recent_activity] = await Promise.all([
      dashboardService.getSummary(),
      dashboardService.getCategoryBreakdown(),
      dashboardService.getRecentActivity(10).then((r) => r.activity),
    ])
    return { summary, categories, recent_activity }
  },

  async getSummary(): Promise<DashboardSummary> {
    const active = await listActiveScreenshots()
    const dated = active.filter((s) => Boolean(s.extracted_date))
    const unclassified = active.filter((s) => s.category === 'Other')
    const cleanable = active.filter((s) => !s.is_kept)
    const totalBytes = active.reduce((sum, s) => sum + (s.file_size || 0), 0)
    const reclaimBytes = cleanable.reduce((sum, s) => sum + (s.file_size || 0), 0)

    return {
      total_screenshots: active.length,
      dated_screenshots_count: dated.length,
      non_dated_screenshots_count: active.length - dated.length,
      unclassified_screenshots_count: unclassified.length,
      total_storage_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
      cleanable_screenshots_count: cleanable.length,
      estimated_reclaimable_storage_bytes: reclaimBytes,
      estimated_reclaimable_storage_mb: Number((reclaimBytes / (1024 * 1024)).toFixed(2)),
      overdue_reminders_count: 0,
      upcoming_reminders_count: 0,
      recent_screenshots: active.slice(0, 6),
    }
  },

  async getCleanupInsights(): Promise<CleanupInsights> {
    const active = await listActiveScreenshots()
    const cleanable = active.filter((s) => !s.is_kept)
    const bytes = cleanable.reduce((sum, s) => sum + (s.file_size || 0), 0)
    const dated = cleanable.filter((s) => Boolean(s.extracted_date)).length

    return {
      eligible_count: cleanable.length,
      reclaimable_mb: Number((bytes / (1024 * 1024)).toFixed(2)),
      dated_count: dated,
      non_dated_count: cleanable.length - dated,
      recommended_action: cleanable.length > 0 ? 'review' : 'keep',
    }
  },

  async getCategoryBreakdown(): Promise<CategoryBreakdown> {
    const active = await listActiveScreenshots()
    const dated_categories: Record<string, number> = {}
    const non_dated_categories: Record<string, number> = {}

    for (const shot of active) {
      const cat = shot.category || 'Other'
      if (shot.extracted_date) {
        dated_categories[cat] = (dated_categories[cat] ?? 0) + 1
      } else {
        non_dated_categories[cat] = (non_dated_categories[cat] ?? 0) + 1
      }
    }

    return { dated_categories, non_dated_categories }
  },

  async getRecentActivity(limit = 10): Promise<{ activity: ActivityItem[] }> {
    const active = await listActiveScreenshots()
    const activity: ActivityItem[] = active.slice(0, limit).map((shot) => ({
      type: 'classified',
      title: shot.extracted_title || shot.file_name,
      timestamp: shot.updated_at || shot.captured_at,
      description: `Classified on-device into ${shot.category}`,
    }))
    return { activity }
  },
}
