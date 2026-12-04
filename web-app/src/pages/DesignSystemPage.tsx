import { useState } from 'react'
import {
  Bell,
  CalendarClock,
  Flame,
  HardDrive,
  Plus,
  Sparkles,
  Trash2,
  UploadCloud,
} from 'lucide-react'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  Checkbox,
  ConfirmDialog,
  DataTable,
  EmptyState,
  InfoNote,
  Input,
  Modal,
  SearchInput,
  SectionHeader,
  Select,
  SkeletonCard,
  SkeletonTable,
  StatCard,
  Switch,
  Textarea,
  type DataTableColumn,
} from '@/components/ui'
import { useApiHealth } from '@/hooks/useApiHealth'
import { useToast } from '@/hooks/useToast'
import { SCREENSHOT_CATEGORIES } from '@/utilities/navigation'

interface SampleRow {
  id: number
  title: string
  category: string
  date: string
  size: string
  status: 'Active' | 'Expiring' | 'Kept'
}

const SAMPLE_ROWS: SampleRow[] = [
  { id: 1, title: 'IndiGo Boarding Pass BLR → DEL', category: 'Tickets', date: '2026-12-08', size: '1.4 MB', status: 'Kept' },
  { id: 2, title: 'BESCOM Electricity Bill Dec', category: 'Bills & Payments', date: '2026-12-10', size: '820 KB', status: 'Active' },
  { id: 3, title: 'Amazon Order Invoice #408', category: 'Receipts & Orders', date: '2026-12-01', size: '1.1 MB', status: 'Expiring' },
  { id: 4, title: 'UI Typography Inspiration', category: 'Study & Notes', date: 'Non-dated', size: '2.3 MB', status: 'Kept' },
]

