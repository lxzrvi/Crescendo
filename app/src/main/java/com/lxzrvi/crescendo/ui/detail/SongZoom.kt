package com.lxzrvi.crescendo.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.Radio
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Disc3
import com.composables.icons.lucide.Clock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.ListEnd
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.ListMusic
import com.composables.icons.lucide.ListStart
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Share2
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.music.formatDuration
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The held song: what it is and where its cover was on screen. */
internal class ZoomRequest(val track: Track, val from: Rect, val corner: Float, val spot: CoverSpot)

internal object SongZoom {
    var request by mutableStateOf<ZoomRequest?>(null)
        private set

    fun show(next: ZoomRequest) { if (request == null) request = next }
    fun clear() { request = null }
}

/** What a song card calls on long press. */
@Composable
internal fun rememberSongZoom(): (Track, CoverSpot, Float) -> Unit {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) {
        { track, spot, corner ->
            spot.bounds()?.let {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                SongZoom.show(ZoomRequest(track, it, corner, spot))
            }
        }
    }
}

private val Rose = Color(0xFFFF5C7A)
private val Added = Color(0xFF5BE38A)

private enum class Page { Main, Playlists, Info }

/** One row of the held menu. */
internal class MenuRow(val icon: ImageVector, val label: String, val tint: Color = Color.White, val stays: Boolean = false, val act: () -> Unit)

/** Held song on the dock pages. */
@Composable
internal fun SongZoomHost(vm: MusicViewModel, haze: HazeState) {
    val request = SongZoom.request ?: return
    key(request) {
        DisposableEffect(Unit) {
            FlyOrigin.hidden.add(request.spot)
            onDispose { FlyOrigin.hidden.remove(request.spot) }
        }
        HeldMenu(
            track = request.track, from = request.from, corner = request.corner, haze = haze, lift = true,
            extras = listOf(
                MenuRow(Lucide.Radio, "Start radio") { vm.playSong(request.track) },
                MenuRow(Lucide.User, "Go to artist") { vm.openArtist(request.track.artist.substringBefore(",").trim()) },
            ),
            onGone = { SongZoom.clear() },
        )
    }
}

/**
 * The held item lifts off the page, the page behind blurs, and one glass card of actions opens beside it.
 * [from] is where the item (or the button that opened the menu) sits; with [lift] it is drawn lifted.
 * Nothing translucent casts a shadow: that is what painted a box inside the card.
 */
