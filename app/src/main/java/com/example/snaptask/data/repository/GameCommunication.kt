package com.example.snaptask.data.repository

import com.example.snaptask.data.cleaner.MediaCleaner
import com.example.snaptask.data.game.*
import com.example.snaptask.data.local.AppDatabase
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Central communication layer connecting SnapTask's Android Game UI & ViewModels
 * to the MySQL-backed PHP REST API (`game_questions`, `game_sessions`, `game_streaks`).
 *
 * Game questions and visual puzzles are fetched dynamically from MySQL via Retrofit;
 * hardcoded Kotlin question banks have been removed so database updates appear immediately
 * without app rebuilds, and API/offline errors are surfaced transparently.
 */
class GameCommunication(
    private val apiService: ApiService,
    val database: AppDatabase,
    val mediaCleaner: MediaCleaner,
) {
    private val _streakState = MutableStateFlow(GameStreak(0, 0, null))
    val streakState: StateFlow<GameStreak> = _streakState.asStateFlow()

    fun resetStreakState() {
        _streakState.value = GameStreak(0, 0, null)
    }

    suspend fun refreshStreak(): GameStreak = withContext(Dispatchers.IO) {
        val localStreak = database.getGameStreak()
        _streakState.value = localStreak

        try {
            val response = apiService.getGameStreak()
            if (response.isSuccessful && response.body()?.data != null) {
                val data = response.body()!!.data!!
                val remoteStreak = GameStreak(
                    currentStreak = data.currentStreak,
                    longestStreak = data.longestStreak,
                    lastCompletedDate = data.lastCompletedDate
                )
                if (localStreak.lastCompletedDate == null || remoteStreak.currentStreak >= localStreak.currentStreak) {
                    _streakState.value = remoteStreak
                }
            }
        } catch (_: Exception) {}

        _streakState.value
    }

    suspend fun getRandomScreenshotsForCleanup(limit: Int = 5): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        database.getRandomActiveScreenshots(limit)
    }

    suspend fun startCleanupSession(totalItems: Int = 5): Long = withContext(Dispatchers.IO) {
        var remoteSessionId: Long? = null
        try {
            val resp = apiService.startGameSession(StartSessionRequest(gameType = "CLEANUP", totalItems = totalItems))
            if (resp.isSuccessful && resp.body()?.data != null) {
                remoteSessionId = resp.body()!!.data!!.id
            }
        } catch (_: Exception) {}

        database.createGameSession(GameType.CLEANUP, totalItems, remoteSessionId)
    }

    suspend fun recordKeepDecision(
        sessionId: Long,
        screenshot: LocalScreenshotEntity
    ) = withContext(Dispatchers.IO) {
        database.recordCleanupDecision(
            sessionId = sessionId,
            uri = screenshot.contentUri,
            screenshotId = screenshot.id,
            decision = CleanupDecisionType.KEEP,
            status = DecisionOperationStatus.SUCCESS
        )
    }

    suspend fun recordDeleteDecision(
        sessionId: Long,
        screenshot: LocalScreenshotEntity,
        status: DecisionOperationStatus
    ) = withContext(Dispatchers.IO) {
        database.recordCleanupDecision(
            sessionId = sessionId,
            uri = screenshot.contentUri,
            screenshotId = screenshot.id,
            decision = CleanupDecisionType.DELETE,
            status = status
        )
    }

    suspend fun completeCleanupSession(sessionId: Long): GameStreak = withContext(Dispatchers.IO) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        database.updateGameSessionProgress(sessionId, 5, 0, GameSessionStatus.COMPLETED)
        val updatedStreak = database.updateStreakOnGameCompleted(GameType.CLEANUP, today)
        _streakState.value = updatedStreak

        try {
            apiService.completeCleanupSession(
                CompleteCleanupRequest(
                    sessionId = sessionId,
                    clientDate = today
                )
            )
        } catch (_: Exception) {}

        updatedStreak
    }

    suspend fun startPuzzleSession(): Long = withContext(Dispatchers.IO) {
        var remoteSessionId: Long? = null
        try {
            val resp = apiService.startGameSession(StartSessionRequest(gameType = "PUZZLE", totalItems = 5))
            if (resp.isSuccessful && resp.body()?.data != null) {
                remoteSessionId = resp.body()!!.data!!.id
            }
        } catch (_: Exception) {}

        database.createGameSession(GameType.PUZZLE, 5, remoteSessionId)
    }

    /**
     * Fetches quiz/puzzle questions directly from MySQL via `/api/v1/game/questions`.
     * Never silently replaces failed backend calls with hardcoded Kotlin questions.
     */
    suspend fun fetchPuzzleQuestions(
        category: PuzzleCategory,
        difficulty: PuzzleDifficulty,
        count: Int = 5
    ): GameFetchResult<List<PuzzleQuestion>> = withContext(Dispatchers.IO) {
        val recentIds = database.getRecentPuzzleIds(30)
        val excludedParam = recentIds.takeIf { it.isNotEmpty() }?.joinToString(",")

        try {
            val response = apiService.getPuzzleQuestions(
                puzzleType = category.id,
                difficulty = difficulty.id,
                count = count,
                excludedIds = excludedParam
            )

            if (!response.isSuccessful) {
                val msg = when (response.code()) {
                    401 -> "Please sign in again to load database questions."
                    404 -> "Game questions endpoint not found on server."
                    else -> "Server error (${response.code()}) while loading ${category.displayName}."
                }
                return@withContext GameFetchResult.Error(msg)
            }

            val payload = response.body()?.data
                ?: return@withContext GameFetchResult.Error("Invalid response received from game server.")

            if (payload.questions.isEmpty()) {
                return@withContext GameFetchResult.Empty(
                    "No ${difficulty.displayName} questions available for ${category.displayName}."
                )
            }

            val mapped = payload.questions.map { dto ->
                database.recordPuzzleDisplayed(
                    puzzleId = dto.id,
                    puzzleType = dto.type,
                    title = dto.title ?: dto.question.take(64),
                    difficulty = dto.difficulty
                )
                PuzzleQuestion(
                    id = dto.id,
                    title = dto.title,
                    question = dto.question,
                    options = dto.options,
                    correctAnswer = dto.correctAnswer,
                    explanation = dto.explanation,
                    difficulty = dto.difficulty,
                    type = dto.type,
                    visualSubtype = dto.visualSubtype,
                    visualHint = dto.visualHint,
                    imageRef = dto.imageRef,
                    imageUrl = dto.imageUrl,
                )
            }

            GameFetchResult.Success(mapped)
        } catch (e: IOException) {
            GameFetchResult.Error(
                "Unable to connect to SnapTask server (${e.localizedMessage ?: "offline"}). Connect to load questions from MySQL.",
                isNetworkError = true
            )
        } catch (e: Exception) {
            GameFetchResult.Error("Failed to parse game questions: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    suspend fun completePuzzleSession(
        sessionId: Long,
        category: PuzzleCategory,
        difficulty: PuzzleDifficulty,
        count: Int,
        correct: Int,
        incorrect: Int,
        score: Int
    ): GameStreak = withContext(Dispatchers.IO) {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        database.recordPuzzleResult(
            sessionId = sessionId,
            puzzleType = category.id,
            difficulty = difficulty.id,
            questionCount = count,
            correctAnswers = correct,
            incorrectAnswers = incorrect,
            score = score
        )
        database.updateGameSessionProgress(sessionId, count, score, GameSessionStatus.COMPLETED)
        val updatedStreak = database.updateStreakOnGameCompleted(GameType.PUZZLE, today)
        _streakState.value = updatedStreak

        try {
            apiService.completePuzzleSession(
                CompletePuzzleRequest(
                    sessionId = sessionId,
                    puzzleType = category.id,
                    difficulty = difficulty.id,
                    questionCount = count,
                    correctAnswers = correct,
                    incorrectAnswers = incorrect,
                    score = score,
                    clientDate = today
                )
            )
        } catch (_: Exception) {}

        updatedStreak
    }

    suspend fun getStreakDays(): List<StreakDay> = withContext(Dispatchers.IO) {
        database.getStreakDays()
    }

    /**
     * Fetches a randomized visual puzzle directly from MySQL via `/api/v1/game/puzzle/generate`.
     * Tracks served IDs locally and remotely to avoid back-to-back repetition.
     */
    suspend fun generateOrFetchPuzzle(
        sessionId: Long? = null,
        difficulty: PuzzleDifficulty = PuzzleDifficulty.MEDIUM,
        preferredType: String? = null
    ): GameFetchResult<VisualPuzzleModel> = withContext(Dispatchers.IO) {
        val excludedIds = database.getRecentPuzzleIds(30)
        val excludedTypes = database.getRecentPuzzleTypes(2)

        try {
            val response = apiService.generatePuzzle(
                GeneratePuzzleRequest(
                    excludedPuzzleIds = excludedIds,
                    excludedTypes = excludedTypes,
                    preferredType = preferredType,
                    difficulty = difficulty.id,
                    sessionId = sessionId
                )
            )

            if (!response.isSuccessful) {
                if (response.code() == 404) {
                    return@withContext GameFetchResult.Empty("No active visual puzzles found in the database.")
                }
                val msg = if (response.code() == 401) {
                    "Session expired. Please sign in again to load visual puzzles."
                } else {
                    "Server error (${response.code()}) while loading visual puzzle."
                }
                return@withContext GameFetchResult.Error(msg)
            }

            val dto = response.body()?.data
                ?: return@withContext GameFetchResult.Empty("No visual puzzle payload returned from server.")

            val model = mapDtoToVisualPuzzle(dto)
            database.recordPuzzleDisplayed(
                puzzleId = model.puzzleId,
                puzzleType = model.type.id,
                title = model.title,
                difficulty = model.difficulty
            )

            GameFetchResult.Success(model)
        } catch (e: IOException) {
            GameFetchResult.Error(
                "Offline or unreachable server (${e.localizedMessage ?: "network error"}). Connect to fetch visual puzzles from MySQL.",
                isNetworkError = true
            )
        } catch (e: Exception) {
            GameFetchResult.Error("Could not load visual puzzle: ${e.localizedMessage ?: "invalid payload"}")
        }
    }

    suspend fun completePuzzleStage(puzzleId: String, sessionId: Long? = null) = withContext(Dispatchers.IO) {
        database.recordPuzzleCompleted(puzzleId)
        try {
            apiService.completePuzzleStage(CompletePuzzleStageRequest(puzzleId, sessionId))
        } catch (_: Exception) {}
    }

    private fun mapDtoToVisualPuzzle(dto: GeneratedPuzzleDto): VisualPuzzleModel {
        val puzzleType = VisualPuzzleType.fromId(dto.type)
        val options = dto.options.map {
            VisualPuzzleOption(
                id = it.id,
                label = it.label,
                iconName = it.icon,
                symbol = it.symbol,
                colorHex = it.color
            )
        }

        var jigsawPieces = emptyList<JigsawQuadrantPiece>()
        var initialOrder = listOf(1, 0, 3, 2)

        if (puzzleType == VisualPuzzleType.JIGSAW && dto.puzzleData != null) {
            val piecesRaw = dto.puzzleData["pieces"] as? List<*>
            if (piecesRaw != null) {
                jigsawPieces = piecesRaw.mapIndexedNotNull { index, item ->
                    val map = item as? Map<*, *> ?: return@mapIndexedNotNull null
                    val id = (map["id"] as? Number)?.toInt() ?: index
                    val label = map["label"] as? String ?: "Piece ${id + 1}"
                    val icon = map["icon"] as? String ?: "ic_images_emblem"
                    val symbol = map["symbol"] as? String
                    val color = map["color"] as? String ?: "0xFFF0F4FF"
                    JigsawQuadrantPiece(id, label, icon, symbol, color)
                }
            }
            val orderRaw = dto.puzzleData["initial_order"] as? List<*>
            if (orderRaw != null) {
                val parsed = orderRaw.mapNotNull { (it as? Number)?.toInt() }
                if (parsed.size == 4 && parsed != listOf(0, 1, 2, 3)) {
                    initialOrder = parsed
                }
            }
        }

        // Derive jigsaw pieces from structured options if puzzleData["pieces"] wasn't provided separately
        if (puzzleType == VisualPuzzleType.JIGSAW && jigsawPieces.isEmpty() && options.size == 4) {
            jigsawPieces = options.mapIndexed { idx, opt ->
                JigsawQuadrantPiece(
                    id = opt.id.toIntOrNull() ?: idx,
                    label = opt.label,
                    iconName = opt.iconName ?: "ic_images_emblem",
                    symbol = opt.symbol,
                    colorHex = opt.colorHex ?: "0xFFF0F4FF"
                )
            }
        }

        return VisualPuzzleModel(
            puzzleId = dto.puzzleId,
            type = puzzleType,
            gameType = dto.gameType ?: dto.type,
            title = dto.title,
            instructions = dto.instructions,
            images = dto.images,
            imageRef = dto.imageRef,
            imageUrl = dto.imageUrl,
            options = options,
            correctAnswer = dto.correctAnswer,
            difficulty = dto.difficulty,
            explanation = dto.explanation,
            puzzleData = dto.puzzleData,
            jigsawPieces = jigsawPieces,
            initialJigsawOrder = initialOrder
        )
    }
}
