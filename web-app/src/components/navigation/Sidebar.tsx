import { NavLink } from 'react-router-dom'
import { PanelLeftClose, PanelLeftOpen, X } from 'lucide-react'
import { BrandMark } from '@/components/BrandMark'
import { cn } from '@/utilities/cn'
import { SIDEBAR_SECTIONS } from '@/utilities/navConfig'

export interface SidebarProps {
  collapsed: boolean
  onToggleCollapse: () => void
  mobileOpen: boolean
  onCloseMobile: () => void
}

function SidebarNavContent({
  collapsed,
  onNavigate,
}: {
  collapsed: boolean
  onNavigate?: () => void
}) {
  return (
    <nav aria-label="Primary navigation" className="flex-1 space-y-6 overflow-y-auto px-3 py-4">
      {SIDEBAR_SECTIONS.map((section) => (
        <div key={section.title} className="space-y-1">
          {!collapsed ? (
            <p className="px-3 pb-1 text-[11px] font-semibold uppercase tracking-[0.12em] text-slate-dim">
              {section.title}
            </p>
          ) : (
            <div className="mx-3 my-2 border-t border-midnight-border/70" />
          )}

          {section.items.map((item) => {
            const Icon = item.icon
            return (
              <NavLink
                key={item.to}
                to={item.to}
                end={item.to === '/'}
                onClick={onNavigate}
                title={collapsed ? item.label : undefined}
                className={({ isActive }) =>
                  cn(
                    'flex items-center gap-3 rounded-[14px] px-3 py-2.5 text-sm font-medium transition-colors duration-150',
                    collapsed && 'justify-center px-2',
                    isActive
                      ? 'border border-gold-primary/30 bg-gold-primary/15 text-gold-primary'
                      : 'border border-transparent text-slate-muted hover:bg-midnight-elevated hover:text-white'
                  )
                }
              >
                <Icon className="h-4.5 w-4.5 shrink-0" />
                {!collapsed ? <span className="truncate">{item.label}</span> : null}
              </NavLink>
            )
          })}
        </div>
      ))}
    </nav>
  )
}

export function Sidebar({
  collapsed,
  onToggleCollapse,
  mobileOpen,
  onCloseMobile,
}: SidebarProps) {
  return (
    <>
      {/* Desktop Sticky Sidebar */}
      <aside
        className={cn(
          'hidden lg:sticky lg:top-0 lg:flex lg:h-screen lg:shrink-0 lg:flex-col border-r border-midnight-border bg-midnight-secondary transition-[width] duration-200',
          collapsed ? 'lg:w-[78px]' : 'lg:w-[260px]'
        )}
      >
        <div
          className={cn(
            'flex h-16 items-center border-b border-midnight-border px-4',
            collapsed ? 'justify-center' : 'justify-between'
          )}
        >
          {!collapsed ? <BrandMark /> : null}
          <button
            type="button"
            onClick={onToggleCollapse}
            aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
            className="rounded-xl border border-transparent p-2 text-slate-muted transition-colors hover:border-midnight-border hover:bg-midnight-elevated hover:text-white cursor-pointer"
          >
            {collapsed ? (
              <PanelLeftOpen className="h-4.5 w-4.5" />
            ) : (
              <PanelLeftClose className="h-4.5 w-4.5" />
            )}
          </button>
        </div>

        <SidebarNavContent collapsed={collapsed} />
      </aside>

      {/* Tablet & Mobile Slide-over Drawer */}
      {mobileOpen ? (
        <div
          className="fixed inset-0 z-50 flex lg:hidden"
          role="dialog"
          aria-modal="true"
          aria-label="Navigation menu"
        >
          <div
            className="fixed inset-0 bg-black/75 backdrop-blur-[2px]"
            onClick={onCloseMobile}
          />
          <aside className="relative z-10 flex h-full w-72 max-w-[85vw] flex-col border-r border-midnight-border bg-midnight-secondary shadow-2xl">
            <div className="flex h-16 items-center justify-between border-b border-midnight-border px-4">
              <BrandMark />
              <button
                type="button"
                onClick={onCloseMobile}
                aria-label="Close navigation menu"
                className="rounded-xl p-2 text-slate-muted transition-colors hover:bg-midnight-elevated hover:text-white cursor-pointer"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <SidebarNavContent collapsed={false} onNavigate={onCloseMobile} />
          </aside>
        </div>
      ) : null}
    </>
  )
}
