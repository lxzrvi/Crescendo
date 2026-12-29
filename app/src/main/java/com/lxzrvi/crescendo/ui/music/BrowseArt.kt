package com.lxzrvi.crescendo.ui.music

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

/** A browse topic and the graffiti sprayed on its card, drawn in a 24 x 24 box. */
data class Topic(val name: String, val tone: Color, val tag: String)

private const val HEART = "M12 20C6 16 3 12.5 3 9a4.5 4.5 0 0 1 9-1.5A4.5 4.5 0 0 1 21 9c0 3.5-3 7-9 11z"
private const val MIC = "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0zM6 11a6 6 0 0 0 12 0M12 17v4M8 21h8"
private const val NOTE = "M9 18a3 2.5 0 1 1-6 0a3 2.5 0 1 1 6 0zM9 18V5l11-2v13M20 16a3 2.5 0 1 1-6 0a3 2.5 0 1 1 6 0zM9 9l11-2"
private const val DRUM = "M4 9c0-1.7 3.6-3 8-3s8 1.3 8 3-3.600 3-8 3-8-1.3-8-3zM4 9v8c0 1.7 3.6 3 8 3s8-1.3 8-3V9M7 12l3 8M14 12l3 7M3 2l7 6M21 2l-7 6"
private const val BOLT = "M13 2L4 14h6l-1 8 10-13h-7z"
private const val STAR = "M12 2l3 6.5 7 .8-5.2 4.8 1.4 7L12 17.500 5.800 21l1.4-7L2 9.300l7-.8z"
private const val DISCO = "M12 8a7 7 0 1 0 .1 0zM12 2v6M5.500 12h13M5.500 18h13M12 8c-4 4-4 10 0 14M12 8c4 4 4 10 0 14M3 5l2 2M21 5l-2 2"
private const val CASSETTE = "M3 5h18v14H3zM8 10a2 2 0 1 0 .1 0zM16 10a2 2 0 1 0 .1 0zM8 10h8M7 19l2-4h6l2 4"
private const val RAIN = "M7 14a4 4 0 0 1-.5-8 5.500 5.500 0 0 1 10.500-1 4.500 4.500 0 0 1 0 9zM8 17l-1 3M13 17l-1 4M18 17l-1 3"
private const val DUMBBELL = "M3 9v6M6 6v12M6 12h12M18 6v12M21 9v6"
private const val VINYL = "M12 3a9 9 0 1 0 .1 0zM12 7a5 5 0 1 0 .1 0zM12 11a1 1 0 1 0 .1 0zM19 3l3 6-4 5"
private const val DIYA = "M3 13h18c-1 5-5 7-9 7s-8-2-9-7zM12 3c3 3 3 6 0 8-3-2-3-5 0-8zM7 22h10"
private const val CROWN = "M3 18L2 7l6 4 4-7 4 7 6-4-1 11zM4 21h16"
private const val GUITAR = "M14 10l7-7M18 3l3 3M10 9c2-1 5 1 5 4-2 0-2 2-2 3 0 3-3 5-6 5s-5-3-5-5 2-5 5-5c1 0 2 0 3-2zM8 15a1.5 1.5 0 1 0 .1 0z"
private const val MOON = "M19 15A8.500 8.500 0 0 1 9 4a8.500 8.500 0 1 0 10 11zM15 3h5l-5 5h5"
private const val WAVES = "M3 10v4M6.500 6v12M10 9v6M13.500 3v18M17 7v10M20.500 10v4"
private const val RADIO = "M3 9h18v12H3zM5 9l13-6M8 12a3 3 0 1 0 .1 0zM14 13h4M14 17h4"
private const val CAR = "M3 17v-5l2.500-5h13l2.500 5v5zM3 12h18M7 17a2 2 0 1 0 .1 0zM17 17a2 2 0 1 0 .1 0z"
private const val RINGS = "M9 9a6 6 0 1 0 .1 0zM15 9a6 6 0 1 0 .1 0zM12 3l2 3-2 2-2-2z"
private const val FLOWER = "M12 9a3 3 0 1 0 .1 0zM12 9c-4-9 4-9 0 0M15 12c9-4 9 4 0 0M12 15c4 9-4 9 0 0M9 12c-9 4-9-4 0 0"
private const val BALLOON = "M12 2a6 7 0 1 0 .1 0zM11 16h2l-1 1.500zM12 18c-3 2 3 2 0 4"
private const val FLAME = "M12 2c1 5 7 7 7 12a7 7 0 0 1-14 0c0-3 1-5 3-6 0 2 1 3 2 3 0-4 0-6 2-9z"

