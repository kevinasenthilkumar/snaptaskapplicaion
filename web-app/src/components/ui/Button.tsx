import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Loader2 } from 'lucide-react'
import { cn } from '@/utilities/cn'

export type ButtonVariant = 'primary' | 'secondary' | 'outline' | 'ghost' | 'danger'
export type ButtonSize = 'sm' | 'md' | 'lg'

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant
  size?: ButtonSize
  isLoading?: boolean
  fullWidth?: boolean
  leftIcon?: ReactNode
  rightIcon?: ReactNode
}

const VARIANT_CLASSES: Record<ButtonVariant, string> = {
  primary:
    'bg-gold-primary text-ink-dark border border-gold-dark font-semibold hover:bg-gold-light active:bg-gold-dark shadow-sm shadow-gold-primary/10',
  secondary:
    'bg-midnight-elevated text-gold-primary border border-midnight-border font-semibold hover:border-gold-primary/40 hover:bg-midnight-card',
  outline:
    'bg-transparent text-white border border-midnight-border font-medium hover:border-gold-primary/50 hover:text-gold-primary',
  ghost:
    'bg-transparent text-slate-muted border border-transparent font-medium hover:bg-midnight-elevated hover:text-white',
  danger:
    'bg-danger/15 text-danger border border-danger/35 font-semibold hover:bg-danger/25',
}

const SIZE_CLASSES: Record<ButtonSize, string> = {
  sm: 'h-9 px-3.5 text-xs rounded-xl gap-1.5',
  md: 'h-11 px-4.5 text-sm rounded-[14px] gap-2',
  lg: 'h-12 px-6 text-[15px] rounded-[16px] gap-2.5',
}

export function Button({
  variant = 'primary',
  size = 'md',
  isLoading = false,
  fullWidth = false,
  leftIcon,
  rightIcon,
  disabled,
  className,
  children,
  type = 'button',
  ...props
}: ButtonProps) {
  return (
    <button
      type={type}
      disabled={disabled || isLoading}
      className={cn(
        'inline-flex items-center justify-center whitespace-nowrap transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-gold-primary/70 focus-visible:ring-offset-2 focus-visible:ring-offset-midnight-bg disabled:cursor-not-allowed disabled:opacity-50 cursor-pointer',
        VARIANT_CLASSES[variant],
        SIZE_CLASSES[size],
        fullWidth && 'w-full',
        className
      )}
      {...props}
    >
      {isLoading ? <Loader2 className="h-4 w-4 animate-spin" /> : leftIcon}
      {children ? <span>{children}</span> : null}
      {!isLoading ? rightIcon : null}
    </button>
  )
}
