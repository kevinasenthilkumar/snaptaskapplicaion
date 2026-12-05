import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { Folder, FolderOpen, ScanLine, Trash2 } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  SearchInput,
  SectionHeader,
  Select,
  SkeletonCard,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, screenshotService } from '@/services'
import type { Screenshot } from '@/types/api'
import { cn } from '@/utilities/cn'
import { dismissAllSnapTaskScreenshots, listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES, SCREENSHOT_CATEGORIES } from '@/utilities/navigation'

export function DatedLibraryPage() {
  const { showToast } = useToast()
  const [searchParams, setSearchParams] = useSearchParams()
  const query = searchParams.get('q') ?? ''
  const selectedCategory = searchParams.get('category') || 'All'

  const [screenshots, setScreenshots] = useState<Screenshot[]>([])
  const [loading, setLoading] = useState(true)
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)
  const [reclassifyingId, setReclassifyingId] = useState<number | null>(null)

  useEffect(() => {
    let active = true
    listAllUserScreenshots()
      .then((items) => {
        if (active) setScreenshots(items)
      })
      .catch((error) => {
        if (!active) return
        showToast({
          tone: 'error',
          title: 'Could not load folders',
          description: normalizeApiError(error).message,
        })
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [showToast])

  const folderStats = useMemo(() => {
    const map = new Map<string, { count: number; bytes: number }>()
    for (const cat of SCREENSHOT_CATEGORIES) {
      map.set(cat, { count: 0, bytes: 0 })
    }
    for (const shot of screenshots) {
      const cat = shot.category || 'Other'
      const current = map.get(cat) ?? { count: 0, bytes: 0 }
      map.set(cat, {
        count: current.count + 1,
        bytes: current.bytes + (shot.file_size || 0),
      })
    }
    return map
  }, [screenshots])

  const filteredScreenshots = useMemo(() => {
    const q = query.trim().toLowerCase()
    return screenshots.filter((shot) => {
      if (selectedCategory !== 'All' && (shot.category || 'Other') !== selectedCategory) {
        return false
      }
      if (!q) return true
      const haystack = [
        shot.extracted_title,
        shot.file_name,
        shot.category,
        shot.summary,
        shot.ocr_text,
        shot.extracted_date,
      ]
        .filter(Boolean)
        .join(' ')
        .toLowerCase()
      return haystack.includes(q)
    })
  }, [screenshots, selectedCategory, query])

  function setFilterParams(nextCategory: string, nextQuery: string) {
    const params: Record<string, string> = {}
    if (nextCategory && nextCategory !== 'All') params.category = nextCategory
    if (nextQuery.trim()) params.q = nextQuery
    setSearchParams(params)
  }

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setScreenshots([])
      setFilterParams('All', '')
      setConfirmDismissOpen(false)
      showToast({
        tone: 'info',
        title: 'All folders cleared',
        description:
          'Scanned screenshots were removed from every SnapTask folder while leaving your original photos untouched.',
      })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Dismiss failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setIsDismissing(false)
    }
  }

  async function handleCategoryChange(screenshotId: number, newCategory: string) {
    setReclassifyingId(screenshotId)
    try {
      const updated = await screenshotService.correctCategory(screenshotId, newCategory)
      setScreenshots((prev) => prev.map((s) => (s.id === screenshotId ? updated : s)))
      showToast({
        tone: 'success',
        title: `Moved to ${newCategory}`,
        description: 'Classification updated across Android and Web.',
      })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Category update failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setReclassifyingId(null)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="AI Classification Folders"
        title="Screenshot Library"
        subtitle="Browse screenshots sorted into the 10 trained SnapTask categories or dismiss copies from SnapTask without affecting original files."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={screenshots.length > 0 ? 'happy' : 'idle'} />
            {screenshots.length > 0 ? (
              <Button
                variant="danger"
                size="md"
                leftIcon={<Trash2 className="h-4 w-4" />}
                onClick={() => setConfirmDismissOpen(true)}
                disabled={isDismissing}
              >
                Dismiss
              </Button>
            ) : null}
            <Link to={ROUTES.SCAN}>
              <Button variant="primary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
                Scan My Screenshots
              </Button>
            </Link>
          </div>
        }
      />

      {/* 10 AI Category Folder Cards (matching Android Library folders) */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
        {SCREENSHOT_CATEGORIES.map((category) => {
          const stat = folderStats.get(category) ?? { count: 0, bytes: 0 }
          const active = selectedCategory === category
          const mb = (stat.bytes / 1024 / 1024).toFixed(2)
          return (
            <button
              key={category}
              type="button"
              onClick={() =>
                setFilterParams(selectedCategory === category ? 'All' : category, query)
              }
              className={cn(
                'flex flex-col justify-between rounded-[18px] border p-3.5 text-left transition-colors cursor-pointer',
                active
                  ? 'border-gold-primary/60 bg-gold-primary/15'
                  : 'border-midnight-border bg-midnight-card hover:border-gold-primary/35'
              )}
            >
              <div className="flex items-center justify-between gap-2">
                {stat.count > 0 ? (
                  <FolderOpen className="h-4.5 w-4.5 text-gold-primary" />
                ) : (
                  <Folder className="h-4.5 w-4.5 text-slate-dim" />
                )}
                <Badge tone={stat.count > 0 ? 'gold' : 'slate'}>{stat.count}</Badge>
              </div>
              <p className="mt-3 truncate text-xs font-semibold text-white">{category}</p>
              <p className="mt-0.5 text-[11px] text-slate-dim">{mb} MB</p>
            </button>
          )
        })}
      </div>

      {/* Filter & Search Bar */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-2">
          <Button
            variant={selectedCategory === 'All' ? 'primary' : 'secondary'}
            size="sm"
            onClick={() => setFilterParams('All', query)}
          >
            All Categories ({screenshots.length})
          </Button>
          {selectedCategory !== 'All' ? <Badge tone="gold">{selectedCategory}</Badge> : null}
        </div>
        <div className="w-full sm:max-w-xs">
          <SearchInput
            value={query}
            onChange={(val) => setFilterParams(selectedCategory, val)}
            placeholder="Filter by category, title, or OCR text..."
          />
        </div>
      </div>

      {/* Classified Screenshots Grid */}
      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : filteredScreenshots.length === 0 ? (
        <EmptyState
          icon={<Folder className="h-6 w-6" />}
          title={
            screenshots.length === 0
              ? 'All category folders are empty'
              : 'No screenshots match this folder or filter'
          }
          description={
            screenshots.length === 0
              ? 'Click Scan My Screenshots whenever you want to classify photos into these 10 folders.'
              : 'Try clearing the search query or switching back to All Categories.'
          }
          action={
            screenshots.length === 0 ? (
              <Link to={ROUTES.SCAN}>
                <Button variant="primary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
                  Scan My Screenshots
                </Button>
              </Link>
            ) : (
              <Button
                variant="secondary"
                size="sm"
                onClick={() => setFilterParams('All', '')}
              >
                Show All Folders
              </Button>
            )
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {filteredScreenshots.map((shot) => {
            const confPct = Math.round(
              (shot.classification_confidence || shot.confidence || 0) * 100
            )
            return (
              <Card key={shot.id} padding="sm" className="flex flex-col justify-between gap-3">
                <div className="space-y-3">
                  <Link to={`/screenshots/${shot.id}`} className="block">
                    <ProtectedScreenshotThumb
                      screenshotId={shot.id}
                      alt={shot.extracted_title || shot.file_name}
                      className="h-44 w-full rounded-xl border border-midnight-border"
                    />
                  </Link>
                  <div className="space-y-1.5 px-1">
                    <div className="flex items-center justify-between gap-2">
                      <CategoryBadge category={shot.category || 'Other'} />
                      {confPct > 0 ? <Badge tone="slate">{confPct}%</Badge> : null}
                    </div>
                    <Link
                      to={`/screenshots/${shot.id}`}
                      className="block truncate text-sm font-semibold text-white hover:text-gold-primary"
                    >
                      {shot.extracted_title || shot.file_name}
                    </Link>
                    <p className="line-clamp-2 text-xs text-slate-muted">
                      {shot.summary || shot.ocr_text || 'Classified screenshot'}
                    </p>
                  </div>
                </div>

                <div className="border-t border-midnight-border pt-2.5 px-1 pb-1">
                  <Select
                    aria-label={`Change folder for ${shot.file_name}`}
                    value={shot.category || 'Other'}
                    disabled={reclassifyingId === shot.id}
                    onChange={(e) => void handleCategoryChange(shot.id, e.target.value)}
                    options={SCREENSHOT_CATEGORIES.map((c) => ({ label: `Folder: ${c}`, value: c }))}
                  />
                </div>
              </Card>
            )
          })}
        </div>
      )}

      <ConfirmDialog
        open={confirmDismissOpen}
        onClose={() => setConfirmDismissOpen(false)}
        onConfirm={handleConfirmDismiss}
        title="Dismiss all scanned screenshots?"
        description="Every category folder in SnapTask will be emptied and temporary uploaded copies will be removed. Original photos on your device are not affected."
        confirmLabel="Dismiss All"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={isDismissing}
      />
    </div>
  )
}
