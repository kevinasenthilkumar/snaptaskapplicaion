import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { AlertTriangle, ArrowLeft, Heart, Tag, Trash2, X } from 'lucide-react'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  Input,
  SectionHeader,
  Select,
  SkeletonCard,
  Switch,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { nonDatedItemService, normalizeApiError, screenshotService } from '@/services'
import type { NonDatedItem, NonDatedItemCategory } from '@/types/api'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

export function NonDatedDetailPage() {
  const { id } = useParams<{ id: string }>()
  const navigate = useNavigate()
  const { showToast } = useToast()
  const itemId = Number(id)
  const isValidId = Number.isFinite(itemId) && itemId > 0

  const [item, setItem] = useState<NonDatedItem | null>(null)
  const [loading, setLoading] = useState(isValidId)
  const [loadError, setLoadError] = useState<string | null>(
    isValidId ? null : 'Invalid non-dated item ID.'
  )

  const [title, setTitle] = useState('')
  const [category, setCategory] = useState<Exclude<NonDatedItemCategory, 'General'>>('other')
  const [newTag, setNewTag] = useState('')
  const [saving, setSaving] = useState(false)
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    if (!isValidId) return

    let active = true
    nonDatedItemService
      .getById(itemId)
      .then((res) => {
        if (!active) return
        setItem(res)
        setTitle(res.title)
        const cat = res.category as Exclude<NonDatedItemCategory, 'General'>
        setCategory(cat || 'other')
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
  }, [itemId, isValidId])

  async function handleSave(event: FormEvent) {
    event.preventDefault()
    if (!item) return
    setSaving(true)
    try {
      const updated = await nonDatedItemService.update(item.id, {
        title: title.trim() || item.title,
        category,
      })
      setItem(updated)
      showToast({ tone: 'success', title: 'Vault item updated' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Save failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setSaving(false)
    }
  }

  async function handleToggleFavorite() {
    if (!item) return
    try {
      const updated = item.is_favorite
        ? await nonDatedItemService.removeFavorite(item.id)
        : await nonDatedItemService.addFavorite(item.id)
      setItem(updated)
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Favorite failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleToggleKeep(kept: boolean) {
    if (!item?.screenshot_id) return
    try {
      await screenshotService.update(item.screenshot_id, { is_kept: kept })
      setItem({ ...item, is_kept: kept })
      showToast({ tone: 'success', title: kept ? 'Protected (Kept)' : 'Protection removed' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Keep update failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleAddTag(event: FormEvent) {
    event.preventDefault()
    if (!item || !newTag.trim()) return
    try {
      const created = await nonDatedItemService.addTag(item.id, newTag.trim())
      setItem({ ...item, tags: [...(item.tags || []), created] })
      setNewTag('')
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Tag creation failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleRemoveTag(tagId: number) {
    if (!item) return
    try {
      await nonDatedItemService.removeTag(item.id, tagId)
      setItem({ ...item, tags: (item.tags || []).filter((t) => t.id !== tagId) })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Tag removal failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleDelete() {
    if (!item) return
    setDeleting(true)
    try {
      await nonDatedItemService.remove(item.id)
      showToast({ tone: 'info', title: 'Vault item deleted' })
      navigate(ROUTES.NON_DATED_LIBRARY, { replace: true })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Delete failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setDeleting(false)
    }
  }

  if (loading) {
    return (
      <div className="space-y-4">
        <SkeletonCard />
        <SkeletonCard />
      </div>
    )
  }

  if (loadError || !item) {
    return (
      <EmptyState
        icon={<AlertTriangle className="h-6 w-6 text-danger" />}
        title="Vault item unavailable"
        description={loadError || 'This item could not be found.'}
        action={
          <Link to={ROUTES.NON_DATED_LIBRARY}>
            <Button variant="primary" size="md">
              Back to Vault
            </Button>
          </Link>
        }
      />
    )
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link
          to={ROUTES.NON_DATED_LIBRARY}
          className="inline-flex items-center gap-2 text-xs font-medium text-slate-muted hover:text-white"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Non-Dated Vault</span>
        </Link>

        <div className="flex items-center gap-2">
          <Button
            variant={item.is_favorite ? 'primary' : 'secondary'}
            size="sm"
            leftIcon={<Heart className={cn('h-3.5 w-3.5', item.is_favorite && 'fill-current')} />}
            onClick={handleToggleFavorite}
          >
            {item.is_favorite ? 'Favorited' : 'Favorite'}
          </Button>
          <Button
            variant="danger"
            size="sm"
            leftIcon={<Trash2 className="h-3.5 w-3.5" />}
            onClick={() => setConfirmDeleteOpen(true)}
          >
            Delete
          </Button>
        </div>
      </div>

      <div className="grid gap-6 lg:grid-cols-12">
        {item.screenshot_id ? (
          <Card padding="md" className="lg:col-span-5">
            <ProtectedScreenshotThumb
              screenshotId={item.screenshot_id}
              alt={item.title}
              className="w-full max-h-[420px] rounded-2xl border border-midnight-border object-contain bg-midnight-bg"
            />
          </Card>
        ) : null}

        <div className={cn('space-y-6', item.screenshot_id ? 'lg:col-span-7' : 'lg:col-span-12')}>
          <Card padding="lg" className="space-y-4">
            <SectionHeader
              eyebrow="Vault Item"
              title={item.title}
              action={<CategoryBadge category={item.category || 'other'} />}
            />

            {item.screenshot_id ? (
              <div className="flex items-center justify-between rounded-2xl border border-midnight-border bg-midnight-secondary px-4 py-3">
                <div>
                  <p className="text-sm font-medium text-white">Keep &amp; Protect Screenshot</p>
                  <p className="text-xs text-slate-muted">Prevent 7-day automatic cleanup recommendations.</p>
                </div>
                <Switch checked={item.is_kept} onChange={handleToggleKeep} />
              </div>
            ) : null}

            <form onSubmit={handleSave} className="space-y-4">
              <Input label="Title" value={title} onChange={(e) => setTitle(e.target.value)} required />
              <Select
                label="Category"
                value={category}
                onChange={(e) => setCategory(e.target.value as Exclude<NonDatedItemCategory, 'General'>)}
                options={[
                  { label: 'Recipe', value: 'recipe' },
                  { label: 'Design', value: 'design' },
                  { label: 'Shopping', value: 'shopping' },
                  { label: 'Article', value: 'article' },
                  { label: 'Reference', value: 'reference' },
                  { label: 'Receipt', value: 'receipt' },
                  { label: 'Idea', value: 'idea' },
                  { label: 'Other', value: 'other' },
                ]}
              />
              <div className="flex justify-end">
                <Button type="submit" variant="primary" size="md" isLoading={saving}>
                  Save Changes
                </Button>
              </div>
            </form>
          </Card>

          <Card padding="lg" className="space-y-3">
            <h2 className="text-sm font-semibold text-white">Tags</h2>
            <div className="flex flex-wrap gap-2">
              {(item.tags || []).map((t) => (
                <Badge key={t.id} tone="gold" icon={<Tag className="h-3 w-3" />}>
                  <span>{t.name}</span>
                  <button
                    type="button"
                    onClick={() => handleRemoveTag(t.id)}
                    aria-label={`Remove ${t.name}`}
                    className="ml-1 hover:text-white cursor-pointer"
                  >
                    <X className="h-3 w-3" />
                  </button>
                </Badge>
              ))}
            </div>
            <form onSubmit={handleAddTag} className="flex gap-2">
              <Input
                value={newTag}
                onChange={(e) => setNewTag(e.target.value)}
                placeholder="Add new tag..."
              />
              <Button type="submit" variant="secondary" size="md">
                Add
              </Button>
            </form>
          </Card>
        </div>
      </div>

      <ConfirmDialog
        open={confirmDeleteOpen}
        onClose={() => setConfirmDeleteOpen(false)}
        onConfirm={handleDelete}
        title="Delete non-dated item?"
        description="This permanently removes the non-dated vault record."
        confirmLabel="Delete"
        tone="danger"
        isLoading={deleting}
      />
    </div>
  )
}
