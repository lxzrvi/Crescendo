package com.lxzrvi.crescendo.ui.nowplaying

import androidx.compose.foundation.gestures.animateScrollBy
import com.lxzrvi.crescendo.ui.Ios
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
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
fun Lyrics(model: NowPlayingModel, height: Dp, shown: Boolean = true) {
    var tool by remember { mutableStateOf(Tool.None) }
    LaunchedEffect(model.wantTiming) {
        if (model.wantTiming) { tool = Tool.Timing; model.wantTiming = false }
    }
    BackHandler(shown && tool != Tool.None) { tool = Tool.None }
    LaunchedEffect(shown) { if (!shown) tool = Tool.None }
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
            Round(Ios.Timer, tool == Tool.Timing) { tool = if (tool == Tool.Timing) Tool.None else Tool.Timing }
            Round(Ios.Gear, tool == Tool.Settings) { tool = if (tool == Tool.Settings) Tool.None else Tool.Settings }
        }
        /* the panels float over the lines, so nothing underneath ever moves or reloads */
        val dim by animateFloatAsState(if (tool == Tool.Settings) 0f else 1f, tween(260), label = "dim")
        Box(Modifier.fillMaxWidth().weight(1f)) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }) {
                if (model.lyricsLoading) Box(Modifier.fillMaxSize(), Alignment.Center) { SpinningLoader(Color.White, Modifier.size(46.dp)) }
                else LyricLines(model, height, trackId)
            }
            androidx.compose.animation.AnimatedVisibility(
                tool == Tool.Timing, Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(220)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 },
            ) { Timing(trackId) }
            androidx.compose.animation.AnimatedVisibility(
                tool == Tool.Settings, Modifier.fillMaxWidth(),
                enter = fadeIn(tween(240)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 10 },
            ) { LyricsSettings(trackId) }
        }
    }
}

