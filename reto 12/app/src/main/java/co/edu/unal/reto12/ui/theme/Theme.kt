package co.edu.unal.reto12.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BackgroundTop = Color(0xFF0E1128)
val BackgroundBottom = Color(0xFF1D1B45)
val SurfaceColor = Color(0xFF20244A)
val SurfaceHigh = Color(0xFF2A2F5E)

val AccentViolet = Color(0xFF8B7CFF)
val AccentBlue = Color(0xFF4FC3F7)
val AccentGreen = Color(0xFF34E39A)
val AccentGold = Color(0xFFFFC857)
val AccentRed = Color(0xFFFF5C7A)

val TextPrimary = Color(0xFFF1F2FF)
val TextSecondary = Color(0xFF9EA3CC)

private val AppColorScheme = darkColorScheme(
    primary = AccentViolet,
    secondary = AccentBlue,
    tertiary = AccentGold,
    error = AccentRed,
    background = BackgroundTop,
    surface = SurfaceColor,
    surfaceContainer = SurfaceColor,
    surfaceContainerLow = SurfaceColor,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHigh,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary
)

@Composable
fun Reto12Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColorScheme, typography = Typography(), content = content)
}
