import { cn } from '@/utilities/cn'

export function Skeleton({ className }: { className?: string }) {
  return (
    <div
      aria-hidden="true"
      className={cn('animate-pulse rounded-xl bg-midnight-elevated/90', className)}
    />
  )
}

export function SkeletonCard() {
  return (
    <div className="rounded-[20px] border border-midnight-border bg-midnight-card p-5 space-y-3">
      <div className="flex items-center justify-between">
        <Skeleton className="h-3.5 w-24" />
        <Skeleton className="h-9 w-9 rounded-xl" />
      </div>
      <Skeleton className="h-7 w-28" />
      <Skeleton className="h-3 w-36" />
    </div>
  )
}

export function SkeletonTable({ rows = 4 }: { rows?: number }) {
  return (
    <div className="rounded-[20px] border border-midnight-border bg-midnight-card p-5 space-y-3">
      <div className="grid grid-cols-4 gap-4 pb-2 border-b border-midnight-border">
        <Skeleton className="h-3.5 w-20" />
        <Skeleton className="h-3.5 w-24" />
        <Skeleton className="h-3.5 w-16" />
        <Skeleton className="h-3.5 w-14 ml-auto" />
      </div>
      {Array.from({ length: rows }).map((_, index) => (
        <div key={index} className="grid grid-cols-4 items-center gap-4 py-2">
          <Skeleton className="h-4 w-32" />
          <Skeleton className="h-5 w-20 rounded-full" />
          <Skeleton className="h-4 w-24" />
          <Skeleton className="h-8 w-16 ml-auto rounded-lg" />
        </div>
      ))}
    </div>
  )
}
