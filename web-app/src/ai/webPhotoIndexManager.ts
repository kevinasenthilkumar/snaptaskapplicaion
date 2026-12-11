import { readImageDimensions, runInBrowserOcr } from '@/ai/localOcrProcessor'
import { getOnDeviceClassifier } from '@/ai/onDeviceClassifier'
import { extractLocationFromOcr, extractPrimaryAmount } from '@/ai/queryUnderstanding'
import { webMultimodalEmbedder } from '@/ai/webMultimodalEmbedder'
import {
  clearUserAssistantIndex,
  deleteIndexedPhotosByIds,
  encodeFloat32ToBuffer,
  getAllIndexedPhotosForUser,
  getIndexedPhotoById,
  upsertIndexedPhoto,
  upsertIndexedPhotosBatch,
  type IndexedPhotoRecord,
} from '@/storage/assistantIndexDb'
import {
  getAllRecordsForUserExport,
  getCurrentLocalUserId,
  getSelectedFolderInfo,
  refreshSavedFolderPreview,
  type BrowserFileHandle,
} from '@/storage/localScreenshotDb'

export interface WebIndexingProgress {
  isIndexing: boolean
  folderName: string
  totalCount: number
  processedCount: number
  pendingCount: number
  indexedCount: number
  failedCount: number
  accessLostCount: number
  currentFileName: string | null
  statusMessage: string
  lastRunDurationMs: number
  errorMessage: string | null
  modelWasActiveDuringRun: boolean
}

export function computeWebFingerprint(sizeBytes: number, lastModifiedMs: number): string {
  return `${sizeBytes}_${lastModifiedMs}`
}

async function resolveBlobForCandidate(record: {
  fileHandle?: { getFile(): Promise<File> }
  localBlob?: Blob
}): Promise<Blob | null> {
  if (record.fileHandle) {
    try {
      return await record.fileHandle.getFile()
    } catch {
      return null
    }
  }
  return record.localBlob ?? null
}

class WebPhotoIndexManager {
  private cancelled = false
  private running = false

  cancel(): void {
    this.cancelled = true
  }

  async clearIndex(): Promise<void> {
    this.cancel()
    await clearUserAssistantIndex()
  }

