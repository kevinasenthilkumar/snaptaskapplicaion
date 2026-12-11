import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  Download,
  ExternalLink,
  FolderOpen,
  Info,
  LockKeyhole,
  RefreshCw,
  Search,
  ShieldCheck,
  Sparkles,
  Trash2,
  X,
} from 'lucide-react'
import {
  EMPTY_RESULTS_MESSAGE,
  HybridRetrievalEngine,
  type HybridRetrievalResponse,
  type RetrievalMatchResult,
} from '@/ai/hybridRetrieval'
import {
  EXPECTED_MODEL_BYTES,
  formatModelMb,
  loadWebLicenseNotices,
  MODEL_DISPLAY_NAME,
  webModelManager,
  type WebModelState,
} from '@/ai/webModelManager'
import { webMultimodalEmbedder } from '@/ai/webMultimodalEmbedder'
import { webPhotoIndexManager, type WebIndexingProgress } from '@/ai/webPhotoIndexManager'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  InfoNote,
  SearchInput,
  SectionHeader,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import {
  getAllIndexedPhotosForUser,
  type IndexedPhotoRecord,
} from '@/storage/assistantIndexDb'
import { formatBytes, getSelectedFolderInfo } from '@/storage/localScreenshotDb'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

const QUICK_PROMPTS = [
  'Find my train ticket to Bangalore',
  'Pick my electricity bill',
  'Show my college timetable',
  'Find the picture of my dog',
  'Find my photo with two of my friends',
  'Show my birthday photos',
]

function IndexedLocalThumb({
  record,
  className,
}: {
  record: IndexedPhotoRecord
  className?: string
}) {
  const [thumbUrl, setThumbUrl] = useState<string | null>(null)
  const [failed, setFailed] = useState(false)

  useEffect(() => {
    let active = true
    let created: string | null = null

    async function load() {
      try {
        const blob = record.fileHandle ? await record.fileHandle.getFile() : record.localBlob ?? null
        if (!blob) throw new Error('Unavailable')
        const url = URL.createObjectURL(blob)
        if (!active) {
          URL.revokeObjectURL(url)
          return
        }
        created = url
        setThumbUrl(url)
        setFailed(false)
      } catch {
        if (active) setFailed(true)
      }
    }

    void load()
    return () => {
      active = false
      if (created) URL.revokeObjectURL(created)
    }
  }, [record])

  if (failed) {
    return (
      <div className={cn('flex items-center justify-center bg-midnight-elevated text-xs text-slate-dim', className)}>
        File moved / access lost
      </div>
    )
  }
  if (!thumbUrl) {
    return <div className={cn('animate-pulse bg-midnight-elevated', className)} />
  }
  return <img src={thumbUrl} alt={record.displayName} className={cn('object-cover', className)} />
}

