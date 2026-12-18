package app.aloyplan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF8A4B2A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF3DDD0),
    onPrimaryContainer = Color(0xFF3A1A08),
    secondary = Color(0xFF4F6354),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E6DA),
    onSecondaryContainer = Color(0xFF16261A),
    background = Color(0xFFFAF6F1),
    onBackground = Color(0xFF211A15),
    surface = Color(0xFFFAF6F1),
    onSurface = Color(0xFF211A15),
    surfaceVariant = Color(0xFFEDE4DB),
    onSurfaceVariant = Color(0xFF52443B),
    outline = Color(0xFF85746A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFE8B899),
    onPrimary = Color(0xFF4A2610),
    primaryContainer = Color(0xFF6A3818),
    onPrimaryContainer = Color(0xFFF7DCCB),
    secondary = Color(0xFFB4CBB7),
    onSecondary = Color(0xFF213527),
    secondaryContainer = Color(0xFF374B3C),
    onSecondaryContainer = Color(0xFFD0E7D3),
    background = Color(0xFF181310),
    onBackground = Color(0xFFEDE0D7),
    surface = Color(0xFF181310),
    onSurface = Color(0xFFEDE0D7),
    surfaceVariant = Color(0xFF352C26),
    onSurfaceVariant = Color(0xFFD6C3B7),
    outline = Color(0xFF9E8D82),
)

@Composable
fun AloyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        content = content,
    )
}