export function DesignSystemPage() {
  const { showToast } = useToast()
  const { status: apiHealth, loading: apiLoading } = useApiHealth()

  const [searchValue, setSearchValue] = useState('')
  const [emailInput, setEmailInput] = useState('')
  const [categorySelect, setCategorySelect] = useState('Tickets')
  const [notesInput, setNotesInput] = useState('')
  const [autoCategorize, setAutoCategorize] = useState(true)
  const [protectKept, setProtectKept] = useState(true)
  const [agreeTerms, setAgreeTerms] = useState(true)
  const [showSkeletons, setShowSkeletons] = useState(false)
  const [modalOpen, setModalOpen] = useState(false)
  const [confirmOpen, setConfirmOpen] = useState(false)

  const columns: DataTableColumn<SampleRow>[] = [
    {
      key: 'title',
      header: 'Screenshot',
      sortValue: (row) => row.title,
      render: (row) => <span className="font-medium text-white">{row.title}</span>,
    },
    {
      key: 'category',
      header: 'Category',
      sortValue: (row) => row.category,
      render: (row) => <CategoryBadge category={row.category} />,
    },
    {
      key: 'date',
      header: 'Event / Captured',
      sortValue: (row) => row.date,
      render: (row) => <span className="text-slate-muted">{row.date}</span>,
    },
    {
      key: 'status',
      header: 'Status',
      sortValue: (row) => row.status,
      render: (row) => (
        <Badge
          tone={
            row.status === 'Kept'
              ? 'success'
              : row.status === 'Expiring'
                ? 'amber'
                : 'info'
          }
        >
          {row.status}
        </Badge>
      ),
    },
    {
      key: 'size',
      header: 'Size',
      align: 'right',
      sortValue: (row) => row.size,
      render: (row) => <span className="font-mono text-xs text-slate-muted">{row.size}</span>,
    },
  ]

  return (
    <div className="space-y-8">
      <SectionHeader
        eyebrow="SnapTask Web Design System"
        title="Midnight & Gold Component Architecture"
        subtitle="Responsive desktop, tablet, and mobile UI primitives calibrated to SnapTask's Android visual language without stretching mobile layouts."
        action={
          <div className="flex flex-wrap items-center gap-2">
            <Badge tone={apiHealth.reachable ? 'success' : 'slate'}>
              {apiLoading ? 'Checking PHP API...' : apiHealth.reachable ? 'PHP API Online' : 'PHP API Offline'}
            </Badge>
            <Button
              variant="secondary"
              size="sm"
              onClick={() => setShowSkeletons((prev) => !prev)}
            >
              {showSkeletons ? 'Show Live Components' : 'Preview Skeletons'}
            </Button>
          </div>
        }
      />

      {/* Metric Stat Cards */}
      <section className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {showSkeletons ? (
          <>
            <SkeletonCard />
            <SkeletonCard />
            <SkeletonCard />
            <SkeletonCard />
          </>
        ) : (
          <>
            <StatCard
              label="Total Screenshots"
              value="248"
              hint="10 AI categories active"
              icon={<Sparkles className="h-5 w-5" />}
              accent="gold"
            />
            <StatCard
              label="Upcoming Dated"
              value="14"
              hint="3 due this week"
              icon={<CalendarClock className="h-5 w-5" />}
              accent="amber"
            />
            <StatCard
              label="Reclaimable Storage"
              value="84.2 MB"
              hint="32 eligible for cleanup"
              icon={<HardDrive className="h-5 w-5" />}
              accent="slate"
            />
            <StatCard
              label="Daily Streak"
              value="7 Days"
              hint="Longest streak: 12 days"
              icon={<Flame className="h-5 w-5" />}
              accent="success"
            />
          </>
        )}
      </section>

      {/* Buttons & Badges */}
      <section className="grid gap-6 lg:grid-cols-2">
        <Card padding="lg" className="space-y-5">
          <div>
            <h2 className="text-base font-semibold text-white">Buttons & Interactive Triggers</h2>
            <p className="mt-1 text-xs text-slate-muted">
              Consistent sizes, accessible focus rings, loading states, and dialog/toast triggers.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-3">
            <Button variant="primary" leftIcon={<UploadCloud className="h-4 w-4" />}>
              Primary CTA
            </Button>
            <Button variant="secondary" leftIcon={<Plus className="h-4 w-4" />}>
              Secondary
            </Button>
            <Button variant="outline">Outline</Button>
            <Button variant="ghost">Ghost</Button>
            <Button variant="danger" leftIcon={<Trash2 className="h-4 w-4" />} onClick={() => setConfirmOpen(true)}>
              Confirm Delete
            </Button>
            <Button variant="primary" isLoading>
              Saving
            </Button>
          </div>

          <div className="flex flex-wrap items-center gap-2 border-t border-midnight-border pt-4">
            <Button variant="secondary" size="sm" onClick={() => setModalOpen(true)}>
              Open Form Dialog
            </Button>
            <Button
              variant="outline"
              size="sm"
              leftIcon={<Bell className="h-3.5 w-3.5" />}
              onClick={() =>
                showToast({
                  tone: 'success',
                  title: 'Screenshot categorized',
                  description: 'AI filed your boarding pass into Tickets.',
                })
              }
            >
              Success Toast
            </Button>
            <Button
              variant="outline"
              size="sm"
              onClick={() =>
                showToast({
                  tone: 'error',
                  title: 'Upload failed',
                  description: 'File exceeds the 10 MB upload limit.',
                })
              }
            >
              Error Toast
            </Button>
          </div>
        </Card>

        <Card padding="lg" className="space-y-5">
          <div>
            <h2 className="text-base font-semibold text-white">Category Badges & Info Notes</h2>
            <p className="mt-1 text-xs text-slate-muted">
              Predefined AI folders plus soft contextual guidance banners.
            </p>
          </div>

          <div className="flex flex-wrap gap-2">
            {SCREENSHOT_CATEGORIES.map((category) => (
              <CategoryBadge key={category} category={category} />
            ))}
          </div>

          <InfoNote>
            Kept screenshots remain protected across scheduled cleanup sweeps and can always be
            restored from Recently Deleted for 30 days.
          </InfoNote>
        </Card>
      </section>

      {/* Form Controls */}
      <Card padding="lg" className="space-y-6">
        <div>
          <h2 className="text-base font-semibold text-white">Inputs, Switches & Selection Controls</h2>
          <p className="mt-1 text-xs text-slate-muted">
            Structured multi-column grid adapting cleanly from desktop to mobile viewports.
          </p>
        </div>

        <div className="grid gap-5 md:grid-cols-2">
          <SearchInput
            value={searchValue}
            onChange={setSearchValue}
            placeholder="Filter sample records or OCR keywords..."
            shortcutHint="/"
            className="md:col-span-2"
          />

          <Input
            label="Email address"
            type="email"
            value={emailInput}
            onChange={(e) => setEmailInput(e.target.value)}
            placeholder="name@example.com"
            helperText="Standard email validation without OTP delays."
          />

          <Select
            label="Target category"
            value={categorySelect}
            onChange={(e) => setCategorySelect(e.target.value)}
            options={SCREENSHOT_CATEGORIES.map((cat) => ({ value: cat, label: cat }))}
          />

          <Textarea
            label="Reminder note"
            value={notesInput}
            onChange={(e) => setNotesInput(e.target.value)}
            placeholder="Optional summary or reminder context..."
            containerClassName="md:col-span-2"
          />
        </div>

        <div className="grid gap-4 border-t border-midnight-border pt-5 md:grid-cols-3">
          <Switch
            checked={autoCategorize}
            onChange={setAutoCategorize}
            label="Auto-categorize"
            description="Classify uploads via AI"
          />
          <Switch
            checked={protectKept}
            onChange={setProtectKept}
            label="Protect kept items"
            description="Exclude from cleanup sweeps"
          />
          <div className="flex items-center">
            <Checkbox
              checked={agreeTerms}
              onChange={setAgreeTerms}
              label="Confirm two-stage trash protection"
            />
          </div>
        </div>
      </Card>

      {/* Responsive Table */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold text-white">Responsive Data Table</h2>
          <span className="text-xs text-slate-muted">Sortable on desktop · Stacked cards on mobile</span>
        </div>

        {showSkeletons ? (
          <SkeletonTable rows={4} />
        ) : (
          <DataTable
            data={SAMPLE_ROWS.filter((row) =>
              !searchValue.trim()
                ? true
                : row.title.toLowerCase().includes(searchValue.toLowerCase()) ||
                  row.category.toLowerCase().includes(searchValue.toLowerCase())
            )}
            columns={columns}
            getRowKey={(row) => row.id}
            onRowClick={(row) =>
              showToast({
                tone: 'info',
                title: row.title,
                description: `${row.category} · ${row.size}`,
              })
            }
          />
        )}
      </section>

      {/* Empty State Sample */}
      <EmptyState
        icon={<UploadCloud className="h-6 w-6" />}
        title="No unreviewed duplicates"
        description="When exact or near-duplicate screenshots are uploaded, grouped comparison cards will appear here."
        action={
          <Button variant="secondary" size="sm">
            Scan New Screenshots
          </Button>
        }
      />

      {/* Dialogs */}
      <Modal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        title="Create Cleanup Rule"
        description="Example modal dialog styled with Midnight elevated surfaces and Escape-key dismissal."
        footer={
          <>
            <Button variant="ghost" onClick={() => setModalOpen(false)}>
              Cancel
            </Button>
            <Button
              variant="primary"
              onClick={() => {
                setModalOpen(false)
                showToast({
                  tone: 'success',
                  title: 'Rule preview saved',
                  description: 'Modal interaction verified.',
                })
              }}
            >
              Save Rule
            </Button>
          </>
        }
      >
        <div className="space-y-4">
          <Input label="Rule name" placeholder="e.g. Clear expired receipts after 14 days" />
          <Select
            label="Item scope"
            options={[
              { value: 'dated', label: 'Dated screenshots' },
              { value: 'non_dated', label: 'Non-dated vault' },
              { value: 'receipts', label: 'Receipts & orders' },
            ]}
          />
        </div>
      </Modal>

      <ConfirmDialog
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={() => {
          setConfirmOpen(false)
          showToast({
            tone: 'warning',
            title: 'Moved to Recently Deleted',
            description: 'Demo item can be restored for 30 days.',
          })
        }}
        title="Move 3 screenshots to trash?"
        description="They will remain recoverable in Recently Deleted for 30 days before permanent deletion."
        confirmLabel="Move 3 to trash"
      />
    </div>
  )
}
