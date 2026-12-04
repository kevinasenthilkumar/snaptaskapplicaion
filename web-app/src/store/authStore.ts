import { createContext } from 'react'
import type { AuthTokensPayload, User } from '@/types/api'

export interface AuthContextValue {
  user: User | null
  isAuthenticated: boolean
  setSession: (payload: AuthTokensPayload) => void
  clearSession: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)
