package com.example.snaptask.ui.game

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.snaptask.R
import com.example.snaptask.data.game.PuzzleCategory
import com.example.snaptask.data.game.PuzzleDifficulty
import com.example.snaptask.ui.components.DoodleBackground
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

private val BorderColor = Color(0xFF232A3B)

@Composable
fun PuzzleCategoryScreen(
    selectedCategory: PuzzleCategory,
    selectedDifficulty: PuzzleDifficulty,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectCategory: (PuzzleCategory) -> Unit,
    onSelectDifficulty: (PuzzleDifficulty) -> Unit,
    onPlay: () -> Unit,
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
                    text = "Choose Puzzle Type",
                    style = SnapTaskType.AppBarTitle,
                    color = SnapTaskColors.Burgundy,
                )
            }

            // Category List & Difficulty Picker
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "Difficulty Level",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SnapTaskColors.TextPrimary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PuzzleDifficulty.entries.forEach { diff ->
                            val isSelected = diff == selectedDifficulty
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) SnapTaskColors.Burgundy else SnapTaskColors.Surface)
                                    .border(1.dp, if (isSelected) SnapTaskColors.Burgundy else BorderColor, RoundedCornerShape(12.dp))
                                    .clickable { onSelectDifficulty(diff) }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = diff.displayName,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = if (isSelected) Color.White else SnapTaskColors.TextPrimary,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Puzzle Modes",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SnapTaskColors.TextPrimary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }

                items(PuzzleCategory.entries) { category ->
                    val isSelected = category == selectedCategory
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (isSelected) SnapTaskColors.Burgundy.copy(alpha = 0.08f) else SnapTaskColors.Surface)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) SnapTaskColors.Burgundy else BorderColor,
                                shape = shape
                            )
                            .clickable { onSelectCategory(category) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) SnapTaskColors.Burgundy else SnapTaskColors.Burgundy.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_puzzle_piece),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = category.displayName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = SnapTaskColors.TextPrimary,
                            )
                            Text(
                                text = category.description,
                                style = SnapTaskType.Caption,
                                color = SnapTaskColors.TextSecondary,
                            )
                        }

                        if (isSelected) {
                            Image(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = "Selected",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = SnapTaskType.Caption,
                    color = Color(0xFFC62828),
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            // Bottom Start Button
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
                SnapTaskPrimaryButton(
                    label = "START CHALLENGE",
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