val Topics = listOf(
    Topic("Bollywood hits", Color(0xFFD9486E), STAR), Topic("Punjabi", Color(0xFFD9822B), DRUM),
    Topic("Romantic", Color(0xFFB8417F), HEART), Topic("Lofi chill", Color(0xFF5662C9), CASSETTE),
    Topic("Party", Color(0xFF8A49C4), DISCO), Topic("Sad songs", Color(0xFF3B6EA8), RAIN),
    Topic("Hip hop", Color(0xFF9A5B3A), MIC), Topic("Workout", Color(0xFFC4453B), DUMBBELL),
    Topic("90s classics", Color(0xFF2E8E8A), VINYL), Topic("Devotional", Color(0xFFB58A23), DIYA),
    Topic("English pop", Color(0xFF2E9E6B), NOTE), Topic("K-pop", Color(0xFF6E58C7), CROWN),
    Topic("Indie", Color(0xFF4F8B4A), GUITAR), Topic("Sleep", Color(0xFF33407F), MOON),
    Topic("EDM", Color(0xFF1C8FB0), WAVES), Topic("Rock", Color(0xFF8E2F38), BOLT),
    Topic("Retro radio", Color(0xFF9C6B2F), RADIO), Topic("Road trip", Color(0xFF2F7F6F), CAR),
    Topic("Wedding songs", Color(0xFFA83A5B), RINGS), Topic("Tamil hits", Color(0xFF7A8A24), FLOWER),
    Topic("Kids songs", Color(0xFF3A86C8), BALLOON), Topic("Haryanvi", Color(0xFFC0602A), FLAME),
)

@Composable
fun TopicCard(topic: Topic, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(108.dp).clip(RoundedCornerShape(16.dp)).graffiti(topic).clickable(onClick = onClick).padding(12.dp),
        Alignment.BottomStart,
    ) { Text(topic.name, color = Color.White, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.ExtraBold) }
}

private fun Modifier.graffiti(topic: Topic) = drawWithCache {
    val deep = lerp(topic.tone, Color.Black, .55f)
    val lit = lerp(topic.tone, Color.White, .45f)
    val back = Brush.linearGradient(listOf(topic.tone, deep))
    val path = PathParser().parsePathString(topic.tag).toPath()
    val random = Random(topic.name.hashCode())
    val spray = List(70) {
        val near = Offset(size.width * (.45f + random.nextFloat() * .6f), size.height * random.nextFloat())
        near to (random.nextFloat() * 1.8f + .5f) * density
    }
    val drips = List(4) { Triple(random.nextFloat() * 16f + 4f, random.nextFloat() * 4f + 17f, random.nextFloat() * 5f + 2f) }
    val unit = size.height * .82f / 24f
    val swoosh = androidx.compose.ui.graphics.Path().apply {
        moveTo(-10f, size.height * .62f)
        cubicTo(size.width * .3f, size.height * .15f, size.width * .55f, size.height * 1.05f, size.width + 10f, size.height * .28f)
    }
    fun line(width: Float) = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
    onDrawBehind {
        drawRect(back)
        drawPath(swoosh, lit.copy(.20f), style = line(16.dp.toPx()))
        drawPath(swoosh, Color.White.copy(.16f), style = line(2.dp.toPx()))
        spray.forEachIndexed { i, (at, radius) -> drawCircle(if (i % 3 == 0) Color.White else lit, radius, at, alpha = .28f) }
        withTransform({
            translate(size.width - 25f * unit, size.height * .06f)
            rotate(-13f, Offset(12f * unit, 12f * unit))
            scale(unit, unit, Offset.Zero)
        }) {
            drips.forEach { (x, y, long) -> drawLine(lit.copy(.45f), Offset(x, y), Offset(x, y + long), 1.1f, StrokeCap.Round) }
            translate(1.6f, 1.8f) { drawPath(path, deep.copy(.75f), style = line(3.6f)) }
            drawPath(path, lit.copy(.9f), style = line(3f))
            drawPath(path, Color.White.copy(.9f), style = line(.8f))
        }
        drawRect(Brush.verticalGradient(0f to Color.Transparent, .5f to Color.Transparent, 1f to Color.Black.copy(.42f)))
    }
}
