package com.example.snaptask.viewmodel

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.cleaner.MediaCleaner
import com.example.snaptask.data.game.DecisionOperationStatus
import com.example.snaptask.data.game.GameFetchResult
import com.example.snaptask.data.game.GameStreak
import com.example.snaptask.data.game.PuzzleDifficulty
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.repository.GameCommunication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class CombinedGameStage {
    PICTURE_PUZZLE,
    CLEANUP_DECISION,
    FINAL_RESULTS,
}

data class CombinedGameState(
    val stage: CombinedGameStage = CombinedGameStage.PICTURE_PUZZLE,
    val puzzle: com.example.snaptask.data.game.VisualPuzzleModel? = null,
    val puzzleCompleted: Boolean = false,
    val sessionId: Long = 0,
    val screenshots: List<LocalScreenshotEntity> = emptyList(),
    val currentIndex: Int = 0,
    val keptCount: Int = 0,
    val deletedCount: Int = 0,
    val streak: GameStreak = GameStreak(0, 0, null),
    val pendingDeleteScreenshot: LocalScreenshotEntity? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val puzzleError: String? = null,
    val selectedDifficulty: PuzzleDifficulty = PuzzleDifficulty.MEDIUM,
    val preferredType: String? = null,
)

class CombinedGameViewModel(
    private val gameCommunication: GameCommunication,
    private val mediaCleaner: MediaCleaner,
) : ViewModel() {

    private val _state = MutableStateFlow(CombinedGameState())
    val state: StateFlow<CombinedGameState> = _state.asStateFlow()

    init {
        loadStreak()
    }

    fun loadStreak() {
        viewModelScope.launch {
            val s = gameCommunication.refreshStreak()
            _state.value = _state.value.copy(streak = s)
        }
    }

    fun startCombinedSession(
        difficulty: PuzzleDifficulty = _state.value.selectedDifficulty,
        preferredType: String? = _state.value.preferredType,
        onReady: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                isLoading = true,
                errorMessage = null,
                puzzleError = null,
                selectedDifficulty = difficulty,
                preferredType = preferredType
            )
            val eligible = gameCommunication.getRandomScreenshotsForCleanup(5)
            val sessionId = gameCommunication.startCleanupSession(eligible.size.coerceAtLeast(1))

            // Fetch a brand new, non-repeating puzzle directly from MySQL via PHP REST API
            val puzzleResult = gameCommunication.generateOrFetchPuzzle(
                sessionId = sessionId,
                difficulty = difficulty,
                preferredType = preferredType
            )

            val loadedPuzzle = (puzzleResult as? GameFetchResult.Success)?.data
            val puzzleError = when (puzzleResult) {
                is GameFetchResult.Success -> null
                is GameFetchResult.Empty -> puzzleResult.message
                is GameFetchResult.Error -> puzzleResult.message
            }

            _state.value = CombinedGameState(
                stage = CombinedGameStage.PICTURE_PUZZLE,
                puzzle = loadedPuzzle,
                puzzleCompleted = false,
                sessionId = sessionId,
                screenshots = eligible,
                currentIndex = 0,
                keptCount = 0,
                deletedCount = 0,
                isLoading = false,
                streak = gameCommunication.streakState.value,
                errorMessage = if (eligible.isEmpty()) "No photos found in folder. Select and scan a folder to play the cleanup stage." else null,
                puzzleError = puzzleError,
                selectedDifficulty = difficulty,
                preferredType = preferredType
            )
            onReady()
        }
    }

    fun retryPuzzle(difficulty: PuzzleDifficulty = _state.value.selectedDifficulty) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, puzzleError = null, selectedDifficulty = difficulty)
            val puzzleResult = gameCommunication.generateOrFetchPuzzle(
                sessionId = _state.value.sessionId,
                difficulty = difficulty,
                preferredType = _state.value.preferredType
            )
            when (puzzleResult) {
                is GameFetchResult.Success -> {
                    _state.value = _state.value.copy(
                        puzzle = puzzleResult.data,
                        isLoading = false,
                        puzzleError = null
                    )
                }
                is GameFetchResult.Empty -> {
                    _state.value = _state.value.copy(
                        puzzle = null,
                        isLoading = false,
                        puzzleError = puzzleResult.message
                    )
                }
                is GameFetchResult.Error -> {
                    _state.value = _state.value.copy(
                        puzzle = null,
                        isLoading = false,
                        puzzleError = puzzleResult.message
                    )
                }
            }
        }
    }

    fun onPuzzleCompleted() {
        val p = _state.value.puzzle
        viewModelScope.launch {
            if (p != null) {
                gameCommunication.completePuzzleStage(p.puzzleId, _state.value.sessionId)
            }
            _state.value = _state.value.copy(
                puzzleCompleted = true,
                stage = if (_state.value.screenshots.isNotEmpty()) CombinedGameStage.CLEANUP_DECISION else CombinedGameStage.FINAL_RESULTS
            )
        }
    }

    fun onKeep() {
        val current = currentScreenshot() ?: return
        viewModelScope.launch {
            gameCommunication.recordKeepDecision(_state.value.sessionId, current)
            val newKept = _state.value.keptCount + 1
            advanceOrComplete(newKept = newKept, newDeleted = _state.value.deletedCount)
        }
    }

    fun onDeleteRequested(launcher: ActivityResultLauncher<IntentSenderRequest>) {
        val current = currentScreenshot() ?: return
        _state.value = _state.value.copy(pendingDeleteScreenshot = current)

        val uri = try {
            Uri.parse(current.contentUri)
        } catch (_: Exception) {
            null
        }

        if (uri == null) {
            _state.value = _state.value.copy(
                errorMessage = "Invalid photo URI for deletion.",
                pendingDeleteScreenshot = null
            )
            return
        }

        val launched = mediaCleaner.requestOsPermanentDelete(listOf(uri), launcher)
        if (!launched) {
            // Fallback for Android < 11 or non-MediaStore SAF providers with granted folder access
            onDeletionConfirmed()
        }
    }

    fun onDeletionConfirmed() {
        val pending = _state.value.pendingDeleteScreenshot ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)

            val targetUris = try {
                listOf(Uri.parse(pending.contentUri))
            } catch (_: Exception) {
                emptyList()
            }
            // Permanently delete photo from device storage and local database
            mediaCleaner.onPermanentDeleteConfirmed(targetUris, listOf(pending.id))

            gameCommunication.recordDeleteDecision(
                sessionId = _state.value.sessionId,
                screenshot = pending,
                status = DecisionOperationStatus.SUCCESS
            )

            val newDeleted = _state.value.deletedCount + 1
            _state.value = _state.value.copy(
                pendingDeleteScreenshot = null,
                isLoading = false
            )
            advanceOrComplete(newKept = _state.value.keptCount, newDeleted = newDeleted)
        }
    }

    fun onDeletionCancelled() {
        val pending = _state.value.pendingDeleteScreenshot ?: return
        viewModelScope.launch {
            gameCommunication.recordDeleteDecision(
                sessionId = _state.value.sessionId,
                screenshot = pending,
                status = DecisionOperationStatus.CANCELLED
            )
            _state.value = _state.value.copy(
                pendingDeleteScreenshot = null,
                errorMessage = "Deletion cancelled. Photo remains in your folder. You may retry or choose KEEP."
            )
        }
    }

    private fun currentScreenshot(): LocalScreenshotEntity? {
        val list = _state.value.screenshots
        val idx = _state.value.currentIndex
        return if (idx in list.indices) list[idx] else null
    }

    private suspend fun advanceOrComplete(newKept: Int, newDeleted: Int) {
        val nextIdx = _state.value.currentIndex + 1
        val total = _state.value.screenshots.size

        if (nextIdx >= total) {
            // Entire session complete (Puzzle + all screenshot decisions)!
            val updatedStreak = gameCommunication.completeCleanupSession(_state.value.sessionId)
            _state.value = _state.value.copy(
                currentIndex = nextIdx,
                keptCount = newKept,
                deletedCount = newDeleted,
                stage = CombinedGameStage.FINAL_RESULTS,
                streak = updatedStreak
            )
        } else {
            _state.value = _state.value.copy(
                currentIndex = nextIdx,
                keptCount = newKept,
                deletedCount = newDeleted,
                errorMessage = null
            )
        }
    }

    fun reset() {
        _state.value = CombinedGameState(streak = gameCommunication.streakState.value)
    }

    class Factory(
        private val gameCommunication: GameCommunication,
        private val mediaCleaner: MediaCleaner
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CombinedGameViewModel(gameCommunication, mediaCleaner) as T
        }
    }
}
