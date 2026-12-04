import { createContext } from 'react'

export type ToastTone = 'success' | 'error' | 'warning' | 'info'

export interface ToastItem {
  id: string
  title: string
  description?: string
  tone: ToastTone
}

export interface ToastInput {
  title: string
  description?: string
  tone?: ToastTone
  durationMs?: number
}

export interface ToastContextValue {
  toasts: ToastItem[]
  showToast: (input: ToastInput) => void
  dismissToast: (id: string) => void
}

export const ToastContext = createContext<ToastContextValue | null>(null)
