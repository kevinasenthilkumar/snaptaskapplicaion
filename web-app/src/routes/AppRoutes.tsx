import { Navigate, Route, Routes } from 'react-router-dom'
import { AppShellLayout } from '@/layouts/AppShellLayout'
import { AuthLayout } from '@/layouts/AuthLayout'
import { LoginPage, RegisterPage, WelcomePage } from '@/pages/AuthPlaceholderPages'
import { DesignSystemPage } from '@/pages/DesignSystemPage'
import { ModulePlaceholderPage } from '@/pages/ModulePlaceholderPage'
import { NotFoundPage } from '@/pages/NotFoundPage'
import { ProtectedRoute, PublicOnlyRoute } from '@/routes/RouteGuards'
import { ROUTES } from '@/utilities/navigation'

export function AppRoutes() {
  return (
    <Routes>
      {/* Guest / Public-Only Entry Flow */}
      <Route element={<PublicOnlyRoute />}>
        <Route element={<AuthLayout />}>
          <Route path={ROUTES.WELCOME} element={<WelcomePage />} />
          <Route path={ROUTES.LOGIN} element={<LoginPage />} />
          <Route path={ROUTES.REGISTER} element={<RegisterPage />} />
        </Route>
      </Route>

      {/* Design System Preview (Available inside AppShellLayout for immediate visual verification) */}
      <Route element={<AppShellLayout />}>
        <Route path={ROUTES.DESIGN_SYSTEM} element={<DesignSystemPage />} />
      </Route>

      {/* Authenticated End-User Routes */}
      <Route element={<ProtectedRoute />}>
        <Route element={<AuthLayout />}>
          <Route
            path={ROUTES.PROFILE_SETUP}
            element={
              <ModulePlaceholderPage
                eyebrow="Onboarding"
                title="Profile Setup"
                description="First-time display name and avatar preference setup."
                endpointHint="PUT /api/v1/auth/profile"
              />
            }
          />
          <Route
            path={ROUTES.ONBOARDING}
            element={
              <ModulePlaceholderPage
                eyebrow="Getting Started"
                title="How SnapTask Works"
                description="Overview of dated items, non-dated vault, and web AI upload."
                endpointHint="Client Onboarding Flow"
              />
            }
          />
        </Route>

        <Route element={<AppShellLayout />}>
          <Route
            path={ROUTES.HOME}
            element={
              <ModulePlaceholderPage
                eyebrow="Overview"
                title="Home Dashboard"
                description="Organized screenshot metrics, category folders, cleanup insights, and daily challenge."
                endpointHint="GET /api/v1/dashboard"
              />
            }
          />
          <Route path="/home" element={<Navigate to={ROUTES.HOME} replace />} />
          <Route
            path={ROUTES.SCAN}
            element={
              <ModulePlaceholderPage
                eyebrow="Ingestion"
                title="Upload & AI Scan"
                description="Batch screenshot upload with live OCR, categorization, and date extraction."
                endpointHint="POST /api/v1/screenshots/upload"
              />
            }
          />
          <Route
            path={ROUTES.DATED_LIBRARY}
            element={
              <ModulePlaceholderPage
                eyebrow="Library"
                title="Dated Screenshots"
                description="Filter tickets, bills, events, and deadlines by category or timeframe."
                endpointHint="GET /api/v1/dated-items & /api/v1/screenshots"
              />
            }
          />
          <Route
            path={ROUTES.NON_DATED_LIBRARY}
            element={
              <ModulePlaceholderPage
                eyebrow="Vault"
                title="Non-Dated Screenshots"
                description="Recipes, study notes, design references, favorites, and custom tags."
                endpointHint="GET /api/v1/non-dated-items"
              />
            }
          />
          <Route
            path={ROUTES.SCREENSHOT_DETAIL}
            element={
              <ModulePlaceholderPage
                eyebrow="Inspector"
                title="Screenshot Detail"
                description="Preview image, extracted OCR/metadata, keep toggle, and category override."
                endpointHint="GET /api/v1/screenshots/{id}"
              />
            }
          />
          <Route
            path={ROUTES.NON_DATED_DETAIL}
            element={
              <ModulePlaceholderPage
                eyebrow="Vault Item"
                title="Non-Dated Detail"
                description="Manage tags, favorites, notes, and protection state."
                endpointHint="GET /api/v1/non-dated-items/{id}"
              />
            }
          />
          <Route
            path={ROUTES.DUPLICATES}
            element={
              <ModulePlaceholderPage
                eyebrow="Deduplication"
                title="Duplicate Inspector"
                description="Review exact SHA-256 and perceptual near-duplicate screenshot clusters."
                endpointHint="GET /api/v1/screenshots/duplicates"
              />
            }
          />
          <Route
            path={ROUTES.REMINDERS}
            element={
              <ModulePlaceholderPage
                eyebrow="Schedule"
                title="Reminders"
                description="Create, snooze, filter, and complete scheduled screenshot reminders."
                endpointHint="GET /api/v1/reminders"
              />
            }
          />
          <Route
            path={ROUTES.NOTIFICATIONS}
            element={
              <ModulePlaceholderPage
                eyebrow="Inbox"
                title="Notifications"
                description="Categorization updates, cleanup summaries, and unread alerts."
                endpointHint="GET /api/v1/notifications"
              />
            }
          />
          <Route
            path={ROUTES.CLEANUP_REVIEW}
            element={
              <ModulePlaceholderPage
                eyebrow="Maintenance"
                title="Cleanup Review"
                description="Inspect eligible screenshots and reclaim storage safely via two-stage trash."
                endpointHint="GET /api/v1/cleanup/recommendations"
              />
            }
          />
          <Route
            path={ROUTES.RECENTLY_DELETED}
            element={
              <ModulePlaceholderPage
                eyebrow="Recovery"
                title="Recently Deleted"
                description="Restore screenshots within 30 days or permanently purge items."
                endpointHint="GET /api/v1/trash"
              />
            }
          />
          <Route
            path={ROUTES.GAME}
            element={
              <ModulePlaceholderPage
                eyebrow="Gamification"
                title="Daily Cleanup Challenge"
                description="Solve a visual puzzle followed by a 5-screenshot Keep vs Trash round."
                endpointHint="POST /api/v1/game/session/start"
              />
            }
          />
          <Route
            path={ROUTES.GAME_STREAK}
            element={
              <ModulePlaceholderPage
                eyebrow="Gamification"
                title="Daily Streak Calendar"
                description="Track current streak, longest streak, and 60-day completion calendar."
                endpointHint="GET /api/v1/game/streak"
              />
            }
          />
          <Route
            path={ROUTES.SETTINGS}
            element={
              <ModulePlaceholderPage
                eyebrow="Preferences"
                title="Settings"
                description="Notification toggles, retention duration, automation, rules, and account controls."
                endpointHint="GET /api/v1/settings"
              />
            }
          />
          <Route
            path={ROUTES.AUTOMATION_SETTINGS}
            element={
              <ModulePlaceholderPage
                eyebrow="Preferences"
                title="Automation Settings"
                description="Configure daily schedule or manual-only cleanup preference."
                endpointHint="GET /api/v1/settings/automation"
              />
            }
          />
          <Route
            path={ROUTES.CLEANUP_RULES}
            element={
              <ModulePlaceholderPage
                eyebrow="Preferences"
                title="Cleanup Rules"
                description="Manage built-in and custom retention rules per screenshot category."
                endpointHint="GET /api/v1/settings/cleanup-rules"
              />
            }
          />
          <Route
            path={ROUTES.PERMISSIONS_PRIVACY}
            element={
              <ModulePlaceholderPage
                eyebrow="Preferences"
                title="Permissions & Privacy"
                description="Control AI organization, analytics preferences, and browser access notes."
                endpointHint="GET /api/v1/settings/privacy"
              />
            }
          />
          <Route
            path={ROUTES.PROFILE}
            element={
              <ModulePlaceholderPage
                eyebrow="Account"
                title="My Profile"
                description="View account profile details, update password, or sign out."
                endpointHint="GET /api/v1/auth/me"
              />
            }
          />
        </Route>
      </Route>

      {/* Fallback 404 inside clean AppShellLayout */}
      <Route element={<AppShellLayout />}>
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}
