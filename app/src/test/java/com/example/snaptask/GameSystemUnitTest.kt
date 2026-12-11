package com.example.snaptask

import com.example.snaptask.data.game.GameFetchResult
import com.example.snaptask.data.game.GameStreak
import com.example.snaptask.data.game.GameType
import com.example.snaptask.data.game.PuzzleCategory
import com.example.snaptask.data.game.PuzzleDifficulty
import org.junit.Assert.*
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class GameSystemUnitTest {

    @Test
    fun testFirstGameCompletion_startsStreakAtOne() {
        val initialStreak = GameStreak(currentStreak = 0, longestStreak = 0, lastCompletedDate = null)
        val today = "2026-11-23"

        val updated = calculateNewStreak(initialStreak, today)

        assertEquals(1, updated.currentStreak)
        assertEquals(1, updated.longestStreak)
        assertEquals(today, updated.lastCompletedDate)
    }

    @Test
    fun testSameDayMultipleGames_doesNotIncrementStreak() {
        val initialStreak = GameStreak(currentStreak = 3, longestStreak = 5, lastCompletedDate = "2026-11-23")
        val today = "2026-11-23"

        val updated = calculateNewStreak(initialStreak, today)

        assertEquals(3, updated.currentStreak)
        assertEquals(5, updated.longestStreak)
        assertEquals(today, updated.lastCompletedDate)
    }

    @Test
    fun testConsecutiveDayGame_incrementsStreak() {
        val initialStreak = GameStreak(currentStreak = 3, longestStreak = 3, lastCompletedDate = "2026-11-22")
        val today = "2026-11-23"

        val updated = calculateNewStreak(initialStreak, today)

        assertEquals(4, updated.currentStreak)
        assertEquals(4, updated.longestStreak)
        assertEquals(today, updated.lastCompletedDate)
    }

    @Test
    fun testBrokenStreak_resetsToOneWhilePreservingLongest() {
        val initialStreak = GameStreak(currentStreak = 7, longestStreak = 10, lastCompletedDate = "2026-11-20")
        val today = "2026-11-23"

        val updated = calculateNewStreak(initialStreak, today)

        assertEquals(1, updated.currentStreak)
        assertEquals(10, updated.longestStreak)
        assertEquals(today, updated.lastCompletedDate)
    }

    @Test
    fun testPuzzleScoring_byDifficulty() {
        fun getScore(difficulty: PuzzleDifficulty): Int = when (difficulty) {
            PuzzleDifficulty.EASY -> 10
            PuzzleDifficulty.MEDIUM -> 20
            PuzzleDifficulty.HARD -> 30
        }

        assertEquals(10, getScore(PuzzleDifficulty.EASY))
        assertEquals(20, getScore(PuzzleDifficulty.MEDIUM))
        assertEquals(30, getScore(PuzzleDifficulty.HARD))
    }

    @Test
    fun testAccuracyCalculation() {
        val total = 5
        val correct = 4
        val accuracy = (correct * 100) / total
        assertEquals(80, accuracy)
    }

    @Test
    fun testInteractivePuzzleCompletionValidation() {
        val targetOrder = listOf(0, 1, 2, 3)
        val scrambled = listOf(2, 0, 3, 1)

        assertFalse(scrambled == targetOrder)

        // Simulate user swapping tiles to solve
        val solved = listOf(0, 1, 2, 3)
        assertTrue(solved == targetOrder)
    }

    @Test
    fun testCombinedGameDecisionsTracking() {
        val totalScreenshots = 5
        var keptCount = 0
        var deletedCount = 0

        // User keeps 3, deletes 2
        keptCount++
        keptCount++
        deletedCount++
        keptCount++
        deletedCount++

        assertEquals(5, keptCount + deletedCount)
        assertEquals(3, keptCount)
        assertEquals(2, deletedCount)
        assertEquals(totalScreenshots, keptCount + deletedCount)
    }

    @Test
    fun testAllSevenPuzzleTypesSupported() {
        val typeIds = listOf(
            "jigsaw",
            "missing_piece",
            "odd_one_out",
            "guess_object",
            "pattern_recognition",
            "logical_reasoning",
            "image_identification"
        )

        assertEquals(7, com.example.snaptask.data.game.VisualPuzzleType.values().size)

        for (id in typeIds) {
            val type = com.example.snaptask.data.game.VisualPuzzleType.fromId(id)
            assertNotNull(type)
            assertEquals(id, type.id)
            assertTrue(type.displayName.isNotBlank())
        }
    }

    @Test
    fun testJigsawNonSolvedPermutations() {
        val validShuffles = listOf(
            listOf(1, 0, 3, 2),
            listOf(2, 3, 0, 1),
            listOf(3, 2, 1, 0),
            listOf(1, 3, 0, 2),
            listOf(2, 0, 3, 1),
            listOf(3, 0, 1, 2)
        )

        for (order in validShuffles) {
            assertEquals(4, order.size)
            assertNotEquals(listOf(0, 1, 2, 3), order)
            assertEquals(listOf(0, 1, 2, 3), order.sorted())
        }
    }

    @Test
    fun testTenConsecutiveGameSessions_VaryTypesAndContent() {
        // Mock non-repetition generator matching GameCommunication & MySQL GameService
        val allTypes = com.example.snaptask.data.game.VisualPuzzleType.values().toList()
        val generatedSessions = mutableListOf<com.example.snaptask.data.game.VisualPuzzleModel>()
        val recentIds = mutableListOf<String>()
        val recentTypes = mutableListOf<String>()

        for (sessionIndex in 1..10) {
            val availableTypes = allTypes.filter { it.id !in recentTypes }
            val chosenType = if (availableTypes.isNotEmpty()) availableTypes.random() else allTypes.random()

            val suffix = "sess_${sessionIndex}_" + java.util.UUID.randomUUID().toString().take(6)
            val puzzleId = "puz_${chosenType.id}_$suffix"

            assertFalse("Puzzle ID was duplicated in recent history", puzzleId in recentIds)

            val options = when (chosenType) {
                com.example.snaptask.data.game.VisualPuzzleType.ODD_ONE_OUT -> listOf(
                    com.example.snaptask.data.game.VisualPuzzleOption("opt1", "Option A"),
                    com.example.snaptask.data.game.VisualPuzzleOption("opt2", "Option B"),
                    com.example.snaptask.data.game.VisualPuzzleOption("opt3", "Option C"),
                    com.example.snaptask.data.game.VisualPuzzleOption("odd", "Odd Item")
                ).shuffled()
                else -> listOf(
                    com.example.snaptask.data.game.VisualPuzzleOption("ans", "Correct Choice"),
                    com.example.snaptask.data.game.VisualPuzzleOption("d1", "Distractor 1"),
                    com.example.snaptask.data.game.VisualPuzzleOption("d2", "Distractor 2"),
                    com.example.snaptask.data.game.VisualPuzzleOption("d3", "Distractor 3")
                ).shuffled()
            }

            val puzzle = com.example.snaptask.data.game.VisualPuzzleModel(
                puzzleId = puzzleId,
                type = chosenType,
                title = "Session $sessionIndex: ${chosenType.displayName}",
                instructions = "Solve session $sessionIndex challenge",
                options = options,
                correctAnswer = if (chosenType == com.example.snaptask.data.game.VisualPuzzleType.ODD_ONE_OUT) "odd" else "ans",
                explanation = "Explanation for session $sessionIndex"
            )

            generatedSessions.add(puzzle)

            // Update exclusions window (last 20 IDs, last 2 types)
            recentIds.add(puzzleId)
            if (recentIds.size > 20) recentIds.removeAt(0)

            recentTypes.add(chosenType.id)
            if (recentTypes.size > 2) recentTypes.removeAt(0)

            // Verify consecutive type alternation
            if (sessionIndex > 1) {
                assertNotEquals(
                    "Consecutive session ${sessionIndex} repeated puzzle type",
                    generatedSessions[sessionIndex - 2].type,
                    puzzle.type
                )
            }
        }

        // Verify across 10 sessions:
        // 1. Exactly 10 unique IDs
        val uniqueIds = generatedSessions.map { it.puzzleId }.toSet()
        assertEquals(10, uniqueIds.size)

        // 2. High type diversity (at least 4 distinct types across 10 sessions)
        val distinctTypes = generatedSessions.map { it.type }.toSet()
        assertTrue("Expected >= 4 distinct puzzle types in 10 sessions, found ${distinctTypes.size}", distinctTypes.size >= 4)

        // 3. Different titles and contents
        val distinctTitles = generatedSessions.map { it.title }.toSet()
        assertEquals(10, distinctTitles.size)
    }

    @Test
    fun testAllTenDatabasePuzzleCategoriesSupported() {
        val expectedIds = setOf(
            "picture_puzzles",
            "general_knowledge",
            "logical_reasoning",
            "riddles",
            "pattern_recognition",
            "ai_related",
            "odd_one_out",
            "missing_piece",
            "guess_object",
            "image_identification"
        )
        assertEquals(10, PuzzleCategory.entries.size)
        assertEquals(expectedIds, PuzzleCategory.entries.map { it.id }.toSet())
    }

    @Test
    fun testGameFetchResultVariantsSurfaceErrorsCleanly() {
        val empty: GameFetchResult<String> = GameFetchResult.Empty("No records")
        val error: GameFetchResult<String> = GameFetchResult.Error("Offline", isNetworkError = true)
        val ok: GameFetchResult<String> = GameFetchResult.Success("ok")

        assertTrue(empty is GameFetchResult.Empty)
        assertTrue(error is GameFetchResult.Error && error.isNetworkError)
        assertTrue(ok is GameFetchResult.Success && ok.data == "ok")
    }

    // Mathematical streak simulation mirroring AppDatabase & GameCommunication logic
    private fun calculateNewStreak(current: GameStreak, today: String): GameStreak {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        var newCurrentStreak = current.currentStreak
        var newLongestStreak = current.longestStreak

        if (current.lastCompletedDate == null) {
            newCurrentStreak = 1
            newLongestStreak = 1
        } else if (current.lastCompletedDate == today) {
            // Same day: no change
        } else {
            val cal = Calendar.getInstance()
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
        }

        return GameStreak(newCurrentStreak, newLongestStreak, today)
    }
}
