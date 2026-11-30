package com.example.snaptask.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SnapTaskColors {
    // ── Primary Backgrounds (Midnight Navy / Deep Black) ───────────────────
    val Background = Color(0xFF0B0D14)          // Deep midnight navy / black
    val BackgroundSecondary = Color(0xFF10131C) // Slightly elevated dark
    val DarkCard = Color(0xFF151924)            // Rounded dark card
    val DarkCardElevated = Color(0xFF1B202E)    // Higher elevation dark card
    val DarkCardBorder = Color(0xFF232A3B)      // Subtle rim / border for dark cards

    // ── Accent Colors ──────────────────────────────────────────────────────
    val GoldenYellow = Color(0xFFFAB818)        // Rich golden yellow primary accent
    val GoldenYellowDark = Color(0xFFE5A100)    // Deeper gold for gradients & borders
    val GoldenYellowLight = Color(0xFFFFD466)   // Soft golden yellow highlight
    val GoldenSoft = Color(0x26FAB818)          // Soft golden glow (15% alpha)
    val GoldenBorder = Color(0x59FAB818)        // Golden border (35% alpha)
    val AmberOrange = Color(0xFFFF941A)         // Warm amber secondary accent
    val AmberSoft = Color(0x26FF941A)           // Warm amber glow

    // Compatibility alias for existing code referencing Burgundy
    val Burgundy = GoldenYellow

    // ── Surface & Cards ───────────────────────────────────────────────────
    val Surface = DarkCard                      // Default surface is sleek dark
    val WhiteCard = Color(0xFFFFFFFF)           // Crisp white rounded card
    val WhiteCardBorder = Color(0xFFE5E7EB)
    val GoldenCard = GoldenYellow               // Golden card background

    // ── Text Colors ────────────────────────────────────────────────────────
    val TextPrimary = Color(0xFFFFFFFF)         // Crisp white for dark backgrounds
    val TextSecondary = Color(0xFF9AA3B5)       // Soft muted slate gray
    val TextMuted = Color(0xFF656F84)           // Subdued helper text
    val TextGolden = Color(0xFFFFC738)          // Soft golden yellow text highlight

    // Text on light/golden surfaces
    val TextDark = Color(0xFF0F1218)            // Dark charcoal for golden & white cards
    val TextDarkSecondary = Color(0xFF555E70)   // Secondary dark text for white cards

    // ── Functional / Status Colors ─────────────────────────────────────────
    val Success = Color(0xFF34D399)             // Soft mint green
    val SuccessSoft = Color(0x2634D399)
    val Error = Color(0xFFF87171)               // Soft coral red
    val ErrorSoft = Color(0x26F87171)
    val Scrim = Color(0xCC000000)               // Modal backdrop

    // ── Gradients ──────────────────────────────────────────────────────────
    val GoldenGradient = Brush.horizontalGradient(
        listOf(Color(0xFFFAB818), Color(0xFFF59E0B))
    )
    val GoldenCardGradient = Brush.verticalGradient(
        listOf(Color(0xFFFAB818), Color(0xFFE69B00))
    )
    val DarkCardGradient = Brush.verticalGradient(
        listOf(Color(0xFF181C28), Color(0xFF12151F))
    )
}

val AppFontFamily = FontFamily.Default

val InterFamily = AppFontFamily

object SnapTaskType {
    val AppBarTitle = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp, letterSpacing = 0.sp,
    )
    val Eyebrow = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, letterSpacing = 0.sp,
    )
    val BadgeLabel = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, letterSpacing = 0.sp,
    )
    val Headline = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 40.sp, lineHeight = 47.2.sp, letterSpacing = 0.sp,
    )
    val Body = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp,
    )
    val Caption = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 18.sp, letterSpacing = 0.sp,
    )
    val ButtonLabel = TextStyle(
        fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp, letterSpacing = 0.sp,
    )
}
