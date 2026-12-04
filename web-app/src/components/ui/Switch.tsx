import { useId } from 'react'
import { cn } from '@/utilities/cn'

export interface SwitchProps {
  checked: boolean
  onChange: (checked: boolean) => void
  label?: string
  description?: string
  disabled?: boolean
  className?: string
}

export function Switch({
  checked,
  onChange,
  label,
  description,
  disabled = false,
  className,
}: SwitchProps) {
  const id = useId()

  return (
    <div className={cn('flex items-center justify-between gap-4', className)}>
      {label || description ? (
        <label htmlFor={id} className={cn('space-y-0.5', !disabled && 'cursor-pointer')}>
          {label ? <div className="text-sm font-medium text-white">{label}</div> : null}
          {description ? <div className="text-xs text-slate-muted">{description}</div> : null}
        </label>
      ) : null}

      <button
        id={id}
        type="button"
        role="switch"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={cn(
          'relative inline-flex h-7 w-12 shrink-0 items-center rounded-full border transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold-primary/70 disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer',
          checked
            ? 'border-gold-dark bg-gold-primary'
            : 'border-midnight-border bg-midnight-elevated'
        )}
      >
        <span
          className={cn(
            'inline-block h-5 w-5 rounded-full transition-transform duration-150',
            checked ? 'translate-x-6 bg-ink-dark' : 'translate-x-1 bg-slate-muted'
          )}
        />
      </button>
    </div>
  )
}
