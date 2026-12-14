package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AccentPreset(val key: String, val labelFa: String, val labelEn: String, val color: Color) {
    INDIGO("indigo", "نیلی استودیو", "Studio Indigo", AccentIndigo),
    CYAN("cyan", "فیروزه‌ای نئون", "Neon Cyan", AccentCyan),
    EMERALD("emerald", "زمردی کد", "Code Emerald", AccentEmerald),
    AMBER("amber", "کهربایی گره", "Node Amber", AccentAmber),
    ROSE("rose", "سرخ مدرن", "Modern Rose", AccentRose)
}

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun GerehSazTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentPreset: AccentPreset = AccentPreset.INDIGO,
    content: @Composable () -> Unit
) {
    val primary = accentPreset.color
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.22f),
            onPrimaryContainer = Color.White,
            secondary = AccentCyan,
            onSecondary = IdeObsidian,
            secondaryContainer = AccentCyan.copy(alpha = 0.18f),
            onSecondaryContainer = AccentCyan,
            tertiary = AccentAmber,
            background = IdeObsidian,
            onBackground = IdeTextPrimaryDark,
            surface = IdeSlateSurface,
            onSurface = IdeTextPrimaryDark,
            surfaceVariant = IdePanelSurface,
            onSurfaceVariant = IdeTextSecondaryDark,
            outline = IdeBorderDark,
            outlineVariant = IdeElevatedSurface,
            error = StatusError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.14f),
            onPrimaryContainer = primary,
            secondary = Color(0xFF0891B2),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFCFFAFE),
            onSecondaryContainer = Color(0xFF164E63),
            tertiary = Color(0xFFD97706),
            background = IdeLightBackground,
            onBackground = IdeTextPrimaryLight,
            surface = IdeLightSurface,
            onSurface = IdeTextPrimaryLight,
            surfaceVariant = IdeLightPanel,
            onSurfaceVariant = IdeTextSecondaryLight,
            outline = IdeBorderLight,
            outlineVariant = Color(0xFFE2E8F0),
            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
