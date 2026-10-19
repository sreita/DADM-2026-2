package co.edu.unal.reto8.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DirectoryColorScheme = darkColorScheme(
    primary = AccentViolet,
    secondary = AccentBlue,
    tertiary = AccentGreen,
    error = AccentRed,
    background = BackgroundTop,
    surface = SurfaceColor,
    surfaceContainer = SurfaceColor,
    onBackground = TextPrimary,
    onSurface = TextPrimary
)

@Composable
fun Reto8Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DirectoryColorScheme,
        typography = Typography,
        content = content
    )
}
