/*
 * Uses PrismalAGSL v1.0.7, Copyright (c) 2026 Saurav Sajeev.
 * Distributed under the MIT license; see third_party/PrismalAGSL-MIT.txt.
 */
package com.lxzrvi.crescendo.ui.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import com.styropyr0.prismal.components.PrismalGlassBottomTabs

/** Use upstream's actual refractive droplet, sampled tab content and spring motion. */
@Composable
internal fun PrismalNavigationTabs(
    tabs: List<Destination>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: PrismalBackdrop,
    legacyInput: HazeInput.Sources,
    legacyStyle: HazeBlurStyle,
    liveBlur: Boolean,
    isLightTheme: Boolean,
    controlsEnabled: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val useLegacyBlur = liveBlur && !PrismalGlass.supportsBackdropBlur
    val clearDraw: DrawScope.() -> Unit = remember { { } }
    val clearBackdrop = rememberPrismalCanvasSource(clearDraw)
    val hapticsEnabled = LocalMusicHaptics.current
    val selection = rememberUpdatedState(selectedIndex.coerceIn(0, tabs.lastIndex))
    val callback = rememberUpdatedState(onTabSelected)
    // Prismal observes this stable provider while the actual selection changes.
    val selectedProvider = remember { { selection.value } }
    val configuration = LocalConfiguration.current
    // Upstream chooses its surface tint from the system theme. Keep it in sync
    // with Crescendo's explicit Light/Dark setting as well as System mode.
    val prismalConfig = remember(configuration, isLightTheme) {
        Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                if (isLightTheme) Configuration.UI_MODE_NIGHT_NO else Configuration.UI_MODE_NIGHT_YES
        }
    }
    BoxWithConstraints(modifier.blockTouchThrough().graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) }
        .then(if (controlsEnabled) Modifier else Modifier.clearAndSetSemantics { })) {
        val pillHeight = navigationPillHeight(maxWidth.value, tabs.size).dp.coerceAtMost(maxHeight)
        val showLabels = (maxWidth - 8.dp) / tabs.size.toFloat() >= 42.dp &&
            pillHeight >= 40.dp && LocalDensity.current.fontScale <= 1.1f
        // The 48dp wrapper remains a touch barrier while the real glass and
        // liquid thumb are shorter. Keep fallback blur on that same surface.
        if (useLegacyBlur) Box(Modifier.align(Alignment.CenterStart).fillMaxWidth().height(pillHeight)
            .clip(PrismalCapsule())
            .hazeBlur(input = legacyInput, style = legacyStyle, performanceMode = HazePerformanceMode.Performance))
        val foreground = if (isLightTheme) Color.Black else Color.White
        CompositionLocalProvider(LocalConfiguration provides prismalConfig) {
            PrismalGlassBottomTabs(
                selectedTabIndex = selectedProvider,
                onTabSelected = { if (controlsEnabled) callback.value(it.coerceIn(0, tabs.lastIndex)) },
                backdrop = if (useLegacyBlur) clearBackdrop else backdrop,
                tabsCount = tabs.size,
                modifier = Modifier.align(Alignment.CenterStart).fillMaxWidth().height(pillHeight),
                tintDropletContent = true,
                dropletContentTint = MaterialTheme.colorScheme.primary,
                renderWithLowOverhead = true,
                hapticFeedback = controlsEnabled && hapticsEnabled,
            ) {
                tabs.forEachIndexed { index, destination ->
                    PrismalGlassBottomTab(
                        onClick = { if (controlsEnabled) callback.value(index) },
                        modifier = Modifier.semantics {
                            contentDescription = destination.label
                            selected = index == selection.value
                        },
                    ) {
                        Icon(painterResource(destination.icon), contentDescription = null, tint = foreground,
                            modifier = Modifier.size(if (showLabels) 20.dp else 24.dp))
                        if (showLabels) Text(destination.label, color = foreground, maxLines = 1,
                            softWrap = false, overflow = TextOverflow.Clip, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 9.sp,
                                lineHeight = 10.sp, fontWeight = FontWeight.Medium))
                    }
                }
            }
        }
    }
}
