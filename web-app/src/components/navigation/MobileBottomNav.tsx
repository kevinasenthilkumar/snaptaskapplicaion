import { NavLink } from 'react-router-dom'
import { cn } from '@/utilities/cn'
import { MOBILE_BOTTOM_TABS } from '@/utilities/navConfig'

export function MobileBottomNav() {
  return (
    <nav
      aria-label="Mobile bottom navigation"
      className="fixed inset-x-0 bottom-0 z-30 border-t border-midnight-border bg-midnight-secondary/95 px-2 py-1.5 backdrop-blur-md md:hidden"
    >
      <div className="mx-auto flex max-w-md items-center justify-around">
        {MOBILE_BOTTOM_TABS.map((tab) => {
          const Icon = tab.icon
          return (
            <NavLink
              key={tab.to}
              to={tab.to}
              end={tab.to === '/'}
              className={({ isActive }) =>
                cn(
                  'flex flex-col items-center gap-1 rounded-2xl px-3 py-1.5 text-[11px] font-medium transition-colors',
                  isActive
                    ? 'bg-gold-primary/15 text-gold-primary'
                    : 'text-slate-muted hover:text-white'
                )
              }
            >
              <Icon className="h-4.5 w-4.5" />
              <span>{tab.label}</span>
            </NavLink>
          )
        })}
      </div>
    </nav>
  )
}
