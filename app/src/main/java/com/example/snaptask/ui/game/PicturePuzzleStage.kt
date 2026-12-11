package com.example.snaptask.ui.game

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.game.JigsawQuadrantPiece
import com.example.snaptask.data.game.VisualPuzzleModel
import com.example.snaptask.data.game.VisualPuzzleOption
import com.example.snaptask.data.game.VisualPuzzleType
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType
import kotlinx.coroutines.delay

private val BorderColor = Color(0xFF232A3B)

@Composable
fun PicturePuzzleStage(
    puzzle: VisualPuzzleModel,
    onPuzzleCompleted: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activePuzzle = puzzle

    var isSolved by remember(activePuzzle.puzzleId) { mutableStateOf(false) }
    var celebrationMessage by remember(activePuzzle.puzzleId) { mutableStateOf("") }
    var selectedOptionId by remember(activePuzzle.puzzleId) { mutableStateOf<String?>(null) }
    var wrongOptionId by remember(activePuzzle.puzzleId) { mutableStateOf<String?>(null) }

    // State for Jigsaw Mode
    var currentJigsawTiles by remember(activePuzzle.puzzleId) {
        mutableStateOf(activePuzzle.initialJigsawOrder)
    }
    var selectedJigsawIndex by remember(activePuzzle.puzzleId) {
        mutableStateOf<Int?>(null)
    }

    // Auto-advance upon solve
    LaunchedEffect(isSolved) {
        if (isSolved) {
            delay(1400)
            onPuzzleCompleted()
        }
    }

    // Check jigsaw victory condition [0, 1, 2, 3]
    LaunchedEffect(currentJigsawTiles) {
        if (activePuzzle.type == VisualPuzzleType.JIGSAW &&
            currentJigsawTiles == listOf(0, 1, 2, 3) &&
            !isSolved
        ) {
            isSolved = true
            celebrationMessage = activePuzzle.explanation.ifBlank { "Great job! 🎉 Now let's clean up your gallery." }
        }
    }

    fun handleOptionSelection(optionId: String) {
        if (isSolved) return
        selectedOptionId = optionId
        if (optionId == activePuzzle.correctAnswer) {
            wrongOptionId = null
            isSolved = true
            celebrationMessage = activePuzzle.explanation.ifBlank { "Correct! 🎉 Moving to Cleanup Challenge." }
        } else {
            wrongOptionId = optionId
        }
    }

    DoodleBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // ── Top Bar ──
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

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(SnapTaskColors.Burgundy.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "Stage 1 of 2: ${activePuzzle.type.displayName}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = SnapTaskColors.Burgundy,
                        )
                    }
                }

                Spacer(modifier = Modifier.size(40.dp))
            }

            // ── Central Interactive Puzzle Area ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (isSolved) "Puzzle Completed!" else activePuzzle.title,
                    style = SnapTaskType.Headline.copy(fontSize = 21.sp, lineHeight = 26.sp),
                    color = if (isSolved) Color(0xFF2E7D32) else SnapTaskColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = if (isSolved) "Moving to gallery cleanup..." else activePuzzle.instructions,
                    style = SnapTaskType.Caption,
                    color = SnapTaskColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(18.dp))

                when (activePuzzle.type) {
                    VisualPuzzleType.JIGSAW -> {
                        JigsawBoard(
                            pieces = activePuzzle.jigsawPieces,
                            currentOrder = currentJigsawTiles,
                            selectedIndex = selectedJigsawIndex,
                            isSolved = isSolved,
                            onTileClick = { clickedIndex ->
                                if (!isSolved) {
                                    if (selectedJigsawIndex == null) {
                                        selectedJigsawIndex = clickedIndex
                                    } else {
                                        val first = selectedJigsawIndex!!
                                        val list = currentJigsawTiles.toMutableList()
                                        val temp = list[first]
                                        list[first] = list[clickedIndex]
                                        list[clickedIndex] = temp
                                        currentJigsawTiles = list
                                        selectedJigsawIndex = null
                                    }
                                }
                            }
                        )
                    }

                    VisualPuzzleType.ODD_ONE_OUT -> {
                        OddOneOutGrid(
                            options = activePuzzle.options,
                            selectedId = selectedOptionId,
                            correctId = activePuzzle.correctAnswer,
                            isSolved = isSolved,
                            wrongId = wrongOptionId,
                            onSelect = ::handleOptionSelection
                        )
                    }

                    VisualPuzzleType.MISSING_PIECE -> {
                        MissingPieceView(
                            puzzle = activePuzzle,
                            selectedId = selectedOptionId,
                            wrongId = wrongOptionId,
                            isSolved = isSolved,
                            onSelect = ::handleOptionSelection
                        )
                    }

                    VisualPuzzleType.PATTERN_RECOGNITION -> {
                        PatternRecognitionView(
                            puzzle = activePuzzle,
                            selectedId = selectedOptionId,
                            wrongId = wrongOptionId,
                            isSolved = isSolved,
                            onSelect = ::handleOptionSelection
                        )
                    }

                    VisualPuzzleType.GUESS_OBJECT,
                    VisualPuzzleType.LOGICAL_REASONING,
                    VisualPuzzleType.IMAGE_IDENTIFICATION -> {
                        CardQuestionView(
                            puzzle = activePuzzle,
                            selectedId = selectedOptionId,
                            wrongId = wrongOptionId,
                            isSolved = isSolved,
                            onSelect = ::handleOptionSelection
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ── Celebration Banner ──
                AnimatedVisibility(
                    visible = isSolved,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B3820))
                            .border(1.dp, Color(0xFF4CAF50), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = celebrationMessage,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color(0xFF81C784),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // ── Bottom Action ──
            if (isSolved) {
                SnapTaskPrimaryButton(
                    label = "CONTINUE TO CLEANUP",
                    onClick = onPuzzleCompleted,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = when (activePuzzle.type) {
                            VisualPuzzleType.JIGSAW -> {
                                if (selectedJigsawIndex != null) "Piece selected! Tap another to swap."
                                else "Tap two pieces to swap positions"
                            }
                            else -> {
                                if (wrongOptionId != null) "Try again! Select the best answer."
                                else "Select your answer above"
                            }
                        },
                        style = SnapTaskType.Caption,
                        color = if (wrongOptionId != null) Color(0xFFC62828) else SnapTaskColors.TextSecondary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 1. JIGSAW BOARD COMPOSABLE
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun JigsawBoard(
    pieces: List<JigsawQuadrantPiece>,
    currentOrder: List<Int>,
    selectedIndex: Int?,
    isSolved: Boolean,
    onTileClick: (Int) -> Unit,
) {
    val boardShape = RoundedCornerShape(22.dp)
    val boardBorderColor = if (isSolved) Color(0xFF4CAF50) else BorderColor

    Box(
        modifier = Modifier
            .size(280.dp)
            .clip(boardShape)
            .background(SnapTaskColors.Surface)
            .border(if (isSolved) 3.dp else 1.5.dp, boardBorderColor, boardShape)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JigsawTile(
                    piece = pieces.getOrNull(currentOrder.getOrElse(0) { 0 }),
                    isSelected = selectedIndex == 0,
                    isSolved = isSolved,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onTileClick(0) }
                )
                JigsawTile(
                    piece = pieces.getOrNull(currentOrder.getOrElse(1) { 1 }),
                    isSelected = selectedIndex == 1,
                    isSolved = isSolved,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onTileClick(1) }
                )
            }
            // Row 2
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JigsawTile(
                    piece = pieces.getOrNull(currentOrder.getOrElse(2) { 2 }),
                    isSelected = selectedIndex == 2,
                    isSolved = isSolved,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onTileClick(2) }
                )
                JigsawTile(
                    piece = pieces.getOrNull(currentOrder.getOrElse(3) { 3 }),
                    isSelected = selectedIndex == 3,
                    isSolved = isSolved,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    onClick = { onTileClick(3) }
                )
            }
        }
    }
}

