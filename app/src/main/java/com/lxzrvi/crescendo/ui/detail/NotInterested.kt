package com.lxzrvi.crescendo.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.Reque
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/** The card being thrown away, and the few seconds in which that can still be taken back. */
internal object Dismissal {
    class Item(val id: String, val kind: String, val image: ImageBitmap, val bounds: Rect)

    var item by mutableStateOf<Item?>(null)
        private set

    fun throwAway(id: String, kind: String, image: ImageBitmap, bounds: Rect) {
        Reque.block(id)
        item = Item(id, kind, image, bounds)
    }

    fun undo() {
        item?.let { Reque.unblock(it.id) }
        item = null
    }

    fun done() { item = null }
}

/** The card breaks into pieces where it stood; a bar below counts down to make it final. */
@Composable
internal fun DismissalHost(haze: HazeState) {
    val current = Dismissal.item
    var last by remember { mutableStateOf(current) }
    if (current != null) last = current
    var overlay by remember { mutableStateOf(Offset.Zero) }
    Box(Modifier.fillMaxSize().onGloballyPositioned { overlay = it.positionInRoot() }) {
        if (current != null) key(current) {
            val burst = remember { Animatable(0f) }
            LaunchedEffect(Unit) { burst.animateTo(1f, tween(750, easing = LinearEasing)) }
            Canvas(Modifier.fillMaxSize()) { shatter(current.image, current.bounds.translate(-overlay), burst.value) }
        }
        AnimatedVisibility(
            current != null, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(300)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(160)),
        ) {
            val shown = last ?: return@AnimatedVisibility
            val left = remember(shown) { Animatable(1f) }
            LaunchedEffect(shown) {
                left.animateTo(0f, tween(6000, easing = LinearEasing))
                Dismissal.done()
            }
            val shape = RoundedCornerShape(22.dp)
            Column(
                Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(start = 14.dp, end = 14.dp, bottom = 96.dp)
                    .fillMaxWidth().frost(haze, shape, Color(0xFF17171B).copy(.82f)),
            ) {
                Row(Modifier.padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "This ${shown.kind} will not be shown to you again, but you can still find it through search.",
                        color = Color.White, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f).padding(end = 10.dp),
                    )
                    Box(
                        Modifier.clip(CircleShape).background(Color.White).clickable { Dismissal.undo() }.padding(horizontal = 16.dp, vertical = 9.dp),
                    ) { Text("Undo", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
                Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                    drawRect(Color.White.copy(.8f), size = size.copy(width = size.width * left.value))
                }
            }
        }
    }
}

private const val ACROSS = 6
private const val DOWN = 5

private fun androidx.compose.ui.graphics.drawscope.DrawScope.shatter(image: ImageBitmap, at: Rect, t: Float) {
    if (t >= 1f) return
    val w = at.width / ACROSS
    val h = at.height / DOWN
    val sw = image.width / ACROSS
    val sh = image.height / DOWN
    if (sw <= 0 || sh <= 0) return
    for (row in 0 until DOWN) for (col in 0 until ACROSS) {
        val seed = ((row * 31 + col * 17) % 23) / 23f
        val outX = (col - (ACROSS - 1) / 2f) * w * (1.1f + seed)
        /* thrown up a little, then pulled down */
        val outY = (row - (DOWN - 1) / 2f) * h * seed - h * 2f * (1f - seed)
        val x = at.left + col * w + outX * t
        val y = at.top + row * h + outY * t + size.height * .22f * t * t
        rotate((seed - .5f) * 260f * t, Offset(x + w / 2, y + h / 2)) {
            drawImage(
                image, IntOffset(col * sw, row * sh), IntSize(sw, sh),
                IntOffset(x.roundToInt(), y.roundToInt()), IntSize((w * (1f - .5f * t)).roundToInt() + 1, (h * (1f - .5f * t)).roundToInt() + 1),
                alpha = 1f - t * t,
            )
        }
    }
}
