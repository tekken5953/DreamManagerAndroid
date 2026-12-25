package app.yourdreamandroid.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.yourdreamandroid.R

private val pretendard = FontFamily(Font(R.font.pretendard_regular))
private val defaults = Typography()

internal val NightTypography = Typography(
    displaySmall = defaults.displaySmall.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
    headlineLarge = defaults.headlineLarge.copy(fontFamily = pretendard, fontWeight = FontWeight.Bold),
    headlineMedium = defaults.headlineMedium.copy(fontFamily = pretendard, fontWeight = FontWeight.Bold, lineHeight = 36.sp),
    headlineSmall = defaults.headlineSmall.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold),
    titleLarge = defaults.titleLarge.copy(fontFamily = pretendard, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    titleMedium = defaults.titleMedium.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleSmall = defaults.titleSmall.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = pretendard, lineHeight = 25.sp),
    bodyMedium = defaults.bodyMedium.copy(fontFamily = pretendard, fontSize = 15.sp, lineHeight = 23.sp),
    bodySmall = defaults.bodySmall.copy(fontFamily = pretendard, fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge = defaults.labelLarge.copy(fontFamily = pretendard, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    labelMedium = defaults.labelMedium.copy(fontFamily = pretendard, fontSize = 13.sp),
    labelSmall = defaults.labelSmall.copy(fontFamily = pretendard, fontSize = 12.sp),
)
