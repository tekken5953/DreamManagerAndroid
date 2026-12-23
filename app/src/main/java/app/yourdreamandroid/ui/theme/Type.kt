package app.yourdreamandroid.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.yourdreamandroid.R

private val pretendard = FontFamily(Font(R.font.pretendard_regular))
private val defaults = Typography()

val Typography = Typography(
    headlineMedium = defaults.headlineMedium.copy(fontFamily = pretendard, fontWeight = FontWeight.Bold),
    titleLarge = defaults.titleLarge.copy(fontFamily = pretendard, fontWeight = FontWeight.Bold),
    titleMedium = defaults.titleMedium.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = pretendard, lineHeight = 25.sp),
    labelLarge = defaults.labelLarge.copy(fontFamily = pretendard, fontSize = 16.sp),
)
