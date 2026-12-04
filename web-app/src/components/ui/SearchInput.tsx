import { Search, X } from 'lucide-react'
import { cn } from '@/utilities/cn'

export interface SearchInputProps {
  value: string
  onChange: (value: string) => void
  placeholder?: string
  shortcutHint?: string
  className?: string
  onSubmit?: () => void
}

export function SearchInput({
  value,
  onChange,
  placeholder = 'Search screenshots, OCR text, or categories...',
  shortcutHint,
  className,
  onSubmit,
}: SearchInputProps) {
  return (
    <div
      className={cn(
        'group relative flex h-11 items-center rounded-[14px] border border-midnight-border bg-midnight-card px-3.5 transition-colors focus-within:border-gold-primary focus-within:ring-2 focus-within:ring-gold-primary/20 hover:border-slate-dim',
        className
      )}
    >
      <Search className="mr-2.5 h-4 w-4 shrink-0 text-gold-primary" />
      <input
        type="search"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === 'Enter' && onSubmit) {
            e.preventDefault()
            onSubmit()
          }
        }}
        placeholder={placeholder}
        className="w-full bg-transparent text-sm text-white placeholder:text-slate-dim focus:outline-none [&::-webkit-search-cancel-button]:hidden"
      />
      {value ? (
        <button
          type="button"
          onClick={() => onChange('')}
          aria-label="Clear search"
          className="ml-2 rounded-md p-1 text-slate-muted transition-colors hover:bg-midnight-elevated hover:text-white cursor-pointer"
        >
          <X className="h-3.5 w-3.5" />
        </button>
      ) : shortcutHint ? (
        <kbd className="ml-2 hidden rounded-md border border-midnight-border bg-midnight-bg px-1.5 py-0.5 font-mono text-[10px] text-slate-dim sm:inline-block">
          {shortcutHint}
        </kbd>
      ) : null}
    </div>
  )
}
