package com.example.snaptask.data.network

import com.google.gson.annotations.SerializedName

data class StartSessionRequest(
    @SerializedName("game_type") val gameType: String,
    @SerializedName("total_items") val totalItems: Int = 5,
)

data class GameSessionDto(
    @SerializedName("id") val id: Long,
    @SerializedName("user_id") val userId: Long,
    @SerializedName("game_type") val gameType: String,
    @SerializedName("status") val status: String,
    @SerializedName("total_items") val totalItems: Int,
    @SerializedName("completed_items") val completedItems: Int,
    @SerializedName("score") val score: Int,
)

data class CleanupDecisionRequest(
    @SerializedName("session_id") val sessionId: Long,
    @SerializedName("screenshot_id") val screenshotId: Long? = null,
    @SerializedName("local_uri") val localUri: String? = null,
    @SerializedName("decision") val decision: String,
    @SerializedName("operation_status") val operationStatus: String = "SUCCESS",
)

data class CleanupDecisionResponseDto(
    @SerializedName("decision_id") val decisionId: Long,
    @SerializedName("session") val session: GameSessionDto?,
)

data class CompleteCleanupRequest(
    @SerializedName("session_id") val sessionId: Long,
    @SerializedName("client_date") val clientDate: String? = null,
)

data class CompletePuzzleRequest(
    @SerializedName("session_id") val sessionId: Long,
    @SerializedName("puzzle_type") val puzzleType: String,
    @SerializedName("difficulty") val difficulty: String,
    @SerializedName("question_count") val questionCount: Int = 5,
    @SerializedName("correct_answers") val correctAnswers: Int,
    @SerializedName("incorrect_answers") val incorrectAnswers: Int,
    @SerializedName("score") val score: Int,
    @SerializedName("client_date") val clientDate: String? = null,
)

data class CompleteSessionResponseDto(
    @SerializedName("session") val session: GameSessionDto?,
    @SerializedName("streak") val streak: GameStreakDto?,
)

data class GameStreakDto(
    @SerializedName("current_streak") val currentStreak: Int,
    @SerializedName("longest_streak") val longestStreak: Int,
    @SerializedName("last_completed_date") val lastCompletedDate: String?,
    @SerializedName("streak_days") val streakDays: List<StreakDayDto> = emptyList(),
)

data class StreakDayDto(
    @SerializedName("id") val id: Long,
    @SerializedName("completion_date") val completionDate: String,
    @SerializedName("qualifying_game_type") val qualifyingGameType: String,
)

data class QuestionsResponseDto(
    @SerializedName("puzzle_type") val puzzleType: String,
    @SerializedName("difficulty") val difficulty: String,
    @SerializedName("count") val count: Int,
    @SerializedName("source") val source: String? = null,
    @SerializedName("questions") val questions: List<PuzzleQuestionNetworkDto> = emptyList(),
)

data class PuzzleQuestionNetworkDto(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String? = null,
    @SerializedName("question") val question: String,
    @SerializedName("options") val options: List<String>,
    @SerializedName("correct_answer") val correctAnswer: String,
    @SerializedName("explanation") val explanation: String,
    @SerializedName("difficulty") val difficulty: String,
    @SerializedName("type") val type: String,
    @SerializedName("visual_subtype") val visualSubtype: String? = null,
    @SerializedName("visual_hint") val visualHint: String? = null,
    @SerializedName("image_ref") val imageRef: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
)

data class GeneratePuzzleRequest(
    @SerializedName("excluded_puzzle_ids") val excludedPuzzleIds: List<String> = emptyList(),
    @SerializedName("excluded_types") val excludedTypes: List<String> = emptyList(),
    @SerializedName("preferred_type") val preferredType: String? = null,
    @SerializedName("difficulty") val difficulty: String = "medium",
    @SerializedName("session_id") val sessionId: Long? = null,
)

data class PuzzleOptionDto(
    @SerializedName("id") val id: String,
    @SerializedName("label") val label: String,
    @SerializedName("icon") val icon: String? = null,
    @SerializedName("symbol") val symbol: String? = null,
    @SerializedName("color") val color: String? = null,
)

data class GeneratedPuzzleDto(
    @SerializedName("puzzle_id") val puzzleId: String,
    @SerializedName("type") val type: String,
    @SerializedName("game_type") val gameType: String? = null,
    @SerializedName("title") val title: String,
    @SerializedName("instructions") val instructions: String,
    @SerializedName("images") val images: List<String> = emptyList(),
    @SerializedName("image_ref") val imageRef: String? = null,
    @SerializedName("image_url") val imageUrl: String? = null,
    @SerializedName("options") val options: List<PuzzleOptionDto> = emptyList(),
    @SerializedName("correct_answer") val correctAnswer: String,
    @SerializedName("difficulty") val difficulty: String = "medium",
    @SerializedName("explanation") val explanation: String,
    @SerializedName("puzzle_data") val puzzleData: Map<String, Any>? = null,
)

data class CompletePuzzleStageRequest(
    @SerializedName("puzzle_id") val puzzleId: String,
    @SerializedName("session_id") val sessionId: Long? = null,
)
