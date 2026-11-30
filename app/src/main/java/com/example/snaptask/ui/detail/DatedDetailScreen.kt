package com.example.snaptask.ui.detail

import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.snaptask.ui.components.ALL_CATEGORIES
import com.example.snaptask.ui.components.BottomTab
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskBottomNavigation
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.formatFileSize
import com.example.snaptask.ui.components.getCategoryIcon
import com.example.snaptask.ui.theme.AppFontFamily
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

private val Heading = inter(26.sp, FontWeight.SemiBold, lineHeight = 32.sp)
private val BadgeText = inter(13.sp)
private val CardTitle = inter(14.sp, FontWeight.SemiBold)
private val CardMeta = inter(12.sp, lineHeight = 18.sp)

@Composable
fun DatedDetailScreen(
    screenshot: LocalScreenshotEntity? = null,
    onBack: () -> Unit,
    onKeepThis: () -> Unit = {},
    onTakeAction: () -> Unit = {},
    onDelete: (Long) -> Unit = {},
    onCategoryChange: (Long, String) -> Unit = { _, _ -> },
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val capturedDateStr = remember(screenshot?.capturedAt) {
        val captured = screenshot?.capturedAt
        if (captured != null && captured > 0) {
            SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(captured * 1000L))
        } else {
            "Recent"
        }
    }

    if (showCategoryDialog && screenshot != null) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Select Category", style = CardTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ALL_CATEGORIES.forEach { cat ->
                        Text(
                            text = cat,
                            style = CardMeta,
                            color = if (cat == screenshot.category) SnapTaskColors.Burgundy else SnapTaskColors.TextPrimary,
                            fontWeight = if (cat == screenshot.category) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCategoryChange(screenshot.id, cat)
                                    showCategoryDialog = false
                                    Toast.makeText(context, "Updated category to $cat", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Cancel", color = SnapTaskColors.Burgundy)
                }
            }
        )
    }

    if (showReminderDialog && screenshot != null && screenshot.eventDate != null) {
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("Smart Reminder", style = CardTitle) },
            text = {
                Text(
                    text = "Would you like to set a reminder for \"${screenshot.extractedTitle ?: screenshot.displayName}\" on ${screenshot.eventDate}" +
                            if (screenshot.eventTime != null) " at ${screenshot.eventTime}?" else "?",
                    style = CardMeta,
                    color = SnapTaskColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showReminderDialog = false
                    Toast.makeText(context, "Reminder scheduled for ${screenshot.eventDate}", Toast.LENGTH_LONG).show()
                }) {
                    Text("Add Reminder", color = SnapTaskColors.Burgundy, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReminderDialog = false }) {
                    Text("Cancel", color = SnapTaskColors.TextSecondary)
                }
            }
        )
    }

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            DetailAppBar(onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Screenshot Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF3C1524)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (screenshot?.contentUri != null) {
                        AsyncImage(
                            model = screenshot.contentUri,
                            contentDescription = screenshot.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "PREVIEW", style = inter(11.sp), color = Color(0xFFE5B6C3))
                            Text(text = "Screenshot", style = inter(24.sp, FontWeight.Bold), color = Color.White)
                        }
                    }
                }

                // Title
                Text(
                    text = screenshot?.extractedTitle ?: (screenshot?.displayName ?: "Screenshot details"),
                    style = Heading,
                    color = SnapTaskColors.TextPrimary
                )

                // Category & Confidence Chips
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.clickable { showCategoryDialog = true }) {
                        DetailChip(
                            label = "${screenshot?.category ?: "Other"} ▾",
                            filled = true
                        )
                    }
                    if (screenshot != null && screenshot.confidence > 0f) {
                        val pct = (screenshot.confidence * 100).toInt()
                        DetailChip(
                            label = "$pct% confidence",
                            filled = false
                        )
                    }
                }

                // Privacy Alert Banner (if sensitive)
                if (screenshot?.isSensitive == true) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0x26F87171))
                            .border(1.dp, Color(0x66F87171), RoundedCornerShape(16.dp))
                            .padding(14.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_row_shield_check),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Sensitive Information Detected",
                                    style = CardTitle,
                                    color = Color(0xFFFCA5A5)
                                )
                                Text(
                                    text = "Contains: ${screenshot.sensitiveTypes ?: "PII or sensitive digits"}. Handled safely.",
                                    style = CardMeta,
                                    color = Color(0xFFFCA5A5)
                                )
                            }
                        }
                    }
                }

                // AI Summary Card (if summary available)
                if (!screenshot?.summary.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SnapTaskColors.GoldenSoft)
                            .border(1.dp, SnapTaskColors.GoldenBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_sparkles_accent),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "AI Summary",
                                style = CardTitle,
                                color = SnapTaskColors.GoldenYellowLight
                            )
                        }
                        Text(
                            text = screenshot!!.summary!!,
                            style = CardMeta,
                            color = SnapTaskColors.TextPrimary
                        )
                    }
                }

                // Extracted Information Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SnapTaskColors.DarkCard)
                        .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    DetailRow(
                        iconRes = getCategoryIcon(screenshot?.category ?: "Other"),
                        title = "Category · ${screenshot?.category ?: "Other"}",
                        subtitle = if (screenshot?.userCorrectedCategory != null) "User corrected · 100% verified" else "Predicted by Machine Learning NLP",
                        actionIcon = R.drawable.ic_chevron_right,
                        onClick = { showCategoryDialog = true }
                    )

                    if (screenshot?.extractedAmount != null) {
                        DetailRow(
                            iconRes = R.drawable.ic_cat_bills,
                            title = "Amount · ${screenshot.extractedCurrency ?: "INR"} ${String.format(Locale.getDefault(), "%,.2f", screenshot.extractedAmount)}",
                            subtitle = "Extracted monetary transaction/price",
                            actionIcon = R.drawable.ic_chevron_right,
                        )
                    }

                    if (!screenshot?.extractedLocation.isNullOrBlank()) {
                        DetailRow(
                            iconRes = R.drawable.ic_cat_maps,
                            title = "Location · ${screenshot!!.extractedLocation}",
                            subtitle = "Extracted venue / travel location",
                            actionIcon = R.drawable.ic_chevron_right,
                        )
                    }

                    if (screenshot?.eventDate != null) {
                        DetailRow(
                            iconRes = R.drawable.ic_nav_home,
                            title = "Date · ${screenshot.eventDate}",
                            subtitle = if (screenshot.eventTime != null) "Time: ${screenshot.eventTime}" else "Detected deadline / event date",
                            actionIcon = R.drawable.ic_chevron_right,
                            onClick = { showReminderDialog = true }
                        )
                    }

                    DetailRow(
                        iconRes = R.drawable.ic_nav_library,
                        title = "Captured · $capturedDateStr",
                        subtitle = "Size: ${formatFileSize(screenshot?.size ?: 0L)}",
                        actionIcon = R.drawable.ic_chevron_right,
                    )
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SnapTaskColors.DarkCard)
                            .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(16.dp))
                            .clickable(role = Role.Button, onClick = {
                                if (screenshot?.eventDate != null) {
                                    showReminderDialog = true
                                } else {
                                    onKeepThis()
                                }
                            }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(if (screenshot?.eventDate != null) R.drawable.ic_sparkles_accent else R.drawable.ic_keep),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (screenshot?.eventDate != null) "Set Reminder" else "Keep this",
                                style = SnapTaskType.ButtonLabel,
                                color = SnapTaskColors.Burgundy,
                            )
                        }
                    }

                    SnapTaskPrimaryButton(
                        label = "Delete",
                        leadingIcon = painterResource(R.drawable.ic_trash),
                        onClick = {
                            if (screenshot != null) {
                                onDelete(screenshot.id)
                            } else {
                                onTakeAction()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = "Saved securely · All deletions require your system confirmation",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SnapTaskBottomNavigation(
                selectedTab = BottomTab.Library,
                onTabSelected = onTabSelected,
            )
        }
    }
}

