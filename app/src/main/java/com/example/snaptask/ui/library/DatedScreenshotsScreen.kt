package com.example.snaptask.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.local.LocalScreenshotEntity
import com.example.snaptask.ui.components.ALL_CATEGORIES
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

private val Heading = inter(28.sp, lineHeight = 34.sp)
private val Subtitle = inter(14.sp, lineHeight = 21.sp)
private val TabLabel = inter(13.sp, FontWeight.SemiBold)
private val CategoryTag = inter(10.sp, FontWeight.SemiBold)
private val RecordTitle = inter(15.sp, FontWeight.SemiBold)
private val RecordMeta = inter(12.sp, lineHeight = 16.5.sp)
private val SectionTitle = inter(16.sp, FontWeight.SemiBold)

@Composable
fun DatedScreenshotsScreen(
    items: List<LocalScreenshotEntity> = emptyList(),
    initialCategory: String = "All",
    onBack: () -> Unit,
    onOpenNonDatedTab: () -> Unit = {},
    onStartScan: () -> Unit = {},
    onSelectRecord: (Long) -> Unit = {},
    onDeleteRecord: (Long) -> Unit = {},
    onDeleteCategory: (String) -> Unit = {},
    onDismissAll: () -> Unit = {},
    onTabSelected: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember(initialCategory) { mutableStateOf(initialCategory) }
    var showDismissDialog by remember { mutableStateOf(false) }

    val filteredItems = remember(items, query, selectedCategoryFilter) {
        var list = if (query.isBlank()) items
        else items.filter {
            it.displayName.contains(query, ignoreCase = true) ||
            it.category.contains(query, ignoreCase = true) ||
            (it.ocrText?.contains(query, ignoreCase = true) == true) ||
            (it.summary?.contains(query, ignoreCase = true) == true) ||
            (it.extractedTitle?.contains(query, ignoreCase = true) == true) ||
            (it.extractedLocation?.contains(query, ignoreCase = true) == true)
        }
        if (selectedCategoryFilter != "All") {
            list = list.filter { it.category.equals(selectedCategoryFilter, ignoreCase = true) }
        }
        list
    }

    val totalSize = remember(filteredItems) {
        formatFileSize(filteredItems.sumOf { it.size })
    }

    val isFolderView = selectedCategoryFilter != "All"

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            HeaderBar(
                title = if (isFolderView) selectedCategoryFilter else "Screenshot Library",
                onBack = {
                    if (isFolderView) {
                        selectedCategoryFilter = "All"
                    } else {
                        onBack()
                    }
                },
                onDelete = if (isFolderView && filteredItems.isNotEmpty()) {
                    { onDeleteCategory(selectedCategoryFilter) }
                } else null
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isFolderView) "CATEGORY FOLDER" else "AI CLASSIFICATION FOLDERS",
                        style = inter(11.sp, FontWeight.SemiBold).copy(letterSpacing = 1.2.sp),
                        color = SnapTaskColors.GoldenYellow,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (isFolderView) selectedCategoryFilter else "Screenshot Library",
                        style = Heading.copy(fontWeight = FontWeight.Bold),
                        color = SnapTaskColors.TextPrimary,
                    )
                    Text(
                        text = if (isFolderView)
                            "${filteredItems.size} screenshots · $totalSize"
                        else
                            "Browse screenshots sorted into the 10 trained SnapTask categories or dismiss copies from SnapTask without affecting original files.",
                        style = Subtitle,
                        color = SnapTaskColors.TextSecondary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 14.dp),
                    )

                    // Playful Pocket Doll + Golden Scan My Screenshots + Dismiss CTA row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AnimatedPocketDoll(
                            drawableRes = R.drawable.img_pocket_doll_mascot,
                            width = 48.dp,
                            height = 58.dp,
                            jumpHeightDp = 6f,
                            wanderWidthDp = 4f,
                        )

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SnapTaskColors.GoldenYellow)
                                .clickable(role = Role.Button, onClick = onStartScan)
                                .padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_scan_line),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(SnapTaskColors.TextDark),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = "Scan My Screenshots",
                                style = TabLabel.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                color = SnapTaskColors.TextDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        if (!isFolderView && items.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SnapTaskColors.DarkCard)
                                    .border(
                                        1.dp,
                                        SnapTaskColors.Error.copy(alpha = 0.45f),
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable(role = Role.Button, onClick = { showDismissDialog = true })
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Dismiss",
                                    style = TabLabel.copy(fontWeight = FontWeight.SemiBold),
                                    color = SnapTaskColors.Error,
                                )
                            }
                        }
                    }

                    // Delete category action button if inside a folder
                    if (isFolderView && filteredItems.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SnapTaskColors.DarkCard)
                                .border(1.dp, SnapTaskColors.GoldenBorder, RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button, onClick = { onDeleteCategory(selectedCategoryFilter) })
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_trash),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Delete all in $selectedCategoryFilter",
                                    style = TabLabel,
                                    color = SnapTaskColors.GoldenYellowLight,
                                )
                            }
                            Text(
                                text = "${filteredItems.size} items",
                                style = RecordMeta,
                                color = SnapTaskColors.GoldenYellowLight,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }

                    if (isFolderView || items.isNotEmpty()) {
                        SnapTaskSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = if (isFolderView) "Search in $selectedCategoryFilter" else "Search screenshots or text",
                        )
                        Spacer(Modifier.height(10.dp))
                    }

                    // Pill tabs only when inspecting a folder or browsing results
                    if (isFolderView || items.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PillTab(
                                label = "All · ${items.size}",
                                selected = selectedCategoryFilter == "All",
                                onClick = { selectedCategoryFilter = "All" },
                            )
                            ALL_CATEGORIES.forEach { cat ->
                                val catCount = items.count { it.category.equals(cat, ignoreCase = true) }
                                PillTab(
                                    label = "$cat · $catCount",
                                    selected = selectedCategoryFilter.equals(cat, ignoreCase = true),
                                    onClick = { selectedCategoryFilter = cat },
                                )
                            }
                        }
                    }
                }

                if (isFolderView) {
                    // We are inside a specific category folder
                    if (filteredItems.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(SnapTaskColors.DarkCard)
                                    .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(18.dp))
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(SnapTaskColors.GoldenSoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Image(
                                            painter = painterResource(getCategoryIcon(selectedCategoryFilter)),
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                    Text(
                                        text = "Empty folder",
                                        style = RecordTitle,
                                        color = SnapTaskColors.TextPrimary,
                                    )
                                    Text(
                                        text = "No screenshots categorized as $selectedCategoryFilter yet.",
                                        style = RecordMeta,
                                        color = SnapTaskColors.TextSecondary,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredItems, key = { it.id }) { item ->
                            val confPct = (item.confidence * 100).toInt()
                            val sensText = if (item.isSensitive) " · ⚠ Sensitive" else ""
                            LibraryRecordRow(
                                category = item.category,
                                title = item.extractedTitle ?: item.displayName,
                                meta = "${formatFileSize(item.size)} · $confPct% confidence$sensText",
                                contentUri = item.contentUri,
                                onClick = { onSelectRecord(item.id) },
                                onDelete = { onDeleteRecord(item.id) },
                            )
                        }
                    }
                } else {
                    // Clean 2-column 10-folder grid matching Web mobile Library UI
                    val folderPairs = ALL_CATEGORIES.chunked(2)
                    items(folderPairs) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            pair.forEach { categoryName ->
                                val catItems = items.filter { it.category.equals(categoryName, ignoreCase = true) }
                                val totalMb = catItems.sumOf { it.size } / 1024.0 / 1024.0
                                CategoryFolderGridCard(
                                    category = categoryName,
                                    count = catItems.size,
                                    sizeMbFormatted = String.format(Locale.US, "%.2f MB", totalMb),
                                    onClick = { selectedCategoryFilter = categoryName },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    if (query.isNotBlank() && filteredItems.isNotEmpty()) {
                        item {
                            Text(
                                text = "Matching Screenshots (${filteredItems.size})",
                                style = SectionTitle,
                                color = SnapTaskColors.TextPrimary,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                        items(filteredItems, key = { it.id }) { item ->
                            val confPct = (item.confidence * 100).toInt()
                            LibraryRecordRow(
                                category = item.category,
                                title = item.extractedTitle ?: item.displayName,
                                meta = "${formatFileSize(item.size)} · $confPct% confidence",
                                contentUri = item.contentUri,
                                onClick = { onSelectRecord(item.id) },
                                onDelete = { onDeleteRecord(item.id) },
                            )
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(16.dp))
                }
            }

            SnapTaskBottomNavigation(
                selectedTab = BottomTab.Library,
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
                    text = "Dismiss scanned screenshots?",
                    style = SectionTitle,
                    color = SnapTaskColors.TextPrimary,
                )
            },
            text = {
                Text(
                    text = "This removes all scanned screenshots from SnapTask folders, categories, and cached copies so every folder becomes empty. Original photos in your phone gallery remain untouched.",
                    style = Subtitle,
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
private fun HeaderBar(title: String, onBack: () -> Unit, onDelete: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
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
            Text(text = title, style = SnapTaskType.AppBarTitle, color = SnapTaskColors.Burgundy)
        }

        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_trash),
                    contentDescription = "Delete category",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun PillTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) SnapTaskColors.GoldenYellow else SnapTaskColors.DarkCard
    val textColor = if (selected) SnapTaskColors.TextDark else SnapTaskColors.TextSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, if (selected) SnapTaskColors.GoldenYellowDark else SnapTaskColors.DarkCardBorder, RoundedCornerShape(999.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TabLabel.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
            color = textColor,
        )
    }
}

@Composable
private fun CategoryFolderGridCard(
    category: String,
    count: Int,
    sizeMbFormatted: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (count > 0) SnapTaskColors.GoldenBorder else SnapTaskColors.DarkCardBorder
    val badgeBg = if (count > 0) SnapTaskColors.GoldenSoft else SnapTaskColors.DarkCardElevated
    val badgeTextColor = if (count > 0) SnapTaskColors.GoldenYellow else SnapTaskColors.TextSecondary

    Column(
        modifier = modifier
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(getCategoryIcon(category)),
                contentDescription = null,
                colorFilter = ColorFilter.tint(
                    if (count > 0) SnapTaskColors.GoldenYellow else SnapTaskColors.TextMuted,
                ),
                modifier = Modifier.size(20.dp),
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(badgeBg)
                    .border(
                        1.dp,
                        if (count > 0) SnapTaskColors.GoldenBorder else SnapTaskColors.DarkCardBorder,
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$count",
                    style = RecordMeta.copy(fontWeight = FontWeight.SemiBold),
                    color = badgeTextColor,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = category,
                style = RecordTitle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = SnapTaskColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = sizeMbFormatted,
                style = RecordMeta.copy(fontSize = 11.sp),
                color = SnapTaskColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun LibraryRecordRow(
    category: String,
    title: String,
    meta: String,
    contentUri: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = contentUri,
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 44.dp, height = 54.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SnapTaskColors.DarkCardElevated),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = category, style = CategoryTag, color = SnapTaskColors.GoldenYellowLight)
            Text(text = title, style = RecordTitle, color = SnapTaskColors.TextPrimary)
            Text(text = meta, style = RecordMeta, color = SnapTaskColors.TextSecondary)
        }
        Image(
            painter = painterResource(R.drawable.ic_trash),
            contentDescription = "Delete screenshot",
            modifier = Modifier
                .size(20.dp)
                .clickable(role = Role.Button, onClick = onDelete),
        )
    }
}
