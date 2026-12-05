import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowRight,
  Bell,
  CalendarClock,
  CheckCircle2,
  Flame,
  FolderOpen,
  Gamepad2,
  HardDrive,
  Image as ImageIcon,
  RefreshCw,
  ScanLine,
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
  notificationService,
  reminderService,
  screenshotService,
} from '@/services'
import type {
  ActivityItem,
  CleanupInsights,
  DashboardPayload,
  GameStreak,
  Reminder,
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
  upcomingReminders: Reminder[]
  unreadNotifications: number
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
  const [dashboard, insights, stats, screenshots, streak, remindersRes, unreadNotifications] =
    await Promise.all([
      dashboardService.getDashboard(),
      dashboardService.getCleanupInsights(),
      screenshotService.getStats(),
      listAllUserScreenshots(),
      gameService.getStreak(),
      reminderService.list('upcoming', 5),
      notificationService.getUnreadCount(),
    ])

  return {
    dashboard,
    insights,
    stats,
    screenshots,
    streak,
    upcomingReminders: remindersRes.reminders,
    unreadNotifications,
  }
}

export function HomeDashboardPage() {
  const { user } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [bundle, setBundle] = useState<DashboardBundle | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [searchQuery, setSearchQuery] = useState('')
  const [searchResults, setSearchResults] = useState<Screenshot[] | null>(null)
  const [searching, setSearching] = useState(false)
  const [confirmDismissOpen, setConfirmDismissOpen] = useState(false)
  const [isDismissing, setIsDismissing] = useState(false)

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

  async function handleConfirmDismiss() {
    setIsDismissing(true)
    try {
      await dismissAllSnapTaskScreenshots()
      setConfirmDismissOpen(false)
      setSearchResults(null)
      setSearchQuery('')
      showToast({
        tone: 'info',
        title: 'SnapTask library cleared',
        description:
          'All scanned screenshots were removed from SnapTask folders while original gallery files stay untouched.',
      })
      setLoading(true)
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
        <span className="font-medium text-white">{row.title || 'Untitled screenshot'}</span>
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
              ? `${totalCount} screenshot${totalCount === 1 ? '' : 's'} organized, ${user?.name?.split(' ')[0] || 'friend'}.`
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
            <Button variant="primary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
              Scan My Screenshots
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
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <StatCard
              label="Total Screenshots"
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
            <StatCard
              label="Reminders & Alerts"
              value={summary.overdue_reminders_count + summary.upcoming_reminders_count}
              hint={`${summary.overdue_reminders_count} overdue · ${bundle.unreadNotifications} unread alerts`}
              icon={<Bell className="h-5 w-5" />}
              accent={summary.overdue_reminders_count > 0 ? 'amber' : 'gold'}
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
                      : 'Solve a quick puzzle and review 5 screenshots (Keep vs Trash) to start your daily streak.'}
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

          {/* Charts & Cleanup Insights Row */}
          <div className="grid gap-6 lg:grid-cols-12">
            {/* Category Distribution Chart */}
            <Card padding="lg" className="lg:col-span-7 space-y-4">
              <SectionHeader
                eyebrow="Distribution"
                title="Category Breakdown"
                subtitle="Live counts across classified screenshot folders"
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
                  description="Once you scan screenshots, SnapTask plots live category distribution bars here."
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
                            {item.count} screenshot{item.count === 1 ? '' : 's'}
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

              <div className="grid grid-cols-2 gap-2.5 pt-2">
                <Link to={ROUTES.CLEANUP_REVIEW}>
                  <Button variant="primary" size="sm" fullWidth>
                    Review Cleanup
                  </Button>
                </Link>
                <Link to={ROUTES.DUPLICATES}>
                  <Button variant="secondary" size="sm" fullWidth>
                    Find Duplicates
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
                  <Link
                    key={folder.name}
                    to={`${ROUTES.DATED_LIBRARY}?category=${encodeURIComponent(folder.name)}`}
                    className="group rounded-[20px] border border-midnight-border bg-midnight-secondary p-4 transition-colors hover:border-gold-primary/50"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <CategoryBadge category={folder.name} />
                      <span className="text-xs font-medium text-slate-muted">
                        {folder.count} · {folder.totalMb.toFixed(2)} MB
                      </span>
                    </div>
                    <div className="mt-3 grid grid-cols-3 gap-2">
                      {folder.previews.map((shot) => (
                        <ProtectedScreenshotThumb
                          key={shot.id}
                          screenshotId={shot.id}
                          alt={shot.extracted_title || shot.file_name}
                          className="h-16 w-full rounded-lg border border-midnight-border"
                        />
                      ))}
                    </div>
                  </Link>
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
                    : 'Recent Screenshots'}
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
                    ? 'No matching screenshots found'
                    : 'No screenshots scanned yet'
                }
                description={
                  searchResults !== null
                    ? 'Try a different keyword or clear the search filter.'
                    : 'Your library starts clean after login. Click Scan My Screenshots whenever you want to classify photos.'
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
                        leftIcon={<ScanLine className="h-4 w-4" />}
                      >
                        Scan My Screenshots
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

          {/* Recent Activity Table & Upcoming Reminders */}
          <div className="grid gap-6 lg:grid-cols-12">
            <div className="space-y-3 lg:col-span-8">
              <SectionHeader
                eyebrow="Audit Stream"
                title="Recent Activity"
                subtitle="Latest uploads and completed cleanup jobs"
              />
              <DataTable
                data={bundle.dashboard.recent_activity}
                columns={activityColumns}
                getRowKey={(row) => `${row.type}-${row.timestamp ?? ''}-${row.title ?? ''}-${row.description}`}
                emptyTitle="No recent activity"
                emptyDescription="Uploads and cleanup runs will appear here automatically."
              />
            </div>

            <div className="space-y-3 lg:col-span-4">
              <SectionHeader
                eyebrow="Schedule"
                title="Upcoming Reminders"
                action={
                  <Link
                    to={ROUTES.REMINDERS}
                    className="text-xs font-medium text-gold-primary hover:underline"
                  >
                    View all →
                  </Link>
                }
              />

              {bundle.upcomingReminders.length === 0 ? (
                <EmptyState
                  icon={<CalendarClock className="h-6 w-6" />}
                  title="No upcoming reminders"
                  description="Create reminders from dated screenshots or the Reminders module."
                  action={
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => navigate(ROUTES.REMINDERS)}
                    >
                      Open Reminders
                    </Button>
                  }
                />
              ) : (
                <Card padding="sm" className="divide-y divide-midnight-border">
                  {bundle.upcomingReminders.map((rem) => (
                    <Link
                      key={rem.id}
                      to={ROUTES.REMINDERS}
                      className="flex items-start justify-between gap-3 px-2 py-3 transition-colors hover:bg-midnight-elevated/60 rounded-xl"
                    >
                      <div className="min-w-0 space-y-0.5">
                        <p className="truncate text-sm font-medium text-white">{rem.title}</p>
                        <p className="text-xs text-slate-muted">{formatDateTime(rem.trigger_at)}</p>
                      </div>
                      <Badge tone={rem.status === 'snoozed' ? 'amber' : 'gold'}>
                        {rem.status}
                      </Badge>
                    </Link>
                  ))}
                </Card>
              )}
            </div>
          </div>
        </>
      ) : null}

      <ConfirmDialog
        open={confirmDismissOpen}
        onClose={() => setConfirmDismissOpen(false)}
        onConfirm={handleConfirmDismiss}
        title="Dismiss all scanned screenshots?"
        description="Removes all scanned screenshots from SnapTask folders, categories, and temporary server copies while leaving original photos untouched."
        confirmLabel="Dismiss All"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={isDismissing}
      />
    </div>
  )
}
