import { useCallback, useMemo, useState, type ReactNode } from 'react'
import { AlertTriangle, CheckCircle2, Info, X, XCircle } from 'lucide-react'
import { ToastContext, type ToastItem, type ToastTone, type ToastInput } from '@/store/toastStore'
import { cn } from '@/utilities/cn'

const TONE_ICON: Record<ToastTone, ReactNode> = {
  success: <CheckCircle2 className="h-4 w-4 text-success" />,
  error: <XCircle className="h-4 w-4 text-danger" />,
  warning: <AlertTriangle className="h-4 w-4 text-amber-accent" />,
  info: <Info className="h-4 w-4 text-gold-primary" />,
}

const TONE_BORDER: Record<ToastTone, string> = {
  success: 'border-success/40',
  error: 'border-danger/40',
  warning: 'border-amber-accent/40',
  info: 'border-gold-primary/40',
}

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([])

  const dismissToast = useCallback((id: string) => {
    setToasts((prev) => prev.filter((item) => item.id !== id))
  }, [])

  const showToast = useCallback(
    ({ title, description, tone = 'info', durationMs = 4000 }: ToastInput) => {
      const id = `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`
      setToasts((prev) => [...prev, { id, title, description, tone }])

      if (durationMs > 0) {
        window.setTimeout(() => {
          dismissToast(id)
        }, durationMs)
      }
    },
    [dismissToast]
  )

  const value = useMemo(
    () => ({
      toasts,
      showToast,
      dismissToast,
    }),
    [toasts, showToast, dismissToast]
  )

  return (
    <ToastContext.Provider value={value}>
      {children}

      {/* Floating Responsive Toast Viewport */}
      <div
        aria-live="polite"
        className="pointer-events-none fixed right-4 bottom-20 z-50 flex w-[calc(100%-2rem)] max-w-sm flex-col gap-2.5 md:bottom-5"
      >
        {toasts.map((toast) => (
          <div
            key={toast.id}
            className={cn(
              'pointer-events-auto animate-snap-toast-in flex items-start gap-3 rounded-2xl border bg-midnight-elevated p-4 shadow-xl',
              TONE_BORDER[toast.tone]
            )}
          >
            <span className="mt-0.5 shrink-0">{TONE_ICON[toast.tone]}</span>
            <div className="min-w-0 flex-1 space-y-0.5">
              <p className="text-sm font-semibold text-white">{toast.title}</p>
              {toast.description ? (
                <p className="text-xs text-slate-muted">{toast.description}</p>
              ) : null}
            </div>
            <button
              type="button"
              onClick={() => dismissToast(toast.id)}
              aria-label="Dismiss notification"
              className="rounded-lg p-1 text-slate-muted transition-colors hover:bg-midnight-card hover:text-white cursor-pointer"
            >
              <X className="h-3.5 w-3.5" />
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}
