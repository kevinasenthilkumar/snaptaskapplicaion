import { useState } from 'react'
import { cn } from '@/utilities/cn'

export interface PocketDollMascotProps {
  size?: 'sm' | 'md' | 'lg'
  mood?: 'idle' | 'happy' | 'curious'
  showShadow?: boolean
  className?: string
  label?: string
}

const SIZE_CLASSES: Record<NonNullable<PocketDollMascotProps['size']>, string> = {
  sm: 'h-9 w-8',
  md: 'h-14 w-12',
  lg: 'h-24 w-20',
}

/**
 * Interactive SnapTask mascot ("Pocket Doll") with smooth lightweight CSS hop/bounce
 * idle motion and a joyful spring jump + wiggle when clicked.
 */
export function PocketDollMascot({
  size = 'md',
  mood = 'idle',
  showShadow = true,
  className,
  label = 'SnapTask mascot — click to make it jump',
}: PocketDollMascotProps) {
  const [jumping, setJumping] = useState(false)

  function handleHopClick() {
    if (jumping) return
    setJumping(true)
    window.setTimeout(() => setJumping(false), 640)
  }

  return (
    <button
      type="button"
      onClick={handleHopClick}
      aria-label={label}
      title="Boop! Click to bounce"
      className={cn(
        'group relative inline-flex shrink-0 flex-col items-center justify-end select-none focus:outline-none focus-visible:ring-2 focus-visible:ring-gold-primary/70 rounded-2xl cursor-pointer',
        className
      )}
    >
      <div
        className={cn(
          'relative transition-transform',
          jumping ? 'animate-snap-doll-jump' : 'animate-snap-doll-hop'
        )}
      >
        <svg
          viewBox="0 0 80 96"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
          className={cn(SIZE_CLASSES[size], 'drop-shadow-[0_6px_12px_rgba(250,184,24,0.22)]')}
          aria-hidden="true"
        >
          {/* Antenna / sparkle bobble */}
          <path
            d="M40 16V8"
            stroke="#FAB818"
            strokeWidth="3.5"
            strokeLinecap="round"
          />
          <circle cx="40" cy="6" r="4.5" fill="#FFD466" />

          {/* Side ears */}
          <rect x="11" y="34" width="8" height="16" rx="4" fill="#E5A100" />
          <rect x="61" y="34" width="8" height="16" rx="4" fill="#E5A100" />

          {/* Pocket Doll Hood / Head */}
          <rect
            x="16"
            y="18"
            width="48"
            height="42"
            rx="18"
            fill="#FAB818"
          />

          {/* Face visor */}
          <rect
            x="22"
            y="25"
            width="36"
            height="26"
            rx="12"
            fill="#10131C"
          />

          {/* Expressive Eyes */}
          {mood === 'happy' || jumping ? (
            <>
              <path
                d="M29 37C30.5 34 33.5 34 35 37"
                stroke="#FFD466"
                strokeWidth="2.8"
                strokeLinecap="round"
              />
              <path
                d="M45 37C46.5 34 49.5 34 51 37"
                stroke="#FFD466"
                strokeWidth="2.8"
                strokeLinecap="round"
              />
            </>
          ) : (
            <>
              <circle cx="32" cy="36" r="3.2" fill="#FFD466" />
              <circle cx="48" cy="36" r="3.2" fill="#FFD466" />
              <circle cx="33" cy="35" r="1" fill="#FFFFFF" />
              <circle cx="49" cy="35" r="1" fill="#FFFFFF" />
            </>
          )}

          {/* Rosy cheeks + smile */}
          <circle cx="27.5" cy="41.5" r="2.2" fill="#FF941A" fillOpacity="0.65" />
          <circle cx="52.5" cy="41.5" r="2.2" fill="#FF941A" fillOpacity="0.65" />
          <path
            d={mood === 'curious' ? 'M37 42.5H43' : 'M35.5 41.5C37 44.5 43 44.5 44.5 41.5'}
            stroke="#FFD466"
            strokeWidth="2.4"
            strokeLinecap="round"
          />

          {/* Arms */}
          <rect
            x="14"
            y="60"
            width="9"
            height="15"
            rx="4.5"
            transform="rotate(14 14 60)"
            fill="#FFD466"
          />
          <rect
            x="58"
            y="62"
            width="9"
            height="15"
            rx="4.5"
            transform="rotate(-14 58 62)"
            fill="#FFD466"
          />

          {/* Pocket Body */}
          <rect
            x="22"
            y="57"
            width="36"
            height="25"
            rx="12"
            fill="#E5A100"
          />
          {/* Front pocket emblem */}
          <path
            d="M31 66H49V71C49 75.4183 45.4183 79 41 79H39C34.5817 79 31 75.4183 31 71V66Z"
            fill="#151924"
          />
          <circle cx="40" cy="72" r="2.5" fill="#FAB818" />

          {/* Little bouncy feet */}
          <rect x="27" y="81" width="9" height="8" rx="4.5" fill="#FAB818" />
          <rect x="44" y="81" width="9" height="8" rx="4.5" fill="#FAB818" />
        </svg>
      </div>

      {showShadow ? (
        <span
          aria-hidden="true"
          className="animate-snap-doll-shadow mt-0.5 block h-1.5 w-8 rounded-full bg-gold-primary/40 blur-[1px]"
        />
      ) : null}
    </button>
  )
}
