package com.lxzrvi.crescendo.ui.music

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.luminance
import com.lxzrvi.crescendo.ui.detail.rememberHold
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.bleed
import com.lxzrvi.crescendo.ui.detail.large
import kotlin.math.abs

private val Glide = CubicBezierEasing(.22f, 1f, .36f, 1f)
private const val SHUT = 48f
private const val GAP = 10f

/** Suggestions as a strip of tall cards: one is opened wide, the rest stand folded beside it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuggestionGallery(tracks: List<Track>, colors: MusicColors, play: (Track) -> Unit) {
    val list = tracks.take(10)
    if (list.isEmpty()) return
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    val index = chosen.coerceIn(0, list.lastIndex)
    var dragging by remember { mutableStateOf(false) }
    val fill = remember { Animatable(0f) }
    LaunchedEffect(index, dragging, list.size) {
        fill.snapTo(0f)
        if (dragging) return@LaunchedEffect
        fill.animateTo(1f, tween(6500, easing = LinearEasing))
        chosen = (index + 1) % list.size
    }
    val scroll by animateFloatAsState(index.toFloat(), tween(340, easing = Glide), label = "strip")

    Column(Modifier.fillMaxWidth()) {
        ShelfHeader("Suggestions", colors)

        BoxWithConstraints(
            Modifier.bleed().height(342.dp).pointerInput(list.size) {
                var total = 0f
                val tracker = VelocityTracker()
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f; tracker.resetTracking(); dragging = true },
                    onDragCancel = { dragging = false },
                    onDragEnd = {
                        dragging = false
                        val speed = tracker.calculateVelocity().x
                        val far = abs(total)
                        val fast = abs(speed)
                        if (far >= 34.dp.toPx() || fast >= 350.dp.toPx()) {
                            val way = if ((if (total != 0f) total else speed) < 0f) 1 else -1
                            val steps = if (far > 140.dp.toPx() || fast >= 650.dp.toPx()) 2 else 1
                            chosen = (chosen + way * steps).coerceIn(0, list.lastIndex)
                        }
                    },
                ) { change, dx ->
                    change.consume()
                    total += dx
                    tracker.addPosition(change.uptimeMillis, change.position)
                }
            },
        ) {
            val full = maxWidth.value
            val wide = minOf(264f, maxOf(180f, full - 96f))
            /* the first card opens against the left edge, the last against the right, others in the middle */
            val middle = (full - wide) / 2f
            val last = list.lastIndex
            val side = when {
                last == 0 -> 20f
                scroll < 1f -> 20f + (middle - 20f) * scroll.coerceAtLeast(0f)
                scroll > last - 1 -> middle + (full - wide - 20f - middle) * (scroll - (last - 1)).coerceIn(0f, 1f)
                else -> middle
            }
            val open = list.indices.map { i ->
                key(i) { animateFloatAsState(if (i == index) 1f else 0f, tween(340, easing = Glide), label = "card") }
            }
            list.forEachIndexed { i, item ->
                key(item.id) {
                    val shape = RoundedCornerShape(24.dp)
                    val hold = rememberHold(colors.fg.luminance() > .5f)
                    Box(
                        Modifier
                            .layout { measurable, limits ->
                                var before = 0f
                                for (j in 0 until i) before += open[j].value
                                val w = (SHUT + (wide - SHUT) * open[i].value).dp.roundToPx()
                                val x = (side + (i - scroll) * (SHUT + GAP) + (wide - SHUT) * before).dp.roundToPx()
                                val card = measurable.measure(Constraints.fixed(w.coerceAtLeast(0), 330.dp.roundToPx()))
                                layout(limits.maxWidth, limits.maxHeight) { card.place(x, 6.dp.roundToPx()) }
                            }
                            .clip(shape)
                            .background(Color(0xFF18181D))
                            .combinedClickable(onLongClick = { hold.open(item) }) { if (i == index) play(item) else chosen = i }
                            .then(hold.modifier)
                            .drawWithContent {
                                drawContent()
                                val a = open[i].value.coerceIn(0f, 1f)
                                drawRect(Color.Black.copy(.3f * (1f - a)))
                            }
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(Color.White.copy(.30f), Color.White.copy(.08f), Color.White.copy(.24f))),
                                shape,
                            ),
                    ) {
                        AsyncImage(large(item.thumbnail), item.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        /* a blurred copy that fades in towards the foot, under the name */
                        AsyncImage(
                            large(item.thumbnail), null,
                            Modifier.fillMaxSize()
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(Brush.verticalGradient(.55f to Color.Transparent, .88f to Color.Black), blendMode = BlendMode.DstIn)
                                }
                                .blur(18.dp),
                            contentScale = ContentScale.Crop,
                        )
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.55f to Color.Transparent, 1f to Color.Black.copy(.62f))))
                        Column(
                            Modifier.align(Alignment.BottomStart)
                                .wrapContentWidth(Alignment.Start, unbounded = true).width(wide.dp)
                                .graphicsLayer { alpha = ((open[i].value - .4f) / .6f).coerceIn(0f, 1f) }
                                .padding(16.dp)
                        ) {
                            Text(item.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.artist, color = Color.White.copy(.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            list.indices.forEach { i ->
                val wide by animateFloatAsState(if (i == index) 22f else 6f, tween(340, easing = Glide), label = "dot")
                val on = i == index
                Box(
                    Modifier.height(6.dp).width(wide.dp).clip(CircleShape)
                        .background(colors.fg.copy(if (on) .26f else .16f))
                        .drawBehind {
                            if (on) drawRoundRect(colors.fg, size = Size(size.width * fill.value, size.height), cornerRadius = CornerRadius(size.height / 2))
                        },
                )
            }
        }
    }
}
