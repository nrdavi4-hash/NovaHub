package com.novahub.emulator.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object NovaColors {
    val Obsidian = Color(0xFF090C11)
    val Surface = Color(0xFF111620)
    val SurfaceHigh = Color(0xFF18202E)
    val SurfaceGlass = Color(0xCC131A26)
    val Border = Color(0xFF232F42)
    val BorderStrong = Color(0xFF31425C)

    val Cyan = Color(0xFF00E5FF)
    val Violet = Color(0xFF7C4DFF)
    val Emerald = Color(0xFF00E676)
    val Amber = Color(0xFFFFB300)
    val Coral = Color(0xFFFF5252)

    val TextPrimary = Color(0xFFF3F6FB)
    val TextSecondary = Color(0xFF9AA8BD)
    val TextMuted = Color(0xFF66758C)
}

private val NovaDarkScheme = darkColorScheme(
    primary = NovaColors.Cyan,
    onPrimary = Color(0xFF03171D),
    secondary = NovaColors.Violet,
    onSecondary = Color.White,
    tertiary = NovaColors.Emerald,
    background = NovaColors.Obsidian,
    onBackground = NovaColors.TextPrimary,
    surface = NovaColors.Surface,
    onSurface = NovaColors.TextPrimary,
    surfaceVariant = NovaColors.SurfaceHigh,
    onSurfaceVariant = NovaColors.TextSecondary,
    outline = NovaColors.Border,
    error = NovaColors.Coral
)

@Composable
fun NovaHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NovaDarkScheme,
        content = content
    )
}
