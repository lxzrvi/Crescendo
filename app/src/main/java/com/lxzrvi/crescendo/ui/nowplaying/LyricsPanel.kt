package com.lxzrvi.crescendo.ui.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Timer
import com.lxzrvi.crescendo.data.LyricLine
import com.lxzrvi.crescendo.data.LyricWord
import com.lxzrvi.crescendo.data.LyricsEffect
import com.lxzrvi.crescendo.data.LyricsHub
import com.lxzrvi.crescendo.data.LyricsProvider
import com.lxzrvi.crescendo.ui.SpinningLoader
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class Tool { None, Timing, Settings }

@Composable
fun Lyrics(model: NowPlayingModel, height: Dp) {
    var tool by remember { mutableStateOf(Tool.None) }
    BackHandler(tool != Tool.None) { tool = Tool.None }
    val trackId = model.current?.id.orEmpty()

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    model.lyricsLoading -> "Finding lyrics…"
                    model.lyricsSource == null -> ""
                    else -> "Lyrics from ${model.lyricsSource?.label}" + if (model.synced) "" else " · not timed"
                },
                fontSize = 11.sp, color = Color.White.copy(.6f), modifier = Modifier.weight(1f), maxLines = 1,
            )
            Round(Lucide.Timer, tool == Tool.Timing) { tool = if (tool == Tool.Timing) Tool.None else Tool.Timing }
            Round(Lucide.Settings, tool == Tool.Settings) { tool = if (tool == Tool.Settings) Tool.None else Tool.Settings }
        }
        if (tool == Tool.Timing) Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val offset = LyricsHub.offset(trackId)
            Chip("− 0.5s") { LyricsHub.setOffset(trackId, offset - 500) }
            Text(
                (if (offset > 0) "+" else "") + "${offset / 1000f}s", color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Chip("+ 0.5s") { LyricsHub.setOffset(trackId, offset + 500) }
            Chip("Reset") { LyricsHub.setOffset(trackId, 0) }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                tool == Tool.Settings -> LyricsSettings()
                model.lyricsLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { SpinningLoader(Color.White, Modifier.size(46.dp)) }
                else -> LyricLines(model, height, trackId)
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, on: Boolean, click: () -> Unit) {
    Box(
        Modifier.padding(start = 8.dp).size(32.dp).clip(CircleShape)
            .background(Color.White.copy(if (on) .28f else .11f)).clickable(onClick = click),
        Alignment.Center,
    ) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
}

@Composable
private fun Chip(label: String, on: Boolean = false, click: () -> Unit) {
    Text(
        label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.Black else Color.White,
        modifier = Modifier.clip(CircleShape).background(if (on) Color.White else Color.White.copy(.12f))
            .clickable(onClick = click).padding(horizontal = 13.dp, vertical = 7.dp),
    )
}

