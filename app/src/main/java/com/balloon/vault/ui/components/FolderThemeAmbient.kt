package com.balloon.vault.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.balloon.vault.ui.theme.BalloonColors

/**
 * Dynamic 7-Theme Atmospheric Palette for Folder Collections & Telegram-Style Folder Details.
 * Maps 1:1 with `FolderStyleCatalog.folderThemes` keys persisted in Room (`glass_tint_key`).
 */
enum class FolderTheme(
    val key: String,
    val displayName: String,
    val glowLabel: String,
    val glowColor: Color,
    val accentColor: Color
) {
    Smoke(
        key = "smoke",
        displayName = "Smoke",
        glowLabel = "Ambient Glow",
        glowColor = Color(0xFF4A4E5A),
        accentColor = Color(0xFF9CA3AF)
    ),
    Sakura(
        key = "sakura",
        displayName = "Sakura",
        glowLabel = "Soft Glow",
        glowColor = Color(0xFF9E5A6E),
        accentColor = Color(0xFFF4A7B9)
    ),
    Midnight(
        key = "cobalt",
        displayName = "Midnight",
        glowLabel = "Deep Glow",
        glowColor = Color(0xFF2B4C8A),
        accentColor = Color(0xFF60A5FA)
    ),
    Violet(
        key = "violet",
        displayName = "Violet",
        glowLabel = "Nebula Glow",
        glowColor = Color(0xFF6A4C9E),
        accentColor = Color(0xFFA78BFA)
    ),
    Matcha(
        key = "mint",
        displayName = "Matcha",
        glowLabel = "Calm Glow",
        glowColor = Color(0xFF3D7A5A),
        accentColor = Color(0xFF57B88A)
    ),
    Amber(
        key = "amber",
        displayName = "Amber",
        glowLabel = "Warm Glow",
        glowColor = Color(0xFF8A5A2B),
        accentColor = Color(0xFFE5A952)
    ),
    Ruby(
        key = "ruby",
        displayName = "Ruby",
        glowLabel = "Crimson Glow",
        glowColor = Color(0xFF8A2B3B),
        accentColor = Color(0xFFE06C7D)
    );

    /** Subtly tinted dark glass fill (#141418 blended ~9% with glowColor). */
    val cardFill: Color
        get() = lerp(Color(0xFF141418), glowColor, 0.09f)

    val cardFillTop: Color
        get() = lerp(Color(0xFF1C1D24), glowColor, 0.14f).copy(alpha = 0.84f)

    val cardFillBottom: Color
        get() = lerp(Color(0xFF101116), glowColor, 0.06f).copy(alpha = 0.90f)

    val cardFillBrush: Brush
        get() = Brush.verticalGradient(listOf(cardFillTop, cardFillBottom))

    /** 1.dp glossy rim border (glowColor mixed with white at 14-22% alpha). */
    val rimColor: Color
        get() = lerp(Color.White, glowColor, 0.45f).copy(alpha = 0.22f)

    val rimBrush: Brush
        get() = Brush.verticalGradient(
            listOf(
                lerp(Color.White, accentColor, 0.35f).copy(alpha = 0.32f),
                lerp(Color.White, glowColor, 0.5f).copy(alpha = 0.10f),
                lerp(Color.White, glowColor, 0.4f).copy(alpha = 0.18f)
            )
        )

    val subtleSheenBrush: Brush
        get() = Brush.verticalGradient(
            listOf(
                accentColor.copy(alpha = 0.07f),
                Color.Transparent
            )
        )

    val activeTabFill: Color
        get() = lerp(Color(0xFF1F222A), glowColor, 0.58f)

    companion object {
        fun fromKey(rawKey: String?): FolderTheme {
            val normalized = rawKey?.trim()?.lowercase().orEmpty()
            return when (normalized) {
                "sakura", "pink" -> Sakura
                "cobalt", "midnight", "blue" -> Midnight
                "violet", "purple" -> Violet
                "mint", "matcha", "green" -> Matcha
                "amber", "warm" -> Amber
                "ruby", "red", "rose" -> Ruby
                else -> Smoke
            }
        }
    }
}

/**
 * Pure OLED `#000000` canvas with two lightweight `drawBehind` radial ambient glow layers
 * (top behind header/hero, bottom rising gently from the bottom edge). Zero real-time blur!
 */
@Composable
fun AmbientThemeBackground(
    theme: FolderTheme,
    modifier: Modifier = Modifier,
    topAlpha: Float = 0.28f,
    bottomAlpha: Float = 0.22f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BalloonColors.OledBlack)
            .drawBehind {
                val w = size.width
                val h = size.height
                // Top atmospheric radial glow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.glowColor.copy(alpha = topAlpha),
                            theme.glowColor.copy(alpha = topAlpha * 0.38f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.08f),
                        radius = (w * 0.92f).coerceAtLeast(1f)
                    )
                )
                // Bottom rising radial glow
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            theme.glowColor.copy(alpha = bottomAlpha),
                            theme.glowColor.copy(alpha = bottomAlpha * 0.32f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 1.02f),
                        radius = (w * 0.88f).coerceAtLeast(1f)
                    )
                )
            },
        content = content
    )
}
