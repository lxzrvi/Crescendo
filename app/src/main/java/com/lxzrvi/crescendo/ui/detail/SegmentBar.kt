package com.lxzrvi.crescendo.ui.detail

import androidx.compose.ui.graphics.graphicsLayer
import com.lxzrvi.crescendo.data.UiPrefs
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.prismalLens
import com.styropyr0.prismal.effects.vibrancy
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.specular.PrismalSpecular
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.size
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.liquid
import com.styropyr0.prismal.sources.PrismalGlassLayer
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * A segmented control: the glass pill slides, follows a finger and grows while held. It grows in real
 * size, not by scaling, so its ends stay perfectly round.
 */
@Composable
internal fun SegmentBar(
    names: List<String>,
    selected: Int,
    glass: PrismalGlassLayer?,
    track: Color,
    pill: Color,
    pillHeld: Color,
    text: Color,
    select: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var held by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val position = remember { Animatable(selected.toFloat()) }
    val current by rememberUpdatedState(selected)
    val choose by rememberUpdatedState(select)
    val last = names.lastIndex
    LaunchedEffect(selected) { position.animateTo(selected.toFloat(), tween(400, easing = Ease)) }
    val grow by animateFloatAsState(if (held || scrubbing) 1f else 0f, spring(.55f, 500f), label = "grow")

    BoxWithConstraints(
        modifier.fillMaxWidth().height(46.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    held = true
                    try {
                        do { val event = awaitPointerEvent(PointerEventPass.Initial) } while (event.changes.any { it.pressed })
                    } finally {
                        held = false
                    }
                }
            }
    ) {
        val slot: Dp = (maxWidth - 8.dp) / names.size
        val slotPx = with(LocalDensity.current) { slot.toPx() }
        val fill by animateColorAsState(if (scrubbing) pillHeld else pill, tween(320), label = "segment")
        val travel = Modifier.padding(4.dp).width(slot).fillMaxHeight()
                .layout { measurable, constraints ->
                    val wider = (10.dp.toPx() * grow).roundToInt()
                    val taller = (10.dp.toPx() * grow).roundToInt()
                    val placeable = measurable.measure(
                        Constraints.fixed((constraints.maxWidth + wider).coerceAtLeast(0), (constraints.maxHeight + taller).coerceAtLeast(0))
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place((position.value * slotPx).roundToInt() - wider / 2, -taller / 2)
                    }
                }
        /* what the held pill bends: the track and the names, recorded together */
        val seen = rememberPrismalGlassLayer()
        /* the track is its own glass, beside the pill rather than around it, so nothing clips the pill */
        Box(Modifier.fillMaxSize().prismalGlassLayer(seen)) {
        Box(Modifier.fillMaxSize().liquid(glass, CircleShape, track, 14.dp, rim = false))
        Box(travel.liquid(glass, CircleShape, fill, 8.dp, rim = false))
        Row(
            Modifier.fillMaxSize().padding(4.dp)
                .pointerInput(slotPx) { detectTapGestures { choose((it.x / slotPx).toInt().coerceIn(0, last)) } }
                .pointerInput(slotPx) {
                    var x = 0f
                    fun end() {
                        scrubbing = false
                        val nearest = (x / slotPx - .5f).roundToInt().coerceIn(0, last)
                        if (nearest == current) scope.launch { position.animateTo(nearest.toFloat(), spring(.8f, 400f)) }
                        else choose(nearest)
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { x = it.x; scrubbing = true },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                    ) { change, _ ->
                        change.consume()
                        x = change.position.x
                        scope.launch { position.snapTo((x / slotPx - .5f).coerceIn(0f, last.toFloat())) }
                    }
                }
        ) {
            names.forEachIndexed { i, name ->
                val near = (1f - abs(position.value - i)).coerceIn(0f, 1f)
                Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) {
                    Text(
                        name, color = text.copy(text.alpha * (.6f + .4f * near)), fontSize = 12.5.sp,
                        fontWeight = if (near > .5f) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
        }
        /* growing, it turns into a drop of glass over the names, bending them at its edges */
        if (UiPrefs.liquid && grow > .02f) Box(
            travel.graphicsLayer { alpha = grow.coerceIn(0f, 1f) }.drawPrismalGlass(
                backdrop = seen,
                shape = { PrismalCapsule() },
                effects = {
                    val g = grow.coerceIn(0f, 1f)
                    vibrancy()
                    prismalLens(12.dp.toPx() * g, 22.dp.toPx() * g)
                },
                specular = { PrismalSpecular.Default },
                depthShadow = null,
                onDrawSurface = { drawRect(fill.copy(fill.alpha * .25f)) },
            )
        )
    }
}
