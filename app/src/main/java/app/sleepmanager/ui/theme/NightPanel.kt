package app.sleepmanager.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.font.FontWeight
import app.sleepmanager.R

@Composable
internal fun NightHeading(
    title: String,
    @DrawableRes icon: Int = R.drawable.ic_night,
    onBack: (() -> Unit)? = null,
    backEnabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    Surface(color = Color(0xFF11162C), contentColor = Color(0xFFF1F5F9)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, enabled = backEnabled, modifier = Modifier.size(48.dp)) {
                        Box(Modifier.size(40.dp).background(Color(0xFF21273F), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.history_back),
                                modifier = Modifier.size(20.dp), tint = Color(0xFFF1F5F9).copy(alpha = if (backEnabled) 1f else 0.38f))
                        }
                    }
                } else {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Surface(modifier = Modifier.size(40.dp), shape = CircleShape, color = Color(0xFF21273F)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold))
                trailing?.invoke()
            }
            HorizontalDivider(color = Color(0xFF383F5C).copy(alpha = 0.6f))
        }
    }
}

@Composable
internal fun ColumnScope.NightScrollContent(
    spacing: Dp = 12.dp,
    horizontalPadding: Dp = 20.dp,
    verticalAlignment: Alignment.Vertical = Alignment.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(spacing, verticalAlignment),
        content = content,
    )
}

@Composable
internal fun NightPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
