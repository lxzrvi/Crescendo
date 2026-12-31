package com.lxzrvi.crescendo.ui.detail

/*
 * The long-press system, laid out after BitChord's (GPL-3.0, TeamBitChord/BitChord):
 * the held item itself is lifted on a plate, the page blurs behind it and an iOS-style menu opens
 * beside it; a button gets the same menu as a popover.
 */

import com.lxzrvi.crescendo.data.MediaCard
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.ColumnScope
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.data.Reque
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import com.composables.icons.lucide.Lucide
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.SleepTimer
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.music.formatDuration
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ------------------------------------------------------------------ holding

/** The held item: its own picture and where it was on screen. */
internal class HeldRequest(
    val track: Track, val bounds: Rect, val image: ImageBitmap, val dark: Boolean, val source: Any, val corner: Dp? = null,
    /** Set when an artist, album or playlist is held instead of a song. */
    val card: MediaCard? = null,
)

internal object SongZoom {
    var request by mutableStateOf<HeldRequest?>(null)
        private set

    fun show(next: HeldRequest) { if (request == null) request = next }
    fun clear() { request = null }
}

internal class Hold(val modifier: Modifier, private val lift: (Track, MediaCard?) -> Unit) {
    fun open(track: Track) = lift(track, null)
    fun openCard(card: MediaCard) {
        if (card is MediaCard.Song) open(card.track)
        else lift(Track(card.id, card.title, card.subtitle, thumbnail = card.thumbnail), card)
    }
}

/** Put [Hold.modifier] after the clickable of the whole item and call [Hold.open] from its long press. */
@Composable
internal fun rememberHold(dark: Boolean, corner: Dp? = null): Hold {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val source = remember { Any() }
    val modifier = remember(layer) {
        Modifier
            .onGloballyPositioned { coords[0] = it }
            .drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                /* while it is lifted, the place it left is empty */
                if (SongZoom.request?.source !== source) drawLayer(layer)
            }
    }
    return Hold(modifier) { track, card ->
        val at = coords[0]?.takeIf { it.isAttached } ?: return@Hold
        /* the whole item, even the part that is off screen */
        val bounds = Rect(at.positionInRoot(), at.size.toSize())
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            runCatching { layer.toImageBitmap() }.getOrNull()?.let { SongZoom.show(HeldRequest(track, bounds, it, dark, source, corner, card)) }
        }
    }
}

// ------------------------------------------------------------------ look

internal class MenuColors(val fill: Color, val rim: Color, val label: Color, val secondary: Color, val separator: Color, val pressed: Color)

internal val DarkMenu = MenuColors(
    Color(0xFF1C1C1E), Color.White.copy(.10f), Color.White.copy(.92f), Color.White.copy(.60f),
    Color.White.copy(.10f), Color.White.copy(.10f),
)
internal val LightMenu = MenuColors(
    Color(0xFFF6F6F7), Color.Black.copy(.06f), Color(0xFF1A1A1A), Color(0xFF1A1A1A).copy(.55f),
    Color.Black.copy(.09f), Color.Black.copy(.07f),
)

private val PanelShape = RoundedCornerShape(30.dp)
private val PanelWidth = 256.dp
private val Accent = Color(0xFFFF5C7A)

/* no shadow under translucent glass: it shows through as a second box */
private fun Modifier.panel(colors: MenuColors, haze: HazeState?): Modifier =
    clip(PanelShape)
        .then(
            if (haze == null || !UiPrefs.liquid) Modifier.background(colors.fill)
            else Modifier.hazeEffect(
                haze,
                HazeStyle(
                    backgroundColor = colors.fill, tints = listOf(HazeTint(colors.fill.copy(.62f))),
                    blurRadius = 24.dp, noiseFactor = 0f, fallbackTint = HazeTint(colors.fill.copy(.95f)),
                )
            )
        )
        .border(0.5.dp, colors.rim, PanelShape)

// ------------------------------------------------------------------ the menu

