import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowRight,
  CheckCircle2,
  Flame,
  FolderOpen,
  Gamepad2,
  HardDrive,
  Image as ImageIcon,
  RefreshCw,
  ShieldAlert,
  Sparkles,
  Trash2,
  Trophy,
  UserCheck,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  DataTable,
  EmptyState,
  SearchInput,
  SectionHeader,
  SkeletonCard,
  SkeletonTable,
  StatCard,
  type DataTableColumn,
} from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { useToast } from '@/hooks/useToast'
import {
  dashboardService,
  gameService,
  normalizeApiError,
  screenshotService,
} from '@/services'
import type {
  ActivityItem,
  CleanupInsights,
  DashboardPayload,
  GameStreak,
  Screenshot,
  ScreenshotStats,
} from '@/types/api'
import { dismissAllSnapTaskScreenshots, listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES, SCREENSHOT_CATEGORIES } from '@/utilities/navigation'

interface DashboardBundle {
  dashboard: DashboardPayload
  insights: CleanupInsights
  stats: ScreenshotStats
  screenshots: Screenshot[]
  streak: GameStreak
}

function formatDateTime(raw: string | null): string {
  if (!raw) return '—'
  const date = new Date(raw)
  if (Number.isNaN(date.getTime())) return raw
  return date.toLocaleString(undefined, {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
}

function formatTodayHeader(): string {
  return new Date()
    .toLocaleDateString(undefined, {
      weekday: 'long',
      day: 'numeric',
      month: 'long',
      year: 'numeric',
    })
    .toUpperCase()
}

async function fetchAllDashboardData(): Promise<DashboardBundle> {
  const [dashboard, insights, stats, screenshots, streak] = await Promise.all([
    dashboardService.getDashboard(),
    dashboardService.getCleanupInsights(),
    screenshotService.getStats(),
    listAllUserScreenshots(),
    gameService.getStreak(),
  ])

  return {
    dashboard,
    insights,
    stats,
    screenshots,
    streak,
  }
}

export function HomeDashboardPage() {
  const { user } = useAuth()
  const { showToast } = useToast()

  const [bundle, setBundle] = useState<DashboardBundle | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [searchQuery, setSearchQuery] = useState('')
  const [searchResults, setSearchResults] = useState<Screenshot[] | null>(null)
  const [searching, setSearching] = useState(false)
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)
  const [categoryDeleteTarget, setCategoryDeleteTarget] = useState<{
    name: string
    count: number
  } | null>(null)
  const [isDeletingCategory, setIsDeletingCategory] = useState(false)
  const [folderPermStatus, setFolderPermStatus] = useState<{
    hasFsAccess: boolean
    priorGranted: boolean
  }>({ hasFsAccess: false, priorGranted: false })

  const reloadDashboard = useCallback(async () => {
    setLoadError(null)
    try {
      const nextBundle = await fetchAllDashboardData()
      setBundle(nextBundle)
    } catch (error) {
      const apiErr = normalizeApiError(error)
      setLoadError(apiErr.message)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    let cancelled = false
    fetchAllDashboardData()
      .then((nextBundle) => {
        if (!cancelled) {
          setBundle(nextBundle)
          setLoadError(null)
        }
      })
      .catch((error) => {
        if (!cancelled) {
          setLoadError(normalizeApiError(error).message)
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })

    return () => {
      cancelled = true
    }
  }, [])

  async function handleRefresh() {
    setLoading(true)
    await reloadDashboard()
  }

  async function handleSearchSubmit() {
    const trimmed = searchQuery.trim()
    if (!trimmed) {
      setSearchResults(null)
      return
    }
    setSearching(true)
    try {
      const res = await screenshotService.search(trimmed)
      setSearchResults(res.screenshots)
    } catch (error) {
      const apiErr = normalizeApiError(error)
      showToast({
        tone: 'error',
        title: 'Search failed',
        description: apiErr.message,
      })
    } finally {
      setSearching(false)
    }
  }

  function handleSearchInputChange(next: string) {
    setSearchQuery(next)
    if (!next.trim()) {
      setSearchResults(null)
    }
  }

  useEffect(() => {
    const firstCat = bundle?.screenshots[0]?.category || 'Other'
    if (!bundle || bundle.screenshots.length === 0) return
    let active = true
    screenshotService
      .checkCategoryDeletePermission(firstCat)
      .then((res) => {
        if (active) setFolderPermStatus({ hasFsAccess: res.hasFsAccess, priorGranted: res.priorGranted })
      })
      .catch(() => {
        if (active) setFolderPermStatus({ hasFsAccess: false, priorGranted: false })
      })
    return () => {
      active = false
    }
  }, [bundle])

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setConfirmDismissOpen(false)
      setSearchResults(null)
      setSearchQuery('')
      setBundle((prev) =>
        prev
          ? {
              ...prev,
              screenshots: [],
              stats: {
                total_screenshots: 0,
                categories: {},
                kept_count: 0,
                total_bytes: 0,
                total_mb: 0,
              },
              insights: {
                ...prev.insights,
                eligible_count: 0,
                dated_count: 0,
                non_dated_count: 0,
                reclaimable_mb: 0,
                recommended_action: 'keep',
              },
              dashboard: {
                ...prev.dashboard,
                summary: {
                  ...prev.dashboard.summary,
                  total_screenshots: 0,
                  total_storage_mb: 0,
                  recent_screenshots: [],
                },
                recent_activity: [],
              },
            }
          : prev
      )
      showToast({
        tone: 'info',
        title: 'SnapTask library cleared',
        description:
          'All scanned photos were removed from SnapTask folders while original files stay untouched.',
      })
      await reloadDashboard()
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

  async function executeDeleteCategory(categoryName: string) {
    setIsDeletingCategory(true)
    try {
      const res = await screenshotService.permanentDeleteCategoryWithOsPermission(categoryName)
      setCategoryDeleteTarget(null)
      const catLower = categoryName.toLowerCase()
      setSearchResults((prev) =>
        prev ? prev.filter((s) => (s.category || 'Other').toLowerCase() !== catLower) : null
      )
      setBundle((prev) => {
        if (!prev) return prev
        const remaining = prev.screenshots.filter(
          (s) => (s.category || 'Other').toLowerCase() !== catLower
        )
        const totalBytes = remaining.reduce((sum, s) => sum + (s.file_size || 0), 0)
        return {
          ...prev,
          screenshots: remaining,
          stats: {
            ...prev.stats,
            total_screenshots: remaining.length,
            kept_count: remaining.filter((s) => s.is_kept).length,
            total_bytes: totalBytes,
            total_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
          },
          dashboard: {
            ...prev.dashboard,
            summary: {
              ...prev.dashboard.summary,
              total_screenshots: remaining.length,
              total_storage_mb: Number((totalBytes / (1024 * 1024)).toFixed(2)),
              recent_screenshots: remaining.slice(0, 8),
            },
          },
        }
      })
      showToast({
        tone: 'info',
        title:
          res.deletedFromDiskCount > 0
            ? `Deleted ${res.deletedCount} photo${res.deletedCount === 1 ? '' : 's'} from ${categoryName}`
            : `Cleared ${res.deletedCount} photo${res.deletedCount === 1 ? '' : 's'} in ${categoryName}`,
        description:
          res.deletedFromDiskCount > 0
            ? 'All files in this category were permanently deleted from your device.'
            : 'Removed from SnapTask local library.',
      })
      await reloadDashboard()
    } catch (error) {
      setCategoryDeleteTarget(null)
      const msg = error instanceof Error ? error.message : ''
      showToast({
        tone: msg === 'OS_PERMISSION_DENIED' ? 'warning' : 'error',
        title: msg === 'OS_PERMISSION_DENIED' ? 'Permission cancelled' : 'Category delete failed',
        description:
          msg === 'OS_PERMISSION_DENIED'
            ? `OS permission was denied. Photos in ${categoryName} remain untouched.`
            : normalizeApiError(error).message,
      })
    } finally {
      setIsDeletingCategory(false)
    }
  }

  function handleDeleteCategoryClick(categoryName: string, count: number) {
    if (isDeletingCategory || count <= 0) return
    if (folderPermStatus.hasFsAccess && !folderPermStatus.priorGranted) {
      void executeDeleteCategory(categoryName)
      return
    }
    setCategoryDeleteTarget({ name: categoryName, count })
  }

  const categoryFolders = useMemo(() => {
    if (!bundle) return []
    const groups = new Map<string, Screenshot[]>()
    for (const shot of bundle.screenshots) {
      const cat = shot.category || 'Other'
      const list = groups.get(cat) ?? []
      list.push(shot)
      groups.set(cat, list)
    }
    return Array.from(groups.entries())
      .map(([name, items]) => ({
        name,
        count: items.length,
        totalMb: items.reduce((acc, s) => acc + s.file_size, 0) / 1024 / 1024,
        previews: items.slice(0, 3),
      }))
      .sort((a, b) => b.count - a.count)
  }, [bundle])

  const categoryChartEntries = useMemo(() => {
    if (!bundle) return []
    if (categoryFolders.length > 0) {
      return categoryFolders.map((f) => ({ name: f.name, count: f.count })).slice(0, 10)
    }
    return Object.entries(bundle.stats.categories || {})
      .filter(([, count]) => Number(count) > 0)
      .map(([name, count]) => ({ name, count: Number(count) }))
      .sort((a, b) => b.count - a.count)
      .slice(0, 10)
  }, [bundle, categoryFolders])

  const maxCategoryCount = useMemo(
    () => Math.max(1, ...categoryChartEntries.map((item) => item.count)),
    [categoryChartEntries]
  )

  const activityColumns: DataTableColumn<ActivityItem>[] = [
    {
      key: 'type',
      header: 'Type',
      sortValue: (row) => row.type,
      render: (row) => (
        <Badge tone={row.type === 'cleanup' ? 'success' : 'gold'}>
          {row.type === 'cleanup' ? 'Cleanup' : 'Upload'}
        </Badge>
      ),
    },
    {
      key: 'title',
      header: 'Item / Action',
      sortValue: (row) => row.title ?? '',
      render: (row) => (
        <span className="font-medium text-white">{row.title || 'Untitled photo'}</span>
      ),
    },
    {
      key: 'description',
      header: 'Details',
      render: (row) => <span className="text-slate-muted">{row.description}</span>,
    },
    {
      key: 'timestamp',
      header: 'When',
      align: 'right',
      sortValue: (row) => row.timestamp ?? '',
      render: (row) => <span className="text-xs text-slate-dim">{formatDateTime(row.timestamp)}</span>,
    },
  ]

  const summary = bundle?.dashboard.summary
  const insights = bundle?.insights
  const streak = bundle?.streak
  const totalCount = summary?.total_screenshots ?? 0
  const displayedScreenshots = searchResults ?? summary?.recent_screenshots ?? []

  return (
    <div className="space-y-6">
      {/* Header & Primary Role Context */}
      <div className="flex flex-col gap-4 rounded-[22px] border border-midnight-border bg-midnight-card p-5 sm:flex-row sm:items-center sm:justify-between sm:p-6">
        <div className="space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
              {formatTodayHeader()}
            </span>
            <Badge
              tone={user?.status === 'active' ? 'success' : 'amber'}
              icon={<UserCheck className="h-3 w-3" />}
            >
              {user?.status ? `Account: ${user.status}` : 'Authenticated Member'}
            </Badge>
          </div>
          <h1 className="text-2xl font-semibold tracking-tight text-white sm:text-3xl">
            {totalCount > 0
              ? `${totalCount} photo${totalCount === 1 ? '' : 's'} organized, ${user?.name?.split(' ')[0] || 'friend'}.`
              : `A little lighter today, ${user?.name?.split(' ')[0] || 'friend'}.`}
          </h1>
          <p className="text-sm text-slate-muted">
            Signed in as <span className="text-white">{user?.email}</span>. Live metrics, category
            folders, reminders, and cleanup insights synced with SnapTask.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <PocketDollMascot size="md" mood={totalCount > 0 ? 'happy' : 'idle'} />
          <Button
            variant="secondary"
            size="sm"
            leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
            onClick={handleRefresh}
            isLoading={loading}
          >
            Refresh
          </Button>
          {totalCount > 0 ? (
            <Button
              variant="danger"
              size="sm"
              leftIcon={<Trash2 className="h-3.5 w-3.5" />}
              onClick={() => setConfirmDismissOpen(true)}
            >
              Dismiss
            </Button>
          ) : null}
          <Link to={ROUTES.SCAN}>
            <Button variant="primary" size="md" leftIcon={<FolderOpen className="h-4 w-4" />}>
              Select Folder
            </Button>
          </Link>
        </div>
      </div>

      {/* Error State */}
      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45 bg-midnight-card">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-danger" />
              <div>
                <h2 className="text-sm font-semibold text-white">Failed to load dashboard data</h2>
                <p className="mt-1 text-xs text-slate-muted">{loadError}</p>
              </div>
            </div>
            <Button variant="primary" size="sm" onClick={handleRefresh}>
              Try Again
            </Button>
          </div>
        </Card>
      ) : null}

      {/* Loading Skeleton State */}
      {loading && !bundle ? (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <SkeletonCard />
            <SkeletonCard />
            <SkeletonCard />
            <SkeletonCard />
          </div>
          <SkeletonTable rows={4} />
        </div>
      ) : null}

      {bundle && summary && insights && streak ? (
        <>
          {/* KPI Stat Cards */}
          <div className="grid gap-4 sm:grid-cols-3">
            <StatCard
              label="Total Photos"
              value={summary.total_screenshots}
              hint={`${summary.total_storage_mb.toFixed(2)} MB stored · ${bundle.stats.kept_count} kept`}
              icon={<ImageIcon className="h-5 w-5" />}
              accent="gold"
            />
            <StatCard
              label="AI Categories"
              value={`${categoryFolders.length} / ${SCREENSHOT_CATEGORIES.length}`}
              hint={
                categoryFolders[0]
                  ? `Top: ${categoryFolders[0].name} (${categoryFolders[0].count})`
                  : '10 trained classification folders'
              }
              icon={<FolderOpen className="h-5 w-5" />}
              accent="slate"
            />
            <StatCard
              label="Reclaimable Space"
              value={`${insights.reclaimable_mb.toFixed(2)} MB`}
              hint={`${insights.eligible_count} eligible for safe cleanup`}
              icon={<HardDrive className="h-5 w-5" />}
              accent={insights.eligible_count > 0 ? 'amber' : 'success'}
            />
          </div>

          {/* Daily Cleanup Challenge & Streak Banner (matches Android CombinedGameChallengeCard) */}
          <Card
            elevated
            padding="lg"
            className="border-gold-primary/30 bg-gradient-to-r from-midnight-elevated to-midnight-card"
          >
            <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
              <div className="flex items-start gap-4">
                <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-gold-primary/35 bg-gold-primary/15 text-gold-primary">
                  <Gamepad2 className="h-6 w-6" />
                </div>
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-base font-semibold text-white">
                      Daily Cleanup Challenge
                    </h2>
                    <Badge tone="gold" icon={<Flame className="h-3 w-3" />}>
                      {streak.current_streak} day streak
                    </Badge>
                    <Badge tone="slate" icon={<Trophy className="h-3 w-3" />}>
                      Best: {streak.longest_streak}d
                    </Badge>
                  </div>
                  <p className="text-xs text-slate-muted">
                    {streak.last_completed_date
                      ? `Last completed: ${streak.last_completed_date}. Keep your streak going with a quick puzzle & cleanup sprint.`
                      : 'Solve a quick puzzle and review 5 photos (Keep vs Trash) to start your daily streak.'}
                  </p>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2.5">
                <Link to={ROUTES.GAME_STREAK}>
                  <Button variant="secondary" size="sm">
                    Streak Calendar
                  </Button>
                </Link>
                <Link to={ROUTES.GAME}>
                  <Button
                    variant="primary"
                    size="sm"
                    rightIcon={<ArrowRight className="h-4 w-4" />}
                  >
                    Play Daily Challenge
                  </Button>
                </Link>
              </div>
            </div>
          </Card>

          {/* AI Photo Assistant Launch Card (100% Client-Side Multimodal Search) */}
          <Card
            elevated
            padding="lg"
            className="border-white/10 bg-gradient-to-r from-midnight-card to-midnight-elevated"
          >
            <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
              <div className="flex items-start gap-4">
                <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl border border-gold-primary/35 bg-gold-primary/15 text-gold-primary">
                  <Sparkles className="h-6 w-6" />
                </div>
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <h2 className="text-base font-semibold text-white">
                      AI Search
                    </h2>
                    <Badge tone="gold" icon={<Sparkles className="h-3 w-3" />}>
                      On-Device EmbeddingGemma 2
                    </Badge>
                  </div>
                  <p className="text-xs text-slate-muted">
                    Ask natural-language questions like &ldquo;Find my train ticket to Bangalore&rdquo; or &ldquo;Pick my electricity bill&rdquo; to find real matching photos in your selected folder — 100% locally in your browser.
                  </p>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2.5">
                <Link to={ROUTES.AI_ASSISTANT}>
                  <Button
                    variant="secondary"
                    size="sm"
                    rightIcon={<ArrowRight className="h-4 w-4" />}
                  >
                    Open AI Search
                  </Button>
                </Link>
              </div>
            </div>
          </Card>

          {/* Charts & Cleanup Insights Row */}
          <div className="grid gap-6 lg:grid-cols-12">
            {/* Category Distribution Chart */}
            <Card padding="lg" className="lg:col-span-7 space-y-4">
              <SectionHeader
                eyebrow="Distribution"
                title="Category Breakdown"
                subtitle="Live counts across classified photo folders"
                action={
                  <Link
                    to={ROUTES.DATED_LIBRARY}
                    className="text-xs font-medium text-gold-primary hover:underline"
                  >
                    Open Folders →
                  </Link>
                }
              />

              {categoryChartEntries.length === 0 ? (
                <EmptyState
                  icon={<FolderOpen className="h-6 w-6" />}
                  title="No category metrics yet"
                  description="Once you scan photos, SnapTask plots live category distribution bars here."
                />
              ) : (
                <div className="space-y-3">
                  {categoryChartEntries.map((item) => {
                    const widthPct = Math.max(8, Math.round((item.count / maxCategoryCount) * 100))
                    return (
                      <div key={item.name} className="space-y-1.5">
                        <div className="flex items-center justify-between text-xs">
                          <span className="font-medium capitalize text-white">
                            {item.name.replaceAll('_', ' ')}
                          </span>
                          <span className="text-slate-muted">
                            {item.count} photo{item.count === 1 ? '' : 's'}
                          </span>
                        </div>
                        <div className="h-2.5 overflow-hidden rounded-full bg-midnight-elevated">
                          <div
                            className="h-full rounded-full bg-gold-primary transition-all duration-300"
                            style={{ width: `${widthPct}%` }}
                          />
                        </div>
                      </div>
                    )
                  })}
                </div>
              )}
            </Card>

            {/* Cleanup Readiness & Quick Navigation */}
            <Card padding="lg" className="lg:col-span-5 flex flex-col justify-between space-y-5">
              <div className="space-y-4">
                <SectionHeader
                  eyebrow="Storage Health"
                  title="Cleanup Readiness"
                  subtitle="Evaluated across your classified categories & protected items"
                />

                <div className="grid grid-cols-2 gap-3">
                  <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-3.5">
                    <p className="text-xs text-slate-muted">Eligible For Review</p>
                    <p className="mt-1 text-xl font-semibold text-white">
                      {insights.eligible_count}
                    </p>
                  </div>
                  <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-3.5">
                    <p className="text-xs text-slate-muted">Kept Protected</p>
                    <p className="mt-1 text-xl font-semibold text-white">
                      {bundle.stats.kept_count}
                    </p>
                  </div>
                </div>

                <div className="flex items-center justify-between rounded-2xl border border-midnight-border bg-midnight-secondary px-4 py-3 text-xs">
                  <span className="flex items-center gap-2 text-slate-muted">
                    {insights.recommended_action === 'review' ? (
                      <ShieldAlert className="h-4 w-4 text-amber-accent" />
                    ) : (
                      <CheckCircle2 className="h-4 w-4 text-success" />
                    )}
                    <span>
                      {insights.recommended_action === 'review'
                        ? `${insights.eligible_count} items ready for review (${insights.reclaimable_mb.toFixed(2)} MB)`
                        : 'Storage looks clean — no urgent cleanup needed'}
                    </span>
                  </span>
                </div>
              </div>

              <div className="pt-2">
                <Link to={ROUTES.CLEANUP_REVIEW}>
                  <Button variant="primary" size="sm" fullWidth>
                    Review Cleanup
                  </Button>
                </Link>
              </div>
            </Card>
          </div>

          {/* Category Folders Grid (matching Android HomeDashboardScreen) */}
          {categoryFolders.length > 0 ? (
            <Card padding="lg" className="space-y-4">
              <SectionHeader
                eyebrow="AI Classification Folders"
                title={`Categories (${categoryFolders.length})`}
                subtitle="Organized automatically by the trained 10-category ML classifier"
                action={
                  <Link
                    to={ROUTES.DATED_LIBRARY}
                    className="text-xs font-medium text-gold-primary hover:underline"
                  >
                    Manage All Folders →
                  </Link>
                }
              />

              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {categoryFolders.map((folder) => (
                  <div
                    key={folder.name}
                    className="group rounded-[20px] border border-midnight-border bg-midnight-secondary p-4 transition-colors hover:border-gold-primary/50"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <Link
                        to={`${ROUTES.DATED_LIBRARY}?category=${encodeURIComponent(folder.name)}`}
                        className="flex min-w-0 flex-1 items-center gap-2"
                      >
                        <CategoryBadge category={folder.name} />
                        <span className="truncate text-xs font-medium text-slate-muted">
                          {folder.count} · {folder.totalMb.toFixed(2)} MB
                        </span>
                      </Link>
                      <button
                        type="button"
                        onClick={() => handleDeleteCategoryClick(folder.name, folder.count)}
                        disabled={isDeletingCategory}
                        aria-label={`Delete all in ${folder.name}`}
                        title={`Delete all photos in ${folder.name}`}
                        className="inline-flex h-8 w-8 shrink-0 items-center justify-center rounded-xl border border-danger/35 bg-danger/10 text-danger transition-colors hover:bg-danger/20 cursor-pointer"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>
                    </div>
                    <Link
                      to={`${ROUTES.DATED_LIBRARY}?category=${encodeURIComponent(folder.name)}`}
                      className="mt-3 grid grid-cols-3 gap-2"
                    >
                      {folder.previews.map((shot) => (
                        <ProtectedScreenshotThumb
                          key={shot.id}
                          screenshotId={shot.id}
                          alt={shot.extracted_title || shot.file_name}
                          className="h-16 w-full rounded-lg border border-midnight-border"
                        />
                      ))}
                    </Link>
                  </div>
                ))}
              </div>
            </Card>
          ) : null}

          {/* Search & Recent Screenshots Grid */}
          <Card padding="lg" className="space-y-4">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
                  Library Snapshot
                </p>
                <h2 className="text-lg font-semibold text-white">
                  {searchResults !== null
                    ? `Search Results (${searchResults.length})`
                    : 'Recent Photos'}
                </h2>
              </div>

              <div className="flex w-full items-center gap-2 sm:max-w-sm">
                <SearchInput
                  value={searchQuery}
                  onChange={handleSearchInputChange}
                  onSubmit={handleSearchSubmit}
                  placeholder="Search OCR text, title, or category..."
                  shortcutHint="Enter"
                />
                {searchResults !== null ? (
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => {
                      setSearchQuery('')
                      setSearchResults(null)
                    }}
                  >
                    Clear
                  </Button>
                ) : null}
              </div>
            </div>

            {searching ? (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                <SkeletonCard />
                <SkeletonCard />
                <SkeletonCard />
              </div>
            ) : displayedScreenshots.length === 0 ? (
              <EmptyState
                icon={<Sparkles className="h-6 w-6" />}
                title={
                  searchResults !== null
                    ? 'No matching photos found'
                    : 'No photos yet'
                }
                description={
                  searchResults !== null
                    ? 'Try a different keyword or clear the search filter.'
                    : 'Choose a folder via the folder picker to preview images and classify them 100% offline on-device.'
                }
                action={
                  searchResults !== null ? (
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => {
                        setSearchQuery('')
                        setSearchResults(null)
                      }}
                    >
                      Clear Search
                    </Button>
                  ) : (
                    <Link to={ROUTES.SCAN}>
                      <Button
                        variant="primary"
                        size="md"
                        leftIcon={<FolderOpen className="h-4 w-4" />}
                      >
                        Select Folder
                      </Button>
                    </Link>
                  )
                }
              />
            ) : (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {displayedScreenshots.map((shot) => (
                  <Link
                    key={shot.id}
                    to={`/screenshots/${shot.id}`}
                    className="group rounded-[20px] border border-midnight-border bg-midnight-secondary p-3 transition-colors hover:border-gold-primary/50"
                  >
                    <ProtectedScreenshotThumb
                      screenshotId={shot.id}
                      alt={shot.extracted_title || shot.file_name}
                      className="h-36 w-full rounded-xl border border-midnight-border"
                    />
                    <div className="mt-3 space-y-1.5">
                      <div className="flex items-center justify-between gap-2">
                        <CategoryBadge category={shot.category || 'Other'} />
                        <span className="text-[11px] text-slate-dim">
                          {shot.file_size_formatted}
                        </span>
                      </div>
                      <p className="truncate text-sm font-semibold text-white group-hover:text-gold-primary">
                        {shot.extracted_title || shot.file_name}
                      </p>
                      <p className="line-clamp-1 text-xs text-slate-muted">
                        {shot.summary || shot.ocr_text || 'Tap to inspect details'}
                      </p>
                    </div>
                  </Link>
                ))}
              </div>
            )}
          </Card>

          {/* Recent Activity Table */}
          <div className="space-y-3">
            <SectionHeader
              eyebrow="Audit Stream"
              title="Recent Activity"
              subtitle="Latest scans and completed cleanup jobs"
            />
            <DataTable
              data={bundle.dashboard.recent_activity}
              columns={activityColumns}
              getRowKey={(row) => `${row.type}-${row.timestamp ?? ''}-${row.title ?? ''}-${row.description}`}
              emptyTitle="No recent activity"
              emptyDescription="Scans and cleanup runs will appear here automatically."
            />
          </div>
        </>
      ) : null}

      <ConfirmDialog
        open={confirmDismissOpen}
        onClose={() => setConfirmDismissOpen(false)}
        onConfirm={handleConfirmDismiss}
        title="Dismiss scanned photos?"
        description="This removes all scanned photos from SnapTask folders, categories, and browser cache. Original photos on your device remain untouched."
        confirmLabel="Dismiss all"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={isDismissing}
      />

      <ConfirmDialog
        open={categoryDeleteTarget !== null}
        onClose={() => setCategoryDeleteTarget(null)}
        onConfirm={() =>
          categoryDeleteTarget ? void executeDeleteCategory(categoryDeleteTarget.name) : undefined
        }
        title={`Delete all ${categoryDeleteTarget?.count ?? 0} photo${(categoryDeleteTarget?.count ?? 0) === 1 ? '' : 's'} in ${categoryDeleteTarget?.name ?? ''}?`}
        description={
          folderPermStatus.hasFsAccess
            ? 'This permanently deletes every photo in this category directly from your selected folder and SnapTask. This cannot be undone.'
            : 'This permanently deletes every photo in this category from SnapTask. Use Select Folder in Chrome or Edge to delete real files directly from disk.'
        }
        confirmLabel="Delete Permanently"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={isDeletingCategory}
      />
    </div>
  )
}
