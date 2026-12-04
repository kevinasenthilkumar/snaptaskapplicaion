export const EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

export const AVATAR_COLORS = [
  { hex: '#FAB818', label: 'Golden Yellow', darkText: true },
  { hex: '#FF941A', label: 'Amber Orange', darkText: true },
  { hex: '#34D399', label: 'Mint Green', darkText: true },
  { hex: '#38BDF8', label: 'Sky Blue', darkText: true },
  { hex: '#A78BFA', label: 'Soft Violet', darkText: false },
] as const

export function validateEmail(email: string): string | undefined {
  const trimmed = email.trim()
  if (!trimmed) return 'Please enter your email address.'
  if (trimmed.length > 255) return 'Email address cannot exceed 255 characters.'
  if (!EMAIL_REGEX.test(trimmed)) return 'Please enter a valid email address (e.g. user@example.com).'
  return undefined
}

export function validateName(name: string): string | undefined {
  const trimmed = name.trim()
  if (!trimmed) return 'Please enter your name.'
  if (trimmed.length < 2) return 'Name must be at least 2 characters.'
  if (trimmed.length > 120) return 'Name cannot exceed 120 characters.'
  return undefined
}

export function validatePassword(password: string, fieldLabel = 'Password'): string | undefined {
  if (!password) return `Please enter your ${fieldLabel.toLowerCase()}.`
  if (password.length < 8) return `${fieldLabel} must be at least 8 characters.`
  if (password.length > 100) return `${fieldLabel} cannot exceed 100 characters.`
  return undefined
}

export function resolveAvatarColor(avatarUrl?: string | null): string {
  if (avatarUrl && /^#[0-9A-Fa-f]{6}$/.test(avatarUrl)) {
    return avatarUrl
  }
  return AVATAR_COLORS[0].hex
}

export function isAvatarImageUrl(avatarUrl?: string | null): boolean {
  return Boolean(avatarUrl && (/^https?:\/\//i.test(avatarUrl) || avatarUrl.startsWith('/')))
}
