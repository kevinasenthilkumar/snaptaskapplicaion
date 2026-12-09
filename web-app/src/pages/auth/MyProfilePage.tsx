import { useEffect, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import {
  AlertCircle,
  Check,
  KeyRound,
  LogOut,
  Mail,
  ShieldCheck,
  User as UserIcon,
} from 'lucide-react'
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  InfoNote,
  Input,
  SectionHeader,
  SkeletonCard,
} from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { useToast } from '@/hooks/useToast'
import { ApiError } from '@/services'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'
import {
  AVATAR_COLORS,
  isAvatarImageUrl,
  resolveAvatarColor,
  validateName,
  validatePassword,
} from '@/utilities/validation'

export function MyProfilePage() {
  const { user, refreshProfile, updateProfile, changePassword, logout } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [loadingProfile, setLoadingProfile] = useState(!user)
  const [name, setName] = useState(user?.name ?? '')
  const [avatarColor, setAvatarColor] = useState(() => resolveAvatarColor(user?.avatar_url))
  const [profileError, setProfileError] = useState<string | null>(null)
  const [savingProfile, setSavingProfile] = useState(false)

  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [confirmNewPassword, setConfirmNewPassword] = useState('')
  const [passwordErrors, setPasswordErrors] = useState<{
    current?: string
    next?: string
    confirm?: string
    server?: string
  }>({})
  const [savingPassword, setSavingPassword] = useState(false)

  const [logoutDialogOpen, setLogoutDialogOpen] = useState(false)
  const [loggingOut, setLoggingOut] = useState(false)

  useEffect(() => {
    let active = true
    if (user) {
      return
    }

    refreshProfile()
      .then((me) => {
        if (!active || !me) return
        setName(me.name)
        setAvatarColor(resolveAvatarColor(me.avatar_url))
      })
      .finally(() => {
        if (active) setLoadingProfile(false)
      })

    return () => {
      active = false
    }
  }, [user, refreshProfile])

  async function handleProfileSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setProfileError(null)

    const validationErr = validateName(name)
    if (validationErr) {
      setProfileError(validationErr)
      return
    }

    setSavingProfile(true)
    try {
      await updateProfile({
        name: name.trim(),
        avatar_url: avatarColor,
      })
      showToast({
        tone: 'success',
        title: 'Profile updated',
        description: 'Your display name and avatar preference were saved.',
      })
    } catch (error) {
      setProfileError(error instanceof ApiError ? error.message : 'Unable to update profile.')
    } finally {
      setSavingProfile(false)
    }
  }

  async function handlePasswordSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const nextErrs: typeof passwordErrors = {
      current: !currentPassword ? 'Please enter your current password.' : undefined,
      next: validatePassword(newPassword, 'New password'),
      confirm: !confirmNewPassword
        ? 'Please confirm your new password.'
        : confirmNewPassword !== newPassword
          ? 'New passwords do not match.'
          : undefined,
    }
    setPasswordErrors(nextErrs)

    if (nextErrs.current || nextErrs.next || nextErrs.confirm) {
      return
    }

    setSavingPassword(true)
    try {
      await changePassword({
        current_password: currentPassword,
        new_password: newPassword,
      })
      setCurrentPassword('')
      setNewPassword('')
      setConfirmNewPassword('')
      setPasswordErrors({})
      showToast({
        tone: 'success',
        title: 'Password updated',
        description: 'All active sessions were signed out. Please sign in with your new password.',
      })
      navigate(ROUTES.LOGIN, { replace: true })
    } catch (error) {
      const msg = error instanceof ApiError ? error.message : 'Unable to change password.'
      setPasswordErrors({ server: msg })
    } finally {
      setSavingPassword(false)
    }
  }

  async function handleConfirmLogout() {
    setLoggingOut(true)
    await logout()
    setLoggingOut(false)
    setLogoutDialogOpen(false)
    showToast({
      tone: 'info',
      title: 'Signed out',
      description: 'Your browser session has been cleared.',
    })
    navigate(ROUTES.WELCOME, { replace: true })
  }

  const initial = (name.trim() || user?.name || '?').slice(0, 1).toUpperCase()
  const activeColorMeta = AVATAR_COLORS.find((item) => item.hex === avatarColor)

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Account"
        title="My Profile"
        subtitle="Manage your SnapTask account details, password, and active session."
        action={
          <Button
            variant="danger"
            leftIcon={<LogOut className="h-4 w-4" />}
            onClick={() => setLogoutDialogOpen(true)}
          >
            Sign out
          </Button>
        }
      />

      {loadingProfile ? (
        <div className="grid gap-6 lg:grid-cols-2">
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-12">
          {/* Account Summary & Profile Editor */}
          <Card padding="lg" className="space-y-6 lg:col-span-7">
            <div className="flex flex-wrap items-center gap-4 border-b border-midnight-border pb-5">
              {isAvatarImageUrl(user?.avatar_url) && user?.avatar_url ? (
                <img
                  src={user.avatar_url}
                  alt={user.name}
                  referrerPolicy="no-referrer"
                  className="h-16 w-16 shrink-0 rounded-full border-2 border-white/15 object-cover"
                />
              ) : (
                <div
                  style={{ backgroundColor: avatarColor }}
                  className={cn(
                    'flex h-16 w-16 shrink-0 items-center justify-center rounded-full border-2 border-white/15 text-2xl font-bold',
                    activeColorMeta?.darkText ? 'text-ink-dark' : 'text-white'
                  )}
                >
                  {initial}
                </div>
              )}
              <div className="min-w-0 flex-1 space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h2 className="truncate text-lg font-semibold text-white">
                    {user?.name || 'SnapTask User'}
                  </h2>
                  <Badge tone="success" icon={<ShieldCheck className="h-3 w-3" />}>
                    {user?.status || 'active'}
                  </Badge>
                </div>
                <p className="truncate text-xs text-slate-muted">{user?.email || '—'}</p>
              </div>
            </div>

            <form onSubmit={handleProfileSubmit} className="space-y-4">
              <div className="space-y-2">
                <p className="text-xs font-medium text-slate-muted">Avatar accent color</p>
                <div className="flex flex-wrap gap-2.5">
                  {AVATAR_COLORS.map((swatch) => {
                    const isSelected = swatch.hex === avatarColor
                    return (
                      <button
                        key={swatch.hex}
                        type="button"
                        onClick={() => setAvatarColor(swatch.hex)}
                        aria-label={swatch.label}
                        style={{ backgroundColor: swatch.hex }}
                        className={cn(
                          'flex h-8 w-8 items-center justify-center rounded-full transition-transform cursor-pointer',
                          isSelected
                            ? 'ring-2 ring-white ring-offset-2 ring-offset-midnight-card scale-105'
                            : 'opacity-80 hover:opacity-100'
                        )}
                      >
                        {isSelected ? (
                          <Check
                            className={cn(
                              'h-4 w-4',
                              swatch.darkText ? 'text-ink-dark' : 'text-white'
                            )}
                          />
                        ) : null}
                      </button>
                    )
                  })}
                </div>
              </div>

              <Input
                label="Display name"
                value={name}
                onChange={(e) => {
                  setName(e.target.value)
                  if (profileError) setProfileError(null)
                }}
                leftIcon={<UserIcon className="h-4 w-4" />}
                error={profileError ?? undefined}
                disabled={savingProfile}
              />

              <Input
                label="Registered email"
                value={user?.email ?? ''}
                leftIcon={<Mail className="h-4 w-4" />}
                disabled
                helperText="Shared across your Android and Web SnapTask sessions."
              />

              <div className="flex justify-end pt-2">
                <Button type="submit" variant="primary" isLoading={savingProfile}>
                  Save profile changes
                </Button>
              </div>
            </form>
          </Card>

          {/* Change Password & Session Info */}
          <div className="space-y-6 lg:col-span-5">
            <Card padding="lg" className="space-y-4">
              <div className="flex items-center gap-2.5">
                <KeyRound className="h-4.5 w-4.5 text-gold-primary" />
                <h2 className="text-base font-semibold text-white">Change Password</h2>
              </div>

              <form onSubmit={handlePasswordSubmit} className="space-y-3.5">
                <Input
                  label="Current password"
                  type="password"
                  autoComplete="current-password"
                  value={currentPassword}
                  onChange={(e) => {
                    setCurrentPassword(e.target.value)
                    if (passwordErrors.current) {
                      setPasswordErrors((prev) => ({ ...prev, current: undefined }))
                    }
                  }}
                  error={passwordErrors.current}
                  disabled={savingPassword}
                />

                <Input
                  label="New password"
                  type="password"
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(e) => {
                    setNewPassword(e.target.value)
                    if (passwordErrors.next) {
                      setPasswordErrors((prev) => ({ ...prev, next: undefined }))
                    }
                  }}
                  placeholder="Minimum 8 characters"
                  error={passwordErrors.next}
                  disabled={savingPassword}
                />

                <Input
                  label="Confirm new password"
                  type="password"
                  autoComplete="new-password"
                  value={confirmNewPassword}
                  onChange={(e) => {
                    setConfirmNewPassword(e.target.value)
                    if (passwordErrors.confirm) {
                      setPasswordErrors((prev) => ({ ...prev, confirm: undefined }))
                    }
                  }}
                  error={passwordErrors.confirm}
                  disabled={savingPassword}
                />

                {passwordErrors.server ? (
                  <div
                    role="alert"
                    className="flex items-start gap-2 rounded-xl border border-danger/40 bg-danger/10 p-3 text-xs text-danger"
                  >
                    <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
                    <span>{passwordErrors.server}</span>
                  </div>
                ) : null}

                <Button type="submit" variant="secondary" fullWidth isLoading={savingPassword}>
                  Update password
                </Button>
              </form>
            </Card>

            <InfoNote>
              Signing out revokes your active server refresh session for this account and clears your
              local browser tokens &amp; photo index. Your account, settings, and streaks remain
              safely stored in MySQL.
            </InfoNote>
          </div>
        </div>
      )}

      <ConfirmDialog
        open={logoutDialogOpen}
        onClose={() => setLogoutDialogOpen(false)}
        onConfirm={handleConfirmLogout}
        title="Sign out of SnapTask?"
        description="This will end your current web session and return you to the welcome screen."
        confirmLabel="Sign out"
        isLoading={loggingOut}
      />
    </div>
  )
}
