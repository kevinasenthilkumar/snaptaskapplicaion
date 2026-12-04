package com.example.snaptask.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.snaptask.data.game.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Robust Native SQLite OpenHelper.
 * Provides 100% full relational SQL storage for local screenshots and gamification without requiring annotation processors.
 */
class AppDatabase private constructor(context: Context) : SQLiteOpenHelper(context.applicationContext, "snaptask_local.db", null, 4) {

    private val _dataVersion = MutableStateFlow(0L)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_screenshots (
                id INTEGER PRIMARY KEY,
                contentUri TEXT NOT NULL,
                displayName TEXT NOT NULL,
                capturedAt INTEGER NOT NULL,
                size INTEGER NOT NULL,
                ocrStatus TEXT NOT NULL,
                ocrText TEXT,
                category TEXT NOT NULL DEFAULT 'Other',
                eventDate TEXT,
                eventTime TEXT,
                confidence REAL NOT NULL DEFAULT 0.0,
                backendId INTEGER,
                status TEXT NOT NULL DEFAULT 'active',
                extractedTitle TEXT,
                extractedDescription TEXT,
                extractedLocation TEXT,
                extractedAmount REAL,
                extractedCurrency TEXT DEFAULT 'INR',
                summary TEXT,
                isSensitive INTEGER NOT NULL DEFAULT 0,
                sensitiveTypes TEXT,
                alternativesJson TEXT,
                duplicateGroupId TEXT,
                userCorrectedCategory TEXT
            )
        """.trimIndent())

        createGameTables(db)
    }

    private fun createGameTables(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_game_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                remoteSessionId INTEGER,
                gameType TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'IN_PROGRESS',
                totalItems INTEGER NOT NULL DEFAULT 5,
                completedItems INTEGER NOT NULL DEFAULT 0,
                score INTEGER NOT NULL DEFAULT 0,
                startedAt INTEGER NOT NULL,
                completedAt INTEGER
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_cleanup_decisions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sessionId INTEGER NOT NULL,
                screenshotUri TEXT NOT NULL,
                screenshotId INTEGER,
                decision TEXT NOT NULL,
                operationStatus TEXT NOT NULL DEFAULT 'SUCCESS',
                decidedAt INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_puzzle_results (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sessionId INTEGER NOT NULL,
                puzzleType TEXT NOT NULL,
                difficulty TEXT NOT NULL DEFAULT 'medium',
                questionCount INTEGER NOT NULL DEFAULT 5,
                correctAnswers INTEGER NOT NULL DEFAULT 0,
                incorrectAnswers INTEGER NOT NULL DEFAULT 0,
                score INTEGER NOT NULL DEFAULT 0,
                completedAt INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_game_streak (
                id INTEGER PRIMARY KEY,
                currentStreak INTEGER NOT NULL DEFAULT 0,
                longestStreak INTEGER NOT NULL DEFAULT 0,
                lastCompletedDate TEXT
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_streak_days (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                completionDate TEXT UNIQUE NOT NULL,
                qualifyingGameType TEXT NOT NULL,
                createdAt INTEGER NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE IF NOT EXISTS local_puzzle_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                puzzleId TEXT NOT NULL,
                puzzleType TEXT NOT NULL,
                title TEXT,
                difficulty TEXT NOT NULL DEFAULT 'medium',
                isCompleted INTEGER NOT NULL DEFAULT 0,
                timestamp INTEGER NOT NULL
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            val columns = listOf(
                "extractedTitle TEXT",
                "extractedDescription TEXT",
                "extractedLocation TEXT",
                "extractedAmount REAL",
                "extractedCurrency TEXT DEFAULT 'INR'",
                "summary TEXT",
                "isSensitive INTEGER NOT NULL DEFAULT 0",
                "sensitiveTypes TEXT",
                "alternativesJson TEXT",
                "duplicateGroupId TEXT",
                "userCorrectedCategory TEXT",
            )
            for (col in columns) {
                try {
                    db.execSQL("ALTER TABLE local_screenshots ADD COLUMN $col")
                } catch (_: Exception) {}
            }
        }
        if (oldVersion < 3) {
            createGameTables(db)
        }
        if (oldVersion < 4) {
            db.execSQL("""
                CREATE TABLE IF NOT EXISTS local_puzzle_history (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    puzzleId TEXT NOT NULL,
                    puzzleType TEXT NOT NULL,
                    title TEXT,
                    difficulty TEXT NOT NULL DEFAULT 'medium',
                    isCompleted INTEGER NOT NULL DEFAULT 0,
                    timestamp INTEGER NOT NULL
                )
            """.trimIndent())
        }
    }

    private fun notifyDataChanged() {
        _dataVersion.value = System.currentTimeMillis()
    }

    private fun entityToValues(s: LocalScreenshotEntity) = ContentValues().apply {
        put("id", s.id)
        put("contentUri", s.contentUri)
        put("displayName", s.displayName)
        put("capturedAt", s.capturedAt)
        put("size", s.size)
        put("ocrStatus", s.ocrStatus)
        put("ocrText", s.ocrText)
        put("category", s.category)
        put("eventDate", s.eventDate)
        put("eventTime", s.eventTime)
        put("confidence", s.confidence)
        put("backendId", s.backendId)
        put("status", s.status)
        put("extractedTitle", s.extractedTitle)
        put("extractedDescription", s.extractedDescription)
        put("extractedLocation", s.extractedLocation)
        put("extractedAmount", s.extractedAmount)
        put("extractedCurrency", s.extractedCurrency)
        put("summary", s.summary)
        put("isSensitive", if (s.isSensitive) 1 else 0)
        put("sensitiveTypes", s.sensitiveTypes)
        put("alternativesJson", s.alternativesJson)
        put("duplicateGroupId", s.duplicateGroupId)
        put("userCorrectedCategory", s.userCorrectedCategory)
    }

    private fun cursorToEntity(cursor: Cursor): LocalScreenshotEntity {
        fun getOptString(name: String): String? {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
        }
        fun getOptDouble(name: String): Double? {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getDouble(idx) else null
        }
        fun getOptInt(name: String): Int {
            val idx = cursor.getColumnIndex(name)
            return if (idx >= 0 && !cursor.isNull(idx)) cursor.getInt(idx) else 0
        }

        val id = cursor.getLong(cursor.getColumnIndexOrThrow("id"))
        val contentUri = cursor.getString(cursor.getColumnIndexOrThrow("contentUri"))
        val displayName = cursor.getString(cursor.getColumnIndexOrThrow("displayName"))
        val capturedAt = cursor.getLong(cursor.getColumnIndexOrThrow("capturedAt"))
        val size = cursor.getLong(cursor.getColumnIndexOrThrow("size"))
        val ocrStatus = cursor.getString(cursor.getColumnIndexOrThrow("ocrStatus"))
        val ocrText = getOptString("ocrText")
        val category = getOptString("category") ?: "Other"
        val eventDate = getOptString("eventDate")
        val eventTime = getOptString("eventTime")
        val confIdx = cursor.getColumnIndex("confidence")
        val confidence = if (confIdx >= 0 && !cursor.isNull(confIdx)) cursor.getFloat(confIdx) else 0f
        val backIdx = cursor.getColumnIndex("backendId")
        val backendId = if (backIdx >= 0 && !cursor.isNull(backIdx)) cursor.getLong(backIdx) else null
        val status = getOptString("status") ?: "active"

        return LocalScreenshotEntity(
            id = id,
            contentUri = contentUri,
            displayName = displayName,
            capturedAt = capturedAt,
            size = size,
            ocrStatus = ocrStatus,
            ocrText = ocrText,
            category = category,
            eventDate = eventDate,
            eventTime = eventTime,
            confidence = confidence,
            backendId = backendId,
            status = status,
            extractedTitle = getOptString("extractedTitle"),
            extractedDescription = getOptString("extractedDescription"),
            extractedLocation = getOptString("extractedLocation"),
            extractedAmount = getOptDouble("extractedAmount"),
            extractedCurrency = getOptString("extractedCurrency") ?: "INR",
            summary = getOptString("summary"),
            isSensitive = getOptInt("isSensitive") == 1,
            sensitiveTypes = getOptString("sensitiveTypes"),
            alternativesJson = getOptString("alternativesJson"),
            duplicateGroupId = getOptString("duplicateGroupId"),
            userCorrectedCategory = getOptString("userCorrectedCategory"),
        )
    }

    suspend fun insertOrUpdate(screenshot: LocalScreenshotEntity) = withContext(Dispatchers.IO) {
        val values = entityToValues(screenshot)
        writableDatabase.insertWithOnConflict("local_screenshots", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        notifyDataChanged()
    }

    suspend fun insertAll(screenshots: List<LocalScreenshotEntity>) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (s in screenshots) {
                db.insertWithOnConflict("local_screenshots", null, entityToValues(s), SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        notifyDataChanged()
    }

    suspend fun getAllActive(): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalScreenshotEntity>()
        readableDatabase.rawQuery("SELECT * FROM local_screenshots WHERE status != 'trashed' ORDER BY capturedAt DESC", null)?.use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToEntity(cursor))
            }
        }
        list
    }

    suspend fun getUrisByIds(ids: List<Long>): List<String> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyList()
        val list = mutableListOf<String>()
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        readableDatabase.rawQuery("SELECT contentUri FROM local_screenshots WHERE id IN ($placeholders)", args)?.use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursor.getString(0))
            }
        }
        list
    }

    suspend fun getTrashed(): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalScreenshotEntity>()
        readableDatabase.rawQuery("SELECT * FROM local_screenshots WHERE status = 'trashed' ORDER BY capturedAt DESC", null)?.use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToEntity(cursor))
            }
        }
        list
    }

    suspend fun searchLocal(query: String): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalScreenshotEntity>()
        val term = "%${query.trim()}%"
        val sql = """
            SELECT * FROM local_screenshots
            WHERE status != 'trashed' AND (
                displayName LIKE ? OR
                ocrText LIKE ? OR
                category LIKE ? OR
                extractedTitle LIKE ? OR
                summary LIKE ? OR
                extractedLocation LIKE ?
            )
            ORDER BY capturedAt DESC
        """.trimIndent()
        readableDatabase.rawQuery(sql, arrayOf(term, term, term, term, term, term))?.use { cursor ->
            while (cursor.moveToNext()) {
                list.add(cursorToEntity(cursor))
            }
        }
        list
    }

    suspend fun updateCategory(id: Long, newCategory: String) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("category", newCategory)
            put("userCorrectedCategory", newCategory)
            put("confidence", 1.0f)
        }
        writableDatabase.update("local_screenshots", cv, "id = ?", arrayOf(id.toString()))
        notifyDataChanged()
    }

    suspend fun getAllIds(): List<Long> = withContext(Dispatchers.IO) {
        val ids = mutableListOf<Long>()
        readableDatabase.rawQuery("SELECT id FROM local_screenshots", null)?.use { cursor ->
            while (cursor.moveToNext()) {
                ids.add(cursor.getLong(0))
            }
        }
        ids
    }

    suspend fun pruneMissingActive(validIds: Set<Long>) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        if (validIds.isEmpty()) {
            db.execSQL("DELETE FROM local_screenshots WHERE status = 'active'")
        } else {
            val placeholders = validIds.joinToString(",") { "?" }
            val args = validIds.map { it.toString() }.toTypedArray()
            db.execSQL("DELETE FROM local_screenshots WHERE id NOT IN ($placeholders) AND status = 'active'", args)
        }
        notifyDataChanged()
    }

    suspend fun markAsTrashed(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        writableDatabase.execSQL("UPDATE local_screenshots SET status = 'trashed' WHERE id IN ($placeholders)", args)
        notifyDataChanged()
    }

    suspend fun restoreFromTrash(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        writableDatabase.execSQL("UPDATE local_screenshots SET status = 'active' WHERE id IN ($placeholders)", args)
        notifyDataChanged()
    }

    suspend fun deletePermanently(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val placeholders = ids.joinToString(",") { "?" }
        val args = ids.map { it.toString() }.toTypedArray()
        writableDatabase.execSQL("DELETE FROM local_screenshots WHERE id IN ($placeholders)", args)
        notifyDataChanged()
    }

    suspend fun clearLocalScreenshots() = withContext(Dispatchers.IO) {
        writableDatabase.execSQL("DELETE FROM local_screenshots")
        notifyDataChanged()
    }

    // ── Gamification Helpers ──────────────────────────────────────────

    suspend fun getRandomActiveScreenshots(limit: Int = 5): List<LocalScreenshotEntity> = withContext(Dispatchers.IO) {
        val list = mutableListOf<LocalScreenshotEntity>()
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM local_screenshots WHERE status = 'active' ORDER BY RANDOM() LIMIT ?",
            arrayOf(limit.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(cursorToEntity(it))
            }
        }
        list
    }

    suspend fun createGameSession(gameType: GameType, totalItems: Int = 5, remoteId: Long? = null): Long = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("gameType", gameType.name)
            put("status", GameSessionStatus.IN_PROGRESS.name)
            put("totalItems", totalItems)
            put("completedItems", 0)
            put("score", 0)
            put("startedAt", System.currentTimeMillis())
            if (remoteId != null) put("remoteSessionId", remoteId)
        }
        val id = writableDatabase.insert("local_game_sessions", null, cv)
        notifyDataChanged()
        id
    }

    suspend fun getActiveGameSession(gameType: GameType): GameSession? = withContext(Dispatchers.IO) {
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM local_game_sessions WHERE gameType = ? AND status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1",
            arrayOf(gameType.name)
        )
        cursor.use {
            if (it.moveToNext()) {
                return@withContext GameSession(
                    id = it.getLong(it.getColumnIndexOrThrow("id")),
                    remoteId = if (!it.isNull(it.getColumnIndexOrThrow("remoteSessionId"))) it.getLong(it.getColumnIndexOrThrow("remoteSessionId")) else null,
                    gameType = GameType.valueOf(it.getString(it.getColumnIndexOrThrow("gameType"))),
                    status = GameSessionStatus.valueOf(it.getString(it.getColumnIndexOrThrow("status"))),
                    totalItems = it.getInt(it.getColumnIndexOrThrow("totalItems")),
                    completedItems = it.getInt(it.getColumnIndexOrThrow("completedItems")),
                    score = it.getInt(it.getColumnIndexOrThrow("score")),
                    startedAt = it.getLong(it.getColumnIndexOrThrow("startedAt")),
                    completedAt = if (!it.isNull(it.getColumnIndexOrThrow("completedAt"))) it.getLong(it.getColumnIndexOrThrow("completedAt")) else null
                )
            }
        }
        null
    }

    suspend fun updateGameSessionProgress(sessionId: Long, completedItems: Int, score: Int = 0, status: GameSessionStatus = GameSessionStatus.IN_PROGRESS) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("completedItems", completedItems)
            put("score", score)
            put("status", status.name)
            if (status == GameSessionStatus.COMPLETED || status == GameSessionStatus.ABANDONED) {
                put("completedAt", System.currentTimeMillis())
            }
        }
        writableDatabase.update("local_game_sessions", cv, "id = ?", arrayOf(sessionId.toString()))
        notifyDataChanged()
    }

    suspend fun recordCleanupDecision(
        sessionId: Long,
        uri: String,
        screenshotId: Long?,
        decision: CleanupDecisionType,
        status: DecisionOperationStatus = DecisionOperationStatus.SUCCESS
    ) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("sessionId", sessionId)
            put("screenshotUri", uri)
            if (screenshotId != null) put("screenshotId", screenshotId)
            put("decision", decision.name)
            put("operationStatus", status.name)
            put("decidedAt", System.currentTimeMillis())
        }
        writableDatabase.insert("local_cleanup_decisions", null, cv)
        notifyDataChanged()
    }

    suspend fun getCleanupDecisionsForSession(sessionId: Long): List<CleanupDecisionRecord> = withContext(Dispatchers.IO) {
        val list = mutableListOf<CleanupDecisionRecord>()
        val cursor = readableDatabase.rawQuery(
            "SELECT * FROM local_cleanup_decisions WHERE sessionId = ?",
            arrayOf(sessionId.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    CleanupDecisionRecord(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        sessionId = it.getLong(it.getColumnIndexOrThrow("sessionId")),
                        screenshotUri = it.getString(it.getColumnIndexOrThrow("screenshotUri")),
                        screenshotId = if (!it.isNull(it.getColumnIndexOrThrow("screenshotId"))) it.getLong(it.getColumnIndexOrThrow("screenshotId")) else null,
                        decision = CleanupDecisionType.valueOf(it.getString(it.getColumnIndexOrThrow("decision"))),
                        operationStatus = DecisionOperationStatus.valueOf(it.getString(it.getColumnIndexOrThrow("operationStatus"))),
                        decidedAt = it.getLong(it.getColumnIndexOrThrow("decidedAt"))
                    )
                )
            }
        }
        list
    }

    suspend fun recordPuzzleResult(
        sessionId: Long,
        puzzleType: String,
        difficulty: String,
        questionCount: Int,
        correctAnswers: Int,
        incorrectAnswers: Int,
        score: Int
    ) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("sessionId", sessionId)
            put("puzzleType", puzzleType)
            put("difficulty", difficulty)
            put("questionCount", questionCount)
            put("correctAnswers", correctAnswers)
            put("incorrectAnswers", incorrectAnswers)
            put("score", score)
            put("completedAt", System.currentTimeMillis())
        }
        writableDatabase.insert("local_puzzle_results", null, cv)
        notifyDataChanged()
    }

    suspend fun getGameStreak(): GameStreak = withContext(Dispatchers.IO) {
        val cursor = readableDatabase.rawQuery("SELECT currentStreak, longestStreak, lastCompletedDate FROM local_game_streak WHERE id = 1", null)
        cursor.use {
            if (it.moveToNext()) {
                return@withContext GameStreak(
                    currentStreak = it.getInt(0),
                    longestStreak = it.getInt(1),
                    lastCompletedDate = if (!it.isNull(2)) it.getString(2) else null
                )
            }
        }
        GameStreak(0, 0, null)
    }

    suspend fun updateStreakOnGameCompleted(qualifyingGameType: GameType, clientLocalDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())): GameStreak = withContext(Dispatchers.IO) {
        val current = getGameStreak()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = clientLocalDate

        var newCurrentStreak = current.currentStreak
        var newLongestStreak = current.longestStreak

        if (current.lastCompletedDate == null) {
            newCurrentStreak = 1
            newLongestStreak = 1
        } else if (current.lastCompletedDate == today) {
            // Already completed today: keep streak
        } else {
            val cal = Calendar.getInstance()
            try {
                cal.time = sdf.parse(today) ?: Date()
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val yesterday = sdf.format(cal.time)

                if (current.lastCompletedDate == yesterday) {
                    newCurrentStreak += 1
                    if (newCurrentStreak > newLongestStreak) {
                        newLongestStreak = newCurrentStreak
                    }
                } else {
                    newCurrentStreak = 1
                }
            } catch (_: Exception) {
                newCurrentStreak = 1
            }
        }

        val cv = ContentValues().apply {
            put("id", 1)
            put("currentStreak", newCurrentStreak)
            put("longestStreak", newLongestStreak)
            put("lastCompletedDate", today)
        }
        writableDatabase.insertWithOnConflict("local_game_streak", null, cv, SQLiteDatabase.CONFLICT_REPLACE)

        val dayCv = ContentValues().apply {
            put("completionDate", today)
            put("qualifyingGameType", qualifyingGameType.name)
            put("createdAt", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("local_streak_days", null, dayCv, SQLiteDatabase.CONFLICT_IGNORE)

        notifyDataChanged()
        GameStreak(newCurrentStreak, newLongestStreak, today)
    }

    suspend fun getStreakDays(): List<StreakDay> = withContext(Dispatchers.IO) {
        val list = mutableListOf<StreakDay>()
        val cursor = readableDatabase.rawQuery("SELECT * FROM local_streak_days ORDER BY completionDate DESC", null)
        cursor.use {
            while (it.moveToNext()) {
                list.add(
                    StreakDay(
                        id = it.getLong(it.getColumnIndexOrThrow("id")),
                        completionDate = it.getString(it.getColumnIndexOrThrow("completionDate")),
                        qualifyingGameType = GameType.valueOf(it.getString(it.getColumnIndexOrThrow("qualifyingGameType"))),
                        createdAt = it.getLong(it.getColumnIndexOrThrow("createdAt"))
                    )
                )
            }
        }
        list
    }

    suspend fun recordPuzzleDisplayed(puzzleId: String, puzzleType: String, title: String, difficulty: String): Long = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("puzzleId", puzzleId)
            put("puzzleType", puzzleType)
            put("title", title)
            put("difficulty", difficulty)
            put("isCompleted", 0)
            put("timestamp", System.currentTimeMillis())
        }
        writableDatabase.insert("local_puzzle_history", null, cv)
    }

    suspend fun recordPuzzleCompleted(puzzleId: String) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply {
            put("isCompleted", 1)
        }
        writableDatabase.update("local_puzzle_history", cv, "puzzleId = ?", arrayOf(puzzleId))
    }

    suspend fun getRecentPuzzleIds(limit: Int = 20): List<String> = withContext(Dispatchers.IO) {
        val list = mutableListOf<String>()
        val cursor = readableDatabase.rawQuery(
            "SELECT puzzleId FROM local_puzzle_history ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(it.getString(0))
            }
        }
        list
    }

    suspend fun getRecentPuzzleTypes(limit: Int = 3): List<String> = withContext(Dispatchers.IO) {
        val list = mutableListOf<String>()
        val cursor = readableDatabase.rawQuery(
            "SELECT DISTINCT puzzleType FROM (SELECT puzzleType, id FROM local_puzzle_history ORDER BY id DESC LIMIT ?) t",
            arrayOf(limit.toString())
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(it.getString(0))
            }
        }
        list
    }

    suspend fun clearAllTables() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.execSQL("DELETE FROM local_screenshots")
        db.execSQL("DELETE FROM local_game_sessions")
        db.execSQL("DELETE FROM local_cleanup_decisions")
        db.execSQL("DELETE FROM local_puzzle_results")
        db.execSQL("DELETE FROM local_game_streak")
        db.execSQL("DELETE FROM local_streak_days")
        db.execSQL("DELETE FROM local_puzzle_history")
        notifyDataChanged()
    }

    val liveDataVersion: Flow<Long> = _dataVersion.asStateFlow()

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = AppDatabase(context)
                INSTANCE = instance
                instance
            }
        }
    }
}