/** A row that only the player's menu has. */
internal class MenuExtra(val icon: ImageVector, val label: String, val act: () -> Unit)

private enum class Page { Main, Playlists, Info, Sleep }

@Composable
private fun SongMenu(
    track: Track,
    colors: MenuColors,
    onStartRadio: () -> Unit,
    onOpenArtist: (String) -> Unit,
    close: (then: () -> Unit) -> Unit,
    player: Boolean,
    onLyricsOffset: (() -> Unit)?,
    extras: List<MenuExtra>,
    onNotInterested: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var page by remember { mutableStateOf(Page.Main) }
    var note by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    BackHandler(page != Page.Main) { page = Page.Main }

    /* stays a moment so the answer can be read, then the menu leaves */
    fun done(message: String) {
        note = message
        scope.launch { delay(600); close {} }
    }

    @Composable
    fun back(title: String) = MenuRow(colors, Ios.ChevronLeft, title) { page = Page.Main }

    note?.let {
        Text(it, color = colors.secondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
    }

    when (page) {
        Page.Main -> {
            val liked = Favorites.has(track.id)
            val downloaded = Downloads.has(track.id)
            Row(Modifier.fillMaxWidth().height(66.dp).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                QuickAction(colors, Ios.Heart, "Like", if (liked) Accent else null) {
                    done(if (Favorites.toggle(track)) "Added to Liked" else "Removed from Liked")
                }
                QuickAction(colors, Ios.Share, "Share", null) {
                    close { share(context, "${track.title} - ${track.artist}", "https://music.youtube.com/watch?v=${track.id}") }
                }
            }
            if (LocalStore.history.any { it.id == track.id }) {
                Separator(colors)
                MenuRow(colors, Ios.History, "Remove from history") { LocalStore.forget(track.id); done("Removed") }
            }
            Separator(colors)
            MenuRow(colors, Ios.ListPlus, "Add to playlist") { page = Page.Playlists }
            Separator(colors)
            MenuRow(colors, Ios.Radio, "Start radio") { close(onStartRadio) }
            if (!player) {
                MenuRow(colors, Ios.ListStart, "Play next") { CRIPlayerManager.playNext(track); done("Plays next") }
                MenuRow(colors, Ios.ListEnd, "Add to queue") { CRIPlayerManager.enqueue(listOf(track)); done("Added to queue") }
            }
            if (downloaded) MenuRow(colors, Ios.Trash, "Saved to downloads", value = "Delete") {
                Downloads.remove(track.id); done("Download removed")
            } else MenuRow(colors, Ios.Download, if (track.id in Downloads.busy) "Downloading…" else "Download") {
                Downloads.download(track) { note = it }
            }
            MenuRow(colors, Ios.ThumbsDown, "Not interested") {
                if (onNotInterested != null) onNotInterested() else { Reque.block(track.id, track.artist); done("You will see it less") }
            }
            Separator(colors)
            val artist = track.artist.substringBefore(",").trim()
            if (artist.isNotEmpty()) MenuRow(colors, Ios.User, "Open artist", description = track.artist) { close { onOpenArtist(artist) } }
            MenuRow(colors, Ios.Info, "Song info") { page = Page.Info }
            if (player) {
                Separator(colors)
                MenuRow(colors, Ios.Moon, "Sleep timer", value = SleepTimer.label) { page = Page.Sleep }
                onLyricsOffset?.let { MenuRow(colors, Ios.Clock, "Lyrics offset") { close(it) } }
                extras.forEach { extra -> MenuRow(colors, extra.icon, extra.label) { close(extra.act) } }
            }
        }
        Page.Playlists -> {
            fun put(id: String, name: String) = done(if (LocalStore.add(id, track)) "Added to $name" else "Already in $name")
            back("Add to playlist")
            Separator(colors)
            MenuRow(colors, Ios.Plus, "New playlist") { LocalStore.create().let { put(it.id, it.name) } }
            LocalStore.playlists.forEach { list -> MenuRow(colors, Ios.ListMusic, list.name) { put(list.id, list.name) } }
        }
        Page.Info -> {
            back("Song info")
            Separator(colors)
            listOfNotNull(
                "Title" to track.title,
                "Artist" to track.artist,
                track.album?.let { "Album" to it },
                track.durationSeconds?.let { "Duration" to formatDuration(it) },
                "Video ID" to track.id,
            ).forEach { (name, value) ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(name, color = colors.secondary, fontSize = 12.sp)
                    Text(value, color = colors.label, fontSize = 15.sp)
                }
            }
        }
        Page.Sleep -> {
            back("Sleep timer")
            Separator(colors)
            MenuRow(colors, Ios.Disc, "After this song") { SleepTimer.afterSong(); done("Pauses after this song") }
            listOf(5, 15, 30, 45, 60).forEach { minutes ->
                MenuRow(colors, Ios.Clock, if (minutes == 60) "1 hour" else "$minutes minutes") {
                    SleepTimer.after(minutes); done("Pauses in $minutes min")
                }
            }
            if (SleepTimer.label != null) MenuRow(colors, Ios.Trash, "Turn off timer") { SleepTimer.off(); done("Timer off") }
        }
    }
}

