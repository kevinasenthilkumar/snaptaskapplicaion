import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { AlertTriangle, ArrowLeft, Pencil, Plus, Trash2 } from 'lucide-react'
import {
  Badge,
  Button,
  Card,
  ConfirmDialog,
  DataTable,
  Input,
  Modal,
  SectionHeader,
  Select,
  SkeletonTable,
  Switch,
  type DataTableColumn,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { normalizeApiError, settingsService } from '@/services'
import type { CleanupRule, CleanupRuleItemType } from '@/types/api'
import { ROUTES } from '@/utilities/navigation'

export function CleanupRulesPage() {
  const { showToast } = useToast()

  const [rules, setRules] = useState<CleanupRule[]>([])
  const [protectKept, setProtectKept] = useState(true)
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [reloadNonce, setReloadNonce] = useState(0)

  const [modalOpen, setModalOpen] = useState(false)
  const [editingRule, setEditingRule] = useState<CleanupRule | null>(null)
  const [ruleName, setRuleName] = useState('')
  const [itemType, setItemType] = useState<CleanupRuleItemType>('dated')
  const [retentionDays, setRetentionDays] = useState('7')
  const [notifyDaysBefore, setNotifyDaysBefore] = useState('1')
  const [saving, setSaving] = useState(false)

  const [deleteTarget, setDeleteTarget] = useState<CleanupRule | null>(null)
  const [deleting, setDeleting] = useState(false)

  useEffect(() => {
    let active = true
    Promise.all([settingsService.getCleanupRules(), settingsService.getSettings()])
      .then(([ruleList, userSettings]) => {
        if (!active) return
        setRules(ruleList ?? [])
        setProtectKept(userSettings.protect_kept_screenshots)
        setLoadError(null)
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
  }, [reloadNonce])

  function openCreate() {
    setEditingRule(null)
    setRuleName('')
    setItemType('dated')
    setRetentionDays('7')
    setNotifyDaysBefore('1')
    setModalOpen(true)
  }

  function openEdit(rule: CleanupRule) {
    setEditingRule(rule)
    setRuleName(rule.rule_name)
    setItemType(rule.item_type)
    setRetentionDays(String(rule.retention_days))
    setNotifyDaysBefore(String(rule.notify_days_before))
    setModalOpen(true)
  }

  async function handleSaveRule(event: FormEvent) {
    event.preventDefault()
    if (!ruleName.trim()) return
    setSaving(true)
    try {
      const payload = {
        rule_name: ruleName.trim(),
        item_type: itemType,
        retention_days: Math.max(1, Number(retentionDays) || 7),
        notify_days_before: Math.max(0, Number(notifyDaysBefore) || 1),
      }
      if (editingRule) {
        await settingsService.updateCleanupRule(editingRule.id, payload)
        showToast({ tone: 'success', title: 'Rule updated' })
      } else {
        await settingsService.createCleanupRule(payload)
        showToast({ tone: 'success', title: 'Rule created' })
      }
      setModalOpen(false)
      setLoading(true)
      setReloadNonce((n) => n + 1)
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Rule save failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setSaving(false)
    }
  }

  async function handleDeleteRule() {
    if (!deleteTarget) return
    setDeleting(true)
    try {
      await settingsService.deleteCleanupRule(deleteTarget.id)
      setRules((prev) => prev.filter((r) => r.id !== deleteTarget.id))
      setDeleteTarget(null)
      showToast({ tone: 'info', title: 'Rule deleted' })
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

  async function handleToggleProtectKept(next: boolean) {
    setProtectKept(next)
    try {
      await settingsService.updateSettings({ protect_kept_screenshots: next })
      showToast({ tone: 'success', title: 'Protection setting updated' })
    } catch (error) {
      setProtectKept(!next)
      showToast({
        tone: 'error',
        title: 'Update failed',
        description: normalizeApiError(error).message,
      })
    }
  }

  const columns: DataTableColumn<CleanupRule>[] = [
    {
      key: 'rule_name',
      header: 'Rule Name',
      sortValue: (r) => r.rule_name,
      render: (r) => <span className="font-medium text-white">{r.rule_name}</span>,
    },
    {
      key: 'item_type',
      header: 'Applies To',
      render: (r) => <Badge tone="gold">{r.item_type.replace('_', ' ')}</Badge>,
    },
    {
      key: 'retention_days',
      header: 'Retention',
      sortValue: (r) => r.retention_days,
      render: (r) => <span>{r.retention_days} day(s)</span>,
    },
    {
      key: 'notify_days_before',
      header: 'Notify Before',
      render: (r) => <span>{r.notify_days_before} day(s)</span>,
    },
    {
      key: 'actions',
      header: 'Actions',
      align: 'right',
      render: (r) => (
        <div className="inline-flex items-center gap-1">
          <Button variant="ghost" size="sm" onClick={() => openEdit(r)} aria-label="Edit rule">
            <Pencil className="h-3.5 w-3.5" />
          </Button>
          <Button
            variant="ghost"
            size="sm"
            onClick={() => setDeleteTarget(r)}
            aria-label="Delete rule"
          >
            <Trash2 className="h-3.5 w-3.5 text-danger" />
          </Button>
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-6">
      <Link
        to={ROUTES.SETTINGS}
        className="inline-flex items-center gap-2 text-xs font-medium text-slate-muted hover:text-white"
      >
        <ArrowLeft className="h-4 w-4" />
        <span>Back to Settings</span>
      </Link>

      <SectionHeader
        eyebrow="Retention Engine"
        title="Cleanup Rules"
        subtitle="Configure how long dated and non-dated screenshots are kept before review."
        action={
          <Button variant="primary" size="md" leftIcon={<Plus className="h-4 w-4" />} onClick={openCreate}>
            New Rule
          </Button>
        }
      />

      <Card padding="md" className="flex items-center justify-between gap-4">
        <div>
          <p className="text-sm font-semibold text-white">Protect Kept Screenshots</p>
          <p className="text-xs text-slate-muted">
            Screenshots marked with Keep never appear in cleanup recommendations.
          </p>
        </div>
        <Switch checked={protectKept} onChange={handleToggleProtectKept} />
      </Card>

      {loadError ? (
        <Card elevated padding="lg" className="border-danger/45">
          <div className="flex items-center gap-3 text-sm text-white">
            <AlertTriangle className="h-5 w-5 text-danger" />
            <span>{loadError}</span>
          </div>
        </Card>
      ) : loading ? (
        <SkeletonTable rows={3} />
      ) : (
        <DataTable
          data={rules}
          columns={columns}
          getRowKey={(row) => row.id}
          emptyTitle="No custom rules yet"
          emptyDescription="Default 1-day post-event and 7-day post-save rules apply until you add custom rules."
          emptyAction={
            <Button variant="primary" size="sm" onClick={openCreate}>
              Create Custom Rule
            </Button>
          }
        />
      )}

      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title={editingRule ? 'Edit Cleanup Rule' : 'New Cleanup Rule'}
        description="Define category retention duration and reminder lead time."
      >
        <form onSubmit={handleSaveRule} className="space-y-4">
          <Input
            label="Rule Name"
            value={ruleName}
            onChange={(e) => setRuleName(e.target.value)}
            placeholder="e.g., Clear old payment receipts"
            required
          />
          <Select
            label="Category / Type"
            value={itemType}
            onChange={(e) => setItemType(e.target.value as CleanupRuleItemType)}
            options={[
              { label: 'Dated items', value: 'dated' },
              { label: 'Non-dated items', value: 'non_dated' },
              { label: 'Receipts', value: 'receipts' },
              { label: 'Tickets', value: 'tickets' },
              { label: 'All types', value: 'all' },
            ]}
          />
          <div className="grid gap-3 sm:grid-cols-2">
            <Input
              label="Retention Days"
              type="number"
              min="1"
              value={retentionDays}
              onChange={(e) => setRetentionDays(e.target.value)}
              required
            />
            <Input
              label="Notify Days Before"
              type="number"
              min="0"
              value={notifyDaysBefore}
              onChange={(e) => setNotifyDaysBefore(e.target.value)}
              required
            />
          </div>
          <div className="flex justify-end gap-2 pt-2">
            <Button type="button" variant="ghost" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" variant="primary" isLoading={saving}>
              Save Rule
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={deleteTarget !== null}
        onClose={() => setDeleteTarget(null)}
        onConfirm={handleDeleteRule}
        title="Delete cleanup rule?"
        description={`Remove "${deleteTarget?.rule_name ?? ''}"?`}
        confirmLabel="Delete"
        tone="danger"
        isLoading={deleting}
      />
    </div>
  )
}