@Composable
private fun Timing(trackId: String) {
    val offset = LyricsHub.offset(trackId)
    Row(
        Modifier.padding(top = 6.dp).clip(CircleShape).background(Color.Black.copy(.55f))
            .pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip("− 0.5s") { LyricsHub.setOffset(trackId, offset - 500) }
        Text(
            (if (offset > 0) "+" else "") + "${offset / 1000f}s", color = Color.White, fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Chip("+ 0.5s") { LyricsHub.setOffset(trackId, offset + 500) }
        Chip("Reset") { LyricsHub.setOffset(trackId, 0) }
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
    /* a near line glides with a soft spring; only a far jump uses the list's own scrolling */
    LaunchedEffect(line, free, lines.size) {
        if (free || lines.isEmpty()) return@LaunchedEffect
        val at = line.coerceIn(0, lines.lastIndex)
        val seen = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == at }
        if (seen != null) state.animateScrollBy(seen.offset.toFloat(), spring(.95f, 90f))
        else state.animateScrollToItem(at)
    }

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
            val blur by animateDpAsState(if (on || free) 0.dp else 2.4.dp, tween(560, easing = FastOutSlowInEasing), label = "blur")
            val alpha by animateFloatAsState(if (on) 1f else if (free) .6f else .34f, tween(560, easing = FastOutSlowInEasing), label = "alpha")
            val scale by animateFloatAsState(if (on) 1f else rest, spring(.9f, 130f), label = "scale")
            /* 1 → 0 as this line takes over */
            val enter = remember { Animatable(0f) }
            LaunchedEffect(on, effect) {
                val motion: AnimationSpec<Float>? = when (effect) {
                    LyricsEffect.SLIDE, LyricsEffect.FLIP -> tween(460, easing = FastOutSlowInEasing)
                    LyricsEffect.FOCUS -> tween(520, easing = FastOutSlowInEasing)
                    LyricsEffect.BOUNCE -> spring(.34f, 320f)
                    else -> null
                }
                if (on && motion != null) { enter.snapTo(1f); enter.animateTo(0f, motion) }
                else enter.snapTo(0f)
            }
            val other = translated?.getOrNull(i)?.takeIf { it.isNotBlank() && !it.equals(item.text, true) }
            val first = if (other != null && !LyricsHub.both) other else item.text
            Column(
                Modifier.fillMaxWidth()
                    .clickable(null, null) { free = false; model.seekLine(i) }
                    .padding(vertical = 10.dp)
                    .graphicsLayer {
                        val v = enter.value
                        this.alpha = alpha * (1f - .5f * v.coerceIn(0f, 1f))
                        if (effect == LyricsEffect.SLIDE) translationY = v * 22.dp.toPx()
                        if (effect == LyricsEffect.FLIP) { rotationX = -75f * v; cameraDistance = 14f * density }
                        val grow = if (effect == LyricsEffect.BOUNCE) scale * (1f - .16f * v) else scale
                        scaleX = grow; scaleY = grow; transformOrigin = TransformOrigin(0f, .5f)
                    }
                    .blur(if (effect == LyricsEffect.FOCUS) blur + 9.dp * enter.value.coerceIn(0f, 1f) else blur, BlurredEdgeTreatment.Unbounded)
            ) {
                if ((effect == LyricsEffect.WORDS || effect == LyricsEffect.SWEEP) && model.synced && first == item.text) {
                    Words(item, lines.getOrNull(i + 1)?.startMs, on, main, effect == LyricsEffect.SWEEP) { model.lyricTime() }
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

/** Each word lifts as it is sung; with [sweep] clear white also flows across its letters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Words(line: LyricLine, nextStart: Long?, on: Boolean, size: Float, sweep: Boolean, now: () -> Long) {
    val words = remember(line, nextStart) { timing(line, nextStart) }
    FlowRow(Modifier.fillMaxWidth()) {
        words.forEach { word ->
            fun progress() = ((now() - word.startMs) / (word.endMs - word.startMs).coerceAtLeast(180).toFloat()).coerceIn(0f, 1f)
            val style = @Composable { modifier: Modifier ->
                Text(
                    word.text, fontSize = size.sp, lineHeight = (size * 1.28f).sp, fontWeight = FontWeight.Bold,
                    color = Color.White, modifier = modifier,
                )
            }
            if (!sweep) style(Modifier.graphicsLayer {
                if (!on) return@graphicsLayer
                val t = progress()
                val eased = t * t * (3f - 2f * t)
                alpha = .4f + .6f * eased
                translationY = -3.5.dp.toPx() * eased
            }) else Box(
                Modifier.graphicsLayer {
                    if (!on) return@graphicsLayer
                    val t = progress()
                    val eased = t * t * (3f - 2f * t)
                    translationY = -3.dp.toPx() * eased
                    scaleX = 1f + .035f * eased; scaleY = scaleX
                    transformOrigin = TransformOrigin(0f, 1f)
                }
            ) {
                style(Modifier.graphicsLayer { alpha = if (on) .36f else 1f })
                if (on) style(
                    Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                        drawContent()
                        /* a soft front, a little wider than a letter, running left to right */
                        val soft = 18.dp.toPx()
                        val front = progress() * (this.size.width + soft)
                        drawRect(
                            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = front - soft, endX = front),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun LyricsSettings(trackId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var failed by remember(trackId) { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { failed = !LyricsHub.importCustom(context, trackId, uri) }
    }
    fun browse() = pick.launch(arrayOf("*/*"))

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(.34f))
            .border(0.7.dp, Brush.verticalGradient(listOf(Color.White.copy(.34f), Color.White.copy(.06f))), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { } }
            .verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Title("Lyrics provider")
        Choices(LyricsProvider.entries, LyricsHub.provider, { it.label }) {
            LyricsHub.chooseProvider(it)
            if (it == LyricsProvider.CUSTOM && !LyricsHub.hasCustom(trackId)) browse()
        }
        if (LyricsHub.provider == LyricsProvider.CUSTOM) {
            val own = LyricsHub.hasCustom(trackId)
            Text(
                when {
                    failed -> "That file could not be read as lyrics"
                    own -> "Using your file for this song"
                    else -> "No file for this song yet (.lrc, .ttml, .txt)"
                },
                fontSize = 11.sp, color = Color.White.copy(.65f), modifier = Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(if (own) "Change file" else "Choose file") { browse() }
                if (own) Chip("Remove") { LyricsHub.removeCustom(trackId) }
            }
        }
        Title("Translate")
        Choices(LyricsHub.languages, LyricsHub.languages.firstOrNull { it.first == LyricsHub.language }, { it.second }) {
            LyricsHub.chooseLanguage(it.first)
        }
        Title("Show")
        Choices(listOf(true, false), LyricsHub.both, { if (it) "Original + translation" else "Translation only" }) { LyricsHub.chooseBoth(it) }
        Stepper("Lyrics size", LyricsHub.size) { LyricsHub.chooseSize(it) }
        Stepper("Current line size", LyricsHub.mainSize) { LyricsHub.chooseMainSize(it) }
        Title("Timing")
        Choices(listOf(true, false), LyricsHub.timed, { if (it) "Synced" else "Plain" }) { LyricsHub.chooseTimed(it) }
        Title("Transition")
        Choices(LyricsEffect.entries, LyricsHub.effect, { it.label }) { LyricsHub.chooseEffect(it) }
    }
}

@Composable
private fun Title(text: String) = Text(
    text, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 16.dp),
)

/* the row itself spans the card, so chips come and go at its edges */
@Composable
private fun <T> Choices(all: List<T>, picked: T?, label: (T) -> String, pick: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        all.forEach { item -> Chip(label(item), item == picked) { pick(item) } }
    }
}

@Composable
private fun Stepper(title: String, value: Float, set: (Float) -> Unit) {
    Row(
        Modifier.padding(end = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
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
