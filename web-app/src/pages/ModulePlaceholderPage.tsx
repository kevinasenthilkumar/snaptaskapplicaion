import { Link } from 'react-router-dom'
import { Layers } from 'lucide-react'
import { Badge, Button, Card, SectionHeader } from '@/components/ui'
import { ROUTES } from '@/utilities/navigation'

export interface ModulePlaceholderPageProps {
  eyebrow: string
  title: string
  description: string
  endpointHint: string
}

export function ModulePlaceholderPage({
  eyebrow,
  title,
  description,
  endpointHint,
}: ModulePlaceholderPageProps) {
  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow={eyebrow}
        title={title}
        subtitle={description}
        action={<Badge tone="gold">Route Configured</Badge>}
      />

      <Card padding="lg" className="space-y-4">
        <div className="flex items-start gap-3.5">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-gold-primary/30 bg-gold-primary/10 text-gold-primary">
            <Layers className="h-5 w-5" />
          </div>
          <div className="space-y-1">
            <h2 className="text-sm font-semibold text-white">Ready for Feature Implementation</h2>
            <p className="text-xs leading-relaxed text-slate-muted">
              This route is wired inside the responsive{' '}
              <code className="text-white">AppShellLayout</code> and protected by{' '}
              <code className="text-white">ProtectedRoute</code>. Target API:{' '}
              <code className="text-gold-primary">{endpointHint}</code>
            </p>
          </div>
        </div>

        <div className="pt-2">
          <Link to={ROUTES.DESIGN_SYSTEM}>
            <Button variant="secondary" size="sm">
              Open Design System Showcase
            </Button>
          </Link>
        </div>
      </Card>
    </div>
  )
}
