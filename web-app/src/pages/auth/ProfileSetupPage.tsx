import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { AlertCircle, Check, Sparkles, User } from 'lucide-react'
import { Button, Input } from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { useToast } from '@/hooks/useToast'
import { POST_SIGNUP_FLAG_KEY } from '@/routes/RouteGuards'
import { ApiError } from '@/services'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'
import { AVATAR_COLORS, resolveAvatarColor, validateName } from '@/utilities/validation'

export function ProfileSetupPage() {
  const { user, updateProfile } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [displayName, setDisplayName] = useState(user?.name ?? '')
  const [selectedColor, setSelectedColor] = useState(() => resolveAvatarColor(user?.avatar_url))
  const [nameError, setNameError] = useState<string | undefined>()
  const [serverError, setServerError] = useState<string | null>(null)
  const [isSaving, setIsSaving] = useState(false)

  function finishToOnboarding() {
    sessionStorage.removeItem(POST_SIGNUP_FLAG_KEY)
    navigate(ROUTES.ONBOARDING, { replace: true })
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setServerError(null)

    const trimmed = displayName.trim()
    const validationErr = trimmed ? validateName(trimmed) : undefined
    setNameError(validationErr)
    if (validationErr) return

    setIsSaving(true)
    try {
      await updateProfile({
        ...(trimmed ? { name: trimmed } : {}),
        avatar_url: selectedColor,
      })
      showToast({
        tone: 'success',
        title: 'Profile saved',
        description: 'Your display name and avatar color are ready.',
      })
      finishToOnboarding()
    } catch (error) {
      setServerError(
        error instanceof ApiError ? error.message : 'Unable to save profile right now.'
      )
    } finally {
      setIsSaving(false)
    }
  }

  const initial = (displayName.trim() || user?.name || '?').slice(0, 1).toUpperCase()
  const activeColorMeta = AVATAR_COLORS.find((item) => item.hex === selectedColor)

  return (
    <form onSubmit={handleSubmit} className="space-y-6">
      <div className="flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Sparkles className="h-3.5 w-3.5" />
          One Last Thing
        </span>
        <button
          type="button"
          onClick={finishToOnboarding}
          className="text-xs font-medium text-slate-muted hover:text-white cursor-pointer"
        >
          Skip
        </button>
      </div>

      <div className="space-y-1.5">
        <h2 className="text-2xl font-semibold text-white">Set up your profile.</h2>
        <p className="text-sm text-slate-muted">How should SnapTask greet you?</p>
      </div>

      {/* Live Avatar Preview + Color Picker */}
      <div className="flex flex-col items-start gap-4 sm:flex-row sm:items-center">
        <div
          style={{ backgroundColor: selectedColor }}
          className={cn(
            'flex h-20 w-20 shrink-0 items-center justify-center rounded-full border-2 border-white/15 text-3xl font-bold transition-colors',
            activeColorMeta?.darkText ? 'text-ink-dark' : 'text-white'
          )}
        >
          {initial}
        </div>

        <div className="space-y-2">
          <p className="text-xs font-medium text-slate-muted">Avatar accent color</p>
          <div className="flex flex-wrap gap-2.5">
            {AVATAR_COLORS.map((swatch) => {
              const isSelected = swatch.hex === selectedColor
              return (
                <button
                  key={swatch.hex}
                  type="button"
                  onClick={() => setSelectedColor(swatch.hex)}
                  aria-label={swatch.label}
                  style={{ backgroundColor: swatch.hex }}
                  className={cn(
                    'flex h-8 w-8 items-center justify-center rounded-full transition-transform cursor-pointer',
                    isSelected ? 'ring-2 ring-white ring-offset-2 ring-offset-midnight-card scale-105' : 'opacity-80 hover:opacity-100'
                  )}
                >
                  {isSelected ? (
                    <Check
                      className={cn('h-4 w-4', swatch.darkText ? 'text-ink-dark' : 'text-white')}
                    />
                  ) : null}
                </button>
              )
            })}
          </div>
        </div>
      </div>

      <Input
        label="Display name"
        value={displayName}
        onChange={(e) => {
          setDisplayName(e.target.value)
          if (nameError) setNameError(undefined)
        }}
        placeholder="How should we greet you?"
        leftIcon={<User className="h-4 w-4" />}
        error={nameError}
        disabled={isSaving}
      />

      {serverError ? (
        <div
          role="alert"
          className="flex items-start gap-2.5 rounded-xl border border-danger/40 bg-danger/10 p-3 text-xs text-danger"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{serverError}</span>
        </div>
      ) : null}

      <Button type="submit" variant="primary" size="lg" fullWidth isLoading={isSaving}>
        Save &amp; continue
      </Button>
    </form>
  )
}
