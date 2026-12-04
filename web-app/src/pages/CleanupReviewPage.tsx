import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  CheckCircle2,
  HardDrive,
  History,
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
  Checkbox,
  ConfirmDialog,
  DataTable,
  EmptyState,
  SectionHeader,
  SkeletonCard,
  StatCard,
  type DataTableColumn,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { cleanupService, normalizeApiError } from '@/services'
import type {
  CleanupConfirmResponse,
  CleanupJob,
  CleanupRecommendationsResponse,
  CleanupStats,
  EligibleCleanupItem,
} from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function CleanupReviewPage() {
  const { showToast } = useToast()

  const [recommendations, setRecommendations] = useState<CleanupRecommendationsResponse | null>(null)
  const [history, setHistory] = useState<CleanupJob[]>([])
  const [stats, setStats] = useState<CleanupStats | null>(null)
  const [selectedIds, setSelectedIds] = useState<number[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [cleaning, setCleaning] = useState(false)
  const [lastSummary, setLastSummary] = useState<CleanupConfirmResponse | null>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([
      cleanupService.getRecommendations(),
      cleanupService.getHistory(10),
      cleanupService.getStats(),
    ])
      .then(([recs, jobs, st]) => {
        if (!active) return
        setRecommendations(recs)
        setHistory(jobs ?? [])
        setStats(st)
        setSelectedIds((recs.items ?? []).map((item) => item.id))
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

  function toggleSelection(id: number, checked: boolean) {
    setSelectedIds((prev) => (checked ? [...new Set([...prev, id])] : prev.filter((x) => x !== id)))
  }

  function toggleAll(checked: boolean) {
    if (!recommendations) return
    setSelectedIds(checked ? recommendations.items.map((item) => item.id) : [])
  }

  async function handleConfirmCleanup() {
    if (selectedIds.length === 0) return
    setCleaning(true)
    try {
      const result = await cleanupService.confirm(selectedIds, 'manual')
      setLastSummary(result)
      setConfirmOpen(false)
      showToast({
        tone: 'success',
        title: `Moved ${result.deleted_count} screenshots to Trash`,
        description: `Reclaimed ${result.space_reclaimed_mb.toFixed(2)} MB safely.`,
      })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Cleanup failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setCleaning(false)
    }
  }

  const items = recommendations?.items ?? []
  const selectedBytes = items
    .filter((i) => selectedIds.includes(i.id))
    .reduce((acc, i) => acc + i.file_size, 0)
  const selectedMb = (selectedBytes / 1024 / 1024).toFixed(2)

  const historyColumns: DataTableColumn<CleanupJob>[] = [
    {
      key: 'id',
      header: 'Job',
      render: (row) => <span className="font-medium text-white">#{row.id}</span>,
    },
    {
      key: 'mode',
      header: 'Mode',
      render: (row) => <Badge tone="slate">{row.mode}</Badge>,
    },
    {
      key: 'total_screenshots',
      header: 'Cleaned',
      sortValue: (row) => row.total_screenshots,
      render: (row) => <span>{row.total_screenshots} items</span>,
    },
    {
      key: 'space_reclaimed_mb',
      header: 'Reclaimed',
      align: 'right',
      sortValue: (row) => row.space_reclaimed_mb,
      render: (row) => <span className="text-success">{row.space_reclaimed_mb.toFixed(2)} MB</span>,
    },
  ]

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Safe Maintenance"
        title="Cleanup Review"
        subtitle="Review expired tickets, bills, and 7-day references. Items move to 30-day Recently Deleted."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={items.length > 0 ? 'curious' : 'happy'} />
            <Link to={ROUTES.RECENTLY_DELETED}>
              <Button variant="secondary" size="sm">
                Recently Deleted
              </Button>
            </Link>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={reload}
            >
              Refresh
            </Button>
          </div>
        }
      />

      {lastSummary ? (
        <Card elevated padding="md" className="border-success/45">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-3">
              <CheckCircle2 className="h-5 w-5 text-success" />
              <div className="text-sm">
                <p className="font-semibold text-white">
                  Cleanup complete: {lastSummary.deleted_count} screenshots moved to Recently Deleted
                </p>
                <p className="text-xs text-slate-muted">
                  Freed {lastSummary.space_reclaimed_mb.toFixed(2)} MB · Recoverable for 30 days.
                </p>
              </div>
            </div>
            <Link to={ROUTES.RECENTLY_DELETED}>
              <Button variant="secondary" size="sm">
                Open Trash
              </Button>
            </Link>
          </div>
        </Card>
      ) : null}

      {stats ? (
        <div className="grid gap-4 sm:grid-cols-3">
          <StatCard
            label="Eligible Now"
            value={recommendations?.total_eligible ?? 0}
            hint={`${(recommendations?.total_mb ?? 0).toFixed(2)} MB reclaimable`}
            icon={<Sparkles className="h-5 w-5" />}
            accent="amber"
          />
          <StatCard
            label="Lifetime Cleaned"
            value={stats.total_screenshots_cleaned}
            hint={`Across ${stats.total_cleanup_runs} cleanup runs`}
            icon={<Trash2 className="h-5 w-5" />}
            accent="gold"
          />
          <StatCard
            label="Total Reclaimed"
            value={`${stats.total_reclaimed_mb.toFixed(2)} MB`}
            hint="Safely cleared storage"
            icon={<HardDrive className="h-5 w-5" />}
            accent="success"
          />
        </div>
      ) : null}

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
          icon={<ShieldCheck className="h-6 w-6" />}
          title="Everything looks clean"
          description="No screenshots currently meet expiration or 7-day cleanup rules."
        />
      ) : (
        <div className="space-y-4">
          <Card padding="md" className="flex flex-wrap items-center justify-between gap-3">
            <Checkbox
              checked={selectedIds.length === items.length && items.length > 0}
              onChange={(checked) => toggleAll(checked)}
              label={`Select all (${selectedIds.length}/${items.length} · ${selectedMb} MB)`}
            />
            <Button
              variant="danger"
              size="md"
              leftIcon={<Trash2 className="h-4 w-4" />}
              disabled={selectedIds.length === 0}
              onClick={() => setConfirmOpen(true)}
            >
              Clean Up Selected ({selectedIds.length})
            </Button>
          </Card>

          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {items.map((item: EligibleCleanupItem) => {
              const checked = selectedIds.includes(item.id)
              return (
                <Card key={item.id} padding="sm" className="space-y-3">
                  <div className="flex items-center justify-between px-1 pt-1">
                    <Checkbox
                      checked={checked}
                      onChange={(val) => toggleSelection(item.id, val)}
                      label={item.file_size_formatted}
                    />
                    <Badge
                      tone={
                        item.risk_level === 'low'
                          ? 'success'
                          : item.risk_level === 'high'
                            ? 'danger'
                            : 'amber'
                      }
                    >
                      {item.risk_level} risk
                    </Badge>
                  </div>

                  <ProtectedScreenshotThumb
                    screenshotId={item.id}
                    alt={item.extracted_title || `Screenshot ${item.id}`}
                    className="h-40 w-full rounded-xl border border-midnight-border"
                  />

                  <div className="space-y-1 px-1 pb-1">
                    <div className="flex items-center justify-between gap-2">
                      <CategoryBadge category={item.category} />
                      {item.event_date ? <Badge tone="slate">{item.event_date}</Badge> : null}
                    </div>
                    <p className="truncate text-sm font-semibold text-white">
                      {item.extracted_title || `Screenshot #${item.id}`}
                    </p>
                    <p className="text-xs text-slate-muted">{item.reason}</p>
                  </div>
                </Card>
              )
            })}
          </div>
        </div>
      )}

      <div className="space-y-3">
        <SectionHeader
          eyebrow="Audit"
          title="Cleanup History"
          action={<History className="h-4 w-4 text-slate-dim" />}
        />
        <DataTable
          data={history}
          columns={historyColumns}
          getRowKey={(row) => row.id}
          emptyTitle="No cleanup history yet"
          emptyDescription="Completed cleanup jobs appear here."
        />
      </div>

      <ConfirmDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={handleConfirmCleanup}
        title={`Move ${selectedIds.length} screenshots to Recently Deleted?`}
        description={`This will reclaim ${selectedMb} MB from active folders. Items remain recoverable for 30 days inside Recently Deleted.`}
        confirmLabel="Move to Trash"
        tone="danger"
        isLoading={cleaning}
      />
    </div>
  )
}
