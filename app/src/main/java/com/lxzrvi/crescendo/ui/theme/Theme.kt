package com.lxzrvi.crescendo.ui.theme

import android.os.Build
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private val DarkCrescendoColors = darkColorScheme(
    primary = Accent, onPrimary = AmoledBlack, secondary = RedSoft, onSecondary = AmoledBlack,
    background = AmoledBlack, onBackground = TextPrimary, surface = InkBlack, onSurface = TextPrimary,
    surfaceVariant = DarkSecondarySurface, onSurfaceVariant = TextSecondary,
)
private val LightCrescendoColors = lightColorScheme(
    primary = LightAccent, onPrimary = Color.White, secondary = LightAccent, onSecondary = Color.White,
    background = LightBackground, onBackground = LightPrimaryText, surface = LightSurface,
    onSurface = LightPrimaryText, surfaceVariant = LightSecondarySurface, onSurfaceVariant = LightSecondaryText,
)
private val DarkIosColors = darkColorScheme(
    primary = Color(0xFF0A84FF), onPrimary = Color.White, background = Color.Black,
    onBackground = Color.White, surface = Color(0xFF1C1C1E), onSurface = Color.White,
    surfaceVariant = Color(0xFF2C2C2E), onSurfaceVariant = Color(0xFFB8B8BE),
)
private val LightIosColors = lightColorScheme(
    primary = Color(0xFF007AFF), onPrimary = Color.White, background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF1C1C1E), surface = Color.White, onSurface = Color(0xFF1C1C1E),
    surfaceVariant = Color(0xFFE5E5EA), onSurfaceVariant = Color(0xFF636366),
)

private fun shapesFor(style: UiStyle): Shapes = when (style) {
    UiStyle.Crescendo -> Shapes(RoundedCornerShape(8.dp), RoundedCornerShape(12.dp),
        RoundedCornerShape(16.dp), RoundedCornerShape(22.dp), RoundedCornerShape(28.dp))
    UiStyle.MaterialYou -> Shapes(RoundedCornerShape(4.dp), RoundedCornerShape(8.dp),
        RoundedCornerShape(16.dp), RoundedCornerShape(26.dp), RoundedCornerShape(36.dp))
    UiStyle.Ios -> Shapes(RoundedCornerShape(6.dp), RoundedCornerShape(10.dp),
        RoundedCornerShape(13.dp), RoundedCornerShape(18.dp), RoundedCornerShape(24.dp))
}

/** One theme wraps onboarding, every tab, menus, dialogs and the player. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrescendoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color? = null,
    style: UiStyle = UiStyle.Crescendo,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val base = when (style) {
        UiStyle.Crescendo -> if (darkTheme) DarkCrescendoColors else LightCrescendoColors
        UiStyle.Ios -> if (darkTheme) DarkIosColors else LightIosColors
        UiStyle.MaterialYou -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (darkTheme) darkColorScheme() else lightColorScheme()
    }
    // Retain all wallpaper-derived Material You color roles unless the user
    // explicitly chooses an accent. Other styles derive their container roles.
    val effectiveAccent = accent ?: base.primary
    val colors = if (style == UiStyle.MaterialYou && accent == null) base else {
        val muted = lerp(base.surface, effectiveAccent, if (darkTheme) 0.32f else 0.18f)
        val onAccent = if (useDarkTextOnAccent(effectiveAccent.luminance())) Color.Black else Color.White
        base.copy(
            primary = effectiveAccent, onPrimary = onAccent,
            primaryContainer = muted, onPrimaryContainer = base.onSurface,
            secondary = effectiveAccent, onSecondary = onAccent,
            secondaryContainer = muted, onSecondaryContainer = base.onSurface,
            tertiary = effectiveAccent, onTertiary = onAccent,
            tertiaryContainer = muted, onTertiaryContainer = base.onSurface,
            surfaceTint = effectiveAccent,
            surfaceContainerLowest = base.background, surfaceContainerLow = base.surface,
            surfaceContainer = lerp(base.surface, base.onSurface, 0.06f),
            surfaceContainerHigh = lerp(base.surface, base.onSurface, 0.10f),
            surfaceContainerHighest = lerp(base.surface, base.onSurface, 0.14f),
        )
    }
    val smoothIndication = remember(colors.onBackground) { SmoothIndication(colors.onBackground) }
    val typography = if (style == UiStyle.MaterialYou) Typography() else AppTypography
    val defaultText = if (style == UiStyle.MaterialYou) DefaultAppTextStyle.copy(fontFamily = FontFamily.Default)
        else DefaultAppTextStyle
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapesFor(style)) {
        CompositionLocalProvider(
            LocalUiStyle provides style,
            LocalDefaultAccent provides base.primary,
            LocalTextStyle provides defaultText.copy(color = colors.onBackground),
            LocalIndication provides smoothIndication,
            LocalRippleConfiguration provides null,
            content = content,
        )
    }
}
