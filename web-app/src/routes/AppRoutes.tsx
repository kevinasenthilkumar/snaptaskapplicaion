import { lazy, Suspense } from 'react'
import { Loader2 } from 'lucide-react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShellLayout } from '@/layouts/AppShellLayout'
import { AuthLayout } from '@/layouts/AuthLayout'
import { ProtectedRoute, PublicOnlyRoute } from '@/routes/RouteGuards'
import { ROUTES } from '@/utilities/navigation'

// Route-level code splitting for fast initial load & compact vendor chunks
const WelcomePage = lazy(() =>
  import('@/pages/auth/WelcomePage').then((m) => ({ default: m.WelcomePage }))
)
const LoginPage = lazy(() =>
  import('@/pages/auth/LoginPage').then((m) => ({ default: m.LoginPage }))
)
const RegisterPage = lazy(() =>
  import('@/pages/auth/RegisterPage').then((m) => ({ default: m.RegisterPage }))
)
const ProfileSetupPage = lazy(() =>
  import('@/pages/auth/ProfileSetupPage').then((m) => ({ default: m.ProfileSetupPage }))
)
const OnboardingPage = lazy(() =>
  import('@/pages/auth/OnboardingPage').then((m) => ({ default: m.OnboardingPage }))
)
const MyProfilePage = lazy(() =>
  import('@/pages/auth/MyProfilePage').then((m) => ({ default: m.MyProfilePage }))
)

const HomeDashboardPage = lazy(() =>
  import('@/pages/HomeDashboardPage').then((m) => ({ default: m.HomeDashboardPage }))
)
const AiAssistantPage = lazy(() =>
  import('@/pages/AiAssistantPage').then((m) => ({ default: m.AiAssistantPage }))
)
const ScanPage = lazy(() => import('@/pages/ScanPage').then((m) => ({ default: m.ScanPage })))
const DatedLibraryPage = lazy(() =>
  import('@/pages/DatedLibraryPage').then((m) => ({ default: m.DatedLibraryPage }))
)
const NonDatedLibraryPage = lazy(() =>
  import('@/pages/NonDatedLibraryPage').then((m) => ({ default: m.NonDatedLibraryPage }))
)
const ScreenshotDetailPage = lazy(() =>
  import('@/pages/ScreenshotDetailPage').then((m) => ({ default: m.ScreenshotDetailPage }))
)
const NonDatedDetailPage = lazy(() =>
  import('@/pages/NonDatedDetailPage').then((m) => ({ default: m.NonDatedDetailPage }))
)
const DuplicatesPage = lazy(() =>
  import('@/pages/DuplicatesPage').then((m) => ({ default: m.DuplicatesPage }))
)
const RemindersPage = lazy(() =>
  import('@/pages/RemindersPage').then((m) => ({ default: m.RemindersPage }))
)
const NotificationsPage = lazy(() =>
  import('@/pages/NotificationsPage').then((m) => ({ default: m.NotificationsPage }))
)
const CleanupReviewPage = lazy(() =>
  import('@/pages/CleanupReviewPage').then((m) => ({ default: m.CleanupReviewPage }))
)
const TrashPage = lazy(() => import('@/pages/TrashPage').then((m) => ({ default: m.TrashPage })))
const DailyGamePage = lazy(() =>
  import('@/pages/DailyGamePage').then((m) => ({ default: m.DailyGamePage }))
)
const StreakCalendarPage = lazy(() =>
  import('@/pages/StreakCalendarPage').then((m) => ({ default: m.StreakCalendarPage }))
)
const SettingsPage = lazy(() =>
  import('@/pages/SettingsPage').then((m) => ({ default: m.SettingsPage }))
)
const AutomationSettingsPage = lazy(() =>
  import('@/pages/AutomationSettingsPage').then((m) => ({ default: m.AutomationSettingsPage }))
)
const CleanupRulesPage = lazy(() =>
  import('@/pages/CleanupRulesPage').then((m) => ({ default: m.CleanupRulesPage }))
)
const PermissionsPrivacyPage = lazy(() =>
  import('@/pages/PermissionsPrivacyPage').then((m) => ({ default: m.PermissionsPrivacyPage }))
)
const DesignSystemPage = lazy(() =>
  import('@/pages/DesignSystemPage').then((m) => ({ default: m.DesignSystemPage }))
)
const NotFoundPage = lazy(() =>
  import('@/pages/NotFoundPage').then((m) => ({ default: m.NotFoundPage }))
)

