import { Link } from 'react-router-dom'
import { ArrowLeft } from 'lucide-react'

export function NotFoundPage() {
  return (
    <div className="flex flex-1 flex-col items-center justify-center rounded-3xl border border-midnight-border bg-midnight-card p-10 text-center">
      <p className="text-xs font-semibold uppercase tracking-widest text-gold-primary">404</p>
      <h1 className="mt-2 text-2xl font-semibold text-white">Page not found</h1>
      <p className="mt-2 text-sm text-slate-muted">
        This route has not been configured yet.
      </p>
      <Link
        to="/"
        className="mt-6 inline-flex items-center gap-2 rounded-full bg-gold-primary px-5 py-2.5 text-sm font-semibold text-midnight-bg transition hover:bg-amber-accent"
      >
        <ArrowLeft className="h-4 w-4" />
        <span>Back to setup home</span>
      </Link>
    </div>
  )
}