@Composable
internal fun HeldMenu(
    track: Track,
    from: Rect,
    corner: Float,
    haze: HazeState?,
    lift: Boolean,
    extras: List<MenuRow>,
    onGone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val open = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(Page.Main) }
    val toaster = remember { Toaster() }

    LaunchedEffect(Unit) { open.animateTo(1f, spring(.72f, 420f)) }

    fun close(then: () -> Unit = {}) {
        if (closing) return
        closing = true
        scope.launch {
            open.animateTo(0f, tween(230, easing = Ease))
            onGone()
            then()
        }
    }
    BackHandler { if (page != Page.Main) page = Page.Main else close() }

    /* stays a moment so the answer can be read, then the menu leaves */
    fun done(message: String) {
        toaster.say(message)
        scope.launch { delay(650); close() }
    }

    val liked = Favorites.has(track.id)
    val downloaded = Downloads.has(track.id)
    val rows = when (page) {
        Page.Main -> listOf(
            MenuRow(Lucide.Heart, if (liked) "Remove from Liked" else "Like", if (liked) Rose else Color.White, true) {
                done(if (Favorites.toggle(track)) "Added to Liked" else "Removed from Liked")
            },
            MenuRow(Lucide.ListStart, "Play next", stays = true) { CRIPlayerManager.playNext(track); done("Plays next") },
            MenuRow(Lucide.ListEnd, "Add to queue", stays = true) { CRIPlayerManager.enqueue(listOf(track)); done("Added to queue") },
            MenuRow(Lucide.ListPlus, "Add to playlist", stays = true) { page = Page.Playlists },
            MenuRow(
                Lucide.Download, if (downloaded) "Remove download" else if (track.id in Downloads.busy) "Saving…" else "Download",
                if (downloaded) Added else Color.White, true,
            ) { if (downloaded) { Downloads.remove(track.id); done("Download removed") } else Downloads.download(track, toaster::say) },
            MenuRow(Lucide.Share2, "Share") { share(context, "${track.title} - ${track.artist}", "https://music.youtube.com/watch?v=${track.id}") },
        ) + extras + MenuRow(Lucide.Info, "Song info", stays = true) { page = Page.Info }
        Page.Playlists -> {
            fun put(id: String, name: String) = done(if (LocalStore.add(id, track)) "Added to $name" else "Already in $name")
            listOf(
                MenuRow(Lucide.ChevronLeft, "Back", stays = true) { page = Page.Main },
                MenuRow(Lucide.Plus, "New playlist", stays = true) { LocalStore.create().let { put(it.id, it.name) } },
            ) + LocalStore.playlists.map { list -> MenuRow(Lucide.ListMusic, list.name, stays = true) { put(list.id, list.name) } }
        }
        Page.Info -> listOfNotNull(
            MenuRow(Lucide.ChevronLeft, "Back", stays = true) { page = Page.Main },
            MenuRow(Lucide.Music, track.title, stays = true) {},
            MenuRow(Lucide.User, track.artist.ifBlank { "Unknown artist" }, stays = true) {},
            track.album?.takeIf { it.isNotBlank() }?.let { MenuRow(Lucide.Disc3, it, stays = true) {} },
            track.durationSeconds?.let { MenuRow(Lucide.Clock, formatDuration(it), stays = true) {} },
        )
    }

    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { close() } }) {
        val d = LocalDensity.current
        fun px(v: Dp) = with(d) { v.toPx() }
        fun dp(v: Float) = with(d) { v.toDp() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val top = WindowInsets.statusBars.getTop(d) + px(12.dp)
        val bottom = h - WindowInsets.navigationBars.getBottom(d) - px(12.dp)

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
                .frost(haze, RectangleShape, Color.Black.copy(if (haze == null) .5f else .36f))
        )

        /* a card keeps its own shape; a list row becomes one wide pill */
        val card = from.width >= px(110.dp)
        val itemW = if (!lift) from.width else if (card) from.width else w - px(32.dp)
        val itemH = if (!lift) from.height else if (card) from.height + px(46.dp) else from.height + px(16.dp)
        val x = if (!lift || card) from.left else px(16.dp)
        val y = if (!lift || card) from.top else from.top - px(8.dp)

        val menuW = minOf(px(256.dp), w - px(32.dp))
        val gap = px(10.dp)
        val wanted = px(46.dp) * rows.size + px(12.dp)
        val menuH = minOf(wanted, bottom - top - (if (lift) itemH + gap else 0f), h * .56f)
        val below = y + itemH + gap + menuH <= bottom
        val above = y - gap - menuH >= top
        /* room below is preferred, then above; failing both the item moves up to make it */
        val rest = when {
            !lift || below || above -> y
            else -> (bottom - menuH - gap - itemH).coerceAtLeast(top)
        }
        val menuBelow = below || !above
        val menuY = if (menuBelow) (rest + itemH + gap).coerceAtMost(bottom - menuH).coerceAtLeast(top) else rest - gap - menuH
        val onLeft = from.center.x <= w / 2
        val menuX = (if (onLeft) from.left else from.right - menuW).coerceIn(px(16.dp), (w - px(16.dp) - menuW).coerceAtLeast(px(16.dp)))

        if (lift) Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), (y + (rest - y) * open.value).roundToInt()) }
                .size(dp(itemW), dp(itemH))
                .graphicsLayer {
                    scaleX = 1f + .035f * open.value
                    scaleY = scaleX
                }
        ) {
            val round = RoundedCornerShape(corner.dp)
            if (card) Column {
                Box(Modifier.size(dp(from.width), dp(from.height)).clip(round)) { Picture(track.thumbnail, Modifier.fillMaxSize()) }
                Text(track.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                Text(track.artist, color = Color.White.copy(.7f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Color(0xE61C1C22))) {
                val artX = from.left - x
                Box(
                    Modifier.offset { IntOffset(artX.roundToInt(), px(8.dp).roundToInt()) }
                        .size(dp(from.width), dp(from.height)).clip(round)
                ) { Picture(track.thumbnail, Modifier.fillMaxSize()) }
                Column(Modifier.align(Alignment.CenterStart).padding(start = dp(artX + from.width) + 12.dp, end = 12.dp)) {
                    Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = Color.White.copy(.65f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Column(
            Modifier
                .offset { IntOffset(menuX.roundToInt(), menuY.roundToInt()) }
                .size(dp(menuW), dp(menuH.coerceAtLeast(0f)))
                .graphicsLayer {
                    val t = open.value
                    transformOrigin = TransformOrigin(if (onLeft) 0f else 1f, if (menuBelow) 0f else 1f)
                    scaleX = .55f + .45f * t
                    scaleY = scaleX
                    alpha = (t * 1.6f).coerceIn(0f, 1f)
                }
                .frost(haze, RoundedCornerShape(20.dp), Color(if (haze == null) 0xF21C1C22 else 0xB31C1C22))
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp)
        ) {
            rows.forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(46.dp)
                        .clickable { if (row.stays) row.act() else close(row.act) }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        row.label, color = row.tint, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(row.icon, null, tint = row.tint, modifier = Modifier.padding(start = 12.dp).size(18.dp))
                }
            }
        }
        ToastView(toaster, Modifier.align(Alignment.TopCenter))
    }
}
