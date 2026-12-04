import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, CalendarDays, Flame, Gamepad2, Trophy } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { Badge, Button, Card, SectionHeader, SkeletonCard, StatCard } from '@/components/ui'
import { gameService, normalizeApiError } from '@/services'
import type { GameStreak } from '@/types/api'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

export function StreakCalendarPage() {
  const [streak, setStreak] = useState<GameStreak | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [todayIso] = useState(() => new Date().toISOString().slice(0, 10))
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    gameService
      .getStreak()
      .then((res) => {
        if (active) {
          setStreak(res)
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

  const last60Days = useMemo(() => {
    const completedSet = new Set((streak?.streak_days ?? []).map((d) => d.completion_date.slice(0, 10)))
    const days: Array<{ iso: string; label: string; completed: boolean }> = []
    const anchor = new Date(`${todayIso}T00:00:00Z`)

    for (let offset = 59; offset >= 0; offset -= 1) {
      const d = new Date(anchor)
      d.setUTCDate(anchor.getUTCDate() - offset)
      const iso = d.toISOString().slice(0, 10)
      days.push({
        iso,
        label: d.toLocaleDateString(undefined, { month: 'short', day: 'numeric', timeZone: 'UTC' }),
        completed: completedSet.has(iso),
      })
    }

    return days
  }, [streak, todayIso])

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Consistency"
        title="Daily Streak Calendar"
        subtitle="Track your 60-day Daily Cleanup Challenge completion history."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" mood="happy" />
            <Link to={ROUTES.GAME}>
              <Button variant="primary" size="md" leftIcon={<Gamepad2 className="h-4 w-4" />}>
                Play Challenge
              </Button>
            </Link>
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
            <Button
              variant="primary"
              size="sm"
              onClick={() => {
                setLoading(true)
                setReloadNonce((n) => n + 1)
              }}
            >
              Retry
            </Button>
          </div>
        </Card>
      ) : null}

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : streak ? (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <StatCard
              label="Current Streak"
              value={`${streak.current_streak} days`}
              icon={<Flame className="h-5 w-5" />}
              accent="gold"
            />
            <StatCard
              label="Longest Streak"
              value={`${streak.longest_streak} days`}
              icon={<Trophy className="h-5 w-5" />}
              accent="amber"
            />
            <StatCard
              label="Last Completed"
              value={streak.last_completed_date || 'Never'}
              icon={<CalendarDays className="h-5 w-5" />}
              accent="slate"
            />
          </div>

          <Card padding="lg" className="space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-white">Past 60 Days</h2>
              <Badge tone="gold">{(streak.streak_days ?? []).length} completed days</Badge>
            </div>

            <div className="grid grid-cols-10 gap-2 sm:grid-cols-12 md:grid-cols-15">
              {last60Days.map((day) => (
                <div
                  key={day.iso}
                  title={`${day.label}: ${day.completed ? 'Completed' : 'Missed'}`}
                  className={cn(
                    'flex aspect-square items-center justify-center rounded-xl border text-[10px] font-medium',
                    day.completed
                      ? 'border-gold-primary bg-gold-primary/25 text-gold-light'
                      : 'border-midnight-border bg-midnight-secondary text-slate-dim'
                  )}
                >
                  {day.iso.slice(8)}
                </div>
              ))}
            </div>
          </Card>
        </>
      ) : null}
    </div>
  )
}
