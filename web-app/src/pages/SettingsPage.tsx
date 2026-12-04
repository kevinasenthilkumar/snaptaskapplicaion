import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowRight,
  Bell,
  Clock,
  Shield,
  SlidersHorizontal,
  UserCircle,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import {
  Button,
  Card,
  SectionHeader,
  Select,
  SkeletonCard,
  Switch,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, settingsService } from '@/services'
import type { UserSettings } from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function SettingsPage() {
  const { showToast } = useToast()

  const [settings, setSettings] = useState<UserSettings | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    settingsService
      .getSettings()
      .then((res) => {
        if (active) {
          setSettings(res)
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

  async function patchSetting(patch: Partial<UserSettings>) {
    if (!settings) return
    const next = { ...settings, ...patch }
    setSettings(next)
    setSaving(true)
    try {
      const updated = await settingsService.updateSettings({
        auto_scan_screenshots: next.auto_scan_screenshots,
        auto_categorize: next.auto_categorize,
        cleanup_reminders_enabled: next.cleanup_reminders_enabled,
        cleanup_summaries_enabled: next.cleanup_summaries_enabled,
        protect_kept_screenshots: next.protect_kept_screenshots,
        cleanup_frequency: next.cleanup_frequency,
        trash_retention_days: next.trash_retention_days,
      })
      setSettings(updated)
      showToast({ tone: 'success', title: 'Preferences saved' })
    } catch (error) {
      setSettings(settings)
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
      <SectionHeader
        eyebrow="Preferences"
        title="Settings"
        subtitle="Manage notifications, retention preferences, automation, rules, and privacy."
        action={<PocketDollMascot size="md" />}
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
        <div className="grid gap-4 sm:grid-cols-2">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : settings ? (
        <div className="grid gap-6 lg:grid-cols-12">
          <div className="space-y-4 lg:col-span-7">
            <Card padding="lg" className="space-y-5">
              <div className="flex items-center gap-2 text-sm font-semibold text-white">
                <Bell className="h-4 w-4 text-gold-primary" />
                <span>Notifications &amp; Safety</span>
              </div>

              <div className="space-y-4 divide-y divide-midnight-border">
                <div className="flex items-center justify-between gap-4 pt-1">
                  <div>
                    <p className="text-sm font-medium text-white">Cleanup Reminders</p>
                    <p className="text-xs text-slate-muted">
                      Notify before dated or 7-day items expire.
                    </p>
                  </div>
                  <Switch
                    checked={settings.cleanup_reminders_enabled}
                    disabled={saving}
                    onChange={(val) => patchSetting({ cleanup_reminders_enabled: val })}
                  />
                </div>

                <div className="flex items-center justify-between gap-4 pt-4">
                  <div>
                    <p className="text-sm font-medium text-white">Weekly Cleanup Summaries</p>
                    <p className="text-xs text-slate-muted">
                      Receive periodic reclaimable storage digests.
                    </p>
                  </div>
                  <Switch
                    checked={settings.cleanup_summaries_enabled}
                    disabled={saving}
                    onChange={(val) => patchSetting({ cleanup_summaries_enabled: val })}
                  />
                </div>

                <div className="flex items-center justify-between gap-4 pt-4">
                  <div>
                    <p className="text-sm font-medium text-white">Auto-Categorize Uploads</p>
                    <p className="text-xs text-slate-muted">
                      Classify manually scanned screenshots with OCR and AI.
                    </p>
                  </div>
                  <Switch
                    checked={settings.auto_categorize}
                    disabled={saving}
                    onChange={(val) => patchSetting({ auto_categorize: val })}
                  />
                </div>

                <div className="flex items-center justify-between gap-4 pt-4">
                  <div>
                    <p className="text-sm font-medium text-white">Protect Kept Screenshots</p>
                    <p className="text-xs text-slate-muted">
                      Never recommend Kept screenshots for cleanup.
                    </p>
                  </div>
                  <Switch
                    checked={settings.protect_kept_screenshots}
                    disabled={saving}
                    onChange={(val) => patchSetting({ protect_kept_screenshots: val })}
                  />
                </div>
              </div>
            </Card>

            <Card padding="lg" className="grid gap-4 sm:grid-cols-2">
              <Select
                label="Cleanup Frequency"
                value={settings.cleanup_frequency}
                disabled={saving}
                onChange={(e) =>
                  patchSetting({
                    cleanup_frequency: e.target.value as 'manual' | 'daily' | 'weekly',
                  })
                }
                options={[
                  { label: 'Manual only', value: 'manual' },
                  { label: 'Daily check', value: 'daily' },
                  { label: 'Weekly digest', value: 'weekly' },
                ]}
              />
              <Select
                label="Trash Retention"
                value={String(settings.trash_retention_days)}
                disabled={saving}
                onChange={(e) => patchSetting({ trash_retention_days: Number(e.target.value) })}
                options={[
                  { label: '14 days', value: '14' },
                  { label: '30 days (Recommended)', value: '30' },
                  { label: '60 days', value: '60' },
                ]}
              />
            </Card>
          </div>

          <div className="space-y-3 lg:col-span-5">
            <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
              Sub-Settings &amp; Account
            </p>
            {[
              {
                to: ROUTES.AUTOMATION_SETTINGS,
                icon: Clock,
                title: 'Automation Schedule',
                desc: 'Daily schedule vs manual-only cleanup mode',
              },
              {
                to: ROUTES.CLEANUP_RULES,
                icon: SlidersHorizontal,
                title: 'Cleanup Rules',
                desc: 'Retention periods and notification lead times',
              },
              {
                to: ROUTES.PERMISSIONS_PRIVACY,
                icon: Shield,
                title: 'Permissions & Privacy',
                desc: 'AI organization, analytics, and device access controls',
              },
              {
                to: ROUTES.PROFILE,
                icon: UserCircle,
                title: 'My Profile & Password',
                desc: 'Account avatar, name, and password management',
              },
            ].map((nav) => {
              const Icon = nav.icon
              return (
                <Link key={nav.to} to={nav.to} className="block">
                  <Card interactive padding="md" className="flex items-center justify-between gap-3">
                    <div className="flex items-center gap-3">
                      <div className="flex h-10 w-10 items-center justify-center rounded-xl border border-gold-primary/30 bg-gold-primary/10 text-gold-primary">
                        <Icon className="h-4.5 w-4.5" />
                      </div>
                      <div>
                        <p className="text-sm font-semibold text-white">{nav.title}</p>
                        <p className="text-xs text-slate-muted">{nav.desc}</p>
                      </div>
                    </div>
                    <ArrowRight className="h-4 w-4 text-slate-dim" />
                  </Card>
                </Link>
              )
            })}
          </div>
        </div>
      ) : null}
    </div>
  )
}
