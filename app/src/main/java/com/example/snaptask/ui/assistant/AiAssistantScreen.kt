package com.example.snaptask.ui.assistant

import kotlin.math.roundToInt
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.ai.assistant.ModelDownloadManager
import com.example.snaptask.data.ai.assistant.ModelDownloadState
import com.example.snaptask.data.ai.assistant.RetrievalMatchResult
import com.example.snaptask.data.local.ai.IndexedPhotoEntity
import com.example.snaptask.ui.components.AnimatedPocketDoll
import com.example.snaptask.ui.components.BottomTab
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskBottomNavigation
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSearchField
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.components.formatFileSize
import com.example.snaptask.ui.components.getCategoryIcon
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import com.example.snaptask.viewmodel.AiAssistantUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_PROMPTS = listOf(
    "Find my train ticket to Bangalore",
    "Pick my electricity bill",
    "Show my college timetable",
    "Find the picture of my dog",
    "Find my photo with two of my friends",
    "Show my birthday photos",
)

@Composable
fun AiAssistantScreen(
    state: AiAssistantUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onClearSearch: () -> Unit,
    onDownloadModel: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteModel: () -> Unit,
    onSelectFolder: () -> Unit,
    onStartIndexing: () -> Unit,
    onCancelIndexing: () -> Unit,
    onOpenInAppDetail: (IndexedPhotoEntity) -> Unit,
    onTabSelected: (BottomTab) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showLicensesDialog by remember { mutableStateOf(false) }

    fun openOriginalPhoto(entity: IndexedPhotoEntity) {
        val opened = runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(entity.contentUri), entity.mimeType.ifBlank { "image/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)

        if (!opened) {
            Toast.makeText(
                context,
                "Opening preview inside SnapTask (${entity.displayName}).",
                Toast.LENGTH_SHORT,
            ).show()
            onOpenInAppDetail(entity)
        }
    }

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // ── Top Bar ──────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SnapTaskColors.DarkCard)
                        .border(1.dp, SnapTaskColors.DarkCardBorder, CircleShape)
                        .clickable(role = Role.Button, onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_arrow_left),
                        contentDescription = "Back",
                        colorFilter = ColorFilter.tint(SnapTaskColors.TextPrimary),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Search",
                        style = SnapTaskType.AppBarTitle,
                        color = SnapTaskColors.GoldenYellow,
                    )
                    Text(
                        text = "100% On-Device · No Upload · No API Keys",
                        style = SnapTaskType.Caption.copy(fontSize = 11.sp),
                        color = SnapTaskColors.TextSecondary,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SnapTaskColors.GoldenSoft)
                        .border(1.dp, SnapTaskColors.GoldenBorder, RoundedCornerShape(12.dp))
                        .clickable { showLicensesDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "Apache 2.0",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SnapTaskColors.GoldenYellowLight,
                    )
                }

                AnimatedPocketDoll(
                    drawableRes = R.drawable.img_pocket_doll_mascot_small,
                    width = 26.dp,
                    height = 30.dp,
                    jumpHeightDp = 4f,
                    wanderWidthDp = 4f,
                )
            }

            // ── Scrollable Content ───────────────────────────────────────────
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Natural-Language AI Search Input & Quick Chips (always top of AI Search tab)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SnapTaskColors.DarkCard)
                        .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Search your photos on-device",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = SnapTaskColors.TextPrimary,
                    )

                    SnapTaskSearchField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        placeholder = "e.g., Find my train ticket to Bangalore",
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QUICK_PROMPTS.forEach { prompt ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SnapTaskColors.DarkCardElevated)
                                    .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(14.dp))
                                    .clickable { onQuickPrompt(prompt) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = prompt,
                                    fontSize = 12.sp,
                                    color = SnapTaskColors.TextSecondary,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SnapTaskPrimaryButton(
                            label = if (state.isSearching) "SEARCHING..." else "SEARCH PHOTOS",
                            onClick = { if (!state.isSearching) onSearch() },
                            modifier = Modifier.weight(1f),
                        )
                        if (state.hasSearched || state.query.isNotBlank()) {
                            SnapTaskSecondaryButton(
                                label = "Clear",
                                onClick = onClearSearch,
                                modifier = Modifier.width(96.dp),
                            )
                        }
                    }
                }

                // 2. Error Banner
                if (!state.errorMessage.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SnapTaskColors.ErrorSoft)
                            .border(1.dp, SnapTaskColors.Error.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.errorMessage,
                            style = SnapTaskType.Body.copy(fontSize = 13.sp),
                            color = SnapTaskColors.Error,
                        )
                        if (!state.hasFolderPermission) {
                            SnapTaskSecondaryButton(
                                label = "Select Folder",
                                onClick = onSelectFolder,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // 3. Loading Spinner
                if (state.isSearching) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SnapTaskColors.DarkCard)
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            color = SnapTaskColors.GoldenYellow,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Searching on-device OCR & multimodal vectors...",
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }
                }

                // 6. Search Results
                val resp = state.retrievalResponse
                if (resp != null && !state.isSearching) {
                    // Interpreted Intent Summary Pill
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SnapTaskColors.DarkCardElevated)
                            .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${resp.results.size} match${if (resp.results.size == 1) "" else "es"} · ${resp.searchLatencyMs} ms · ${if (resp.modelUsed) "EmbeddingGemma 2 + OCR" else "OCR + Category Index"}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = SnapTaskColors.GoldenYellowLight,
                        )
                        Text(
                            text = resp.parsedQuery.interpretedSummary,
                            style = SnapTaskType.Caption,
                            color = SnapTaskColors.TextSecondary,
                        )
                    }

                    // Honest visual counting limitation notice when applicable
                    if (!resp.peopleCountLimitationNote.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SnapTaskColors.GoldenSoft)
                                .border(1.dp, SnapTaskColors.GoldenBorder, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = resp.peopleCountLimitationNote,
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.GoldenYellowLight,
                            )
                        }
                    }

                    if (!resp.clarificationPrompt.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(SnapTaskColors.DarkCard)
                                .border(1.dp, SnapTaskColors.AmberOrange.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                .padding(12.dp),
                        ) {
                            Text(
                                text = resp.clarificationPrompt,
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextPrimary,
                            )
                        }
                    }

                    if (resp.results.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(SnapTaskColors.DarkCard)
                                .border(1.dp, SnapTaskColors.DarkCardBorder, RoundedCornerShape(18.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "No relevant photos found",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = SnapTaskColors.TextPrimary,
                            )
                            Text(
                                text = resp.emptyStateMessage ?: "No relevant photos found. Try different keywords.",
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextSecondary,
                            )
                            SnapTaskSecondaryButton(
                                label = "Search Again",
                                onClick = onClearSearch,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        resp.results.forEach { match ->
                            MatchingPhotoCard(
                                match = match,
                                onOpenOriginal = { openOriginalPhoto(match.entity) },
                                onOpenInApp = { onOpenInAppDetail(match.entity) },
                            )
                        }
                    }
                }

                // 5. Folder Index & EmbeddingGemma 2 Runtime Controls
                FolderIndexStatusCard(
                    state = state,
                    onSelectFolder = onSelectFolder,
                    onStartIndexing = onStartIndexing,
                    onCancelIndexing = onCancelIndexing,
                )

                ModelStatusCard(
                    modelState = state.modelState,
                    metrics = state.performanceMetrics,
                    onDownload = onDownloadModel,
                    onCancel = onCancelDownload,
                    onDeleteModel = onDeleteModel,
                    onOpenLicenses = { showLicensesDialog = true },
                )
            }

            SnapTaskBottomNavigation(
                selectedTab = BottomTab.AiSearch,
                onTabSelected = onTabSelected,
            )
        }
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = SnapTaskColors.DarkCard,
            title = {
                Text(
                    text = "AI Model & SDK Licences",
                    fontWeight = FontWeight.Bold,
                    color = SnapTaskColors.GoldenYellow,
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = state.licenseNotices,
                        style = SnapTaskType.Caption,
                        color = SnapTaskColors.TextSecondary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Close", color = SnapTaskColors.GoldenYellow, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun ModelStatusCard(
    modelState: ModelDownloadState,
    metrics: com.example.snaptask.data.ai.assistant.EmbedderPerformanceMetrics,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDeleteModel: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = ModelDownloadManager.MODEL_DISPLAY_NAME,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = SnapTaskColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Licences",
                fontSize = 12.sp,
                color = SnapTaskColors.GoldenYellow,
                modifier = Modifier.clickable(onClick = onOpenLicenses),
            )
        }

        when (modelState) {
            is ModelDownloadState.NotInstalled -> {
                Text(
                    text = "AI visual model is not yet installed (387.7 MB, Apache 2.0). Without it, search uses offline OCR & categories only; download once on Wi-Fi to search pets, friends, scenes, and visual photos.",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.TextSecondary,
                )
                SnapTaskPrimaryButton(
                    label = "DOWNLOAD AI MODEL (388 MB)",
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is ModelDownloadState.Checking -> {
                Text(
                    text = "Checking installed AI model...",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.TextSecondary,
                )
            }
            is ModelDownloadState.Downloading -> {
                Text(
                    text = "Downloading weights: ${ModelDownloadManager.formatMb(modelState.bytesDownloaded)} / ${ModelDownloadManager.formatMb(modelState.totalBytes)} (${(modelState.progress * 100).toInt()}%)",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.GoldenYellowLight,
                )
                LinearProgressIndicator(
                    progress = { modelState.progress },
                    color = SnapTaskColors.GoldenYellow,
                    trackColor = SnapTaskColors.DarkCardElevated,
                    modifier = Modifier.fillMaxWidth(),
                )
                SnapTaskSecondaryButton(
                    label = "Pause / Cancel Download",
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is ModelDownloadState.Verifying -> {
                Text(
                    text = "Verifying LITERTLM header & SHA-256 checksum...",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.GoldenYellowLight,
                )
                LinearProgressIndicator(
                    color = SnapTaskColors.GoldenYellow,
                    trackColor = SnapTaskColors.DarkCardElevated,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is ModelDownloadState.Ready -> {
                Text(
                    text = "Installed on-device (${ModelDownloadManager.formatMb(modelState.sizeBytes)}) · LiteRT-LM Ready" +
                        if (metrics.isInitialized) " · Load ${metrics.modelLoadMs} ms · Native ${"%.0f".format(metrics.nativeHeapMb)} MB" else "",
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.Success,
                )
                TextButton(
                    onClick = onDeleteModel,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Remove Downloaded Model", fontSize = 11.sp, color = SnapTaskColors.TextMuted)
                }
            }
            is ModelDownloadState.Error -> {
                Text(
                    text = modelState.message,
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.Error,
                )
                SnapTaskPrimaryButton(
                    label = if (modelState.canResume) "RESUME DOWNLOAD" else "RETRY DOWNLOAD",
                    onClick = onDownload,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun FolderIndexStatusCard(
    state: AiAssistantUiState,
    onSelectFolder: () -> Unit,
    onStartIndexing: () -> Unit,
    onCancelIndexing: () -> Unit,
) {
    val idx = state.indexingProgress
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = if (state.hasFolderPermission) {
                "Folder: ${state.selectedFolderName ?: "Selected Folder"}"
            } else {
                "No Folder Connected"
            },
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = SnapTaskColors.TextPrimary,
        )

        Text(
            text = if (idx.isIndexing) {
                idx.statusMessage
            } else {
                "${state.indexedCount} indexed · ${state.vectorIndexedCount} visual vectors · ${idx.failedCount} failed · ${idx.accessLostCount} access lost"
            },
            style = SnapTaskType.Caption,
            color = SnapTaskColors.TextSecondary,
        )

        if (idx.isIndexing) {
            LinearProgressIndicator(
                progress = { idx.progressFraction },
                color = SnapTaskColors.GoldenYellow,
                trackColor = SnapTaskColors.DarkCardElevated,
                modifier = Modifier.fillMaxWidth(),
            )
            SnapTaskSecondaryButton(
                label = "Cancel Indexing",
                onClick = onCancelIndexing,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SnapTaskSecondaryButton(
                    label = if (state.hasFolderPermission) "Change Folder" else "Select Folder",
                    onClick = onSelectFolder,
                    modifier = Modifier.weight(1f),
                )
                if (state.hasFolderPermission) {
                    SnapTaskPrimaryButton(
                        label = if (state.indexedCount > 0) "RE-INDEX" else "INDEX FOLDER",
                        onClick = onStartIndexing,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchingPhotoCard(
    match: RetrievalMatchResult,
    onOpenOriginal: () -> Unit,
    onOpenInApp: () -> Unit,
) {
    val item = match.entity
    val dateLabel = remember(item.extractedDate, item.capturedAtMs) {
        item.extractedDate ?: SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(item.capturedAtMs))
    }

    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.WhiteCard)
            .border(1.dp, SnapTaskColors.WhiteCardBorder, shape)
            .clickable(onClick = onOpenOriginal)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            AsyncImage(
                model = item.contentUri,
                contentDescription = item.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 86.dp, height = 104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE5E7EB)),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFF3D6))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Image(
                                painter = painterResource(getCategoryIcon(item.predictedCategory)),
                                contentDescription = null,
                                colorFilter = ColorFilter.tint(SnapTaskColors.GoldenYellowDark),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = item.predictedCategory,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SnapTaskColors.TextDark,
                            )
                        }
                    }

                    val finalRelevancePercent = (match.finalScore * 100f).roundToInt()
                    Text(
                        text = "${match.confidenceLabel} · $finalRelevancePercent%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SnapTaskColors.GoldenYellowDark,
                    )
                }

                Text(
                    text = item.extractedTitle ?: item.displayName,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = SnapTaskColors.TextDark,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = buildString {
                        append(dateLabel)
                        if (item.width > 0 && item.height > 0) append(" · ${item.width}x${item.height}")
                        append(" · ${formatFileSize(item.sizeBytes)}")
                        item.extractedAmount?.let { append(" · ₹${it.toInt()}") }
                    },
                    fontSize = 11.sp,
                    color = SnapTaskColors.TextDarkSecondary,
                )

                Text(
                    text = match.matchReasons.joinToString(" • "),
                    fontSize = 11.sp,
                    color = SnapTaskColors.TextDarkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SnapTaskColors.GoldenYellow)
                    .clickable(onClick = onOpenOriginal)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Open Original Photo",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SnapTaskColors.TextDark,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFF3F4F6))
                    .clickable(onClick = onOpenInApp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Details",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = SnapTaskColors.TextDark,
                )
            }
        }
    }
}
