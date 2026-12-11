import type { ComponentType } from 'react'
import {
  Bot,
  Flame,
  FolderOpen,
  Gamepad2,
  Home,
  LayoutGrid,
  ListChecks,
  Palette,
  Settings,
  ShieldCheck,
  Sparkles,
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
      { label: 'Select Folder', to: ROUTES.SCAN, icon: FolderOpen },
      { label: 'Category Library', to: ROUTES.DATED_LIBRARY, icon: LayoutGrid },
      { label: 'AI Search', to: ROUTES.AI_ASSISTANT, icon: Bot },
    ],
  },
  {
    title: 'Clean & Organize',
    items: [
      { label: 'Cleanup Review', to: ROUTES.CLEANUP_REVIEW, icon: Sparkles },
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
  { label: 'AI Search', to: ROUTES.AI_ASSISTANT, icon: Bot },
  { label: 'Library', to: ROUTES.DATED_LIBRARY, icon: LayoutGrid },
  { label: 'Game', to: ROUTES.GAME, icon: Gamepad2 },
  { label: 'Settings', to: ROUTES.SETTINGS, icon: Settings },
]

export const ROUTE_TITLES: Record<string, string> = {
  [ROUTES.HOME]: 'Home Dashboard',
  [ROUTES.SCAN]: 'Select Folder & AI Scan',
  [ROUTES.DATED_LIBRARY]: 'Photo Library',
  [ROUTES.AI_ASSISTANT]: 'AI Search',
  [ROUTES.CLEANUP_REVIEW]: 'Cleanup Review',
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
