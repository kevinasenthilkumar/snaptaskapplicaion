import { Link, Outlet } from 'react-router-dom'
import { Palette, ScanLine, ShieldCheck, Sparkles } from 'lucide-react'
import { BrandMark } from '@/components/BrandMark'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ROUTES } from '@/utilities/navigation'

const HIGHLIGHTS = [
  {
    icon: Sparkles,
    title: 'AI Categorization & OCR',
    detail: 'Automatically classifies receipts, tickets, bills, travel, and notes.',
  },
  {
    icon: ScanLine,
    title: 'Smart Date & Task Extraction',
    detail: 'Turns event dates, deadlines, and due amounts into timely reminders.',
  },
  {
    icon: ShieldCheck,
    title: 'Safe Two-Stage Cleanup',
    detail: 'Review recommendations before moving files to a 30-day recovery vault.',
  },
] as const

export function AuthLayout() {
  return (
    <div className="flex min-h-screen flex-col bg-midnight-bg text-white">
      <header className="border-b border-midnight-border/70 bg-midnight-secondary/60 backdrop-blur">
        <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-6">
          <Link to={ROUTES.WELCOME}>
            <BrandMark />
          </Link>
          <Link
            to={ROUTES.DESIGN_SYSTEM}
            className="inline-flex items-center gap-1.5 rounded-xl border border-midnight-border bg-midnight-card px-3 py-1.5 text-xs font-medium text-slate-muted transition-colors hover:border-gold-primary/40 hover:text-gold-primary"
          >
            <Palette className="h-3.5 w-3.5" />
            <span>Design System</span>
          </Link>
        </div>
      </header>

      <main className="mx-auto grid w-full max-w-6xl flex-1 items-center gap-10 px-6 py-10 lg:grid-cols-12">
        {/* Editorial Brand Showcase (Desktop Split Pane) */}
        <section className="hidden space-y-6 lg:col-span-6 lg:block">
          <div className="flex items-center gap-4">
            <PocketDollMascot size="lg" mood="happy" />
            <div className="space-y-2">
              <div className="inline-flex items-center gap-2 rounded-full border border-gold-primary/30 bg-gold-primary/10 px-3.5 py-1 text-xs font-semibold tracking-wide text-gold-primary">
                <Sparkles className="h-3.5 w-3.5" />
                <span>SMART SCREENSHOT MANAGER</span>
              </div>
              <p className="text-xs text-slate-dim">
                Tap the Pocket Doll to make it jump!
              </p>
            </div>
          </div>

          <h1 className="text-4xl leading-tight font-semibold tracking-tight text-white xl:text-5xl">
            Save the moment.
            <br />
            <span className="text-gold-primary">Not the clutter.</span>
          </h1>

          <p className="max-w-lg text-base leading-relaxed text-slate-muted">
            Meet SnapTask. Your screenshots, neatly organized by AI and ready for what&apos;s next —
            synced seamlessly across Android and Web.
          </p>

          <div className="space-y-3 pt-2">
            {HIGHLIGHTS.map((item) => {
              const Icon = item.icon
              return (
                <div
                  key={item.title}
                  className="flex items-start gap-3.5 rounded-2xl border border-midnight-border bg-midnight-card/80 p-4"
                >
                  <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-gold-primary/25 bg-gold-primary/10 text-gold-primary">
                    <Icon className="h-4.5 w-4.5" />
                  </div>
                  <div>
                    <h2 className="text-sm font-semibold text-white">{item.title}</h2>
                    <p className="mt-0.5 text-xs text-slate-muted">{item.detail}</p>
                  </div>
                </div>
              )
            })}
          </div>
        </section>

        {/* Auth / Onboarding Focused Card Column */}
        <section className="mx-auto w-full max-w-md lg:col-span-6">
          <div className="mb-3 flex justify-center lg:hidden">
            <PocketDollMascot size="md" mood="happy" />
          </div>
          <div className="animate-snap-fade-up rounded-[24px] border border-midnight-border bg-midnight-card p-6 sm:p-8 shadow-xl">
            <Outlet />
          </div>
          <p className="mt-4 text-center text-xs text-slate-dim">
            Your memories stay yours. You stay in control.
          </p>
        </section>
      </main>
    </div>
  )
}
