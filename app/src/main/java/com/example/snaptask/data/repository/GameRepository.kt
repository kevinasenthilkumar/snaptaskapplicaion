package com.example.snaptask.data.repository

import android.content.Context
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GameRepository(
    private val apiService: ApiService,
    val database: AppDatabase,
    val mediaCleaner: MediaCleaner,
) {
    private val _streakState = MutableStateFlow(GameStreak(0, 0, null))
    val streakState: StateFlow<GameStreak> = _streakState.asStateFlow()

    suspend fun refreshStreak(): GameStreak = withContext(Dispatchers.IO) {
        val localStreak = database.getGameStreak()
        _streakState.value = localStreak

        // In background attempt to fetch remote streak if available
        try {
            val response = apiService.getGameStreak()
            if (response.isSuccessful && response.body()?.data != null) {
                val data = response.body()!!.data!!
                val remoteStreak = GameStreak(
                    currentStreak = data.currentStreak,
                    longestStreak = data.longestStreak,
                    lastCompletedDate = data.lastCompletedDate
                )
                if (remoteStreak.currentStreak >= localStreak.currentStreak) {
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
            screenshotId = screenshot.backendId ?: screenshot.id,
            decision = CleanupDecisionType.KEEP,
            status = DecisionOperationStatus.SUCCESS
        )

        try {
            apiService.recordCleanupDecision(
                CleanupDecisionRequest(
                    sessionId = sessionId,
                    screenshotId = screenshot.backendId,
                    localUri = screenshot.contentUri,
                    decision = "KEEP",
                    operationStatus = "SUCCESS"
                )
            )
        } catch (_: Exception) {}
    }

    suspend fun recordDeleteDecision(
        sessionId: Long,
        screenshot: LocalScreenshotEntity,
        status: DecisionOperationStatus
    ) = withContext(Dispatchers.IO) {
        database.recordCleanupDecision(
            sessionId = sessionId,
            uri = screenshot.contentUri,
            screenshotId = screenshot.backendId ?: screenshot.id,
            decision = CleanupDecisionType.DELETE,
            status = status
        )

        try {
            apiService.recordCleanupDecision(
                CleanupDecisionRequest(
                    sessionId = sessionId,
                    screenshotId = screenshot.backendId,
                    localUri = screenshot.contentUri,
                    decision = "DELETE",
                    operationStatus = status.name
                )
            )
        } catch (_: Exception) {}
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

    suspend fun fetchPuzzleQuestions(
        category: PuzzleCategory,
        difficulty: PuzzleDifficulty,
        count: Int = 5
    ): List<PuzzleQuestion> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getPuzzleQuestions(
                puzzleType = category.id,
                difficulty = difficulty.id,
                count = count
            )
            if (response.isSuccessful && response.body()?.data?.questions?.isNotEmpty() == true) {
                return@withContext response.body()!!.data!!.questions.map {
                    PuzzleQuestion(
                        id = it.id,
                        question = it.question,
                        options = it.options,
                        correctAnswer = it.correctAnswer,
                        explanation = it.explanation,
                        difficulty = it.difficulty,
                        type = it.type,
                        visualHint = it.visualHint
                    )
                }
            }
        } catch (_: Exception) {}

        // Fallback question bank
        getLocalQuestionBank(category, difficulty, count)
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

    suspend fun generateOrFetchPuzzle(sessionId: Long? = null): VisualPuzzleModel = withContext(Dispatchers.IO) {
        val excludedIds = database.getRecentPuzzleIds(20)
        val excludedTypes = database.getRecentPuzzleTypes(2)

        var remoteModel: VisualPuzzleModel? = null
        try {
            val response = apiService.generatePuzzle(
                GeneratePuzzleRequest(
                    excludedPuzzleIds = excludedIds,
                    excludedTypes = excludedTypes,
                    sessionId = sessionId
                )
            )
            if (response.isSuccessful && response.body()?.data != null) {
                val dto = response.body()!!.data!!
                remoteModel = mapDtoToVisualPuzzle(dto)
            }
        } catch (_: Exception) {}

        val finalPuzzle = remoteModel ?: generateLocalRandomPuzzle(excludedIds, excludedTypes)

        // Record in local history to avoid immediate repetition
        database.recordPuzzleDisplayed(
            puzzleId = finalPuzzle.puzzleId,
            puzzleType = finalPuzzle.type.id,
            title = finalPuzzle.title,
            difficulty = finalPuzzle.difficulty
        )

        finalPuzzle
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
                    val label = map["label"] as? String ?: "Piece $id"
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

        return VisualPuzzleModel(
            puzzleId = dto.puzzleId,
            type = puzzleType,
            title = dto.title,
            instructions = dto.instructions,
            images = dto.images,
            options = options,
            correctAnswer = dto.correctAnswer,
            difficulty = dto.difficulty,
            explanation = dto.explanation,
            puzzleData = dto.puzzleData,
            jigsawPieces = if (jigsawPieces.isNotEmpty()) jigsawPieces else getDefaultJigsawPieces(0),
            initialJigsawOrder = initialOrder
        )
    }

    private fun generateLocalRandomPuzzle(
        excludedIds: List<String>,
        excludedTypes: List<String>
    ): VisualPuzzleModel {
        val allTypes = VisualPuzzleType.values().toList()
        val availableTypes = allTypes.filter { it.id !in excludedTypes }
        val chosenType = if (availableTypes.isNotEmpty()) availableTypes.random() else allTypes.random()

        val suffix = java.util.UUID.randomUUID().toString().take(8)

        return when (chosenType) {
            VisualPuzzleType.JIGSAW -> {
                val themes = listOf(
                    Triple("Mascot Jigsaw Puzzle", "SnapTask Mascot", getDefaultJigsawPieces(0)),
                    Triple("Cyber Vault Jigsaw", "Privacy & Security", getDefaultJigsawPieces(1)),
                    Triple("Cosmic Orbit Jigsaw", "Cosmos & Stars", getDefaultJigsawPieces(2)),
                    Triple("Cafe Barista Jigsaw", "Food & Beverage", getDefaultJigsawPieces(3)),
                    Triple("Nature Sanctuary Jigsaw", "Nature & Wildlife", getDefaultJigsawPieces(4))
                )
                val nonRepeatedThemes = themes.filter { !excludedIds.any { id -> id.contains(it.second.take(4), ignoreCase = true) } }
                val selectedTheme = if (nonRepeatedThemes.isNotEmpty()) nonRepeatedThemes.random() else themes.random()
                val shuffles = listOf(listOf(1, 0, 3, 2), listOf(2, 3, 0, 1), listOf(3, 2, 1, 0), listOf(1, 3, 0, 2), listOf(2, 0, 3, 1))

                VisualPuzzleModel(
                    puzzleId = "loc_jig_${selectedTheme.second.lowercase().replace(" ", "_").take(8)}_$suffix",
                    type = VisualPuzzleType.JIGSAW,
                    title = selectedTheme.first,
                    instructions = "Tap tiles to swap adjacent quadrants until the picture is restored.",
                    images = selectedTheme.third.map { it.iconName },
                    options = selectedTheme.third.map {
                        VisualPuzzleOption(it.id.toString(), it.label, it.iconName, it.symbol, it.colorHex)
                    },
                    correctAnswer = "0,1,2,3",
                    difficulty = "easy",
                    explanation = "Great job! All four quadrants are perfectly restored.",
                    jigsawPieces = selectedTheme.third,
                    initialJigsawOrder = shuffles.random()
                )
            }

            VisualPuzzleType.ODD_ONE_OUT -> {
                val oddSets = listOf(
                    Quadruple(
                        "Expense & Accounting",
                        "Three of these belong to financial documentation. Which one does NOT belong?",
                        listOf(
                            VisualPuzzleOption("bill", "Utility Bill", "ic_cat_bills", "🧾"),
                            VisualPuzzleOption("receipt", "Store Receipt", "ic_cat_receipts", "🛒"),
                            VisualPuzzleOption("card", "Payment Card", "ic_cat_shopping", "💳"),
                            VisualPuzzleOption("game", "Game Controller", "ic_game_controller", "🎮")
                        ),
                        "game",
                        "The Game Controller is an entertainment device; the others are financial expense records."
                    ),
                    Quadruple(
                        "Travel vs Study",
                        "Three items relate to world travel and journeys. Which one does NOT belong?",
                        listOf(
                            VisualPuzzleOption("flight", "Flight Ticket", "ic_cat_tickets", "✈️"),
                            VisualPuzzleOption("map", "GPS Map Navigation", "ic_cat_maps", "🗺️"),
                            VisualPuzzleOption("passport", "Travel Passport", "ic_cat_travel", "🛂"),
                            VisualPuzzleOption("textbook", "Exam Textbook", "ic_cat_study", "📚")
                        ),
                        "textbook",
                        "The Exam Textbook belongs to academic study; the others are travel assets."
                    ),
                    Quadruple(
                        "Food & Dining",
                        "Three items are culinary food and drinks. Which one does NOT belong?",
                        listOf(
                            VisualPuzzleOption("burger", "Gourmet Burger", "ic_cat_food", "🍔"),
                            VisualPuzzleOption("pizza", "Pizza Slice", "ic_cat_food", "🍕"),
                            VisualPuzzleOption("coffee", "Cappuccino", "ic_cat_food", "☕"),
                            VisualPuzzleOption("broom", "Cleaning Broom", "ic_cleanup_broom", "🧹")
                        ),
                        "broom",
                        "The Cleaning Broom is a cleaning tool; the other three are food items."
                    ),
                    Quadruple(
                        "Geometry Properties",
                        "Three shapes have 4 straight sides. Which shape does NOT belong?",
                        listOf(
                            VisualPuzzleOption("sq", "Square (4 sides)", "ic_images_emblem", "🟩"),
                            VisualPuzzleOption("rect", "Rectangle (4 sides)", "ic_row_image", "▭"),
                            VisualPuzzleOption("diamond", "Diamond (4 sides)", "ic_sparkles_eyebrow", "🔷"),
                            VisualPuzzleOption("triangle", "Triangle (3 sides)", "ic_sparkles_accent", "🔺")
                        ),
                        "triangle",
                        "A triangle has 3 sides; square, rectangle, and diamond are quadrilaterals (4 sides)."
                    )
                )
                val set = oddSets.random()
                val shuffledOptions = set.third.shuffled()
                VisualPuzzleModel(
                    puzzleId = "loc_odd_${suffix}",
                    type = VisualPuzzleType.ODD_ONE_OUT,
                    title = "Spot the Odd Picture Out",
                    instructions = set.second,
                    options = shuffledOptions,
                    correctAnswer = set.fourth,
                    difficulty = "easy",
                    explanation = set.fifth
                )
            }

            VisualPuzzleType.MISSING_PIECE -> {
                val mpSets = listOf(
                    Triple(
                        "Security Vault Crest",
                        "Top: [Gold Star 🌟, Silver Key 🗝️] | Bottom: [Bronze Lock 🔒, ???]",
                        listOf(
                            VisualPuzzleOption("opt_shield", "Shield Core", "ic_row_shield_check", "🛡️"),
                            VisualPuzzleOption("opt_coffee", "Coffee Cup", "ic_cat_food", "☕"),
                            VisualPuzzleOption("opt_plane", "Airplane", "ic_cat_travel", "✈️"),
                            VisualPuzzleOption("opt_music", "Music Note", "ic_cat_other", "🎵")
                        )
                    ),
                    Triple(
                        "Inner Solar System",
                        "Order from Sun: Mercury ☿, Venus ♀, ??? (Blue Planet), Mars ♂",
                        listOf(
                            VisualPuzzleOption("opt_earth", "Earth", "ic_cat_travel", "🌍"),
                            VisualPuzzleOption("opt_jupiter", "Jupiter", "ic_sparkles_eyebrow", "🪐"),
                            VisualPuzzleOption("opt_moon", "Moon", "img_emblem_halo", "🌙"),
                            VisualPuzzleOption("opt_comet", "Comet", "ic_flame_streak", "☄️")
                        )
                    )
                )
                val selected = mpSets.random()
                val shuffled = selected.third.shuffled()
                val correctId = selected.third.first().id
                VisualPuzzleModel(
                    puzzleId = "loc_mp_${suffix}",
                    type = VisualPuzzleType.MISSING_PIECE,
                    title = "Find the Missing Piece",
                    instructions = "Inspect the visual matrix. Which missing piece completes the scene?",
                    options = shuffled,
                    correctAnswer = correctId,
                    difficulty = "easy",
                    explanation = "Piece identified! The visual matrix is completely restored.",
                    puzzleData = mapOf("clue" to selected.second)
                )
            }

            VisualPuzzleType.PATTERN_RECOGNITION -> {
                val patterns = listOf(
                    Triple(
                        "🔺 Triangle (3) → 🟩 Square (4) → ⬠ Pentagon (5) → ?",
                        listOf(
                            VisualPuzzleOption("opt_hex", "Hexagon ⬡ (6 sides)", "ic_images_emblem", "⬡"),
                            VisualPuzzleOption("opt_circ", "Circle ⭕ (0 sides)", "img_emblem_halo", "⭕"),
                            VisualPuzzleOption("opt_star", "Octagram ⭐ (8 points)", "ic_sparkles_accent", "⭐"),
                            VisualPuzzleOption("opt_dot", "Dot ⚫", "ic_scan_line", "⚫")
                        ),
                        "Sides increase by 1: 3, 4, 5 → 6 (Hexagon)."
                    ),
                    Triple(
                        "2 🔹 → 4 🔹 → 8 🔹 → 16 🔹 → ?",
                        listOf(
                            VisualPuzzleOption("opt_32", "32 Items (2⁵)", "ic_cat_study", "3️⃣2️⃣"),
                            VisualPuzzleOption("opt_24", "24 Items", "ic_cat_study", "2️⃣4️⃣"),
                            VisualPuzzleOption("opt_20", "20 Items", "ic_cat_study", "2️⃣0️⃣"),
                            VisualPuzzleOption("opt_64", "64 Items", "ic_cat_study", "6️⃣4️⃣")
                        ),
                        "Each number doubles: 16 × 2 = 32."
                    )
                )
                val pat = patterns.random()
                val shuffled = pat.second.shuffled()
                VisualPuzzleModel(
                    puzzleId = "loc_pat_${suffix}",
                    type = VisualPuzzleType.PATTERN_RECOGNITION,
                    title = "Visual Pattern Recognition",
                    instructions = "Which element completes this visual pattern progression?",
                    options = shuffled,
                    correctAnswer = pat.second.first().id,
                    difficulty = "easy",
                    explanation = pat.third,
                    puzzleData = mapOf("sequence" to listOf(pat.first))
                )
            }

            VisualPuzzleType.GUESS_OBJECT -> {
                val items = listOf(
                    Triple(
                        "Optical aperture diaphragm: Captures light photons and saves gallery snapshots.",
                        listOf(
                            VisualPuzzleOption("opt_camera", "DSLR Camera Lens", "ic_images_emblem", "📷"),
                            VisualPuzzleOption("opt_telescope", "Space Telescope", "ic_cat_study", "🔭"),
                            VisualPuzzleOption("opt_flashlight", "LED Flashlight", "ic_sparkles_accent", "🔦"),
                            VisualPuzzleOption("opt_prism", "Glass Prism", "ic_sparkles_eyebrow", "💎")
                        ),
                        "Aperture diaphragms and lenses belong to photographic cameras."
                    ),
                    Triple(
                        "Solid reinforced steel, biometric scanner, protects confidential screenshots.",
                        listOf(
                            VisualPuzzleOption("opt_vault", "Secure Vault Safe", "ic_lock", "🔐"),
                            VisualPuzzleOption("opt_briefcase", "Leather Bag", "ic_cat_bills", "💼"),
                            VisualPuzzleOption("opt_toolbox", "Toolbox", "ic_game_controller", "🧰"),
                            VisualPuzzleOption("opt_locker", "Gym Locker", "ic_cat_other", "🚪")
                        ),
                        "Biometric verification and reinforced steel define a Secure Vault."
                    )
                )
                val it = items.random()
                val shuffled = it.second.shuffled()
                VisualPuzzleModel(
                    puzzleId = "loc_go_${suffix}",
                    type = VisualPuzzleType.GUESS_OBJECT,
                    title = "Guess the Object",
                    instructions = "Read the clue and guess the object.",
                    options = shuffled,
                    correctAnswer = it.second.first().id,
                    difficulty = "easy",
                    explanation = it.third,
                    puzzleData = mapOf("clue" to it.first)
                )
            }

            VisualPuzzleType.LOGICAL_REASONING -> {
                val deductions = listOf(
                    Triple(
                        "Scale 1: 1 💎 = 2 🔴  |  Scale 2: 1 🔴 = 3 ⚪  |  How many ⚪ balance 1 💎?",
                        listOf(
                            VisualPuzzleOption("opt_6", "6 Pearls ⚪", "ic_sparkles_accent", "6️⃣"),
                            VisualPuzzleOption("opt_5", "5 Pearls ⚪", "ic_cat_study", "5️⃣"),
                            VisualPuzzleOption("opt_8", "8 Pearls ⚪", "ic_cat_study", "8️⃣"),
                            VisualPuzzleOption("opt_4", "4 Pearls ⚪", "ic_cat_study", "4️⃣")
                        ),
                        "1 💎 = 2 🔴 = 2 × (3 ⚪) = 6 ⚪."
                    ),
                    Triple(
                        "Rank: Cheetah 🐆 > Horse 🐎 > Camel 🐫 > Turtle 🐢. Which placed second?",
                        listOf(
                            VisualPuzzleOption("opt_horse", "Horse 🐎 (2nd)", "ic_cat_travel", "🐎"),
                            VisualPuzzleOption("opt_cheetah", "Cheetah 🐆 (1st)", "ic_flame_streak", "🐆"),
                            VisualPuzzleOption("opt_camel", "Camel 🐫 (3rd)", "ic_cat_travel", "🐫"),
                            VisualPuzzleOption("opt_turtle", "Turtle 🐢 (4th)", "ic_cat_other", "🐢")
                        ),
                        "1st Cheetah, 2nd Horse, 3rd Camel, 4th Turtle. The horse is second."
                    )
                )
                val d = deductions.random()
                val shuffled = d.second.shuffled()
                VisualPuzzleModel(
                    puzzleId = "loc_log_${suffix}",
                    type = VisualPuzzleType.LOGICAL_REASONING,
                    title = "Picture Logic Challenge",
                    instructions = "Solve this visual deduction challenge.",
                    options = shuffled,
                    correctAnswer = d.second.first().id,
                    difficulty = "medium",
                    explanation = d.third,
                    puzzleData = mapOf("clue" to d.first)
                )
            }

            VisualPuzzleType.IMAGE_IDENTIFICATION -> {
                val ids = listOf(
                    Triple(
                        "Gate code B14, boarding group 2, seat 12A.",
                        listOf(
                            VisualPuzzleOption("opt_pass", "Flight Boarding Pass", "ic_cat_tickets", "🎫"),
                            VisualPuzzleOption("opt_receipt", "Grocery Receipt", "ic_cat_receipts", "🧾"),
                            VisualPuzzleOption("opt_script", "Medical Script", "ic_cat_other", "💊"),
                            VisualPuzzleOption("opt_license", "Driver License", "ic_lock", "🪪")
                        ),
                        "Seat numbers, gate codes and boarding passes identify airline flights."
                    ),
                    Triple(
                        "Turn-by-turn routing, ETA 24 mins, traffic congestion warnings.",
                        listOf(
                            VisualPuzzleOption("opt_maps", "GPS Map Navigation", "ic_cat_maps", "🗺️"),
                            VisualPuzzleOption("opt_radar", "Weather Radar", "ic_sparkles_eyebrow", "🌦️"),
                            VisualPuzzleOption("opt_speed", "Speedometer", "ic_game_controller", "⏱️"),
                            VisualPuzzleOption("opt_compass", "Compass", "ic_cat_travel", "🧭")
                        ),
                        "Turn-by-turn routing and ETA are features of GPS Map Navigation."
                    )
                )
                val item = ids.random()
                val shuffled = item.second.shuffled()
                VisualPuzzleModel(
                    puzzleId = "loc_img_id_${suffix}",
                    type = VisualPuzzleType.IMAGE_IDENTIFICATION,
                    title = "Image Identification",
                    instructions = "Identify the document or item described.",
                    options = shuffled,
                    correctAnswer = item.second.first().id,
                    difficulty = "easy",
                    explanation = item.third,
                    puzzleData = mapOf("clue" to item.first)
                )
            }
        }
    }

    private fun getDefaultJigsawPieces(themeIndex: Int): List<JigsawQuadrantPiece> {
        return when (themeIndex % 5) {
            0 -> listOf(
                JigsawQuadrantPiece(0, "Mascot Head", "img_pocket_doll_mascot_small", "🧸", "0xFFFFF0F5"),
                JigsawQuadrantPiece(1, "Magic Sparkles", "ic_sparkles_accent", "✨", "0xFFF0F4FF"),
                JigsawQuadrantPiece(2, "Halo & Shield", "img_emblem_halo", "🛡️", "0xFFFFFDF0"),
                JigsawQuadrantPiece(3, "Pocket Vault", "ic_images_emblem", "🔐", "0xFFF3FFF0")
            )
            1 -> listOf(
                JigsawQuadrantPiece(0, "Biometric Eye", "ic_scan_line", "👁️", "0xFFE8F5E9"),
                JigsawQuadrantPiece(1, "AES Key Node", "ic_lock", "🔑", "0xFFE3F2FD"),
                JigsawQuadrantPiece(2, "Shield Firewall", "ic_row_shield_check", "🛡️", "0xFFFFF3E0"),
                JigsawQuadrantPiece(3, "Encrypted Core", "ic_images_emblem", "💾", "0xFFF3E5F5")
            )
            2 -> listOf(
                JigsawQuadrantPiece(0, "Golden Sun", "ic_flame_streak", "☀️", "0xFFFFFDE7"),
                JigsawQuadrantPiece(1, "Ringed Planet", "ic_sparkles_appbar", "🪐", "0xFFEDE7F6"),
                JigsawQuadrantPiece(2, "Orbit Path", "ic_cat_travel", "🛰️", "0xFFE0F7FA"),
                JigsawQuadrantPiece(3, "Crescent Moon", "img_emblem_halo", "🌙", "0xFFF1F8E9")
            )
            3 -> listOf(
                JigsawQuadrantPiece(0, "Espresso Cup", "ic_cat_food", "☕", "0xFFEFEBE9"),
                JigsawQuadrantPiece(1, "Coffee Grinder", "ic_game_controller", "⚙️", "0xFFFFF8E1"),
                JigsawQuadrantPiece(2, "Steamed Milk", "ic_sparkles_eyebrow", "🥛", "0xFFF5F5F5"),
                JigsawQuadrantPiece(3, "Croissant Bakery", "ic_cat_shopping", "🥐", "0xFFFFEBEE")
            )
            else -> listOf(
                JigsawQuadrantPiece(0, "Forest Canopy", "ic_cat_other", "🌲", "0xFFE8F5E9"),
                JigsawQuadrantPiece(1, "Mountain Peak", "ic_cat_travel", "🏔️", "0xFFE1F5FE"),
                JigsawQuadrantPiece(2, "River Stream", "ic_cat_maps", "🌊", "0xFFE0F2F1"),
                JigsawQuadrantPiece(3, "Wild Bloom", "ic_sparkles_accent", "🌸", "0xFFFCE4EC")
            )
        }
    }

    private data class Quadruple<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )

    private fun getLocalQuestionBank(
        category: PuzzleCategory,
        difficulty: PuzzleDifficulty,
        count: Int
    ): List<PuzzleQuestion> {
        val bank = when (category) {
            PuzzleCategory.PICTURE_PUZZLES -> listOf(
                PuzzleQuestion(
                    id = "loc_pic_1",
                    question = "Which shape completes the sequence: Circle ⭕ -> Triangle 🔺 -> Square 🟩 -> ?",
                    options = listOf("Pentagon ⬠", "Circle ⭕", "Straight Line ➖", "Dot ⚫"),
                    correctAnswer = "Pentagon ⬠",
                    explanation = "Sides increase: 0/1 -> 3 sides -> 4 sides -> 5 sides (Pentagon).",
                    visualHint = "⭕ (0) → 🔺 (3) → 🟩 (4) → ?"
                ),
                PuzzleQuestion(
                    id = "loc_pic_2",
                    question = "Which geometrical figure has NO lines of symmetry?",
                    options = listOf("Scalene Triangle 📐", "Equilateral Triangle 🔺", "Square 🟩", "Circle ⭕"),
                    correctAnswer = "Scalene Triangle 📐",
                    explanation = "A scalene triangle has all unequal sides and zero lines of symmetry.",
                    visualHint = "⭕ | 🟩 | 🔺 | 📐"
                ),
                PuzzleQuestion(
                    id = "loc_pic_3",
                    question = "In a grid pattern: Row 1 has [1, 2, 3], Row 2 has [2, 4, 6]. What is Row 3: [3, 6, ?]?",
                    options = listOf("9", "8", "12", "7"),
                    correctAnswer = "9",
                    explanation = "Row 3 follows multiples of 3: 3, 6, 9.",
                    visualHint = "[1, 2, 3]\n[2, 4, 6]\n[3, 6, ?]"
                ),
                PuzzleQuestion(
                    id = "loc_pic_4",
                    question = "At 3:15, what is the angle between the hour hand and minute hand on a clock?",
                    options = listOf("7.5°", "0°", "15°", "22.5°"),
                    correctAnswer = "7.5°",
                    explanation = "Minute hand is at 90°, hour hand is at 90° + (15/60 * 30°) = 97.5°. Difference = 7.5°.",
                    visualHint = "Clock: 🕒 (3:15)"
                ),
                PuzzleQuestion(
                    id = "loc_pic_5",
                    question = "Pattern: ⬆️ (Up) -> ➡️ (Right) -> ⬇️ (Down) -> ?",
                    options = listOf("⬅️ (Left)", "⬆️ (Up)", "↗️ (Up-Right)", "🔄 (Cycle)"),
                    correctAnswer = "⬅️ (Left)",
                    explanation = "Rotates 90 degrees clockwise at each step.",
                    visualHint = "⬆️ → ➡️ → ⬇️ → ?"
                )
            )
            PuzzleCategory.GENERAL_KNOWLEDGE -> listOf(
                PuzzleQuestion(
                    id = "loc_gk_1",
                    question = "Which planet is known as the Red Planet?",
                    options = listOf("Mars", "Venus", "Jupiter", "Saturn"),
                    correctAnswer = "Mars",
                    explanation = "Mars has high amounts of iron oxide on its surface."
                ),
                PuzzleQuestion(
                    id = "loc_gk_2",
                    question = "What is the most abundant gas in Earth's atmosphere?",
                    options = listOf("Nitrogen", "Oxygen", "Carbon Dioxide", "Argon"),
                    correctAnswer = "Nitrogen",
                    explanation = "Nitrogen makes up approximately 78% of Earth's atmosphere."
                ),
                PuzzleQuestion(
                    id = "loc_gk_3",
                    question = "Who invented the World Wide Web in 1989?",
                    options = listOf("Tim Berners-Lee", "Alan Turing", "Vint Cerf", "Steve Jobs"),
                    correctAnswer = "Tim Berners-Lee",
                    explanation = "Tim Berners-Lee proposed the World Wide Web at CERN in 1989."
                ),
                PuzzleQuestion(
                    id = "loc_gk_4",
                    question = "What chemical element has the symbol 'Au'?",
                    options = listOf("Gold", "Silver", "Platinum", "Copper"),
                    correctAnswer = "Gold",
                    explanation = "From the Latin word 'aurum' meaning gold."
                ),
                PuzzleQuestion(
                    id = "loc_gk_5",
                    question = "What is the capital city of Australia?",
                    options = listOf("Canberra", "Sydney", "Melbourne", "Brisbane"),
                    correctAnswer = "Canberra",
                    explanation = "Canberra was selected as the compromise capital between Sydney and Melbourne."
                )
            )
            PuzzleCategory.LOGICAL_REASONING -> listOf(
                PuzzleQuestion(
                    id = "loc_lr_1",
                    question = "What comes next in the sequence: 2, 4, 8, 16, ?",
                    options = listOf("32", "24", "20", "36"),
                    correctAnswer = "32",
                    explanation = "Powers of 2: 2^5 = 32."
                ),
                PuzzleQuestion(
                    id = "loc_lr_2",
                    question = "All roses are flowers. Some flowers fade quickly. Which is certainly true?",
                    options = listOf("Some flowers are roses", "All roses fade quickly", "No roses fade", "All flowers are roses"),
                    correctAnswer = "Some flowers are roses",
                    explanation = "Roses are a subset of flowers, so some flowers are indeed roses."
                ),
                PuzzleQuestion(
                    id = "loc_lr_3",
                    question = "If 'SNAP' is coded as 'TOBQ', what is 'TASK' coded as?",
                    options = listOf("UBTL", "UARL", "TCUL", "SBTL"),
                    correctAnswer = "UBTL",
                    explanation = "Every letter is shifted forward by +1."
                ),
                PuzzleQuestion(
                    id = "loc_lr_4",
                    question = "A woman says: 'He is the only son of my father's only daughter.' Who is he?",
                    options = listOf("Her Son", "Her Brother", "Her Husband", "Her Nephew"),
                    correctAnswer = "Her Son",
                    explanation = "Her father's only daughter is herself; her only son is her son."
                ),
                PuzzleQuestion(
                    id = "loc_lr_5",
                    question = "What number replaces the question mark: 5, 10, 15, 20, ?",
                    options = listOf("25", "22", "30", "35"),
                    correctAnswer = "25",
                    explanation = "Step of +5 at each term."
                )
            )
            PuzzleCategory.RIDDLES -> listOf(
                PuzzleQuestion(
                    id = "loc_rid_1",
                    question = "What has keys but cannot open locks, and space but no room?",
                    options = listOf("A Keyboard", "A Map", "A Piano", "A Locksmith"),
                    correctAnswer = "A Keyboard",
                    explanation = "A computer keyboard has keys and a space bar."
                ),
                PuzzleQuestion(
                    id = "loc_rid_2",
                    question = "I speak without a mouth and hear without ears. I come alive with wind. What am I?",
                    options = listOf("An Echo", "A Shadow", "A Cloud", "A Whisper"),
                    correctAnswer = "An Echo",
                    explanation = "An echo is a reflection of sound."
                ),
                PuzzleQuestion(
                    id = "loc_rid_3",
                    question = "What gets wetter the more it dries?",
                    options = listOf("A Towel", "A Sponge", "Water", "Rain"),
                    correctAnswer = "A Towel",
                    explanation = "A towel absorbs moisture while drying."
                ),
                PuzzleQuestion(
                    id = "loc_rid_4",
                    question = "What can travel around the world while staying in a corner?",
                    options = listOf("A Postage Stamp", "A Compass", "An Airplane", "A Postcard"),
                    correctAnswer = "A Postage Stamp",
                    explanation = "A stamp stays in the corner of an envelope."
                ),
                PuzzleQuestion(
                    id = "loc_rid_5",
                    question = "What has hands, but can't clap?",
                    options = listOf("A Clock", "A Robot", "A Statue", "A Glove"),
                    correctAnswer = "A Clock",
                    explanation = "A clock has an hour hand and a minute hand."
                )
            )
            PuzzleCategory.PATTERN_RECOGNITION -> listOf(
                PuzzleQuestion(
                    id = "loc_pat_1",
                    question = "Find the next Fibonacci number: 1, 1, 2, 3, 5, 8, ?",
                    options = listOf("13", "11", "12", "15"),
                    correctAnswer = "13",
                    explanation = "5 + 8 = 13."
                ),
                PuzzleQuestion(
                    id = "loc_pat_2",
                    question = "What is the missing letter in this pattern: A, C, F, J, ?",
                    options = listOf("O", "M", "N", "P"),
                    correctAnswer = "O",
                    explanation = "+2, +3, +4, +5 steps -> J (10) + 5 = O (15)."
                ),
                PuzzleQuestion(
                    id = "loc_pat_3",
                    question = "What is the next number: 3, 9, 27, 81, ?",
                    options = listOf("243", "162", "214", "289"),
                    correctAnswer = "243",
                    explanation = "Multiply by 3: 81 * 3 = 243."
                ),
                PuzzleQuestion(
                    id = "loc_pat_4",
                    question = "Find the next prime number: 2, 3, 5, 7, 11, 13, ?",
                    options = listOf("17", "15", "19", "21"),
                    correctAnswer = "17",
                    explanation = "Next prime number after 13 is 17."
                ),
                PuzzleQuestion(
                    id = "loc_pat_5",
                    question = "Identify the missing value: 100, 90, 80, 70, ?",
                    options = listOf("60", "50", "65", "55"),
                    correctAnswer = "60",
                    explanation = "Subtract 10 at each step."
                )
            )
            PuzzleCategory.AI_GENERATED -> listOf(
                PuzzleQuestion(
                    id = "loc_ai_1",
                    question = "Which machine learning type learns via actions, rewards, and penalties?",
                    options = listOf("Reinforcement Learning", "Supervised Learning", "Unsupervised Learning", "Static Logic"),
                    correctAnswer = "Reinforcement Learning",
                    explanation = "RL optimizes an agent policy based on feedback from the environment."
                ),
                PuzzleQuestion(
                    id = "loc_ai_2",
                    question = "What does 'TF-IDF' evaluate in Natural Language Processing?",
                    options = listOf(
                        "Word importance relative to a corpus",
                        "File compression ratio",
                        "Image pixel resolution",
                        "Network packet latency"
                    ),
                    correctAnswer = "Word importance relative to a corpus",
                    explanation = "Term Frequency - Inverse Document Frequency gauges term relevance."
                ),
                PuzzleQuestion(
                    id = "loc_ai_3",
                    question = "What is the primary role of the Self-Attention mechanism in Transformers?",
                    options = listOf(
                        "Weighting token relationships dynamically",
                        "Caching database tables",
                        "Reducing battery consumption",
                        "Generating cryptographic keys"
                    ),
                    correctAnswer = "Weighting token relationships dynamically",
                    explanation = "Computes attention scores across sequence tokens."
                ),
                PuzzleQuestion(
                    id = "loc_ai_4",
                    question = "Which activation function has a constant gradient of 1 for positive inputs?",
                    options = listOf("ReLU", "Sigmoid", "Tanh", "Softmax"),
                    correctAnswer = "ReLU",
                    explanation = "Rectified Linear Unit avoids gradient saturation."
                ),
                PuzzleQuestion(
                    id = "loc_ai_5",
                    question = "What is mapping text tokens to dense numeric vectors called?",
                    options = listOf("Embedding / Vectorization", "Overfitting", "Compilation", "Paging"),
                    correctAnswer = "Embedding / Vectorization",
                    explanation = "Dense vector representation of semantic space."
                )
            )
        }
        return bank.take(count)
    }
}
