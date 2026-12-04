import { useEffect, useState } from 'react'
import { AlertTriangle, RefreshCw, RotateCcw, Trash2 } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  SectionHeader,
  SkeletonCard,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, trashService } from '@/services'
import type { TrashItem } from '@/types/api'

export function TrashPage() {
  const { showToast } = useToast()

  const [items, setItems] = useState<TrashItem[]>([])
  const [totalMb, setTotalMb] = useState(0)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [confirmEmptyOpen, setConfirmEmptyOpen] = useState(false)
  const [emptying, setEmptying] = useState(false)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    trashService
      .list(1, 50)
      .then((res) => {
        if (!active) return
        setItems(res.items ?? [])
        setTotalMb(res.total_mb ?? 0)
        setLoadError(null)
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
  }, [reloadNonce])

  function reload() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleRestore(screenshotId: number) {
    setBusyId(screenshotId)
    try {
      await trashService.restore(screenshotId)
      showToast({ tone: 'success', title: 'Screenshot restored' })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Restore failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handlePermanentDelete(screenshotId: number) {
    setBusyId(screenshotId)
    try {
      await trashService.permanentDelete(screenshotId)
      showToast({ tone: 'info', title: 'Deleted permanently' })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Permanent delete failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleRestoreAll() {
    setEmptying(true)
    try {
      const res = await trashService.restoreAll()
      showToast({
        tone: 'success',
        title: `Restored ${res.restored_count} screenshot${res.restored_count === 1 ? '' : 's'}`,
      })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Restore all failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setEmptying(false)
    }
  }

  async function handleEmptyTrash() {
    setEmptying(true)
    try {
      const res = await trashService.emptyTrash()
      setConfirmEmptyOpen(false)
      showToast({
        tone: 'info',
        title: `Trash emptied (${res.deleted_count} purged)`,
      })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Empty trash failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setEmptying(false)
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="30-Day Recovery Vault"
        title="Recently Deleted"
        subtitle={`${items.length} item${items.length === 1 ? '' : 's'} (${totalMb.toFixed(2)} MB) recoverable before permanent purge.`}
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" />
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={reload}
            >
              Refresh
            </Button>
            {items.length > 0 ? (
              <>
                <Button
                  variant="secondary"
                  size="sm"
                  leftIcon={<RotateCcw className="h-3.5 w-3.5" />}
                  onClick={handleRestoreAll}
                  isLoading={emptying}
                >
                  Restore All
                </Button>
                <Button
                  variant="danger"
                  size="sm"
                  leftIcon={<Trash2 className="h-3.5 w-3.5" />}
                  onClick={() => setConfirmEmptyOpen(true)}
                >
                  Empty Trash
                </Button>
              </>
            ) : null}
          </div>
        }
      />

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
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : items.length === 0 ? (
        <EmptyState
          icon={<Trash2 className="h-6 w-6" />}
          title="Recently Deleted is empty"
          description="Trashed screenshots stay recoverable here for 30 days before permanent removal."
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {items.map((item) => (
            <Card key={item.id} padding="sm" className="space-y-3">
              <ProtectedScreenshotThumb
                screenshotId={item.screenshot_id}
                alt={item.original_title || `Trashed #${item.screenshot_id}`}
                className="h-40 w-full rounded-xl border border-midnight-border"
              />
              <div className="space-y-1 px-1">
                <div className="flex items-center justify-between gap-2">
                  <CategoryBadge category={item.original_category || 'Other'} />
                  <Badge tone="amber">{item.days_left}d left</Badge>
                </div>
                <p className="truncate text-sm font-semibold text-white">
                  {item.original_title || `Screenshot #${item.screenshot_id}`}
                </p>
                <p className="text-xs text-slate-dim">{item.file_size_formatted}</p>
              </div>
              <div className="flex gap-2 px-1 pb-1">
                <Button
                  variant="secondary"
                  size="sm"
                  fullWidth
                  leftIcon={<RotateCcw className="h-3.5 w-3.5" />}
                  onClick={() => handleRestore(item.screenshot_id)}
                  isLoading={busyId === item.screenshot_id}
                >
                  Restore
                </Button>
                <Button
                  variant="danger"
                  size="sm"
                  fullWidth
                  leftIcon={<Trash2 className="h-3.5 w-3.5" />}
                  onClick={() => handlePermanentDelete(item.screenshot_id)}
                  isLoading={busyId === item.screenshot_id}
                >
                  Delete
                </Button>
              </div>
            </Card>
          ))}
        </div>
      )}

      <ConfirmDialog
        open={confirmEmptyOpen}
        onClose={() => setConfirmEmptyOpen(false)}
        onConfirm={handleEmptyTrash}
        title="Empty Recently Deleted?"
        description="This permanently deletes all trashed screenshots from SnapTask storage. This cannot be undone."
        confirmLabel="Empty Trash"
        tone="danger"
        isLoading={emptying}
      />
    </div>
  )
}
