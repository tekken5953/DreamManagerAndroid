package app.yourdreamandroid.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.unit.dp

@Composable
internal fun NightHeading(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Canvas(Modifier.size(48.dp)) {
            val unit = size.width / 48f
            val moon = Path().apply { addOval(Rect(3 * unit, 9 * unit, 36 * unit, 42 * unit)) }
            val shadow = Path().apply { addOval(Rect(12 * unit, 3 * unit, 43 * unit, 33 * unit)) }
            drawPath(Path.combine(PathOperation.Difference, moon, shadow), Lavender)
            drawCircle(Moonlight, 1.7f * unit, Offset(37 * unit, 9 * unit))
            drawCircle(Lavender, unit, Offset(44 * unit, 21 * unit))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
internal fun NightPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
