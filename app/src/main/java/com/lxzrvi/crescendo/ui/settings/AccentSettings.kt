package com.lxzrvi.crescendo.ui.settings

import androidx.compose.animation.AnimatedVisibility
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
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private val Choices = listOf(Color(0xFFFF4F6D), Color(0xFF7C6CFF), Color(0xFF23C483))
private val Hues = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

@Composable
fun AccentSettings(colors: MusicColors) {
    val chosen = Accent.argb
    val own = chosen != null && Choices.none { it.toArgb() == chosen }
    var wheel by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface).padding(14.dp),
    ) {
        Text("Accent colour", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(
            Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.clip(CircleShape).background(if (chosen == null) colors.fg else colors.fill)
                    .clickable { Accent.set(null); wheel = false }.padding(horizontal = 14.dp, vertical = 9.dp),
            ) { Text("Cover", color = if (chosen == null) colors.bg else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            Choices.forEach { c ->
                Swatch(SolidColor(c), chosen == c.toArgb(), colors.fg) { Accent.set(c.toArgb()); wheel = false }
            }
            Swatch(Brush.sweepGradient(Hues), own, colors.fg) { wheel = !wheel }
        }
        AnimatedVisibility(wheel) {
            Column(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Wheel(chosen) { Accent.set(it) }
                HexField(chosen, colors)
            }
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

/** Hue around the circle, strength from the middle outwards. */
@Composable
private fun Wheel(chosen: Int?, set: (Int) -> Unit) {
    Canvas(
        Modifier.size(180.dp).pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun at(p: Offset) {
                    val r = min(size.width, size.height) / 2f
                    val x = p.x - size.width / 2f
                    val y = p.y - size.height / 2f
                    val hue = ((atan2(y, x) * 180f / PI.toFloat()) + 360f) % 360f
                    val strength = (sqrt(x * x + y * y) / r).coerceIn(0f, 1f)
                    set(android.graphics.Color.HSVToColor(floatArrayOf(hue, strength, 1f)))
                }
                down.consume()
                at(down.position)
                drag(down.id) { it.consume(); at(it.position) }
            }
        },
    ) {
        val r = size.minDimension / 2
        drawCircle(Brush.sweepGradient(Hues), r)
        drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), center, r), r)
        if (chosen != null) {
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(chosen, hsv)
            val a = hsv[0] * PI.toFloat() / 180f
            val at = Offset(center.x + cos(a) * hsv[1] * r, center.y + sin(a) * hsv[1] * r)
            drawCircle(Color.White, 10.dp.toPx(), at)
            drawCircle(Color(chosen), 7.dp.toPx(), at)
        }
    }
}

@Composable
private fun HexField(chosen: Int?, colors: MusicColors) {
    val current = chosen?.let { "%06X".format(it and 0xFFFFFF) }.orEmpty()
    var text by remember(current) { mutableStateOf(current) }
    Row(
        Modifier.padding(top = 14.dp).clip(CircleShape).background(colors.fill).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("#", color = colors.muted, fontSize = 14.sp)
        BasicTextField(
            text,
            { typed ->
                text = typed.uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                if (text.length == 6) Accent.set((0xFF000000 or text.toLong(16)).toInt())
            },
            singleLine = true, textStyle = TextStyle(color = colors.fg, fontSize = 14.sp),
            cursorBrush = SolidColor(colors.fg), modifier = Modifier.padding(start = 4.dp).width(80.dp),
        )
    }
}
