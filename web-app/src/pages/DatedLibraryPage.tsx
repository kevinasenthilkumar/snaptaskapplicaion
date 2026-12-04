import { useEffect, useMemo, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  Calendar,
  CheckCircle2,
  Clock,
  Folder,
  FolderOpen,
  Plus,
  ScanLine,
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
  Input,
  Modal,
  SearchInput,
  SectionHeader,
  Select,
  SkeletonCard,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { datedItemService, normalizeApiError } from '@/services'
import type {
  DatedItem,
  DatedItemCategory,
  DatedItemPriority,
  Screenshot,
} from '@/types/api'
import { cn } from '@/utilities/cn'
import { dismissAllSnapTaskScreenshots, listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES, SCREENSHOT_CATEGORIES } from '@/utilities/navigation'

type TimeframeFilter = 'all' | 'overdue' | 'today' | 'this_week' | 'upcoming'

const DATED_CATEGORIES: Array<{ value: Exclude<DatedItemCategory, 'Tickets & Events'>; label: string }> = [
  { value: 'ticket', label: 'Ticket' },
  { value: 'bill', label: 'Bill' },
  { value: 'event', label: 'Event' },
  { value: 'reservation', label: 'Reservation' },
  { value: 'appointment', label: 'Appointment' },
  { value: 'deadline', label: 'Deadline' },
  { value: 'travel', label: 'Travel' },
  { value: 'booking', label: 'Booking' },
  { value: 'other', label: 'Other' },
]

export function DatedLibraryPage() {
  const { showToast } = useToast()
  const [searchParams, setSearchParams] = useSearchParams()
  const query = searchParams.get('q') ?? ''

  const [screenshots, setScreenshots] = useState<Screenshot[]>([])
  const [datedItems, setDatedItems] = useState<DatedItem[]>([])
  const [loading, setLoading] = useState(true)
  const [selectedCategory, setSelectedCategory] = useState<string>('All')
  const [timeframe, setTimeframe] = useState<TimeframeFilter>('all')
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)

  const [createOpen, setCreateOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [selectedShotId, setSelectedShotId] = useState('')
  const [datedCategory, setDatedCategory] =
    useState<Exclude<DatedItemCategory, 'Tickets & Events'>>('event')
  const [eventDate, setEventDate] = useState(() => new Date().toISOString().slice(0, 10))
  const [location, setLocation] = useState('')
  const [priority, setPriority] = useState<DatedItemPriority>('medium')
  const [creating, setCreating] = useState(false)

  useEffect(() => {
    let active = true
    Promise.all([
      listAllUserScreenshots(),
      datedItemService.list({
        timeframe: timeframe === 'all' ? undefined : timeframe,
        limit: 100,
      }),
    ])
      .then(([shots, dItems]) => {
        if (active) {
          setScreenshots(shots)
          setDatedItems(Array.isArray(dItems) ? dItems : [])
        }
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
  }, [timeframe, showToast])

  const countsByCategory = useMemo(() => {
    const counts = new Map<string, number>()
    for (const cat of SCREENSHOT_CATEGORIES) {
      counts.set(cat, 0)
    }
    for (const shot of screenshots) {
      const cat = shot.category || 'Other'
      counts.set(cat, (counts.get(cat) ?? 0) + 1)
    }
    return counts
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

  function handleQueryChange(nextValue: string) {
    if (nextValue.trim()) {
      setSearchParams({ q: nextValue })
    } else {
      setSearchParams({})
    }
  }

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setScreenshots([])
      setDatedItems([])
      setSelectedCategory('All')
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

  async function handleCreateDatedItem(event: FormEvent) {
    event.preventDefault()
    const shotId = Number(selectedShotId || screenshots[0]?.id)
    if (!title.trim() || !shotId) {
      showToast({
        tone: 'warning',
        title: 'Screenshot required',
        description: 'Scan or select a screenshot first to attach a dated task.',
      })
      return
    }
    setCreating(true)
    try {
      const created = await datedItemService.create({
        screenshot_id: shotId,
        title: title.trim(),
        category: datedCategory,
        event_date: eventDate,
        location: location.trim() || undefined,
        priority,
      })
      setDatedItems((prev) => [created, ...prev])
      setCreateOpen(false)
      setTitle('')
      setLocation('')
      showToast({ tone: 'success', title: 'Dated item added', description: created.title })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not create dated item',
        description: normalizeApiError(error).message,
      })
    } finally {
      setCreating(false)
    }
  }

  async function handleCompleteDatedItem(id: number) {
    try {
      const updated = await datedItemService.complete(id)
      setDatedItems((prev) => prev.map((it) => (it.id === id ? updated : it)))
      showToast({ tone: 'success', title: 'Marked completed' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Update failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleDeleteDatedItem(id: number) {
    try {
      await datedItemService.remove(id)
      setDatedItems((prev) => prev.filter((it) => it.id !== id))
      showToast({ tone: 'info', title: 'Dated item deleted' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Delete failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Organized Folders"
        title="Dated Screenshots & Library"
        subtitle="Browse AI-sorted category folders and time-sensitive items, or dismiss scanned copies from SnapTask without affecting original files."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={screenshots.length > 0 ? 'happy' : 'idle'} />
            <Button
              variant="secondary"
              size="md"
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => setCreateOpen(true)}
            >
              Add Dated Task
            </Button>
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

      {/* Category Folder Cards */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-5">
        {SCREENSHOT_CATEGORIES.map((category) => {
          const count = countsByCategory.get(category) ?? 0
          const active = selectedCategory === category
          return (
            <button
              key={category}
              type="button"
              onClick={() => setSelectedCategory((prev) => (prev === category ? 'All' : category))}
              className={cn(
                'flex flex-col justify-between rounded-[18px] border p-3.5 text-left transition-colors cursor-pointer',
                active
                  ? 'border-gold-primary/60 bg-gold-primary/15'
                  : 'border-midnight-border bg-midnight-card hover:border-gold-primary/35'
              )}
            >
              <div className="flex items-center justify-between gap-2">
                {count > 0 ? (
                  <FolderOpen className="h-4.5 w-4.5 text-gold-primary" />
                ) : (
                  <Folder className="h-4.5 w-4.5 text-slate-dim" />
                )}
                <Badge tone={count > 0 ? 'gold' : 'slate'}>{count}</Badge>
              </div>
              <p className="mt-3 truncate text-xs font-semibold text-white">{category}</p>
            </button>
          )
        })}
      </div>

      {/* Time-Sensitive Dated Items Section */}
      <Card padding="lg" className="space-y-4">
        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
              Event & Deadline Tracker
            </p>
            <h2 className="text-base font-semibold text-white">
              Scheduled Dated Items ({datedItems.length})
            </h2>
          </div>

          <div className="flex flex-wrap gap-1.5">
            {(['all', 'overdue', 'today', 'this_week', 'upcoming'] as TimeframeFilter[]).map((tf) => (
              <button
                key={tf}
                type="button"
                onClick={() => {
                  setLoading(true)
                  setTimeframe(tf)
                }}
                className={cn(
                  'rounded-full border px-3 py-1 text-xs font-medium capitalize transition-colors cursor-pointer',
                  timeframe === tf
                    ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                    : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:text-white'
                )}
              >
                {tf.replace('_', ' ')}
              </button>
            ))}
          </div>
        </div>

        {datedItems.length === 0 ? (
          <p className="text-xs text-slate-muted">
            No dated tickets, bills, or deadlines match the selected timeframe.
          </p>
        ) : (
          <div className="grid gap-3 md:grid-cols-2">
            {datedItems.map((item) => (
              <div
                key={item.id}
                className="flex items-start justify-between gap-3 rounded-2xl border border-midnight-border bg-midnight-secondary p-4"
              >
                <div className="min-w-0 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <CategoryBadge category={item.category} />
                    <Badge tone={item.status === 'completed' ? 'success' : item.priority === 'high' ? 'danger' : 'slate'}>
                      {item.status === 'completed' ? 'Completed' : `${item.priority} priority`}
                    </Badge>
                  </div>
                  <Link
                    to={item.screenshot_id ? `/screenshots/${item.screenshot_id}` : '#'}
                    className="block truncate text-sm font-semibold text-white hover:text-gold-primary"
                  >
                    {item.title}
                  </Link>
                  <div className="flex flex-wrap items-center gap-3 text-xs text-slate-muted">
                    <span className="inline-flex items-center gap-1">
                      <Calendar className="h-3.5 w-3.5 text-gold-primary" />
                      {item.event_date || 'No date'}
                    </span>
                    {item.event_time ? (
                      <span className="inline-flex items-center gap-1">
                        <Clock className="h-3.5 w-3.5" />
                        {item.event_time}
                      </span>
                    ) : null}
                    {item.location ? <span>{item.location}</span> : null}
                  </div>
                </div>

                <div className="flex shrink-0 items-center gap-1">
                  {item.status !== 'completed' ? (
                    <button
                      type="button"
                      onClick={() => handleCompleteDatedItem(item.id)}
                      aria-label="Mark completed"
                      className="rounded-lg p-1.5 text-slate-muted hover:bg-success/15 hover:text-success cursor-pointer"
                    >
                      <CheckCircle2 className="h-4 w-4" />
                    </button>
                  ) : null}
                  <button
                    type="button"
                    onClick={() => handleDeleteDatedItem(item.id)}
                    aria-label="Delete dated item"
                    className="rounded-lg p-1.5 text-slate-muted hover:bg-danger/15 hover:text-danger cursor-pointer"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </Card>

      {/* Filter & Search Bar */}
      <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-center gap-2">
          <Button
            variant={selectedCategory === 'All' ? 'primary' : 'secondary'}
            size="sm"
            onClick={() => setSelectedCategory('All')}
          >
            All Folders ({screenshots.length})
          </Button>
          {selectedCategory !== 'All' ? <Badge tone="gold">{selectedCategory}</Badge> : null}
        </div>
        <div className="w-full sm:max-w-xs">
          <SearchInput
            value={query}
            onChange={handleQueryChange}
            placeholder="Filter scanned results..."
          />
        </div>
      </div>

      {/* Results Grid */}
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
              : 'No screenshots match this filter'
          }
          description={
            screenshots.length === 0
              ? 'Use Scan My Screenshots whenever you want to select photos and let SnapTask classify them into folders.'
              : 'Try clearing the search term or switching back to All Folders.'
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
                onClick={() => {
                  setSelectedCategory('All')
                  handleQueryChange('')
                }}
              >
                Reset Filters
              </Button>
            )
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {filteredScreenshots.map((shot) => (
            <Link
              key={shot.id}
              to={`/screenshots/${shot.id}`}
              className="group block"
            >
              <Card padding="sm" interactive className="flex flex-col gap-3">
                <ProtectedScreenshotThumb
                  screenshotId={shot.id}
                  alt={shot.extracted_title || shot.file_name}
                  className="h-44 w-full rounded-xl border border-midnight-border"
                />
                <div className="space-y-1.5 px-1">
                  <div className="flex items-center justify-between gap-2">
                    <CategoryBadge category={shot.category || 'Other'} />
                    {shot.extracted_date ? <Badge tone="info">{shot.extracted_date}</Badge> : null}
                  </div>
                  <p className="truncate text-sm font-semibold text-white group-hover:text-gold-primary">
                    {shot.extracted_title || shot.file_name}
                  </p>
                  <p className="line-clamp-2 text-xs text-slate-muted">
                    {shot.summary || shot.ocr_text || 'Classified screenshot'}
                  </p>
                </div>
              </Card>
            </Link>
          ))}
        </div>
      )}

      {/* Create Dated Task Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Add Dated Task / Ticket"
        description="Attach an event, bill, reservation, or deadline to a scanned screenshot."
      >
        {screenshots.length === 0 ? (
          <div className="space-y-4 text-sm text-slate-muted">
            <p>
              Dated tasks must link to a scanned screenshot. Click Scan My Screenshots first to add a
              screenshot to SnapTask.
            </p>
            <div className="flex justify-end gap-2">
              <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
                Close
              </Button>
              <Link to={ROUTES.SCAN}>
                <Button variant="primary" leftIcon={<ScanLine className="h-4 w-4" />}>
                  Scan My Screenshots
                </Button>
              </Link>
            </div>
          </div>
        ) : (
          <form onSubmit={handleCreateDatedItem} className="space-y-4">
            <Select
              label="Linked Screenshot"
              value={selectedShotId || String(screenshots[0]?.id ?? '')}
              onChange={(e) => setSelectedShotId(e.target.value)}
              options={screenshots.map((s) => ({
                label: s.extracted_title || s.file_name,
                value: String(s.id),
              }))}
            />
            <Input
              label="Title"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="e.g., Flight boarding pass BA204"
              required
            />
            <div className="grid gap-3 sm:grid-cols-2">
              <Select
                label="Category"
                value={datedCategory}
                onChange={(e) =>
                  setDatedCategory(e.target.value as Exclude<DatedItemCategory, 'Tickets & Events'>)
                }
                options={DATED_CATEGORIES}
              />
              <Select
                label="Priority"
                value={priority}
                onChange={(e) => setPriority(e.target.value as DatedItemPriority)}
                options={[
                  { label: 'Low', value: 'low' },
                  { label: 'Medium', value: 'medium' },
                  { label: 'High', value: 'high' },
                ]}
              />
            </div>
            <div className="grid gap-3 sm:grid-cols-2">
              <Input
                label="Event / Due Date"
                type="date"
                value={eventDate}
                onChange={(e) => setEventDate(e.target.value)}
                required
              />
              <Input
                label="Location"
                value={location}
                onChange={(e) => setLocation(e.target.value)}
                placeholder="Optional venue or city"
              />
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
                Cancel
              </Button>
              <Button type="submit" variant="primary" isLoading={creating}>
                Save Dated Item
              </Button>
            </div>
          </form>
        )}
      </Modal>

      <ConfirmDialog
        open={confirmDismissOpen}
        onClose={() => setConfirmDismissOpen(false)}
        onConfirm={handleConfirmDismiss}
        title="Dismiss all scanned screenshots?"
        description="Every folder and category in SnapTask will be emptied and temporary uploaded copies will be removed. Original photos on your device are not affected."
        confirmLabel="Dismiss All"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={isDismissing}
      />
    </div>
  )
}
