import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { authService, onSessionExpired } from '@/services'
import { AuthContext, type AuthContextValue, type AuthRole } from '@/store/authStore'
import type {
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  UpdateProfileRequest,
  User,
} from '@/types/api'
import { tokenStorage } from '@/utilities/storage'
import { clearUserLocalData, setCurrentLocalUserId } from '@/storage/localScreenshotDb'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [hasSession, setHasSession] = useState<boolean>(() => tokenStorage.hasSession())
  const [isInitializing, setIsInitializing] = useState<boolean>(() => tokenStorage.hasSession())

  const clearLocalSession = useCallback(() => {
    tokenStorage.clear()
    clearUserLocalData().catch(() => undefined)
    setCurrentLocalUserId(null)
    setUser(null)
    setHasSession(false)
  }, [])

  // Subscribe to global Axios 401/refresh-failure session expiry events
  useEffect(() => {
    return onSessionExpired(() => {
      setUser(null)
      setHasSession(false)
      setIsInitializing(false)
    })
  }, [])

  // Bootstrap session: if access token is not in memory (page reload), rotate via refresh_token
  useEffect(() => {
    let active = true
    if (!tokenStorage.hasSession()) {
      return
    }

    async function bootstrapSession() {
      const accessToken = tokenStorage.getAccessToken()
      const refreshToken = tokenStorage.getRefreshToken()

      if (!accessToken && refreshToken) {
        const refreshed = await authService.refresh(refreshToken)
        tokenStorage.setTokens(refreshed.access_token, refreshed.refresh_token)
      }

      const me = await authService.getMe()
      if (!active) return
      setCurrentLocalUserId(me.id)
      setUser(me)
      setHasSession(true)
    }

    bootstrapSession()
      .catch(() => {
        if (!active) return
        clearLocalSession()
      })
      .finally(() => {
        if (active) setIsInitializing(false)
      })

    return () => {
      active = false
    }
  }, [clearLocalSession])

  const login = useCallback(async (payload: LoginRequest): Promise<User> => {
    const res = await authService.login(payload)
    tokenStorage.setTokens(res.access_token, res.refresh_token)
    setCurrentLocalUserId(res.user.id)
    setUser(res.user)
    setHasSession(true)
    return res.user
  }, [])

  const register = useCallback(async (payload: RegisterRequest): Promise<User> => {
    const res = await authService.register(payload)
    tokenStorage.setTokens(res.access_token, res.refresh_token)
    setCurrentLocalUserId(res.user.id)
    await clearUserLocalData(res.user.id)
    setUser(res.user)
    setHasSession(true)
    return res.user
  }, [])

  const refreshProfile = useCallback(async (): Promise<User | null> => {
    if (!tokenStorage.hasSession()) return null
    const me = await authService.getMe()
    setUser(me)
    return me
  }, [])

  const updateProfile = useCallback(async (payload: UpdateProfileRequest): Promise<User> => {
    const updated = await authService.updateProfile(payload)
    setUser(updated)
    return updated
  }, [])

  const changePassword = useCallback(async (payload: ChangePasswordRequest): Promise<void> => {
    await authService.changePassword(payload)
    // Backend revokes all sessions on password change; clear browser session cleanly
    clearLocalSession()
  }, [clearLocalSession])

  const logout = useCallback(async (): Promise<void> => {
    try {
      if (tokenStorage.getAccessToken()) {
        await authService.logout()
      }
    } catch {
      // Clear local session even if token already expired on the server
    } finally {
      clearLocalSession()
    }
  }, [clearLocalSession])

  const role: AuthRole = hasSession ? 'user' : 'guest'

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      role,
      isAuthenticated: hasSession,
      isInitializing,
      login,
      register,
      refreshProfile,
      updateProfile,
      changePassword,
      logout,
    }),
    [
      user,
      role,
      hasSession,
      isInitializing,
      login,
      register,
      refreshProfile,
      updateProfile,
      changePassword,
      logout,
    ]
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
