import { Loader2 } from 'lucide-react'
import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { BrandMark } from '@/components/BrandMark'
import { useAuth } from '@/hooks/useAuth'
import { ROUTES } from '@/utilities/navigation'

export const POST_SIGNUP_FLAG_KEY = 'snaptask_post_signup'

function AuthBootLoader() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-4 bg-midnight-bg text-white">
      <BrandMark />
      <div className="inline-flex items-center gap-2 text-xs text-slate-muted">
        <Loader2 className="h-4 w-4 animate-spin text-gold-primary" />
        <span>Verifying session...</span>
      </div>
    </div>
  )
}

export function ProtectedRoute() {
  const { isAuthenticated, isInitializing } = useAuth()
  const location = useLocation()

  if (isInitializing) {
    return <AuthBootLoader />
  }

  if (!isAuthenticated) {
    return <Navigate to={ROUTES.WELCOME} state={{ from: location }} replace />
  }

  return <Outlet />
}

export function PublicOnlyRoute() {
  const { isAuthenticated, isInitializing } = useAuth()
  const location = useLocation()

  if (isInitializing) {
    return <AuthBootLoader />
  }

  if (isAuthenticated) {
    const isPostSignup = sessionStorage.getItem(POST_SIGNUP_FLAG_KEY) === '1'
    if (isPostSignup) {
      return <Navigate to={ROUTES.PROFILE_SETUP} replace />
    }
    const fromPath = (location.state as { from?: { pathname?: string } } | null)?.from?.pathname
    return <Navigate to={fromPath || ROUTES.HOME} replace />
  }

  return <Outlet />
}
