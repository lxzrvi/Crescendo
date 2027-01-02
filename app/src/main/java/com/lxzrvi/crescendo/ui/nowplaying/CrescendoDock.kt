package com.lxzrvi.crescendo.ui.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.SpinningLoader
import com.lxzrvi.crescendo.ui.liquid
import com.lxzrvi.crescendo.ui.liveBlur
import com.styropyr0.prismal.PrismalBackdrop
import kotlinx.coroutines.launch
import kotlin.math.exp

/* The "Crescendo" player's own pieces: its backdrop, tick scrubber and glass controls. */

/** The cover, blurred until only its colours are left, dimmed, darker at the top and foot. */
@Composable
internal fun CrescendoBackdrop(image: ImageBitmap, open: () -> Float, visible: () -> Float) {
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = visible() }.background(Color(0xFF06080C))) {
        Image(
            image, null,
            Modifier.fillMaxSize().graphicsLayer { scaleX = 1.25f; scaleY = 1.25f }.blur(44.dp),
            contentScale = ContentScale.Crop,
        )
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = .38f + .22f * open() }.background(Color.Black))
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0x8506080C), .34f to Color(0x1A06080C),
                    .66f to Color(0x4206080C), 1f to Color(0xEB06080C),
                )
            )
        )
    }
}

/** A round pane of the tab bar's live glass with one glyph in it. */
@Composable
internal fun GlassRound(glyph: Glyph, size: Int, behind: PrismalBackdrop? = null, on: Boolean = false, blur: Dp = 6.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).press(CircleShape, .9f, flash = true, onClick = onClick)
            .liquid(behind, CircleShape, Color.White.copy(if (on) .3f else .12f), blur),
        Alignment.Center,
    ) { Ico(glyph, Color.White, Modifier.size(22.dp)) }
}

/** A button for the top of the player: a live blur and nothing else. */
@Composable
internal fun BlurRound(behind: PrismalBackdrop, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp).press(CircleShape, .9f, flash = true, onClick = onClick)
            .liveBlur(behind, CircleShape, Color.Black.copy(.18f)),
        Alignment.Center,
    ) { content() }
}

/** 48 fine ticks; under the finger they rise into a hill, upwards only. The song seeks when the finger lifts. */
@Composable
private fun TickBar(value: () -> Float, set: (Float) -> Unit, modifier: Modifier) {
    var held by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(set)
    val swell by animateFloatAsState(if (held != null) 1f else 0f, spring(.7f, 380f), label = "swell")
    var last by remember { mutableStateOf(0f) }
    Canvas(
        modifier.height(44.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var at = (down.position.x / size.width).coerceIn(0f, 1f)
                    held = at; last = at
                    var lifted = false
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            at = (change.position.x / size.width).coerceIn(0f, 1f)
                            held = at; last = at
                            change.consume()
                            if (!change.pressed) { lifted = true; break }
                        }
                        if (lifted) seek(at)
                    } finally {
                        held = null
                    }
                }
            }
    ) {
        val count = 48
        val at = (held ?: value()).coerceIn(0f, 1f)
        val wide = 1.5.dp.toPx()
        val step = (size.width - wide) / (count - 1)
        val head = at * (count - 1)
        val focus = (held ?: last) * (count - 1)
        for (i in 0 until count) {
            val far = (i - focus) / 4.2f
            val tall = 12.dp.toPx() + 26.dp.toPx() * swell * exp(-far * far / 2f)
            drawRoundRect(
                Color.White.copy(if (i <= head) .68f else .28f),
                /* every stick stands on one line, so it can only grow upwards */
                Offset(i * step, size.height - 6.dp.toPx() - tall), Size(wide, tall), CornerRadius(wide / 2),
            )
        }
    }
}

/** The glass pill with previous, play / pause and next; it leans after a sideways finger and wobbles on a tap. */
@Composable
private fun TransportPill(model: NowPlayingModel, behind: PrismalBackdrop, blur: Dp, skip: (Int) -> Unit, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val lean = remember { Animatable(0f) }
    val wobble = remember { Animatable(0f) }
    fun tap(action: () -> Unit) {
        action()
        scope.launch { wobble.snapTo(1f); wobble.animateTo(0f, spring(.35f, 500f)) }
    }
    Row(
        modifier.height(50.dp)
            .graphicsLayer {
                translationX = lean.value
                scaleX = 1f + .045f * wobble.value
                scaleY = 1f - .08f * wobble.value
            }
            .pointerInput(Unit) {
                var dx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { scope.launch { lean.animateTo(0f, spring(.4f, 500f)) } },
                    onDragCancel = { scope.launch { lean.animateTo(0f, spring(.4f, 500f)) } },
                ) { change, amount ->
                    change.consume()
                    dx += amount
                    val most = 6.dp.toPx()
                    scope.launch { lean.snapTo((dx * .14f).coerceIn(-most, most)) }
                }
            }
            .liquid(behind, CircleShape, Color.White.copy(.12f), blur),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SkipKey(back = true) { tap { skip(-1) } }
        Box(Modifier.size(48.dp).press(CircleShape, .86f, flash = true) { tap { model.toggle() } }, Alignment.Center) {
            if (model.buffering) SpinningLoader(Color.White, Modifier.size(26.dp))
            else Ico(if (model.playing) PAUSE else PLAY, Color.White, Modifier.size(34.dp))
        }
        SkipKey(back = false) { tap { skip(1) } }
    }
}

/* the same two triangles the other players skip with */
@Composable
private fun SkipKey(back: Boolean, click: () -> Unit) {
    Box(Modifier.size(44.dp).press(CircleShape, .9f, flash = true, onClick = click), Alignment.Center) {
        SkipMark(back)
    }
}

private fun clock(s: Float): String {
    val t = s.toInt().coerceAtLeast(0)
    return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
}

@Composable
internal fun CrescendoDock(model: NowPlayingModel, mode: Sheet, behind: PrismalBackdrop, blur: Dp, skip: (Int) -> Unit, open: (Sheet) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text(clock(model.time), color = Color.White.copy(.72f), fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 5.dp).width(38.dp))
            TickBar({ model.time / model.dur }, { model.seek(it) }, Modifier.weight(1f).padding(horizontal = 8.dp))
            Text(clock(model.dur), color = Color.White.copy(.72f), fontSize = 11.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.padding(bottom = 5.dp).width(38.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassRound(QUOTE, 50, behind, on = mode == Sheet.Lyrics, blur = blur) { open(if (mode == Sheet.Lyrics) Sheet.None else Sheet.Lyrics) }
            TransportPill(model, behind, blur, skip, Modifier.weight(1f))
            GlassRound(LIST, 50, behind, on = mode == Sheet.Queue, blur = blur) { open(if (mode == Sheet.Queue) Sheet.None else Sheet.Queue) }
        }
    }
}
