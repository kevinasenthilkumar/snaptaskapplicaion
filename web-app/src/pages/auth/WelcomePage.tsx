import { Link } from 'react-router-dom'
import { ArrowRight, Sparkles } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { Button } from '@/components/ui'
import { ROUTES } from '@/utilities/navigation'

export function WelcomePage() {
  return (
    <div className="space-y-6">
      <div className="flex items-start justify-between gap-4">
        <div className="space-y-2">
          <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
            <Sparkles className="h-3.5 w-3.5" />
            Welcome to SnapTask
          </span>
          <h2 className="text-2xl font-semibold text-white">
            Save the moment. Not the clutter.
          </h2>
          <p className="text-sm leading-relaxed text-slate-muted">
            Sign in with your existing SnapTask account or create a new one to organize screenshots
            with AI across Android and Web.
          </p>
        </div>
        <PocketDollMascot size="md" mood="happy" className="hidden sm:inline-flex" />
      </div>

      <div className="space-y-3">
        <Link to={ROUTES.REGISTER} className="block">
          <Button
            variant="primary"
            size="lg"
            fullWidth
            rightIcon={<ArrowRight className="h-4 w-4" />}
          >
            Get started
          </Button>
        </Link>
        <Link to={ROUTES.LOGIN} className="block">
          <Button variant="secondary" size="lg" fullWidth>
            Sign in
          </Button>
        </Link>
      </div>

      <div className="border-t border-midnight-border pt-4 text-center">
        <Link
          to={ROUTES.DESIGN_SYSTEM}
          className="text-xs font-medium text-gold-primary hover:underline"
        >
          Inspect UI Design System & Responsive Layout →
        </Link>
      </div>
    </div>
  )
}