@Composable
private fun RowScope.QuickAction(colors: MenuColors, icon: ImageVector, label: String, tint: Color?, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp))
            .background(if (pressed) colors.pressed else Color.Transparent)
            .clickable(interaction, null, onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = tint ?: colors.label, modifier = Modifier.size(23.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = colors.label, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun Separator(colors: MenuColors) {
    Box(Modifier.fillMaxWidth().height(17.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.separator))
    }
}

@Composable
internal fun MenuRow(
    colors: MenuColors,
    icon: ImageVector,
    label: String,
    description: String? = null,
    value: String? = null,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(14.dp))
            .background(if (pressed) colors.pressed else Color.Transparent)
            .clickable(interaction, null, onClick = onClick)
            .heightIn(min = 44.dp).padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = colors.label, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                label, color = colors.label, fontSize = 17.sp, lineHeight = 21.sp, letterSpacing = (-0.3).sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (description != null) Text(
                description, color = colors.secondary, fontSize = 14.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (value != null) {
            Spacer(Modifier.width(10.dp))
            Text(value, color = Accent, fontSize = 15.sp, maxLines = 1)
        }
    }
}

// ------------------------------------------------------------------ held item + menu

/** The held item of the dock pages. */
@Composable
internal fun SongZoomHost(vm: MusicViewModel, haze: HazeState) {
    val request = SongZoom.request ?: return
    key(request) { HeldContextMenu(request, vm, haze) }
}

