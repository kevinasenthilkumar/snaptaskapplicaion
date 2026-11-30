package com.example.snaptask.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnaptaskTheme
import com.example.snaptask.ui.theme.SnapTaskType

@Composable
fun SnapTaskPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: Painter? = null,
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(SnapTaskColors.GoldenGradient)
            .border(1.dp, SnapTaskColors.GoldenYellowDark, shape)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Image(
                painter = leadingIcon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(SnapTaskColors.TextDark),
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label,
            style = SnapTaskType.ButtonLabel.copy(fontWeight = FontWeight.Bold),
            color = SnapTaskColors.TextDark,
        )
    }
}

@Preview(showBackground = true)
@Composable
fun SnapTaskPrimaryButtonPreview() {
    SnaptaskTheme {
        SnapTaskPrimaryButton(
            label = "Continue",
            onClick = {}
        )
    }
}
