import { useEffect, useState } from 'react'
import { AlertTriangle, Bell, Check, CheckCheck, RefreshCw, Trash2 } from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { Badge, Button, Card, EmptyState, SectionHeader, SkeletonTable } from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, notificationService } from '@/services'
import type { NotificationItem } from '@/types/api'

export function NotificationsPage() {
  const { showToast } = useToast()

  const [notifications, setNotifications] = useState<NotificationItem[]>([])
  const [unreadCount, setUnreadCount] = useState(0)
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    notificationService
      .list(unreadOnly, 50)
      .then((res) => {
        if (active) {
          setNotifications(res.notifications ?? [])
          setUnreadCount(res.unread_count ?? 0)
          setLoadError(null)
        }
      })
      .catch((error) => {
        if (active) setLoadError(normalizeApiError(error).message)
      })
      .finally(() => {
        if (active) setLoading(false)
      })

    return () => {
      active = false
    }
  }, [unreadOnly, reloadNonce])

  function reload() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleMarkRead(id: number) {
    try {
      await notificationService.markRead(id)
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, is_read: true } : n))
      )
      setUnreadCount((c) => Math.max(0, c - 1))
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Failed to mark as read',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleMarkAllRead() {
    try {
      await notificationService.markAllRead()
      setNotifications((prev) => prev.map((n) => ({ ...n, is_read: true })))
      setUnreadCount(0)
      showToast({ tone: 'success', title: 'All notifications marked read' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Action failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleDelete(id: number) {
    try {
      await notificationService.remove(id)
      setNotifications((prev) => prev.filter((n) => n.id !== id))
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Delete failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Inbox"
        title="Notifications"
        subtitle="Categorization alerts, upcoming expiration reminders, and cleanup summaries."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={unreadCount > 0 ? 'curious' : 'idle'} />
            <Button
              variant={unreadOnly ? 'primary' : 'secondary'}
              size="sm"
              onClick={() => {
                setLoading(true)
                setUnreadOnly((v) => !v)
              }}
            >
              Unread Only ({unreadCount})
            </Button>
            <Button
              variant="secondary"
              size="sm"
              leftIcon={<CheckCheck className="h-3.5 w-3.5" />}
              onClick={handleMarkAllRead}
              disabled={unreadCount === 0}
            >
              Mark All Read
            </Button>
            <Button
              variant="ghost"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={reload}
            >
              Refresh
            </Button>
          </div>
        }
      />

      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45">
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-3 text-sm text-white">
              <AlertTriangle className="h-5 w-5 text-danger" />
              <span>{loadError}</span>
            </div>
            <Button variant="primary" size="sm" onClick={reload}>
              Retry
            </Button>
          </div>
        </Card>
      ) : null}

      {loading ? (
        <SkeletonTable rows={4} />
      ) : notifications.length === 0 ? (
        <EmptyState
          icon={<Bell className="h-6 w-6" />}
          title="You're all caught up"
          description={
            unreadOnly
              ? 'No unread notifications right now.'
              : 'Notifications for upcoming deadlines and cleanup summaries will appear here.'
          }
        />
      ) : (
        <div className="space-y-3">
          {notifications.map((item) => (
            <Card
              key={item.id}
              padding="md"
              className={
                !item.is_read
                  ? 'border-gold-primary/40 bg-midnight-elevated/80'
                  : 'border-midnight-border'
              }
            >
              <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
                <div className="space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <Badge tone={item.is_read ? 'slate' : 'gold'}>
                      {item.is_read ? 'Read' : 'Unread'}
                    </Badge>
                    <span className="text-[11px] uppercase tracking-wider text-slate-dim">
                      {item.type}
                    </span>
                  </div>
                  <p className="text-sm font-semibold text-white">{item.title}</p>
                  <p className="text-xs leading-relaxed text-slate-muted">{item.body}</p>
                  {item.created_at ? (
                    <p className="text-[11px] text-slate-dim">{item.created_at}</p>
                  ) : null}
                </div>

                <div className="flex shrink-0 items-center gap-2">
                  {!item.is_read ? (
                    <Button
                      variant="secondary"
                      size="sm"
                      leftIcon={<Check className="h-3.5 w-3.5" />}
                      onClick={() => handleMarkRead(item.id)}
                    >
                      Mark Read
                    </Button>
                  ) : null}
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => handleDelete(item.id)}
                    aria-label="Delete notification"
                  >
                    <Trash2 className="h-4 w-4 text-danger" />
                  </Button>
                </div>
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  )
}
