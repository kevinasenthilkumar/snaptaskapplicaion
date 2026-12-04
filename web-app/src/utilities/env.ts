export const ENV = {
  APP_NAME: import.meta.env.VITE_APP_NAME || 'SnapTask',
  BACKEND_URL: (import.meta.env.VITE_BACKEND_URL || 'http://localhost:8000').replace(/\/+$/, ''),
  API_BASE_URL: (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000/api/v1').replace(/\/+$/, ''),
} as const