function RouteLoadingFallback() {
  return (
    <div className="flex min-h-[260px] items-center justify-center gap-2 text-xs text-slate-muted">
      <Loader2 className="h-4 w-4 animate-spin text-gold-primary" />
      <span>Loading view...</span>
    </div>
  )
}

export function AppRoutes() {
  return (
    <Suspense fallback={<RouteLoadingFallback />}>
      <Routes>
        {/* Guest / Public-Only Entry Flow */}
        <Route element={<PublicOnlyRoute />}>
          <Route element={<AuthLayout />}>
            <Route path={ROUTES.WELCOME} element={<WelcomePage />} />
            <Route path={ROUTES.LOGIN} element={<LoginPage />} />
            <Route path={ROUTES.REGISTER} element={<RegisterPage />} />
          </Route>
        </Route>

        {/* Design System Preview */}
        <Route element={<AppShellLayout />}>
          <Route path={ROUTES.DESIGN_SYSTEM} element={<DesignSystemPage />} />
        </Route>

        {/* Authenticated End-User Routes */}
        <Route element={<ProtectedRoute />}>
          <Route element={<AuthLayout />}>
            <Route path={ROUTES.PROFILE_SETUP} element={<ProfileSetupPage />} />
            <Route path={ROUTES.ONBOARDING} element={<OnboardingPage />} />
          </Route>

          <Route element={<AppShellLayout />}>
            <Route path={ROUTES.HOME} element={<HomeDashboardPage />} />
            <Route path="/home" element={<Navigate to={ROUTES.HOME} replace />} />
            <Route path={ROUTES.AI_HUB} element={<AiAssistantPage />} />
            <Route path={ROUTES.SCAN} element={<ScanPage />} />
            <Route path={ROUTES.DATED_LIBRARY} element={<DatedLibraryPage />} />
            <Route path={ROUTES.NON_DATED_LIBRARY} element={<NonDatedLibraryPage />} />
            <Route path={ROUTES.SCREENSHOT_DETAIL} element={<ScreenshotDetailPage />} />
            <Route path={ROUTES.NON_DATED_DETAIL} element={<NonDatedDetailPage />} />
            <Route path={ROUTES.DUPLICATES} element={<DuplicatesPage />} />
            <Route path={ROUTES.REMINDERS} element={<RemindersPage />} />
            <Route path={ROUTES.NOTIFICATIONS} element={<NotificationsPage />} />
            <Route path={ROUTES.CLEANUP_REVIEW} element={<CleanupReviewPage />} />
            <Route path={ROUTES.RECENTLY_DELETED} element={<TrashPage />} />
            <Route path={ROUTES.GAME} element={<DailyGamePage />} />
            <Route path={ROUTES.GAME_STREAK} element={<StreakCalendarPage />} />
            <Route path={ROUTES.SETTINGS} element={<SettingsPage />} />
            <Route path={ROUTES.AUTOMATION_SETTINGS} element={<AutomationSettingsPage />} />
            <Route path={ROUTES.CLEANUP_RULES} element={<CleanupRulesPage />} />
            <Route path={ROUTES.PERMISSIONS_PRIVACY} element={<PermissionsPrivacyPage />} />
            <Route path={ROUTES.PROFILE} element={<MyProfilePage />} />
          </Route>
        </Route>

        {/* Fallback 404 */}
        <Route element={<AppShellLayout />}>
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </Suspense>
  )
}
