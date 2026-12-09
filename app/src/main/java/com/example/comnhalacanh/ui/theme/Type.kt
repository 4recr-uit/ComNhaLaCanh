package com.example.comnhalacanh.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.comnhalacanh.R

val BeVietnamPro = FontFamily(
    Font(R.font.be_vietnam_pro_regular, FontWeight.Normal),
    Font(R.font.be_vietnam_pro_medium, FontWeight.Medium),
    Font(R.font.be_vietnam_pro_semibold, FontWeight.SemiBold),
    Font(R.font.be_vietnam_pro_bold, FontWeight.Bold),
)

// Static Lora instances, internally renamed to respect its Reserved Font Name.
val EditorialFont = FontFamily(
    Font(R.font.editorial_medium, FontWeight.Medium),
    Font(R.font.editorial_semibold, FontWeight.SemiBold),
)

private fun interfaceStyle(size: Int, height: Int, weight: FontWeight) = TextStyle(
    fontFamily = BeVietnamPro, fontWeight = weight,
    fontSize = size.sp, lineHeight = height.sp, letterSpacing = 0.sp,
)

val EditorialHeading = TextStyle(
    fontFamily = EditorialFont, fontWeight = FontWeight.SemiBold,
    fontSize = 30.sp, lineHeight = 39.sp, letterSpacing = (-0.5).sp,
)

val Typography = Typography(
    displayLarge = EditorialHeading.copy(fontSize = 40.sp, lineHeight = 50.sp),
    displayMedium = EditorialHeading.copy(fontSize = 36.sp, lineHeight = 46.sp),
    displaySmall = EditorialHeading.copy(fontSize = 32.sp, lineHeight = 42.sp),
    headlineLarge = EditorialHeading,
    headlineMedium = EditorialHeading.copy(fontSize = 26.sp, lineHeight = 35.sp),
    headlineSmall = EditorialHeading.copy(fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = interfaceStyle(24, 32, FontWeight.SemiBold),
    titleMedium = interfaceStyle(20, 28, FontWeight.SemiBold),
    titleSmall = interfaceStyle(18, 26, FontWeight.SemiBold),
    bodyLarge = interfaceStyle(16, 24, FontWeight.Normal),
    bodyMedium = interfaceStyle(14, 22, FontWeight.Normal),
    bodySmall = interfaceStyle(12, 18, FontWeight.Normal),
    labelLarge = interfaceStyle(16, 24, FontWeight.SemiBold),
    labelMedium = interfaceStyle(14, 20, FontWeight.SemiBold),
    labelSmall = interfaceStyle(12, 18, FontWeight.Medium),
)
