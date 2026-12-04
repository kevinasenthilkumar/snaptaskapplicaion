import type { HTMLAttributes, ReactNode } from 'react'
import { Info } from 'lucide-react'
import { cn } from '@/utilities/cn'

export interface CardProps extends HTMLAttributes<HTMLDivElement> {
  elevated?: boolean
  interactive?: boolean
  padding?: 'none' | 'sm' | 'md' | 'lg'
}

const PADDING_CLASSES: Record<NonNullable<CardProps['padding']>, string> = {
  none: '',
  sm: 'p-4',
  md: 'p-5',
  lg: 'p-6 sm:p-7',
}

export function Card({
  elevated = false,
  interactive = false,
  padding = 'md',
  className,
  children,
  ...props
}: CardProps) {
  return (
    <div
      className={cn(
        'rounded-[20px] border border-midnight-border',
        elevated ? 'bg-midnight-elevated' : 'bg-midnight-card',
        interactive &&
          'transition-all duration-150 hover:border-gold-primary/40 hover:-translate-y-0.5 cursor-pointer',
        PADDING_CLASSES[padding],
        className
      )}
      {...props}
    >
      {children}
    </div>
  )
}

export interface StatCardProps {
  label: string
  value: string | number
  hint?: string
  icon?: ReactNode
  accent?: 'gold' | 'amber' | 'success' | 'slate'
}

const ACCENT_ICON_BG: Record<NonNullable<StatCardProps['accent']>, string> = {
  gold: 'bg-gold-primary/15 text-gold-primary border-gold-primary/30',
  amber: 'bg-amber-accent/15 text-amber-accent border-amber-accent/30',
  success: 'bg-success/15 text-success border-success/30',
  slate: 'bg-midnight-elevated text-slate-muted border-midnight-border',
}

export function StatCard({ label, value, hint, icon, accent = 'gold' }: StatCardProps) {
  return (
    <Card padding="md" className="flex items-start justify-between gap-4">
      <div className="space-y-1">
        <p className="text-xs font-medium text-slate-muted">{label}</p>
        <p className="text-2xl font-semibold tracking-tight text-white">{value}</p>
        {hint ? <p className="text-xs text-slate-dim">{hint}</p> : null}
      </div>
      {icon ? (
        <div
          className={cn(
            'flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border',
            ACCENT_ICON_BG[accent]
          )}
        >
          {icon}
        </div>
      ) : null}
    </Card>
  )
}

export function InfoNote({ children, className }: { children: ReactNode; className?: string }) {
  return (
    <div
      className={cn(
        'flex items-start gap-3 rounded-2xl border border-gold-primary/35 bg-midnight-card p-3.5 text-xs leading-relaxed text-gold-light',
        className
      )}
    >
      <Info className="mt-0.5 h-4 w-4 shrink-0 text-gold-primary" />
      <div>{children}</div>
    </div>
  )
}

export function SectionHeader({
  eyebrow,
  title,
  subtitle,
  action,
  className,
}: {
  eyebrow?: string
  title: string
  subtitle?: string
  action?: ReactNode
  className?: string
}) {
  return (
    <div className={cn('flex flex-col gap-3 sm:flex-row sm:items-end sm:justify-between', className)}>
      <div className="space-y-1">
        {eyebrow ? (
          <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
            {eyebrow}
          </p>
        ) : null}
        <h1 className="text-2xl font-semibold tracking-tight text-white sm:text-3xl">{title}</h1>
        {subtitle ? <p className="max-w-2xl text-sm text-slate-muted">{subtitle}</p> : null}
      </div>
      {action ? <div className="shrink-0">{action}</div> : null}
    </div>
  )
}
