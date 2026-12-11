package com.example.snaptask.data.game

enum class GameType {
    CLEANUP,
    PUZZLE
}

enum class GameSessionStatus {
    IN_PROGRESS,
    COMPLETED,
    ABANDONED
}

enum class CleanupDecisionType {
    KEEP,
    DELETE
}

enum class DecisionOperationStatus {
    SUCCESS,
    FAILED,
    CANCELLED
}

enum class PuzzleCategory(val id: String, val displayName: String, val description: String) {
    PICTURE_PUZZLES("picture_puzzles", "Picture Puzzles", "Visual geometry, grids, clocks, and spatial challenges"),
    GENERAL_KNOWLEDGE("general_knowledge", "General Knowledge", "Science, geography, history, inventions, and trivia"),
    LOGICAL_REASONING("logical_reasoning", "Logical Reasoning", "Syllogisms, ciphers, deductions, and logic"),
    RIDDLES("riddles", "Riddles", "Wordplay and lateral-thinking brain teasers"),
    PATTERN_RECOGNITION("pattern_recognition", "Pattern Recognition", "Numeric, geometric, and symbol progressions"),
    AI_RELATED("ai_related", "AI-Related Questions", "Machine learning, OCR, NLP, and neural concepts"),
    ODD_ONE_OUT("odd_one_out", "Odd One Out", "Spot the visual item that breaks the group rule"),
    MISSING_PIECE("missing_piece", "Missing Piece", "Complete visual matrices and ordered diagrams"),
    GUESS_OBJECT("guess_object", "Guess the Object", "Identify objects from functional and visual clues"),
    IMAGE_IDENTIFICATION("image_identification", "Image Identification", "Classify documents, emblems, hazards, and charts"),
}

enum class PuzzleDifficulty(val id: String, val displayName: String) {
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard")
}

sealed class GameFetchResult<out T> {
    data class Success<T>(val data: T) : GameFetchResult<T>()
    data class Empty(val message: String) : GameFetchResult<Nothing>()
    data class Error(val message: String, val isNetworkError: Boolean = false) : GameFetchResult<Nothing>()
}

data class GameSession(
    val id: Long = 0,
    val remoteId: Long? = null,
    val gameType: GameType,
    val status: GameSessionStatus = GameSessionStatus.IN_PROGRESS,
    val totalItems: Int = 5,
    val completedItems: Int = 0,
    val score: Int = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
)

data class CleanupDecisionRecord(
    val id: Long = 0,
    val sessionId: Long,
    val screenshotUri: String,
    val screenshotId: Long? = null,
    val decision: CleanupDecisionType,
    val operationStatus: DecisionOperationStatus = DecisionOperationStatus.SUCCESS,
    val decidedAt: Long = System.currentTimeMillis(),
)

data class PuzzleQuestion(
    val id: String,
    val title: String? = null,
    val question: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String,
    val difficulty: String = "medium",
    val type: String = "general_knowledge",
    val visualSubtype: String? = null,
    val visualHint: String? = null,
    val imageRef: String? = null,
    val imageUrl: String? = null,
    val patternSequence: List<String>? = null,
)

data class PuzzleResultRecord(
    val id: Long = 0,
    val sessionId: Long,
    val puzzleType: String,
    val difficulty: String,
    val questionCount: Int = 5,
    val correctAnswers: Int,
    val incorrectAnswers: Int,
    val score: Int,
    val completedAt: Long = System.currentTimeMillis(),
)

data class GameStreak(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastCompletedDate: String? = null,
)

data class StreakDay(
    val id: Long = 0,
    val completionDate: String, // YYYY-MM-DD
    val qualifyingGameType: GameType,
    val createdAt: Long = System.currentTimeMillis(),
)

enum class VisualPuzzleType(val id: String, val displayName: String) {
    JIGSAW("jigsaw", "Jigsaw Picture Puzzle"),
    MISSING_PIECE("missing_piece", "Missing-Piece Puzzle"),
    ODD_ONE_OUT("odd_one_out", "Odd-One-Out"),
    GUESS_OBJECT("guess_object", "Guess the Object"),
    PATTERN_RECOGNITION("pattern_recognition", "Visual Pattern Recognition"),
    LOGICAL_REASONING("logical_reasoning", "Picture-based Logical Reasoning"),
    IMAGE_IDENTIFICATION("image_identification", "Image Identification");

    companion object {
        fun fromId(id: String): VisualPuzzleType =
            values().firstOrNull { it.id.equals(id, ignoreCase = true) } ?: JIGSAW
    }
}

data class VisualPuzzleOption(
    val id: String,
    val label: String,
    val iconName: String? = null,
    val symbol: String? = null,
    val colorHex: String? = null,
)

data class JigsawQuadrantPiece(
    val id: Int,
    val label: String,
    val iconName: String,
    val symbol: String? = null,
    val colorHex: String,
)

data class VisualPuzzleModel(
    val puzzleId: String,
    val type: VisualPuzzleType,
    val gameType: String = type.id,
    val title: String,
    val instructions: String,
    val images: List<String> = emptyList(),
    val imageRef: String? = null,
    val imageUrl: String? = null,
    val options: List<VisualPuzzleOption> = emptyList(),
    val correctAnswer: String,
    val difficulty: String = "medium",
    val explanation: String,
    val puzzleData: Map<String, Any>? = null,
    val jigsawPieces: List<JigsawQuadrantPiece> = emptyList(),
    val initialJigsawOrder: List<Int> = listOf(1, 0, 3, 2),
)
