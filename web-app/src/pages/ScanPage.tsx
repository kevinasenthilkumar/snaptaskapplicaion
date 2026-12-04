import { useEffect, useRef, useState, type ChangeEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  CheckCircle2,
  FolderOpen,
  LockKeyhole,
  RefreshCw,
  ScanLine,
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
import type { Screenshot } from '@/types/api'
import { dismissAllSnapTaskScreenshots, listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES } from '@/utilities/navigation'

interface QueuedFileProgress {
  name: string
  progress: number
  status: 'pending' | 'uploading' | 'done' | 'error'
  error?: string
}

export function ScanPage() {
  const { showToast } = useToast()
  const fileInputRef = useRef<HTMLInputElement | null>(null)
  const pickerPendingRef = useRef(false)
  const cancelTimerRef = useRef<number | null>(null)

  const [screenshots, setScreenshots] = useState<Screenshot[]>([])
  const [loadingLibrary, setLoadingLibrary] = useState(true)
  const [accessDenied, setAccessDenied] = useState(false)
  const [isScanning, setIsScanning] = useState(false)
  const [queue, setQueue] = useState<QueuedFileProgress[]>([])
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)

  // Load already-synced results only; never automatically open file access or scan on mount.
  useEffect(() => {
    let active = true
    listAllUserScreenshots()
      .then((items) => {
        if (active) setScreenshots(items)
      })
      .catch((error) => {
        if (!active) return
        const apiErr = normalizeApiError(error)
        showToast({
          tone: 'error',
          title: 'Unable to load library',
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
      // Give onChange a moment to fire before treating closure as a cancelled selection.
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

  function handleRequestScanClick() {
    if (isScanning) return
    setAccessDenied(false)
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

    const files = Array.from(fileList)
    setAccessDenied(false)
    setIsScanning(true)
    setQueue(files.map((file) => ({ name: file.name, progress: 0, status: 'pending' })))

    const newlyUploaded: Screenshot[] = []

    for (let index = 0; index < files.length; index += 1) {
      const file = files[index]
      setQueue((prev) =>
        prev.map((item, idx) => (idx === index ? { ...item, status: 'uploading' } : item))
      )

      try {
        const uploaded = await screenshotService.upload(file, {
          capturedAt: new Date(file.lastModified || Date.now()).toISOString(),
          onUploadProgress: (percent) => {
            setQueue((prev) =>
              prev.map((item, idx) => (idx === index ? { ...item, progress: percent } : item))
            )
          },
        })
        newlyUploaded.push(uploaded)
        setQueue((prev) =>
          prev.map((item, idx) =>
            idx === index ? { ...item, progress: 100, status: 'done' } : item
          )
        )
      } catch (error) {
        const apiErr = normalizeApiError(error)
        setQueue((prev) =>
          prev.map((item, idx) =>
            idx === index ? { ...item, status: 'error', error: apiErr.message } : item
          )
        )
      }
    }

    if (newlyUploaded.length > 0) {
      setScreenshots((prev) => {
        const seenIds = new Set(newlyUploaded.map((s) => s.id))
        return [...newlyUploaded, ...prev.filter((s) => !seenIds.has(s.id))]
      })
      showToast({
        tone: 'success',
        title: `Scanned ${newlyUploaded.length} screenshot${newlyUploaded.length === 1 ? '' : 's'}`,
        description: 'Classified by AI and added to your SnapTask folders.',
      })
    } else {
      showToast({
        tone: 'error',
        title: 'Scan failed',
        description: 'No screenshots could be processed. Please check the file format and try again.',
      })
    }

    setIsScanning(false)
  }

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setScreenshots([])
      setQueue([])
      setConfirmDismissOpen(false)
      showToast({
        tone: 'info',
        title: 'SnapTask library cleared',
        description:
          'All scanned screenshots were dismissed from SnapTask folders. Original device photos remain untouched.',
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
        aria-label="Choose screenshots to scan"
      />

      <SectionHeader
        eyebrow="Permission-Gated Scanner"
        title="Scan My Screenshots"
        subtitle="SnapTask only accesses screenshots you explicitly select when you click Scan My Screenshots."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot
              size="md"
              mood={isScanning ? 'happy' : accessDenied ? 'curious' : 'idle'}
            />
            {screenshots.length > 0 ? (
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
              leftIcon={<ScanLine className="h-4 w-4" />}
              onClick={handleRequestScanClick}
              isLoading={isScanning}
            >
              Scan My Screenshots
            </Button>
          </div>
        }
      />

      {/* Explicit Permission Explanation / Retry State */}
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
                  Screenshot access wasn&apos;t granted
                </h2>
                <p className="max-w-2xl text-sm leading-relaxed text-slate-muted">
                  SnapTask needs you to select screenshots from your device so it can classify
                  tickets, receipts, bills, and study notes on demand. We never access your photos
                  automatically after login or signup, and dismissing scanned items later never
                  deletes your original files.
                </p>
              </div>
            </div>
            <Button
              variant="primary"
              size="md"
              leftIcon={<RefreshCw className="h-4 w-4" />}
              onClick={handleRequestScanClick}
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
            Privacy first: no automatic background scans after login, and clicking{' '}
            <strong className="text-white">Dismiss</strong> clears only SnapTask&apos;s organized
            library &amp; temporary copies while keeping your original photos untouched.
          </span>
        </div>
      </InfoNote>

      {/* Active Upload / Scan Progress */}
      {queue.length > 0 ? (
        <Card padding="md" className="space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <Sparkles className="h-4 w-4 text-gold-primary" />
              <span>Scan Queue</span>
            </div>
            <Badge tone={isScanning ? 'gold' : 'success'}>
              {isScanning ? 'Scanning…' : 'Complete'}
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

      {/* Scanned Classification Results */}
      <div className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <h2 className="text-base font-semibold text-white">Scanned Results</h2>
            <Badge tone="slate">{screenshots.length}</Badge>
          </div>
          <Link
            to={ROUTES.DATED_LIBRARY}
            className="inline-flex items-center gap-1.5 text-xs font-medium text-gold-primary hover:underline"
          >
            <FolderOpen className="h-3.5 w-3.5" />
            <span>View All Category Folders</span>
          </Link>
        </div>

        {loadingLibrary ? (
          <Card padding="lg" className="text-center text-sm text-slate-muted">
            Loading your SnapTask library…
          </Card>
        ) : screenshots.length === 0 ? (
          <EmptyState
            icon={<ShieldCheck className="h-6 w-6" />}
            title="No screenshots scanned yet"
            description="Your folders start clean. Click Scan My Screenshots whenever you are ready to grant access and classify screenshots with AI."
            action={
              <Button
                variant="primary"
                size="md"
                leftIcon={<ScanLine className="h-4 w-4" />}
                onClick={handleRequestScanClick}
              >
                Scan My Screenshots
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
                    {shot.summary || shot.ocr_text || 'Classified screenshot'}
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
        title="Dismiss scanned screenshots?"
        description="This removes all scanned screenshots from SnapTask folders, categories, and temporary server copies so every folder becomes empty. Your original device photos will remain untouched."
        confirmLabel="Dismiss All"
        cancelLabel="Keep Library"
        tone="danger"
        isLoading={isDismissing}
      />
    </div>
  )
}
