package com.downtify.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class AccentPreset(
    val label: String,
    val primary: Color,
    val onPrimary: Color
) {
    SPOTIFY_GREEN("Green", Color(0xFF1ED760), Color(0xFF000000)),
    VIBRANT_TEAL("Teal", Color(0xFF2DD4BF), Color(0xFF000000)),
    ELECTRIC_BLUE("Blue", Color(0xFF3B82F6), Color(0xFFFFFFFF)),
    ROYAL_PURPLE("Purple", Color(0xFFA855F7), Color(0xFFFFFFFF)),
    ROSE_PINK("Rose", Color(0xFFF43F5E), Color(0xFFFFFFFF)),
    AMBER_GOLD("Amber", Color(0xFFF59E0B), Color(0xFF000000));

    companion object {
        fun fromName(name: String?): AccentPreset {
            return entries.firstOrNull { it.name == name } ?: SPOTIFY_GREEN
        }
    }
}

private val SpotifyTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun DowntifyTheme(
    accentPreset: AccentPreset = AccentPreset.SPOTIFY_GREEN,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentPreset.primary,
        onPrimary = accentPreset.onPrimary,
        secondary = accentPreset.primary,
        onSecondary = accentPreset.onPrimary,
        background = Color(0xFF121212),
        onBackground = Color(0xFFFFFFFF),
        surface = Color(0xFF121212),
        onSurface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFF242424),
        onSurfaceVariant = Color(0xFFB3B3B3),
        surfaceContainer = Color(0xFF181818),
        surfaceContainerHigh = Color(0xFF282828),
        outline = Color(0xFF3E3E3E)
    )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpotifyTypography,
        content = content
    )
}
