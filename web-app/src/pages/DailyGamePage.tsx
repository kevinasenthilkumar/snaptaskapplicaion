import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import {
  AlertTriangle,
  BookmarkCheck,
  Brain,
  CheckCircle2,
  Flame,
  Gamepad2,
  Play,
  ScanLine,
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
  DataTable,
  EmptyState,
  SectionHeader,
  SkeletonCard,
  StatCard,
  type DataTableColumn,
} from '@/components/ui'
import { useToast } from '@/hooks/useToast'
import { gameService, normalizeApiError, screenshotService } from '@/services'
import type {
  GameSession,
  GameStreak,
  GeneratedPuzzle,
  PuzzleQuestion,
  Screenshot,
} from '@/types/api'
import { cn } from '@/utilities/cn'
import { ROUTES } from '@/utilities/navigation'

type ChallengeStage = 'lobby' | 'puzzle' | 'cleanup' | 'summary'

export function DailyGamePage() {
  const { showToast } = useToast()

  const [streak, setStreak] = useState<GameStreak | null>(null)
  const [history, setHistory] = useState<GameSession[]>([])
  const [availableShots, setAvailableShots] = useState<Screenshot[]>([])
  const [loading, setLoading] = useState(true)
  const [loadError, setLoadError] = useState<string | null>(null)

  const [stage, setStage] = useState<ChallengeStage>('lobby')
  const [session, setSession] = useState<GameSession | null>(null)
  const [starting, setStarting] = useState(false)

  // Puzzle challenge state
  const [puzzle, setPuzzle] = useState<GeneratedPuzzle | null>(null)
  const [questions, setQuestions] = useState<PuzzleQuestion[]>([])
  const [qIndex, setQIndex] = useState(0)
  const [selectedAnswer, setSelectedAnswer] = useState<string | null>(null)
  const [puzzleOptionPick, setPuzzleOptionPick] = useState<string | null>(null)
  const [correctCount, setCorrectCount] = useState(0)

  // Cleanup sprint state
  const [sprintShots, setSprintShots] = useState<Screenshot[]>([])
  const [sprintIndex, setSprintIndex] = useState(0)
  const [keptCount, setKeptCount] = useState(0)
  const [trashedCount, setTrashedCount] = useState(0)
  const [actionBusy, setActionBusy] = useState(false)
  const [reloadNonce, setReloadNonce] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([
      gameService.getStreak(),
      gameService.getHistory(),
      screenshotService.list({ page: 1, limit: 5 }),
    ])
      .then(([st, hist, shots]) => {
        if (!active) return
        setStreak(st)
        setHistory(Array.isArray(hist) ? hist : [])
        setAvailableShots(shots.items ?? [])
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

  function reloadLobby() {
    setLoading(true)
    setReloadNonce((n) => n + 1)
  }

  async function handleStartPuzzleChallenge() {
    setStarting(true)
    try {
      const started = await gameService.startSession('PUZZLE', 5)
      const [generated, qRes] = await Promise.all([
        gameService.generatePuzzle('medium', started.id),
        gameService.getQuestions('general_knowledge', 'medium', 4),
      ])
      setSession(started)
      setPuzzle(generated)
      setQuestions(qRes.questions ?? [])
      setQIndex(0)
      setCorrectCount(0)
      setSelectedAnswer(null)
      setPuzzleOptionPick(null)
      setStage('puzzle')
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not start puzzle challenge',
        description: normalizeApiError(error).message,
      })
    } finally {
      setStarting(false)
    }
  }

  async function handleStartCleanupSprint() {
    if (availableShots.length === 0) return
    setStarting(true)
    try {
      const batch = availableShots.slice(0, 5)
      const started = await gameService.startSession('CLEANUP', batch.length)
      setSession(started)
      setSprintShots(batch)
      setSprintIndex(0)
      setKeptCount(0)
      setTrashedCount(0)
      setStage('cleanup')
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Could not start cleanup sprint',
        description: normalizeApiError(error).message,
      })
    } finally {
      setStarting(false)
    }
  }

  async function handlePuzzleAnswer() {
    if (!session) return
    if (qIndex === 0 && puzzle) {
      if (!puzzleOptionPick) return
      const isRight = puzzleOptionPick === puzzle.correct_answer
      const nextCorrect = isRight ? correctCount + 1 : correctCount
      setCorrectCount(nextCorrect)
      try {
        await gameService.completePuzzleStage(puzzle.puzzle_id, session.id)
      } catch {
        // Non-fatal
      }
      if (questions.length > 0) {
        setQIndex(1)
        setPuzzleOptionPick(null)
      } else {
        await finishPuzzleSession(nextCorrect, 1)
      }
      return
    }

    const activeQuestion = questions[qIndex - (puzzle ? 1 : 0)]
    if (!activeQuestion || !selectedAnswer) return
    const isRight = selectedAnswer === activeQuestion.correct_answer
    const nextCorrect = isRight ? correctCount + 1 : correctCount
    setCorrectCount(nextCorrect)

    const totalQ = (puzzle ? 1 : 0) + questions.length
    if (qIndex + 1 < totalQ) {
      setQIndex(qIndex + 1)
      setSelectedAnswer(null)
    } else {
      await finishPuzzleSession(nextCorrect, totalQ)
    }
  }

  async function finishPuzzleSession(finalCorrect: number, totalQuestions: number) {
    if (!session) return
    setActionBusy(true)
    try {
      const today = new Date().toISOString().slice(0, 10)
      const res = await gameService.completePuzzle({
        session_id: session.id,
        puzzle_type: 'mixed_challenge',
        difficulty: 'medium',
        question_count: totalQuestions,
        correct_answers: finalCorrect,
        incorrect_answers: Math.max(0, totalQuestions - finalCorrect),
        score: finalCorrect * 20,
        client_date: today,
      })
      setSession(res.session)
      setStreak(res.streak)
      setStage('summary')
      reloadLobby()
      showToast({ tone: 'success', title: 'Daily Challenge completed!' })
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Failed to save challenge score',
        description: normalizeApiError(error).message,
      })
    } finally {
      setActionBusy(false)
    }
  }

  async function handleSprintDecision(decision: 'KEEP' | 'DELETE') {
    const shot = sprintShots[sprintIndex]
    if (!session || !shot) return
    setActionBusy(true)
    try {
      await gameService.recordCleanupDecision({
        session_id: session.id,
        screenshot_id: shot.id,
        decision,
        operation_status: 'SUCCESS',
      })
      if (decision === 'KEEP') {
        await screenshotService.update(shot.id, { is_kept: true })
        setKeptCount((c) => c + 1)
      } else {
        await screenshotService.moveToTrash(shot.id)
        setTrashedCount((c) => c + 1)
      }

      if (sprintIndex + 1 < sprintShots.length) {
        setSprintIndex((idx) => idx + 1)
      } else {
        const today = new Date().toISOString().slice(0, 10)
        const done = await gameService.completeCleanup(session.id, today)
        setSession(done.session)
        setStreak(done.streak)
        setStage('summary')
        reloadLobby()
        showToast({ tone: 'success', title: 'Cleanup sprint completed!' })
      }
    } catch (error) {
      showToast({
        tone: 'error',
        title: 'Decision failed',
        description: normalizeApiError(error).message,
      })
    } finally {
      setActionBusy(false)
    }
  }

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

  const currentQuestion =
    stage === 'puzzle' && (puzzle ? qIndex > 0 : true)
      ? questions[qIndex - (puzzle ? 1 : 0)]
      : null

  return (
    <div className="space-y-6">
      <SectionHeader
        eyebrow="Gamification"
        title="Daily Cleanup Challenge"
        subtitle="Keep your daily streak alive with a quick puzzle or rapid Keep vs Trash sprint."
        action={
          <div className="flex items-center gap-3">
            <PocketDollMascot size="md" mood="happy" />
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
              hint={streak?.last_completed_date ? `Last played ${streak.last_completed_date}` : 'Start today!'}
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

          <div className="grid gap-6 md:grid-cols-2">
            <Card elevated padding="lg" className="flex flex-col justify-between space-y-4">
              <div className="space-y-2">
                <Badge tone="gold" icon={<Sparkles className="h-3 w-3" />}>
                  Mode 1 · Keep vs Trash Sprint
                </Badge>
                <h2 className="text-lg font-semibold text-white">5-Screenshot Rapid Review</h2>
                <p className="text-xs leading-relaxed text-slate-muted">
                  Review up to 5 active screenshots one by one — Keep important items or move
                  clutter straight into 30-day Trash.
                </p>
              </div>
              {availableShots.length > 0 ? (
                <Button
                  variant="primary"
                  size="md"
                  leftIcon={<Play className="h-4 w-4" />}
                  onClick={handleStartCleanupSprint}
                  isLoading={starting}
                >
                  Start Cleanup Sprint ({Math.min(5, availableShots.length)} ready)
                </Button>
              ) : (
                <Link to={ROUTES.SCAN}>
                  <Button variant="secondary" size="md" leftIcon={<ScanLine className="h-4 w-4" />}>
                    Scan Screenshots First
                  </Button>
                </Link>
              )}
            </Card>

            <Card elevated padding="lg" className="flex flex-col justify-between space-y-4">
              <div className="space-y-2">
                <Badge tone="amber" icon={<Brain className="h-3 w-3" />}>
                  Mode 2 · Visual Puzzle &amp; Trivia
                </Badge>
                <h2 className="text-lg font-semibold text-white">Daily Mind Spark</h2>
                <p className="text-xs leading-relaxed text-slate-muted">
                  Solve a server-generated visual logic puzzle and quick trivia questions to earn
                  points and keep your daily streak active even with an empty inbox.
                </p>
              </div>
              <Button
                variant="primary"
                size="md"
                leftIcon={<Play className="h-4 w-4" />}
                onClick={handleStartPuzzleChallenge}
                isLoading={starting}
              >
                Start Puzzle Challenge
              </Button>
            </Card>
          </div>

          <div className="space-y-3">
            <SectionHeader eyebrow="History" title="Past Sessions" />
            <DataTable
              data={history}
              columns={historyColumns}
              getRowKey={(row) => row.id}
              emptyTitle="No sessions yet"
              emptyDescription="Complete a Cleanup Sprint or Puzzle Challenge to log your first session."
            />
          </div>
        </>
      ) : stage === 'puzzle' ? (
        <Card elevated padding="lg" className="mx-auto max-w-2xl space-y-5">
          {qIndex === 0 && puzzle ? (
            <>
              <div className="flex items-center justify-between">
                <Badge tone="gold">Visual Puzzle · {puzzle.difficulty}</Badge>
                <span className="text-xs text-slate-dim">Stage 1 of {1 + questions.length}</span>
              </div>
              <h2 className="text-xl font-semibold text-white">{puzzle.title}</h2>
              <p className="text-sm text-slate-muted">{puzzle.instructions}</p>

              <div className="grid gap-3 sm:grid-cols-2">
                {puzzle.options.map((opt) => (
                  <button
                    key={opt.id}
                    type="button"
                    onClick={() => setPuzzleOptionPick(opt.id)}
                    className={cn(
                      'rounded-2xl border p-4 text-left text-sm font-medium transition-colors cursor-pointer',
                      puzzleOptionPick === opt.id
                        ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                        : 'border-midnight-border bg-midnight-secondary text-white hover:border-gold-primary/40'
                    )}
                  >
                    {opt.symbol ? <span className="mr-2">{opt.symbol}</span> : null}
                    {opt.label}
                  </button>
                ))}
              </div>
            </>
          ) : currentQuestion ? (
            <>
              <div className="flex items-center justify-between">
                <Badge tone="amber">Question</Badge>
                <span className="text-xs text-slate-dim">
                  Stage {qIndex + 1} of {(puzzle ? 1 : 0) + questions.length}
                </span>
              </div>
              <h2 className="text-lg font-semibold text-white">{currentQuestion.question}</h2>
              <div className="space-y-2.5">
                {currentQuestion.options.map((opt) => (
                  <button
                    key={opt}
                    type="button"
                    onClick={() => setSelectedAnswer(opt)}
                    className={cn(
                      'w-full rounded-2xl border px-4 py-3 text-left text-sm transition-colors cursor-pointer',
                      selectedAnswer === opt
                        ? 'border-gold-primary bg-gold-primary/15 text-gold-primary'
                        : 'border-midnight-border bg-midnight-secondary text-white hover:border-gold-primary/40'
                    )}
                  >
                    {opt}
                  </button>
                ))}
              </div>
            </>
          ) : null}

          <div className="flex justify-between pt-2">
            <Button variant="ghost" onClick={() => setStage('lobby')}>
              Exit
            </Button>
            <Button
              variant="primary"
              onClick={handlePuzzleAnswer}
              disabled={qIndex === 0 ? !puzzleOptionPick : !selectedAnswer}
              isLoading={actionBusy}
            >
              Submit Answer
            </Button>
          </div>
        </Card>
      ) : stage === 'cleanup' && sprintShots[sprintIndex] ? (
        <Card elevated padding="lg" className="mx-auto max-w-xl space-y-5">
          <div className="flex items-center justify-between">
            <Badge tone="gold">
              Card {sprintIndex + 1} of {sprintShots.length}
            </Badge>
            <CategoryBadge category={sprintShots[sprintIndex].category || 'Other'} />
          </div>

          <ProtectedScreenshotThumb
            screenshotId={sprintShots[sprintIndex].id}
            alt={sprintShots[sprintIndex].extracted_title || sprintShots[sprintIndex].file_name}
            className="h-64 w-full rounded-2xl border border-midnight-border object-contain bg-midnight-bg"
          />

          <div className="space-y-1">
            <p className="text-base font-semibold text-white">
              {sprintShots[sprintIndex].extracted_title || sprintShots[sprintIndex].file_name}
            </p>
            <p className="text-xs text-slate-muted">
              {sprintShots[sprintIndex].summary || sprintShots[sprintIndex].ocr_text || 'Decide Keep or Trash'}
            </p>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <Button
              variant="danger"
              size="lg"
              leftIcon={<Trash2 className="h-4 w-4" />}
              onClick={() => handleSprintDecision('DELETE')}
              isLoading={actionBusy}
            >
              Move to Trash
            </Button>
            <Button
              variant="primary"
              size="lg"
              leftIcon={<BookmarkCheck className="h-4 w-4" />}
              onClick={() => handleSprintDecision('KEEP')}
              isLoading={actionBusy}
            >
              Keep Safe
            </Button>
          </div>
        </Card>
      ) : (
        <EmptyState
          icon={<CheckCircle2 className="h-7 w-7 text-success" />}
          title="Challenge Complete!"
          description={`Current streak: ${streak?.current_streak ?? 1} day(s). ${
            session?.game_type === 'CLEANUP'
              ? `Kept ${keptCount}, moved ${trashedCount} to Trash.`
              : `Answered ${correctCount} correctly.`
          }`}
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
    </div>
  )
}
