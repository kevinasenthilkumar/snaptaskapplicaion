import { CheckCircle2, FolderTree, Layers, Sparkles, Wifi, WifiOff } from 'lucide-react'
import { StatusPill } from '@/components/StatusPill'
import { useApiHealth } from '@/hooks/useApiHealth'
import { ENV } from '@/utilities/env'

const ARCHITECTURE_MODULES = [
  'pages',
  'components',
  'layouts',
  'services',
  'hooks',
  'routes',
  'store',
  'types',
  'utilities',
] as const

export function HomePage() {
  const { status, loading } = useApiHealth()

  return (
    <div className="space-y-8">
      <section className="rounded-3xl border border-midnight-border bg-midnight-card p-8">
        <div className="flex flex-wrap items-center gap-3">
          <StatusPill
            tone="gold"
            icon={<Sparkles className="h-3.5 w-3.5" />}
            label="Project Setup Complete"
          />
          <StatusPill
            tone={status.reachable ? 'emerald' : 'slate'}
            icon={
              status.reachable ? (
                <Wifi className="h-3.5 w-3.5" />
              ) : (
                <WifiOff className="h-3.5 w-3.5" />
              )
            }
            label={loading ? 'Checking PHP API...' : status.message}
          />
        </div>

        <h1 className="mt-5 text-3xl font-semibold tracking-tight text-white sm:text-4xl">
          SnapTask Web Application Ready
        </h1>
        <p className="mt-3 max-w-2xl text-sm leading-relaxed text-slate-muted sm:text-base">
          React, Vite, TypeScript, Tailwind CSS, React Router DOM, Axios, and Lucide React are
          initialized and configured to connect to your PHP REST API at{' '}
          <code className="rounded bg-midnight-bg px-1.5 py-0.5 text-gold-primary">
            {ENV.API_BASE_URL}
          </code>
          .
        </p>
      </section>

      <section className="grid gap-4 sm:grid-cols-2">
        <div className="rounded-2xl border border-midnight-border bg-midnight-card p-6">
          <div className="flex items-center gap-2.5 text-sm font-semibold text-white">
            <FolderTree className="h-4 w-4 text-gold-primary" />
            <span>Scalable Folder Structure</span>
          </div>
          <ul className="mt-4 grid grid-cols-2 gap-2 text-xs text-slate-muted sm:grid-cols-3">
            {ARCHITECTURE_MODULES.map((folder) => (
              <li
                key={folder}
                className="flex items-center gap-1.5 rounded-lg border border-midnight-border bg-midnight-bg px-2.5 py-1.5"
              >
                <CheckCircle2 className="h-3.5 w-3.5 shrink-0 text-gold-primary" />
                <span>src/{folder}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="rounded-2xl border border-midnight-border bg-midnight-card p-6">
          <div className="flex items-center gap-2.5 text-sm font-semibold text-white">
            <Layers className="h-4 w-4 text-amber-accent" />
            <span>Environment Configuration</span>
          </div>
          <dl className="mt-4 space-y-2.5 text-xs">
            <div className="flex items-center justify-between rounded-lg border border-midnight-border bg-midnight-bg px-3 py-2">
              <dt className="text-slate-muted">VITE_APP_NAME</dt>
              <dd className="font-mono text-white">{ENV.APP_NAME}</dd>
            </div>
            <div className="flex items-center justify-between rounded-lg border border-midnight-border bg-midnight-bg px-3 py-2">
              <dt className="text-slate-muted">VITE_BACKEND_URL</dt>
              <dd className="font-mono text-white">{ENV.BACKEND_URL}</dd>
            </div>
            <div className="flex items-center justify-between rounded-lg border border-midnight-border bg-midnight-bg px-3 py-2">
              <dt className="text-slate-muted">VITE_API_BASE_URL</dt>
              <dd className="font-mono text-gold-primary">{ENV.API_BASE_URL}</dd>
            </div>
          </dl>
        </div>
      </section>
    </div>
  )
}
