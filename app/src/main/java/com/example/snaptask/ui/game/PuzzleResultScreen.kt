package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.snaptask.R
import com.example.snaptask.data.game.GameStreak
import com.example.snaptask.data.game.PuzzleDifficulty
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun PuzzleResultScreen(
    totalQuestions: Int,
    correctCount: Int,
    incorrectCount: Int,
    score: Int,
    difficulty: PuzzleDifficulty,
    streak: GameStreak,
    onPlayAgain: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accuracy = if (totalQuestions > 0) (correctCount * 100) / totalQuestions else 0

    val motivationalMsg = when {
        accuracy >= 80 -> "Outstanding brain performance! You aced this puzzle session."
        accuracy >= 60 -> "Great thinking! Keep practicing to push your score even higher."
        else -> "Good effort! Every puzzle strengthens your problem-solving skills."
    }

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header
            Text(
                text = "Puzzle Completed!",
                style = SnapTaskType.Headline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = SnapTaskColors.Burgundy,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )

            // Center Stats Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(SnapTaskColors.Burgundy.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_puzzle_piece),
                        contentDescription = "Puzzle Done",
                        modifier = Modifier.size(48.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Streak Banner
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFFFF3E0))
                        .border(1.dp, Color(0xFFFFB74D), RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_flame_streak),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${streak.currentStreak}-Day Daily Streak Active!",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFFE65100),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Stats Grid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SnapTaskColors.Surface)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$score",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = SnapTaskColors.Burgundy,
                        )
                        Text(
                            text = "Score",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$correctCount / $totalQuestions",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = Color(0xFF2E7D32),
                        )
                        Text(
                            text = "Correct",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$accuracy%",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                        Text(
                            text = "Accuracy",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = motivationalMsg,
                    style = SnapTaskType.Body,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Bottom Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SnapTaskPrimaryButton(
                    label = "PLAY ANOTHER PUZZLE",
                    onClick = onPlayAgain,
                    modifier = Modifier.fillMaxWidth(),
                )

                SnapTaskSecondaryButton(
                    label = "BACK TO HOME",
                    onClick = onBackToHome,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
