package com.example.snaptask.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.game.*
import com.example.snaptask.data.repository.GameCommunication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PuzzleGameState(
    val sessionId: Long = 0,
    val selectedCategory: PuzzleCategory = PuzzleCategory.GENERAL_KNOWLEDGE,
    val selectedDifficulty: PuzzleDifficulty = PuzzleDifficulty.MEDIUM,
    val questions: List<PuzzleQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val selectedAnswer: String? = null,
    val isSubmitted: Boolean = false,
    val isCorrect: Boolean = false,
    val correctCount: Int = 0,
    val incorrectCount: Int = 0,
    val score: Int = 0,
    val isCompleted: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val streak: GameStreak = GameStreak(0, 0, null),
)

class PuzzleGameViewModel(
    private val gameCommunication: GameCommunication,
) : ViewModel() {

    private val _state = MutableStateFlow(PuzzleGameState())
    val state: StateFlow<PuzzleGameState> = _state.asStateFlow()

    init {
        loadStreak()
    }

    fun loadStreak() {
        viewModelScope.launch {
            val s = gameCommunication.refreshStreak()
            _state.value = _state.value.copy(streak = s)
        }
    }

    fun selectCategory(category: PuzzleCategory) {
        _state.value = _state.value.copy(selectedCategory = category)
    }

    fun selectDifficulty(difficulty: PuzzleDifficulty) {
        _state.value = _state.value.copy(selectedDifficulty = difficulty)
    }

    fun startPuzzleSession(onReady: () -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null)
            val sessionId = gameCommunication.startPuzzleSession()
            val result = gameCommunication.fetchPuzzleQuestions(
                category = _state.value.selectedCategory,
                difficulty = _state.value.selectedDifficulty,
                count = 5
            )

            val questions = when (result) {
                is GameFetchResult.Success -> result.data
                is GameFetchResult.Empty -> {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = result.message
                    )
                    return@launch
                }
                is GameFetchResult.Error -> {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        errorMessage = result.message
                    )
                    return@launch
                }
            }

            _state.value = _state.value.copy(
                sessionId = sessionId,
                questions = questions,
                currentIndex = 0,
                selectedAnswer = null,
                isSubmitted = false,
                isCorrect = false,
                correctCount = 0,
                incorrectCount = 0,
                score = 0,
                isCompleted = false,
                isLoading = false,
                streak = gameCommunication.streakState.value
            )
            onReady()
        }
    }

    fun selectOption(option: String) {
        if (!_state.value.isSubmitted) {
            _state.value = _state.value.copy(selectedAnswer = option)
        }
    }

    fun submitAnswer() {
        val s = _state.value
        val currentQ = currentQuestion() ?: return
        val chosen = s.selectedAnswer ?: return
        if (s.isSubmitted) return

        val correct = chosen.trim().equals(currentQ.correctAnswer.trim(), ignoreCase = true)
        val points = when (s.selectedDifficulty) {
            PuzzleDifficulty.EASY -> 10
            PuzzleDifficulty.MEDIUM -> 20
            PuzzleDifficulty.HARD -> 30
        }
        val gainedScore = if (correct) points else 0

        _state.value = s.copy(
            isSubmitted = true,
            isCorrect = correct,
            correctCount = if (correct) s.correctCount + 1 else s.correctCount,
            incorrectCount = if (!correct) s.incorrectCount + 1 else s.incorrectCount,
            score = s.score + gainedScore
        )
    }

    fun nextQuestion() {
        val s = _state.value
        val nextIdx = s.currentIndex + 1
        if (nextIdx >= s.questions.size) {
            // Puzzle finished!
            viewModelScope.launch {
                val updatedStreak = gameCommunication.completePuzzleSession(
                    sessionId = s.sessionId,
                    category = s.selectedCategory,
                    difficulty = s.selectedDifficulty,
                    count = s.questions.size,
                    correct = s.correctCount,
                    incorrect = s.incorrectCount,
                    score = s.score
                )
                _state.value = _state.value.copy(
                    isCompleted = true,
                    streak = updatedStreak
                )
            }
        } else {
            _state.value = s.copy(
                currentIndex = nextIdx,
                selectedAnswer = null,
                isSubmitted = false,
                isCorrect = false
            )
        }
    }

    fun currentQuestion(): PuzzleQuestion? {
        val list = _state.value.questions
        val idx = _state.value.currentIndex
        return if (idx in list.indices) list[idx] else null
    }

    fun restart() {
        _state.value = PuzzleGameState(
            selectedCategory = _state.value.selectedCategory,
            selectedDifficulty = _state.value.selectedDifficulty,
            streak = gameCommunication.streakState.value
        )
    }

    class Factory(private val gameCommunication: GameCommunication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PuzzleGameViewModel(gameCommunication) as T
        }
    }
}
