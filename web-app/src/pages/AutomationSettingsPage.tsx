import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, ArrowLeft, Clock, ShieldCheck } from 'lucide-react'
import { Button, Card, Input, SectionHeader, SkeletonCard, Switch } from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, settingsService } from '@/services'
import type { AutomationSettings } from '@/types/api'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

export function AutomationSettingsPage() {
  const { showToast } = useToast()

  const [automation, setAutomation] = useState<AutomationSettings | null>(null)
  const [mode, setMode] = useState<'daily' | 'manual'>('manual')
  const [dailyTime, setDailyTime] = useState('09:00')
  const [requiresConsent, setRequiresConsent] = useState(true)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    let active = true
    settingsService
      .getAutomation()
      .then((res) => {
        if (!active) return
        setAutomation(res)
        setMode(res.mode)
        setDailyTime((res.daily_time || '09:00').slice(0, 5))
        setRequiresConsent(res.requires_consent)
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
  }, [])

  async function handleSave(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    try {
      const updated = await settingsService.updateAutomation({
        mode,
        daily_time: dailyTime,
        requires_consent: requiresConsent,
      })
      setAutomation(updated)
      showToast({ tone: 'success', title: 'Automation schedule updated' })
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

  return (
    <div className="space-y-6">
      <Link
        to={ROUTES.SETTINGS}
        className="inline-flex items-center gap-2 text-xs font-medium text-slate-muted hover:text-white"
      >
        <ArrowLeft className="h-4 w-4" />
        <span>Back to Settings</span>
      </Link>

      <SectionHeader
        eyebrow="Schedule"
        title="Automation Settings"
        subtitle="Choose between manual-only cleanup review and scheduled daily evaluations."
      />

      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45">
          <div className="flex items-center gap-3 text-sm text-white">
            <AlertTriangle className="h-5 w-5 text-danger" />
            <span>{loadError}</span>
          </div>
        </Card>
      ) : loading ? (
        <SkeletonCard />
      ) : (
        <form onSubmit={handleSave} className="max-w-2xl space-y-6">
          <div className="grid gap-4 sm:grid-cols-2">
            {(
              [
                {
                  id: 'manual',
                  title: 'Manual Only',
                  desc: 'Never run automatic cleanup. Review eligible items yourself.',
                  icon: ShieldCheck,
                },
                {
                  id: 'daily',
                  title: 'Daily Schedule',
                  desc: 'Prepare cleanup candidates automatically at your chosen time.',
                  icon: Clock,
                },
              ] as const
            ).map((opt) => {
              const Icon = opt.icon
              const active = mode === opt.id
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => setMode(opt.id)}
                  className={cn(
                    'rounded-[20px] border p-5 text-left transition-colors cursor-pointer space-y-2',
                    active
                      ? 'border-gold-primary bg-gold-primary/15'
                      : 'border-midnight-border bg-midnight-card hover:border-gold-primary/40'
                  )}
                >
                  <Icon className={cn('h-5 w-5', active ? 'text-gold-primary' : 'text-slate-muted')} />
                  <p className="text-sm font-semibold text-white">{opt.title}</p>
                  <p className="text-xs text-slate-muted">{opt.desc}</p>
                </button>
              )
            })}
          </div>

          <Card padding="lg" className="space-y-4">
            <Input
              label="Daily Run Time"
              type="time"
              value={dailyTime}
              onChange={(e) => setDailyTime(e.target.value)}
              disabled={mode === 'manual'}
            />

            <div className="flex items-center justify-between gap-4 border-t border-midnight-border pt-4">
              <div>
                <p className="text-sm font-medium text-white">Require Explicit Consent</p>
                <p className="text-xs text-slate-muted">
                  Confirm before moving any flagged screenshots to Recently Deleted.
                </p>
              </div>
              <Switch checked={requiresConsent} onChange={setRequiresConsent} />
            </div>

            {automation?.last_run_at || automation?.next_run_at ? (
              <p className="text-xs text-slate-dim">
                Last run: {automation.last_run_at || 'Never'} · Next run:{' '}
                {automation.next_run_at || 'Manual'}
              </p>
            ) : null}

            <div className="flex justify-end pt-2">
              <Button type="submit" variant="primary" size="md" isLoading={saving}>
                Save Schedule
              </Button>
            </div>
          </Card>
        </form>
      )}
    </div>
  )
}
