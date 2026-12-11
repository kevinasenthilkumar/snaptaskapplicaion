import { clearAllAssistantIndex } from '@/storage/assistantIndexDb'
import { clearAllSnapTaskLocalData, listActiveScreenshots } from '@/storage/localScreenshotDb'
import type { Screenshot } from '@/types/api'

/**
 * Lists every active photo stored locally in browser IndexedDB for the current user.
 */
export async function listAllUserScreenshots(): Promise<Screenshot[]> {
  return listActiveScreenshots()
}

/**
 * Dismisses all scanned photos from this browser's IndexedDB & folder grants
 * without touching any original files on the user's device.
 */
export async function dismissAllSnapTaskScreenshots(): Promise<number> {
  await clearAllAssistantIndex()
  return clearAllSnapTaskLocalData()
}
