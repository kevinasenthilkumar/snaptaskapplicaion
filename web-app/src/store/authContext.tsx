import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import { onSessionExpired } from '@/services/apiClient'
import { AuthContext, type AuthContextValue } from '@/store/authStore'
import type { AuthTokensPayload, User } from '@/types/api'
import { tokenStorage } from '@/utilities/storage'

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null)
  const [hasToken, setHasToken] = useState<boolean>(() => Boolean(tokenStorage.getAccessToken()))

  const setSession = useCallback((payload: AuthTokensPayload) => {
    tokenStorage.setTokens(payload.access_token, payload.refresh_token)
    setUser(payload.user)
    setHasToken(true)
  }, [])

  const clearSession = useCallback(() => {
    tokenStorage.clear()
    setUser(null)
    setHasToken(false)
  }, [])

  useEffect(() => {
    return onSessionExpired(() => {
      setUser(null)
      setHasToken(false)
    })
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isAuthenticated: hasToken,
      setSession,
      clearSession,
    }),
    [user, hasToken, setSession, clearSession]
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
