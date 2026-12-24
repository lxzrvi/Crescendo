package com.lxzrvi.crescendo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

private const val ICON = "M830.5 701.5A135.5 135.5 0 1 1 966 837A163.5 163.5 0 1 0 1129.5 1000.5" +
    "A135.5 135.5 0 1 1 1265 1136A163.5 163.5 0 0 0 1101.5 1299.5A135.5 135.5 0 0 1 830.5 1299.5" +
    "A163.5 163.5 0 0 0 667 1136A135.5 135.5 0 0 1 667 865A163.5 163.5 0 0 0 830.5 701.5Z"

private const val THRESHOLD = 76f
private const val MAX_PULL = 132f
private val Ease = CubicBezierEasing(.22f, 1f, .36f, 1f)

/** The four-lobed Crescendo mark. */
@Composable
fun Loader(color: Color, modifier: Modifier = Modifier.size(58.dp)) {
    val path = remember { PathParser().parsePathString(ICON).toPath() }
    Canvas(modifier) {
        scale(size.minDimension / 940f, pivot = Offset.Zero) {
            translate(-496f, -530.5f) { drawPath(path, color) }
        }
    }
}

/** [Loader] turning once every 450 ms. */
@Composable
fun SpinningLoader(color: Color, modifier: Modifier = Modifier.size(58.dp)) {
    val angle by rememberInfiniteTransition(label = "loader").animateFloat(
        0f, 360f, infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Restart), label = "angle"
    )
    Loader(color, modifier.graphicsLayer { rotationZ = angle })
}

/**
 * Pull to reload: the mark turns with the finger and, on release, keeps spinning from that same angle
 * until [onRefresh] returns (at least 850 ms).
 */
@Composable
fun PullReload(color: Color, onRefresh: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    var pull by remember { mutableFloatStateOf(0f) } // dp
    var refreshing by remember { mutableStateOf(false) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val latest by rememberUpdatedState(onRefresh)

    suspend fun settle(to: Float) = animate(pull, to, animationSpec = tween(320, easing = Ease)) { v, _ -> pull = v }

    fun release() {
        if (pull < THRESHOLD) {
            scope.launch { settle(0f) }
            return
        }
        refreshing = true
        scope.launch {
            spin.snapTo(pull * .65f)
            val turning = launch { while (true) spin.animateTo(spin.value + 360f, tween(450, easing = LinearEasing)) }
            launch { settle(THRESHOLD) }
            joinAll(launch { delay(850) }, launch { runCatching { latest() } })
            turning.cancel()
            settle(0f)
            refreshing = false
        }
    }

    val connection = remember(density) {
        object : NestedScrollConnection {
            var raw = 0f
            fun drag(dy: Float) {
                raw = (raw + dy / density).coerceIn(0f, MAX_PULL / .62f)
                pull = raw * .62f
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || refreshing || pull <= 0f || available.y >= 0f) return Offset.Zero
                drag(available.y)
                return Offset(0f, available.y)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || refreshing || available.y <= 0f) return Offset.Zero
                drag(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                raw = 0f
                if (refreshing || pull <= 0f) return Velocity.Zero
                release()
                return available
            }
        }
    }

    Box(modifier.nestedScroll(connection)) {
        Box(Modifier.fillMaxSize().graphicsLayer { translationY = (pull * .55f).dp.toPx() }) { content() }
        Box(
            Modifier.align(Alignment.TopCenter)
                .graphicsLayer {
                    translationY = (pull - 46f).dp.toPx()
                    alpha = if (pull > 2f) .3f + .7f * (pull / THRESHOLD).coerceAtMost(1f) else 0f
                }
                .padding(top = 20.dp)
        ) {
            Loader(color, Modifier.size(46.dp).graphicsLayer { rotationZ = if (refreshing) spin.value else pull * .65f })
        }
    }
}
