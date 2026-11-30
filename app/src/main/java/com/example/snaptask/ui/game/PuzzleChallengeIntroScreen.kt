package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun PuzzleChallengeIntroScreen(
    streak: GameStreak,
    onStartPuzzle: () -> Unit,
    onOpenStreakHistory: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SnapTaskColors.Surface)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = "Back",
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = "Puzzle Challenge",
                    style = SnapTaskType.AppBarTitle,
                    color = SnapTaskColors.Burgundy,
                )
            }

            // Central Content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(SnapTaskColors.Burgundy.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_puzzle_piece),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "Brain Teasers & Puzzles",
                    style = SnapTaskType.Headline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = SnapTaskColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Solve picture puzzles, logical deductions, riddles, and AI-generated questions in rapid 5-question sessions. Completely independent of your photos.",
                    style = SnapTaskType.Body,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Stats Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SnapTaskColors.Surface)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_flame_streak),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${streak.currentStreak} Days",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = SnapTaskColors.Burgundy,
                            )
                        }
                        Text(
                            text = "Daily Streak",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "6 Types",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                        Text(
                            text = "Categories",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "5 Qs",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                        Text(
                            text = "Per Session",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }
            }

            // Bottom CTA
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SnapTaskPrimaryButton(
                    label = "START PUZZLE",
                    onClick = onStartPuzzle,
                    modifier = Modifier.fillMaxWidth(),
                )

                SnapTaskSecondaryButton(
                    label = "VIEW STREAK CALENDAR",
                    onClick = onOpenStreakHistory,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
