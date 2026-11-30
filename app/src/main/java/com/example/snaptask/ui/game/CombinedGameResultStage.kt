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
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun CombinedGameResultStage(
    totalReviewed: Int,
    keptCount: Int,
    deletedCount: Int,
    streak: GameStreak,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                text = "Challenge Completed! 🎉",
                style = SnapTaskType.Headline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = SnapTaskColors.Burgundy,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )

            // Center Trophy / Checkmark & Stats Card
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
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = "Success",
                        modifier = Modifier.size(48.dp),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Streak Banner
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SnapTaskColors.AmberOrange.copy(alpha = 0.15f))
                        .border(1.dp, SnapTaskColors.AmberOrange, RoundedCornerShape(20.dp))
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
                        text = "🔥 Your streak: ${streak.currentStreak} days",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SnapTaskColors.AmberOrange,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Detailed Results Breakdown Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SnapTaskColors.Surface)
                        .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Stage 1 status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_puzzle_piece),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Picture Puzzle",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = SnapTaskColors.TextPrimary,
                            )
                        }

                        Text(
                            text = "Completed ✓",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF2E7D32),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(BorderColor)
                    )

                    // Stage 2 summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Screenshots reviewed",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                        Text(
                            text = "$totalReviewed",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Screenshots kept",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                        Text(
                            text = "$keptCount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF2E7D32),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Screenshots deleted",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                        Text(
                            text = "$deletedCount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = SnapTaskColors.Burgundy,
                        )
                    }

                    if (streak.longestStreak > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(BorderColor)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Longest streak",
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextSecondary,
                            )
                            Text(
                                text = "${streak.longestStreak} days",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = SnapTaskColors.Burgundy,
                            )
                        }
                    }
                }
            }

            // Bottom Back Button
            SnapTaskPrimaryButton(
                label = "BACK TO HOME",
                onClick = onBackToHome,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
