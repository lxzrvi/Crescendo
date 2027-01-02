package com.lxzrvi.crescendo.ui.nowplaying

import kotlin.math.abs
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.height
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Density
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

/** True while a lyrics tool is up: the player's controls then stay where they are. */
internal var lyricsToolOpen by mutableStateOf(false)
    private set

/**
 * A blur that never ends in a hard line: the picture fades out past its own edge. The layer is as big
 * as what is padded inside it, so give it that room.
 */
internal fun Modifier.softBlur(radius: Density.() -> Float) = graphicsLayer {
    val r = radius()
    renderEffect = if (Build.VERSION.SDK_INT >= 31 && r > .4f) BlurEffect(r, r, TileMode.Decal) else null
    clip = false
}

@Composable
fun Lyrics(model: NowPlayingModel, height: Dp, shown: Boolean = true, under: Dp = 0.dp) {
    var tool by remember { mutableStateOf(Tool.None) }
    LaunchedEffect(model.wantTiming) {
        if (model.wantTiming) { tool = Tool.Timing; model.wantTiming = false }
    }
    BackHandler(shown && tool != Tool.None) { tool = Tool.None }
    LaunchedEffect(shown) { if (!shown) tool = Tool.None }
    SideEffect { if (shown || tool == Tool.None) lyricsToolOpen = shown && tool != Tool.None }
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
                else Styled { LyricLines(model, height, trackId, under) }
            }
            androidx.compose.animation.AnimatedVisibility(
                tool == Tool.Timing, Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(220)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 },
            ) { Timing(trackId) }
            androidx.compose.animation.AnimatedVisibility(
                tool == Tool.Settings, Modifier.fillMaxSize(),
                enter = fadeIn(tween(240)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 10 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 10 },
            ) {
                /* a tap beside the card puts it away */
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { tool = Tool.None } }.padding(bottom = under)) { LyricsSettings(trackId) }
            }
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
private fun LyricLines(model: NowPlayingModel, height: Dp, trackId: String, under: Dp) {
    val lines = model.lines
    val state = rememberLazyListState()
    val line by remember(lines) { derivedStateOf { model.lineAt() } }
    val dragged by state.interactionSource.collectIsDraggedAsState()
    var free by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) free = true else if (free) { delay(2500); free = false } }
    /* a near line glides with a soft spring; only a far jump uses the list's own scrolling */
    LaunchedEffect(line, free, lines.size) {
        if (!model.synced || free || lines.isEmpty()) return@LaunchedEffect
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

    if (!model.synced && model.lyrics != null) {
        LazyColumn(
            state = state, modifier = Modifier.fillMaxSize().softEdges(under > 0.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 80.dp + under),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (failed) item { Text("Translation is not available right now", fontSize = 12.sp, color = Color.White.copy(.6f)) }
            itemsIndexed(lines) { i, item ->
                val other = translated?.getOrNull(i)?.takeIf { it.isNotBlank() && !it.equals(item.text, true) }
                val size = LyricsHub.size
                Column {
                    val shownText = if (other != null && !LyricsHub.both) other else item.text
                    Text(shownText, fontSize = size.sp, lineHeight = leading(shownText, size), style = unclipped(), fontWeight = FontWeight.SemiBold, color = Color.White.copy(.92f))
                    if (other != null && LyricsHub.both) Text(other, fontSize = (size * .72f).sp, lineHeight = leading(other, size * .72f), style = unclipped(), color = Color.White.copy(.62f))
                }
            }
        }
        return
    }

    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize().softEdges(under > 0.dp),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = height * .16f, bottom = height * .7f),
    ) {
        if (failed) item { Text("Translation is not available right now", fontSize = 12.sp, color = Color.White.copy(.6f)) }
        itemsIndexed(lines) { i, item ->
            val on = i == line
            /* sharp where it is sung, soft beside it, softer the further away */
            val far = (abs(i - line) - 1).coerceAtLeast(0)
            val blur by animateDpAsState(if (on || free) 0.dp else (2.2f + 1.5f * far).coerceAtMost(7f).dp, tween(760, easing = Flow), label = "blur")
            val alpha by animateFloatAsState(if (on) 1f else if (free) .6f else .36f, tween(680, easing = Flow), label = "alpha")
            val scale by animateFloatAsState(if (on) 1f else rest, spring(.82f, 90f), label = "scale")
            /* 1 → 0 as this line takes over */
            val enter = remember { Animatable(0f) }
            LaunchedEffect(on, effect) {
                val motion: AnimationSpec<Float>? = when (effect) {
                    LyricsEffect.SLIDE, LyricsEffect.FLIP -> tween(640, easing = Flow)
                    LyricsEffect.FOCUS -> tween(700, easing = Flow)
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
                    .graphicsLayer {
                        val v = enter.value
                        this.alpha = alpha * (1f - .5f * v.coerceIn(0f, 1f))
                        if (effect == LyricsEffect.SLIDE) translationY = v * 22.dp.toPx()
                        if (effect == LyricsEffect.FLIP) { rotationX = -75f * v; cameraDistance = 14f * density }
                        val grow = if (effect == LyricsEffect.BOUNCE) scale * (1f - .16f * v) else scale
                        scaleX = grow; scaleY = grow; transformOrigin = TransformOrigin(0f, .5f)
                    }
                    .softBlur { (if (effect == LyricsEffect.FOCUS) blur + 9.dp * enter.value.coerceIn(0f, 1f) else blur).toPx() }
                    /* room inside the blurred layer, so the blur has somewhere to fade out */
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                if ((effect == LyricsEffect.WORDS || effect == LyricsEffect.SWEEP) && model.synced && first == item.text) {
                    Words(item, lines.getOrNull(i + 1)?.startMs, on, main, effect == LyricsEffect.SWEEP) { model.lyricTime() }
                } else {
                    Text(first, fontSize = main.sp, lineHeight = leading(first, main), fontWeight = FontWeight.Bold, color = Color.White, style = unclipped())
                }
                if (other != null && LyricsHub.both) Text(
                    other, fontSize = (main * .62f).sp, lineHeight = leading(other, main * .62f), style = unclipped(), fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(.72f), modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

/** Hindi and its neighbours stack marks above and below the letters, so their lines need more room. */
internal fun leading(text: String, size: Float): TextUnit =
    (size * if (text.any { it.code in 0x0900..0x0DFF }) 1.7f else 1.3f).sp

/** Keeps the space above the first line and under the last, where those marks sit. */
internal val Unclipped = TextStyle(
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    platformStyle = PlatformTextStyle(includeFontPadding = true),
)

@Composable
internal fun unclipped(): TextStyle = LocalTextStyle.current.merge(Unclipped)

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

private val Flow = CubicBezierEasing(.33f, 0f, .15f, 1f)

/** How high a word stands: it starts rising a little early and settles late, so neighbours move like one wave. */
private fun swell(word: LyricWord, now: Long): Float {
    val t = ((now - word.startMs + 180) / (word.endMs - word.startMs + 460).coerceAtLeast(520).toFloat()).coerceIn(0f, 1f)
    return t * t * t * (t * (t * 6f - 15f) + 10f)
}

/** Each word lifts as it is sung; with [sweep] clear white also flows across its letters. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Words(line: LyricLine, nextStart: Long?, on: Boolean, size: Float, sweep: Boolean, now: () -> Long) {
    val words = remember(line, nextStart) { timing(line, nextStart) }
    FlowRow(Modifier.fillMaxWidth()) {
        words.forEach { word ->
            fun progress() = ((now() - word.startMs) / (word.endMs - word.startMs).coerceAtLeast(180).toFloat()).coerceIn(0f, 1f)
            val style = @Composable { modifier: Modifier ->
                Text(
                    word.text, fontSize = size.sp, lineHeight = leading(word.text, size), fontWeight = FontWeight.Bold,
                    color = Color.White, style = unclipped(), modifier = modifier,
                )
            }
            if (!sweep) style(Modifier.graphicsLayer {
                if (!on) return@graphicsLayer
                val t = progress()
                val eased = t * t * (3f - 2f * t)
                alpha = .4f + .6f * eased
                translationY = -3.5.dp.toPx() * swell(word, now())
            }) else Box(
                Modifier.graphicsLayer {
                    if (!on) return@graphicsLayer
                    val eased = swell(word, now())
                    translationY = -3.dp.toPx() * eased
                    scaleX = 1f + .03f * eased; scaleY = scaleX
                    transformOrigin = TransformOrigin(0f, 1f)
                }
            ) {
                style(Modifier.graphicsLayer { alpha = if (on) .36f else 1f })
                if (on) style(
                    Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                        drawContent()
                        /* a soft front, a little wider than a letter, running left to right */
                        val soft = 42.dp.toPx()
                        val front = progress() * (this.size.width + soft)
                        drawRect(
                            Brush.horizontalGradient(
                                0f to Color.Black, .3f to Color.Black.copy(.82f), .7f to Color.Black.copy(.2f), 1f to Color.Transparent,
                                startX = front - soft, endX = front,
                            ),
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

    val offset = LyricsHub.offset(trackId)
    /* as tall as what is in it, and no taller; it scrolls only when the screen is shorter */
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(Color.Black.copy(.34f))
            .border(0.7.dp, Brush.verticalGradient(listOf(Color.White.copy(.34f), Color.White.copy(.06f))), RoundedCornerShape(22.dp))
            .pointerInput(Unit) { detectTapGestures { } }
            .verticalScroll(rememberScrollState()).padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Stepper(
            "Timing", (if (offset > 0) "+" else "") + "${offset / 1000f}s",
            { LyricsHub.setOffset(trackId, offset - 500) }, { LyricsHub.setOffset(trackId, offset + 500) },
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        )
        if (offset.toInt() != 0) Pick("Reset timing", false, Modifier.fillMaxWidth().padding(horizontal = 14.dp)) { LyricsHub.setOffset(trackId, 0) }
        Choices("Source", LyricsProvider.entries, LyricsHub.provider, { it.label }) {
            LyricsHub.chooseProvider(it)
            if (it == LyricsProvider.CUSTOM && !LyricsHub.hasCustom(trackId)) browse()
        }
        if (LyricsHub.provider == LyricsProvider.CUSTOM) {
            val own = LyricsHub.hasCustom(trackId)
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(
                    when {
                        failed -> "That file could not be read as lyrics"
                        own -> "Using your file for this song"
                        else -> "No file for this song yet (.lrc, .ttml, .txt)"
                    },
                    fontSize = 11.sp, color = Color.White.copy(.65f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pick(if (own) "Change file" else "Choose file", false, Modifier.weight(1f)) { browse() }
                    if (own) Pick("Remove", false, Modifier.weight(1f)) { LyricsHub.removeCustom(trackId) }
                }
            }
        }
        Choices("Timed", listOf(true, false), LyricsHub.timed, { if (it) "Synced" else "Plain" }) { LyricsHub.chooseTimed(it) }
        Choices("Motion", LyricsEffect.entries, LyricsHub.effect, { it.label }) { LyricsHub.chooseEffect(it) }
        Choices("Colour", LyricsColours, LyricsColours.firstOrNull { it.second == LyricsHub.colour }, { it.first }) { LyricsHub.chooseColour(it.second) }
        Choices("Style", listOf(false, true), LyricsHub.italic, { if (it) "Italic" else "Straight" }) { LyricsHub.chooseItalic(it) }
        Choices("Translate", LyricsHub.languages, LyricsHub.languages.firstOrNull { it.first == LyricsHub.language }, { it.second }) {
            LyricsHub.chooseLanguage(it.first)
        }
        if (LyricsHub.language.isNotBlank()) Choices("Show", listOf(true, false), LyricsHub.both, { if (it) "Both" else "Translation" }) { LyricsHub.chooseBoth(it) }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Stepper("Line size", "${LyricsHub.size.roundToInt()}", { LyricsHub.chooseSize(LyricsHub.size - 1) }, { LyricsHub.chooseSize(LyricsHub.size + 1) }, Modifier.weight(1f))
            Stepper("Current size", "${LyricsHub.mainSize.roundToInt()}", { LyricsHub.chooseMainSize(LyricsHub.mainSize - 1) }, { LyricsHub.chooseMainSize(LyricsHub.mainSize + 1) }, Modifier.weight(1f))
        }
    }
}

private val LyricsColours = listOf("White" to 0, "Gold" to 0xFFFFD66B.toInt(), "Mint" to 0xFF8CF5C8.toInt(), "Sky" to 0xFF8FD3FF.toInt(), "Rose" to 0xFFFF9EC4.toInt())

/** The chosen colour and slant, laid over every line. */
@Composable
private fun Styled(content: @Composable () -> Unit) {
    val colour = LyricsHub.colour
    val tint = if (colour == 0) Modifier else Modifier
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(Color(colour), blendMode = BlendMode.Modulate)
        }
    val style = LocalTextStyle.current.let { if (LyricsHub.italic) it.merge(TextStyle(fontStyle = FontStyle.Italic)) else it }
    Box(Modifier.fillMaxSize().then(tint)) { CompositionLocalProvider(LocalTextStyle provides style, content = content) }
}

@Composable
private fun Title(text: String) = Text(
    text, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(.6f), maxLines = 1,
    modifier = Modifier.padding(bottom = 7.dp),
)

/** A button of the card: one height and one corner for all of them. */
@Composable
private fun Pick(label: String, on: Boolean, modifier: Modifier = Modifier, click: () -> Unit) {
    Box(
        modifier.height(36.dp).clip(RoundedCornerShape(12.dp)).background(if (on) Color.White else Color.White.copy(.12f))
            .clickable(onClick = click).padding(horizontal = 14.dp),
        Alignment.Center,
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.Black else Color.White, maxLines = 1)
    }
}

/* the name on top, its options under it: a few share the width, many wrap */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(title: String, all: List<T>, picked: T?, label: (T) -> String, pick: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Title(title)
        if (all.size <= 3) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { item -> Pick(label(item), item == picked, Modifier.weight(1f)) { pick(item) } }
        } else FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { item -> Pick(label(item), item == picked) { pick(item) } }
        }
    }
}

@Composable
private fun Stepper(title: String, value: String, down: () -> Unit, up: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Title(title)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Pick("−", false, click = down)
            Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Pick("+", false, click = up)
        }
    }
}

/** Soft top and bottom edges. */
private fun Modifier.softEdges(runOn: Boolean) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val top = (48.dp.toPx() / size.height).coerceIn(0f, .4f)
        drawRect(
            Brush.verticalGradient(
                0f to Color.Transparent, top * .5f to Color.Black.copy(.45f), top to Color.Black,
                (if (runOn) .94f else .76f) to Color.Black, (if (runOn) .98f else .9f) to Color.Black.copy(.4f), 1f to Color.Transparent,
            ),
            blendMode = BlendMode.DstIn,
        )
    }
