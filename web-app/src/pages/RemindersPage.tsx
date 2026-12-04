import { useEffect, useState, type FormEvent } from 'react'
import {
  AlertTriangle,
  BellRing,
  CheckCircle2,
  Clock,
  Plus,
  RefreshCw,
  Trash2,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import {
  Badge,
  Button,
  Card,
  EmptyState,
  Input,
  Modal,
  SectionHeader,
  SkeletonTable,
  Textarea,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, reminderService } from '@/services'
import type { Reminder, ReminderFilter } from '@/types/api'
import { cn } from '@/utilities/cn'

const FILTERS: Array<{ value: ReminderFilter; label: string }> = [
  { value: 'all', label: 'All' },
  { value: 'overdue', label: 'Overdue' },
  { value: 'today', label: 'Today' },
  { value: 'this_week', label: 'This Week' },
  { value: 'upcoming', label: 'Upcoming' },
  { value: 'completed', label: 'Completed' },
]

export function RemindersPage() {
  const { showToast } = useToast()

  const [filter, setFilter] = useState<ReminderFilter>('all')
  const [reminders, setReminders] = useState<Reminder[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  const [createOpen, setCreateOpen] = useState(false)
  const [title, setTitle] = useState('')
  const [triggerAt, setTriggerAt] = useState('')
  const [note, setNote] = useState('')
  const [submitting, setSubmitting] = useState(false)

  useEffect(() => {
    let active = true
    reminderService
      .list(filter, 100)
      .then((res) => {
        if (active) {
          setReminders(res.reminders ?? [])
          setLoadError(null)
        }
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
  }, [filter, reloadNonce])

  function reload() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleCreate(event: FormEvent) {
    event.preventDefault()
    if (!title.trim() || !triggerAt) return
    setSubmitting(true)
    try {
      const formattedTrigger =
        triggerAt.replace('T', ' ') + (triggerAt.length === 16 ? ':00' : '')
      const created = await reminderService.create({
        title: title.trim(),
        trigger_at: formattedTrigger,
        note: note.trim() || undefined,
      })
      setReminders((prev) => [created, ...prev])
      setCreateOpen(false)
      setTitle('')
      setTriggerAt('')
      setNote('')
      showToast({ tone: 'success', title: 'Reminder scheduled' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Create reminder failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setSubmitting(false)
    }
  }

  async function handleSnooze(id: number, minutes: number) {
    setBusyId(id)
    try {
      const updated = await reminderService.snooze(id, { minutes })
      setReminders((prev) => prev.map((r) => (r.id === id ? updated : r)))
      showToast({
        tone: 'info',
        title: minutes >= 1440 ? 'Snoozed 1 day' : `Snoozed ${minutes} minutes`,
      })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Snooze failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleComplete(id: number) {
    setBusyId(id)
    try {
      const updated = await reminderService.complete(id)
      setReminders((prev) => prev.map((r) => (r.id === id ? updated : r)))
      showToast({ tone: 'success', title: 'Reminder marked complete' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Completion failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleDelete(id: number) {
    setBusyId(id)
    try {
      await reminderService.remove(id)
      setReminders((prev) => prev.filter((r) => r.id !== id))
      showToast({ tone: 'info', title: 'Reminder removed' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Delete failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Schedule"
        title="Reminders"
        subtitle="Stay ahead of tickets, bills, renewals, and scheduled screenshot alerts."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" mood={reminders.length > 0 ? 'happy' : 'idle'} />
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={reload}
            >
              Refresh
            </Button>
            <Button
              variant="primary"
              size="md"
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => setCreateOpen(true)}
            >
              New Reminder
            </Button>
          </div>
        }
      />

      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <button
            key={f.value}
            type="button"
            onClick={() => {
              setLoading(true)
              setFilter(f.value)
            }}
            className={cn(
              'rounded-full border px-3.5 py-1.5 text-xs font-medium transition-colors cursor-pointer',
              filter === f.value
                ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                : 'border-midnight-border bg-midnight-card text-slate-muted hover:text-white'
            )}
          >
            {f.label}
          </button>
        ))}
      </div>

      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45">
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-3 text-sm text-white">
              <AlertTriangle className="h-5 w-5 text-danger" />
              <span>{loadError}</span>
            </div>
            <Button variant="primary" size="sm" onClick={reload}>
              Retry
            </Button>
          </div>
        </Card>
      ) : null}

      {loading ? (
        <SkeletonTable rows={4} />
      ) : reminders.length === 0 ? (
        <EmptyState
          icon={<BellRing className="h-6 w-6" />}
          title="No reminders in this view"
          description="Create a reminder here or from any screenshot detail page to keep track of due dates."
          action={
            <Button variant="primary" size="md" onClick={() => setCreateOpen(true)}>
              Schedule Reminder
            </Button>
          }
        />
      ) : (
        <div className="space-y-3">
          {reminders.map((rem) => (
            <Card key={rem.id} padding="md" className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge
                    tone={
                      rem.status === 'completed'
                        ? 'success'
                        : rem.status === 'snoozed'
                          ? 'amber'
                          : 'gold'
                    }
                  >
                    {rem.status}
                  </Badge>
                  {rem.snooze_count > 0 ? (
                    <Badge tone="slate">Snoozed ×{rem.snooze_count}</Badge>
                  ) : null}
                </div>
                <p className="text-sm font-semibold text-white">{rem.title}</p>
                {rem.note ? <p className="text-xs text-slate-muted">{rem.note}</p> : null}
                <p className="inline-flex items-center gap-1.5 text-xs text-slate-dim">
                  <Clock className="h-3.5 w-3.5 text-gold-primary" />
                  <span>{rem.snoozed_until || rem.trigger_at}</span>
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {rem.status !== 'completed' ? (
                  <>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => handleSnooze(rem.id, 60)}
                      isLoading={busyId === rem.id}
                    >
                      +1h
                    </Button>
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => handleSnooze(rem.id, 1440)}
                      isLoading={busyId === rem.id}
                    >
                      +1d
                    </Button>
                    <Button
                      variant="primary"
                      size="sm"
                      leftIcon={<CheckCircle2 className="h-3.5 w-3.5" />}
                      onClick={() => handleComplete(rem.id)}
                      isLoading={busyId === rem.id}
                    >
                      Complete
                    </Button>
                  </>
                ) : null}
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => handleDelete(rem.id)}
                  disabled={busyId === rem.id}
                  aria-label="Delete reminder"
                >
                  <Trash2 className="h-4 w-4 text-danger" />
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}

      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Schedule New Reminder"
        description="Set a notification trigger for an upcoming event, bill, or cleanup review."
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <Input
            label="Title"
            value={title}
            onChange={(e) => setTitle(e.target.value)}
            placeholder="e.g., Pay utility bill before deadline"
            required
          />
          <Input
            label="Trigger Date & Time"
            type="datetime-local"
            value={triggerAt}
            onChange={(e) => setTriggerAt(e.target.value)}
            required
          />
          <Textarea
            label="Notes (optional)"
            value={note}
            onChange={(e) => setNote(e.target.value)}
            placeholder="Additional details..."
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" isLoading={submitting}>
              Create Reminder
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  )
}
