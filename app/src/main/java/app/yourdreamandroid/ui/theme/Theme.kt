package app.yourdreamandroid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val nightColors = darkColorScheme(
    primary = Lavender,
    onPrimary = Color(0xFF26183F),
    primaryContainer = Color(0xFF3F315F),
    onPrimaryContainer = Color(0xFFF0E8FF),
    secondary = Color(0xFFB6D1FF),
    onSecondary = Color(0xFF122842),
    tertiary = Mint,
    onTertiary = Color(0xFF10392F),
    background = Midnight,
    onBackground = Moonlight,
    surface = Color(0xFF20273F),
    surfaceVariant = Color(0xFF30384F),
    onSurface = Moonlight,
    onSurfaceVariant = Color(0xFFC4CCE2),
    outline = Color(0xFF919DBB),
    outlineVariant = Color(0xFF414C68),
    error = Color(0xFFFFB4BE),
    onError = Color(0xFF541B29),
    errorContainer = Color(0xFF582D3B),
    onErrorContainer = Color(0xFFFFD9DE),
)

private val nightShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun YourDreamAndroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = nightColors, typography = NightTypography, shapes = nightShapes, content = content)
}
