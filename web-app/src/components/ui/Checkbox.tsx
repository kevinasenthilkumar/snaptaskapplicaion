import { Check } from 'lucide-react'
import { cn } from '@/utilities/cn'

export interface CheckboxProps {
  checked: boolean
  onChange: (checked: boolean) => void
  label?: string
  disabled?: boolean
  className?: string
}

export function Checkbox({
  checked,
  onChange,
  label,
  disabled = false,
  className,
}: CheckboxProps) {
  return (
    <label
      className={cn(
        'inline-flex items-center gap-2.5 select-none',
        disabled ? 'cursor-not-allowed opacity-50' : 'cursor-pointer',
        className
      )}
    >
      <button
        type="button"
        role="checkbox"
        aria-checked={checked}
        disabled={disabled}
        onClick={() => onChange(!checked)}
        className={cn(
          'flex h-5 w-5 items-center justify-center rounded-md border transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold-primary/70',
          checked
            ? 'border-gold-dark bg-gold-primary text-ink-dark'
            : 'border-midnight-border bg-midnight-card text-transparent hover:border-slate-dim'
        )}
      >
        <Check className="h-3.5 w-3.5 stroke-[2.75]" />
      </button>
      {label ? <span className="text-sm text-white">{label}</span> : null}
    </label>
  )
}
