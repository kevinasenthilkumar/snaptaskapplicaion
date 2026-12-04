import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowLeft,
  BellPlus,
  Bookmark,
  Calendar,
  MapPin,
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
  Input,
  Modal,
  SectionHeader,
  Select,
  SkeletonCard,
  Switch,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, reminderService, screenshotService } from '@/services'
import type { Screenshot } from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function ScreenshotDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { showToast } = useToast()
  const screenshotId = Number(id)
  const isValidId = Number.isFinite(screenshotId) && screenshotId > 0

  const [shot, setShot] = useState<Screenshot | null>(null)
  const [loading, setLoading] = useState(isValidId)
  const [loadError, setLoadError] = useState<string | null>(
    isValidId ? null : 'Invalid screenshot ID.'
  )

  const [editTitle, setEditTitle] = useState('')
  const [editCategory, setEditCategory] = useState<'dated' | 'non_dated' | 'unclassified'>('dated')
  const [editDate, setEditDate] = useState('')
  const [saving, setSaving] = useState(false)
  const [analyzing, setAnalyzing] = useState(false)
  const [confirmTrashOpen, setConfirmTrashOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)

  const [reminderOpen, setReminderOpen] = useState(false)
  const [remTitle, setRemTitle] = useState('')
  const [remAt, setRemAt] = useState('')
  const [creatingReminder, setCreatingReminder] = useState(false)

  useEffect(() => {
    if (!isValidId) return

    let active = true
    screenshotService
      .getById(screenshotId)
      .then((item) => {
        if (!active) return
        setShot(item)
        setEditTitle(item.extracted_title || item.file_name || '')
        const normalizedCat =
          item.category === 'dated' || item.category === 'non_dated' || item.category === 'unclassified'
            ? item.category
            : 'dated'
        setEditCategory(normalizedCat)
        setEditDate(item.extracted_date || '')
        setRemTitle(item.extracted_title || item.file_name || 'Screenshot reminder')
      })
      .catch((error) => {
        if (active) setLoadError(normalizeApiError(error).message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [screenshotId, isValidId])

  async function handleToggleKeep(nextKept: boolean) {
    if (!shot) return
    try {
      const updated = await screenshotService.update(shot.id, { is_kept: nextKept })
      setShot(updated)
      showToast({
        tone: 'success',
        title: nextKept ? 'Protected with Keep' : 'Keep protection removed',
      })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Failed to update keep state',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleSaveChanges(event: FormEvent) {
    event.preventDefault()
    if (!shot) return
    setSaving(true)
    try {
      const updated = await screenshotService.update(shot.id, {
        extracted_title: editTitle.trim() || undefined,
        category: editCategory,
        extracted_date: editDate || undefined,
      })
      setShot(updated)
      showToast({ tone: 'success', title: 'Screenshot details saved' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Save failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setSaving(false)
    }
  }

  async function handleReanalyze() {
    if (!shot) return
    setAnalyzing(true)
    try {
      const updated = await screenshotService.analyze(shot.id)
      setShot(updated)
      setEditTitle(updated.extracted_title || updated.file_name || '')
      setEditDate(updated.extracted_date || '')
      showToast({ tone: 'success', title: 'AI analysis complete' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Analysis failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setAnalyzing(false)
    }
  }

  async function handleMoveToTrash() {
    if (!shot) return
    setDeleting(true)
    try {
      await screenshotService.moveToTrash(shot.id)
      setConfirmTrashOpen(false)
      showToast({
        tone: 'info',
        title: 'Moved to Recently Deleted',
        description: 'You can restore it anytime within 30 days.',
      })
      navigate(ROUTES.RECENTLY_DELETED, { replace: true })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not move to trash',
        description: normalizeApiError(error).message,
      })
    } finally {
      setDeleting(false)
    }
  }

  async function handleCreateReminder(event: FormEvent) {
    event.preventDefault()
    if (!remTitle.trim() || !remAt) return
    setCreatingReminder(true)
    try {
      await reminderService.create({
        title: remTitle.trim(),
        trigger_at: remAt.replace('T', ' ') + (remAt.length === 16 ? ':00' : ''),
        note: shot?.summary || undefined,
      })
      setReminderOpen(false)
      showToast({ tone: 'success', title: 'Reminder scheduled' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Reminder failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setCreatingReminder(false)
    }
  }

  if (loading) {
    return (
      <div className="space-y-4">
        <SkeletonCard />
        <SkeletonCard />
      </div>
    )
  }

  if (loadError || !shot) {
    return (
      <EmptyState
        icon={<AlertTriangle className="h-6 w-6 text-danger" />}
        title="Screenshot unavailable"
        description={loadError || 'This screenshot could not be loaded.'}
        action={
          <Link to={ROUTES.DATED_LIBRARY}>
            <Button variant="primary" size="md">
              Back to Library
            </Button>
          </Link>
        }
      />
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link
          to={ROUTES.DATED_LIBRARY}
          className="inline-flex items-center gap-2 text-xs font-medium text-slate-muted hover:text-white"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Library</span>
        </Link>
        <div className="flex items-center gap-2.5">
          <PocketDollMascot size="sm" showShadow={false} />
          <Button
            variant="secondary"
            size="sm"
            leftIcon={<Sparkles className="h-3.5 w-3.5" />}
            onClick={handleReanalyze}
            isLoading={analyzing}
          >
            Re-analyze AI
          </Button>
          <Button
            variant="secondary"
            size="sm"
            leftIcon={<BellPlus className="h-3.5 w-3.5" />}
            onClick={() => setReminderOpen(true)}
          >
            Set Reminder
          </Button>
          <Button
            variant="danger"
            size="sm"
            leftIcon={<Trash2 className="h-3.5 w-3.5" />}
            onClick={() => setConfirmTrashOpen(true)}
          >
            Move to Trash
          </Button>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-12">
        <Card padding="md" className="lg:col-span-5 space-y-4">
          <ProtectedScreenshotThumb
            screenshotId={shot.id}
            alt={shot.extracted_title || shot.file_name}
            className="w-full max-h-[460px] rounded-2xl border border-midnight-border object-contain bg-midnight-bg"
          />
          <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-muted">
            <span>{shot.file_name}</span>
            <span>{shot.file_size_formatted}</span>
          </div>
          {shot.is_sensitive ? (
            <Badge tone="amber">Sensitive metadata detected: {shot.sensitive_types.join(', ')}</Badge>
          ) : null}
        </Card>

        <div className="space-y-6 lg:col-span-7">
          <Card padding="lg" className="space-y-4">
            <SectionHeader
              eyebrow="Inspector"
              title={shot.extracted_title || shot.file_name}
              action={<CategoryBadge category={shot.category || 'Other'} />}
            />

            <div className="flex items-center justify-between rounded-2xl border border-midnight-border bg-midnight-secondary px-4 py-3">
              <div className="flex items-center gap-3">
                <Bookmark className="h-4.5 w-4.5 text-gold-primary" />
                <div>
                  <p className="text-sm font-medium text-white">Keep &amp; Protect</p>
                  <p className="text-xs text-slate-muted">
                    Protected screenshots are excluded from automatic cleanup.
                  </p>
                </div>
              </div>
              <Switch checked={shot.is_kept} onChange={handleToggleKeep} />
            </div>

            <form onSubmit={handleSaveChanges} className="space-y-4">
              <Input
                label="Extracted Title"
                value={editTitle}
                onChange={(e) => setEditTitle(e.target.value)}
              />
              <div className="grid gap-3 sm:grid-cols-2">
                <Select
                  label="Bucket Classification"
                  value={editCategory}
                  onChange={(e) =>
                    setEditCategory(e.target.value as 'dated' | 'non_dated' | 'unclassified')
                  }
                  options={[
                    { label: 'Dated (Events / Bills / Tickets)', value: 'dated' },
                    { label: 'Non-Dated (Reference / Recipes)', value: 'non_dated' },
                    { label: 'Unclassified', value: 'unclassified' },
                  ]}
                />
                <Input
                  label="Extracted Date"
                  type="date"
                  value={editDate}
                  onChange={(e) => setEditDate(e.target.value)}
                />
              </div>
              <div className="flex justify-end">
                <Button type="submit" variant="primary" size="md" isLoading={saving}>
                  Save Metadata
                </Button>
              </div>
            </form>
          </Card>

          <Card padding="lg" className="space-y-3">
            <h2 className="text-sm font-semibold text-white">Extracted AI Summary &amp; OCR</h2>
            <div className="flex flex-wrap gap-3 text-xs text-slate-muted">
              {shot.extracted_date ? (
                <span className="inline-flex items-center gap-1">
                  <Calendar className="h-3.5 w-3.5 text-gold-primary" />
                  {shot.extracted_date}
                </span>
              ) : null}
              {shot.extracted_location ? (
                <span className="inline-flex items-center gap-1">
                  <MapPin className="h-3.5 w-3.5 text-gold-primary" />
                  {shot.extracted_location}
                </span>
              ) : null}
              {shot.extracted_amount !== null ? (
                <Badge tone="gold">
                  {shot.extracted_currency || ''} {shot.extracted_amount}
                </Badge>
              ) : null}
            </div>
            <p className="text-sm text-slate-muted">
              {shot.summary || 'No structured summary available.'}
            </p>
            <pre className="max-h-48 overflow-auto whitespace-pre-wrap rounded-xl border border-midnight-border bg-midnight-secondary p-3 text-xs text-slate-muted">
              {shot.ocr_text || 'No OCR text extracted for this image.'}
            </pre>
          </Card>
        </div>
      </div>

      <Modal
        open={reminderOpen}
        onClose={() => setReminderOpen(false)}
        title="Schedule Reminder"
        description="Trigger a notification before cleanup or deadline."
      >
        <form onSubmit={handleCreateReminder} className="space-y-4">
          <Input
            label="Reminder Title"
            value={remTitle}
            onChange={(e) => setRemTitle(e.target.value)}
            required
          />
          <Input
            label="Remind At"
            type="datetime-local"
            value={remAt}
            onChange={(e) => setRemAt(e.target.value)}
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setReminderOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" isLoading={creatingReminder}>
              Create Reminder
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={confirmTrashOpen}
        onClose={() => setConfirmTrashOpen(false)}
        onConfirm={handleMoveToTrash}
        title="Move screenshot to trash?"
        description="It will remain recoverable inside Recently Deleted for 30 days before permanent removal."
        confirmLabel="Move to Trash"
        tone="danger"
        isLoading={deleting}
      />
    </div>
  )
}
