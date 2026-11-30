package com.example.snaptask.viewmodel

import android.net.Uri
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.cleaner.MediaCleaner
import com.example.snaptask.data.game.DecisionOperationStatus
import com.example.snaptask.data.game.GameStreak
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.data.repository.GameRepository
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
)

class CombinedGameViewModel(
    private val repository: GameRepository,
    private val mediaCleaner: MediaCleaner,
) : ViewModel() {

    private val _state = MutableStateFlow(CombinedGameState())
    val state: StateFlow<CombinedGameState> = _state.asStateFlow()

    init {
        loadStreak()
    }

    fun loadStreak() {
        viewModelScope.launch {
            val s = repository.refreshStreak()
            _state.value = _state.value.copy(streak = s)
        }
    }

    fun startCombinedSession(onReady: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null)
            val eligible = repository.getRandomScreenshotsForCleanup(5)
            val sessionId = repository.startCleanupSession(eligible.size.coerceAtLeast(1))

            // Fetch a brand new, non-repeating puzzle for this session
            val newPuzzle = repository.generateOrFetchPuzzle(sessionId)

            _state.value = CombinedGameState(
                stage = CombinedGameStage.PICTURE_PUZZLE,
                puzzle = newPuzzle,
                puzzleCompleted = false,
                sessionId = sessionId,
                screenshots = eligible,
                currentIndex = 0,
                keptCount = 0,
                deletedCount = 0,
                isLoading = false,
                streak = repository.streakState.value,
                errorMessage = if (eligible.isEmpty()) "No screenshots found in gallery. Add or scan screenshots to play the cleanup stage." else null
            )
            onReady()
        }
    }

    fun onPuzzleCompleted() {
        val p = _state.value.puzzle
        viewModelScope.launch {
            if (p != null) {
                repository.completePuzzleStage(p.puzzleId, _state.value.sessionId)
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
            repository.recordKeepDecision(_state.value.sessionId, current)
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
                errorMessage = "Invalid screenshot URI for deletion.",
                pendingDeleteScreenshot = null
            )
            return
        }

        val launched = mediaCleaner.requestTrash(listOf(uri), launcher)
        if (!launched) {
            _state.value = _state.value.copy(
                errorMessage = "Could not trigger deletion dialog. Screenshot kept.",
                pendingDeleteScreenshot = null
            )
        }
    }

    fun onDeletionConfirmed() {
        val pending = _state.value.pendingDeleteScreenshot ?: return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)

            // Move to Recently Deleted (Trash)
            mediaCleaner.onTrashConfirmed(listOf(pending.id))

            repository.recordDeleteDecision(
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
            repository.recordDeleteDecision(
                sessionId = _state.value.sessionId,
                screenshot = pending,
                status = DecisionOperationStatus.CANCELLED
            )
            _state.value = _state.value.copy(
                pendingDeleteScreenshot = null,
                errorMessage = "Deletion cancelled. Screenshot remains in your gallery. You may retry or choose KEEP."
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
            val updatedStreak = repository.completeCleanupSession(_state.value.sessionId)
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
        _state.value = CombinedGameState(streak = repository.streakState.value)
    }

    class Factory(
        private val repository: GameRepository,
        private val mediaCleaner: MediaCleaner
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CombinedGameViewModel(repository, mediaCleaner) as T
        }
    }
}
