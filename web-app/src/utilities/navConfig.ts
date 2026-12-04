import type { ComponentType } from 'react'
import {
  Bell,
  Bookmark,
  BrainCircuit,
  CalendarClock,
  Clock3,
  CopyCheck,
  Flame,
  Gamepad2,
  Home,
  LayoutGrid,
  ListChecks,
  Palette,
  Settings,
  ShieldCheck,
  Sparkles,
  Trash2,
  UploadCloud,
  User,
  Zap,
} from 'lucide-react'
import { ROUTES } from '@/utilities/navigation'

export interface NavItemConfig {
  label: string
  to: string
  icon: ComponentType<{ className?: string }>
  badge?: string
}

export interface NavSectionConfig {
  title: string
  items: NavItemConfig[]
}

export const SIDEBAR_SECTIONS: NavSectionConfig[] = [
  {
    title: 'Workspace',
    items: [
      { label: 'Home Dashboard', to: ROUTES.HOME, icon: Home },
      { label: 'AI & Semantic Search', to: ROUTES.AI_HUB, icon: BrainCircuit },
      { label: 'Upload & Scan', to: ROUTES.SCAN, icon: UploadCloud },
      { label: 'Dated Library', to: ROUTES.DATED_LIBRARY, icon: CalendarClock },
      { label: 'Non-Dated Vault', to: ROUTES.NON_DATED_LIBRARY, icon: Bookmark },
      { label: 'Duplicates', to: ROUTES.DUPLICATES, icon: CopyCheck },
    ],
  },
  {
    title: 'Clean & Organize',
    items: [
      { label: 'Cleanup Review', to: ROUTES.CLEANUP_REVIEW, icon: Sparkles },
      { label: 'Recently Deleted', to: ROUTES.RECENTLY_DELETED, icon: Trash2 },
      { label: 'Reminders', to: ROUTES.REMINDERS, icon: Clock3 },
      { label: 'Notifications', to: ROUTES.NOTIFICATIONS, icon: Bell },
    ],
  },
  {
    title: 'Daily Game',
    items: [
      { label: 'Daily Challenge', to: ROUTES.GAME, icon: Gamepad2 },
      { label: 'Streak Calendar', to: ROUTES.GAME_STREAK, icon: Flame },
    ],
  },
  {
    title: 'Preferences',
    items: [
      { label: 'Settings', to: ROUTES.SETTINGS, icon: Settings },
      { label: 'Automation', to: ROUTES.AUTOMATION_SETTINGS, icon: Zap },
      { label: 'Cleanup Rules', to: ROUTES.CLEANUP_RULES, icon: ListChecks },
      { label: 'Privacy & Access', to: ROUTES.PERMISSIONS_PRIVACY, icon: ShieldCheck },
      { label: 'My Profile', to: ROUTES.PROFILE, icon: User },
      { label: 'Design System', to: ROUTES.DESIGN_SYSTEM, icon: Palette },
    ],
  },
]

export const MOBILE_BOTTOM_TABS: NavItemConfig[] = [
  { label: 'Home', to: ROUTES.HOME, icon: Home },
  { label: 'Library', to: ROUTES.DATED_LIBRARY, icon: LayoutGrid },
  { label: 'Upload', to: ROUTES.SCAN, icon: UploadCloud },
  { label: 'Game', to: ROUTES.GAME, icon: Gamepad2 },
  { label: 'Settings', to: ROUTES.SETTINGS, icon: Settings },
]

export const ROUTE_TITLES: Record<string, string> = {
  [ROUTES.HOME]: 'Home Dashboard',
  [ROUTES.AI_HUB]: 'AI & Semantic Search',
  [ROUTES.SCAN]: 'Upload & AI Scan',
  [ROUTES.DATED_LIBRARY]: 'Dated Screenshots',
  [ROUTES.NON_DATED_LIBRARY]: 'Non-Dated Vault',
  [ROUTES.DUPLICATES]: 'Duplicate Inspector',
  [ROUTES.REMINDERS]: 'Reminders',
  [ROUTES.NOTIFICATIONS]: 'Notifications',
  [ROUTES.CLEANUP_REVIEW]: 'Cleanup Review',
  [ROUTES.RECENTLY_DELETED]: 'Recently Deleted',
  [ROUTES.GAME]: 'Daily Challenge',
  [ROUTES.GAME_STREAK]: 'Daily Streak Calendar',
  [ROUTES.SETTINGS]: 'Settings',
  [ROUTES.AUTOMATION_SETTINGS]: 'Automation',
  [ROUTES.CLEANUP_RULES]: 'Cleanup Rules',
  [ROUTES.PERMISSIONS_PRIVACY]: 'Permissions & Privacy',
  [ROUTES.PROFILE]: 'My Profile',
  [ROUTES.ONBOARDING]: 'How SnapTask Works',
  [ROUTES.PROFILE_SETUP]: 'Profile Setup',
  [ROUTES.DESIGN_SYSTEM]: 'Design System Showcase',
}
