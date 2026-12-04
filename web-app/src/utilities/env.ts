const backendUrl = (import.meta.env.VITE_BACKEND_URL || 'http://localhost:8000').replace(/\/+$/, '')
const configuredApiBase = (import.meta.env.VITE_API_BASE_URL || `${backendUrl}/api/v1`).replace(/\/+$/, '')
const useDevProxy = import.meta.env.DEV && import.meta.env.VITE_USE_DEV_PROXY !== 'false'

function resolveApiBaseUrl(): string {
  if (!useDevProxy) {
    if (
      import.meta.env.PROD &&
      configuredApiBase.startsWith('http://') &&
      !configuredApiBase.startsWith('http://localhost') &&
      !configuredApiBase.startsWith('http://127.0.0.1')
    ) {
      throw new Error('Production VITE_API_BASE_URL must use HTTPS.')
    }
    return configuredApiBase
  }
  try {
    const parsed = new URL(configuredApiBase)
    return parsed.pathname.replace(/\/+$/, '') || '/api/v1'
  } catch {
    return configuredApiBase.startsWith('/') ? configuredApiBase : '/api/v1'
  }
}

export const ENV = {
  APP_NAME: import.meta.env.VITE_APP_NAME || 'SnapTask',
  BACKEND_URL: backendUrl,
  DIRECT_API_BASE_URL: configuredApiBase,
  API_BASE_URL: resolveApiBaseUrl(),
  USE_DEV_PROXY: useDevProxy,
} as const