@Composable
private fun LyricLines(model: NowPlayingModel, height: Dp, trackId: String) {
    val lines = model.lines
    val state = rememberLazyListState()
    val line by remember(lines) { derivedStateOf { model.lineAt() } }
    val dragged by state.interactionSource.collectIsDraggedAsState()
    var free by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) free = true else if (free) { delay(2500); free = false } }
    LaunchedEffect(line, free, lines.size) { if (!free && lines.isNotEmpty()) state.animateScrollToItem(line.coerceIn(0, lines.lastIndex)) }

    val language = LyricsHub.language
    var translated by remember(trackId, language, lines) { mutableStateOf<List<String>?>(null) }
    var failed by remember(trackId, language, lines) { mutableStateOf(false) }
    LaunchedEffect(trackId, language, lines) {
        if (language.isBlank() || model.lyrics == null) return@LaunchedEffect
        translated = LyricsHub.translate(trackId, lines.map { it.text }, language)
        failed = translated == null
    }

    val effect = LyricsHub.effect
    val main = LyricsHub.mainSize
    val rest = (LyricsHub.size / main).coerceAtMost(1f)

    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize().softEdges(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = height * .16f, bottom = height * .7f),
    ) {
        if (failed) item { Text("Translation is not available right now", fontSize = 12.sp, color = Color.White.copy(.6f)) }
        itemsIndexed(lines) { i, item ->
            val on = i == line
            val blur by animateDpAsState(if (on || free) 0.dp else 2.4.dp, tween(400), label = "blur")
            val alpha by animateFloatAsState(if (on) 1f else if (free) .6f else .34f, tween(400), label = "alpha")
            val scale by animateFloatAsState(if (on) 1f else rest, spring(.7f, 260f), label = "scale")
            val rise = remember { Animatable(0f) }
            LaunchedEffect(on, effect) {
                if (on && effect == LyricsEffect.SLIDE) { rise.snapTo(1f); rise.animateTo(0f, tween(460, easing = FastOutSlowInEasing)) }
                else rise.snapTo(0f)
            }
            val other = translated?.getOrNull(i)?.takeIf { it.isNotBlank() && !it.equals(item.text, true) }
            val first = if (other != null && !LyricsHub.both) other else item.text
            Column(
                Modifier.fillMaxWidth()
                    .clickable(null, null) { free = false; model.seekLine(i) }
                    .padding(vertical = 10.dp)
                    .graphicsLayer {
                        this.alpha = alpha * (1f - .5f * rise.value)
                        translationY = rise.value * 22.dp.toPx()
                        scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, .5f)
                    }
                    .blur(blur, BlurredEdgeTreatment.Unbounded)
            ) {
                if (effect == LyricsEffect.WORDS && model.synced && first == item.text) {
                    Words(item, lines.getOrNull(i + 1)?.startMs, on, main) { model.lyricTime() }
                } else {
                    Text(first, fontSize = main.sp, lineHeight = (main * 1.28f).sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                if (other != null && LyricsHub.both) Text(
                    other, fontSize = (main * .62f).sp, lineHeight = (main * .86f).sp, fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(.72f), modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

/** Timed words of a line; guessed from the line's own span when the provider has none. */
private fun timing(line: LyricLine, nextStart: Long?): List<LyricWord> {
    if (line.words.isNotEmpty()) return line.words
    val words = line.text.split(' ').filter { it.isNotEmpty() }
    val start = line.startMs ?: 0L
    val end = line.endMs ?: nextStart ?: (start + 4000)
    val span = minOf(end - start, words.size * 600L).coerceAtLeast(400)
    val letters = words.sumOf { it.length + 1 }.coerceAtLeast(1)
    var at = start
    return words.map { w ->
        val length = span * (w.length + 1) / letters
        LyricWord("$w ", at, at + length).also { at += length }
    }
}

/** Each word brightens and lifts a little as it is sung. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(line: LyricLine, nextStart: Long?, on: Boolean, size: Float, now: () -> Long) {
    val words = remember(line, nextStart) { timing(line, nextStart) }
    FlowRow(Modifier.fillMaxWidth()) {
        words.forEach { word ->
            Text(
                word.text, fontSize = size.sp, lineHeight = (size * 1.28f).sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.graphicsLayer {
                    if (!on) return@graphicsLayer
                    val t = ((now() - word.startMs) / (word.endMs - word.startMs).coerceAtLeast(180).toFloat()).coerceIn(0f, 1f)
                    val eased = t * t * (3f - 2f * t)
                    alpha = .4f + .6f * eased
                    translationY = -3.5.dp.toPx() * eased
                },
            )
        }
    }
}

@Composable
private fun LyricsSettings() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(.34f))
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Title("Lyrics provider")
        Choices(LyricsProvider.entries, LyricsHub.provider, { it.label }) { LyricsHub.chooseProvider(it) }
        Title("Translate")
        Choices(LyricsHub.languages, LyricsHub.languages.firstOrNull { it.first == LyricsHub.language }, { it.second }) {
            LyricsHub.chooseLanguage(it.first)
        }
        Title("Show")
        Choices(listOf(true, false), LyricsHub.both, { if (it) "Original + translation" else "Translation only" }) { LyricsHub.chooseBoth(it) }
        Stepper("Lyrics size", LyricsHub.size) { LyricsHub.chooseSize(it) }
        Stepper("Current line size", LyricsHub.mainSize) { LyricsHub.chooseMainSize(it) }
        Title("Transition")
        Choices(LyricsEffect.entries, LyricsHub.effect, { it.label }) { LyricsHub.chooseEffect(it) }
    }
}

@Composable
private fun Title(text: String) = Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)

@Composable
private fun <T> Choices(all: List<T>, picked: T?, label: (T) -> String, pick: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        all.forEach { item -> Chip(label(item), item == picked) { pick(item) } }
    }
}

@Composable
private fun Stepper(title: String, value: Float, set: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.weight(1f)) { Title(title) }
        Chip("−") { set(value - 1) }
        Text("${value.roundToInt()}", color = Color.White, fontSize = 14.sp)
        Chip("+") { set(value + 1) }
    }
}

/** Soft top and bottom edges. */
private fun Modifier.softEdges() = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val top = (20.dp.toPx() / size.height).coerceIn(0f, .5f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, top to Color.Black, .85f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }
