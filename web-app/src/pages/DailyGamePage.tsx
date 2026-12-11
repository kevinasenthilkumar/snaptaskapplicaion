import { useEffect, useMemo, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  ArrowRight,
  BookmarkCheck,
  Brain,
  CheckCircle2,
  Flame,
  FolderOpen,
  Gamepad2,
  Play,
  ShieldAlert,
  Sparkles,
  Trash2,
  Trophy,
} from 'lucide-react'
import { PocketDollMascot } from '@/components/PocketDollMascot'
import { ProtectedScreenshotThumb } from '@/components/ProtectedScreenshotThumb'
import {
  Badge,
  Button,
  Card,
  CategoryBadge,
  ConfirmDialog,
  DataTable,
  EmptyState,
  SectionHeader,
  SkeletonCard,
  StatCard,
  type DataTableColumn,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { gameService, normalizeApiError, screenshotService } from '@/services'
import type { GameSession, GameStreak, GeneratedPuzzle, PuzzleQuestion, Screenshot } from '@/types/api'
import { cn } from '@/utilities/cn'
import { listAllUserScreenshots } from '@/utilities/libraryDismiss'
import { ROUTES } from '@/utilities/navigation'

type ChallengeStage = 'lobby' | 'puzzle' | 'cleanup' | 'quiz' | 'quiz_summary' | 'summary'
type GameDifficulty = 'easy' | 'medium' | 'hard'

const DATABASE_GAME_CATEGORIES: Array<{ id: string; label: string; desc: string }> = [
  { id: 'picture_puzzles', label: 'Picture Puzzles', desc: 'Visual diagrams & interactive puzzles' },
  { id: 'general_knowledge', label: 'General Knowledge', desc: 'World trivia, science & landmarks' },
  { id: 'logical_reasoning', label: 'Logical Reasoning', desc: 'Deduction & analytical problems' },
  { id: 'riddles', label: 'Riddles', desc: 'Lateral thinking brain teasers' },
  { id: 'pattern_recognition', label: 'Pattern Recognition', desc: 'Visual & numeric sequence completion' },
  { id: 'ai_related', label: 'AI-Related Questions', desc: 'Machine learning & neural concepts' },
  { id: 'odd_one_out', label: 'Odd One Out', desc: 'Spot the item that differs' },
  { id: 'missing_piece', label: 'Missing Piece', desc: 'Complete the visual matrix clue' },
  { id: 'guess_object', label: 'Guess the Object', desc: 'Identify the everyday object' },
  { id: 'image_identification', label: 'Image Identification', desc: 'Inspect image cards & clues' },
]

function resolveAssetUrl(raw?: string | null): string | null {
  if (!raw) return null
  if (raw.startsWith('/')) return raw
  try {
    const parsed = new URL(raw)
    if (parsed.pathname.startsWith('/assets/')) {
      return parsed.pathname
    }
  } catch {
    // Keep original URL
  }
  return raw
}

interface JigsawPieceMeta {
  id: number
  label: string
  symbol: string
}

function pickRandomPhotos(items: Screenshot[], count: number): Screenshot[] {
  const copy = [...items]
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1))
    const tmp = copy[i]
    copy[i] = copy[j]
    copy[j] = tmp
  }
  return copy.slice(0, count)
}

function getInitialJigsawOrder(puzzle: GeneratedPuzzle): number[] {
  const raw = puzzle.puzzle_data?.initial_order
  if (
    Array.isArray(raw) &&
    raw.length === 4 &&
    raw.every((n) => typeof n === 'number') &&
    raw.join(',') !== '0,1,2,3'
  ) {
    return raw as number[]
  }
  return [1, 0, 3, 2]
}

function getJigsawPieces(puzzle: GeneratedPuzzle): JigsawPieceMeta[] {
  const rawPieces = puzzle.puzzle_data?.pieces
  if (Array.isArray(rawPieces) && rawPieces.length === 4) {
    return rawPieces.map((p, idx) => {
      const item = p as Record<string, unknown>
      return {
        id: Number(item.id ?? idx),
        label: String(item.label ?? `Tile ${idx + 1}`),
        symbol: String(item.symbol ?? '🧩'),
      }
    })
  }
  if (puzzle.options.length === 4) {
    return puzzle.options.map((opt, idx) => ({
      id: Number.isFinite(Number(opt.id)) ? Number(opt.id) : idx,
      label: opt.label,
      symbol: opt.symbol || '🧩',
    }))
  }
  return []
}

export function DailyGamePage() {
  const { showToast } = useToast()

  const [streak, setStreak] = useState<GameStreak | null>(null)
  const [history, setHistory] = useState<GameSession[]>([])
  const [availableShots, setAvailableShots] = useState<Screenshot[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)

  const [stage, setStage] = useState<ChallengeStage>('lobby')
  const [difficulty, setDifficulty] = useState<GameDifficulty>('medium')
  const [selectedCategory, setSelectedCategory] = useState<string>('general_knowledge')
  const [session, setSession] = useState<GameSession | null>(null)
  const [starting, setStarting] = useState(false)

  // Quiz Challenge mode (10 MySQL categories)
  const [quizQuestions, setQuizQuestions] = useState<PuzzleQuestion[]>([])
  const [quizIndex, setQuizIndex] = useState(0)
  const [quizPickedOption, setQuizPickedOption] = useState<string | null>(null)
  const [quizSubmitted, setQuizSubmitted] = useState(false)
  const [quizCorrectCount, setQuizCorrectCount] = useState(0)
  const [quizScore, setQuizScore] = useState(0)
  const [startingQuiz, setStartingQuiz] = useState(false)

  // Stage 1: Single visual puzzle
  const [puzzle, setPuzzle] = useState<GeneratedPuzzle | null>(null)
  const [puzzleSolved, setPuzzleSolved] = useState(false)
  const [wrongOptionId, setWrongOptionId] = useState<string | null>(null)
  const [jigsawOrder, setJigsawOrder] = useState<number[]>([1, 0, 3, 2])
  const [selectedJigsawSlot, setSelectedJigsawSlot] = useState<number | null>(null)

  // Stage 2: 5 Photos (Keep vs Permanent Delete with OS permission)
  const [sprintShots, setSprintShots] = useState<Screenshot[]>([])
  const [sprintIndex, setSprintIndex] = useState(0)
  const [keptCount, setKeptCount] = useState(0)
  const [deletedCount, setDeletedCount] = useState(0)
  const [actionBusy, setActionBusy] = useState(false)
  const [cleanupError, setCleanupError] = useState<string | null>(null)
  const [deletePermStatus, setDeletePermStatus] = useState<{
    hasFsAccess: boolean
    priorGranted: boolean
  }>({ hasFsAccess: false, priorGranted: false })
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false)

  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([gameService.getStreak(), gameService.getHistory(), listAllUserScreenshots()])
      .then(([st, hist, shots]) => {
        if (!active) return
        setStreak(st)
        setHistory(Array.isArray(hist) ? hist : [])
        setAvailableShots(shots)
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

  const currentCleanupShot =
    stage === 'cleanup' && sprintIndex < sprintShots.length ? sprintShots[sprintIndex] : null

  useEffect(() => {
    if (!currentCleanupShot) return
    let active = true
    screenshotService
      .checkPermanentDeletePermission(currentCleanupShot.id)
      .then((res) => {
        if (active) setDeletePermStatus(res)
      })
      .catch(() => {
        if (active) setDeletePermStatus({ hasFsAccess: false, priorGranted: false })
      })
    return () => {
      active = false
    }
  }, [currentCleanupShot])

  function reloadLobby() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleStartCombinedChallenge() {
    setStarting(true)
    try {
      const localShots = await listAllUserScreenshots()
      const selectedBatch = pickRandomPhotos(localShots, 5)
      const started = await gameService.startSession(
        'CLEANUP',
        Math.max(1, selectedBatch.length)
      )
      const generated = await gameService.generatePuzzle(difficulty, started.id)

      setSession(started)
      setPuzzle(generated)
      setPuzzleSolved(false)
      setWrongOptionId(null)
      setSelectedJigsawSlot(null)
      setJigsawOrder(getInitialJigsawOrder(generated))
      setAvailableShots(localShots)
      setSprintShots(selectedBatch)
      setSprintIndex(0)
      setKeptCount(0)
      setDeletedCount(0)
      setCleanupError(null)
      setStage('puzzle')
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not start Daily Challenge',
        description: normalizeApiError(error).message,
      })
    } finally {
      setStarting(false)
    }
  }

  async function handleStartCategoryQuiz() {
    setStartingQuiz(true)
    try {
      const started = await gameService.startSession('PUZZLE', 5)
      const res = await gameService.getQuestions(selectedCategory, difficulty, 5)
      const questions = res.questions ?? []
      if (questions.length === 0) {
        showToast({
          tone: 'error',
          title: 'No questions returned',
          description: `No ${difficulty} records found in MySQL for ${selectedCategory}.`,
        })
        return
      }
      setSession(started)
      setQuizQuestions(questions)
      setQuizIndex(0)
      setQuizPickedOption(null)
      setQuizSubmitted(false)
      setQuizCorrectCount(0)
      setQuizScore(0)
      setStage('quiz')
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not load database questions',
        description: normalizeApiError(error).message,
      })
    } finally {
      setStartingQuiz(false)
    }
  }

  function handleSubmitQuizOption() {
    const q = quizQuestions[quizIndex]
    if (!q || !quizPickedOption || quizSubmitted) return
    const isCorrect = quizPickedOption.trim().toLowerCase() === q.correct_answer.trim().toLowerCase()
    const pts = difficulty === 'easy' ? 10 : difficulty === 'medium' ? 20 : 30
    setQuizSubmitted(true)
    if (isCorrect) {
      setQuizCorrectCount((c) => c + 1)
      setQuizScore((s) => s + pts)
    }
  }

  async function handleNextQuizQuestion() {
    const nextIdx = quizIndex + 1
    if (nextIdx < quizQuestions.length) {
      setQuizIndex(nextIdx)
      setQuizPickedOption(null)
      setQuizSubmitted(false)
      return
    }
    if (session) {
      try {
        const today = new Date().toISOString().slice(0, 10)
        const done = await gameService.completePuzzle({
          session_id: session.id,
          puzzle_type: selectedCategory,
          difficulty,
          question_count: quizQuestions.length,
          correct_answers: quizCorrectCount,
          incorrect_answers: quizQuestions.length - quizCorrectCount,
          score: quizScore,
          client_date: today,
        })
        setStreak(done.streak)
        reloadLobby()
      } catch {
        // Non-fatal
      }
    }
    setStage('quiz_summary')
  }

  async function handlePuzzleSolved() {
    if (!puzzle || puzzleSolved) return
    setPuzzleSolved(true)
    setWrongOptionId(null)
    try {
      if (session) {
        await gameService.completePuzzleStage(puzzle.puzzle_id, session.id)
      }
    } catch {
      // Non-fatal
    }
    window.setTimeout(() => {
      setStage('cleanup')
    }, 1100)
  }

  function handleOptionPick(optionId: string) {
    if (!puzzle || puzzleSolved) return
    if (optionId === puzzle.correct_answer) {
      void handlePuzzleSolved()
    } else {
      setWrongOptionId(optionId)
    }
  }

  function handleJigsawTileClick(slotIndex: number) {
    if (!puzzle || puzzleSolved) return
    if (selectedJigsawSlot === null) {
      setSelectedJigsawSlot(slotIndex)
      return
    }
    if (selectedJigsawSlot === slotIndex) {
      setSelectedJigsawSlot(null)
      return
    }
    const next = [...jigsawOrder]
    const tmp = next[selectedJigsawSlot]
    next[selectedJigsawSlot] = next[slotIndex]
    next[slotIndex] = tmp
    setJigsawOrder(next)
    setSelectedJigsawSlot(null)

    if (next.join(',') === '0,1,2,3') {
      void handlePuzzleSolved()
    }
  }

  async function advanceOrFinishCleanup(nextKept: number, nextDeleted: number) {
    const nextIdx = sprintIndex + 1
    if (nextIdx < sprintShots.length) {
      setSprintIndex(nextIdx)
      setKeptCount(nextKept)
      setDeletedCount(nextDeleted)
      setCleanupError(null)
      return
    }

    if (!session) {
      setStage('summary')
      return
    }

    const today = new Date().toISOString().slice(0, 10)
    const done = await gameService.completeCleanup(session.id, today)
    setSession(done.session)
    setStreak(done.streak)
    setKeptCount(nextKept)
    setDeletedCount(nextDeleted)
    setCleanupError(null)
    setStage('summary')
    reloadLobby()
    showToast({ tone: 'success', title: 'Daily Challenge completed!' })
  }

  async function handleKeepCurrent() {
    if (!currentCleanupShot || actionBusy) return
    setActionBusy(true)
    setCleanupError(null)
    try {
      await screenshotService.update(currentCleanupShot.id, { is_kept: true })
      await advanceOrFinishCleanup(keptCount + 1, deletedCount)
    } catch (error) {
      setCleanupError(normalizeApiError(error).message)
    } finally {
      setActionBusy(false)
    }
  }

  async function executePermanentDelete() {
    if (!currentCleanupShot || actionBusy) return
    setActionBusy(true)
    setCleanupError(null)
    try {
      const res = await screenshotService.permanentDeleteWithOsPermission(currentCleanupShot.id)
      setConfirmDeleteOpen(false)
      showToast({
        tone: 'info',
        title: res.deletedFromDisk
          ? 'Photo permanently deleted from folder'
          : 'Photo permanently deleted',
      })
      await advanceOrFinishCleanup(keptCount, deletedCount + 1)
    } catch (error) {
      setConfirmDeleteOpen(false)
      const msg = error instanceof Error ? error.message : ''
      if (msg === 'OS_PERMISSION_DENIED') {
        setCleanupError(
          'OS permission cancelled. Photo remains in your folder. You may retry DELETE or choose KEEP.'
        )
      } else {
        setCleanupError(msg || 'Could not permanently delete photo.')
      }
    } finally {
      setActionBusy(false)
    }
  }

  function handleDeleteClick() {
    if (!currentCleanupShot || actionBusy) return
    // When browser has an ungranted File System Access handle, trigger the native
    // OS permission prompt directly inside the user click gesture.
    if (deletePermStatus.hasFsAccess && !deletePermStatus.priorGranted) {
      void executePermanentDelete()
      return
    }
    setConfirmDeleteOpen(true)
  }

  async function handleFinishWithoutPhotos() {
    if (!session || actionBusy) {
      setStage('summary')
      return
    }
    setActionBusy(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      const done = await gameService.completeCleanup(session.id, today)
      setSession(done.session)
      setStreak(done.streak)
      setStage('summary')
      reloadLobby()
      showToast({ tone: 'success', title: 'Puzzle Challenge completed!' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not save streak',
        description: normalizeApiError(error).message,
      })
    } finally {
      setActionBusy(false)
    }
  }

  const jigsawPieces = useMemo(
    () => (puzzle ? getJigsawPieces(puzzle) : []),
    [puzzle]
  )

  const historyColumns: DataTableColumn<GameSession>[] = [
    {
      key: 'game_type',
      header: 'Mode',
      render: (row) => <Badge tone="gold">{row.game_type}</Badge>,
    },
    {
      key: 'status',
      header: 'Status',
      render: (row) => (
        <Badge tone={row.status === 'completed' ? 'success' : 'slate'}>{row.status}</Badge>
      ),
    },
    {
      key: 'score',
      header: 'Score',
      sortValue: (row) => row.score,
      render: (row) => <span className="font-semibold text-white">{row.score} pts</span>,
    },
    {
      key: 'completed_at',
      header: 'Completed',
      align: 'right',
      render: (row) => (
        <span className="text-xs text-slate-dim">{row.completed_at || row.created_at || '—'}</span>
      ),
    },
  ]

  const isJigsaw = puzzle?.type === 'jigsaw'
  const puzzleClue = puzzle?.puzzle_data?.clue ? String(puzzle.puzzle_data.clue) : null
  const puzzleDiagram = puzzle?.puzzle_data?.diagram ? String(puzzle.puzzle_data.diagram) : null
  const rawSequence = puzzle?.puzzle_data?.sequence
  const puzzleSequence = Array.isArray(rawSequence) ? rawSequence.map(String) : null
  const featuredSymbol = puzzle?.puzzle_data?.featured_symbol
    ? String(puzzle.puzzle_data.featured_symbol)
    : puzzle?.puzzle_data?.symbol
      ? String(puzzle.puzzle_data.symbol)
      : null

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Gamification"
        title="Daily Cleanup Challenge"
        subtitle="Solve 1 quick visual puzzle, then review 5 photos — choose Keep or Delete permanently."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" mood={stage === 'summary' || puzzleSolved ? 'happy' : 'idle'} />
            <Link to={ROUTES.GAME_STREAK}>
              <Button variant="secondary" size="sm">
                View Streak Calendar
              </Button>
            </Link>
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
            <Button variant="primary" size="sm" onClick={reloadLobby}>
              Retry
            </Button>
          </div>
        </Card>
      ) : null}

      {loading ? (
        <div className="grid gap-4 sm:grid-cols-3">
          <SkeletonCard />
          <SkeletonCard />
          <SkeletonCard />
        </div>
      ) : stage === 'lobby' ? (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <StatCard
              label="Current Streak"
              value={`${streak?.current_streak ?? 0} days`}
              hint={
                streak?.last_completed_date
                  ? `Last played ${streak.last_completed_date}`
                  : 'Start today!'
              }
              icon={<Flame className="h-5 w-5" />}
              accent="gold"
            />
            <StatCard
              label="Longest Streak"
              value={`${streak?.longest_streak ?? 0} days`}
              hint="Personal record"
              icon={<Trophy className="h-5 w-5" />}
              accent="amber"
            />
            <StatCard
              label="Sessions Played"
              value={history.length}
              hint="Recorded challenge runs"
              icon={<Gamepad2 className="h-5 w-5" />}
              accent="success"
            />
          </div>

          <Card
            elevated
            padding="lg"
            className="border-gold-primary/35 bg-gradient-to-br from-midnight-elevated to-midnight-card space-y-5"
          >
            <div className="flex flex-col gap-4 md:flex-row md:items-center md:justify-between">
              <div className="space-y-2">
                <div className="flex flex-wrap items-center gap-2">
                  <Badge tone="gold" icon={<Sparkles className="h-3 w-3" />}>
                    Step 1: Solve 1 Puzzle · Step 2: Review 5 Photos
                  </Badge>
                  <Badge tone="slate">
                    {availableShots.length > 0
                      ? `${Math.min(5, availableShots.length)} of ${availableShots.length} photos ready`
                      : 'No folder photos yet'}
                  </Badge>
                </div>
                <h2 className="text-xl font-semibold text-white">
                  Daily Puzzle &amp; 5-Photo Cleanup
                </h2>
                <p className="max-w-2xl text-sm leading-relaxed text-slate-muted">
                  Fetched directly from the shared <span className="text-white font-medium">MySQL 400-question database</span> via PHP REST API. Complete one visual puzzle, then review 5 local photos from your folder.
                </p>
                <div className="flex flex-wrap items-center gap-2 pt-1">
                  <span className="text-xs text-slate-muted">Difficulty:</span>
                  {(['easy', 'medium', 'hard'] as const).map((level) => (
                    <button
                      key={level}
                      type="button"
                      onClick={() => setDifficulty(level)}
                      className={cn(
                        'rounded-lg border px-2.5 py-1 text-xs font-semibold capitalize cursor-pointer',
                        difficulty === level
                          ? 'border-gold-primary bg-gold-primary/20 text-gold-primary'
                          : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:text-white'
                      )}
                    >
                      {level}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-3 shrink-0">
                {availableShots.length === 0 ? (
                  <Link to={ROUTES.SCAN}>
                    <Button variant="secondary" size="md" leftIcon={<FolderOpen className="h-4 w-4" />}>
                      Select Folder
                    </Button>
                  </Link>
                ) : null}
                <Button
                  variant="primary"
                  size="lg"
                  leftIcon={<Play className="h-4 w-4" />}
                  onClick={handleStartCombinedChallenge}
                  isLoading={starting}
                >
                  Play Daily Challenge
                </Button>
              </div>
            </div>
          </Card>

          <Card padding="lg" className="space-y-4">
            <SectionHeader
              eyebrow="MySQL 400-Record Bank"
              title="10-Category Quiz & Visual Challenge"
              subtitle="Play 5 live non-repeating questions fetched straight from MySQL across all 10 game types."
              action={
                <Button
                  variant="primary"
                  size="md"
                  leftIcon={<Brain className="h-4 w-4" />}
                  onClick={handleStartCategoryQuiz}
                  isLoading={startingQuiz}
                >
                  Start 5-Question Round
                </Button>
              }
            />
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-5">
              {DATABASE_GAME_CATEGORIES.map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => setSelectedCategory(cat.id)}
                  className={cn(
                    'rounded-xl border p-3 text-left transition-colors cursor-pointer',
                    selectedCategory === cat.id
                      ? 'border-gold-primary bg-gold-primary/15 text-white'
                      : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:border-gold-primary/40 hover:text-white'
                  )}
                >
                  <p className="text-xs font-semibold text-white">{cat.label}</p>
                  <p className="mt-0.5 text-[11px] text-slate-muted line-clamp-2">{cat.desc}</p>
                </button>
              ))}
            </div>
          </Card>

          <div className="space-y-3">
            <SectionHeader eyebrow="History" title="Past Sessions" />
            <DataTable
              data={history}
              columns={historyColumns}
              getRowKey={(row) => row.id}
              emptyTitle="No sessions yet"
              emptyDescription="Complete a Daily Cleanup Challenge to log your first session."
            />
          </div>
        </>
      ) : stage === 'puzzle' && puzzle ? (
        <Card elevated padding="lg" className="mx-auto max-w-2xl space-y-5">
          <div className="flex items-center justify-between">
            <Badge tone="gold" icon={<Brain className="h-3.5 w-3.5" />}>
              Stage 1 of 2 · Visual Puzzle ({puzzle.difficulty})
            </Badge>
            <Button variant="ghost" size="sm" onClick={() => setStage('lobby')}>
              Exit
            </Button>
          </div>

          <div className="space-y-1.5">
            <h2 className="text-xl font-semibold text-white">{puzzle.title}</h2>
            <p className="text-sm text-slate-muted">{puzzle.instructions}</p>
          </div>

          {resolveAssetUrl(puzzle.image_url) || featuredSymbol || puzzleClue || puzzleDiagram || puzzleSequence ? (
            <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-4 space-y-2 text-center">
              {resolveAssetUrl(puzzle.image_url) ? (
                <img
                  src={resolveAssetUrl(puzzle.image_url)!}
                  alt={puzzle.title}
                  className="mx-auto h-20 w-20 rounded-xl object-contain"
                />
              ) : null}
              {featuredSymbol ? <div className="text-4xl">{featuredSymbol}</div> : null}
              {puzzleSequence ? (
                <div className="flex flex-wrap items-center justify-center gap-2 text-sm font-medium text-white">
                  {puzzleSequence.map((step, i) => (
                    <span
                      key={step}
                      className="rounded-lg border border-midnight-border bg-midnight-card px-2.5 py-1"
                    >
                      {step}
                      {i < puzzleSequence.length - 1 ? ' →' : ''}
                    </span>
                  ))}
                </div>
              ) : null}
              {puzzleDiagram ? (
                <p className="font-mono text-sm text-gold-primary">{puzzleDiagram}</p>
              ) : null}
              {puzzleClue ? <p className="text-xs text-slate-muted">{puzzleClue}</p> : null}
            </div>
          ) : null}

          {isJigsaw ? (
            <div className="space-y-3">
              <p className="text-xs text-slate-muted">
                Tap any two tiles to swap them into order <span className="text-white">1 → 2 → 3 → 4</span>.
              </p>
              <div className="grid grid-cols-2 gap-3">
                {jigsawOrder.map((pieceId, slotIdx) => {
                  const piece =
                    jigsawPieces.find((p) => p.id === pieceId) ?? jigsawPieces[slotIdx]
                  const isPicked = selectedJigsawSlot === slotIdx
                  const isInPlace = pieceId === slotIdx
                  return (
                    <button
                      key={`${slotIdx}-${pieceId}`}
                      type="button"
                      onClick={() => handleJigsawTileClick(slotIdx)}
                      className={cn(
                        'flex flex-col items-center justify-center gap-2 rounded-2xl border p-5 text-center transition-colors cursor-pointer',
                        puzzleSolved
                          ? 'border-success bg-success/15 text-success'
                          : isPicked
                            ? 'border-gold-primary bg-gold-primary/20 text-white'
                            : isInPlace
                              ? 'border-gold-primary/40 bg-midnight-secondary text-white'
                              : 'border-midnight-border bg-midnight-secondary text-slate-muted hover:border-gold-primary/40 hover:text-white'
                      )}
                    >
                      <span className="text-3xl">{piece?.symbol ?? '🧩'}</span>
                      <span className="text-xs font-semibold">
                        #{pieceId + 1} · {piece?.label ?? `Tile ${pieceId + 1}`}
                      </span>
                    </button>
                  )
                })}
              </div>
            </div>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2">
              {puzzle.options.map((opt) => {
                const isCorrectPick = puzzleSolved && opt.id === puzzle.correct_answer
                const isWrongPick = wrongOptionId === opt.id
                return (
                  <button
                    key={opt.id}
                    type="button"
                    disabled={puzzleSolved}
                    onClick={() => handleOptionPick(opt.id)}
                    className={cn(
                      'rounded-2xl border p-4 text-left text-sm font-medium transition-colors cursor-pointer',
                      isCorrectPick
                        ? 'border-success bg-success/15 text-success'
                        : isWrongPick
                          ? 'border-danger bg-danger/15 text-danger'
                          : 'border-midnight-border bg-midnight-secondary text-white hover:border-gold-primary/50'
                    )}
                  >
                    {opt.symbol ? <span className="mr-2">{opt.symbol}</span> : null}
                    {opt.label}
                  </button>
                )
              })}
            </div>
          )}

          {wrongOptionId && !puzzleSolved ? (
            <p className="text-xs font-medium text-danger">Not quite right — try another answer!</p>
          ) : null}

          {puzzleSolved ? (
            <div className="flex flex-col gap-3 rounded-2xl border border-success/45 bg-success/10 p-4 sm:flex-row sm:items-center sm:justify-between">
              <div className="space-y-1">
                <p className="flex items-center gap-1.5 text-sm font-semibold text-success">
                  <CheckCircle2 className="h-4 w-4" />
                  Puzzle Solved! Loading your 5 photos…
                </p>
                <p className="text-xs text-slate-muted">{puzzle.explanation}</p>
              </div>
              <Button
                variant="primary"
                size="sm"
                rightIcon={<ArrowRight className="h-4 w-4" />}
                onClick={() => setStage('cleanup')}
                className="shrink-0"
              >
                Continue Now
              </Button>
            </div>
          ) : null}
        </Card>
      ) : stage === 'cleanup' ? (
        sprintShots.length === 0 || !currentCleanupShot ? (
          <Card elevated padding="lg" className="mx-auto max-w-xl space-y-5 text-center">
            <Badge tone="gold">Stage 2 of 2 · 5-Photo Review</Badge>
            <h2 className="text-xl font-semibold text-white">
              Puzzle complete! No folder photos scanned yet
            </h2>
            <p className="text-sm text-slate-muted">
              Select a folder and scan photos first so you can Keep or Permanently Delete 5 photos
              after every puzzle.
            </p>
            <div className="flex flex-wrap justify-center gap-3">
              <Link to={ROUTES.SCAN}>
                <Button variant="primary" size="md" leftIcon={<FolderOpen className="h-4 w-4" />}>
                  Select Folder
                </Button>
              </Link>
              <Button
                variant="secondary"
                size="md"
                onClick={handleFinishWithoutPhotos}
                isLoading={actionBusy}
              >
                Finish Puzzle Session
              </Button>
            </div>
          </Card>
        ) : (
          <Card elevated padding="lg" className="mx-auto max-w-xl space-y-5">
            <div className="space-y-2">
              <div className="flex items-center justify-between">
                <Badge tone="gold">
                  Stage 2 of 2 · Photo {sprintIndex + 1} of {sprintShots.length}
                </Badge>
                <CategoryBadge category={currentCleanupShot.category || 'Other'} />
              </div>
              <div className="h-1.5 w-full overflow-hidden rounded-full bg-midnight-secondary">
                <div
                  className="h-full rounded-full bg-gold-primary transition-all duration-300"
                  style={{ width: `${((sprintIndex + 1) / sprintShots.length) * 100}%` }}
                />
              </div>
            </div>

            <ProtectedScreenshotThumb
              screenshotId={currentCleanupShot.id}
              alt={currentCleanupShot.extracted_title || currentCleanupShot.file_name}
              className="h-64 w-full rounded-2xl border border-midnight-border object-contain bg-midnight-bg"
            />

            <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-4 space-y-1">
              <p className="text-[11px] font-semibold uppercase tracking-wider text-gold-primary">
                AI identified this photo as: {currentCleanupShot.category || 'Other'}
              </p>
              <p className="truncate text-base font-semibold text-white">
                {currentCleanupShot.extracted_title || currentCleanupShot.file_name}
              </p>
              <p className="text-xs text-slate-muted">
                {deletePermStatus.hasFsAccess
                  ? 'Clicking Delete requests browser/OS permission and permanently deletes this file from your folder.'
                  : 'Clicking Delete asks for confirmation and permanently removes this photo from SnapTask.'}
              </p>
            </div>

            {cleanupError ? (
              <div className="flex items-start gap-2 rounded-xl border border-danger/45 bg-danger/10 p-3 text-xs text-danger">
                <ShieldAlert className="mt-0.5 h-4 w-4 shrink-0" />
                <span>{cleanupError}</span>
              </div>
            ) : null}

            <div className="grid grid-cols-2 gap-3">
              <Button
                variant="secondary"
                size="lg"
                leftIcon={<BookmarkCheck className="h-4 w-4" />}
                onClick={handleKeepCurrent}
                isLoading={actionBusy}
              >
                KEEP
              </Button>
              <Button
                variant="danger"
                size="lg"
                leftIcon={<Trash2 className="h-4 w-4" />}
                onClick={handleDeleteClick}
                isLoading={actionBusy}
              >
                DELETE
              </Button>
            </div>
          </Card>
        )
      ) : stage === 'quiz' && quizQuestions[quizIndex] ? (
        (() => {
          const q = quizQuestions[quizIndex]
          const imgSrc = resolveAssetUrl(q.image_url)
          return (
            <Card elevated padding="lg" className="mx-auto max-w-2xl space-y-5">
              <div className="flex items-center justify-between">
                <Badge tone="gold" icon={<Brain className="h-3.5 w-3.5" />}>
                  {selectedCategory.replace(/_/g, ' ')} · Question {quizIndex + 1} of {quizQuestions.length} ({q.difficulty})
                </Badge>
                <div className="flex items-center gap-3">
                  <span className="text-xs font-semibold text-gold-primary">{quizScore} pts</span>
                  <Button variant="ghost" size="sm" onClick={() => setStage('lobby')}>
                    Exit
                  </Button>
                </div>
              </div>

              <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-5 space-y-3">
                {imgSrc ? (
                  <img
                    src={imgSrc}
                    alt={q.title || 'Question visual'}
                    className="mx-auto h-24 w-24 rounded-xl object-contain"
                  />
                ) : null}
                <h2 className="text-lg font-semibold text-white">{q.question}</h2>
                {q.visual_hint ? (
                  <p className="rounded-xl border border-gold-primary/30 bg-gold-primary/10 px-3 py-2 text-sm font-medium text-gold-primary">
                    {q.visual_hint}
                  </p>
                ) : null}
              </div>

              <div className="space-y-2.5">
                {q.options.map((opt, idx) => {
                  const chosen = quizPickedOption === opt
                  const isCorrectOpt = opt.trim().toLowerCase() === q.correct_answer.trim().toLowerCase()
                  return (
                    <button
                      key={`${opt}-${idx}`}
                      type="button"
                      disabled={quizSubmitted}
                      onClick={() => setQuizPickedOption(opt)}
                      className={cn(
                        'w-full rounded-2xl border p-4 text-left text-sm font-medium transition-colors cursor-pointer',
                        quizSubmitted && isCorrectOpt
                          ? 'border-success bg-success/15 text-success'
                          : quizSubmitted && chosen && !isCorrectOpt
                            ? 'border-danger bg-danger/15 text-danger'
                            : chosen
                              ? 'border-gold-primary bg-gold-primary/15 text-white'
                              : 'border-midnight-border bg-midnight-secondary text-white hover:border-gold-primary/45'
                      )}
                    >
                      <span className="mr-2 font-bold text-gold-primary">
                        {String.fromCharCode(65 + idx)}.
                      </span>
                      {opt}
                    </button>
                  )
                })}
              </div>

              {quizSubmitted ? (
                <div className="rounded-2xl border border-midnight-border bg-midnight-secondary p-4 space-y-1">
                  <p className="text-xs font-semibold text-gold-primary">Explanation</p>
                  <p className="text-sm text-slate-muted">{q.explanation}</p>
                </div>
              ) : null}

              <div className="flex justify-end">
                {!quizSubmitted ? (
                  <Button
                    variant="primary"
                    size="lg"
                    disabled={!quizPickedOption}
                    onClick={handleSubmitQuizOption}
                  >
                    Submit Answer
                  </Button>
                ) : (
                  <Button variant="primary" size="lg" onClick={() => void handleNextQuizQuestion()}>
                    {quizIndex + 1 >= quizQuestions.length ? 'See Quiz Results' : 'Next Question'}
                  </Button>
                )}
              </div>
            </Card>
          )
        })()
      ) : stage === 'quiz_summary' ? (
        <EmptyState
          icon={<Trophy className="h-7 w-7 text-gold-primary" />}
          title={`Score: ${quizScore} pts (${quizCorrectCount}/${quizQuestions.length})`}
          description={`Current streak: ${streak?.current_streak ?? 1} day(s) · Category: ${selectedCategory.replace(/_/g, ' ')} (${difficulty}).`}
          action={
            <div className="flex flex-wrap justify-center gap-3">
              <Button variant="primary" onClick={() => setStage('lobby')}>
                Back to Challenge Lobby
              </Button>
              <Link to={ROUTES.GAME_STREAK}>
                <Button variant="secondary">View Streak Calendar</Button>
              </Link>
            </div>
          }
        />
      ) : (
        <EmptyState
          icon={<CheckCircle2 className="h-7 w-7 text-success" />}
          title="Challenge Complete!"
          description={`Current streak: ${streak?.current_streak ?? 1} day(s) · Reviewed ${sprintShots.length} photo(s): ${keptCount} kept, ${deletedCount} permanently deleted.`}
          action={
            <div className="flex flex-wrap justify-center gap-3">
              <Button variant="primary" onClick={() => setStage('lobby')}>
                Back to Challenge Lobby
              </Button>
              <Link to={ROUTES.GAME_STREAK}>
                <Button variant="secondary">View Streak Calendar</Button>
              </Link>
            </div>
          }
        />
      )}

      <ConfirmDialog
        open={confirmDeleteOpen}
        onClose={() => setConfirmDeleteOpen(false)}
        onConfirm={() => void executePermanentDelete()}
        title="Permanently delete this photo?"
        description={
          deletePermStatus.hasFsAccess
            ? `This will permanently delete "${currentCleanupShot?.file_name ?? 'this photo'}" from your selected folder and SnapTask. This cannot be undone.`
            : `This will permanently delete "${currentCleanupShot?.file_name ?? 'this photo'}" from SnapTask. For full disk deletion from your folder, select a folder in Chrome or Edge.`
        }
        confirmLabel="Delete Permanently"
        cancelLabel="Cancel"
        tone="danger"
        isLoading={actionBusy}
      />
    </div>
  )
}
