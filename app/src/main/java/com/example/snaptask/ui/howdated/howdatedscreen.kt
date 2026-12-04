package com.example.snaptask.ui.howdated

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.snaptask.R
import com.example.snaptask.ui.components.AnimatedPocketDoll
import com.example.snaptask.ui.components.SnapTaskPrimaryButton
import com.example.snaptask.ui.theme.InterFamily
import com.example.snaptask.ui.theme.SnapTaskColors
import com.example.snaptask.ui.theme.SnapTaskType

import androidx.compose.foundation.border
// Colors used only on this screen
private object HowDatedColors {
    val TicketBackground = Color(0xFF161A23)
    val TicketMuted = Color(0xFF9AA3B5)
    val Barcode = Color(0xFF2B3242)
    val Tint = Color(0x20FAB818)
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

private val SectionLabel = inter(11.sp)
private val Heading = inter(32.sp, lineHeight = 37.76.sp)
private val Supporting14 = inter(14.sp, lineHeight = 21.sp)
private val Supporting13 = inter(13.sp, lineHeight = 19.5.sp)
private val Mini5 = inter(5.sp)
private val Mini8 = inter(8.sp)
private val Category = inter(10.sp, FontWeight.SemiBold)
private val RecordTitle = inter(14.sp, FontWeight.SemiBold)
private val RecordMeta = inter(11.sp, lineHeight = 16.5.sp)
private val DateText = inter(11.sp)
private val EventTitle = inter(14.sp, FontWeight.SemiBold, 21.sp)
private val EventBody = inter(12.sp, lineHeight = 18.sp)
private val NoteText = inter(12.sp, lineHeight = 18.sp)

private val BarcodeWidths = listOf(3, 1, 1, 3, 1, 1, 3, 1, 1, 3, 1, 1, 3, 1, 1, 3, 1)

@Composable
fun HowDatedScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(SnapTaskColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HowDatedAppBar(onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "HOW IT WORKS · 2 OF 3",
                style = SectionLabel,
                color = SnapTaskColors.Burgundy,
            )
            Text(
                text = "Screenshots sorted\nby category.",
                style = Heading,
                color = SnapTaskColors.TextPrimary,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Tickets, Travel, Bills, Orders, Food, Notes and more. Tap any category card on Home to see all screenshots inside.",
                style = Supporting14,
                color = SnapTaskColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(),
            )

            ScreenshotRecord()
            RetentionTimeline()
            InformationNote()

            Text(
                text = "Easily search, filter and inspect your screenshots inside any category.",
                style = Supporting13,
                color = SnapTaskColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.weight(1f))

            SnapTaskPrimaryButton(
                label = "Next: delete & clean up",
                onClick = onNext,
                leadingIcon = painterResource(R.drawable.ic_arrow_right),
            )
            Text(
                text = "Browse images in each category with full confidence.",
                style = SnapTaskType.Caption,
                color = SnapTaskColors.TextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        MascotNook()
    }
}

@Composable
private fun HowDatedAppBar(onBack: () -> Unit) {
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
            text = "SnapTask",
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
private fun ScreenshotRecord() {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TicketThumbnail()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Tickets",
                style = Category,
                color = SnapTaskColors.Burgundy,
                softWrap = false,
            )
            Text(
                text = "Jazz at the Garden",
                style = RecordTitle,
                color = SnapTaskColors.TextPrimary,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Today · deletes 17 Oct",
                style = RecordMeta,
                color = SnapTaskColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Image(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun TicketThumbnail() {
    Column(
        modifier = Modifier
            .size(width = 64.dp, height = 78.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(HowDatedColors.TicketBackground)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "THE GARDEN • LIVE",
            style = Mini5,
            color = HowDatedColors.TicketMuted,
            softWrap = false,
        )
        Text(
            text = "JAZZ AT\nTHE GARDEN",
            style = Mini8,
            color = Color.White,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "FRI 16 OCT 2026 • 19:30",
            style = Mini5,
            color = HowDatedColors.TicketMuted,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            BarcodeWidths.forEach { barWidth ->
                Box(
                    modifier = Modifier
                        .width(barWidth.dp)
                        .fillMaxHeight()
                        .background(HowDatedColors.Barcode),
                )
            }
        }
    }
}

@Composable
private fun RetentionTimeline() {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.DarkCardBorder, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        TimelineEvent(
            date = "CARDS",
            title = "One card per category",
            body = "Home shows each active category with its count and total size.",
        )
        TimelineEvent(
            date = "IMAGES",
            title = "View all screenshots inside",
            body = "Tap any card to view full-resolution previews, details and text.",
        )
    }
}

@Composable
private fun TimelineEvent(date: String, title: String, body: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .width(58.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(HowDatedColors.Tint)
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = date,
                style = DateText,
                color = SnapTaskColors.Burgundy,
                softWrap = false,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = EventTitle,
                color = SnapTaskColors.TextPrimary,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = body,
                style = EventBody,
                color = SnapTaskColors.TextSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun InformationNote() {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SnapTaskColors.DarkCard)
            .border(1.dp, SnapTaskColors.GoldenBorder, shape)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_info),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "Categorization runs on your phone with on-device AI. Your photos stay private.",
            style = NoteText,
            color = SnapTaskColors.GoldenYellowLight,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MascotNook() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
    ) {
        AnimatedPocketDoll(
            drawableRes = R.drawable.img_pocket_doll_mascot_small,
            width = 18.dp,
            height = 22.5.dp,
            modifier = Modifier.offset(x = 165.dp, y = 4.dp),
            jumpHeightDp = 5.5f,
            wanderWidthDp = 7f,
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 892)
@Composable
private fun HowDatedScreenPreview() {
    HowDatedScreen(onBack = {}, onNext = {})
}