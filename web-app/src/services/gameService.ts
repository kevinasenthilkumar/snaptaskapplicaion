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

  generatePuzzle(difficulty = 'medium', sessionId?: number): Promise<GeneratedPuzzle> {
    return unwrapApi(
      apiClient.post('/game/puzzle/generate', {
        difficulty,
        session_id: sessionId,
      })
    )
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

  getQuestions(
    puzzleType = 'general_knowledge',
    difficulty = 'medium',
    count = 5,
    excludedIds: string[] = []
  ): Promise<{ puzzle_type: string; difficulty: string; count: number; questions: PuzzleQuestion[] }> {
    return unwrapApi(
      apiClient.post('/game/questions', {
        puzzle_type: puzzleType,
        difficulty,
        count,
        excluded_ids: excludedIds,
      })
    )
  },
}