@Composable
private fun HeldContextMenu(request: HeldRequest, vm: MusicViewModel, haze: HazeState) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    var overlay by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = .84f, stiffness = 340f)) }

    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        then()
        scope.launch {
            progress.animateTo(0f, tween(300, easing = FastOutSlowInEasing))
            SongZoom.clear()
        }
    }
    BackHandler { close {} }

    val colors = if (request.dark) DarkMenu else LightMenu
    val cardShape = RoundedCornerShape(20.dp)
    val statusTop = WindowInsets.statusBars
    val navBars = WindowInsets.navigationBars

    Layout(
        modifier = Modifier.fillMaxSize().onGloballyPositioned { overlay = it.positionInRoot() },
        content = {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .then(
                        if (!UiPrefs.liquid) Modifier
                        else Modifier.hazeEffect(
                            haze,
                            HazeStyle(
                                backgroundColor = colors.fill, tints = listOf(HazeTint(colors.fill.copy(.35f))),
                                blurRadius = 20.dp, noiseFactor = 0f, fallbackTint = HazeTint(colors.fill.copy(.6f)),
                            )
                        )
                    )
                    .background(Color.Black.copy(if (request.dark) .30f else .10f))
                    .pointerInput(Unit) { detectTapGestures { close {} } }
            )
            Box(Modifier.pointerInput(Unit) { detectTapGestures { } }) {
                /* the plate is the menu's own glass; it comes in around the item, which never fades */
                if (request.corner == null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }.clip(cardShape).then(
                    if (!UiPrefs.liquid) Modifier.background(colors.fill)
                    else Modifier.hazeEffect(
                        haze,
                        HazeStyle(
                            backgroundColor = colors.fill, tints = listOf(HazeTint(colors.fill.copy(.62f))),
                            blurRadius = 24.dp, noiseFactor = 0f, fallbackTint = HazeTint(colors.fill.copy(.95f)),
                        )
                    )
                ).border(0.5.dp, colors.rim, cardShape))
                Image(
                    request.image, null,
                    if (request.corner == null) Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(12.dp))
                    else Modifier.fillMaxSize().clip(RoundedCornerShape(request.corner)),
                    contentScale = ContentScale.FillBounds,
                )
            }
            Column(
                Modifier.panel(colors, haze).pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
            ) {
                /* the card breaks apart where it stood */
                fun thrown(kind: String) {
                    Dismissal.throwAway(request.track.id, kind, request.image, request.bounds)
                    SongZoom.clear()
                }
                val card = request.card
                if (card != null) CardMenu(
                    card, colors, vm,
                    onNotInterested = { thrown(if (card is MediaCard.Artist) "artist" else if (card is MediaCard.Album) "album" else "playlist") },
                    close = ::close,
                ) else SongMenu(
                    track = request.track, colors = colors,
                    onNotInterested = { thrown("song") },
                    onStartRadio = { vm.playSong(request.track) },
                    onOpenArtist = { vm.openArtist(it) },
                    close = ::close, player = false, onLyricsOffset = null, extras = emptyList(),
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 12.dp.roundToPx()
        val gap = 10.dp.roundToPx()
        val pad = 8.dp.roundToPx()
        val top = statusTop.getTop(this) + 8.dp.roundToPx()
        val bottom = height - navBars.getBottom(this) - 8.dp.roundToPx()

        val backdrop = measurables[0].measure(Constraints.fixed(width, height))

        val item = request.bounds.translate(-overlay)
        val plateW = (item.width.roundToInt() + pad * 2).coerceAtLeast(1)
        val plateH = (item.height.roundToInt() + pad * 2).coerceAtLeast(1)
        val card = measurables[1].measure(Constraints.fixed(plateW, plateH))
        /* a tall card is made smaller, so the menu still has room under it */
        val liftScale = minOf(1f, (width - margin * 2f) / plateW, height * .38f / plateH)
        val visualW = plateW * liftScale
        val visualH = plateH * liftScale

        val menuWidth = (width - margin * 2).coerceAtMost(PanelWidth.roundToPx()).coerceAtLeast(0)
        val menuMax = (bottom - top - visualH.roundToInt() - gap).coerceAtLeast(0)
        val menu = measurables[2].measure(Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = menuMax))

        val left = (item.center.x - visualW / 2f).coerceIn(margin.toFloat(), (width - margin - visualW).coerceAtLeast(margin.toFloat()))
        var itemTop = (item.center.y - visualH / 2f).coerceIn(top.toFloat(), (bottom - visualH).coerceAtLeast(top.toFloat()))
        /* below is preferred, then above; failing both the item moves up to make room */
        var below = true
        if (itemTop + visualH + gap + menu.height > bottom) {
            if (itemTop - gap - menu.height >= top) below = false
            else itemTop = (bottom - menu.height - gap - visualH).coerceAtLeast(top.toFloat())
        }
        val centerX = left + visualW / 2f
        val centerY = itemTop + visualH / 2f
        val alignEnd = centerX > width / 2f
        val menuX = (if (alignEnd) left + visualW - menuWidth else left).roundToInt()
            .coerceIn(margin, (width - margin - menuWidth).coerceAtLeast(margin))
        val menuY = if (below) (itemTop + visualH + gap).roundToInt() else (itemTop - gap - menu.height).roundToInt()
        val fromX = item.center.x - centerX
        val fromY = item.center.y - centerY

        layout(width, height) {
            backdrop.place(0, 0)
            card.placeWithLayer((centerX - plateW / 2f).roundToInt(), (centerY - plateH / 2f).roundToInt()) {
                val p = progress.value
                scaleX = lerp(1f, liftScale, p)
                scaleY = scaleX
                translationX = lerp(fromX, 0f, p)
                translationY = lerp(fromY, 0f, p)
            }
            /* moved by placement, not by a layer: the blur behind then stays exactly under the card */
            val q = progress.value
            menu.placeWithLayer((menuX + fromX * (1f - q)).roundToInt(), (menuY + fromY * (1f - q)).roundToInt()) {
                alpha = ((progress.value - .1f) / .9f).coerceIn(0f, 1f)
            }
        }
    }
}

