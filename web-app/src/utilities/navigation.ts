export const ROUTES = {
  // Public / Onboarding
  WELCOME: '/welcome',
  LOGIN: '/login',
  REGISTER: '/register',
  ONBOARDING: '/onboarding',
  PROFILE_SETUP: '/profile-setup',

  // Core Authenticated Workspace
  HOME: '/',
  SCAN: '/scan',
  DATED_LIBRARY: '/library/dated',
  AI_ASSISTANT: '/assistant',
  SCREENSHOT_DETAIL: '/screenshots/:id',

  // Cleanup
  CLEANUP_REVIEW: '/cleanup/review',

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
