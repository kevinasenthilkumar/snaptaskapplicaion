import { ENV } from '@/utilities/env'

/**
 * Resolves either a full backend media URL (`http://localhost:8000/storage/...`)
 * or a relative storage path (`uploads/snap_...png`) into a browser-loadable URL.
 * Routes through `/storage` in Vite dev when the proxy is active to avoid CORS issues.
 */
export function resolveMediaUrl(urlOrPath?: string | null): string | null {
  if (!urlOrPath) return null
  const trimmed = urlOrPath.trim()
  if (!trimmed) return null

  if (/^https?:\/\//i.test(trimmed)) {
    if (ENV.USE_DEV_PROXY) {
      try {
        const parsed = new URL(trimmed)
        if (parsed.pathname.startsWith('/storage/')) {
          return parsed.pathname
        }
      } catch {
        return trimmed
      }
    }
    return trimmed
  }

  const normalized = trimmed.replace(/^\/+/, '')
  const storagePath = normalized.startsWith('storage/') ? `/${normalized}` : `/storage/${normalized}`

  return ENV.USE_DEV_PROXY ? storagePath : `${ENV.BACKEND_URL}${storagePath}`
}
