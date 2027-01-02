package com.lxzrvi.crescendo.ui.music

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.bleed
import com.lxzrvi.crescendo.ui.detail.large
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import com.lxzrvi.crescendo.ui.detail.rememberHold
import com.lxzrvi.crescendo.ui.detail.SongZoom
import com.lxzrvi.crescendo.ui.detail.Hold
import androidx.compose.ui.graphics.luminance
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import kotlin.math.roundToInt

private val Settle = CubicBezierEasing(.22f, 1f, .36f, 1f)

/* the cards stretch and bend as they reach the screen's edges */
private const val LENS = """
uniform shader content;
uniform float2 size;
uniform float speed;
half4 main(float2 p) {
    float2 q = p / size * 2.0 - 1.0;
    float a = abs(q.x);
    float e = clamp((a - 0.68) / 0.32, 0.0, 1.0);
    float k = 1.0 + 0.13 * pow(e, 2.2) * (1.0 + speed * 0.15);
    float v = q.y / k;
    float bend = (0.09 * sin(3.14159 * e) - 0.1 * e * e * e) * (1.0 - 0.55 * v * v);
    float x = sign(q.x) * (a + bend);
    return content.eval((float2(x, v) + 1.0) * 0.5 * size);
}
"""

/**
 * Suggestions as an endless, self-turning row of covers with curved edges. A tap plays the middle one,
 * a tap beside it turns to that side, and holding the middle one lifts it into the song menu.
 */
@Composable
fun CurvedSuggestions(tracks: List<Track>, colors: MusicColors, play: (Track) -> Unit) {
    val list = tracks.take(10)
    if (list.isEmpty()) return
    val pos = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val z by animateFloatAsState(if (held) 1f else 0f, tween(380, easing = Settle), label = "held")
    fun slot(n: Int) = list[Math.floorMod(n, list.size)]
    fun turn(to: Float) = scope.launch { pos.animateTo(to, tween(620, easing = Settle)) }

    fun turnSoft(to: Float) = scope.launch { pos.animateTo(to, tween(420, easing = Settle)) }

    /* each card can be lifted into the song menu; the card settles back when that closes */
    val holds = remember { HashMap<Int, Hold>() }
    LaunchedEffect(Unit) { snapshotFlow { SongZoom.request != null }.collect { open -> if (!open) held = false } }

    LaunchedEffect(held, dragging, NowPlayingSheet.open) {
        if (held || dragging || NowPlayingSheet.open) return@LaunchedEffect
        while (true) {
            delay(2200)
            pos.animateTo(pos.value.roundToInt() + 1f, tween(620, easing = Settle))
        }
    }

    Column(Modifier.fillMaxWidth()) {
        ShelfHeader("Suggestions", colors)
        BoxWithConstraints(Modifier.bleed().fillMaxWidth(), contentAlignment = Alignment.Center) {
            val stage = if (maxWidth > 520.dp) 520.dp else maxWidth
            val px = with(LocalDensity.current) { stage.toPx() }
            val cardW = stage * .485f
            /* chosen in Settings */
            val cardH = stage * .858f * Options.float("curveHeight", 1f)
            val tall = cardH + stage * .182f
            val step = px * .505f
            val corner = RoundedCornerShape(stage * .03f)
            val middle by remember { derivedStateOf { pos.value.roundToInt() } }
            val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(LENS) else null }

            Box(
                Modifier.size(stage, tall)
                    .pointerInput(list, step) {
                        detectTapGestures(
                            /* only the middle card lifts into the song menu */
                            onLongPress = { at ->
                                val near = pos.value.roundToInt()
                                if (abs(at.x - size.width / 2f) <= cardW.toPx() / 2f) {
                                    held = true
                                    holds[near]?.open(slot(near))
                                }
                            },
                            onTap = { at ->
                                val near = pos.value.roundToInt()
                                val half = cardW.toPx() / 2f
                                when {
                                    held -> held = false
                                    at.x < size.width / 2f - half -> turn(near - 1f)
                                    at.x > size.width / 2f + half -> turn(near + 1f)
                                    else -> play(slot(near))
                                }
                                Unit
                            },
                        )
                    }
                    .pointerInput(list, step) {
                        var start = 0f
                        var total = 0f
                        val tracker = VelocityTracker()
                        fun end() {
                            val fling = (tracker.calculateVelocity().x / step * .18f).coerceIn(-.6f, .6f)
                            val to = (pos.value - fling).roundToInt().toFloat()
                            dragging = false
                            turnSoft(to)
                        }
                        detectHorizontalDragGestures(
                            onDragStart = { held = false; dragging = true; start = pos.value; total = 0f; tracker.resetTracking() },
                            onDragEnd = { end() },
                            onDragCancel = { end() },
                        ) { change, dx ->
                            change.consume()
                            total += dx
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val to = start - total / step
                            scope.launch { pos.snapTo(to) }
                        }
                    },
                Alignment.Center,
            ) {
                Box(
                    Modifier.size(stage, tall).graphicsLayer {
                        if (Build.VERSION.SDK_INT >= 33 && shader != null) {
                            shader.setFloatUniform("size", size.width, size.height)
                            shader.setFloatUniform("speed", (abs(pos.value - pos.value.roundToInt()) * 2f).coerceAtMost(1f))
                            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
                            clip = true
                        }
                    },
                    Alignment.Center,
                ) {
                    for (n in middle - 2..middle + 2) key(n) {
                        val track = slot(n)
                        val hold = rememberHold(colors.fg.luminance() > .5f, stage * .03f)
                        SideEffect { holds[n] = hold }
                        DisposableEffect(Unit) { onDispose { holds.remove(n) } }
                        AsyncImage(
                            large(track.thumbnail), track.title,
                            Modifier.size(cardW, cardH)
                                .graphicsLayer {
                                    translationX = (n - pos.value) * step
                                    val grow = if (n == pos.value.roundToInt()) 1f + .07f * z else 1f
                                    scaleX = grow
                                    scaleY = grow
                                }
                                .then(hold.modifier)
                                .clip(corner).background(Color(0xFF26262C)),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                val track = slot(middle)
                /* the name inverts whatever cover lies under it */
                Column(
                    Modifier.size(cardW * 1.5f, stage * .34f)
                        .drawWithContent {
                            drawIntoCanvas {
                                it.saveLayer(Rect(Offset.Zero, size), Paint().apply { blendMode = BlendMode.Difference })
                                drawContent()
                                it.restore()
                            }
                        }
                        .graphicsLayer {
                            val off = abs(pos.value - pos.value.roundToInt())
                            alpha = (1f - off * 2f).coerceAtLeast(0f) * (1f - z * 1.05f).coerceAtLeast(0f)
                            scaleX = 1f + .22f * z
                            scaleY = 1f - .12f * z
                            if (Build.VERSION.SDK_INT >= 31 && z > .01f) {
                                val r = 16.dp.toPx() * z
                                renderEffect = BlurEffect(r, r, TileMode.Decal)
                            }
                        }
                        .padding(horizontal = 8.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val big = with(LocalDensity.current) { (stage * .078f).toSp() }
                    val small = with(LocalDensity.current) { (stage * .039f).toSp() }
                    Text(
                        track.title, color = Color.White, fontSize = big, lineHeight = big * 1.2f, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        track.artist, color = Color.White, fontSize = small, textAlign = TextAlign.Center,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
