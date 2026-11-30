package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
fun CleanupChallengeIntroScreen(
    streak: GameStreak,
    isLoading: Boolean,
    errorMessage: String?,
    onStartChallenge: () -> Unit,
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
                    text = "Cleanup Challenge",
                    style = SnapTaskType.AppBarTitle,
                    color = SnapTaskColors.Burgundy,
                )
            }

            // Central Content Card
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
                        painter = painterResource(R.drawable.ic_cleanup_broom),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "5-Screenshot Cleanup",
                    style = SnapTaskType.Headline.copy(fontSize = 24.sp, lineHeight = 30.sp),
                    color = SnapTaskColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Review five random screenshots directly from your gallery. Quickly decide what to KEEP and what to DELETE with full control.",
                    style = SnapTaskType.Body,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )

                Spacer(modifier = Modifier.height(28.dp))

                // Streak & Info Stat Row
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
                            text = "5 Items",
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

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(32.dp)
                            .background(BorderColor)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${streak.longestStreak} Days",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                        Text(
                            text = "Best Streak",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = errorMessage,
                        style = SnapTaskType.Caption,
                        color = Color(0xFFC62828),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Bottom CTA
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SnapTaskColors.Burgundy)
                    }
                } else {
                    SnapTaskPrimaryButton(
                        label = "START CHALLENGE",
                        onClick = onStartChallenge,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
