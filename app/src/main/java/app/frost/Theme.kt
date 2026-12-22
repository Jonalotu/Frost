package app.frost

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD6FF),
    onPrimary = Color(0xFF002B40),
    primaryContainer = Color(0xFF17384F),
    onPrimaryContainer = Color(0xFFCDEBFF),
    background = Color(0xFF0A0F1C),
    onBackground = Color(0xFFE8EEF9),
    surface = Color(0xFF0A0F1C),
    onSurface = Color(0xFFE8EEF9),
    surfaceVariant = Color(0xFF1A2236),
    onSurfaceVariant = Color(0xFF9BA8C0),
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = Color(0xFF0F1626),
    surfaceContainer = Color(0xFF131B2E),
    surfaceContainerHigh = Color(0xFF182238),
    surfaceContainerHighest = Color(0xFF1E2A44),
    outline = Color(0xFF3A4660),
    error = Color(0xFFFF8A80),
)

private val Light = lightColorScheme(
    primary = Color(0xFF0B6BA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EBFF),
    onPrimaryContainer = Color(0xFF00314D),
    background = Color(0xFFF3F7FC),
    onBackground = Color(0xFF0E1726),
    surface = Color(0xFFF3F7FC),
    onSurface = Color(0xFF0E1726),
    surfaceVariant = Color(0xFFE3EAF4),
    onSurfaceVariant = Color(0xFF53607A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEEF3FA),
    surfaceContainerHigh = Color(0xFFE8EEF7),
    surfaceContainerHighest = Color(0xFFE3EAF4),
    outline = Color(0xFFB4C0D4),
    error = Color(0xFFB3261E),
)

@Composable
fun FrostTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = base.copy(
            displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        ),
        content = content,
    )
}
