import { apiClient, unwrapApi } from '@/services/apiClient'
import type {
  GameSession,
  GameStreak,
  GeneratedPuzzle,
  PuzzleQuestion,
} from '@/types/api'

export interface CleanupDecisionPayload {
  session_id: number
  screenshot_id?: number | null
  local_uri?: string | null
  decision: 'KEEP' | 'DELETE'
  operation_status?: 'SUCCESS' | 'FAILED' | 'CANCELLED'
}

export interface CompletePuzzlePayload {
  session_id: number
  puzzle_type: string
  difficulty: string
  question_count: number
  correct_answers: number
  incorrect_answers: number
  score: number
  client_date?: string
}

const RECENT_IDS_KEY = 'snaptask_web_recent_puzzle_ids'
const RECENT_TYPES_KEY = 'snaptask_web_recent_puzzle_types'

function readRecentList(key: string): string[] {
  try {
    const raw = localStorage.getItem(key)
    const parsed = raw ? JSON.parse(raw) : []
    return Array.isArray(parsed) ? parsed.map(String) : []
  } catch {
    return []
  }
}

function recordRecentItem(key: string, value: string, maxLen: number): void {
  try {
    const next = [...readRecentList(key).filter((v) => v !== value), value].slice(-maxLen)
    localStorage.setItem(key, JSON.stringify(next))
  } catch {
    // Ignore storage restriction
  }
}

export const gameService = {
  startSession(gameType: 'CLEANUP' | 'PUZZLE' = 'CLEANUP', totalItems = 5): Promise<GameSession> {
    return unwrapApi(
      apiClient.post('/game/session/start', {
        game_type: gameType,
        total_items: totalItems,
      })
    )
  },

  recordCleanupDecision(
    payload: CleanupDecisionPayload
  ): Promise<{ decision_id: number; session: GameSession }> {
    return unwrapApi(apiClient.post('/game/cleanup/decision', payload))
  },

  completeCleanup(
    sessionId: number,
    clientDate?: string
  ): Promise<{ session: GameSession; streak: GameStreak }> {
    return unwrapApi(
      apiClient.post('/game/cleanup/complete', {
        session_id: sessionId,
        client_date: clientDate,
      })
    )
  },

  completePuzzle(
    payload: CompletePuzzlePayload
  ): Promise<{ session: GameSession; streak: GameStreak }> {
    return unwrapApi(apiClient.post('/game/puzzle/complete', payload))
  },

  async generatePuzzle(
    difficulty: 'easy' | 'medium' | 'hard' = 'medium',
    sessionId?: number,
    preferredType?: string
  ): Promise<GeneratedPuzzle> {
    const excludedIds = readRecentList(RECENT_IDS_KEY)
    const excludedTypes = preferredType ? [] : readRecentList(RECENT_TYPES_KEY)
    const puzzle = await unwrapApi<GeneratedPuzzle>(
      apiClient.post('/game/puzzle/generate', {
        difficulty,
        session_id: sessionId,
        preferred_type: preferredType || undefined,
        excluded_puzzle_ids: excludedIds,
        excluded_types: excludedTypes,
      })
    )
    recordRecentItem(RECENT_IDS_KEY, puzzle.puzzle_id, 30)
    recordRecentItem(RECENT_TYPES_KEY, puzzle.type, 2)
    return puzzle
  },

  completePuzzleStage(
    puzzleId: string,
    sessionId?: number
  ): Promise<{ success: boolean; puzzle_id: string }> {
    return unwrapApi(
      apiClient.post('/game/puzzle/complete-stage', {
        puzzle_id: puzzleId,
        session_id: sessionId,
      })
    )
  },

  getStreak(): Promise<GameStreak> {
    return unwrapApi(apiClient.get('/game/streak'))
  },

  getHistory(): Promise<Array<GameSession & { puzzle_type?: string; correct_answers?: number; difficulty?: string }>> {
    return unwrapApi(apiClient.get('/game/history'))
  },

  async getQuestions(
    puzzleType = 'general_knowledge',
    difficulty: 'easy' | 'medium' | 'hard' = 'medium',
    count = 5,
    extraExcludedIds: string[] = []
  ): Promise<{ puzzle_type: string; difficulty: string; count: number; source?: string; questions: PuzzleQuestion[] }> {
    const excluded = Array.from(new Set([...readRecentList(RECENT_IDS_KEY), ...extraExcludedIds]))
    const res = await unwrapApi<{
      puzzle_type: string
      difficulty: string
      count: number
      source?: string
      questions: PuzzleQuestion[]
    }>(
      apiClient.get('/game/questions', {
        params: {
          puzzle_type: puzzleType,
          difficulty,
          count,
          excluded_ids: excluded.length > 0 ? excluded.join(',') : undefined,
        },
      })
    )
    for (const q of res.questions ?? []) {
      recordRecentItem(RECENT_IDS_KEY, q.id, 30)
    }
    return res
  },
}
