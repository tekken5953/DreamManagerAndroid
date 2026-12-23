package app.yourdreamandroid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val nightColors = darkColorScheme(
    primary = Lavender,
    onPrimary = Color(0xFF2C174C),
    secondary = Color(0xFFB6C5F6),
    background = Midnight,
    onBackground = Moonlight,
    surface = Color(0xFF282841),
    onSurface = Moonlight,
    onSurfaceVariant = Color(0xFFCEC9DF),
    outline = Color(0xFF9290B0),
    error = Color(0xFFFFB4BE),
)

@Composable
fun YourDreamAndroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = nightColors, typography = Typography, content = content)
}
