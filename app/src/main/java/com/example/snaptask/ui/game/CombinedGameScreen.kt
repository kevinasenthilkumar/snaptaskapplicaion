package com.example.snaptask.ui.game

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.snaptask.viewmodel.CombinedGameState
import com.example.snaptask.viewmodel.CombinedGameStage

@Composable
fun CombinedGameScreen(
    state: CombinedGameState,
    deleteLauncher: ActivityResultLauncher<IntentSenderRequest>,
    onPuzzleCompleted: () -> Unit,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.stage) {
        CombinedGameStage.PICTURE_PUZZLE -> {
            PicturePuzzleStage(
                puzzle = state.puzzle,
                onPuzzleCompleted = onPuzzleCompleted,
                onBack = onBackToHome,
                modifier = modifier,
            )
        }

        CombinedGameStage.CLEANUP_DECISION -> {
            val current = if (state.currentIndex in state.screenshots.indices) {
                state.screenshots[state.currentIndex]
            } else null

            CombinedGameCleanupStage(
                currentScreenshot = current,
                currentIndex = state.currentIndex,
                totalCount = state.screenshots.size,
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onKeep = onKeep,
                onDelete = onDelete,
                onBack = onBackToHome,
                modifier = modifier,
            )
        }

        CombinedGameStage.FINAL_RESULTS -> {
            CombinedGameResultStage(
                totalReviewed = state.screenshots.size,
                keptCount = state.keptCount,
                deletedCount = state.deletedCount,
                streak = state.streak,
                onBackToHome = onBackToHome,
                modifier = modifier,
            )
        }
    }
}
