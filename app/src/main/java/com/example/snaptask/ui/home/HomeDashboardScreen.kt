package com.example.snaptask.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.ui.components.AnimatedPocketDoll
import com.example.snaptask.ui.components.BottomTab
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskBottomNavigation
import com.example.snaptask.ui.components.SnapTaskSearchField
import com.example.snaptask.ui.components.formatFileSize
import com.example.snaptask.ui.components.getCategoryIcon
import com.example.snaptask.ui.theme.AppFontFamily
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private object HomeColors {
    val ActionCardBg = SnapTaskColors.DarkCard
    val ActionCardSubtitle = SnapTaskColors.TextSecondary
    val CategoryBurgundy = SnapTaskColors.GoldenYellow
}

private fun inter(
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = AppFontFamily,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = 0.sp,
)

private val DateHeader = inter(11.sp, FontWeight.SemiBold)
private val Headline = inter(34.sp, lineHeight = 40.12.sp)
private val ActionTitle = inter(22.sp, FontWeight.SemiBold, 28.sp)
private val ActionMeta = inter(13.sp)
private val ActionBody = inter(14.sp, lineHeight = 21.sp)
private val SectionTitle = inter(16.sp, FontWeight.SemiBold)
private val RecordTitle = inter(15.sp, FontWeight.SemiBold)
private val RecordMeta = inter(12.sp, lineHeight = 16.5.sp)

@Composable
fun HomeDashboardScreen(
    totalCount: Int = 0,
    screenshots: List<LocalScreenshotEntity> = emptyList(),
    streakCount: Int = 0,
    onStartScan: () -> Unit,
    onDismissAll: () -> Unit = {},
    onOpenCategory: (String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSelectScreenshot: (Long) -> Unit,
    onStartGame: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onOpenStreakCalendar: () -> Unit = {},
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showDismissDialog by remember { mutableStateOf(false) }
    val todayFormatted = remember {
        val sdf = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
        sdf.format(Date()).uppercase(Locale.getDefault())
    }

    // Group screenshots by category
    val categoryGroups = remember(screenshots, searchQuery) {
        val filtered = if (searchQuery.isBlank()) screenshots
        else screenshots.filter {
            it.displayName.contains(searchQuery, ignoreCase = true) ||
            it.category.contains(searchQuery, ignoreCase = true) ||
            (it.ocrText?.contains(searchQuery, ignoreCase = true) == true) ||
            (it.summary?.contains(searchQuery, ignoreCase = true) == true) ||
            (it.extractedTitle?.contains(searchQuery, ignoreCase = true) == true) ||
            (it.extractedLocation?.contains(searchQuery, ignoreCase = true) == true)
        }
        filtered.groupBy { it.category }
            .toList()
            .sortedByDescending { it.second.size }
    }

    val totalBytes = remember(screenshots) {
        screenshots.sumOf { it.size }
    }

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            HomeAppBar()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = todayFormatted,
                        style = DateHeader,
                        color = SnapTaskColors.Burgundy,
                    )
                    Text(
                        text = if (totalCount > 0) "$totalCount photos organized." else "A little lighter today.",
                        style = Headline,
                        color = SnapTaskColors.TextPrimary,
                    )
                }

                // ── COMBINED GAME CHALLENGE (Immediately below header and ABOVE categories) ──
                CombinedGameChallengeCard(
                    streakCount = streakCount,
                    onStartGame = onStartGame,
                    onOpenStreak = onOpenStreakCalendar,
                )

                // ── ON-DEVICE AI PHOTO ASSISTANT ──
                AiPhotoAssistantCard(
                    onOpen = onOpenAiAssistant,
                )

                if (screenshots.isEmpty()) {
                    // Empty state: "No screenshots yet" with button "Scan my screenshots"
                    EmptyStateCard(onScan = onStartScan)
                } else {
                    // Search field
                    SnapTaskSearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Search categories or text",
                    )

                    // Top summary, Dismiss & Scan Again row
                    ScanAgainBar(
                        totalCount = totalCount,
                        totalSizeFormatted = formatFileSize(totalBytes),
                        onScanAgain = onStartScan,
                        onDismiss = { showDismissDialog = true },
                    )

                    // Categories section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Categories (${categoryGroups.size})",
                            style = SectionTitle,
                            color = SnapTaskColors.TextPrimary,
                        )
                    }

                    if (categoryGroups.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(SnapTaskColors.Surface)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No matching categories found.",
                                style = RecordTitle,
                                color = SnapTaskColors.TextSecondary,
                            )
                        }
                    } else {
                        categoryGroups.forEach { (categoryName, itemsInCategory) ->
                            val categoryBytes = itemsInCategory.sumOf { it.size }
                            CategoryCard(
                                category = categoryName,
                                count = itemsInCategory.size,
                                sizeFormatted = formatFileSize(categoryBytes),
                                previews = itemsInCategory.take(3),
                                onClick = { onOpenCategory(categoryName) },
                                onDelete = { onDeleteCategory(categoryName) },
                            )
                        }
                    }
                }
            }

            SnapTaskBottomNavigation(
                selectedTab = BottomTab.Home,
                onTabSelected = onTabSelected,
            )
        }
    }

    if (showDismissDialog) {
        AlertDialog(
            onDismissRequest = { showDismissDialog = false },
            containerColor = SnapTaskColors.DarkCard,
            title = {
                Text(
                    text = "Dismiss scanned photos?",
                    style = SectionTitle,
                    color = SnapTaskColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = "This removes all scanned photos from SnapTask folders, categories, and cached copies. Original photos in your phone gallery remain untouched.",
                    style = ActionBody,
                    color = SnapTaskColors.TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDismissDialog = false
                        onDismissAll()
                    },
                ) {
                    Text(
                        text = "Dismiss all",
                        color = SnapTaskColors.Error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDismissDialog = false }) {
                    Text(text = "Cancel", color = SnapTaskColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun HomeAppBar() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_scan_line),
            contentDescription = null,
            colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellow),
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = "SnapTask",
            style = SnapTaskType.AppBarTitle,
            color = SnapTaskColors.GoldenYellow,
        )
        Spacer(Modifier.weight(1f))
        AnimatedPocketDoll(
            drawableRes = R.drawable.img_pocket_doll_mascot_small,
            width = 24.dp,
            height = 29.dp,
            jumpHeightDp = 4.5f,
            wanderWidthDp = 4.5f,
        )
    }
}

