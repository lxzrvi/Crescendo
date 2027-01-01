package com.lxzrvi.crescendo.ui.music

import androidx.compose.ui.graphics.luminance
import com.lxzrvi.crescendo.ui.detail.mainColour
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material3.LocalTextStyle
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A browse topic and the colour its card leans towards. */
data class Topic(val name: String, val tone: Color)

val Topics = listOf(
    Topic("Bollywood hits", Color(0xFFD9486E)), Topic("Punjabi", Color(0xFFD9822B)),
    Topic("Romantic", Color(0xFFB8417F)), Topic("Lofi chill", Color(0xFF5662C9)),
    Topic("Party", Color(0xFF8A49C4)), Topic("Sad songs", Color(0xFF3B6EA8)),
    Topic("Hip hop", Color(0xFF9A5B3A)), Topic("Workout", Color(0xFFC4453B)),
    Topic("90s classics", Color(0xFF2E8E8A)), Topic("Devotional", Color(0xFFB58A23)),
    Topic("English pop", Color(0xFF2E9E6B)), Topic("K-pop", Color(0xFF6E58C7)),
    Topic("Indie", Color(0xFF4F8B4A)), Topic("Sleep", Color(0xFF33407F)),
    Topic("EDM", Color(0xFF1C8FB0)), Topic("Rock", Color(0xFF8E2F38)),
    Topic("Retro radio", Color(0xFF9C6B2F)), Topic("Road trip", Color(0xFF2F7F6F)),
    Topic("Wedding songs", Color(0xFFA83A5B)), Topic("Tamil hits", Color(0xFF7A8A24)),
    Topic("Kids songs", Color(0xFF3A86C8)), Topic("Haryanvi", Color(0xFFC0602A)),
)

/** Five covers from each topic, looked up once and remembered. */
object TopicCovers {
    private val found = mutableStateMapOf<String, List<String>>()
    private val one = Mutex()

    fun of(context: Context, name: String): List<String> = found[name]
        ?: context.getSharedPreferences("topics", Context.MODE_PRIVATE).getString(name, null)?.split('\n').orEmpty()

    suspend fun load(context: Context, name: String, search: suspend (String) -> List<String>) {
        if (of(context, name).isNotEmpty()) return
        /* one card at a time, so scrolling does not fire twenty searches together */
        one.withLock {
            val covers = runCatching { search(name) }.getOrDefault(emptyList()).distinct().take(5)
            if (covers.isNotEmpty()) {
                found[name] = covers
                context.getSharedPreferences("topics", Context.MODE_PRIVATE).edit().putString(name, covers.joinToString("\n")).apply()
            }
        }
    }
}

/** The five colours of a topic's card, kept so the card looks the same every time it is opened. */
private object TopicColours {
    private val found = mutableStateMapOf<String, List<Color>>()

    fun of(context: Context, name: String): List<Color>? = found[name]
        ?: context.getSharedPreferences("topics", Context.MODE_PRIVATE).getString("tint:$name", null)
            ?.split(',')?.mapNotNull { it.toIntOrNull()?.let { argb -> Color(argb) } }?.takeIf { it.size == 5 }

    suspend fun load(context: Context, topic: Topic, covers: List<String>) {
        if (covers.isEmpty() || of(context, topic.name) != null) return
        val made = (0..4).map { i ->
            val cover = covers.getOrNull(i)
            val colour = if (cover == null) null else mainColour(context, cover) ?: return
            lerp(colour ?: topic.tone, Color.White, .08f)
        }
        found[topic.name] = made
        context.getSharedPreferences("topics", Context.MODE_PRIVATE).edit()
            .putString("tint:" + topic.name, made.joinToString(",") { it.toArgb().toString() }).apply()
    }
}

/* a square standing on its corner, by where its middle is: from the right edge and from the top,
   on a card 124 tall. Back to front they read as one tilted grid, and all five show. */
private val Places = listOf(19.5f to 34.5f, 57f to 72f, -2f to 88f, 94.5f to 109.5f, 35f to 125f)

/**
 * The topic's name on a wash of its five covers' own colours, with the covers laid like tiles in the
 * lower corner. The name turns light or dark, whichever can be read on what is behind it.
 */
@Composable
fun TopicCard(topic: Topic, modifier: Modifier = Modifier, search: suspend (String) -> List<String>, onClick: () -> Unit) {
    val context = LocalContext.current
    val covers = TopicCovers.of(context, topic.name)
    LaunchedEffect(topic.name) { TopicCovers.load(context, topic.name, search) }
    LaunchedEffect(topic.name, covers) { TopicColours.load(context, topic, covers) }
    val colours = TopicColours.of(context, topic.name) ?: List(5) { lerp(topic.tone, Color.White, it * .06f) }
    /* the name sits over the first two colours */
    val under = lerp(colours[0], colours[1], .4f).luminance()
    val ink = if (1.05f / (under + .05f) >= (under + .05f) / .056f) Color.White else Color(0xFF0D0D0D)
    BoxWithConstraints(
        modifier.fillMaxWidth().aspectRatio(1.7f).clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(colours))
            .clickable(onClick = onClick)
    ) {
        val unit = maxHeight / 124f
        val side = unit * 50f
        Places.forEachIndexed { i, (right, top) ->
            Box(
                Modifier.align(Alignment.TopStart)
                    .offset(x = maxWidth - unit * right - side / 2, y = unit * top - side / 2)
                    .requiredSize(side)
                    .graphicsLayer { rotationZ = -45f }
                    .background(lerp(topic.tone, Color.Black, .1f + i * .12f))
            ) {
                covers.getOrNull(i)?.let { AsyncImage(it, null, Modifier.size(side), contentScale = ContentScale.Crop) }
            }
        }
        Text(
            topic.name, color = ink, fontSize = 17.sp,
            style = LocalTextStyle.current.copy(shadow = Shadow((if (ink == Color.White) Color.Black else Color.White).copy(.45f), blurRadius = 10f)), lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 13.dp, top = 12.dp).widthIn(max = maxWidth * .62f),
        )
    }
}
