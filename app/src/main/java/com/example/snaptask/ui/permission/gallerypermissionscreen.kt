package com.example.snaptask.ui.permission

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.local.SafFolderPreview
import com.example.snaptask.data.local.SafImageItem
import com.example.snaptask.ui.components.AnimatedPocketDoll
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskInfoNote
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.components.SnapTaskSecondaryButton
import com.example.snaptask.ui.components.formatFileSize
import com.example.snaptask.ui.theme.InterFamily
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import com.example.snaptask.viewmodel.SafPreviewUiState

private object PermissionColors {
    val EmblemDisc = Color(0x33FAB818)
    val IconTile = Color(0x26FAB818)
    val ErrorBg = Color(0x26EF4444)
    val ErrorBorder = Color(0x66EF4444)
}

private fun inter(
    size: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    lineHeight: TextUnit = TextUnit.Unspecified,
) = TextStyle(
    fontFamily = InterFamily,
    fontWeight = weight,
    fontSize = size,
    lineHeight = lineHeight,
    letterSpacing = 0.sp,
)

private val Heading = inter(28.sp, lineHeight = 33.04.sp)
private val Supporting14 = inter(14.sp, lineHeight = 21.sp)
private val RowTitle = inter(14.sp, FontWeight.SemiBold, 20.sp)
private val RowSubtitle = inter(12.sp, lineHeight = 18.sp)

/**
 * Storage Access Framework (SAF) Folder Selection & Pre-Scan Review Screen.
 * Replaces broad READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE gallery permissions.
 */
@Composable
fun GalleryPermissionScreen(
    onBack: () -> Unit,
    previewState: SafPreviewUiState = SafPreviewUiState(),
    selectedFolderName: String? = null,
    selectedFolderUri: String? = null,
    onFolderPicked: (Uri?) -> Unit = {},
    onStartClassification: () -> Unit = {},
    onDisconnectFolder: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val initialUri = selectedFolderUri?.let { runCatching { Uri.parse(it) }.getOrNull() }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { pickedUri ->
        onFolderPicked(pickedUri)
    }

    val preview: SafFolderPreview? = previewState.preview
    val hasImagesToScan = preview != null && preview.images.isNotEmpty() && preview.permissionError == null

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            PermissionAppBar(onBack)

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Spacer(Modifier.height(4.dp))
                        FeatureEmblem()
                        Text(
                            text = "Select Photo Folder",
                            style = Heading,
                            color = SnapTaskColors.TextPrimary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = "Choose the specific folder SnapTask may read. No other device folders are accessed, and all OCR & AI classification runs 100% offline on this device.",
                            style = Supporting14,
                            color = SnapTaskColors.TextSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                item {
                    SafPrivacyCard()
                }

                // Folder Picker / Status Card
                item {
                    SelectedFolderSummaryCard(
                        folderName = preview?.folderName ?: selectedFolderName,
                        preview = preview,
                        isLoading = previewState.isLoading,
                    )
                }

                if (previewState.errorMessage != null) {
                    item {
                        StatusBanner(
                            text = previewState.errorMessage,
                            isError = true,
                        )
                    }
                } else if (previewState.statusMessage != null) {
                    item {
                        StatusBanner(
                            text = previewState.statusMessage,
                            isError = false,
                        )
                    }
                }

                // Review images BEFORE running OCR/classification
                if (preview != null && preview.images.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Preview found images (${preview.images.size})",
                                style = RowTitle,
                                color = SnapTaskColors.Burgundy,
                            )
                            Text(
                                text = "Review the files inside \"${preview.folderName}\" before starting on-device classification.",
                                style = RowSubtitle,
                                color = SnapTaskColors.TextSecondary,
                            )
                        }
                    }

                    items(
                        items = preview.images.take(50),
                        key = { it.id },
                    ) { img ->
                        SafImagePreviewRow(image = img)
                    }

                    if (preview.images.size > 50) {
                        item {
                            Text(
                                text = "+ ${preview.images.size - 50} more images in \"${preview.folderName}\" will also be included.",
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }

                item {
                    SnapTaskInfoNote(
                        text = "Original images, URIs, and OCR text never leave your device and are never uploaded to any server."
                    )
                    Spacer(Modifier.height(8.dp))
                }
            }

            // Bottom Action Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (hasImagesToScan) {
                    SnapTaskPrimaryButton(
                        label = "Classify ${preview?.images?.size ?: 0} Images On-Device",
                        onClick = onStartClassification,
                    )
                    SnapTaskSecondaryButton(
                        label = "Choose Another Folder",
                        onClick = { folderPickerLauncher.launch(initialUri) },
                    )
                } else {
                    SnapTaskPrimaryButton(
                        label = if (selectedFolderUri == null) "Select Photo Folder" else "Choose Folder to Scan",
                        onClick = { folderPickerLauncher.launch(initialUri) },
                    )
                }

                if (selectedFolderUri != null) {
                    SnapTaskSecondaryButton(
                        label = "Disconnect Folder",
                        onClick = onDisconnectFolder,
                    )
                }
            }

            MascotNook()
        }
    }
}

