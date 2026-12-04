import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  Bookmark,
  Heart,
  Plus,
  RefreshCw,
  ScanLine,
  Tag,
  Trash2,
  X,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  EmptyState,
  Input,
  Modal,
  SearchInput,
  SectionHeader,
  Select,
  SkeletonCard,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { useDebouncedValue } from '@/hooks/useDebouncedValue'
import { nonDatedItemService, normalizeApiError, screenshotService } from '@/services'
import type { NonDatedItem, NonDatedItemCategory, Screenshot } from '@/types/api'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

const NON_DATED_CATEGORIES: Array<{ value: Exclude<NonDatedItemCategory, 'General'>; label: string }> = [
  { value: 'recipe', label: 'Recipe' },
  { value: 'design', label: 'Design' },
  { value: 'shopping', label: 'Shopping' },
  { value: 'article', label: 'Article' },
  { value: 'reference', label: 'Reference' },
  { value: 'receipt', label: 'Receipt' },
  { value: 'idea', label: 'Idea' },
  { value: 'other', label: 'Other' },
]

export function NonDatedLibraryPage() {
  const { showToast } = useToast()

  const [items, setItems] = useState<NonDatedItem[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [selectedCategory, setSelectedCategory] = useState<string>('all')
  const [favoritesOnly, setFavoritesOnly] = useState(false)
  const [sortOrder, setSortOrder] = useState<'newest' | 'oldest'>('newest')
  const [searchQuery, setSearchQuery] = useState('')
  const debouncedQuery = useDebouncedValue(searchQuery, 300)
  const [reloadNonce, setReloadNonce] = useState(0)

  const [createOpen, setCreateOpen] = useState(false)
  const [availableShots, setAvailableShots] = useState<Screenshot[]>([])
  const [selectedShotId, setSelectedShotId] = useState('')
  const [newTitle, setNewTitle] = useState('')
  const [newCategory, setNewCategory] = useState<Exclude<NonDatedItemCategory, 'General'>>('idea')
  const [submitting, setSubmitting] = useState(false)

  const [tagTargetId, setTagTargetId] = useState<number | null>(null)
  const [tagName, setTagName] = useState('')
  const [deleteTarget, setDeleteTarget] = useState<NonDatedItem | null>(null)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    let active = true
    screenshotService
      .list({ page: 1, limit: 50 })
      .then((res) => {
        if (active) setAvailableShots(res.items ?? [])
      })
      .catch(() => {
        // Non-blocking for reference picker
      })
    return () => {
      active = false
    }
  }, [reloadNonce])

  useEffect(() => {
    let active = true
    const params = {
      category: selectedCategory === 'all' ? undefined : selectedCategory,
      is_favorite: favoritesOnly ? true : undefined,
      sort: sortOrder,
      limit: 100,
    }

    const request = debouncedQuery.trim()
      ? nonDatedItemService.search(debouncedQuery.trim())
      : nonDatedItemService.list(params)

    request
      .then((res) => {
        if (active) {
          setItems(Array.isArray(res) ? res : [])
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
  }, [selectedCategory, favoritesOnly, sortOrder, debouncedQuery, reloadNonce])

  function triggerReload() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleCreateSubmit(event: FormEvent) {
    event.preventDefault()
    const shotId = Number(selectedShotId || availableShots[0]?.id)
    if (!newTitle.trim() || !shotId) {
      showToast({
        tone: 'warning',
        title: 'Screenshot required',
        description: 'Scan a screenshot first to save a non-dated reference item.',
      })
      return
    }
    setSubmitting(true)
    try {
      const created = await nonDatedItemService.create({
        screenshot_id: shotId,
        title: newTitle.trim(),
        category: newCategory,
      })
      setItems((prev) => [created, ...prev])
      setCreateOpen(false)
      setNewTitle('')
      showToast({ tone: 'success', title: 'Vault item saved', description: created.title })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Failed to create item',
        description: normalizeApiError(error).message,
      })
    } finally {
      setSubmitting(false)
    }
  }

  async function handleToggleFavorite(item: NonDatedItem) {
    try {
      const updated = item.is_favorite
        ? await nonDatedItemService.removeFavorite(item.id)
        : await nonDatedItemService.addFavorite(item.id)
      setItems((prev) => prev.map((it) => (it.id === item.id ? updated : it)))
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Favorite update failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleAddTag(event: FormEvent) {
    event.preventDefault()
    if (!tagTargetId || !tagName.trim()) return
    try {
      const tag = await nonDatedItemService.addTag(tagTargetId, tagName.trim())
      setItems((prev) =>
        prev.map((it) => (it.id === tagTargetId ? { ...it, tags: [...(it.tags || []), tag] } : it))
      )
      setTagTargetId(null)
      setTagName('')
      showToast({ tone: 'success', title: 'Tag added', description: tag.name })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Unable to add tag',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleRemoveTag(itemId: number, tagId: number) {
    try {
      await nonDatedItemService.removeTag(itemId, tagId)
      setItems((prev) =>
        prev.map((it) =>
          it.id === itemId ? { ...it, tags: (it.tags || []).filter((t) => t.id !== tagId) } : it
        )
      )
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Unable to remove tag',
        description: normalizeApiError(error).message,
      })
    }
  }

  async function handleDeleteConfirm() {
    if (!deleteTarget) return
    setDeleting(true)
    try {
      await nonDatedItemService.remove(deleteTarget.id)
      setItems((prev) => prev.filter((it) => it.id !== deleteTarget.id))
      setDeleteTarget(null)
      showToast({ tone: 'info', title: 'Vault item deleted' })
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

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Reference Vault"
        title="Non-Dated Screenshots"
        subtitle="Recipes, design inspiration, shopping ideas, notes, and favorites stored cleanly without deadlines."
        action={
          <div className="flex flex-wrap items-center gap-3">
            <PocketDollMascot size="md" mood={items.length > 0 ? 'happy' : 'idle'} />
            <Link to={ROUTES.DATED_LIBRARY}>
              <Button variant="secondary" size="sm">
                Dated Library
              </Button>
            </Link>
            <Button
              variant="primary"
              size="md"
              leftIcon={<Plus className="h-4 w-4" />}
              onClick={() => setCreateOpen(true)}
            >
              Add Reference
            </Button>
          </div>
        }
      />

      {/* Category Filter Chips, Sort, Favorites & Search */}
      <div className="flex flex-col gap-3 rounded-[20px] border border-midnight-border bg-midnight-card p-4">
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setLoading(true)
              setSelectedCategory('all')
            }}
            className={cn(
              'rounded-full border px-3 py-1 text-xs font-medium transition-colors cursor-pointer',
              selectedCategory === 'all'
                ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:text-white'
            )}
          >
            All Categories
          </button>
          {NON_DATED_CATEGORIES.map((cat) => (
            <button
              key={cat.value}
              type="button"
              onClick={() => {
                setLoading(true)
                setSelectedCategory((prev) => (prev === cat.value ? 'all' : cat.value))
              }}
              className={cn(
                'rounded-full border px-3 py-1 text-xs font-medium transition-colors cursor-pointer',
                selectedCategory === cat.value
                  ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                  : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:text-white'
              )}
            >
              {cat.label}
            </button>
          ))}
        </div>

        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant={favoritesOnly ? 'primary' : 'secondary'}
              size="sm"
              leftIcon={<Heart className={cn('h-3.5 w-3.5', favoritesOnly && 'fill-current')} />}
              onClick={() => {
                setLoading(true)
                setFavoritesOnly((prev) => !prev)
              }}
            >
              Favorites Only
            </Button>
            <div className="w-40">
              <Select
                aria-label="Sort non-dated items"
                value={sortOrder}
                onChange={(e) => {
                  setLoading(true)
                  setSortOrder(e.target.value as 'newest' | 'oldest')
                }}
                options={[
                  { label: 'Newest first', value: 'newest' },
                  { label: 'Oldest first', value: 'oldest' },
                ]}
              />
            </div>
            <Button
              variant="ghost"
              size="sm"
              leftIcon={<RefreshCw className="h-3.5 w-3.5" />}
              onClick={triggerReload}
            >
              Refresh
            </Button>
          </div>

          <div className="w-full sm:max-w-xs">
            <SearchInput
              value={searchQuery}
              onChange={(val) => {
                setSearchQuery(val)
              }}
              placeholder="Search titles, recipes, tags..."
            />
          </div>
        </div>
      </div>

      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45">
          <div className="flex items-center justify-between gap-4">
            <div className="flex items-center gap-3 text-sm text-white">
              <AlertTriangle className="h-5 w-5 text-danger" />
              <span>{loadError}</span>
            </div>
            <Button variant="primary" size="sm" onClick={triggerReload}>
              Retry
            </Button>
          </div>
        </Card>
      ) : null}

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : items.length === 0 ? (
        <EmptyState
          icon={<Bookmark className="h-6 w-6" />}
          title="No non-dated items yet"
          description="Non-dated screenshots such as recipes, articles, design notes, and shopping lists appear here once scanned or added."
          action={
            <div className="flex flex-wrap justify-center gap-2.5">
              <Button variant="primary" size="md" onClick={() => setCreateOpen(true)}>
                Add Reference Item
              </Button>
              <Link to={ROUTES.SCAN}>
                <Button variant="secondary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
                  Scan My Screenshots
                </Button>
              </Link>
            </div>
          }
        />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {items.map((item) => (
            <Card key={item.id} padding="md" className="flex flex-col justify-between gap-4">
              <div className="space-y-3">
                {item.screenshot_id ? (
                  <Link to={`/non-dated/${item.id}`} className="block">
                    <ProtectedScreenshotThumb
                      screenshotId={item.screenshot_id}
                      alt={item.title}
                      className="h-40 w-full rounded-xl border border-midnight-border"
                    />
                  </Link>
                ) : null}

                <div className="flex items-start justify-between gap-2">
                  <CategoryBadge category={item.category || 'other'} />
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => handleToggleFavorite(item)}
                      aria-label={item.is_favorite ? 'Remove favorite' : 'Mark favorite'}
                      className={cn(
                        'rounded-lg p-1.5 transition-colors cursor-pointer',
                        item.is_favorite
                          ? 'text-gold-primary bg-gold-primary/15'
                          : 'text-slate-muted hover:text-white'
                      )}
                    >
                      <Heart className={cn('h-4 w-4', item.is_favorite && 'fill-current')} />
                    </button>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(item)}
                      aria-label="Delete item"
                      className="rounded-lg p-1.5 text-slate-muted transition-colors hover:text-danger cursor-pointer"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>

                <div>
                  <Link
                    to={`/non-dated/${item.id}`}
                    className="text-sm font-semibold text-white hover:text-gold-primary"
                  >
                    {item.title}
                  </Link>
                  {item.description || item.content_text ? (
                    <p className="mt-1 line-clamp-2 text-xs text-slate-muted">
                      {item.description || item.content_text}
                    </p>
                  ) : null}
                </div>

                <div className="flex flex-wrap items-center gap-1.5">
                  {(item.tags || []).map((tag) => (
                    <Badge key={tag.id} tone="slate" className="pr-1.5">
                      <span>{tag.name}</span>
                      <button
                        type="button"
                        onClick={() => handleRemoveTag(item.id, tag.id)}
                        aria-label={`Remove tag ${tag.name}`}
                        className="ml-1 text-slate-dim hover:text-white cursor-pointer"
                      >
                        <X className="h-3 w-3" />
                      </button>
                    </Badge>
                  ))}
                  <button
                    type="button"
                    onClick={() => setTagTargetId(item.id)}
                    className="inline-flex items-center gap-1 rounded-full border border-dashed border-midnight-border px-2.5 py-0.5 text-[11px] text-slate-muted hover:border-gold-primary/50 hover:text-gold-primary cursor-pointer"
                  >
                    <Tag className="h-3 w-3" />
                    <span>Add tag</span>
                  </button>
                </div>
              </div>

              <div className="flex items-center justify-between border-t border-midnight-border pt-3 text-xs">
                <span className="text-slate-dim">
                  {item.is_kept ? 'Protected (Kept)' : '7-day retention'}
                </span>
                <Link to={`/non-dated/${item.id}`} className="font-medium text-gold-primary hover:underline">
                  Inspect →
                </Link>
              </div>
            </Card>
          ))}
        </div>
      )}

      {/* Create Non-Dated Item Modal */}
      <Modal
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        title="Add Non-Dated Reference"
        description="Attach a recipe, article, idea, or wishlist note to a scanned screenshot."
      >
        {availableShots.length === 0 ? (
          <div className="space-y-4 text-sm text-slate-muted">
            <p>
              Reference items in SnapTask must link to an uploaded screenshot. Click Scan My
              Screenshots first to add one.
            </p>
            <div className="flex justify-end gap-2">
              <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
                Close
              </Button>
              <Link to={ROUTES.SCAN}>
                <Button variant="primary" leftIcon={<ScanLine className="h-4 w-4" />}>
                  Scan My Screenshots
                </Button>
              </Link>
            </div>
          </div>
        ) : (
          <form onSubmit={handleCreateSubmit} className="space-y-4">
            <Select
              label="Linked Screenshot"
              value={selectedShotId || String(availableShots[0]?.id ?? '')}
              onChange={(e) => setSelectedShotId(e.target.value)}
              options={availableShots.map((s) => ({
                label: s.extracted_title || s.file_name,
                value: String(s.id),
              }))}
            />
            <Input
              label="Title"
              value={newTitle}
              onChange={(e) => setNewTitle(e.target.value)}
              placeholder="e.g., Matcha tiramisu recipe"
              required
            />
            <Select
              label="Category"
              value={newCategory}
              onChange={(e) =>
                setNewCategory(e.target.value as Exclude<NonDatedItemCategory, 'General'>)
              }
              options={NON_DATED_CATEGORIES}
            />
            <div className="flex justify-end gap-2 pt-2">
              <Button type="button" variant="ghost" onClick={() => setCreateOpen(false)}>
                Cancel
              </Button>
              <Button type="submit" variant="primary" isLoading={submitting}>
                Save to Vault
              </Button>
            </div>
          </form>
        )}
      </Modal>

      {/* Add Tag Modal */}
      <Modal
        open={tagTargetId !== null}
        onClose={() => setTagTargetId(null)}
        title="Add Custom Tag"
        description="Group non-dated vault items by topic or project."
      >
        <form onSubmit={handleAddTag} className="space-y-4">
          <Input
            label="Tag Name"
            value={tagName}
            onChange={(e) => setTagName(e.target.value)}
            placeholder="e.g., weekend-cooking"
            required
          />
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setTagTargetId(null)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary">
              Add Tag
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleDeleteConfirm}
        title="Delete reference item?"
        description={`Remove "${deleteTarget?.title ?? ''}" from your Non-Dated Vault?`}
        confirmLabel="Delete"
        tone="danger"
        isLoading={deleting}
      />
    </div>
  )
}
