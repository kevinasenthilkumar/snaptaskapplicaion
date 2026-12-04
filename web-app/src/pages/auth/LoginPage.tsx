import { useState, type FormEvent } from 'react'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { AlertCircle, ArrowLeft, Eye, EyeOff, Lock, Mail, Sparkles } from 'lucide-react'
import { Button, Input } from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { useToast } from '@/hooks/useToast'
import { ApiError } from '@/services'
import { ROUTES } from '@/utilities/navigation'
import { validateEmail } from '@/utilities/validation'

export function LoginPage() {
  const { login } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()
  const location = useLocation()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<{ email?: string; password?: string }>({})
  const [serverError, setServerError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  const redirectTo =
    (location.state as { from?: { pathname?: string } } | null)?.from?.pathname || ROUTES.HOME

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setServerError(null)

    const nextErrors: { email?: string; password?: string } = {
      email: validateEmail(email),
      password: !password ? 'Please enter your password.' : undefined,
    }
    setFieldErrors(nextErrors)

    if (nextErrors.email || nextErrors.password) {
      return
    }

    setIsSubmitting(true)
    try {
      const user = await login({
        email: email.trim(),
        password,
      })
      showToast({
        tone: 'success',
        title: `Welcome back, ${user.name}`,
        description: 'Signed in to your SnapTask workspace.',
      })
      navigate(redirectTo, { replace: true })
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.validationErrors) {
          setFieldErrors({
            email: error.validationErrors.email?.[0],
            password: error.validationErrors.password?.[0],
          })
        }
        setServerError(error.message)
      } else {
        setServerError('Sign in failed. Please check your credentials and try again.')
      }
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-6">
      <div className="flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Sparkles className="h-3.5 w-3.5" />
          Welcome Back
        </span>
        <Link
          to={ROUTES.WELCOME}
          className="inline-flex items-center gap-1 text-xs text-slate-muted hover:text-white"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          <span>Back</span>
        </Link>
      </div>

      <div className="space-y-1.5">
        <h2 className="text-2xl font-semibold text-white">Sign in to SnapTask.</h2>
        <p className="text-sm text-slate-muted">Pick up right where you left off.</p>
      </div>

      <div className="space-y-4">
        <Input
          label="Email address"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => {
            setEmail(e.target.value)
            if (fieldErrors.email) setFieldErrors((prev) => ({ ...prev, email: undefined }))
          }}
          placeholder="you@example.com"
          leftIcon={<Mail className="h-4 w-4" />}
          error={fieldErrors.email}
          disabled={isSubmitting}
        />

        <Input
          label="Password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="current-password"
          value={password}
          onChange={(e) => {
            setPassword(e.target.value)
            if (fieldErrors.password) setFieldErrors((prev) => ({ ...prev, password: undefined }))
          }}
          placeholder="Enter your password"
          leftIcon={<Lock className="h-4 w-4" />}
          rightElement={
            <button
              type="button"
              onClick={() => setShowPassword((prev) => !prev)}
              aria-label={showPassword ? 'Hide password' : 'Show password'}
              className="rounded-lg p-1 text-slate-muted hover:text-white cursor-pointer"
            >
              {showPassword ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
            </button>
          }
          error={fieldErrors.password}
          disabled={isSubmitting}
        />
      </div>

      {serverError ? (
        <div
          role="alert"
          className="flex items-start gap-2.5 rounded-xl border border-danger/40 bg-danger/10 p-3 text-xs text-danger"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
          <span>{serverError}</span>
        </div>
      ) : null}

      <Button type="submit" variant="primary" size="lg" fullWidth isLoading={isSubmitting}>
        Sign in
      </Button>

      <p className="text-center text-xs text-slate-muted">
        Don&apos;t have an account?{' '}
        <Link to={ROUTES.REGISTER} className="font-semibold text-gold-primary hover:underline">
          Create one
        </Link>
      </p>
    </form>
  )
}