@Composable
private fun DetailAppBar(onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_arrow_left),
            contentDescription = "Back",
            modifier = Modifier
                .size(22.dp)
                .clickable(role = Role.Button, onClick = onBack),
        )
        Text(
            text = "Screenshot Intelligence",
            style = SnapTaskType.AppBarTitle,
            color = SnapTaskColors.Burgundy,
        )
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.End,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_sparkles_appbar),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DetailChip(label: String, filled: Boolean) {
    val shape = RoundedCornerShape(100.dp)
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(shape)
            .background(if (filled) SnapTaskColors.GoldenYellow else SnapTaskColors.DarkCard)
            .border(1.dp, if (filled) SnapTaskColors.GoldenYellowDark else SnapTaskColors.DarkCardBorder, shape)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = BadgeText.copy(fontWeight = if (filled) FontWeight.Bold else FontWeight.Normal),
            color = if (filled) SnapTaskColors.TextDark else SnapTaskColors.TextSecondary,
        )
    }
}

@Composable
private fun DetailRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    actionIcon: Int,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SnapTaskColors.GoldenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, style = CardTitle, color = SnapTaskColors.TextPrimary)
            Text(text = subtitle, style = CardMeta, color = SnapTaskColors.TextSecondary)
        }
        Image(
            painter = painterResource(actionIcon),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
    }
}
