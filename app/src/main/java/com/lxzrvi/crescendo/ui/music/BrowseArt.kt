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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A browse topic and the graffiti sprayed on its card, drawn in a 24 x 24 box. */
data class Topic(val name: String, val tone: Color, val tag: String)

/* every drawing is one unbroken line: a single "M", then only curves and strokes */
private const val HEART = "M1 17C5 18 9 20 12 20C6 16 3 12.5 3 9C3 4.5 10 3 12 8C14 3 21 4.5 21 9C21 13 17 17 12 20C15 22 20 21 23 18"
private const val MIC = "M2 22C6 21 7 18 9 15C7 13 7 9 9 5C11 1 17 2 17 7C17 12 13 15 9 15C12 16 15 15 16 12C18 17 17 20 23 20"
private const val NOTE = "M3 18C3 15 9 14 9 18C9 22 3 21 3 18C4 16 8 16 9 18L9 5L20 3L20 16C20 12 14 13 14 16C14 20 20 19 20 16"
private const val DRUM = "M3 3L10 9C5 9.5 4 11 4 12C4 14 8 15 12 15C16 15 20 14 20 12C20 8 4 8 4 12L4 18C6 22 18 22 20 18L20 12C20 10 18 10 14 9L21 3"
private const val BOLT = "M2 21C5 21 7 18 10 22L11 14L5 14L14 2L13 10L19 10L10 22C14 19 18 23 22 19"
private const val STAR = "M2 22C4 22 5 22 6 21L12 2L18 21L2 9L22 9L6 21C10 23 16 23 23 20"
private const val DISCO = "M12 1V6C5 6 5 20 12 20C19 20 19 6 12 6C8 9 8 17 12 20C16 17 16 9 12 6C9 6 5 9 5 13C9 15.5 15 15.5 19 13"
private const val CASSETTE = "M1 21L3 19V5H21V19H17L15 15H9L7 19H3L5 10C5 7 10 7 10 10C10 13 5 13 5 10H19C19 13 14 13 14 10C14 7 19 7 19 10"
private const val RAIN = "M7 14C2 14 2 7 7 7C8 2 16 1 17.5 6C23 6 23 14 18 14H16L14 21L13 14L9 20L8 14H6"
private const val DUMBBELL = "M1 12H3V8C3 7 6 7 6 8V17C6 18 9 18 9 17V12H15V17C15 18 18 18 18 17V8C18 7 21 7 21 8V12H23"
private const val VINYL = "M23 4C19 3 19 8 21 11C20 22 3 24 3 12C3 1 19 2 19 12C19 20 7 20 7 12C7 6 16 6 16 12C16 16 10 16 10 12C10 10 13 10 13 12"
private const val DIYA = "M2 13H22C21 19 17 21 12 21C7 21 3 19 2 13C6 15 10 15 12 12C7 10 10 6 12 2C13 6 17 9 12 12"
private const val CROWN = "M4 21H20L22 7L16 13L12 4L8 13L2 7L4 18H20"
private const val GUITAR = "M22 2L20 1L19 4L13 10C11 8 8 9 8 11C4 11 1 14 3 18C5 22 9 24 12 21C13 19 13 17 14 16C17 16 17 13 14 11L21 5L23 4C21 6 9 17 8 16"
private const val MOON = "M19 16C13 18 6 13 9 3C2 6 1 16 8 20C13 23 19 20 21 14C20 15 20 15.5 19 16"
private const val WAVES = "M1 12C3 12 3 9 4 9S5 16 7 16S8 5 10 5S11 21 13 21S14 3 16 3S17 17 19 17S20 12 23 12"
private const val RADIO = "M18 2L5 9H3V21H21V9H5V15C5 11 11 11 11 15C11 19 5 19 5 15L14 14H18L14 17H18"
private const val CAR = "M1 17H4C4 13 9 13 9 17C9 21 4 21 4 17C4 13 9 13 9 17H15C15 13 20 13 20 17C20 21 15 21 15 17C15 13 20 13 20 17H23L22 12L18 11L15 6H8L5 11L2 12V17"
private const val RINGS = "M1 19C3 19 4 18 5 17C1 12 5 7 10 9C15 11 14 19 9 19C4 19 5 9 12 9C13 5 10 3 12 2L14 4C12 6 12 7 12 9C19 5 23 12 20 17C17 21 11 18 11 14"
private const val FLOWER = "M12 23C12 19 12 17 12 15C8 20 3 16 9 12C2 10 6 4 11 9C9 1 16 1 13 9C19 4 23 10 15 12C22 15 17 21 12 15"
private const val BALLOON = "M12 16C4 13 4 2 12 2C20 2 20 13 12 16L11 18H13L12 16L13 18C18 20 6 20 14 23"
private const val FLAME = "M2 22C7 23 4 16 5 14C5 11 7 9 9 8C9 10 10 11 11 11C11 7 11 5 13 2C14 7 20 9 19 15C18 23 7 23 8 16C9 13 12 14 12 12C15 15 16 19 12 20"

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
        modifier.height(116.dp).clip(RoundedCornerShape(16.dp)).graffiti(topic).clickable(onClick = onClick).padding(12.dp),
        Alignment.BottomStart,
    ) { Text(topic.name, color = Color.White, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.ExtraBold) }
}

