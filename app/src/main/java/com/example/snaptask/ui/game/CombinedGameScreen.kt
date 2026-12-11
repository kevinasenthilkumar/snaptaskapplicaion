package com.example.snaptask.ui.game

import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import com.example.snaptask.viewmodel.CombinedGameStage
import com.example.snaptask.viewmodel.CombinedGameState

@Composable
fun CombinedGameScreen(
    state: CombinedGameState,
    deleteLauncher: ActivityResultLauncher<IntentSenderRequest>,
    onPuzzleCompleted: () -> Unit,
    onRetryPuzzle: () -> Unit = {},
    onKeep: () -> Unit,
    onDelete: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state.stage) {
        CombinedGameStage.PICTURE_PUZZLE -> {
            val loadedPuzzle = state.puzzle
            when {
                state.isLoading && loadedPuzzle == null -> {
                    DoodleBackground(modifier = modifier) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            CircularProgressIndicator(color = SnapTaskColors.Burgundy)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Fetching fresh puzzle from SnapTask database...",
                                style = SnapTaskType.Body,
                                color = SnapTaskColors.TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                loadedPuzzle == null -> {
                    DoodleBackground(modifier = modifier) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(SnapTaskColors.Surface)
                                    .border(1.dp, Color(0xFF232A3B), RoundedCornerShape(18.dp))
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Unable to Load Database Puzzle",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = SnapTaskColors.TextPrimary,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = state.puzzleError
                                        ?: "Could not retrieve a game record from the server. Check your PHP/MySQL connection and try again.",
                                    style = SnapTaskType.Body,
                                    color = SnapTaskColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Spacer(modifier = Modifier.height(18.dp))
                            SnapTaskPrimaryButton(
                                label = "RETRY FETCH",
                                onClick = onRetryPuzzle,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            SnapTaskSecondaryButton(
                                label = "Back to Home",
                                onClick = onBackToHome,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                else -> {
                    PicturePuzzleStage(
                        puzzle = loadedPuzzle,
                        onPuzzleCompleted = onPuzzleCompleted,
                        onBack = onBackToHome,
                        modifier = modifier,
                    )
                }
            }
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
