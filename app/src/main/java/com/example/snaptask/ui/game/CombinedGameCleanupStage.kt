package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.components.getCategoryIcon
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun CombinedGameCleanupStage(
    currentScreenshot: LocalScreenshotEntity?,
    currentIndex: Int,
    totalCount: Int,
    isLoading: Boolean,
    errorMessage: String?,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = if (totalCount > 0) (currentIndex + 1).toFloat() / totalCount.toFloat() else 0f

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
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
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

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Cleanup Challenge",
                            style = SnapTaskType.AppBarTitle,
                            color = SnapTaskColors.Burgundy,
                        )
                        Text(
                            text = "Screenshot ${currentIndex + 1} of $totalCount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = SnapTaskColors.TextPrimary,
                        )
                    }

                    Spacer(modifier = Modifier.size(40.dp))
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = SnapTaskColors.Burgundy,
                    trackColor = SnapTaskColors.Burgundy.copy(alpha = 0.15f),
                )
            }

            // Screenshot Preview & Information Card
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (currentScreenshot != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.5.dp, BorderColor, RoundedCornerShape(18.dp))
                            .background(SnapTaskColors.Surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = currentScreenshot.contentUri,
                            contentDescription = currentScreenshot.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // AI Classification Insight Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SnapTaskColors.Surface)
                            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "AI identified this screenshot as:",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(SnapTaskColors.Burgundy.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(getCategoryIcon(currentScreenshot.category)),
                                    contentDescription = currentScreenshot.category,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentScreenshot.category,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = SnapTaskColors.TextPrimary,
                                )
                                Text(
                                    text = currentScreenshot.summary ?: currentScreenshot.extractedTitle ?: currentScreenshot.displayName,
                                    style = SnapTaskType.Caption,
                                    color = SnapTaskColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "What would you like to do?",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SnapTaskColors.TextPrimary,
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No screenshot available.",
                            style = SnapTaskType.Body,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage,
                        style = SnapTaskType.Caption,
                        color = Color(0xFFC62828),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Bottom Actions (KEEP & DELETE)
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = SnapTaskColors.Burgundy)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    SnapTaskSecondaryButton(
                        label = "KEEP",
                        onClick = onKeep,
                        modifier = Modifier.weight(1f),
                    )

                    SnapTaskPrimaryButton(
                        label = "DELETE",
                        onClick = onDelete,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
