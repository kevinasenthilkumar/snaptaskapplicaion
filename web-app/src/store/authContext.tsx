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

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [hasToken, setHasToken] = useState<boolean>(() => Boolean(tokenStorage.getAccessToken()))
  const [isInitializing, setIsInitializing] = useState<boolean>(() =>
    Boolean(tokenStorage.getAccessToken())
  )

  const clearLocalSession = useCallback(() => {
    tokenStorage.clear()
    setUser(null)
    setHasToken(false)
  }, [])

  // Subscribe to global Axios 401/refresh-failure session expiry events
  useEffect(() => {
    return onSessionExpired(() => {
      setUser(null)
      setHasToken(false)
      setIsInitializing(false)
    })
  }, [])

  // Bootstrap existing JWT session from localStorage via GET /api/v1/auth/me
  useEffect(() => {
    let active = true
    const token = tokenStorage.getAccessToken()

    if (!token) {
      return
    }

    authService
      .getMe()
      .then((me) => {
        if (!active) return
        setUser(me)
        setHasToken(true)
      })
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
    setUser(res.user)
    setHasToken(true)
    return res.user
  }, [])

  const register = useCallback(async (payload: RegisterRequest): Promise<User> => {
    const res = await authService.register(payload)
    tokenStorage.setTokens(res.access_token, res.refresh_token)
    setUser(res.user)
    setHasToken(true)
    return res.user
  }, [])

  const refreshProfile = useCallback(async (): Promise<User | null> => {
    if (!tokenStorage.getAccessToken()) return null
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
  }, [])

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

  const role: AuthRole = hasToken ? 'user' : 'guest'

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      role,
      isAuthenticated: hasToken,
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
      hasToken,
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
