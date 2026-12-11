export interface PaginationMeta {
  total?: number
  total_mb?: number
  page?: number
  total_pages?: number
}

export interface ApiResponse<T = unknown> {
  success: boolean
  message: string
  data: T
  errors?: Record<string, string[]> | unknown[]
  error_code?: string
  meta?: PaginationMeta | null
}

// ── Auth & User ───────────────────────────────────────────────────────────────
export interface User {
  id: number
  email: string
  name: string
  avatar_url: string | null
  status: string
  created_at: string | null
  updated_at?: string | null
}

export interface AuthTokensPayload {
  user: User
  access_token: string
  refresh_token: string
  token_type: string
  expires_in: number
}

export interface RegisterRequest {
  name: string
  email: string
  password: string
}

export interface LoginRequest {
  email: string
  password: string
  device_name?: string
}

export interface UpdateProfileRequest {
  name?: string
  avatar_url?: string | null
}

export interface ChangePasswordRequest {
  current_password: string
  new_password: string
}

// ── Screenshots ───────────────────────────────────────────────────────────────
export interface AlternativePrediction {
  category: string
  confidence: number
}

export interface Screenshot {
  id: number
  user_id: number
  local_media_id: string | null
  file_name: string
  file_path: string
  file_url: string
  file_size: number
  file_size_formatted: string
  mime_type: string
  width: number | null
  height: number | null
  category: string
  user_corrected_category: string | null
  user_corrected_at: string | null
  classification_confidence: number
  confidence: number
  alternatives: AlternativePrediction[]
  ocr_text: string | null
  extracted_title: string | null
  extracted_description: string | null
  extracted_date: string | null
  extracted_time: string | null
  extracted_location: string | null
  extracted_amount: number | null
  extracted_currency: string | null
  extracted_metadata: Record<string, unknown>
  summary: string | null
  is_sensitive: boolean
  sensitive_types: string[]
  duplicate_group_id: string | null
  source_app: string | null
  status: string
  is_kept: boolean
  ai_metadata: Record<string, unknown> | null
  captured_at: string | null
  uploaded_at: string | null
  deleted_at: string | null
  created_at: string | null
  updated_at: string | null
  similarity_score?: number
}

export interface ScreenshotListResponse {
  items: Screenshot[]
  total: number
  page: number
  limit: number
  total_pages: number
}

export interface ScreenshotSearchResponse {
  total: number
  screenshots: Screenshot[]
}

export interface DuplicateGroup {
  canonical_id?: number
  file_hash?: string
  ids?: number[]
  duplicate_ids?: number[]
  screenshots?: Screenshot[]
}

export interface DuplicateGroupsResponse {
  exact_duplicate_groups: DuplicateGroup[]
  near_duplicate_groups: DuplicateGroup[]
}

export interface ScreenshotStats {
  total_screenshots: number
  categories: Record<string, number>
  kept_count: number
  total_bytes: number
  total_mb: number
}

export interface UpdateScreenshotRequest {
  is_kept?: boolean
  category?: 'dated' | 'non_dated' | 'unclassified'
  extracted_title?: string
  extracted_date?: string
  extracted_time?: string
}

// ── Dashboard ─────────────────────────────────────────────────────────────────
export interface DashboardSummary {
  total_screenshots: number
  dated_screenshots_count: number
  non_dated_screenshots_count: number
  unclassified_screenshots_count: number
  total_storage_mb: number
  cleanable_screenshots_count: number
  estimated_reclaimable_storage_bytes: number
  estimated_reclaimable_storage_mb: number
  overdue_reminders_count: number
  upcoming_reminders_count: number
  recent_screenshots: Screenshot[]
}

export interface CategoryBreakdown {
  dated_categories: Record<string, number>
  non_dated_categories: Record<string, number>
}

export interface ActivityItem {
  type: string
  title: string | null
  timestamp: string | null
  description: string
}

export interface DashboardPayload {
  summary: DashboardSummary
  categories: CategoryBreakdown
  recent_activity: ActivityItem[]
}

export interface CleanupInsights {
  eligible_count: number
  reclaimable_mb: number
  dated_count: number
  non_dated_count: number
  recommended_action: 'review' | 'keep'
}

