import { useState } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { Bell, FolderOpen, Menu, User } from 'lucide-react'
import { BrandMark } from '@/components/BrandMark'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { Button, SearchInput } from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'
import { ROUTE_TITLES } from '@/utilities/navConfig'
import { AVATAR_COLORS, isAvatarImageUrl, resolveAvatarColor } from '@/utilities/validation'

export interface NavbarProps {
  onOpenMobileMenu: () => void
}

export function Navbar({ onOpenMobileMenu }: NavbarProps) {
  const { pathname } = useLocation()
  const navigate = useNavigate()
  const { user, isAuthenticated } = useAuth()
  const [searchQuery, setSearchQuery] = useState('')

  const pageTitle = ROUTE_TITLES[pathname] ?? 'SnapTask Workspace'
  const hasAvatarImage = isAvatarImageUrl(user?.avatar_url)
  const avatarHex = resolveAvatarColor(user?.avatar_url)
  const avatarDarkText = AVATAR_COLORS.find((item) => item.hex === avatarHex)?.darkText ?? true
  const initial = user?.name?.trim().slice(0, 1).toUpperCase()

  function handleSearchSubmit() {
    const trimmed = searchQuery.trim()
    if (!trimmed) return
    navigate(`${ROUTES.DATED_LIBRARY}?q=${encodeURIComponent(trimmed)}`)
  }

  return (
    <header className="sticky top-0 z-30 border-b border-midnight-border bg-midnight-bg/90 backdrop-blur-md">
      <div className="flex h-16 items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <div className="flex min-w-0 items-center gap-3">
          <button
            type="button"
            onClick={onOpenMobileMenu}
            aria-label="Open navigation menu"
            className="inline-flex h-10 w-10 items-center justify-center rounded-xl border border-midnight-border bg-midnight-card text-slate-muted transition-colors hover:text-white lg:hidden cursor-pointer"
          >
            <Menu className="h-5 w-5" />
          </button>

          <div className="lg:hidden">
            <BrandMark />
          </div>

          <div className="hidden items-center gap-2.5 lg:flex">
            <PocketDollMascot size="sm" showShadow={false} />
            <p className="text-sm font-semibold text-white">{pageTitle}</p>
          </div>
        </div>

        <div className="hidden max-w-md flex-1 md:block">
          <SearchInput
            value={searchQuery}
            onChange={setSearchQuery}
            onSubmit={handleSearchSubmit}
            placeholder="Search photos, dates, or OCR text..."
            shortcutHint="Enter"
          />
        </div>

        <div className="flex items-center gap-2.5">
          <Button
            variant="primary"
            size="sm"
            leftIcon={<FolderOpen className="h-4 w-4" />}
            onClick={() => navigate(ROUTES.SCAN)}
            className="hidden sm:inline-flex"
          >
            Select Folder
          </Button>

          <Link
            to={ROUTES.NOTIFICATIONS}
            aria-label="Notifications"
            className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl border border-midnight-border bg-midnight-card text-slate-muted transition-colors hover:border-gold-primary/40 hover:text-white"
          >
            <Bell className="h-4.5 w-4.5" />
            <span className="absolute top-2.5 right-2.5 h-2 w-2 rounded-full bg-gold-primary" />
          </Link>

          <Link
            to={isAuthenticated ? ROUTES.PROFILE : ROUTES.LOGIN}
            className="inline-flex h-10 items-center gap-2 rounded-xl border border-midnight-border bg-midnight-card px-3 text-xs font-medium text-white transition-colors hover:border-gold-primary/40"
          >
            {isAuthenticated && hasAvatarImage && user?.avatar_url ? (
              <img
                src={user.avatar_url}
                alt={user.name}
                referrerPolicy="no-referrer"
                className="h-6 w-6 rounded-full object-cover"
              />
            ) : isAuthenticated && initial ? (
              <span
                style={{ backgroundColor: avatarHex }}
                className={cn(
                  'flex h-6 w-6 items-center justify-center rounded-full text-[11px] font-bold',
                  avatarDarkText ? 'text-ink-dark' : 'text-white'
                )}
              >
                {initial}
              </span>
            ) : (
              <span className="flex h-6 w-6 items-center justify-center rounded-full bg-gold-primary/15 text-gold-primary">
                <User className="h-3.5 w-3.5" />
              </span>
            )}
            <span className="hidden max-w-[110px] truncate sm:inline">
              {user?.name ?? (isAuthenticated ? 'Account' : 'Sign in')}
            </span>
          </Link>
        </div>
      </div>
    </header>
  )
}