  async startIndexing(
    onProgress: (p: WebIndexingProgress) => void,
    options?: { forceReindex?: boolean }
  ): Promise<WebIndexingProgress> {
    if (this.running) {
      return {
        isIndexing: true,
        folderName: '',
        totalCount: 0,
        processedCount: 0,
        pendingCount: 0,
        indexedCount: 0,
        failedCount: 0,
        accessLostCount: 0,
        currentFileName: null,
        statusMessage: 'Indexing already in progress...',
        lastRunDurationMs: 0,
        errorMessage: null,
        modelWasActiveDuringRun: false,
      }
    }

    this.running = true
    this.cancelled = false
    const startedMs = performance.now()
    const forceReindex = options?.forceReindex ?? false

    try {
      const userId = getCurrentLocalUserId()
      const folderInfo = await getSelectedFolderInfo()
      const folderPreview = folderInfo?.treeHandle
        ? await refreshSavedFolderPreview().catch(() => null)
        : null
      const storedShots = (await getAllRecordsForUserExport()).filter((s) => s.status === 'active')

      if (folderPreview?.permissionError) {
        const existing = await getAllIndexedPhotosForUser(userId)
        for (const item of existing) {
          await upsertIndexedPhoto({
            ...item,
            indexingStatus: 'ACCESS_LOST',
            errorMessage: folderPreview.permissionError,
          })
        }
        const failProg: WebIndexingProgress = {
          isIndexing: false,
          folderName: folderPreview.folderName,
          totalCount: existing.length,
          processedCount: 0,
          pendingCount: 0,
          indexedCount: 0,
          failedCount: 0,
          accessLostCount: existing.length,
          currentFileName: null,
          statusMessage: folderPreview.permissionError,
          lastRunDurationMs: 0,
          errorMessage: folderPreview.permissionError,
          modelWasActiveDuringRun: false,
        }
        onProgress(failProg)
        return failProg
      }

      // Build unified source candidates from live SAF DirectoryHandle or stored file blobs
      interface SourceCandidate {
        id: number
        fileName: string
        mimeType: string
        sizeBytes: number
        lastModifiedMs: number
        fileHandle?: BrowserFileHandle
        localBlob?: Blob
        existingCategory?: string
        existingConfidence?: number
        existingTitle?: string | null
        existingDate?: string | null
      }

      const candidatesMap = new Map<number, SourceCandidate>()
      if (folderPreview?.images) {
        for (const img of folderPreview.images) {
          candidatesMap.set(img.id, {
            id: img.id,
            fileName: img.fileName,
            mimeType: img.mimeType,
            sizeBytes: img.sizeBytes,
            lastModifiedMs: img.lastModified,
            fileHandle: img.fileHandle,
            localBlob: img.file,
          })
        }
      }
      for (const shot of storedShots) {
        const prev = candidatesMap.get(shot.id)
        const capMs = Date.parse(shot.capturedAt) || Date.now()
        if (prev) {
          prev.existingCategory = shot.userCorrectedCategory ?? shot.category
          prev.existingConfidence = shot.confidence
          prev.existingTitle = shot.extractedTitle
          prev.existingDate = shot.extractedDate
          if (!prev.localBlob && shot.localBlob) prev.localBlob = shot.localBlob
        } else {
          candidatesMap.set(shot.id, {
            id: shot.id,
            fileName: shot.fileName,
            mimeType: shot.mimeType,
            sizeBytes: shot.fileSize,
            lastModifiedMs: capMs,
            fileHandle: shot.fileHandle,
            localBlob: shot.localBlob,
            existingCategory: shot.userCorrectedCategory ?? shot.category,
            existingConfidence: shot.confidence,
            existingTitle: shot.extractedTitle,
            existingDate: shot.extractedDate,
          })
        }
      }

      const candidates = Array.from(candidatesMap.values())
      const folderName = folderInfo?.folderName || folderPreview?.folderName || 'Selected Photos'

      if (candidates.length === 0) {
        const emptyProg: WebIndexingProgress = {
          isIndexing: false,
          folderName,
          totalCount: 0,
          processedCount: 0,
          pendingCount: 0,
          indexedCount: 0,
          failedCount: 0,
          accessLostCount: 0,
          currentFileName: null,
          statusMessage: 'Select a folder or scan photos first to build your local AI index.',
          lastRunDurationMs: 0,
          errorMessage: 'No folder photos found.',
          modelWasActiveDuringRun: false,
        }
        onProgress(emptyProg)
        return emptyProg
      }

      const existingRows = await getAllIndexedPhotosForUser(userId)
      const existingById = new Map(existingRows.map((r) => [r.imageId, r]))
      const validIds = new Set(candidates.map((c) => c.id))
      const removedIds = existingRows.filter((r) => !validIds.has(r.imageId)).map((r) => r.imageId)
      if (removedIds.length > 0) {
        await deleteIndexedPhotosByIds(removedIds)
      }

      const modelReady = await webMultimodalEmbedder.refreshAvailability()
      const classifier = await getOnDeviceClassifier()

      // Pre-seed PENDING rows for incremental visibility
      const seedBatch: IndexedPhotoRecord[] = []
      for (const c of candidates) {
        const ex = existingById.get(c.id)
        const fp = computeWebFingerprint(c.sizeBytes, c.lastModifiedMs)
        if (!ex) {
          seedBatch.push({
            imageId: c.id,
            userId,
            displayName: c.fileName,
            mimeType: c.mimeType,
            width: 0,
            height: 0,
            capturedAtMs: c.lastModifiedMs,
            sizeBytes: c.sizeBytes,
            contentFingerprint: fp,
            ocrText: '',
            predictedCategory: c.existingCategory ?? 'Other',
            categoryConfidence: c.existingConfidence ?? 0,
            extractedTitle: c.existingTitle ?? null,
            extractedDate: c.existingDate ?? null,
            extractedLocation: null,
            extractedAmount: null,
            textEmbedding: null,
            imageEmbedding: null,
            embeddingDim: 0,
            indexingStatus: 'PENDING',
            errorMessage: null,
            lastIndexedAtMs: 0,
            fileHandle: c.fileHandle,
            localBlob: c.localBlob,
          })
        }
      }
      if (seedBatch.length > 0) {
        await upsertIndexedPhotosBatch(seedBatch)
      }

      let indexedCount = 0
      let failedCount = 0
      let accessLostCount = 0

      for (let idx = 0; idx < candidates.length; idx += 1) {
        if (this.cancelled) {
          const cancelledProg: WebIndexingProgress = {
            isIndexing: false,
            folderName,
            totalCount: candidates.length,
            processedCount: idx,
            pendingCount: Math.max(0, candidates.length - idx),
            indexedCount,
            failedCount,
            accessLostCount,
            currentFileName: null,
            statusMessage: `Indexing cancelled (${indexedCount} indexed).`,
            lastRunDurationMs: Math.round(performance.now() - startedMs),
            errorMessage: null,
            modelWasActiveDuringRun: modelReady,
          }
          onProgress(cancelledProg)
          return cancelledProg
        }

        const c = candidates[idx]
        const fp = computeWebFingerprint(c.sizeBytes, c.lastModifiedMs)
        const ex = await getIndexedPhotoById(c.id)
        const unchangedIndexed =
          !forceReindex &&
          ex !== null &&
          ex.contentFingerprint === fp &&
          ex.indexingStatus === 'INDEXED' &&
          (!modelReady || ex.imageEmbedding !== null)

        if (unchangedIndexed) {
          indexedCount += 1
          onProgress({
            isIndexing: true,
            folderName,
            totalCount: candidates.length,
            processedCount: idx + 1,
            pendingCount: Math.max(0, candidates.length - idx - 1),
            indexedCount,
            failedCount,
            accessLostCount,
            currentFileName: c.fileName,
            statusMessage: `Verified unchanged ${c.fileName} (${idx + 1}/${candidates.length})...`,
            lastRunDurationMs: Math.round(performance.now() - startedMs),
            errorMessage: null,
            modelWasActiveDuringRun: modelReady,
          })
          continue
        }

        onProgress({
          isIndexing: true,
          folderName,
          totalCount: candidates.length,
          processedCount: idx,
          pendingCount: candidates.length - idx,
          indexedCount,
          failedCount,
          accessLostCount,
          currentFileName: c.fileName,
          statusMessage: modelReady
            ? `Running OCR + EmbeddingGemma 2 on ${c.fileName} (${idx + 1}/${candidates.length})...`
            : `Running Tesseract.js OCR on ${c.fileName} (${idx + 1}/${candidates.length})...`,
          lastRunDurationMs: Math.round(performance.now() - startedMs),
          errorMessage: null,
          modelWasActiveDuringRun: modelReady,
        })

        const blob = await resolveBlobForCandidate(c)
        if (!blob) {
          accessLostCount += 1
          await upsertIndexedPhoto({
            ...(ex ?? {
              imageId: c.id,
              userId,
              displayName: c.fileName,
              mimeType: c.mimeType,
              width: 0,
              height: 0,
              capturedAtMs: c.lastModifiedMs,
              sizeBytes: c.sizeBytes,
              contentFingerprint: fp,
              ocrText: '',
              predictedCategory: c.existingCategory ?? 'Other',
              categoryConfidence: c.existingConfidence ?? 0,
              extractedTitle: c.existingTitle ?? null,
              extractedDate: c.existingDate ?? null,
              extractedLocation: null,
              extractedAmount: null,
              textEmbedding: null,
              imageEmbedding: null,
              embeddingDim: 0,
              lastIndexedAtMs: Date.now(),
            }),
            indexingStatus: 'ACCESS_LOST',
            errorMessage: 'File handle is no longer readable.',
          })
          continue
        }

        const dims = await readImageDimensions(blob)
        const reuseOcr = ex !== null && ex.contentFingerprint === fp && ex.ocrText.length > 0
        let ocrText = ex?.ocrText ?? ''
        let ocrSuccess = reuseOcr

        if (!reuseOcr) {
          const ocrRes = await runInBrowserOcr(blob)
          ocrSuccess = ocrRes.success
          ocrText = ocrRes.fullText.trim()
        }

        const cls = classifier.classify(ocrText, c.fileName)
        const category = c.existingCategory || cls.category
        const confidence = c.existingConfidence ?? cls.confidence
        const extractedTitle = c.existingTitle ?? cls.title
        const extractedDate = c.existingDate ?? cls.eventDate
        const extractedAmount = extractPrimaryAmount(ocrText)
        const extractedLocation = extractLocationFromOcr(ocrText)

        const imageVec = modelReady ? await webMultimodalEmbedder.embedImageBlob(blob) : null
        const metadataSummary = [
          c.fileName.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' '),
          `Category: ${category}`,
          extractedTitle ?? '',
          extractedLocation ? `Location: ${extractedLocation}` : '',
          ocrText,
        ]
          .filter(Boolean)
          .join('. ')
        const textVec = modelReady
          ? await webMultimodalEmbedder.embedDocumentText(extractedTitle ?? c.fileName, metadataSummary)
          : null

        const dim = imageVec?.length ?? textVec?.length ?? 0
        const status: IndexedPhotoRecord['indexingStatus'] =
          !ocrSuccess && imageVec === null ? 'FAILED' : 'INDEXED'
        if (status === 'FAILED') failedCount += 1
        else indexedCount += 1

        await upsertIndexedPhoto({
          imageId: c.id,
          userId,
          displayName: c.fileName,
          mimeType: c.mimeType,
          width: dims.width ?? 0,
          height: dims.height ?? 0,
          capturedAtMs: c.lastModifiedMs,
          sizeBytes: c.sizeBytes,
          contentFingerprint: fp,
          ocrText,
          predictedCategory: category,
          categoryConfidence: confidence,
          extractedTitle,
          extractedDate,
          extractedLocation,
          extractedAmount,
          textEmbedding: encodeFloat32ToBuffer(textVec),
          imageEmbedding: encodeFloat32ToBuffer(imageVec),
          embeddingDim: dim,
          indexingStatus: status,
          errorMessage: status === 'FAILED' ? 'Could not extract OCR or visual features.' : null,
          lastIndexedAtMs: Date.now(),
          fileHandle: c.fileHandle,
          localBlob: c.fileHandle ? undefined : blob,
        })
      }

      const doneProg: WebIndexingProgress = {
        isIndexing: false,
        folderName,
        totalCount: candidates.length,
        processedCount: candidates.length,
        pendingCount: 0,
        indexedCount,
        failedCount,
        accessLostCount,
        currentFileName: null,
        statusMessage: modelReady
          ? `Indexed ${indexedCount} photos with OCR + EmbeddingGemma 2 visual vectors.`
          : `Indexed ${indexedCount} photos with browser OCR (download EmbeddingGemma 2 for visual search).`,
        lastRunDurationMs: Math.round(performance.now() - startedMs),
        errorMessage: null,
        modelWasActiveDuringRun: modelReady,
      }
      onProgress(doneProg)
      return doneProg
    } finally {
      this.running = false
    }
  }
}

export const webPhotoIndexManager = new WebPhotoIndexManager()
