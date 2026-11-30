package com.example.snaptask.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.snaptask.data.game.GameStreak
import com.example.snaptask.data.game.StreakDay
import com.example.snaptask.data.repository.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameViewModel(
    private val repository: GameRepository,
) : ViewModel() {

    val streak: StateFlow<GameStreak> = repository.streakState

    private val _streakDays = MutableStateFlow<List<StreakDay>>(emptyList())
    val streakDays: StateFlow<List<StreakDay>> = _streakDays.asStateFlow()

    init {
        refreshStreak()
    }

    fun refreshStreak() {
        viewModelScope.launch {
            repository.refreshStreak()
            _streakDays.value = repository.getStreakDays()
        }
    }

    class Factory(private val repository: GameRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GameViewModel(repository) as T
        }
    }
}
