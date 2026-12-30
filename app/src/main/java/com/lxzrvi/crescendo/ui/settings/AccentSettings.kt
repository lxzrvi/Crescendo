package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.ui.detail.DarkMenu
import com.lxzrvi.crescendo.ui.detail.LightMenu
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.Accent
import com.lxzrvi.crescendo.ui.music.MusicColors

private val Choices = listOf(Color(0xFFFF4F6D), Color(0xFF7C6CFF), Color(0xFF23C483))
private val Hues = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

@Composable
fun AccentSettings(colors: MusicColors) {
    val chosen = Accent.argb
    val own = chosen != null && Choices.none { it.toArgb() == chosen }
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.clip(CircleShape).background(if (chosen == null) colors.fg else colors.fill)
                .clickable { Accent.set(null) }.padding(horizontal = 14.dp, vertical = 9.dp),
        ) { Text("Cover", color = if (chosen == null) colors.bg else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Choices.forEach { c ->
            Swatch(SolidColor(c), chosen == c.toArgb(), colors.fg) { Accent.set(c.toArgb()) }
        }
        Swatch(Brush.sweepGradient(Hues), own, colors.fg) { AccentPick.colors = colors }
    }
}

/** The open picker, drawn at the top of the screen so that it can blur the page. */
object AccentPick {
    var colors by mutableStateOf<MusicColors?>(null)
}

@Composable
fun AccentPickerHost() {
    val colors = AccentPick.colors ?: return
    ColorPicker(Accent.argb ?: Choices[0].toArgb(), colors) { picked ->
        if (picked != null) Accent.set(picked)
        AccentPick.colors = null
    }
}

/** A box of its own: a shade square, a hue strip and the hex code. Nothing changes until "Use". */
@Composable
private fun ColorPicker(start: Int, colors: MusicColors, done: (Int?) -> Unit) {
    val first = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(start, it) } }
    var hue by remember { mutableFloatStateOf(first[0]) }
    var sat by remember { mutableFloatStateOf(first[1]) }
    var light by remember { mutableFloatStateOf(first[2]) }
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, light))
    PopMenu(NowPlayingSheet.haze, null, onGone = { done(null) }, colors = if (colors.bg.luminance() < .5f) DarkMenu else LightMenu, wanted = 340.dp) { _ ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            Text("Custom colour", color = colors.fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Canvas(
                Modifier.padding(top = 14.dp).fillMaxWidth().height(200.dp).clip(RoundedCornerShape(18.dp))
                    .touch { x, y -> sat = x; light = 1f - y },
            ) {
                val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
                drawRect(Brush.horizontalGradient(listOf(Color.White, pure)))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val at = Offset(sat * size.width, (1f - light) * size.height)
                drawCircle(Color.White, 11.dp.toPx(), at)
                drawCircle(Color(argb), 8.dp.toPx(), at)
            }
            Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(28.dp).clip(CircleShape).touch { x, _ -> hue = x * 359.9f }) {
                drawRect(Brush.horizontalGradient(Hues))
                /* a slim round-ended mark, not a knob */
                val wide = 6.dp.toPx()
                val tall = size.height - 8.dp.toPx()
                val x = size.height / 2 + hue / 360f * (size.width - size.height)
                drawRoundRect(
                    Color.White, Offset(x - wide / 2, (size.height - tall) / 2),
                    androidx.compose.ui.geometry.Size(wide, tall), androidx.compose.ui.geometry.CornerRadius(wide / 2),
                )
            }
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(argb)))
                HexField(argb, colors) { typed ->
                    val hsv = FloatArray(3)
                    android.graphics.Color.colorToHSV(typed, hsv)
                    hue = hsv[0]; sat = hsv[1]; light = hsv[2]
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Cancel" to false, "Use" to true).forEach { (label, use) ->
                    Box(
                        Modifier.weight(1f).clip(CircleShape).background(if (use) colors.fg else colors.fill)
                            .clickable { done(if (use) argb else null) }.padding(vertical = 12.dp),
                        Alignment.Center,
                    ) { Text(label, color = if (use) colors.bg else colors.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

/** Reports where the finger is as 0..1 across and down, on touch and while dragging. */
@Composable
private fun Modifier.touch(set: (Float, Float) -> Unit): Modifier {
    val apply by rememberUpdatedState(set)
    return pointerInput(Unit) {
        awaitEachGesture {
            fun at(p: Offset) = apply((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
            val down = awaitFirstDown()
            down.consume()
            at(down.position)
            drag(down.id) { it.consume(); at(it.position) }
        }
    }
}

@Composable
private fun Swatch(brush: Brush, on: Boolean, ring: Color, pick: () -> Unit) {
    Box(
        Modifier.size(36.dp).border(2.dp, if (on) ring else Color.Transparent, CircleShape).padding(4.dp)
            .clip(CircleShape).background(brush).clickable(onClick = pick),
    )
}

@Composable
private fun HexField(chosen: Int?, colors: MusicColors, set: (Int) -> Unit) {
    val current = chosen?.let { "%06X".format(it and 0xFFFFFF) }.orEmpty()
    var text by remember(current) { mutableStateOf(current) }
    Row(
        Modifier.padding(start = 12.dp).clip(CircleShape).background(colors.fill).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#", color = colors.muted, fontSize = 14.sp)
        BasicTextField(
            text,
            { typed ->
                text = typed.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                if (text.length == 6) set((0xFF000000 or text.toLong(16)).toInt())
            },
            singleLine = true, textStyle = TextStyle(color = colors.fg, fontSize = 14.sp),
            cursorBrush = SolidColor(colors.fg), modifier = Modifier.padding(start = 4.dp).width(80.dp),
        )
    }
}