/** Six different hands: neon tube, fat marker, two-colour print, ribbon, chalk and a huge cropped line. */
private fun Modifier.graffiti(topic: Topic) = drawWithCache {
    val style = Topics.indexOf(topic).coerceAtLeast(0) % 6
    val deep = lerp(topic.tone, Color.Black, .55f)
    val lit = lerp(topic.tone, Color.White, .5f)
    val back = when (style) {
        0 -> Brush.linearGradient(listOf(deep, lerp(topic.tone, Color.Black, .75f)))
        3 -> Brush.linearGradient(listOf(topic.tone, deep), Offset(size.width, 0f), Offset(0f, size.height))
        5 -> Brush.radialGradient(listOf(lit, topic.tone, deep), Offset(size.width, 0f), size.width * 1.2f)
        else -> Brush.linearGradient(listOf(topic.tone, deep))
    }
    val path = PathParser().parsePathString(topic.tag).toPath()
    val tall = if (style == 5) 1.35f else .8f
    val unit = size.height * tall / 24f
    val left = if (style == 5) size.width - 21f * unit else size.width - 26f * unit
    val top = when (style) { 5 -> -size.height * .12f; 1, 4 -> size.height * .03f; else -> size.height * .1f }
    val turn = floatArrayOf(-8f, 10f, -14f, 6f, -4f, 18f)[style]
    fun line(width: Float, effect: PathEffect? = null) =
        Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)
    val chalk = PathEffect.dashPathEffect(floatArrayOf(1.6f, 1.5f))
    onDrawBehind {
        drawRect(back)
        withTransform({
            translate(left, top)
            rotate(turn, Offset(12f * unit, 12f * unit))
            scale(unit, unit, Offset.Zero)
        }) {
            when (style) {
                0 -> {
                    drawPath(path, lit.copy(.14f), style = line(4.6f))
                    drawPath(path, lit.copy(.35f), style = line(2.4f))
                    drawPath(path, Color.White, style = line(.75f))
                }
                1 -> {
                    translate(1.3f, 1.6f) { drawPath(path, Color.Black.copy(.35f), style = line(2.8f)) }
                    drawPath(path, lit, style = line(2.8f))
                }
                2 -> {
                    translate(-.9f, -.7f) { drawPath(path, Color(0xFF5CF2FF).copy(.8f), style = line(1.1f)) }
                    translate(.9f, .7f) { drawPath(path, Color(0xFFFF5CB8).copy(.8f), style = line(1.1f)) }
                    drawPath(path, Color.White, style = line(1.1f))
                }
                3 -> {
                    drawPath(path, Color.White.copy(.2f), style = line(4.2f))
                    drawPath(path, Color.White.copy(.95f), style = line(.6f))
                }
                4 -> {
                    drawPath(path, Color.White.copy(.3f), style = line(1.9f))
                    drawPath(path, Color.White.copy(.95f), style = line(1.3f, chalk))
                }
                else -> drawPath(path, Color.White.copy(.55f), style = line(1.5f))
            }
        }
        drawRect(Brush.verticalGradient(0f to Color.Transparent, .45f to Color.Transparent, 1f to Color.Black.copy(.45f)))
    }
}
