import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { AlertCircle, ArrowLeft, Eye, EyeOff, Lock, Mail, Sparkles, User } from 'lucide-react'
import { Button, Input } from '@/components/ui'
import { useAuth } from '@/hooks/useAuth'
import { useToast } from '@/hooks/useToast'
import { POST_SIGNUP_FLAG_KEY } from '@/routes/RouteGuards'
import { ApiError } from '@/services'
import { ROUTES } from '@/utilities/navigation'
import { validateEmail, validateName, validatePassword } from '@/utilities/validation'

interface RegisterErrors {
  name?: string
  email?: string
  password?: string
  confirmPassword?: string
}

export function RegisterPage() {
  const { register } = useAuth()
  const { showToast } = useToast()
  const navigate = useNavigate()

  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirmPassword, setConfirmPassword] = useState('')
  const [showPassword, setShowPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<RegisterErrors>({})
  const [serverError, setServerError] = useState<string | null>(null)
  const [isSubmitting, setIsSubmitting] = useState(false)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setServerError(null)

    const nextErrors: RegisterErrors = {
      name: validateName(name),
      email: validateEmail(email),
      password: validatePassword(password),
      confirmPassword: !confirmPassword
        ? 'Please confirm your password.'
        : confirmPassword !== password
          ? 'Passwords do not match.'
          : undefined,
    }
    setFieldErrors(nextErrors)

    if (
      nextErrors.name ||
      nextErrors.email ||
      nextErrors.password ||
      nextErrors.confirmPassword
    ) {
      return
    }

    setIsSubmitting(true)
    sessionStorage.setItem(POST_SIGNUP_FLAG_KEY, '1')
    try {
      const user = await register({
        name: name.trim(),
        email: email.trim(),
        password,
      })
      showToast({
        tone: 'success',
        title: 'Account created',
        description: `Welcome to SnapTask, ${user.name}.`,
      })
      navigate(ROUTES.PROFILE_SETUP, { replace: true })
    } catch (error) {
      sessionStorage.removeItem(POST_SIGNUP_FLAG_KEY)
      if (error instanceof ApiError) {
        if (error.validationErrors) {
          setFieldErrors({
            name: error.validationErrors.name?.[0],
            email: error.validationErrors.email?.[0],
            password: error.validationErrors.password?.[0],
          })
        }
        setServerError(error.message)
      } else {
        setServerError('Registration failed. Please verify your details and try again.')
      }
    } finally {
      setIsSubmitting(false)
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-5">
      <div className="flex items-center justify-between">
        <span className="inline-flex items-center gap-1.5 text-[11px] font-semibold uppercase tracking-[0.14em] text-gold-primary">
          <Sparkles className="h-3.5 w-3.5" />
          Get Started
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
        <h2 className="text-2xl font-semibold text-white">Create your account.</h2>
        <p className="text-sm text-slate-muted">Let&apos;s get your screenshots working for you.</p>
      </div>

      <div className="space-y-3.5">
        <Input
          label="Full name"
          type="text"
          autoComplete="name"
          value={name}
          onChange={(e) => {
            setName(e.target.value)
            if (fieldErrors.name) setFieldErrors((prev) => ({ ...prev, name: undefined }))
          }}
          placeholder="Your full name"
          leftIcon={<User className="h-4 w-4" />}
          error={fieldErrors.name}
          disabled={isSubmitting}
        />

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
          autoComplete="new-password"
          value={password}
          onChange={(e) => {
            setPassword(e.target.value)
            if (fieldErrors.password) setFieldErrors((prev) => ({ ...prev, password: undefined }))
          }}
          placeholder="Minimum 8 characters"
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

        <Input
          label="Confirm password"
          type={showPassword ? 'text' : 'password'}
          autoComplete="new-password"
          value={confirmPassword}
          onChange={(e) => {
            setConfirmPassword(e.target.value)
            if (fieldErrors.confirmPassword) {
              setFieldErrors((prev) => ({ ...prev, confirmPassword: undefined }))
            }
          }}
          placeholder="Re-enter password"
          leftIcon={<Lock className="h-4 w-4" />}
          error={fieldErrors.confirmPassword}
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
        Create account
      </Button>

      <p className="text-center text-xs text-slate-muted">
        Already have an account?{' '}
        <Link to={ROUTES.LOGIN} className="font-semibold text-gold-primary hover:underline">
          Sign in
        </Link>
      </p>
    </form>
  )
}
