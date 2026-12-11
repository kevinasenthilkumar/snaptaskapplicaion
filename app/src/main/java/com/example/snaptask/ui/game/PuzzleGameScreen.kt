package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.snaptask.R
import com.example.snaptask.data.game.PuzzleQuestion
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun PuzzleGameScreen(
    currentQuestion: PuzzleQuestion?,
    currentIndex: Int,
    totalCount: Int,
    selectedAnswer: String?,
    isSubmitted: Boolean,
    isCorrect: Boolean,
    score: Int,
    onSelectOption: (String) -> Unit,
    onSubmitAnswer: () -> Unit,
    onNextQuestion: () -> Unit,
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

                    Text(
                        text = "Question ${currentIndex + 1} of $totalCount",
                        style = SnapTaskType.Headline.copy(fontSize = 18.sp, lineHeight = 22.sp),
                        color = SnapTaskColors.TextPrimary,
                    )

                    // Score pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(SnapTaskColors.Burgundy.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$score pts",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = SnapTaskColors.Burgundy,
                        )
                    }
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

            // Question Content & Options
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (currentQuestion != null) {
                    // Question Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SnapTaskColors.Surface)
                            .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = currentQuestion.question,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            lineHeight = 24.sp,
                            color = SnapTaskColors.TextPrimary,
                        )

                        // Visual Asset Image from MySQL/PHP Backend (for Picture / Identification puzzles)
                        if (!currentQuestion.imageUrl.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF6F2FC))
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = currentQuestion.imageUrl,
                                    contentDescription = currentQuestion.title ?: "Puzzle image",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(96.dp),
                                )
                            }
                        }

                        // Visual Hint / Diagram for Picture Puzzles
                        if (!currentQuestion.visualHint.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SnapTaskColors.GoldenSoft)
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = currentQuestion.visualHint,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 18.sp,
                                    color = SnapTaskColors.Burgundy,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    // Options List
                    currentQuestion.options.forEachIndexed { index, option ->
                        val isChosen = selectedAnswer == option
                        val isCorrectOption = option.trim().equals(currentQuestion.correctAnswer.trim(), ignoreCase = true)

                        val backgroundColor = when {
                            !isSubmitted && isChosen -> SnapTaskColors.Burgundy.copy(alpha = 0.15f)
                            isSubmitted && isCorrectOption -> Color(0xFF1B3820)
                            isSubmitted && isChosen && !isCorrectOption -> Color(0xFF3B1E22)
                            else -> SnapTaskColors.Surface
                        }

                        val borderColor = when {
                            !isSubmitted && isChosen -> SnapTaskColors.Burgundy
                            isSubmitted && isCorrectOption -> Color(0xFF4CAF50)
                            isSubmitted && isChosen && !isCorrectOption -> Color(0xFFE53935)
                            else -> BorderColor
                        }

                        val textColor = when {
                            !isSubmitted && isChosen -> SnapTaskColors.Burgundy
                            isSubmitted && isCorrectOption -> Color(0xFF81C784)
                            isSubmitted && isChosen && !isCorrectOption -> Color(0xFFE57373)
                            else -> SnapTaskColors.TextPrimary
                        }

                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(backgroundColor)
                                .border(1.5.dp, borderColor, shape)
                                .clickable(enabled = !isSubmitted) { onSelectOption(option) }
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(borderColor.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = ('A'.code + index).toChar().toString(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = textColor,
                                )
                            }

                            Text(
                                text = option,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = textColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Explanation Card after submission
                    if (isSubmitted) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isCorrect) Color(0xFFE8F5E9) else Color(0xFFFFF3E0))
                                .border(1.dp, if (isCorrect) Color(0xFFA5D6A7) else Color(0xFFFFCC80), RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = if (isCorrect) "✓ Correct!" else "✗ Incorrect",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (isCorrect) Color(0xFF2E7D32) else Color(0xFFE65100),
                            )
                            Text(
                                text = currentQuestion.explanation,
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextPrimary,
                            )
                        }
                    }
                }
            }

            // Bottom CTA
            if (!isSubmitted) {
                SnapTaskPrimaryButton(
                    label = "SUBMIT ANSWER",
                    onClick = onSubmitAnswer,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val buttonLabel = if (currentIndex + 1 >= totalCount) "SEE RESULTS" else "NEXT QUESTION"
                SnapTaskPrimaryButton(
                    label = buttonLabel,
                    onClick = onNextQuestion,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
