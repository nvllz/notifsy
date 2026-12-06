package com.nvllz.notifsy.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.nvllz.notifsy.R

val Chivo = FontFamily(
    Font(R.font.chivo_extralight, FontWeight.Light),
    Font(R.font.chivo_light, FontWeight.Normal),
    Font(R.font.chivo_regular, FontWeight.SemiBold),
    Font(R.font.chivo_medium, FontWeight.Bold),
)

private fun TextStyle.chivo() = copy(fontFamily = Chivo)

val NotifsyTypography = Typography().let { t ->
    t.copy(
        displayLarge = t.displayLarge.chivo(),
        displayMedium = t.displayMedium.chivo(),
        displaySmall = t.displaySmall.chivo(),
        headlineLarge = t.headlineLarge.chivo(),
        headlineMedium = t.headlineMedium.chivo(),
        headlineSmall = t.headlineSmall.chivo(),
        titleLarge = t.titleLarge.chivo(),
        titleMedium = t.titleMedium.chivo(),
        titleSmall = t.titleSmall.chivo(),
        bodyLarge = t.bodyLarge.chivo(),
        bodyMedium = t.bodyMedium.chivo(),
        bodySmall = t.bodySmall.chivo(),
        labelLarge = t.labelLarge.chivo(),
        labelMedium = t.labelMedium.chivo(),
        labelSmall = t.labelSmall.chivo(),
    )
}
