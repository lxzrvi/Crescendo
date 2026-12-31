package com.lxzrvi.crescendo.ui.music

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

/* where the five sit, in steps along the tilted grid's own two directions */
private val Places = listOf(0 to 0, 1 to 0, -1 to 0, 0 to 1, -1 to 1)

/** A pale card: the topic's name, and its covers laid like tiles across the right corner. */
@Composable
fun TopicCard(topic: Topic, modifier: Modifier = Modifier, search: suspend (String) -> List<String>, onClick: () -> Unit) {
    val context = LocalContext.current
    val covers = TopicCovers.of(context, topic.name)
    LaunchedEffect(topic.name) { TopicCovers.load(context, topic.name, search) }
    val pale = Color(0xFFD6D2CF)
    BoxWithConstraints(
        modifier.fillMaxWidth().aspectRatio(3.05f).clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(pale, lerp(pale, Color.White, .2f), lerp(pale, topic.tone, .38f))))
            .clickable(onClick = onClick)
    ) {
        val tile = maxHeight * .66f
        val step = tile + 3.dp
        Box(
            Modifier.align(Alignment.TopStart)
                .offset(x = maxWidth * .775f - tile / 2, y = maxHeight * .58f - tile / 2)
                .requiredSize(tile)
                .graphicsLayer { rotationZ = -45f }
        ) {
            Places.forEachIndexed { i, (along, down) ->
                val cover = covers.getOrNull(i)
                Box(Modifier.offset(x = step * along, y = step * down).size(tile).background(lerp(topic.tone, Color.Black, .15f + i * .12f))) {
                    if (cover != null) AsyncImage(cover, null, Modifier.size(tile), contentScale = ContentScale.Crop)
                }
            }
        }
        Text(
            topic.name, color = Color(0xFF111111), fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp).widthIn(max = maxWidth * .52f),
        )
    }
}
