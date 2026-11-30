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
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun CleanupResultScreen(
    totalReviewed: Int,
    keptCount: Int,
    deletedCount: Int,
    streak: GameStreak,
    onPlayAgain: () -> Unit,
    onBackToHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motivationalMsg = if (deletedCount > 0) {
        "Awesome job! Your phone gallery is lighter, cleaner, and clutter-free."
    } else {
        "All 5 screenshots carefully reviewed and kept! Your gallery is safe and organized."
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
                text = "Session Complete!",
                style = SnapTaskType.Headline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = SnapTaskColors.Burgundy,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )

            // Center Trophy / Checkmark & Stats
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
                        text = "${streak.currentStreak}-Day Daily Streak Active!",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = SnapTaskColors.AmberOrange,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Stats Grid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SnapTaskColors.Surface)
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$totalReviewed",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                        Text(
                            text = "Reviewed",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$keptCount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = Color(0xFF2E7D32),
                        )
                        Text(
                            text = "Kept",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(36.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$deletedCount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = SnapTaskColors.Burgundy,
                        )
                        Text(
                            text = "Deleted",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = motivationalMsg,
                    style = SnapTaskType.Body,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // Bottom Buttons
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SnapTaskPrimaryButton(
                    label = "PLAY AGAIN",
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
