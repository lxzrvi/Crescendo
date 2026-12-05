@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.lxzrvi.crescendo.ui.home

import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.ArtworkEdgePalette
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.ui.theme.styledCorner
import com.lxzrvi.crescendo.ui.theme.AppText
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.Calendar
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.roundToInt
import kotlin.random.Random

private const val HERO_SOURCE_KEY = "hero-scene"
private const val HERO_FADE_MS = 1350

private data class HeroCover(val song: Song, val bitmap: Bitmap?, val edges: ArtworkEdgePalette?)

/** The cover, its artwork-derived ambience and text change together without an empty placeholder. */
@Composable
internal fun HomeHero(
    song: Song?,
    songs: List<Song>,
    carouselPosition: State<Float>,
    coverSize: Dp,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    profileName: String,
    greetingSeed: Long,
    shuffleEnabled: Boolean,
    animate: Boolean,
    liveBlur: Boolean,
    topChromeInset: Dp,
    canSwipe: Boolean,
    onPlay: (Song) -> Unit,
    onShuffle: () -> Unit,
    onDragStart: () -> Unit,
    onDragBy: (Float) -> Unit,
    onTrackDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onSwipe: (Int) -> Unit,
    quickContent: @Composable (HazeInput.Sources) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    // Exactly the size requested by HeroCylinder/SongArtwork, not a guessed 300dp.
    val heroPixels = with(LocalDensity.current) { coverSize.roundToPx() }
    var cover by remember { mutableStateOf<HeroCover?>(null) }
    LaunchedEffect(song, artwork, heroPixels) {
        if (song == null) {
            cover = null
        } else {
            // Keep the previous cover, labels and color until all of the next one is ready.
            val bitmap = artwork.load(song, heroPixels)
            val edges = bitmap?.let { artwork.edgePalette(song, it) }
            cover = HeroCover(song, bitmap, edges)
        }
    }
    // Load every carousel cover and edge palette at the exact size used to draw it.
    // Palette selection below then follows finger position, not a second timed animation.
    val palettes = remember(songs, artwork, heroPixels) { mutableStateMapOf<String, ArtworkEdgePalette?>() }
    LaunchedEffect(songs, artwork, heroPixels) {
        coroutineScope {
            songs.map { track -> async {
                val bitmap = artwork.load(track, heroPixels)
                palettes[track.id] = bitmap?.let { artwork.edgePalette(track, it) }
            } }.awaitAll()
        }
    }
    val fallback = remember(colors.primary, dark) { heroColors(emptyList(), null, colors.primary.toArgb(), dark) }
    val tones = remember(songs, palettes, colors.primary, dark) {
        derivedStateOf {
            songs.map { track ->
                val edge = palettes[track.id]
                val samples = edge?.let { it.swatches + listOf(it.left, it.right, it.top, it.bottom) }.orEmpty()
                heroColors(samples.distinct(), edge?.bottom, colors.primary.toArgb(), dark)
            }
        }
    }
    val mood = remember(tones, carouselPosition, fallback) {
        derivedStateOf { if (tones.value.isEmpty()) fallback else heroPaletteAt(carouselPosition.value, tones.value) }
    }
    // State is read in drawing so only the hero's small visual layers update while dragging.
    val ambientMain = remember(mood) { derivedStateOf { Color(mood.value.main) } }
    val ambientSecond = remember(mood) { derivedStateOf { Color(mood.value.second) } }
    val ambientThird = remember(mood) { derivedStateOf { Color(mood.value.third) } }
    val ambientFourth = remember(mood) { derivedStateOf { Color(mood.value.fourth) } }
    val ambientFifth = remember(mood) { derivedStateOf { Color(mood.value.fifth) } }
    val ambientLower = remember(mood) { derivedStateOf { Color(mood.value.lower) } }
    val titleColor = remember(mood) { derivedStateOf { Color(mood.value.title) } }
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) phase.floatValue = 0f else while (true) {
            // This very slow drift moves less than a pixel per tick; sampling it
            // at 12.5 Hz avoids constantly recapturing the whole glass backdrop.
            phase.floatValue = (SystemClock.elapsedRealtime() % 24_000L) / 24_000f
            delay(80L)
        }
    }

    val heroHaze = rememberHazeState()
    val heroInput = remember(heroHaze) {
        HazeInput.Sources(state = heroHaze, selection = HazeSourceSelection.All.where { it.key == HERO_SOURCE_KEY })
    }
    val buttonBlurStyle = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(16.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latestDragStart by rememberUpdatedState(onDragStart)
    val latestDragBy by rememberUpdatedState(onDragBy)
    val latestDragEnd by rememberUpdatedState(onDragEnd)
    var hour by remember { mutableIntStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(Unit) {
        while (true) {
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            delay(60_000)
        }
    }
    val greeting = remember(hour, greetingSeed) {
        val choices = homeGreetings(hour)
        choices[Random(greetingSeed xor hour.toLong()).nextInt(choices.size)]
    }
    val displayedSong = cover?.song
    val songOptions = LocalSongOptions.current
    val coverAnchor = remember { SongAnchor() }
    val playing = isPlaying && displayedSong?.id == currentSong?.id

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Leave a small breathing space at the right of the featured cover.
        val textWidth = (maxWidth - coverSize - ContentSidePadding * 2 - 12.dp).coerceAtLeast(100.dp)
        val playWidth = (textWidth - 50.dp).coerceIn(68.dp, 112.dp)
        val heroHeight = maxOf(326.dp, coverSize + 116.dp)
        Box(Modifier.fillMaxWidth()) {
            // The single source captures the blurred color field and the six real
            // covers, but never the buttons that sample it.
            Box(
                Modifier.matchParentSize()
                    .then(if (liveBlur) Modifier.hazeSource(state = heroHaze, zIndex = 0f, key = HERO_SOURCE_KEY) else Modifier),
            ) {
                Box(Modifier.matchParentSize().ambientCoverGlow(
                    ambientMain, ambientSecond, ambientThird, ambientFourth, ambientFifth, ambientLower, phase,
                ))
                if (displayedSong != null) {
                    Box(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth()
                            .height(topChromeInset + 30.dp).clipToBounds(),
                    ) {
                        SongArtwork(
                            displayedSong, artwork,
                            Modifier.fillMaxSize().graphicsLayer {
                                alpha = if (dark) 0.38f else 0.28f
                                scaleX = 1.08f
                                scaleY = 1.08f
                            },
                            coverSize,
                        )
                        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                            0f to colors.background.copy(alpha = if (dark) 0.12f else 0.06f),
                            0.62f to colors.background.copy(alpha = if (dark) 0.30f else 0.18f),
                            1f to colors.background.copy(alpha = if (dark) 0.58f else 0.44f),
                        )))
                    }
                }
                val coverPx = with(density) { coverSize.toPx() }.coerceAtLeast(1f)
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .padding(top = topChromeInset + 50.dp, end = 8.dp)
                        .size(coverSize)
                        .songAnchor(coverAnchor)
                        .combinedClickable(
                            role = Role.Button, onClickLabel = "Play featured song", onLongClickLabel = "Song options",
                            onClick = { displayedSong?.let(onPlay) },
                            onLongClick = if (songOptions == null || displayedSong == null) null
                                else { { songOptions.open(displayedSong, coverAnchor) } },
                        )
                        .semantics {
                            contentDescription = displayedSong?.let {
                                "Featured cover: ${it.title}" + if (canSwipe) ". Swipe to change." else ""
                            } ?: "Featured cover"
                            if (canSwipe) customActions = listOf(
                                CustomAccessibilityAction("Next featured song") { onSwipe(1); true },
                                CustomAccessibilityAction("Previous featured song") { onSwipe(-1); true },
                            )
                        }
                        .pointerInput(canSwipe, rtl, coverPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { if (canSwipe) latestDragStart() },
                                onHorizontalDrag = { change, amount ->
                                    if (canSwipe) {
                                        val direction = if (rtl) 1f else -1f
                                        // A short, natural finger swipe can reach the next slot.
                                        latestDragBy(direction * amount / (coverPx * 0.40f))
                                        change.consume()
                                    }
                                },
                                onDragCancel = { if (canSwipe) latestDragEnd() },
                                onDragEnd = { if (canSwipe) latestDragEnd() },
                            )
                        },
                ) {
                    HeroCylinder(songs, artwork, carouselPosition, coverSize, rtl)
                }
            }
            Column(Modifier.fillMaxWidth()) {
                // The hero item starts at the top of the viewport; inset only its controls/content.
                Spacer(Modifier.height(topChromeInset))
                Box(Modifier.fillMaxWidth().height(heroHeight)) {
                    Column(
                        Modifier.align(Alignment.TopStart)
                            .padding(start = ContentSidePadding, top = 0.dp, end = 58.dp),
                    ) {
                        Text("${greeting.first}, $profileName", color = colors.onBackground,
                            fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(greeting.second, color = colors.onBackground.copy(alpha = 0.62f),
                            fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(
                        Modifier.align(Alignment.TopStart)
                            .padding(start = ContentSidePadding + 8.dp, top = 78.dp)
                            .width(textWidth).height(126.dp),
                    ) {
                        AnimatedContent(
                            targetState = cover,
                            transitionSpec = {
                                fadeIn(tween(HERO_FADE_MS, easing = FastOutSlowInEasing)) togetherWith
                                    fadeOut(tween(HERO_FADE_MS, easing = FastOutSlowInEasing))
                            },
                            label = "featuredDetails",
                        ) { visual ->
                            visual?.song?.let { featured ->
                                Column {
                                    Text("TOP PICK", color = titleColor.value, fontSize = 10.sp,
                                        letterSpacing = 1.3.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(7.dp))
                                    Text(featured.title, color = colors.onBackground, style = AppText.heroTitle,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(featured.artist, color = colors.onBackground.copy(alpha = 0.72f),
                                        style = AppText.heroArtist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    val meta = listOfNotNull(featured.genre, formatSongDuration(featured.durationMs)).joinToString(" · ")
                                    if (meta.isNotEmpty()) Text(meta, color = colors.onBackground.copy(alpha = 0.50f),
                                        fontSize = 11.sp, lineHeight = 15.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                    }
                    if (songs.isNotEmpty()) {
                        HeroProgressPill(
                            count = songs.size, position = carouselPosition, input = heroInput,
                            style = buttonBlurStyle, liveBlur = liveBlur, rtl = rtl,
                            onDragStart = onDragStart, onTrackDrag = onTrackDrag, onDragEnd = onDragEnd,
                            onSwipe = onSwipe,
                            // Keep the short track centered under the actual artwork,
                            // while retaining a much taller finger target.
                            modifier = Modifier.align(Alignment.TopEnd)
                                .padding(top = 56.dp + coverSize,
                                    end = 8.dp + coverSize * 0.20f)
                                .width(coverSize * 0.60f).height(30.dp),
                        )
                    }
                    if (displayedSong != null) {
                        Row(
                            Modifier.align(Alignment.TopStart)
                                .padding(start = ContentSidePadding + 8.dp, top = 230.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HeroBlurButton(
                                onClick = { onPlay(displayedSong) },
                                description = if (playing) "Pause ${displayedSong.title}" else "Play ${displayedSong.title}",
                                input = heroInput, style = buttonBlurStyle, liveBlur = liveBlur, dark = dark,
                                modifier = Modifier.width(playWidth).height(42.dp),
                            ) {
                                Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = null, tint = colors.onBackground, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (playing) "Pause" else "Play", color = colors.onBackground,
                                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            HeroBlurButton(
                                onClick = onShuffle,
                                description = if (shuffleEnabled) "Turn shuffle off" else "Shuffle songs",
                                input = heroInput, style = buttonBlurStyle, liveBlur = liveBlur, dark = dark,
                                modifier = Modifier.size(42.dp), highlight = if (shuffleEnabled) colors.primary else null,
                            ) {
                                Icon(painterResource(R.drawable.ic_shuffle), contentDescription = null,
                                    tint = colors.onBackground, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
                quickContent(heroInput)
            }
        }
    }
}

/** Perspective cylinder: real side and rear covers remain softly blurred and faded. */
@Composable
private fun HeroCylinder(
    songs: List<Song>,
    artwork: AlbumArtworkLoader,
    position: State<Float>,
    coverSize: Dp,
    rtl: Boolean,
) {
    val count = songs.size
    if (count == 0) return
    val density = LocalDensity.current
    val coverPx = with(density) { coverSize.toPx() }
    val radius = if (count > 1) coverPx / (2f * sin(PI.toFloat() / count)) else 0f
    val cardCorner = styledCorner(14.dp)
    val roundedCard = remember(cardCorner) { RoundedCornerShape(cardCorner) }
    songs.forEachIndexed { index, song ->
        key(song.id) {
            // zIndex follows depth so a rear card can never paint over the front.
            val motion = carouselCardMotion(index, position.value, count)
            Box(
                Modifier.fillMaxSize().zIndex(motion.depth).graphicsLayer {
                    val mirror = if (rtl) -1f else 1f
                    translationX = sin(motion.angleRadians) * radius * mirror
                    rotationY = -motion.angleRadians * 180f / PI.toFloat() * mirror
                    cameraDistance = coverPx * 8f
                    val scale = 0.70f + 0.30f * motion.depth
                    scaleX = scale
                    scaleY = scale
                    alpha = motion.alpha
                    // Keep one effect installed on API 31+; only its radius varies
                    // continuously so changing depth cannot pop the graphics layer.
                    val blur = (0.10f + (1f - motion.depth) * 8.dp.toPx())
                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                        BlurEffect(blur, blur, TileMode.Decal) else null
                    shape = roundedCard
                    clip = true
                },
            ) { SongArtwork(song, artwork, Modifier.fillMaxSize(), coverSize) }
        }
    }
}

/** A source-blurred, borderless pill; dragging or tapping it seeks the carousel. */
@Composable
private fun HeroProgressPill(
    count: Int,
    position: State<Float>,
    input: HazeInput.Sources,
    style: HazeBlurStyle,
    liveBlur: Boolean,
    rtl: Boolean,
    onDragStart: () -> Unit,
    onTrackDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onSwipe: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestStart by rememberUpdatedState(onDragStart)
    val latestDrag by rememberUpdatedState(onTrackDrag)
    val latestEnd by rememberUpdatedState(onDragEnd)
    val foreground = MaterialTheme.colorScheme.onBackground
    var pressed by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(
        targetValue = if (pressed) 12.dp else 7.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f),
        label = "featuredProgressThickness",
    )
    BoxWithConstraints(
        modifier = modifier.semantics {
            contentDescription = "Featured songs progress, drag to change"
            if (count > 1) customActions = listOf(
                CustomAccessibilityAction("Next featured song") { onSwipe(1); true },
                CustomAccessibilityAction("Previous featured song") { onSwipe(-1); true },
            )
        }.pointerInput(count, rtl) {
            if (count > 1) awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                pressed = true
                latestStart()
                fun seek(x: Float) {
                    val thumb = size.width / count.toFloat() * 0.68f
                    latestDrag(heroTrackFraction(x, size.width.toFloat(), thumb, rtl))
                }
                seek(down.position.x)
                down.consume()
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) break
                        seek(change.position.x)
                        change.consume()
                    }
                } finally {
                    pressed = false
                    latestEnd()
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }
        val thumbWidth = if (count <= 1) maxWidth else maxWidth / count.toFloat() * 0.68f
        val thumbPx = with(density) { thumbWidth.toPx() }
        Box(Modifier.fillMaxWidth().height(trackHeight).clip(RoundedCornerShape(50))
            .then(if (liveBlur) Modifier.hazeBlur(input = input, style = style,
                performanceMode = HazePerformanceMode.Performance) else Modifier)
            .background(foreground.copy(alpha = 0.15f)).clipToBounds()) {
            // The first and last slots touch the actual ends. Copies make the
            // last-to-first turn continuous instead of snapping across the bar.
            val copies = if (count > 1) listOf(-1, 0, 1) else listOf(0)
            copies.forEach { copy ->
                Box(Modifier.width(thumbWidth).fillMaxSize().graphicsLayer {
                    val absolute = heroThumbStart(position.value, count, trackWidthPx, thumbPx, copy, rtl)
                    // Box's Start is already on the right in RTL; convert the
                    // absolute physical position into a layer translation.
                    translationX = absolute - if (rtl) (trackWidthPx - thumbPx) else 0f
                }.clip(RoundedCornerShape(50)).background(foreground.copy(alpha = 0.58f)))
            }
        }
    }
}

/** Blurred live pixels with a subtle tint: no lens, refraction, specular effect or border. */
@Composable
private fun HeroBlurButton(
    onClick: () -> Unit,
    description: String,
    input: HazeInput.Sources,
    style: HazeBlurStyle,
    liveBlur: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
    highlight: Color? = null,
    content: @Composable () -> Unit,
) {
    val tint = highlight?.copy(alpha = if (dark) 0.24f else 0.20f)
        ?: if (dark) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.50f)
    Box(
        modifier = modifier.clip(RoundedCornerShape(50))
            .then(if (liveBlur) Modifier.hazeBlur(input = input, style = style,
                performanceMode = HazePerformanceMode.Performance) else Modifier)
            .background(tint)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) { content() }
    }
}

internal fun homeGreetings(hour: Int): List<Pair<String, String>> {
    val anytime = listOf(
        "Hello" to "A little music goes a long way.",
        "What's up" to "Find the sound that fits your day.",
        "Hey there" to "Something good is waiting to play.",
        "Welcome back" to "Your music is right where you left it.",
        "Good to see you" to "Let's find your next favorite.",
        "Ready to listen" to "Pick a song and settle in.",
        "Here for the music" to "There's always a song for this moment.",
        "Nice to see you" to "Let's make this moment sound better.",
        "Take a breath" to "Let the music do the rest.",
        "Find your rhythm" to "Your soundtrack starts here.",
        "Let's press play" to "A good song can change everything.",
        "How's it going" to "There's a song for every mood.",
    )
    val timely = when (hour) {
        in 5..11 -> listOf("Good morning" to "A fresh start, one song at a time.",
            "Rise and shine" to "Start the day on a good note.")
        in 12..16 -> listOf("Good afternoon" to "Find a little rhythm in your day.",
            "Taking a break" to "Make a little time for music.")
        in 17..21 -> listOf("Good evening" to "Unwind to something you love.",
            "Winding down" to "Find a softer soundtrack.")
        else -> listOf("Working late" to "Here's something to keep you company.",
            "Still up" to "Let the night have its own soundtrack.",
            "Good night" to "A softer soundtrack for tonight.")
    }
    return anytime + timely
}

/** A many-hued, soft organic field that fades unevenly through Quick Picks. */
private fun Modifier.ambientCoverGlow(
    main: State<Color>,
    second: State<Color>,
    third: State<Color>,
    fourth: State<Color>,
    fifth: State<Color>,
    lower: State<Color>,
    phase: State<Float>,
): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        // One continuous alpha bitmap avoids the seams caused by tiled strips.
        val maskWidth = 128
        val maskHeight = 256
        val pixels = IntArray(maskWidth * maskHeight) { index ->
            val x = (index % maskWidth).toFloat() / (maskWidth - 1)
            val y = (index / maskWidth).toFloat() / (maskHeight - 1)
            val alpha = (heroBackdropAlpha(x, y) * 255f).roundToInt().coerceIn(0, 255)
            (alpha shl 24) or 0x00ffffff
        }
        val mask = Bitmap.createBitmap(pixels, maskWidth, maskHeight, Bitmap.Config.ARGB_8888).asImageBitmap()
        val destination = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
        onDrawWithContent {
            drawContent()
            drawImage(mask, dstSize = destination, blendMode = BlendMode.DstIn, filterQuality = FilterQuality.Low)
        }
    }
    // Broad radial color fields are already soft: avoid a full-screen 52dp
    // RenderEffect on every animated frame, especially under live glass.
    .drawWithCache {
        val colors = listOf(main.value, second.value, third.value, fourth.value, fifth.value, lower.value)
        val base = Brush.linearGradient(
            listOf(colors[0], colors[4], colors[5]),
            start = Offset(size.width * 0.05f, 0f), end = Offset(size.width * 0.78f, size.height),
        )
        data class Field(val brush: Brush, val direction: Float)
        fun field(index: Int, cx: Float, cy: Float, radius: Float, direction: Float): Field {
            val color = colors[index]
            return Field(Brush.radialGradient(
                0f to color.copy(alpha = 0.84f),
                0.38f to color.copy(alpha = 0.58f),
                0.74f to color.copy(alpha = 0.16f),
                1f to color.copy(alpha = 0f),
                center = Offset(cx * size.width, cy * size.height),
                radius = (maxOf(size.width, size.height * 0.68f) * radius).coerceAtLeast(1f),
            ), direction)
        }
        val fields = listOf(
            field(1, 0.90f, 0.08f, 0.90f, 1f),
            field(2, 0.08f, 0.23f, 0.82f, -1f),
            field(3, 0.75f, 0.39f, 0.92f, 0.7f),
            field(4, 0.12f, 0.54f, 0.86f, -0.7f),
            field(5, 0.78f, 0.69f, 0.83f, 0.5f),
        )
        onDrawBehind {
            drawRect(base)
            val drift = sin(phase.value * 2f * PI.toFloat()) * minOf(size.width, size.height) * 0.018f
            fields.forEach { field ->
                translate(left = drift * field.direction, top = drift * field.direction * 0.6f) {
                    // Overscan so moving a gradient never exposes a hard screen edge.
                    drawRect(field.brush, topLeft = Offset(-size.width, -size.height),
                        size = Size(size.width * 3f, size.height * 3f))
                }
            }
        }
    }