// ------------------------------------------------------------------ popover (the player's ⋮ and the cards)

/** The compact glass card: beside [anchor], or in the middle of the screen without one. */
@Composable
internal fun PopMenu(
    haze: HazeState?,
    anchor: Rect?,
    onGone: () -> Unit,
    colors: MenuColors = DarkMenu,
    wanted: Dp = PanelWidth,
    content: @Composable ColumnScope.(close: (then: () -> Unit) -> Unit) -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f)) }

    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(170, easing = FastOutSlowInEasing))
            onGone()
            then()
        }
    }
    BackHandler { close {} }

    val statusTop = WindowInsets.statusBars
    val navBars = WindowInsets.navigationBars
    Layout(
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close {} } },
        content = {
            Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                    .then(
                        if (haze == null || !UiPrefs.liquid) Modifier.background(Color.Black.copy(.6f))
                        else Modifier.hazeEffect(
                            haze,
                            HazeStyle(
                                backgroundColor = Color.Black, tints = listOf(HazeTint(Color.Black.copy(.28f))),
                                blurRadius = 8.dp, noiseFactor = 0f, fallbackTint = HazeTint(Color.Black.copy(.5f)),
                            )
                        )
                    )
            )
            Column(
                Modifier.panel(colors, haze).pointerInput(Unit) { detectTapGestures { } }
                    .verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
            ) { content(::close) }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val margin = 12.dp.roundToPx()
        val gap = 8.dp.roundToPx()
        val top = statusTop.getTop(this) + gap
        val bottom = height - navBars.getBottom(this) - gap
        val menuWidth = (width - margin * 2).coerceAtMost(wanted.roundToPx())
        /* the whole menu shows whenever the screen can hold it */
        val menu = measurables[1].measure(
            Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = (bottom - top).coerceAtLeast(0))
        )
        val scrim = measurables[0].measure(Constraints.fixed(width, height))
        val below = anchor == null || anchor.bottom + gap + menu.height <= bottom
        val x = if (anchor == null) (width - menuWidth) / 2
        else (anchor.right.roundToInt() - menuWidth).coerceIn(margin, (width - margin - menuWidth).coerceAtLeast(margin))
        val y = if (anchor == null) (top + bottom - menu.height) / 2
        else (if (below) anchor.bottom.roundToInt() + gap else anchor.top.roundToInt() - gap - menu.height)
            .coerceIn(top, (bottom - menu.height).coerceAtLeast(top))
        layout(width, height) {
            scrim.place(0, 0)
            val slide = (if (below) -1f else 1f) * (1f - progress.value) * 14.dp.toPx()
            menu.placeWithLayer(x, y + slide.roundToInt()) { alpha = progress.value.coerceIn(0f, 1f) }
        }
    }
}

@Composable
internal fun SongMenuPopover(
    track: Track,
    anchor: Rect,
    haze: HazeState,
    onStartRadio: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onLyricsOffset: () -> Unit,
    extras: List<MenuExtra>,
    onGone: () -> Unit,
) {
    PopMenu(haze, anchor, onGone) { close ->
        SongMenu(track, DarkMenu, onStartRadio, onOpenArtist, close, true, onLyricsOffset, extras)
    }
}
