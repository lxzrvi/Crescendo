package com.lxzrvi.crescendo.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.widget.Part
import com.lxzrvi.crescendo.widget.Studio
import com.lxzrvi.crescendo.widget.WidgetArt
import com.lxzrvi.crescendo.widget.WidgetHub
import com.lxzrvi.crescendo.widget.WidgetStore
import com.lxzrvi.crescendo.widget.WidgetStyle
import kotlin.math.hypot
import kotlinx.coroutines.delay

private val Inks = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFF1F2937, 0xFFD6D4D7, 0xFFFFF7E6, 0xFF3B82F6,
    0xFF8B5CF6, 0xFFEC4899, 0xFFEF4444, 0xFFF59E0B, 0xFF22C55E, 0xFF06B6D4,
)

/** The spinning disc's looks, and the studio where the other widget is put together. */
@Composable
internal fun WidgetSettings(colors: MusicColors) {
    val context = LocalContext.current
    val store = remember { WidgetStore(context) }
    val art by produceState<Bitmap?>(null) {
        value = WidgetHub.picture(context.applicationContext, CRIPlayerManager.state.value.track?.thumbnail ?: store.cover)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DiscCard(colors, store, art)
        StudioCard(colors, store, art)
    }
}

@Composable
private fun AddButton(colors: MusicColors, style: WidgetStyle) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(style.label, color = colors.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            "Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(Color(0xFF2563EB)).clickable {
                if (!WidgetHub.add(context, style)) say(context, "Long-press your home screen and pick Widgets, then Crescendo")
            }.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Hint(colors: MusicColors, text: String) =
    Text(text, color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

@Composable
private fun DiscCard(colors: MusicColors, store: WidgetStore, art: Bitmap?) {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(store.darkDisc) }
    var spin by remember { mutableStateOf(store.spin) }
    var corners by remember { mutableFloatStateOf(store.corners) }
    var paused by remember { mutableStateOf(false) }
    Card(colors) {
        val preview = remember(art, dark, corners, paused) {
            val scene = WidgetHub.scene(context.applicationContext, art, playing = !paused)
            WidgetArt.card(scene, 480, 480, corners, dark, if (paused) 1f else 0f, !paused).asImageBitmap()
        }
        Box(Modifier.fillMaxWidth().padding(12.dp), Alignment.Center) {
            Image(preview, "Spinning disc", Modifier.size(180.dp).clickable { paused = !paused })
        }
        Hint(colors, "Tap the disc to pause: the whole cover comes down. Tap again and it goes up to spin. The left and right edges change the song. Tap the preview to try both looks.")
        Toggle(colors, Ios.Disc, "Spin the disc", spin, "Your home screen turns it, so the app can stay closed") {
            spin = it; store.spin = it; WidgetHub.refresh()
        }
        Toggle(colors, Ios.Moon, "Dark card", dark, null) { dark = it; store.darkDisc = it; WidgetHub.refresh() }
        Slide(colors, "Roundness", corners, 0f..1f, .05f, { "${(it * 100).toInt()}%" }) { corners = it; store.corners = it; WidgetHub.refresh() }
        AddButton(colors, WidgetStyle.Disc)
    }
}

