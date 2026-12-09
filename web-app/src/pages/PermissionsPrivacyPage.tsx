import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, ArrowLeft, LockKeyhole, ShieldCheck } from 'lucide-react'
import { Badge, Card, InfoNote, SectionHeader, SkeletonCard, Switch } from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, settingsService } from '@/services'
import type { PrivacySettings } from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function PermissionsPrivacyPage() {
  const { showToast } = useToast()

  const [privacy, setPrivacy] = useState<PrivacySettings | null>(null)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  useEffect(() => {
    let active = true
    settingsService
      .getPrivacy()
      .then((res) => {
        if (active) {
          setPrivacy(res)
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
  }, [])

  async function updatePrivacy(patch: Partial<PrivacySettings>) {
    if (!privacy) return
    const next = { ...privacy, ...patch }
    setPrivacy(next)
    setSaving(true)
    try {
      const updated = await settingsService.updatePrivacy({
        ai_organization_enabled: next.ai_organization_enabled,
        share_analytics: next.share_analytics,
      })
      setPrivacy(updated)
      showToast({ tone: 'success', title: 'Privacy preferences saved' })
    } catch (error) {
      setPrivacy(privacy)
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
        eyebrow="Privacy & Access"
        title="Permissions & Privacy"
        subtitle="Control AI organization, anonymous analytics, and explicit file-access boundaries."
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
      ) : privacy ? (
        <div className="max-w-2xl space-y-6">
          <Card padding="lg" className="space-y-5 divide-y divide-midnight-border">
            <div className="flex items-center justify-between gap-4">
              <div>
                <p className="text-sm font-semibold text-white">AI Organization &amp; OCR</p>
                <p className="text-xs text-slate-muted">
                  Extract titles, dates, amounts, and categories on-device when scanning photos.
                </p>
              </div>
              <Switch
                checked={privacy.ai_organization_enabled}
                disabled={saving}
                onChange={(val) => updatePrivacy({ ai_organization_enabled: val })}
              />
            </div>

            <div className="flex items-center justify-between gap-4 pt-4">
              <div>
                <p className="text-sm font-semibold text-white">Share Anonymous Analytics</p>
                <p className="text-xs text-slate-muted">
                  Optional anonymized accuracy metrics (photo images and OCR text are never shared).
                </p>
              </div>
              <Switch
                checked={privacy.share_analytics}
                disabled={saving}
                onChange={(val) => updatePrivacy({ share_analytics: val })}
              />
            </div>
          </Card>

          <Card padding="lg" className="space-y-3">
            <div className="flex items-center gap-2 text-sm font-semibold text-white">
              <ShieldCheck className="h-4 w-4 text-gold-primary" />
              <span>Platform Permission Status</span>
            </div>
            <div className="flex flex-wrap gap-3 text-xs">
              <Badge tone="gold">
                Media Access: {privacy.photos_and_videos_access || 'On-demand browser picker'}
              </Badge>
              <Badge tone="slate">
                Notifications: {privacy.notifications_permission || 'In-app & reminders'}
              </Badge>
            </div>
            <InfoNote>
              <div className="flex items-start gap-2">
                <LockKeyhole className="mt-0.5 h-3.5 w-3.5 shrink-0 text-gold-primary" />
                <span>
                  100% On-Device Privacy: SnapTask runs OCR (Tesseract.js WebAssembly) and AI
                  classification (<code>snaptask_classifier_model.json</code>) strictly inside your
                  browser tab. Original photos, folder handles, and OCR text stay only in your
                  device&apos;s IndexedDB and are never uploaded to PHP or MySQL.
                </span>
              </div>
            </InfoNote>
          </Card>
        </div>
      ) : null}
    </div>
  )
}
