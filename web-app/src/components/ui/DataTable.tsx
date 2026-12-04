import { useMemo, useState, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown, Inbox } from 'lucide-react'
import { EmptyState } from '@/components/ui/EmptyState'
import { SkeletonTable } from '@/components/ui/Skeleton'
import { cn } from '@/utilities/cn'

export interface DataTableColumn<T> {
  key: string
  header: string
  align?: 'left' | 'right'
  sortValue?: (row: T) => string | number
  render: (row: T) => ReactNode
  mobileLabel?: string
}

export interface DataTableProps<T> {
  data: T[]
  columns: DataTableColumn<T>[]
  getRowKey: (row: T) => string | number
  onRowClick?: (row: T) => void
  isLoading?: boolean
  emptyTitle?: string
  emptyDescription?: string
  emptyAction?: ReactNode
  className?: string
}

export function DataTable<T>({
  data,
  columns,
  getRowKey,
  onRowClick,
  isLoading = false,
  emptyTitle = 'No records yet',
  emptyDescription = 'Items will appear here once they are created or uploaded.',
  emptyAction,
  className,
}: DataTableProps<T>) {
  const [sortState, setSortState] = useState<{ key: string; dir: 'asc' | 'desc' } | null>(null)

  const sortedData = useMemo(() => {
    if (!sortState) return data
    const column = columns.find((col) => col.key === sortState.key)
    if (!column?.sortValue) return data
    const getter = column.sortValue

    return [...data].sort((a, b) => {
      const av = getter(a)
      const bv = getter(b)
      if (av < bv) return sortState.dir === 'asc' ? -1 : 1
      if (av > bv) return sortState.dir === 'asc' ? 1 : -1
      return 0
    })
  }, [data, columns, sortState])

  if (isLoading) {
    return <SkeletonTable rows={4} />
  }

  if (sortedData.length === 0) {
    return (
      <EmptyState
        icon={<Inbox className="h-6 w-6" />}
        title={emptyTitle}
        description={emptyDescription}
        action={emptyAction}
      />
    )
  }

  function toggleSort(key: string) {
    setSortState((prev) => {
      if (!prev || prev.key !== key) return { key, dir: 'asc' }
      if (prev.dir === 'asc') return { key, dir: 'desc' }
      return null
    })
  }

  return (
    <div className={cn('space-y-3', className)}>
      {/* Desktop & Tablet Table View */}
      <div className="hidden overflow-x-auto rounded-[20px] border border-midnight-border bg-midnight-card md:block">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-midnight-border bg-midnight-secondary/70">
              {columns.map((column) => {
                const isSorted = sortState?.key === column.key
                return (
                  <th
                    key={column.key}
                    className={cn(
                      'px-5 py-3.5 text-xs font-semibold uppercase tracking-wider text-slate-muted',
                      column.align === 'right' && 'text-right'
                    )}
                  >
                    {column.sortValue ? (
                      <button
                        type="button"
                        onClick={() => toggleSort(column.key)}
                        className="inline-flex items-center gap-1.5 text-slate-muted transition-colors hover:text-white cursor-pointer"
                      >
                        <span>{column.header}</span>
                        {isSorted ? (
                          sortState.dir === 'asc' ? (
                            <ArrowUp className="h-3.5 w-3.5 text-gold-primary" />
                          ) : (
                            <ArrowDown className="h-3.5 w-3.5 text-gold-primary" />
                          )
                        ) : (
                          <ArrowUpDown className="h-3.5 w-3.5 opacity-60" />
                        )}
                      </button>
                    ) : (
                      column.header
                    )}
                  </th>
                )
              })}
            </tr>
          </thead>
          <tbody className="divide-y divide-midnight-border/70">
            {sortedData.map((row) => (
              <tr
                key={getRowKey(row)}
                onClick={onRowClick ? () => onRowClick(row) : undefined}
                className={cn(
                  'transition-colors hover:bg-midnight-elevated/60',
                  onRowClick && 'cursor-pointer'
                )}
              >
                {columns.map((column) => (
                  <td
                    key={column.key}
                    className={cn(
                      'px-5 py-3.5 text-white',
                      column.align === 'right' && 'text-right'
                    )}
                  >
                    {column.render(row)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Mobile Responsive Card Stack */}
      <div className="space-y-3 md:hidden">
        {sortedData.map((row) => (
          <div
            key={getRowKey(row)}
            onClick={onRowClick ? () => onRowClick(row) : undefined}
            className={cn(
              'rounded-[18px] border border-midnight-border bg-midnight-card p-4 space-y-2.5',
              onRowClick && 'cursor-pointer hover:border-gold-primary/40'
            )}
          >
            {columns.map((column) => (
              <div key={column.key} className="flex items-center justify-between gap-3 text-xs">
                <span className="font-medium text-slate-muted">
                  {column.mobileLabel ?? column.header}
                </span>
                <div className="text-right text-white">{column.render(row)}</div>
              </div>
            ))}
          </div>
        ))}
      </div>
    </div>
  )
}