@Composable
private fun EmptyStateCard(onScan: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "No photos yet",
            style = ActionTitle,
            color = SnapTaskColors.TextPrimary,
        )
        Text(
            text = "Choose a folder via Android's folder picker to preview images and classify them 100% offline on-device.",
            style = ActionBody,
            color = SnapTaskColors.TextSecondary,
        )
        val btnShape = RoundedCornerShape(18.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(btnShape)
                .background(SnapTaskColors.GoldenGradient)
                .clickable(role = Role.Button, onClick = onScan),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Select Folder",
                style = ActionTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                color = SnapTaskColors.TextDark,
            )
        }
    }
}

@Composable
private fun ScanAgainBar(
    totalCount: Int,
    totalSizeFormatted: String,
    onScanAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "$totalCount photos · $totalSizeFormatted",
                style = RecordTitle,
                color = SnapTaskColors.TextPrimary,
            )
            Text(
                text = "Classified by AI · Gallery untouched",
                style = RecordMeta,
                color = SnapTaskColors.TextSecondary,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SnapTaskColors.DarkCardElevated)
                    .border(1.dp, SnapTaskColors.Error.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button, onClick = onDismiss)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Dismiss",
                    style = inter(12.sp, FontWeight.SemiBold),
                    color = SnapTaskColors.Error,
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(SnapTaskColors.GoldenGradient)
                    .clickable(role = Role.Button, onClick = onScanAgain)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_scan_line),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(SnapTaskColors.TextDark),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Scan again",
                    style = inter(13.sp, FontWeight.Bold),
                    color = SnapTaskColors.TextDark,
                )
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: String,
    count: Int,
    sizeFormatted: String,
    previews: List<LocalScreenshotEntity>,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.WhiteCard)
            .border(1.dp, Color(0xFFE5E7EB), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFFFF3D6)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(getCategoryIcon(category)),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellowDark),
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = category,
                        style = RecordTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                        color = SnapTaskColors.TextDark,
                    )
                    Text(
                        text = "$count photo${if (count > 1) "s" else ""} · $sizeFormatted",
                        style = RecordMeta,
                        color = SnapTaskColors.TextDarkSecondary,
                    )
                }
            }

            // Delete button for this category
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF3F4F6))
                    .clickable(role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_trash),
                    contentDescription = "Delete $category",
                    colorFilter = ColorFilter.tint(Color(0xFF6B7280)),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Thumbnail previews
        if (previews.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                previews.forEach { item ->
                    AsyncImage(
                        model = item.contentUri,
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 58.dp, height = 68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE5E7EB)),
                    )
                }
            }
        }
    }
}

@Composable
private fun CombinedGameChallengeCard(
    streakCount: Int,
    onStartGame: () -> Unit,
    onOpenStreak: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.GoldenCardGradient)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Eyebrow and Streak Pill Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cleanup Challenge",
                style = ActionMeta,
                color = SnapTaskColors.TextDark,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF10131A))
                    .border(1.dp, Color(0xFF262C3A), RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenStreak)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_flame_streak),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (streakCount > 0) "🔥 Current streak: $streakCount days" else "🔥 Start streak",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = SnapTaskColors.GoldenYellowLight,
                )
            }
        }

        // Title
        Text(
            text = "🔥 5 photos. Your decisions.",
            style = ActionTitle.copy(fontSize = 20.sp, lineHeight = 26.sp),
            color = SnapTaskColors.TextDark,
            fontWeight = FontWeight.Bold,
        )

        // Description
        Text(
            text = "Play a fun picture puzzle and then challenge yourself to clean up five photos from your folder.",
            style = ActionBody,
            color = SnapTaskColors.TextDarkSecondary,
        )

        // START GAME Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF101217))
                    .clickable(onClick = onStartGame)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_game_controller),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellow),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "START GAME",
                        style = SnapTaskType.ButtonLabel.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                        color = SnapTaskColors.GoldenYellow,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiPhotoAssistantCard(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.GoldenBorder, shape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SnapTaskColors.GoldenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_sparkles_accent),
                contentDescription = null,
                colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellow),
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = "AI Photo Assistant",
                style = RecordTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                color = SnapTaskColors.GoldenYellowLight,
            )
            Text(
                text = "Find tickets, bills, pets, or group photos using natural language 100% on-device.",
                style = RecordMeta,
                color = SnapTaskColors.TextSecondary,
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(SnapTaskColors.GoldenGradient)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Ask AI",
                style = inter(12.sp, FontWeight.Bold),
                color = SnapTaskColors.TextDark,
            )
        }
    }
}
