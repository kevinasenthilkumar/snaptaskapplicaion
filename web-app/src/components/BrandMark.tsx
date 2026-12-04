import { ScanLine } from 'lucide-react'
import { ENV } from '@/utilities/env'

export function BrandMark() {
  return (
    <div className="inline-flex items-center gap-2.5">
      <span className="flex h-9 w-9 items-center justify-center rounded-xl border border-gold-primary/30 bg-gold-primary/10 text-gold-primary">
        <ScanLine className="h-5 w-5" />
      </span>
      <span className="text-lg font-semibold tracking-tight text-gold-primary">
        {ENV.APP_NAME}
      </span>
    </div>
  )
}
