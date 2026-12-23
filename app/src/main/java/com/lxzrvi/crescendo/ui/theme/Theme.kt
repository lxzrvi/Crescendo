package com.lxzrvi.crescendo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R

/**
 * Inter, bundled as a single variable font (wght 100–900, opsz 14–32).
 * One Font per weight so FontWeight.* picks the right axis value.
 */
@OptIn(ExperimentalTextApi::class)
val Inter: FontFamily = FontFamily(
    listOf(
        FontWeight.Light, FontWeight.Normal, FontWeight.Medium,
        FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold,
    ).map { w ->
        Font(
            resId = R.font.inter_variable,
            weight = w,
            variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)),
        )
    },
)

private fun Typography.withFamily(f: FontFamily) = Typography(
    displayLarge = displayLarge.copy(fontFamily = f, letterSpacing = (-1.5).sp),
    displayMedium = displayMedium.copy(fontFamily = f, letterSpacing = (-1).sp),
    displaySmall = displaySmall.copy(fontFamily = f, letterSpacing = (-0.8).sp),
    headlineLarge = headlineLarge.copy(fontFamily = f, letterSpacing = (-0.8).sp),
    headlineMedium = headlineMedium.copy(fontFamily = f, letterSpacing = (-0.5).sp),
    headlineSmall = headlineSmall.copy(fontFamily = f, letterSpacing = (-0.3).sp),
    titleLarge = titleLarge.copy(fontFamily = f, letterSpacing = (-0.3).sp),
    titleMedium = titleMedium.copy(fontFamily = f),
    titleSmall = titleSmall.copy(fontFamily = f),
    bodyLarge = bodyLarge.copy(fontFamily = f),
    bodyMedium = bodyMedium.copy(fontFamily = f),
    bodySmall = bodySmall.copy(fontFamily = f),
    labelLarge = labelLarge.copy(fontFamily = f),
    labelMedium = labelMedium.copy(fontFamily = f),
    labelSmall = labelSmall.copy(fontFamily = f),
)

val CrescendoTypography: Typography = Typography().withFamily(Inter)

private val Scheme = darkColorScheme(
    primary = Color(0xFFDF2531),
    onPrimary = Color.White,
    background = Color.Black,
    onBackground = Color(0xFFF4F4F4),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFF4F4F4),
    surfaceVariant = Color(0xFF151515),
    onSurfaceVariant = Color(0xFFABABAB),
    outline = Color(0xFF292929),
)

/** App-wide theme: Inter everywhere (every material3 Text inherits it) + pitch-black surfaces. */
@Composable
fun CrescendoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Scheme,
        typography = CrescendoTypography,
        content = content,
    )
}

/** Base text style for non-material text (BasicTextField etc.). */
val InterText: TextStyle = TextStyle(fontFamily = Inter)