// ── Dated & Non-Dated Items ───────────────────────────────────────────────────
export type DatedItemCategory =
  | 'ticket'
  | 'bill'
  | 'event'
  | 'reservation'
  | 'appointment'
  | 'deadline'
  | 'travel'
  | 'booking'
  | 'other'
  | 'Tickets & Events'

export type DatedItemPriority = 'low' | 'medium' | 'high'
export type DatedItemStatus = 'active' | 'completed' | 'expired' | 'cancelled'

export interface DatedItem {
  id: number
  user_id: number
  screenshot_id: number
  title: string
  description: string | null
  category: string
  event_date: string
  event_time: string | null
  end_date: string | null
  location: string | null
  amount: number | null
  currency: string
  priority: DatedItemPriority
  status: DatedItemStatus
  reminder_enabled: boolean
  reminder_at: string | null
  is_kept: boolean
  image_url: string | null
  completed_at: string | null
  created_at: string | null
  updated_at: string | null
}

export interface CreateDatedItemRequest {
  title: string
  screenshot_id?: number
  description?: string
  category?: DatedItemCategory
  event_date?: string
  event_time?: string
  end_date?: string
  location?: string
  amount?: number
  currency?: string
  priority?: DatedItemPriority
  reminder_enabled?: boolean
  reminder_at?: string
}

export interface UpdateDatedItemRequest {
  title?: string
  category?: Exclude<DatedItemCategory, 'Tickets & Events'>
  event_date?: string
  event_time?: string
  end_date?: string
  amount?: number
  priority?: DatedItemPriority
  status?: DatedItemStatus
}

export interface ItemTag {
  id: number
  name: string
  color: string
}

export type NonDatedItemCategory =
  | 'recipe'
  | 'design'
  | 'shopping'
  | 'article'
  | 'reference'
  | 'receipt'
  | 'idea'
  | 'other'
  | 'General'

export interface NonDatedItem {
  id: number
  user_id: number
  screenshot_id: number
  title: string
  description: string | null
  category: string
  content_text: string | null
  is_favorite: boolean
  color_label: string
  is_kept: boolean
  image_url: string | null
  tags: ItemTag[]
  ai_metadata: Record<string, unknown> | null
  created_at: string | null
  updated_at: string | null
}

export interface CreateNonDatedItemRequest {
  title: string
  screenshot_id?: number
  category?: NonDatedItemCategory
}

export interface UpdateNonDatedItemRequest {
  title?: string
  category?: Exclude<NonDatedItemCategory, 'General'>
  is_favorite?: boolean
}

// ── Reminders & Notifications ─────────────────────────────────────────────────
export type ReminderStatus = 'pending' | 'triggered' | 'snoozed' | 'completed' | 'cancelled'
export type ReminderFilter = 'all' | 'overdue' | 'today' | 'this_week' | 'upcoming' | 'completed'

export interface Reminder {
  id: number
  user_id: number
  dated_item_id: number | null
  title: string
  note: string | null
  trigger_at: string
  snooze_count: number
  status: ReminderStatus
  snoozed_until: string | null
  completed_at: string | null
  created_at: string | null
  updated_at: string | null
}

export interface CreateReminderRequest {
  title: string
  trigger_at: string
  dated_item_id?: number
  note?: string
}

export interface UpdateReminderRequest {
  title?: string
  status?: ReminderStatus
}

export interface NotificationItem {
  id: number
  user_id: number
  type: string
  title: string
  body: string
  data: Record<string, unknown> | null
  is_read: boolean
  read_at: string | null
  created_at: string | null
}

export interface NotificationListResponse {
  unread_count: number
  notifications: NotificationItem[]
}

// ── Cleanup & Trash ───────────────────────────────────────────────────────────
export interface EligibleCleanupItem {
  id: number
  file_path: string
  file_size: number
  file_size_formatted: string
  image_url: string
  category: string
  extracted_title: string | null
  event_date: string | null
  reason: string
  risk_level: string
  confidence: number
}

export interface CleanupRecommendationsResponse {
  total_eligible: number
  total_bytes: number
  total_mb: number
  dated_items: EligibleCleanupItem[]
  non_dated_items: EligibleCleanupItem[]
  items: EligibleCleanupItem[]
}

export interface CleanupReviewResponse {
  selected_count: number
  total_bytes: number
  total_mb: number
  items: EligibleCleanupItem[]
}

export interface CleanupConfirmResponse {
  job_id: number
  deleted_count: number
  space_reclaimed_bytes: number
  space_reclaimed_mb: number
}

