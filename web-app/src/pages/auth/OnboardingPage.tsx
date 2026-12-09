import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ArrowRight, Bookmark, CalendarClock, Sparkles, UploadCloud } from 'lucide-react'
import { Button, InfoNote } from '@/components/ui'
import { POST_SIGNUP_FLAG_KEY } from '@/routes/RouteGuards'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

const ONBOARDING_STEPS = [
  {
    eyebrow: '01 · AI Sorting',
    title: '10 smart categories, sorted automatically.',
    description:
      'Tickets, travel passes, bills, receipts, shopping, recipes, study notes, chats, and maps are classified automatically by SnapTask AI.',
    icon: CalendarClock,
    note: 'You can move any photo between folders anytime — and SnapTask learns from your corrections.',
  },
  {
    eyebrow: '02 · Keep & Protect',
    title: 'Your important memories stay safe.',
    description:
      'Favorite or mark important photos as Kept so cleanup rules never touch them. Everything else uses a 30-day Recently Deleted safety net.',
    icon: Bookmark,
    note: 'Both Android and Web share your MySQL account, settings, and streaks while keeping photos strictly on-device.',
  },
  {
    eyebrow: '03 · Local Folder Scanner',
    title: 'Select a folder from your device anytime.',
    description:
      'Choose a local folder or select PNG, JPEG, or WebP photos in the scanner to run 100% client-side OCR, date extraction, and AI sorting right in your browser.',
    icon: UploadCloud,
    note: 'Ready to enter your workspace or select your first folder.',
  },
] as const

export function OnboardingPage() {
  const navigate = useNavigate()
  const [stepIndex, setStepIndex] = useState(0)

  const currentStep = ONBOARDING_STEPS[stepIndex]
  const Icon = currentStep.icon
  const isLast = stepIndex === ONBOARDING_STEPS.length - 1

  function completeOnboarding() {
    sessionStorage.removeItem(POST_SIGNUP_FLAG_KEY)
    navigate(ROUTES.HOME, { replace: true })
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Sparkles className="h-3.5 w-3.5" />
          {currentStep.eyebrow}
        </span>
        <button
          type="button"
          onClick={completeOnboarding}
          className="text-xs font-medium text-slate-muted hover:text-white cursor-pointer"
        >
          Skip tour
        </button>
      </div>

      {/* Step Dots */}
      <div className="flex gap-2">
        {ONBOARDING_STEPS.map((step, index) => (
          <div
            key={step.eyebrow}
            className={cn(
              'h-1.5 flex-1 rounded-full transition-colors',
              index <= stepIndex ? 'bg-gold-primary' : 'bg-midnight-border'
            )}
          />
        ))}
      </div>

      <div className="space-y-3">
        <div className="flex h-12 w-12 items-center justify-center rounded-2xl border border-gold-primary/30 bg-gold-primary/15 text-gold-primary">
          <Icon className="h-6 w-6" />
        </div>
        <h2 className="text-2xl font-semibold text-white">{currentStep.title}</h2>
        <p className="text-sm leading-relaxed text-slate-muted">{currentStep.description}</p>
      </div>

      <InfoNote>{currentStep.note}</InfoNote>

      <div className="flex items-center gap-3">
        {stepIndex > 0 ? (
          <Button
            variant="secondary"
            size="lg"
            onClick={() => setStepIndex((prev) => prev - 1)}
          >
            Back
          </Button>
        ) : null}

        <Button
          variant="primary"
          size="lg"
          fullWidth
          rightIcon={<ArrowRight className="h-4 w-4" />}
          onClick={() => {
            if (isLast) {
              completeOnboarding()
            } else {
              setStepIndex((prev) => prev + 1)
            }
          }}
        >
          {isLast ? 'Go to Dashboard' : 'Continue'}
        </Button>
      </div>
    </div>
  )
}
