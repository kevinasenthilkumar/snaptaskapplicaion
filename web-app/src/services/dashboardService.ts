import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  ActivityItem,
  CategoryBreakdown,
  CleanupInsights,
  DashboardPayload,
  DashboardSummary,
} from '@/types/api'

export const dashboardService = {
  getDashboard(): Promise<DashboardPayload> {
    return unwrapApi(apiClient.get('/dashboard'))
  },

  getSummary(): Promise<DashboardSummary> {
    return unwrapApi(apiClient.get('/dashboard/summary'))
  },

  getCleanupInsights(): Promise<CleanupInsights> {
    return unwrapApi(apiClient.get('/dashboard/cleanup-insights'))
  },

  getCategoryBreakdown(): Promise<CategoryBreakdown> {
    return unwrapApi(apiClient.get('/dashboard/category-breakdown'))
  },

  getRecentActivity(limit = 10): Promise<{ activity: ActivityItem[] }> {
    return unwrapApi(apiClient.get('/dashboard/recent-activity', { params: { limit } }))
  },
}
