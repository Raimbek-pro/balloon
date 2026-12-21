package com.balloon.vault.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object BalloonColors {
    val OledBlack = Color(0xFF000000)
    val SurfaceDark = Color(0xFF121316)
    val SurfacePopover = Color(0xFF141518)
    val SurfaceElevated = Color(0xFF17181D)
    val SurfaceInput = Color(0xFF17181E)
    val SurfaceSheetInput = Color(0xFF1A1B21)
    val SurfaceUserBubble = Color(0xFF1E1F24)
    val SurfaceCodeBlock = Color(0xFF13141A)
    val SurfaceButtonSubtle = Color(0xFF1F2129)

    val BorderHairline = Color(0xFF26282E)
    val DividerSubtle = Color(0xFF1A1C22)
    val BorderActiveBlue = Color(0xFF3B82F6)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)

    val AccentBlue = Color(0xFF3B82F6)
    val AccentBlueLight = Color(0xFF60A5FA)
    val ValidatedGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val ErrorRed = Color(0xFFF87171)

    // Code syntax highlighting tokens
    val SyntaxKeyword = Color(0xFF60A5FA)
    val SyntaxType = Color(0xFFF59E0B)
    val SyntaxString = Color(0xFF34D399)
    val SyntaxNumber = Color(0xFFC084FC)
    val SyntaxComment = Color(0xFF6B7280)
}

object BalloonShapes {
    // Extra-rounded pill corners across all text input fields & primary CTAs
    val PillInput = RoundedCornerShape(28.dp)
    val FullPill = CircleShape
    val BottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val AnchoredPopover = RoundedCornerShape(24.dp)
    val CompactPopup = RoundedCornerShape(22.dp)
    val FolderPocket = RoundedCornerShape(20.dp)
    val UserBubble = RoundedCornerShape(20.dp)
    val FormulaCard = RoundedCornerShape(18.dp)
    val PrepromptRow = RoundedCornerShape(16.dp)
    val CodeCard = RoundedCornerShape(14.dp)
    val SwatchSquare = RoundedCornerShape(10.dp)
}

private val BalloonDarkColorScheme = darkColorScheme(
    primary = BalloonColors.AccentBlue,
    onPrimary = BalloonColors.TextPrimary,
    primaryContainer = Color(0xFF1D355E),
    onPrimaryContainer = BalloonColors.TextPrimary,
    secondary = BalloonColors.AccentBlueLight,
    onSecondary = BalloonColors.OledBlack,
    background = BalloonColors.OledBlack,
    onBackground = BalloonColors.TextPrimary,
    surface = BalloonColors.SurfaceDark,
    onSurface = BalloonColors.TextPrimary,
    surfaceVariant = BalloonColors.SurfaceElevated,
    onSurfaceVariant = BalloonColors.TextSecondary,
    surfaceContainer = BalloonColors.SurfacePopover,
    surfaceContainerHigh = BalloonColors.SurfaceElevated,
    outline = BalloonColors.BorderHairline,
    outlineVariant = BalloonColors.DividerSubtle,
    error = BalloonColors.ErrorRed,
    onError = BalloonColors.OledBlack
)

val BalloonTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = BalloonColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp,
        color = BalloonColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
        color = BalloonColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
        color = BalloonColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = BalloonColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        color = BalloonColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = BalloonColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = BalloonColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = BalloonColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = BalloonColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        color = BalloonColors.TextMuted
    )
)

private val BalloonSelectionColors = TextSelectionColors(
    handleColor = BalloonColors.AccentBlue,
    backgroundColor = BalloonColors.AccentBlue.copy(alpha = 0.32f)
)

@Composable
fun BalloonTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTextSelectionColors provides BalloonSelectionColors) {
        MaterialTheme(
            colorScheme = BalloonDarkColorScheme,
            typography = BalloonTypography,
            content = content
        )
    }
}
