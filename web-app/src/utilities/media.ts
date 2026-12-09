import { resolveLocalImageBlob } from '@/storage/localScreenshotDb'

/**
 * Loads a screenshot thumbnail strictly from local browser storage (IndexedDB / FileSystemHandle)
 * and returns a local Object URL (revokable via URL.revokeObjectURL).
 * Zero network requests or server media streams are used.
 */
export async function fetchProtectedMediaBlobUrl(screenshotId: number): Promise<string> {
  const blob = await resolveLocalImageBlob(screenshotId)
  return URL.createObjectURL(blob)
}