export function AiAssistantPage() {
  const { showToast } = useToast()

  const [query, setQuery] = useState('')
  const [modelState, setModelState] = useState<WebModelState>({ status: 'checking' })
  const [licenseText, setLicenseText] = useState('')
  const [licensesOpen, setLicensesOpen] = useState(false)
  const [confirmDeleteModelOpen, setConfirmDeleteModelOpen] = useState(false)

  const [folderName, setFolderName] = useState<string | null>(null)
  const [indexedRecords, setIndexedRecords] = useState<IndexedPhotoRecord[]>([])
  const [indexingProgress, setIndexingProgress] = useState<WebIndexingProgress>({
    isIndexing: false,
    folderName: '',
    totalCount: 0,
    processedCount: 0,
    pendingCount: 0,
    indexedCount: 0,
    failedCount: 0,
    accessLostCount: 0,
    currentFileName: null,
    statusMessage: '',
    lastRunDurationMs: 0,
    errorMessage: null,
    modelWasActiveDuringRun: false,
  })

  const [isSearching, setIsSearching] = useState(false)
  const [response, setResponse] = useState<HybridRetrievalResponse | null>(null)
  const [searchError, setSearchError] = useState<string | null>(null)
  const [lightboxRecord, setLightboxRecord] = useState<{
    record: IndexedPhotoRecord
    url: string
  } | null>(null)

  const refreshState = useCallback(async () => {
    const [mState, notices, folder, rows] = await Promise.all([
      webModelManager.inspectInstalledState(),
      loadWebLicenseNotices(),
      getSelectedFolderInfo(),
      getAllIndexedPhotosForUser(),
    ])
    setModelState(mState)
    setLicenseText(notices)
    setFolderName(folder?.folderName ?? null)
    setIndexedRecords(rows)
    await webMultimodalEmbedder.refreshAvailability()
  }, [])

  useEffect(() => {
    let active = true
    async function init() {
      const [mState, notices, folder, rows] = await Promise.all([
        webModelManager.inspectInstalledState(),
        loadWebLicenseNotices(),
        getSelectedFolderInfo(),
        getAllIndexedPhotosForUser(),
      ])
      if (!active) return
      setModelState(mState)
      setLicenseText(notices)
      setFolderName(folder?.folderName ?? null)
      setIndexedRecords(rows)
      await webMultimodalEmbedder.refreshAvailability()
    }
    void init()
    return () => {
      active = false
    }
  }, [])

  useEffect(() => {
    return () => {
      if (lightboxRecord?.url) URL.revokeObjectURL(lightboxRecord.url)
    }
  }, [lightboxRecord])

  const indexedCount = indexedRecords.filter((r) => r.indexingStatus === 'INDEXED').length
  const vectorCount = indexedRecords.filter((r) => r.imageEmbedding !== null).length
  const failedCount = indexedRecords.filter((r) => r.indexingStatus === 'FAILED').length
  const accessLostCount = indexedRecords.filter((r) => r.indexingStatus === 'ACCESS_LOST').length

  async function handleDownloadModel() {
    try {
      await webModelManager.downloadOrVerifyModel((st) => setModelState(st))
      await webMultimodalEmbedder.refreshAvailability()
      showToast({
        tone: 'success',
        title: 'EmbeddingGemma 2 Ready',
        description: 'Stored locally in browser storage with verified SHA-256 checksum.',
      })
      const folder = await getSelectedFolderInfo()
      if (folder) {
        await handleStartIndexing(false)
      }
    } catch {
      // Error surfaced cleanly via modelState
    }
  }

  async function handleDeleteModel() {
    webMultimodalEmbedder.close()
    await webModelManager.deleteModel()
    setConfirmDeleteModelOpen(false)
    await refreshState()
    showToast({ tone: 'info', title: 'Removed downloaded AI weights from browser storage' })
  }

  async function handleStartIndexing(forceReindex = false) {
    const res = await webPhotoIndexManager.startIndexing(
      (prog) => setIndexingProgress(prog),
      { forceReindex }
    )
    setIndexingProgress(res)
    const rows = await getAllIndexedPhotosForUser()
    setIndexedRecords(rows)
    const folder = await getSelectedFolderInfo()
    setFolderName(folder?.folderName ?? null)
  }

  async function runSearch(overrideQuery?: string) {
    const q = (overrideQuery ?? query).trim()
    if (!q) {
      setSearchError('Enter a natural-language query like "Find my train ticket to Bangalore".')
      return
    }
    setSearchError(null)
    setIsSearching(true)
    try {
      const rows = await getAllIndexedPhotosForUser()
      setIndexedRecords(rows)
      if (rows.length === 0) {
        setResponse(null)
        setSearchError('No folder photos indexed yet. Click "Index Folder" above (or select a folder first).')
        return
      }
      const engine = new HybridRetrievalEngine(webMultimodalEmbedder)
      const res = await engine.search(q, rows)
      setResponse(res)
      if (!res.modelUsed && webMultimodalEmbedder.lastInitError && modelState.status === 'ready') {
        setSearchError(webMultimodalEmbedder.lastInitError)
      }
    } catch (err) {
      setSearchError(err instanceof Error ? err.message : 'Search failed.')
    } finally {
      setIsSearching(false)
    }
  }

  async function handleOpenOriginal(record: IndexedPhotoRecord) {
    try {
      const blob = record.fileHandle ? await record.fileHandle.getFile() : record.localBlob ?? null
      if (!blob) {
        showToast({
          tone: 'error',
          title: 'Original file inaccessible',
          description: 'Permission may have been revoked or the file was moved. Re-select your folder.',
        })
        return
      }
      const url = URL.createObjectURL(blob)
      if (lightboxRecord?.url) URL.revokeObjectURL(lightboxRecord.url)
      setLightboxRecord({ record, url })
    } catch {
      showToast({
        tone: 'error',
        title: 'Cannot open original image',
        description: 'Grant folder read access via Select Folder and try again.',
      })
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="100% On-Device Multimodal Search"
        title="AI Search"
        subtitle="Ask natural-language questions across your imported local photos, tickets, bills, notes, pets, and group pictures — processed locally in your browser with zero uploads."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" mood={response && response.results.length > 0 ? 'happy' : 'idle'} />
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<Info className="h-4 w-4" />}
              onClick={() => setLicensesOpen(true)}
            >
              Apache 2.0
            </Button>
          </div>
        }
      />

      <InfoNote>
        <div className="flex flex-wrap items-center gap-2">
          <LockKeyhole className="inline h-3.5 w-3.5 text-gold-primary" />
          <span>
            Privacy Guaranteed: EmbeddingGemma 2 (WebAssembly), Tesseract.js OCR, and vector storage
            (<strong className="text-white">IndexedDB / OPFS</strong>) execute locally on your device. No photo, OCR text, or embedding ever reaches PHP/MySQL or external AI APIs.
          </span>
        </div>
      </InfoNote>

      <div className="grid gap-4 lg:grid-cols-2">
        {/* Card 1: EmbeddingGemma 2 Model Status */}
        <Card elevated padding="lg" className="space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gold-primary">
                Multimodal Vision + Text Model
              </p>
              <h2 className="text-base font-semibold text-white">{MODEL_DISPLAY_NAME}</h2>
            </div>
            <Badge tone={modelState.status === 'ready' ? 'success' : 'gold'}>
              {modelState.status === 'ready' ? 'Ready Offline' : 'Apache 2.0'}
            </Badge>
          </div>

          {modelState.status === 'not_installed' ? (
            <>
              <p className="text-xs leading-relaxed text-slate-muted">
                Visual model weights ({formatModelMb(EXPECTED_MODEL_BYTES)}) are not downloaded yet.
                OCR + category search works right now; download once to search pets, friends, and scenes without text.
              </p>
              <Button
                variant="primary"
                size="md"
                leftIcon={<Download className="h-4 w-4" />}
                onClick={() => void handleDownloadModel()}
              >
                Download AI Model (388 MB)
              </Button>
            </>
          ) : modelState.status === 'downloading' ? (
            <div className="space-y-2.5">
              <p className="text-xs font-medium text-gold-primary">
                Downloading weights: {formatModelMb(modelState.bytesDownloaded)} /{' '}
                {formatModelMb(modelState.totalBytes)} ({Math.round(modelState.progress * 100)}%)
              </p>
              <div className="h-2 overflow-hidden rounded-full bg-midnight-secondary">
                <div
                  className="h-full rounded-full bg-gold-primary transition-all"
                  style={{ width: `${Math.round(modelState.progress * 100)}%` }}
                />
              </div>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => webModelManager.cancelDownload()}
              >
                Pause / Cancel
              </Button>
            </div>
          ) : modelState.status === 'verifying' ? (
            <p className="text-xs text-gold-primary">
              Verifying LITERTLM magic header &amp; SHA-256 digest...
            </p>
          ) : modelState.status === 'ready' ? (
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-xs text-success">
                Stored locally in browser {modelState.storageKind.toUpperCase()} (
                {formatModelMb(modelState.sizeBytes)})
                {webMultimodalEmbedder.metrics.isInitialized
                  ? ` · Loaded in ${webMultimodalEmbedder.metrics.modelLoadMs} ms`
                  : ''}
              </p>
              <Button
                variant="ghost"
                size="sm"
                leftIcon={<Trash2 className="h-3.5 w-3.5 text-slate-muted" />}
                onClick={() => setConfirmDeleteModelOpen(true)}
              >
                Remove Model
              </Button>
            </div>
          ) : modelState.status === 'error' ? (
            <div className="space-y-2.5">
              <p className="text-xs text-danger">{modelState.message}</p>
              <Button
                variant="primary"
                size="sm"
                leftIcon={<RefreshCw className="h-4 w-4" />}
                onClick={() => void handleDownloadModel()}
              >
                {modelState.canResume ? 'Resume Download' : 'Retry Download'}
              </Button>
            </div>
          ) : (
            <p className="text-xs text-slate-muted">Checking local model storage...</p>
          )}
        </Card>

        {/* Card 2: Folder & Local Index Status */}
        <Card elevated padding="lg" className="space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div>
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gold-primary">
                IndexedDB Vector &amp; OCR Index
              </p>
              <h2 className="text-base font-semibold text-white">
                {folderName ? `Folder: ${folderName}` : 'No Folder Connected'}
              </h2>
            </div>
            <Badge tone="slate">{indexedCount} indexed</Badge>
          </div>

          <p className="text-xs text-slate-muted">
            {indexingProgress.isIndexing
              ? indexingProgress.statusMessage
              : `${indexedCount} indexed · ${vectorCount} visual vectors · ${failedCount} failed · ${accessLostCount} access lost`}
          </p>

          {indexingProgress.isIndexing ? (
            <div className="space-y-2.5">
              <div className="h-2 overflow-hidden rounded-full bg-midnight-secondary">
                <div
                  className="h-full rounded-full bg-gold-primary transition-all"
                  style={{
                    width: `${
                      indexingProgress.totalCount > 0
                        ? Math.round((indexingProgress.processedCount / indexingProgress.totalCount) * 100)
                        : 0
                    }%`,
                  }}
                />
              </div>
              <Button variant="secondary" size="sm" onClick={() => webPhotoIndexManager.cancel()}>
                Cancel Indexing
              </Button>
            </div>
          ) : (
            <div className="flex flex-wrap items-center gap-2.5">
              <Link to={ROUTES.SCAN}>
                <Button variant="secondary" size="sm" leftIcon={<FolderOpen className="h-4 w-4" />}>
                  {folderName ? 'Change Folder' : 'Select Folder'}
                </Button>
              </Link>
              <Button
                variant="primary"
                size="sm"
                leftIcon={<Sparkles className="h-4 w-4" />}
                onClick={() => void handleStartIndexing(false)}
              >
                {indexedCount > 0 ? 'Re-index Folder' : 'Index Folder On-Device'}
              </Button>
            </div>
          )}
        </Card>
      </div>

      {/* Search Card */}
      <Card elevated padding="lg" className="space-y-4">
        <div className="space-y-1">
          <h2 className="text-base font-semibold text-white">Ask for any photo or document</h2>
          <p className="text-xs text-slate-muted">
            Supports different phrasings, destinations (e.g., Bangalore/Bengaluru), amounts, dates, and visual subjects.
          </p>
        </div>

        <div className="flex flex-col gap-3 sm:flex-row">
          <div className="flex-1">
            <SearchInput
              value={query}
              onChange={(val) => {
                setQuery(val)
                setSearchError(null)
              }}
              onSubmit={() => void runSearch()}
              placeholder='e.g. "Find my train ticket to Bangalore"'
              shortcutHint="Enter"
            />
          </div>
          <Button
            variant="primary"
            size="md"
            leftIcon={<Search className="h-4 w-4" />}
            onClick={() => void runSearch()}
            isLoading={isSearching}
          >
            Search Photos
          </Button>
          {response || query ? (
            <Button
              variant="secondary"
              size="md"
              onClick={() => {
                setQuery('')
                setResponse(null)
                setSearchError(null)
              }}
            >
              Clear
            </Button>
          ) : null}
        </div>

        <div className="flex flex-wrap gap-2">
          {QUICK_PROMPTS.map((prompt) => (
            <button
              key={prompt}
              type="button"
              onClick={() => {
                setQuery(prompt)
                void runSearch(prompt)
              }}
              className="rounded-xl border border-midnight-border bg-midnight-secondary px-3 py-1.5 text-xs text-slate-muted transition-colors hover:border-gold-primary/50 hover:text-white cursor-pointer"
            >
              {prompt}
            </button>
          ))}
        </div>
      </Card>

      {searchError ? (
        <Card padding="md" className="border-danger/45 bg-danger/10">
          <div className="flex flex-wrap items-center justify-between gap-3 text-sm text-danger">
            <div className="flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0" />
              <span>{searchError}</span>
            </div>
            <Link to={ROUTES.SCAN}>
              <Button variant="secondary" size="sm">
                Select Folder
              </Button>
            </Link>
          </div>
        </Card>
      ) : null}

      {/* Search Results */}
      {response ? (
        <div className="space-y-4">
          <Card padding="md" className="space-y-1.5 bg-midnight-elevated">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <p className="text-xs font-semibold text-gold-primary">
                {response.results.length} match{response.results.length === 1 ? '' : 'es'} ·{' '}
                {response.searchLatencyMs} ms ·{' '}
                {response.modelUsed ? 'EmbeddingGemma 2 + Browser OCR' : 'Browser OCR + Category Index'}
              </p>
            </div>
            <p className="text-xs text-slate-muted">{response.parsedQuery.interpretedSummary}</p>
          </Card>

          {response.peopleCountLimitationNote ? (
            <Card padding="md" className="border-gold-primary/35 bg-gold-primary/10">
              <p className="text-xs text-gold-primary">{response.peopleCountLimitationNote}</p>
            </Card>
          ) : null}

          {response.clarificationPrompt ? (
            <Card padding="md" className="border-amber-accent/45 bg-midnight-card">
              <p className="text-xs text-white">{response.clarificationPrompt}</p>
            </Card>
          ) : null}

          {response.results.length === 0 ? (
            <EmptyState
              icon={<ShieldCheck className="h-6 w-6" />}
              title="No relevant photos found"
              description={response.emptyStateMessage || EMPTY_RESULTS_MESSAGE}
              action={
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={() => {
                    setQuery('')
                    setResponse(null)
                  }}
                >
                  Search Again
                </Button>
              }
            />
          ) : (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {response.results.map((match: RetrievalMatchResult) => {
                const rec = match.record
                const dateLabel =
                  rec.extractedDate || new Date(rec.capturedAtMs).toLocaleDateString()
                return (
                  <Card
                    key={rec.imageId}
                    padding="sm"
                    className="flex flex-col gap-3 transition-colors hover:border-gold-primary/50"
                  >
                    <button
                      type="button"
                      onClick={() => void handleOpenOriginal(rec)}
                      className="block w-full text-left cursor-pointer"
                    >
                      <IndexedLocalThumb
                        record={rec}
                        className="h-44 w-full rounded-xl border border-midnight-border"
                      />
                    </button>

                    <div className="space-y-1.5 px-1 flex-1">
                      <div className="flex items-center justify-between gap-2">
                        <CategoryBadge category={rec.predictedCategory || 'Other'} />
                        <span className="text-xs font-semibold text-gold-primary">
                          {match.confidenceLabel} · {Math.round(match.finalScore * 100)}%
                        </span>
                      </div>

                      <p className="truncate text-sm font-semibold text-white">
                        {rec.extractedTitle || rec.displayName}
                      </p>

                      <p className="text-[11px] text-slate-dim">
                        {dateLabel}
                        {rec.width > 0 && rec.height > 0 ? ` · ${rec.width}x${rec.height}` : ''}
                        {` · ${formatBytes(rec.sizeBytes)}`}
                        {rec.extractedAmount !== null ? ` · ₹${Math.round(rec.extractedAmount)}` : ''}
                      </p>

                      <p className="line-clamp-2 text-xs text-slate-muted">
                        {match.matchReasons.join(' • ')}
                      </p>
                    </div>

                    <div className="flex items-center gap-2 px-1 pb-1">
                      <Button
                        variant="primary"
                        size="sm"
                        className="flex-1"
                        leftIcon={<ExternalLink className="h-3.5 w-3.5" />}
                        onClick={() => void handleOpenOriginal(rec)}
                      >
                        Open Original Photo
                      </Button>
                    </div>
                  </Card>
                )
              })}
            </div>
          )}
        </div>
      ) : null}

      {/* Original Image Lightbox Modal */}
      {lightboxRecord ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4">
          <div className="relative max-h-[92vh] w-full max-w-3xl overflow-hidden rounded-2xl border border-midnight-border bg-midnight-card p-4 space-y-3">
            <div className="flex items-center justify-between gap-3">
              <div className="min-w-0">
                <p className="truncate text-sm font-semibold text-white">
                  {lightboxRecord.record.extractedTitle || lightboxRecord.record.displayName}
                </p>
                <p className="text-xs text-slate-muted">
                  Original local file · {lightboxRecord.record.predictedCategory}
                </p>
              </div>
              <div className="flex items-center gap-2">
                <a
                  href={lightboxRecord.url}
                  target="_blank"
                  rel="noreferrer"
                  className="inline-flex items-center gap-1 rounded-xl border border-midnight-border bg-midnight-secondary px-3 py-1.5 text-xs font-medium text-gold-primary hover:border-gold-primary/50"
                >
                  <ExternalLink className="h-3.5 w-3.5" />
                  Open Full Tab
                </a>
                <button
                  type="button"
                  onClick={() => setLightboxRecord(null)}
                  aria-label="Close image viewer"
                  className="rounded-xl border border-midnight-border bg-midnight-secondary p-1.5 text-white hover:border-gold-primary/50 cursor-pointer"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
            <img
              src={lightboxRecord.url}
              alt={lightboxRecord.record.displayName}
              className="mx-auto max-h-[75vh] w-auto rounded-xl object-contain"
            />
          </div>
        </div>
      ) : null}

      {/* Open-Source Licences Modal */}
      {licensesOpen ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4">
          <div className="w-full max-w-xl rounded-2xl border border-midnight-border bg-midnight-card p-5 space-y-4">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold text-gold-primary">
                On-Device AI Model &amp; SDK Licences
              </h3>
              <button
                type="button"
                onClick={() => setLicensesOpen(false)}
                className="rounded-lg p-1 text-slate-muted hover:text-white cursor-pointer"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <pre className="max-h-80 overflow-y-auto whitespace-pre-wrap rounded-xl border border-midnight-border bg-midnight-secondary p-3 text-xs text-slate-muted font-sans">
              {licenseText}
            </pre>
            <div className="flex justify-end">
              <Button variant="primary" size="sm" onClick={() => setLicensesOpen(false)}>
                Close
              </Button>
            </div>
          </div>
        </div>
      ) : null}

      <ConfirmDialog
        open={confirmDeleteModelOpen}
        onClose={() => setConfirmDeleteModelOpen(false)}
        onConfirm={() => void handleDeleteModel()}
        title="Remove EmbeddingGemma 2 weights?"
        description="Deletes the 388 MB model file from your browser's local storage. Your photos and OCR index stay untouched, and you can re-download anytime."
        confirmLabel="Remove Weights"
        cancelLabel="Keep"
        tone="danger"
      />
    </div>
  )
}
