import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  AuthTokensPayload,
  ChangePasswordRequest,
  LoginRequest,
  RegisterRequest,
  UpdateProfileRequest,
  User,
} from '@/types/api'

export const authService = {
  register(payload: RegisterRequest): Promise<AuthTokensPayload> {
    return unwrapApi(apiClient.post('/auth/register', payload))
  },

  login(payload: LoginRequest): Promise<AuthTokensPayload> {
    return unwrapApi(
      apiClient.post('/auth/login', {
        device_name: 'SnapTask Web Browser',
        ...payload,
      })
    )
  },

  refresh(refreshToken: string): Promise<AuthTokensPayload> {
    return unwrapApi(apiClient.post('/auth/refresh', { refresh_token: refreshToken }))
  },

  logout(): Promise<unknown> {
    return unwrapApi(apiClient.post('/auth/logout'))
  },

  getMe(): Promise<User> {
    return unwrapApi(apiClient.get('/auth/me'))
  },

  updateProfile(payload: UpdateProfileRequest): Promise<User> {
    return unwrapApi(apiClient.put('/auth/profile', payload))
  },

  changePassword(payload: ChangePasswordRequest): Promise<unknown> {
    return unwrapApi(apiClient.put('/auth/change-password', payload))
  },
}
