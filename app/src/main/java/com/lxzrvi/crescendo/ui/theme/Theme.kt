package com.lxzrvi.crescendo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Crescendo palette
val Night = Color(0xFF0B0B10)
val NightSurface = Color(0xFF14141C)
val Lavender = Color(0xFFC4A7FF)
val Blush = Color(0xFFFF8AD8)
val Mint = Color(0xFF8AF0D0)
val Snow = Color(0xFFF4F2FA)
val Smoke = Color(0xFF9A98A6)

private val DarkColors = darkColorScheme(
    primary = Lavender,
    onPrimary = Night,
    secondary = Blush,
    onSecondary = Night,
    tertiary = Mint,
    background = Night,
    onBackground = Snow,
    surface = NightSurface,
    onSurface = Snow,
    surfaceVariant = Color(0xFF1E1E29),
    onSurfaceVariant = Smoke,
    outline = Color(0xFF2E2E3C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF6A47C9),
    onPrimary = Color.White,
    secondary = Color(0xFFD1409A),
    tertiary = Color(0xFF1C9B78),
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF15131C),
    surface = Color.White,
    onSurface = Color(0xFF15131C),
    surfaceVariant = Color(0xFFECE8F6),
    onSurfaceVariant = Color(0xFF5E5A6C),
    outline = Color(0xFFD8D3E6),
)

@Composable
fun CrescendoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
