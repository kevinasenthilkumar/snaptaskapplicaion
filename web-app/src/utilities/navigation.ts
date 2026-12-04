export const ROUTES = {
  // Public / Onboarding
  WELCOME: '/welcome',
  LOGIN: '/login',
  REGISTER: '/register',
  ONBOARDING: '/onboarding',
  PROFILE_SETUP: '/profile-setup',

  // Core Authenticated Workspace
  HOME: '/',
  AI_HUB: '/ai',
  SCAN: '/scan',
  DATED_LIBRARY: '/library/dated',
  NON_DATED_LIBRARY: '/library/non-dated',
  SCREENSHOT_DETAIL: '/screenshots/:id',
  NON_DATED_DETAIL: '/non-dated/:id',
  DUPLICATES: '/duplicates',

  // Scheduling & Inbox
  REMINDERS: '/reminders',
  NOTIFICATIONS: '/notifications',

  // Cleanup & Trash
  CLEANUP_REVIEW: '/cleanup/review',
  RECENTLY_DELETED: '/trash',

  // Gamification
  GAME: '/game',
  GAME_STREAK: '/game/streak',

  // Settings & Account
  SETTINGS: '/settings',
  AUTOMATION_SETTINGS: '/settings/automation',
  CLEANUP_RULES: '/settings/rules',
  PERMISSIONS_PRIVACY: '/settings/privacy',
  PROFILE: '/profile',

  // Design System Preview (Component & Layout Kitchen Sink)
  DESIGN_SYSTEM: '/design-system',
} as const

export const SCREENSHOT_CATEGORIES = [
  'Tickets',
  'Travel',
  'Bills & Payments',
  'Receipts & Orders',
  'Shopping',
  'Food & Recipes',
  'Study & Notes',
  'Chats & Social',
  'Maps & Places',
  'Other',
] as const

export type ScreenshotCategory = (typeof SCREENSHOT_CATEGORIES)[number]
