import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  AutomationSettings,
  CleanupRule,
  PrivacySettings,
  SaveCleanupRuleRequest,
  UpdateAutomationRequest,
  UpdatePrivacyRequest,
  UpdateSettingsRequest,
  UserSettings,
} from '@/types/api'

export const settingsService = {
  async getSettings(): Promise<UserSettings> {
    const data = await unwrapApi<{ settings: UserSettings }>(apiClient.get('/settings'))
    return data.settings
  },

  async updateSettings(payload: UpdateSettingsRequest): Promise<UserSettings> {
    const data = await unwrapApi<{ settings: UserSettings }>(apiClient.put('/settings', payload))
    return data.settings
  },

  async getAutomation(): Promise<AutomationSettings> {
    const data = await unwrapApi<{ automation: AutomationSettings }>(
      apiClient.get('/settings/automation')
    )
    return data.automation
  },

  async updateAutomation(payload: UpdateAutomationRequest): Promise<AutomationSettings> {
    const data = await unwrapApi<{ automation: AutomationSettings }>(
      apiClient.put('/settings/automation', payload)
    )
    return data.automation
  },

  async getCleanupRules(): Promise<CleanupRule[]> {
    const data = await unwrapApi<{ rules: CleanupRule[] }>(apiClient.get('/settings/cleanup-rules'))
    return data.rules
  },

  async createCleanupRule(payload: SaveCleanupRuleRequest): Promise<CleanupRule> {
    const data = await unwrapApi<{ rule: CleanupRule }>(
      apiClient.post('/settings/cleanup-rules', payload)
    )
    return data.rule
  },

  async updateCleanupRule(id: number, payload: SaveCleanupRuleRequest): Promise<CleanupRule> {
    const data = await unwrapApi<{ rule: CleanupRule }>(
      apiClient.put(`/settings/cleanup-rules/${id}`, payload)
    )
    return data.rule
  },

  deleteCleanupRule(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/settings/cleanup-rules/${id}`))
  },

  async getPrivacy(): Promise<PrivacySettings> {
    const data = await unwrapApi<{ privacy: PrivacySettings }>(apiClient.get('/settings/privacy'))
    return data.privacy
  },

  async updatePrivacy(payload: UpdatePrivacyRequest): Promise<PrivacySettings> {
    const data = await unwrapApi<{ privacy: PrivacySettings }>(
      apiClient.put('/settings/privacy', payload)
    )
    return data.privacy
  },
}
