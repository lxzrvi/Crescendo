package com.lxzrvi.crescendo.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** Tabs that live inside the pill. Search is intentionally NOT here – it has its own circle. */
enum class NavTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Library("Library", Icons.Rounded.LibraryMusic),
    Settings("Settings", Icons.Rounded.Settings),
}

object NavBarDefaults {
    val Height: Dp = 68.dp
    val HorizontalMargin: Dp = 20.dp
    val BottomMargin: Dp = 14.dp
    val Gap: Dp = 12.dp

    /** How much bottom padding scrollable content needs so it can scroll above the bar. */
    val ContentBottomInset: Dp = Height + BottomMargin + 12.dp
}

/**
 * Floating, blurred bottom navigation:
 *  - Left: a pill with Home / Library / Settings and a selector pill that
 *          animates on tap and follows your finger when you slide.
 *  - Right: a separate circular Search button.
 *
 * Both surfaces use Haze for a live backdrop blur of whatever is scrolling behind them.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun CrescendoNavBar(
    selectedTab: NavTab,
    onTabSelected: (NavTab) -> Unit,
    searchActive: Boolean,
    onSearchClick: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val glass = HazeMaterials.ultraThin(containerColor = colors.surface)
    val outline = colors.onSurface.copy(alpha = 0.10f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                start = NavBarDefaults.HorizontalMargin,
                end = NavBarDefaults.HorizontalMargin,
                bottom = NavBarDefaults.BottomMargin,
            )
            .height(NavBarDefaults.Height),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ── Pill with tabs ─────────────────────────────────────────────
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = glass) {
                    blurRadius = 28.dp
                    noiseFactor = 0.08f
                }
                .border(BorderStroke(1.dp, outline), CircleShape),
        ) {
            TabPill(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
                dimmed = searchActive,
            )
        }

        Spacer(Modifier.width(NavBarDefaults.Gap))

        // ── Separate Search circle ─────────────────────────────────────
        val searchBg by animateColorAsState(
            targetValue = if (searchActive) colors.primary else Color.Transparent,
            animationSpec = tween(220),
            label = "searchBg",
        )
        val searchTint by animateColorAsState(
            targetValue = if (searchActive) colors.onPrimary else colors.onSurface,
            animationSpec = tween(220),
            label = "searchTint",
        )
        val searchScale by animateFloatAsState(
            targetValue = if (searchActive) 1.06f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
            label = "searchScale",
        )
        Box(
            modifier = Modifier
                .size(NavBarDefaults.Height)
                .scale(searchScale)
                .clip(CircleShape)
                .hazeEffect(state = hazeState, style = glass) {
                    blurRadius = 28.dp
                    noiseFactor = 0.08f
                }
                .background(searchBg)
                .border(BorderStroke(1.dp, outline), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSearchClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = searchTint,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun TabPill(
    selectedTab: NavTab,
    onTabSelected: (NavTab) -> Unit,
    dimmed: Boolean,
) {
    val tabs = NavTab.entries
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentSelected by rememberUpdatedState(selectedTab)
    val currentOnSelected by rememberUpdatedState(onTabSelected)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val innerPad = 6.dp
        val innerPadPx = with(density) { innerPad.toPx() }
        val trackWidthPx = constraints.maxWidth - innerPadPx * 2
        val itemWidthPx = trackWidthPx / tabs.size
        val maxOffsetPx = itemWidthPx * (tabs.size - 1)

        // Selector X position in px, relative to the inner track.
        val selectorX = remember { Animatable(selectedTab.ordinal * itemWidthPx) }
        var dragging by remember { mutableStateOf(false) }

        // Snap/animate to the selected tab whenever it changes from outside (tap, back, etc.)
        LaunchedEffect(selectedTab, itemWidthPx) {
            if (!dragging) {
                selectorX.animateTo(
                    targetValue = selectedTab.ordinal * itemWidthPx,
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                )
            }
        }

        fun nearestIndex(x: Float): Int =
            (x / itemWidthPx).roundToInt().coerceIn(0, tabs.lastIndex)

        val selectorScale by animateFloatAsState(
            targetValue = if (dragging) 1.08f else 1f,
            animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
            label = "selectorScale",
        )
        val selectorAlpha by animateFloatAsState(
            targetValue = if (dimmed) 0.35f else 1f,
            animationSpec = tween(200),
            label = "selectorAlpha",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPad)
                // Tap anywhere on an item → select it
                .pointerInput(itemWidthPx) {
                    detectTapGestures { pos ->
                        val idx = ((pos.x) / itemWidthPx).toInt().coerceIn(0, tabs.lastIndex)
                        currentOnSelected(tabs[idx])
                    }
                }
                // Slide your finger → selector follows, then snaps to nearest tab
                .pointerInput(itemWidthPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragCancel = {
                            dragging = false
                            scope.launch {
                                selectorX.animateTo(currentSelected.ordinal * itemWidthPx)
                            }
                        },
                        onDragEnd = {
                            dragging = false
                            val idx = nearestIndex(selectorX.value)
                            val target = tabs[idx]
                            scope.launch {
                                selectorX.animateTo(
                                    targetValue = idx * itemWidthPx,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
                                )
                            }
                            if (target != currentSelected) currentOnSelected(target)
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val next = (selectorX.value + dragAmount).coerceIn(0f, maxOffsetPx)
                            scope.launch { selectorX.snapTo(next) }
                        },
                    )
                },
        ) {
            // ── Moving selector pill ──
            Box(
                modifier = Modifier
                    .offset { IntOffset(selectorX.value.roundToInt(), 0) }
                    .width(with(density) { itemWidthPx.toDp() })
                    .fillMaxHeight()
                    .scale(selectorScale)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.95f * selectorAlpha),
                                colors.secondary.copy(alpha = 0.85f * selectorAlpha),
                            ),
                        ),
                    ),
            )

            // ── Tab items ──
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    // 1f when the selector is exactly on this item, 0f when a full item away.
                    val proximity = (1f - abs(selectorX.value / itemWidthPx - index)).coerceIn(0f, 1f)
                    val activeTint = if (dimmed) colors.onSurface else colors.onPrimary
                    val inactiveTint = colors.onSurface.copy(alpha = 0.72f)
                    val tint = lerp(inactiveTint, activeTint, proximity)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (proximity > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
