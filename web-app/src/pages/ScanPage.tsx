import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  CheckCircle2,
  FolderOpen,
  FolderX,
  LockKeyhole,
  RefreshCw,
  ShieldCheck,
  Sparkles,
  Trash2,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  InfoNote,
  SectionHeader,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, screenshotService } from '@/services'
import {
  buildPreviewFromFileList,
  disconnectSelectedFolder,
  formatBytes,
  isDirectoryPickerSupported,
  pickFolderViaBrowserSaf,
  refreshSavedFolderPreview,
  type WebFolderPreview,
} from '@/storage/localScreenshotDb'
import type { Screenshot } from '@/types/api'
import { webPhotoIndexManager } from '@/ai/webPhotoIndexManager'
import { dismissAllSnapTaskScreenshots, listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES } from '@/utilities/navigation'

interface QueuedFileProgress {
  name: string
  progress: number
  status: 'pending' | 'processing' | 'done' | 'error'
  error?: string
}

export function ScanPage() {
  const { showToast } = useToast()
  const fileInputRef = useRef<HTMLInputElement | null>(null)
  const pickerPendingRef = useRef(false)
  const cancelTimerRef = useRef<number | null>(null)

  const [screenshots, setScreenshots] = useState<Screenshot[]>([])
  const [loadingLibrary, setLoadingLibrary] = useState(true)
  const [folderPreview, setFolderPreview] = useState<WebFolderPreview | null>(null)
  const [accessDenied, setAccessDenied] = useState(false)
  const [isScanning, setIsScanning] = useState(false)
  const [queue, setQueue] = useState<QueuedFileProgress[]>([])
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)

  useEffect(() => {
    let active = true
    Promise.all([listAllUserScreenshots(), refreshSavedFolderPreview().catch(() => null)])
      .then(([items, savedPreview]) => {
        if (!active) return
        setScreenshots(items)
        if (savedPreview) setFolderPreview(savedPreview)
      })
      .catch((error) => {
        if (!active) return
        const apiErr = normalizeApiError(error)
        showToast({
          tone: 'error',
          title: 'Unable to load local library',
          description: apiErr.message,
        })
      })
      .finally(() => {
        if (active) setLoadingLibrary(false)
      })

    return () => {
      active = false
    }
  }, [showToast])

  useEffect(() => {
    const handleWindowFocus = () => {
      if (!pickerPendingRef.current) return
      cancelTimerRef.current = window.setTimeout(() => {
        if (pickerPendingRef.current) {
          pickerPendingRef.current = false
          setAccessDenied(true)
        }
      }, 350)
    }

    window.addEventListener('focus', handleWindowFocus)
    return () => {
      window.removeEventListener('focus', handleWindowFocus)
      if (cancelTimerRef.current !== null) {
        window.clearTimeout(cancelTimerRef.current)
      }
    }
  }, [])

  async function handleSelectFolderClick() {
    if (isScanning) return
    setAccessDenied(false)

    if (isDirectoryPickerSupported()) {
      try {
        const preview = await pickFolderViaBrowserSaf()
        if (preview) {
          setFolderPreview(preview)
          if (preview.images.length === 0) {
            showToast({
              tone: 'info',
              title: 'No supported images found',
              description: `Folder "${preview.folderName}" contained 0 PNG/JPEG/WEBP photos.`,
            })
          }
          return
        }
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          setAccessDenied(true)
          return
        }
        // Fallback below if browser blocks directory picker
      }
    }

    pickerPendingRef.current = true
    if (fileInputRef.current) {
      fileInputRef.current.value = ''
      fileInputRef.current.click()
    }
  }

  async function handleFilesSelected(event: ChangeEvent<HTMLInputElement>) {
    pickerPendingRef.current = false
    if (cancelTimerRef.current !== null) {
      window.clearTimeout(cancelTimerRef.current)
      cancelTimerRef.current = null
    }

    const fileList = event.target.files
    if (!fileList || fileList.length === 0) {
      setAccessDenied(true)
      return
    }

    const preview = await buildPreviewFromFileList(Array.from(fileList))
    setFolderPreview(preview)
    setAccessDenied(false)
  }

  async function handleClassifyPreviewedPhotos() {
    if (!folderPreview || folderPreview.images.length === 0 || isScanning) return

    setIsScanning(true)
    const candidates = folderPreview.images
    setQueue(candidates.map((c) => ({ name: c.fileName, progress: 0, status: 'pending' })))

    const classifiedList: Screenshot[] = []

    for (let index = 0; index < candidates.length; index += 1) {
      const candidate = candidates[index]
      setQueue((prev) =>
        prev.map((item, idx) => (idx === index ? { ...item, status: 'processing' } : item))
      )

      try {
        const classified = await screenshotService.scanCandidate(candidate, (percent) => {
          setQueue((prev) =>
            prev.map((item, idx) => (idx === index ? { ...item, progress: percent } : item))
          )
        })
        classifiedList.push(classified)
        setQueue((prev) =>
          prev.map((item, idx) =>
            idx === index ? { ...item, progress: 100, status: 'done' } : item
          )
        )
      } catch (error) {
        const msg = error instanceof Error ? error.message : 'Classification failed'
        setQueue((prev) =>
          prev.map((item, idx) =>
            idx === index ? { ...item, status: 'error', error: msg } : item
          )
        )
      }
    }

    if (classifiedList.length > 0) {
      const refreshed = await listAllUserScreenshots()
      setScreenshots(refreshed)
      // Automatically sync the local AI Photo Assistant vector + OCR index in the background
      void webPhotoIndexManager.startIndexing(() => {}, { forceReindex: false })
      showToast({
        tone: 'success',
        title: `Classified ${classifiedList.length} photo${classifiedList.length === 1 ? '' : 's'} on-device`,
        description: 'Processed 100% in your browser. Zero files or OCR text left your device.',
      })
    } else {
      showToast({
        tone: 'error',
        title: 'Classification failed',
        description: 'No photos could be processed locally.',
      })
    }

    setIsScanning(false)
  }

  async function handleDisconnectFolder() {
    await disconnectSelectedFolder()
    setFolderPreview(null)
    setScreenshots([])
    setQueue([])
    showToast({
      tone: 'info',
      title: 'Folder disconnected',
      description: 'Released folder access and cleared local IndexedDB photo records.',
    })
  }

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setScreenshots([])
      setFolderPreview(null)
      setQueue([])
      setConfirmDismissOpen(false)
      showToast({
        tone: 'info',
        title: 'Local library cleared',
        description:
          'Cleared all organized records from browser IndexedDB. Your original files remain untouched.',
      })
    } catch (error) {
      const apiErr = normalizeApiError(error)
      showToast({
        tone: 'error',
        title: 'Dismiss failed',
        description: apiErr.message,
      })
    } finally {
      setIsDismissing(false)
    }
  }

  return (
    <div className="space-y-6">
      <input
        ref={fileInputRef}
        type="file"
        multiple
        accept="image/png,image/jpeg,image/webp"
        onChange={handleFilesSelected}
        className="sr-only"
        aria-label="Choose photos to scan on-device"
      />

      <SectionHeader
        eyebrow="100% On-Device Client-Side AI"
        title="Select Folder & Scan Photos"
        subtitle="Photos are read directly in your browser using File System Access / file selection, OCR runs locally via Tesseract.js WebAssembly, and classification uses exported model weights without uploading anything to a server."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot
              size="md"
              mood={isScanning ? 'happy' : accessDenied ? 'curious' : 'idle'}
            />
            {screenshots.length > 0 || folderPreview ? (
              <Button
                variant="danger"
                size="md"
                leftIcon={<Trash2 className="h-4 w-4" />}
                onClick={() => setConfirmDismissOpen(true)}
                disabled={isScanning || isDismissing}
              >
                Dismiss
              </Button>
            ) : null}
            <Button
              variant="primary"
              size="md"
              leftIcon={<FolderOpen className="h-4 w-4" />}
              onClick={handleSelectFolderClick}
              isLoading={isScanning}
            >
              Select Folder
            </Button>
          </div>
        }
      />

      {accessDenied ? (
        <Card
          elevated
          padding="lg"
          className="border-amber-accent/45 bg-midnight-card/95"
        >
          <div className="flex flex-col gap-4 sm:flex-row sm:items-start sm:justify-between">
            <div className="flex items-start gap-3.5">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl border border-amber-accent/40 bg-amber-accent/15 text-amber-accent">
                <AlertTriangle className="h-5 w-5" />
              </div>
              <div className="space-y-1.5">
                <h2 className="text-base font-semibold text-white">
                  Folder selection cancelled
                </h2>
                <p className="max-w-2xl text-sm leading-relaxed text-slate-muted">
                  Choose a folder or photo files to preview and classify locally in your browser.
                  Nothing leaves your device.
                </p>
              </div>
            </div>
            <Button
              variant="primary"
              size="md"
              leftIcon={<RefreshCw className="h-4 w-4" />}
              onClick={handleSelectFolderClick}
              className="shrink-0"
            >
              Try Again
            </Button>
          </div>
        </Card>
      ) : null}

      <InfoNote>
        <div className="flex flex-wrap items-center gap-2">
          <LockKeyhole className="inline h-3.5 w-3.5 text-gold-primary" />
          <span>
            Zero-Server Privacy: Original photos, folder handles, and OCR text stay strictly in your
            browser (<strong className="text-white">IndexedDB</strong>). Even the website owner
            cannot view or access your photos.
          </span>
        </div>
      </InfoNote>

      {/* Pre-Scan Folder Preview Card (matches Android SAF review step) */}
      {folderPreview ? (
        <Card elevated padding="lg" className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <FolderOpen className="h-4 w-4 text-gold-primary" />
                <h2 className="text-base font-semibold text-white">
                  Selected Folder: {folderPreview.folderName}
                </h2>
                <Badge tone="gold">{folderPreview.images.length} images</Badge>
              </div>
              <p className="text-xs text-slate-muted">
                {folderPreview.subfoldersScanned} subfolders · {folderPreview.skippedUnsupportedCount}{' '}
                non-image skipped · Review before classifying on-device.
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <Button
                variant="secondary"
                size="sm"
                leftIcon={<FolderX className="h-4 w-4" />}
                onClick={handleDisconnectFolder}
                disabled={isScanning}
              >
                Disconnect Folder
              </Button>
              <Button
                variant="primary"
                size="sm"
                leftIcon={<Sparkles className="h-4 w-4" />}
                onClick={handleClassifyPreviewedPhotos}
                disabled={folderPreview.images.length === 0 || isScanning}
                isLoading={isScanning}
              >
                Classify {folderPreview.images.length} Photos On-Device
              </Button>
            </div>
          </div>

          {folderPreview.permissionError ? (
            <p className="text-sm text-danger">{folderPreview.permissionError}</p>
          ) : folderPreview.images.length > 0 ? (
            <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
              {folderPreview.images.slice(0, 9).map((img) => (
                <div
                  key={img.id}
                  className="flex items-center justify-between gap-2 rounded-xl border border-midnight-border bg-midnight-secondary px-3 py-2 text-xs"
                >
                  <span className="truncate font-medium text-white">{img.fileName}</span>
                  <span className="shrink-0 text-slate-muted">{formatBytes(img.sizeBytes)}</span>
                </div>
              ))}
            </div>
          ) : null}
        </Card>
      ) : null}

      {queue.length > 0 ? (
        <Card padding="md" className="space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <Sparkles className="h-4 w-4 text-gold-primary" />
              <span>On-Device OCR &amp; AI Queue</span>
            </div>
            <Badge tone={isScanning ? 'gold' : 'success'}>
              {isScanning ? 'Running in Browser…' : 'Complete'}
            </Badge>
          </div>

          <div className="space-y-2.5">
            {queue.map((item, idx) => (
              <div
                key={`${item.name}-${idx}`}
                className="rounded-xl border border-midnight-border bg-midnight-secondary px-3.5 py-2.5"
              >
                <div className="flex items-center justify-between gap-3 text-xs">
                  <span className="truncate font-medium text-white">{item.name}</span>
                  <span className="shrink-0 text-slate-muted">
                    {item.status === 'done' ? (
                      <span className="inline-flex items-center gap-1 text-success">
                        <CheckCircle2 className="h-3.5 w-3.5" />
                        Done
                      </span>
                    ) : item.status === 'error' ? (
                      <span className="text-danger">{item.error || 'Failed'}</span>
                    ) : (
                      `${item.progress}%`
                    )}
                  </span>
                </div>
                <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-midnight-border">
                  <div
                    className="h-full rounded-full bg-gold-primary transition-all duration-200"
                    style={{ width: `${item.progress}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </Card>
      ) : null}

      <div className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h2 className="text-base font-semibold text-white">Locally Classified Photos</h2>
            <Badge tone="slate">{screenshots.length}</Badge>
          </div>
          <div className="flex flex-wrap items-center gap-4">
            <Link
              to={ROUTES.AI_ASSISTANT}
              className="inline-flex items-center gap-1.5 text-xs font-medium text-gold-primary hover:underline"
            >
              <Sparkles className="h-3.5 w-3.5" />
              <span>Open AI Search</span>
            </Link>
            <Link
              to={ROUTES.DATED_LIBRARY}
              className="inline-flex items-center gap-1.5 text-xs font-medium text-gold-primary hover:underline"
            >
              <FolderOpen className="h-3.5 w-3.5" />
              <span>View All Category Folders</span>
            </Link>
          </div>
        </div>

        {loadingLibrary ? (
          <Card padding="lg" className="text-center text-sm text-slate-muted">
            Loading your local browser library…
          </Card>
        ) : screenshots.length === 0 ? (
          <EmptyState
            icon={<ShieldCheck className="h-6 w-6" />}
            title="No photos scanned yet"
            description="Your local library starts clean. Select a folder or photos whenever you are ready to run OCR & AI completely offline in your browser."
            action={
              <Button
                variant="primary"
                size="md"
                leftIcon={<FolderOpen className="h-4 w-4" />}
                onClick={handleSelectFolderClick}
              >
                Select Folder
              </Button>
            }
          />
        ) : (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {screenshots.map((shot) => (
              <Card key={shot.id} padding="sm" className="flex flex-col gap-3">
                <ProtectedScreenshotThumb
                  screenshotId={shot.id}
                  alt={shot.extracted_title || shot.file_name}
                  className="h-44 w-full rounded-xl border border-midnight-border"
                />
                <div className="space-y-1.5 px-1">
                  <div className="flex items-center justify-between gap-2">
                    <CategoryBadge category={shot.category || 'Other'} />
                    {shot.extracted_date ? (
                      <Badge tone="info">{shot.extracted_date}</Badge>
                    ) : null}
                  </div>
                  <p className="truncate text-sm font-semibold text-white">
                    {shot.extracted_title || shot.file_name}
                  </p>
                  <p className="line-clamp-2 text-xs text-slate-muted">
                    {Math.round((shot.confidence || 0) * 100)}% on-device confidence · {shot.file_size_formatted}
                  </p>
                </div>
              </Card>
            ))}
          </div>
        )}
      </div>

      <ConfirmDialog
        open={confirmDismissOpen}
        onClose={() => setConfirmDismissOpen(false)}
        onConfirm={handleConfirmDismiss}
        title="Dismiss local photo index?"
        description="This removes scanned photo records and folder handles from your browser's IndexedDB. Your original photos remain untouched."
        confirmLabel="Dismiss All"
        cancelLabel="Keep Library"
        tone="danger"
        isLoading={isDismissing}
      />
    </div>
  )
}