@Composable
private fun PermissionAppBar(onBack: () -> Unit) {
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
            text = "Folder access (SAF)",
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
private fun FeatureEmblem() {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(PermissionColors.EmblemDisc),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_nav_library),
            contentDescription = null,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun SafPrivacyCard() {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PrivacyBulletRow(
            icon = R.drawable.ic_choose_screenshots,
            title = "Single folder scope",
            subtitle = "Only the folder you choose (and its subfolders) is readable.",
        )
        PrivacyBulletRow(
            icon = R.drawable.ic_sparkles_accent,
            title = "Offline on-device AI",
            subtitle = "ML Kit OCR + trained SnapTask classifier run locally in airplane mode.",
        )
        PrivacyBulletRow(
            icon = R.drawable.ic_trash,
            title = "Revoke anytime",
            subtitle = "Disconnect your folder in one tap to release access immediately.",
        )
    }
}

@Composable
private fun PrivacyBulletRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(PermissionColors.IconTile),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = RowTitle, color = SnapTaskColors.TextPrimary)
            Text(text = subtitle, style = RowSubtitle, color = SnapTaskColors.TextSecondary)
        }
    }
}

@Composable
private fun SelectedFolderSummaryCard(
    folderName: String?,
    preview: SafFolderPreview?,
    isLoading: Boolean,
) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = SnapTaskColors.GoldenYellow,
                strokeWidth = 2.5.dp,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PermissionColors.IconTile),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (folderName != null) "Selected folder: $folderName" else "No folder connected",
                style = RowTitle,
                color = SnapTaskColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = when {
                isLoading -> "Inspecting selected folder contents..."
                preview != null && preview.permissionError == null -> {
                    val skippedNote = if (preview.skippedUnsupportedCount > 0) {
                        " · ${preview.skippedUnsupportedCount} non-image skipped"
                    } else ""
                    "${preview.images.size} valid images · ${preview.subfoldersScanned} subfolders$skippedNote"
                }
                else -> "Tap \"Select Photo Folder\" below to pick a folder."
            }
            Text(
                text = detail,
                style = RowSubtitle,
                color = SnapTaskColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun StatusBanner(
    text: String,
    isError: Boolean,
) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isError) PermissionColors.ErrorBg else SnapTaskColors.DarkCard)
            .border(1.dp, if (isError) PermissionColors.ErrorBorder else SnapTaskColors.DarkCardBorder, shape)
            .padding(14.dp),
    ) {
        Text(
            text = text,
            style = RowSubtitle,
            color = if (isError) Color(0xFFFCA5A5) else SnapTaskColors.TextSecondary,
        )
    }
}

@Composable
private fun SafImagePreviewRow(image: SafImageItem) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = image.contentUri,
            contentDescription = image.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF1E2433)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = image.displayName,
                style = RowTitle,
                color = SnapTaskColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${formatFileSize(image.sizeBytes)} · ${image.relativeFolder}",
                style = RowSubtitle,
                color = SnapTaskColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MascotNook() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp),
    ) {
        AnimatedPocketDoll(
            drawableRes = R.drawable.img_pocket_doll_mascot_small,
            width = 18.dp,
            height = 22.5.dp,
            modifier = Modifier.offset(x = 259.dp, y = 2.dp),
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun GalleryPermissionScreenPreview() {
    GalleryPermissionScreen(onBack = {})
}
