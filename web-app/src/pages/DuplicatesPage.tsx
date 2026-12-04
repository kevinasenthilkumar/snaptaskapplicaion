import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, CheckCircle2, Copy, RefreshCw, ScanLine, Trash2 } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  EmptyState,
  SectionHeader,
  SkeletonCard,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, screenshotService } from '@/services'
import type { DuplicateGroup, DuplicateGroupsResponse } from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function DuplicatesPage() {
  const { showToast } = useToast()

  const [data, setData] = useState<DuplicateGroupsResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    screenshotService
      .getDuplicates()
      .then((res) => {
        if (active) {
          setData(res)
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
  }, [reloadNonce])

  function reload() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleKeep(id: number) {
    setBusyId(id)
    try {
      await screenshotService.update(id, { is_kept: true })
      showToast({ tone: 'success', title: 'Marked as Kept' })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Keep update failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  async function handleTrash(id: number) {
    setBusyId(id)
    try {
      await screenshotService.moveToTrash(id)
      showToast({ tone: 'info', title: 'Duplicate moved to Trash' })
      reload()
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Trash action failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setBusyId(null)
    }
  }

  function renderGroups(title: string, badgeLabel: string, groups: DuplicateGroup[]) {
    if (groups.length === 0) return null
    return (
      <div className="space-y-4">
        <div className="flex items-center gap-2">
          <h2 className="text-base font-semibold text-white">{title}</h2>
          <Badge tone="gold">{groups.length} group{groups.length === 1 ? '' : 's'}</Badge>
        </div>

        <div className="space-y-4">
          {groups.map((group, idx) => (
            <Card key={group.file_hash || group.canonical_id || idx} padding="md" className="space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <Badge tone="amber">{badgeLabel}</Badge>
                  <span className="text-xs text-slate-muted">
                    {group.screenshots?.length ?? group.ids?.length ?? 0} similar screenshots
                  </span>
                </div>
                {group.file_hash ? (
                  <span className="font-mono text-[11px] text-slate-dim">
                    SHA-256: {group.file_hash.slice(0, 12)}…
                  </span>
                ) : null}
              </div>

              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {(group.screenshots || []).map((shot, sIdx) => (
                  <div
                    key={shot.id}
                    className="rounded-2xl border border-midnight-border bg-midnight-secondary p-3 space-y-3"
                  >
                    <ProtectedScreenshotThumb
                      screenshotId={shot.id}
                      alt={shot.extracted_title || shot.file_name}
                      className="h-36 w-full rounded-xl border border-midnight-border"
                    />
                    <div className="space-y-1">
                      <div className="flex items-center justify-between gap-2">
                        <CategoryBadge category={shot.category || 'Other'} />
                        {sIdx === 0 ? <Badge tone="success">Primary</Badge> : null}
                      </div>
                      <p className="truncate text-xs font-semibold text-white">
                        {shot.extracted_title || shot.file_name}
                      </p>
                      <p className="text-[11px] text-slate-dim">{shot.file_size_formatted}</p>
                    </div>
                    <div className="flex gap-2">
                      <Button
                        variant="secondary"
                        size="sm"
                        fullWidth
                        leftIcon={<CheckCircle2 className="h-3.5 w-3.5" />}
                        onClick={() => handleKeep(shot.id)}
                        isLoading={busyId === shot.id}
                      >
                        Keep
                      </Button>
                      <Button
                        variant="danger"
                        size="sm"
                        fullWidth
                        leftIcon={<Trash2 className="h-3.5 w-3.5" />}
                        onClick={() => handleTrash(shot.id)}
                        isLoading={busyId === shot.id}
                      >
                        Trash
                      </Button>
                    </div>
                  </div>
                ))}
              </div>
            </Card>
          ))}
        </div>
      </div>
    )
  }

  const exactCount = data?.exact_duplicate_groups?.length ?? 0
  const nearCount = data?.near_duplicate_groups?.length ?? 0

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Deduplication"
        title="Duplicate Inspector"
        subtitle="Review exact SHA-256 and perceptual near-duplicate screenshot clusters."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" />
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={reload}
            >
              Rescan Duplicates
            </Button>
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
      ) : exactCount === 0 && nearCount === 0 ? (
        <EmptyState
          icon={<Copy className="h-6 w-6" />}
          title="No duplicate clusters detected"
          description="Your SnapTask library has no exact or perceptual near-duplicate screenshots right now."
          action={
            <Link to={ROUTES.SCAN}>
              <Button variant="primary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
                Scan My Screenshots
              </Button>
            </Link>
          }
        />
      ) : (
        <div className="space-y-8">
          {renderGroups('Exact Duplicates', 'Exact SHA-256 Match', data?.exact_duplicate_groups ?? [])}
          {renderGroups('Near Duplicates', 'Visual Match', data?.near_duplicate_groups ?? [])}
        </div>
      )}
    </div>
  )
}