export interface CleanupJob {
  id: number
  user_id: number
  status: string
  mode: string
  total_screenshots: number
  space_reclaimed_bytes: number
  space_reclaimed_mb: number
  started_at: string | null
  completed_at: string | null
  created_at: string | null
}

export interface CleanupStats {
  total_cleanup_runs: number
  total_screenshots_cleaned: number
  total_reclaimed_bytes: number
  total_reclaimed_mb: number
}

export interface TrashItem {
  id: number
  user_id: number
  screenshot_id: number
  original_category: string
  original_title: string | null
  file_size: number
  file_size_formatted: string
  trashed_at: string
  purge_due_at: string
  days_left: number
  is_restored: boolean
  restored_at: string | null
  image_url: string | null
  created_at: string | null
}

export interface TrashListResponse {
  items: TrashItem[]
  total: number
  total_mb: number
  page: number
  total_pages: number
}

// ── Settings & Rules ──────────────────────────────────────────────────────────
export interface UserSettings {
  id: number
  user_id: number
  auto_scan_screenshots: boolean
  auto_categorize: boolean
  default_lead_time_days: number
  cleanup_frequency: 'manual' | 'daily' | 'weekly'
  cleanup_reminders_enabled: boolean
  cleanup_summaries_enabled: boolean
  protect_kept_screenshots: boolean
  ai_organization_enabled: boolean
  share_analytics: boolean
  trash_retention_days: number
  created_at: string | null
  updated_at: string | null
}

export interface UpdateSettingsRequest {
  auto_scan_screenshots?: boolean
  auto_categorize?: boolean
  cleanup_reminders_enabled?: boolean
  cleanup_summaries_enabled?: boolean
  protect_kept_screenshots?: boolean
  cleanup_frequency?: 'manual' | 'daily' | 'weekly'
  trash_retention_days?: number
}

export interface AutomationSettings {
  id: number
  user_id: number
  mode: 'daily' | 'manual'
  daily_time: string | null
  requires_consent: boolean
  last_run_at: string | null
  next_run_at: string | null
  created_at: string | null
  updated_at: string | null
}

export interface UpdateAutomationRequest {
  mode: 'daily' | 'manual'
  daily_time?: string
  requires_consent?: boolean
}

export type CleanupRuleItemType = 'dated' | 'non_dated' | 'receipts' | 'tickets' | 'all'

export interface CleanupRule {
  id: number
  user_id: number
  rule_name: string
  item_type: CleanupRuleItemType
  retention_days: number
  notify_days_before: number
  is_active: boolean
  created_at: string | null
  updated_at: string | null
}

export interface SaveCleanupRuleRequest {
  rule_name: string
  item_type: CleanupRuleItemType
  retention_days: number
  notify_days_before: number
}

export interface PrivacySettings {
  ai_organization_enabled: boolean
  share_analytics: boolean
  photos_and_videos_access: string
  notifications_permission: string
}

export interface UpdatePrivacyRequest {
  ai_organization_enabled?: boolean
  share_analytics?: boolean
}

// ── Gamification ──────────────────────────────────────────────────────────────
export interface GameSession {
  id: number
  user_id: number
  game_type: string
  status: string
  total_items: number
  completed_items: number
  score: number
  created_at?: string | null
  completed_at?: string | null
}

export interface StreakDay {
  id: number
  completion_date: string
  qualifying_game_type: string
  created_at?: string
}

export interface GameStreak {
  current_streak: number
  longest_streak: number
  last_completed_date: string | null
  streak_days?: StreakDay[]
}

export interface PuzzleOption {
  id: string
  label: string
  icon?: string
  symbol?: string
  color?: string
}

export interface GeneratedPuzzle {
  puzzle_id: string
  type: string
  game_type?: string
  source?: string
  title: string
  instructions: string
  images: string[]
  image_ref?: string | null
  image_url?: string | null
  options: PuzzleOption[]
  correct_answer: string
  difficulty: string
  explanation: string
  puzzle_data?: Record<string, unknown>
}

export interface PuzzleQuestion {
  id: string
  title?: string
  question: string
  options: string[]
  correct_answer: string
  explanation: string
  difficulty: string
  type: string
  visual_subtype?: string | null
  visual_hint?: string | null
  image_ref?: string | null
  image_url?: string | null
}
