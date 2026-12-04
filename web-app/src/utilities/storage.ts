const LEGACY_ACCESS_KEY = 'snaptask_access_token'
const REFRESH_TOKEN_KEY = 'snaptask_refresh_token'

// Keep access token strictly in JS memory (never written to localStorage/sessionStorage)
let inMemoryAccessToken: string | null = null

export const tokenStorage = {
  getAccessToken(): string | null {
    return inMemoryAccessToken
  },

  setAccessToken(token: string): void {
    inMemoryAccessToken = token
  },

  getRefreshToken(): string | null {
    return sessionStorage.getItem(REFRESH_TOKEN_KEY)
  },

  setRefreshToken(token: string): void {
    sessionStorage.setItem(REFRESH_TOKEN_KEY, token)
  },

  setTokens(accessToken: string, refreshToken: string): void {
    inMemoryAccessToken = accessToken
    sessionStorage.setItem(REFRESH_TOKEN_KEY, refreshToken)
    localStorage.removeItem(LEGACY_ACCESS_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
  },

  hasSession(): boolean {
    return Boolean(inMemoryAccessToken || sessionStorage.getItem(REFRESH_TOKEN_KEY))
  },

  clear(): void {
    inMemoryAccessToken = null
    sessionStorage.removeItem(REFRESH_TOKEN_KEY)
    localStorage.removeItem(LEGACY_ACCESS_KEY)
    localStorage.removeItem(REFRESH_TOKEN_KEY)
  },
}
