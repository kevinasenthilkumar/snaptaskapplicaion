import { Link } from 'react-router-dom'
import { ArrowRight, Lock, Sparkles, UserPlus } from 'lucide-react'
import { Button, Input } from '@/components/ui'
import { ROUTES } from '@/utilities/navigation'

export function WelcomePage() {
  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Sparkles className="h-3.5 w-3.5" />
          Welcome to SnapTask
        </span>
        <h2 className="text-2xl font-semibold text-white">Organize every screenshot effortlessly.</h2>
        <p className="text-sm text-slate-muted">
          Sign in to sync your organized screenshots, reminders, and daily cleanup streaks, or open
          the Design System showcase while authentication pages are built next.
        </p>
      </div>

      <div className="space-y-3">
        <Link to={ROUTES.REGISTER} className="block">
          <Button variant="primary" size="lg" fullWidth rightIcon={<ArrowRight className="h-4 w-4" />}>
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

export function LoginPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1.5">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Lock className="h-3.5 w-3.5" />
          Welcome Back
        </span>
        <h2 className="text-2xl font-semibold text-white">Sign in to your account</h2>
        <p className="text-sm text-slate-muted">
          Shell ready for PHP <code className="text-gold-primary">/api/v1/auth/login</code> integration.
        </p>
      </div>

      <div className="space-y-4">
        <Input label="Email address" type="email" placeholder="you@example.com" disabled />
        <Input label="Password" type="password" placeholder="••••••••" disabled />
        <Button variant="primary" size="lg" fullWidth disabled>
          Sign in (Next Phase)
        </Button>
      </div>

      <p className="text-center text-xs text-slate-muted">
        New to SnapTask?{' '}
        <Link to={ROUTES.REGISTER} className="font-semibold text-gold-primary hover:underline">
          Create account
        </Link>
      </p>
    </div>
  )
}

export function RegisterPage() {
  return (
    <div className="space-y-6">
      <div className="space-y-1.5">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <UserPlus className="h-3.5 w-3.5" />
          Get Started
        </span>
        <h2 className="text-2xl font-semibold text-white">Create your account</h2>
        <p className="text-sm text-slate-muted">
          Shell ready for PHP <code className="text-gold-primary">/api/v1/auth/register</code> integration.
        </p>
      </div>

      <div className="space-y-4">
        <Input label="Full name" placeholder="Your name" disabled />
        <Input label="Email address" type="email" placeholder="you@example.com" disabled />
        <Input label="Password" type="password" placeholder="Minimum 8 characters" disabled />
        <Button variant="primary" size="lg" fullWidth disabled>
          Create account (Next Phase)
        </Button>
      </div>

      <p className="text-center text-xs text-slate-muted">
        Already have an account?{' '}
        <Link to={ROUTES.LOGIN} className="font-semibold text-gold-primary hover:underline">
          Sign in
        </Link>
      </p>
    </div>
  )
}
