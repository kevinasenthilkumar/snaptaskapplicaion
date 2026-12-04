import {
  useId,
  type InputHTMLAttributes,
  type ReactNode,
  type SelectHTMLAttributes,
  type TextareaHTMLAttributes,
} from 'react'
import { cn } from '@/utilities/cn'

interface BaseFieldProps {
  label?: string
  helperText?: string
  error?: string
  containerClassName?: string
}

export interface InputProps extends InputHTMLAttributes<HTMLInputElement>, BaseFieldProps {
  leftIcon?: ReactNode
  rightElement?: ReactNode
}

const CONTROL_BASE =
  'w-full rounded-[14px] border bg-midnight-card text-sm text-white placeholder:text-slate-dim transition-colors duration-150 focus:outline-none focus:ring-2 disabled:cursor-not-allowed disabled:opacity-50'

export function Input({
  label,
  helperText,
  error,
  leftIcon,
  rightElement,
  containerClassName,
  className,
  id,
  ...props
}: InputProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId

  return (
    <div className={cn('space-y-1.5', containerClassName)}>
      {label ? (
        <label htmlFor={fieldId} className="block text-xs font-medium text-slate-muted">
          {label}
        </label>
      ) : null}

      <div className="relative flex items-center">
        {leftIcon ? (
          <span className="pointer-events-none absolute left-3.5 text-slate-muted">{leftIcon}</span>
        ) : null}

        <input
          id={fieldId}
          className={cn(
            CONTROL_BASE,
            'h-11 px-3.5',
            Boolean(leftIcon) && 'pl-10',
            Boolean(rightElement) && 'pr-10',
            error
              ? 'border-danger/60 focus:border-danger focus:ring-danger/25'
              : 'border-midnight-border hover:border-slate-dim focus:border-gold-primary focus:ring-gold-primary/20',
            className
          )}
          {...props}
        />

        {rightElement ? <div className="absolute right-2.5 flex items-center">{rightElement}</div> : null}
      </div>

      {error ? (
        <p className="text-xs text-danger">{error}</p>
      ) : helperText ? (
        <p className="text-xs text-slate-dim">{helperText}</p>
      ) : null}
    </div>
  )
}

export interface TextareaProps extends TextareaHTMLAttributes<HTMLTextAreaElement>, BaseFieldProps {}

export function Textarea({
  label,
  helperText,
  error,
  containerClassName,
  className,
  id,
  rows = 3,
  ...props
}: TextareaProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId

  return (
    <div className={cn('space-y-1.5', containerClassName)}>
      {label ? (
        <label htmlFor={fieldId} className="block text-xs font-medium text-slate-muted">
          {label}
        </label>
      ) : null}

      <textarea
        id={fieldId}
        rows={rows}
        className={cn(
          CONTROL_BASE,
          'p-3.5',
          error
            ? 'border-danger/60 focus:border-danger focus:ring-danger/25'
            : 'border-midnight-border hover:border-slate-dim focus:border-gold-primary focus:ring-gold-primary/20',
          className
        )}
        {...props}
      />

      {error ? (
        <p className="text-xs text-danger">{error}</p>
      ) : helperText ? (
        <p className="text-xs text-slate-dim">{helperText}</p>
      ) : null}
    </div>
  )
}

export interface SelectOption {
  value: string
  label: string
}

export interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement>, BaseFieldProps {
  options: SelectOption[]
}

export function Select({
  label,
  helperText,
  error,
  options,
  containerClassName,
  className,
  id,
  ...props
}: SelectProps) {
  const generatedId = useId()
  const fieldId = id ?? generatedId

  return (
    <div className={cn('space-y-1.5', containerClassName)}>
      {label ? (
        <label htmlFor={fieldId} className="block text-xs font-medium text-slate-muted">
          {label}
        </label>
      ) : null}

      <select
        id={fieldId}
        className={cn(
          CONTROL_BASE,
          'h-11 px-3.5',
          error
            ? 'border-danger/60 focus:border-danger focus:ring-danger/25'
            : 'border-midnight-border hover:border-slate-dim focus:border-gold-primary focus:ring-gold-primary/20',
          className
        )}
        {...props}
      >
        {options.map((opt) => (
          <option key={opt.value} value={opt.value} className="bg-midnight-card text-white">
            {opt.label}
          </option>
        ))}
      </select>

      {error ? (
        <p className="text-xs text-danger">{error}</p>
      ) : helperText ? (
        <p className="text-xs text-slate-dim">{helperText}</p>
      ) : null}
    </div>
  )
}
