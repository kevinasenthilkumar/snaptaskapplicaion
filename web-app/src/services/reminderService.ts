import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  CreateReminderRequest,
  Reminder,
  ReminderFilter,
  UpdateReminderRequest,
} from '@/types/api'

export interface ReminderListResponse {
  total: number
  filter: string
  reminders: Reminder[]
}

export const reminderService = {
  list(filter: ReminderFilter = 'all', limit = 50): Promise<ReminderListResponse> {
    return unwrapApi(apiClient.get('/reminders', { params: { filter, limit } }))
  },

  async getById(id: number): Promise<Reminder> {
    const data = await unwrapApi<{ reminder: Reminder }>(apiClient.get(`/reminders/${id}`))
    return data.reminder
  },

  async create(payload: CreateReminderRequest): Promise<Reminder> {
    const data = await unwrapApi<{ reminder: Reminder }>(apiClient.post('/reminders', payload))
    return data.reminder
  },

  async update(id: number, payload: UpdateReminderRequest): Promise<Reminder> {
    const data = await unwrapApi<{ reminder: Reminder }>(apiClient.put(`/reminders/${id}`, payload))
    return data.reminder
  },

  async snooze(
    id: number,
    options: { minutes?: number; snoozed_until?: string } = { minutes: 60 }
  ): Promise<Reminder> {
    const data = await unwrapApi<{ reminder: Reminder }>(
      apiClient.post(`/reminders/${id}/snooze`, options)
    )
    return data.reminder
  },

  async complete(id: number): Promise<Reminder> {
    const data = await unwrapApi<{ reminder: Reminder }>(
      apiClient.post(`/reminders/${id}/complete`)
    )
    return data.reminder
  },

  remove(id: number): Promise<unknown> {
    return unwrapApi(apiClient.delete(`/reminders/${id}`))
  },
}