@Composable
private fun JigsawTile(
    piece: JigsawQuadrantPiece?,
    isSelected: Boolean,
    isSolved: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scale by animateFloatAsState(targetValue = if (isSelected) 1.05f else 1f, label = "jigsawTileScale")
    val shape = RoundedCornerShape(14.dp)
    val tileBorderColor = when {
        isSolved -> Color(0xFF4CAF50)
        isSelected -> SnapTaskColors.Burgundy
        else -> BorderColor
    }

    val bgColor = parseHexColor(piece?.colorHex)
    val iconRes = resolveDrawable(context, piece?.iconName)

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(bgColor)
            .border(if (isSelected) 2.dp else 1.dp, tileBorderColor, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (piece?.symbol != null) {
                Text(text = piece.symbol, fontSize = 28.sp)
            } else {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = piece?.label ?: "",
                    modifier = Modifier.size(44.dp),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = piece?.label ?: "",
                style = SnapTaskType.Caption.copy(fontSize = 11.sp),
                color = SnapTaskColors.TextPrimary,
                maxLines = 1,
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. ODD-ONE-OUT GRID COMPOSABLE
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun OddOneOutGrid(
    options: List<VisualPuzzleOption>,
    selectedId: String?,
    correctId: String,
    isSolved: Boolean,
    wrongId: String?,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val pairs = options.chunked(2)
        pairs.forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowOptions.forEach { opt ->
                    val isThisCorrect = isSolved && opt.id == correctId
                    val isThisWrong = opt.id == wrongId
                    val borderClr = when {
                        isThisCorrect -> Color(0xFF4CAF50)
                        isThisWrong -> Color(0xFFE53935)
                        else -> BorderColor
                    }
                    val bgClr = when {
                        isThisCorrect -> Color(0xFF1B3820)
                        isThisWrong -> Color(0xFF3B1E22)
                        else -> SnapTaskColors.Surface
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(110.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bgClr)
                            .border(if (isThisCorrect || isThisWrong) 2.dp else 1.dp, borderClr, RoundedCornerShape(16.dp))
                            .clickable { onSelect(opt.id) }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            if (opt.symbol != null) {
                                Text(text = opt.symbol, fontSize = 32.sp)
                            } else {
                                Image(
                                    painter = painterResource(resolveDrawable(LocalContext.current, opt.iconName)),
                                    contentDescription = opt.label,
                                    modifier = Modifier.size(38.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = opt.label,
                                style = SnapTaskType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                color = SnapTaskColors.TextPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. MISSING-PIECE VIEW
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun MissingPieceView(
    puzzle: VisualPuzzleModel,
    selectedId: String?,
    wrongId: String?,
    isSolved: Boolean,
    onSelect: (String) -> Unit,
) {
    val clue = puzzle.puzzleData?.get("clue") as? String ?: ""
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Scene Matrix Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFFF9F7FC))
                .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!puzzle.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = puzzle.imageUrl,
                        contentDescription = puzzle.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .padding(bottom = 8.dp),
                    )
                }
                Text(
                    text = clue,
                    style = SnapTaskType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    color = SnapTaskColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Text(
            text = "Choose the missing piece:",
            style = SnapTaskType.Caption,
            color = SnapTaskColors.TextSecondary,
        )

        OddOneOutGrid(
            options = puzzle.options,
            selectedId = selectedId,
            correctId = puzzle.correctAnswer,
            isSolved = isSolved,
            wrongId = wrongId,
            onSelect = onSelect
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 4. PATTERN RECOGNITION VIEW
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PatternRecognitionView(
    puzzle: VisualPuzzleModel,
    selectedId: String?,
    wrongId: String?,
    isSolved: Boolean,
    onSelect: (String) -> Unit,
) {
    val sequence = (puzzle.puzzleData?.get("sequence") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SnapTaskColors.GoldenSoft)
                .border(1.dp, SnapTaskColors.GoldenBorder, RoundedCornerShape(18.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                sequence.forEach { step ->
                    Text(
                        text = step,
                        style = SnapTaskType.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = SnapTaskColors.Burgundy,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }

        Text(
            text = "Which element continues the sequence?",
            style = SnapTaskType.Caption,
            color = SnapTaskColors.TextSecondary,
        )

        OddOneOutGrid(
            options = puzzle.options,
            selectedId = selectedId,
            correctId = puzzle.correctAnswer,
            isSolved = isSolved,
            wrongId = wrongId,
            onSelect = onSelect
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// 5. CARD QUESTION VIEW (Guess Object / Logic / Identification)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CardQuestionView(
    puzzle: VisualPuzzleModel,
    selectedId: String?,
    wrongId: String?,
    isSolved: Boolean,
    onSelect: (String) -> Unit,
) {
    val clue = (puzzle.puzzleData?.get("clue") ?: puzzle.puzzleData?.get("diagram")) as? String ?: ""

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(SnapTaskColors.Surface)
                .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (!puzzle.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = puzzle.imageUrl,
                        contentDescription = puzzle.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .padding(bottom = 8.dp),
                    )
                }
                Text(
                    text = clue,
                    style = SnapTaskType.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    color = SnapTaskColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        OddOneOutGrid(
            options = puzzle.options,
            selectedId = selectedId,
            correctId = puzzle.correctAnswer,
            isSolved = isSolved,
            wrongId = wrongId,
            onSelect = onSelect
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// HELPER METHODS
// ─────────────────────────────────────────────────────────────────────────────

private fun parseHexColor(colorStr: String?): Color {
    if (colorStr.isNullOrBlank()) return Color(0xFFF7F2FA)
    return try {
        if (colorStr.startsWith("0x", ignoreCase = true)) {
            Color(colorStr.substring(2).toLong(16))
        } else if (colorStr.startsWith("#")) {
            Color(android.graphics.Color.parseColor(colorStr))
        } else {
            Color(colorStr.toLong())
        }
    } catch (_: Exception) {
        Color(0xFFF7F2FA)
    }
}

private fun resolveDrawable(context: Context, iconName: String?): Int {
    if (iconName.isNullOrBlank()) return R.drawable.ic_images_emblem
    return when (iconName) {
        "img_pocket_doll_mascot_small" -> R.drawable.img_pocket_doll_mascot_small
        "ic_sparkles_accent" -> R.drawable.ic_sparkles_accent
        "img_emblem_halo" -> R.drawable.img_emblem_halo
        "ic_images_emblem" -> R.drawable.ic_images_emblem
        "ic_scan_line" -> R.drawable.ic_scan_line
        "ic_lock" -> R.drawable.ic_lock
        "ic_row_shield_check" -> R.drawable.ic_row_shield_check
        "ic_flame_streak" -> R.drawable.ic_flame_streak
        "ic_sparkles_appbar" -> R.drawable.ic_sparkles_appbar
        "ic_cat_travel" -> R.drawable.ic_cat_travel
        "ic_cat_food" -> R.drawable.ic_cat_food
        "ic_game_controller" -> R.drawable.ic_game_controller
        "ic_sparkles_eyebrow" -> R.drawable.ic_sparkles_eyebrow
        "ic_cat_shopping" -> R.drawable.ic_cat_shopping
        "ic_cat_other" -> R.drawable.ic_cat_other
        "ic_cat_maps" -> R.drawable.ic_cat_maps
        "ic_cat_bills" -> R.drawable.ic_cat_bills
        "ic_cat_receipts" -> R.drawable.ic_cat_receipts
        "ic_cat_tickets" -> R.drawable.ic_cat_tickets
        "ic_cat_study" -> R.drawable.ic_cat_study
        "ic_cleanup_broom" -> R.drawable.ic_cleanup_broom
        "ic_bell" -> R.drawable.ic_bell
        "ic_cat_chats" -> R.drawable.ic_cat_chats
        "ic_check" -> R.drawable.ic_check
        "ic_edit" -> R.drawable.ic_edit
        "ic_arrow_left" -> R.drawable.ic_arrow_left
        "ic_arrow_right" -> R.drawable.ic_arrow_right
        "ic_chevron_right" -> R.drawable.ic_chevron_right
        "ic_row_image" -> R.drawable.ic_row_image
        else -> {
            val resId = context.resources.getIdentifier(iconName, "drawable", context.packageName)
            if (resId != 0) resId else R.drawable.ic_images_emblem
        }
    }
}
