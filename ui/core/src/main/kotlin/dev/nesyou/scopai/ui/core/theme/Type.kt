package dev.nesyou.scopai.ui.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val EditorialHeadline = TextStyle(
    fontFamily = LibreBaskerville,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-1).sp,
)

private val SansText = TextStyle(
    fontFamily = Inter,
    fontWeight = FontWeight.Normal,
    letterSpacing = 0.sp,
)

val Typography = Typography(
    displayLarge = EditorialHeadline.copy(fontSize = 44.sp, lineHeight = 48.sp),
    displayMedium = EditorialHeadline.copy(fontSize = 40.sp, lineHeight = 44.sp),
    displaySmall = EditorialHeadline.copy(fontSize = 36.sp, lineHeight = 40.sp),
    headlineLarge = EditorialHeadline.copy(fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = EditorialHeadline.copy(fontSize = 28.sp, lineHeight = 34.sp),
    headlineSmall = EditorialHeadline.copy(fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = SansText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = SansText.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = SansText.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = SansText.copy(fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = SansText.copy(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = SansText.copy(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = SansText.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = SansText.copy(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = SansText.copy(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 2.sp,
    ),
)
