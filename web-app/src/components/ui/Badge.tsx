import type { ReactNode } from 'react'
import {
  FileText,
  Folder,
  MapPin,
  MessageSquare,
  Plane,
  Receipt,
  ShoppingBag,
  Ticket,
  Utensils,
  Wallet,
} from 'lucide-react'
import { cn } from '@/utilities/cn'

export type BadgeTone = 'gold' | 'amber' | 'success' | 'danger' | 'info' | 'slate'

export interface BadgeProps {
  tone?: BadgeTone
  icon?: ReactNode
  children: ReactNode
  className?: string
}

const TONE_CLASSES: Record<BadgeTone, string> = {
  gold: 'border-gold-primary/35 bg-gold-primary/15 text-gold-light',
  amber: 'border-amber-accent/35 bg-amber-accent/15 text-amber-accent',
  success: 'border-success/35 bg-success/15 text-success',
  danger: 'border-danger/35 bg-danger/15 text-danger',
  info: 'border-info/35 bg-info/15 text-info',
  slate: 'border-midnight-border bg-midnight-elevated text-slate-muted',
}

export function Badge({ tone = 'slate', icon, children, className }: BadgeProps) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium',
        TONE_CLASSES[tone],
        className
      )}
    >
      {icon}
      <span>{children}</span>
    </span>
  )
}

function getCategoryIcon(category: string): ReactNode {
  const key = category.toLowerCase().trim()
  const iconClass = 'h-3 w-3'
  if (key.includes('ticket')) return <Ticket className={iconClass} />
  if (key.includes('travel')) return <Plane className={iconClass} />
  if (key.includes('bill')) return <Wallet className={iconClass} />
  if (key.includes('receipt')) return <Receipt className={iconClass} />
  if (key.includes('shop')) return <ShoppingBag className={iconClass} />
  if (key.includes('food') || key.includes('recipe')) return <Utensils className={iconClass} />
  if (key.includes('study') || key.includes('note')) return <FileText className={iconClass} />
  if (key.includes('chat') || key.includes('social')) return <MessageSquare className={iconClass} />
  if (key.includes('map') || key.includes('place')) return <MapPin className={iconClass} />
  return <Folder className={iconClass} />
}

export function CategoryBadge({ category, className }: { category: string; className?: string }) {
  return (
    <Badge tone="gold" icon={getCategoryIcon(category)} className={className}>
      {category}
    </Badge>
  )
}