@Composable
private fun StudioCard(colors: MusicColors, store: WidgetStore, art: Bitmap?) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(store.studio) }
    var chosen by remember { mutableStateOf(Part.Cover) }
    var wide by remember { mutableFloatStateOf(340f) }
    var tall by remember { mutableFloatStateOf(84f) }
    var tab by remember { mutableIntStateOf(0) }
    /* saved and sent to the home screen once the finger has rested */
    LaunchedEffect(config) {
        delay(350)
        if (config != store.studio) {
            store.studio = config
            WidgetHub.refresh()
        }
    }
    fun set(next: Studio) { config = next }

    Card(colors) {
        Hint(colors, "Drag anything on the widget to move it. Tap it to change its size or hide it.")
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFF59E0B))))
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val fit = minOf(1f, (maxWidth.value - 8f) / wide)
            val dp = with(density) { 1.dp.toPx() } * fit
            val w = (wide * dp).toInt().coerceAtLeast(1)
            val h = (tall * dp).toInt().coerceAtLeast(1)
            val scene = WidgetHub.scene(context.applicationContext, art)
            val picture = WidgetArt.studio(scene, config, w, h, dp, chosen).asImageBitmap()
            val places by rememberUpdatedState(WidgetArt.places(scene, config, w.toFloat(), h.toFloat(), dp))
            val span by rememberUpdatedState(
                (w - (config.left + config.right + config.padX * 2) * dp).coerceAtLeast(1f) to
                    (h - (config.top + config.bottom + config.padY * 2) * dp).coerceAtLeast(1f),
            )
            fun nearest(x: Float, y: Float) = places.entries
                .minByOrNull { (_, r) -> hypot(x - x.coerceIn(r.left, r.right), y - y.coerceIn(r.top, r.bottom)) }?.key
            Image(
                picture, "Widget preview",
                Modifier.size(with(density) { w.toDp() }, with(density) { h.toDp() })
                    .pointerInput(Unit) { detectTapGestures { at -> nearest(at.x, at.y)?.let { chosen = it } } }
                    .pointerInput(Unit) {
                        detectDragGestures(onDragStart = { at -> nearest(at.x, at.y)?.let { chosen = it } }) { change, moved ->
                            change.consume()
                            val spot = config.spot(chosen)
                            set(
                                config.move(
                                    chosen,
                                    spot.copy(
                                        x = (spot.x + moved.x / span.first).coerceIn(-.05f, 1.05f),
                                        y = (spot.y + moved.y / span.second).coerceIn(-.05f, 1.05f),
                                    ),
                                ),
                            )
                        }
                    },
            )
        }

        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Part.entries.forEach { part ->
                val on = part == chosen
                Text(
                    part.label, color = if (on) Color.White else colors.fg.copy(if (config.spot(part).shown) 1f else .45f),
                    fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).background(if (on) Color(0xFF2563EB) else colors.fill)
                        .clickable { chosen = part }.padding(horizontal = 13.dp, vertical = 7.dp),
                )
            }
        }
        val spot = config.spot(chosen)
        Toggle(colors, null, "Show ${chosen.label.lowercase()}", spot.shown, null) { set(config.move(chosen, spot.copy(shown = it))) }
        Slide(colors, "Its size", spot.size, .5f..2f, .05f, { "${(it * 100).toInt()}%" }) { set(config.move(chosen, config.spot(chosen).copy(size = it))) }

        Segments(colors, listOf("Size", "Space", "Colours", "Background"), tab) { tab = it }
        val dpText: (Float) -> String = { "${it.toInt()} dp" }
        val part: (Float) -> String = { "${(it * 100).toInt()}%" }
        when (tab) {
            0 -> {
                Slide(colors, "Width", wide, 140f..400f, 10f, dpText) { wide = it }
                Slide(colors, "Height", tall, 50f..200f, 2f, dpText) { tall = it }
                Slide(colors, "Card roundness", config.round, 0f..1f, .05f, part) { set(config.copy(round = it)) }
                Slide(colors, "Cover roundness", config.coverRound, 0f..0.5f, .05f, part) { set(config.copy(coverRound = it)) }
                Hint(colors, "Width and height here are for the preview. On the home screen, long-press the widget and drag its edges.")
            }
            1 -> {
                Slide(colors, "Margin top", config.top, 0f..60f, 2f, dpText) { set(config.copy(top = it)) }
                Slide(colors, "Margin bottom", config.bottom, 0f..60f, 2f, dpText) { set(config.copy(bottom = it)) }
                Slide(colors, "Margin left", config.left, 0f..60f, 2f, dpText) { set(config.copy(left = it)) }
                Slide(colors, "Margin right", config.right, 0f..60f, 2f, dpText) { set(config.copy(right = it)) }
                Slide(colors, "Padding sides", config.padX, 0f..40f, 2f, dpText) { set(config.copy(padX = it)) }
                Slide(colors, "Padding top and bottom", config.padY, 0f..40f, 2f, dpText) { set(config.copy(padY = it)) }
            }
            2 -> {
                Colour(colors, "Card", config.card) { set(config.copy(card = it)) }
                Colour(colors, "Text", config.text) { set(config.copy(text = it)) }
                Colour(colors, "Buttons", config.buttons) { set(config.copy(buttons = it)) }
            }
            else -> {
                Segments(colors, listOf("Colour", "Blurred cover"), config.background) { set(config.copy(background = it)) }
                if (config.background == 1) Slide(colors, "Blur", config.blur, 0f..1f, .05f, part) { set(config.copy(blur = it)) }
                Slide(colors, "Card opacity", config.cardAlpha, 0f..1f, .05f, part) { set(config.copy(cardAlpha = it)) }
                Hint(colors, "Only the card turns see-through, never the text or buttons. Android does not let a widget blur the wallpaper behind it, so the blur is of the cover.")
            }
        }
        Line(colors, Ios.Trash, "Start again", click = { set(Studio()) })
        AddButton(colors, WidgetStyle.Studio)
    }
}

/* a row of ready colours, and two sliders for any other */
@Composable
private fun Colour(colors: MusicColors, name: String, value: Int, pick: (Int) -> Unit) {
    val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(value, it) }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var light by remember { mutableFloatStateOf(hsv[2]) }
    fun mix() = pick(android.graphics.Color.HSVToColor(floatArrayOf(hue, .75f, light)))
    Spacer(Modifier.height(6.dp))
    Text(name, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
    Swatches(value, Inks, colors.fg) { pick(it) }
    Slide(colors, "Any colour", hue, 0f..360f, 5f, { "${it.toInt()}°" }) { hue = it; mix() }
    Slide(colors, "Brightness", light, 0f..1f, .05f, { "${(it * 100).toInt()}%" }) { light = it; mix() }
}
