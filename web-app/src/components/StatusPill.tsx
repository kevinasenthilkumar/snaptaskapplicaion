import type { ReactNode } from 'react'

interface StatusPillProps {
  tone?: 'gold' | 'emerald' | 'slate'
  icon?: ReactNode
  label: string
}

const TONE_CLASSES: Record<NonNullable<StatusPillProps['tone']>, string> = {
  gold: 'border-gold-primary/30 bg-gold-primary/10 text-gold-primary',
  emerald: 'border-emerald-400/30 bg-emerald-400/10 text-emerald-300',
  slate: 'border-midnight-border bg-midnight-card text-slate-muted',
}

export function StatusPill({ tone = 'slate', icon, label }: StatusPillProps) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium ${TONE_CLASSES[tone]}`}
    >
      {icon}
      <span>{label}</span>
    </span>
  )
}
