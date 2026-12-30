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

/** A browse topic and the graffiti sprayed on its card, drawn in a 24 x 24 box. */
data class Topic(val name: String, val tone: Color, val tag: String)

/* plain line drawings on a 24 x 24 sheet */
private const val HEART = "M12 21C5 16 2 12 2 8.5C2 3 9 2 12 7C15 2 22 3 22 8.5C22 12 19 16 12 21"
private const val MIC = "M9 6C9 2 15 2 15 6V11C15 15 9 15 9 11V6L5 11C5 20 19 20 19 11M12 18V22"
private const val NOTE = "M9 18C9 22 3 22 3 18C3 14 9 14 9 18V5L20 3V16C20 20 14 20 14 16C14 12 20 12 20 16"
private const val DRUM = "M3 9C3 5 21 5 21 9C21 13 3 13 3 9V17C3 22 21 22 21 17V9L15 2"
private const val BOLT = "M13 2L4 14H11L10 22L20 9H13V2"
private const val STAR = "M12 2L15 9H22L16.5 13.5L18.5 21L12 16.5L5.500 21L7.500 13.500L2 9H9L12 2"
private const val DISCO = "M12 2V5C21 5 21 21 12 21C3 21 3 5 12 5C7 9 7 17 12 21C17 17 17 9 12 5"
private const val CASSETTE = "M3 5H21V19H17L15 15H9L7 19H3V5L7 8H17L21 5"
private const val RAIN = "M7 15C1 15 2 7 7 8C8 2 17 2 17 8C23 7 23 15 17 15H7L6 20L12 15L11 21L16 15"
private const val DUMBBELL = "M2 10V14H5V7H8V17H5V14V12H19V10V7H16V17H19V14H22V10"
private const val VINYL = "M12 2C25 2 25 22 12 22C-1 22 -1 2 12 2C12 6 12 8 12 9C8 9 8 15 12 15C16 15 16 9 12 9"
private const val DIYA = "M3 14H21C19 23 5 23 3 14L12 12C8 9 11 5 12 2C13 5 16 9 12 12"
private const val CROWN = "M4 20H20L22 6L16 12L12 4L8 12L2 6L4 20"
private const val GUITAR = "M21 3L13 11C8 7 8 11 5 12C0 14 4 22 10 21C14 20 12 17 16 15C19 12 15 11 13 11"
private const val MOON = "M20 15C11 18 5 10 10 3C2 5 0 15 7 20C12 23 19 21 20 15"
private const val WAVES = "M2 12H4L6 7L9 18L12 4L15 20L18 8L20 12H22"
private const val RADIO = "M6 8L18 2L6 8H3V21H21V8H6M8 12C12 12 12 18 8 18C4 18 4 12 8 12"
private const val CAR = "M3 17H2V12L5 11L8 6H16L19 11L22 12V17H21C21 21 15 21 15 17H9C9 21 3 21 3 17"
private const val RINGS = "M9 7C18 7 18 21 9 21C0 21 0 7 9 7L12 3H16L13 7C24 8 24 19 16 20"
private const val FLOWER = "M12 10C7 1 17 1 12 10C21 5 21 15 12 12C17 21 7 21 12 12C3 15 3 5 12 10V23"
private const val BALLOON = "M12 16C3 12 4 2 12 2C20 2 21 12 12 16L10 19H14L12 16V19C14 21 10 22 12 23"
private const val FLAME = "M12 22C3 22 3 12 9 8C9 12 11 12 12 12C9 7 12 4 13 2C14 8 21 10 20 16C19 20 16 22 12 22"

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

/** One clear drawing per card, sketched large in white with a faint second stroke beside it, like marker on a wall. */
private fun Modifier.graffiti(topic: Topic) = drawWithCache {
    val index = Topics.indexOf(topic).coerceAtLeast(0)
    val back = Brush.linearGradient(listOf(topic.tone, lerp(topic.tone, Color.Black, .5f)))
    val path = PathParser().parsePathString(topic.tag).toPath()
    val unit = size.height * .62f / 24f
    val turn = if (index % 2 == 0) 9f else -9f
    val pen = Stroke(1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    onDrawBehind {
        drawRect(back)
        withTransform({
            translate(size.width - 26f * unit, size.height * .1f)
            rotate(turn, Offset(12f * unit, 12f * unit))
            scale(unit, unit, Offset.Zero)
        }) {
            translate(1.1f, 1.1f) { drawPath(path, Color.Black.copy(.22f), style = pen) }
            drawPath(path, Color.White.copy(.92f), style = pen)
        }
    }
}
