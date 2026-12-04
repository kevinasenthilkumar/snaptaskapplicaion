import { createContext } from 'react'
import type {
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  UpdateProfileRequest,
  User,
} from '@/types/api'

export type AuthRole = 'guest' | 'user'

export interface AuthContextValue {
  user: User | null
  role: AuthRole
  isAuthenticated: boolean
  isInitializing: boolean
  login: (payload: LoginRequest) => Promise<User>
  register: (payload: RegisterRequest) => Promise<User>
  refreshProfile: () => Promise<User | null>
  updateProfile: (payload: UpdateProfileRequest) => Promise<User>
  changePassword: (payload: ChangePasswordRequest) => Promise<void>
  logout: () => Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)
