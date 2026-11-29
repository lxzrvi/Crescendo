/*
 * Uses PrismalAGSL v1.0.7, Copyright (c) 2026 Saurav Sajeev.
 * Distributed under the MIT license; see third_party/PrismalAGSL-MIT.txt.
 */
package com.lxzrvi.crescendo.ui.home

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.effects.prismalLens
import com.styropyr0.prismal.shapes.PrismalCapsule
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Prismal's glass capsule and draggable selection droplet, with one interactive
 * row above a purely decorative droplet. Taps never land on a hidden duplicate
 * row or a moving glass layer; drags are captured only after horizontal slop.
 */
@Composable
internal fun PrismalNavigationTabs(
    tabs: List<Destination>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    backdrop: PrismalBackdrop,
    isLightTheme: Boolean,
    controlsEnabled: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val selectedNow by rememberUpdatedState(selectedIndex.coerceIn(0, tabs.lastIndex))
    val selectNow by rememberUpdatedState(onTabSelected)
    val indicator = remember { Animatable(selectedIndex.coerceIn(0, tabs.lastIndex).toFloat()) }
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val pressedScale by animateFloatAsState(
        if (pressed) 1.12f else 1f,
        spring(dampingRatio = 0.78f, stiffness = 500f), label = "navigationDropletPress",
    )
    val visualIndex = (dragPosition ?: indicator.value).coerceIn(0f, tabs.lastIndex.toFloat())
    val highlighted = visualIndex.roundToInt().coerceIn(0, tabs.lastIndex)
    val view = LocalView.current
    var lastHighlight by remember { mutableIntStateOf(highlighted) }
    LaunchedEffect(highlighted) {
        if (lastHighlight != highlighted) {
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                    HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK,
            )
            lastHighlight = highlighted
        }
    }
    LaunchedEffect(selectedIndex) {
        if (dragPosition == null) indicator.animateTo(selectedNow.toFloat(),
            spring(dampingRatio = 0.82f, stiffness = 470f))
    }
    fun finishDrag(commit: Boolean) {
        val released = dragPosition ?: return
        val destination = if (commit) released.roundToInt().coerceIn(0, tabs.lastIndex) else selectedNow
        pressed = false
        settleJob?.cancel()
        settleJob = scope.launch {
            // Transfer ownership without jumping from the finger back to the old tab.
            indicator.snapTo(released)
            dragPosition = null
            if (commit && destination != selectedNow) selectNow(destination)
            indicator.animateTo(destination.toFloat(), spring(dampingRatio = 0.82f, stiffness = 470f))
        }
    }

    val foreground = if (isLightTheme) Color.Black else Color.White
    val accent = MaterialTheme.colorScheme.primary
    val baseTint = if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.40f)
        else Color(0xFF121212).copy(alpha = 0.40f)
    val dropletTint = if (isLightTheme) Color.Black.copy(alpha = 0.10f)
        else Color.White.copy(alpha = 0.12f)

    BoxWithConstraints(
        modifier = modifier.blockTouchThrough().graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) },
        contentAlignment = Alignment.CenterStart,
    ) {
        val tabWidth = ((maxWidth - 8.dp) / tabs.size.toFloat()).coerceAtLeast(1.dp)
        val tabWidthPx = with(density) { tabWidth.toPx() }.coerceAtLeast(1f)
        val insetPx = with(density) { 4.dp.toPx() }
        val showLabels = tabWidth >= 42.dp
        Box(Modifier.fillMaxSize().pointerInput(controlsEnabled, tabWidthPx, rtl) {
            if (controlsEnabled) detectHorizontalDragGestures(
                onDragStart = { position ->
                    settleJob?.cancel()
                    val logicalX = if (rtl) size.width - position.x else position.x
                    dragPosition = ((logicalX - insetPx) / tabWidthPx - 0.5f)
                        .coerceIn(0f, tabs.lastIndex.toFloat())
                    pressed = true
                },
                onHorizontalDrag = { change, amount ->
                    val delta = amount / tabWidthPx * if (rtl) -1f else 1f
                    dragPosition = ((dragPosition ?: indicator.value) + delta)
                        .coerceIn(0f, tabs.lastIndex.toFloat())
                    change.consume()
                },
                onDragEnd = { finishDrag(true) },
                onDragCancel = { finishDrag(false) },
            )
        }) {
            // The same Prismal backdrop sampling and capsule material as upstream.
            Box(Modifier.matchParentSize().drawPrismalGlass(
                backdrop = backdrop,
                shape = { PrismalCapsule() },
                effects = {
                    applyPrismalGlassEffects(density, false, 0.5f,
                        with(density) { 4.dp.toPx() }, with(density) { 16.dp.toPx() },
                        with(density) { 28.dp.toPx() })
                },
                onDrawSurface = { drawRect(baseTint) },
            ))
            Box(Modifier.align(Alignment.CenterStart).offset(x = 4.dp + tabWidth * visualIndex)
                .width(tabWidth).height(48.dp).graphicsLayer {
                    scaleX = pressedScale
                    scaleY = pressedScale
                }.drawPrismalGlass(
                    backdrop = backdrop,
                    shape = { PrismalCapsule() },
                    effects = {
                        val press = ((pressedScale - 1f) / 0.12f).coerceIn(0f, 1f)
                        prismalLens(refractionHeight = with(density) { 12.dp.toPx() } * press,
                            refractionAmount = with(density) { 12.dp.toPx() } * press,
                            depthEffect = true, chromaticAberration = 0.25f)
                    },
                    onDrawSurface = { drawRect(dropletTint) },
                ))
            Row(Modifier.fillMaxSize().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { index, destination ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clip(PrismalCapsule())
                            .clickable(enabled = controlsEnabled, role = Role.Tab) { selectNow(index) }
                            .semantics {
                                contentDescription = destination.label
                                selected = index == selectedIndex
                                if (!controlsEnabled) disabled()
                            },
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val tint = if (index == highlighted) accent else foreground
                        Icon(painterResource(destination.icon), contentDescription = null,
                            modifier = Modifier.size(25.dp), tint = tint)
                        if (showLabels) Text(destination.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium),
                            color = tint, textAlign = TextAlign.Center, maxLines = 1,
                            softWrap = false, overflow = TextOverflow.Clip)
                    }
                }
            }
        }
    }
}
