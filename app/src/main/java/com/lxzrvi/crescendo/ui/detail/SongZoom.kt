package com.lxzrvi.crescendo.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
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
private val Blue = Color(0xFF6FB6FF)

private enum class Panel { None, Info, Add, Playlists }

/** Blurred page, the cover grown into a glass card, and its actions beside it. */
@Composable
internal fun SongZoomHost(vm: MusicViewModel, haze: HazeState) {
    val request = SongZoom.request ?: return
    key(request) { ZoomLayer(vm, request, haze) }
}

@Composable
private fun ZoomLayer(vm: MusicViewModel, request: ZoomRequest, haze: HazeState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val track = request.track
    val open = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(Panel.None) }
    var pinned by remember { mutableStateOf(-1) }
    val toaster = remember { Toaster() }

    LaunchedEffect(Unit) {
        FlyOrigin.hidden.add(request.spot)
        open.animateTo(1f, tween(360, easing = Ease))
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { FlyOrigin.hidden.remove(request.spot) } }

    fun close(then: () -> Unit = {}) {
        if (closing) return
        closing = true
        panel = Panel.None
        pinned = -1
        scope.launch {
            open.animateTo(0f, tween(280, easing = Ease))
            SongZoom.clear()
            then()
        }
    }
    fun back() {
        when {
            panel == Panel.Playlists -> panel = Panel.Add
            panel != Panel.None || pinned >= 0 -> { panel = Panel.None; pinned = -1 }
            else -> close()
        }
    }
    BackHandler { back() }

    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { back() } }) {
        val d = LocalDensity.current
        fun px(v: androidx.compose.ui.unit.Dp) = with(d) { v.toPx() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val status = WindowInsets.statusBars.getTop(d).toFloat()
        val nav = WindowInsets.navigationBars.getBottom(d).toFloat()

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
                .frost(haze, RoundedCornerShape(0.dp), Color(0x8008090D))
        )

        val cardW = minOf(236.dp, maxWidth - 92.dp)
        val art = cardW - 10.dp
        val cardH = cardW + 56.dp
        val gutter = px(52.dp)
        val edge = px(16.dp)
        val onRight = request.from.center.x <= w * .6f
        val low = if (onRight) edge else edge + gutter
        val high = (if (onRight) w - edge - gutter - px(cardW) else w - edge - px(cardW)).coerceAtLeast(low)
        val left = (request.from.center.x - px(cardW) / 2).coerceIn(low, high)
        val top = (request.from.center.y - px(cardH) / 2).coerceIn(status + edge, (h - nav - edge - px(cardH)).coerceAtLeast(status + edge))

        /* the card: its square art starts exactly on the tapped cover */
        val artCentre = px(5.dp) + px(art) / 2
        Column(
            Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .size(cardW, cardH)
                .graphicsLayer {
                    val t = open.value
                    transformOrigin = TransformOrigin(.5f, artCentre / px(cardH))
                    scaleX = lerp(request.from.width / px(art), 1f, t)
                    scaleY = scaleX
                    translationX = lerp(request.from.center.x - (left + px(cardW) / 2), 0f, t)
                    translationY = lerp(request.from.center.y - (top + artCentre), 0f, t)
                    alpha = lerp(.92f, 1f, t)
                }
                .shadow(24.dp, RoundedCornerShape(23.dp))
                .clip(RoundedCornerShape(23.dp))
                .background(Color(0xCC15161B))
                .border(1.dp, Color.White.copy(.28f), RoundedCornerShape(23.dp))
                .pointerInput(Unit) { detectTapGestures { back() } }
                .padding(5.dp)
        ) {
            val corner = request.corner * px(art) / request.from.width.coerceAtLeast(1f)
            Box(
                Modifier.size(art).graphicsLayer {
                    shape = RoundedCornerShape(lerp(corner.dp.toPx(), 18.dp.toPx(), open.value.coerceIn(0f, 1f)))
                    clip = true
                }
            ) { Picture(track.thumbnail, Modifier.fillMaxSize()) }
            Column(Modifier.fillMaxWidth().padding(horizontal = 9.dp, vertical = 6.dp).graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }) {
                Text(track.title, color = Color.White, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    track.artist, color = Color.White.copy(.65f), fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(null, null) { close { vm.openArtist(track.artist.substringBefore(",").trim()) } },
                )
            }
        }

        /* five round actions in a column beside the card */
        val liked = Favorites.has(track.id)
        val downloaded = Downloads.has(track.id)
        val busy = track.id in Downloads.busy
        val buttonsX = if (onRight) left + px(cardW) + px(12.dp) else left - gutter
        fun act(index: Int) {
            pinned = -1
            when (index) {
                0 -> toaster.say(if (Favorites.toggle(track)) "Added to Liked" else "Removed from Liked")
                1 -> share(context, "${track.title} - ${track.artist}", "https://music.youtube.com/watch?v=${track.id}")
                2 -> Downloads.download(track, toaster::say)
                3 -> panel = if (panel == Panel.Info) Panel.None else Panel.Info
                else -> panel = if (panel == Panel.Add || panel == Panel.Playlists) Panel.None else Panel.Add
            }
        }
        val actions = listOf(
            Triple(Lucide.Heart, if (liked) "Liked" else "Like", if (liked) Rose else null),
            Triple(Lucide.Share2, "Share", null),
            Triple(Lucide.Download, if (downloaded) "Downloaded" else if (busy) "Saving…" else "Download", if (downloaded) Added else null),
            Triple(Lucide.Info, "Info", if (panel == Panel.Info) Blue else null),
            Triple(Lucide.Plus, "Add", if (panel == Panel.Add || panel == Panel.Playlists) Added else null),
        )
        actions.forEachIndexed { i, (icon, label, accent) ->
            /* the box is wide so a held button can grow into a pill, away from the screen edge */
            val span = 160.dp
            Box(
                Modifier
                    .offset { IntOffset((if (onRight) buttonsX - px(span) + px(40.dp) else buttonsX).roundToInt(), (top + px(8.dp) + i * px(50.dp)).roundToInt()) }
                    .size(span, 40.dp)
                    .graphicsLayer {
                        /* 30ms apart */
                        val t = ((open.value - i * .08f) / .6f).coerceIn(0f, 1f)
                        alpha = t
                        translationX = (1f - t) * (if (onRight) -18f else 18f) * density
                    },
                if (onRight) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                Row(
                    Modifier
                        .animateContentSize(spring(.8f, 500f))
                        .height(40.dp)
                        .frost(haze, CircleShape, (accent ?: Color.White).copy(if (accent != null) .26f else .12f))
                        .border(1.dp, (accent ?: Color.White).copy(if (accent != null) .8f else .28f), CircleShape)
                        .pointerInput(i, panel) {
                            detectTapGestures(onLongPress = { pinned = i }, onTap = { act(i) })
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(40.dp), Alignment.Center) { Icon(icon, label, tint = accent ?: Color.White, modifier = Modifier.size(18.dp)) }
                    if (pinned == i) Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(end = 14.dp))
                }
            }
        }

        /* info / add panels sit under the card, or above it when there is no room */
        val panelH = px(220.dp)
        val below = top + px(cardH) + px(10.dp)
        val fitsBelow = below + panelH <= h - nav
        Box(
            Modifier
                .offset { IntOffset(left.roundToInt(), (if (fitsBelow) below else (top - px(10.dp) - panelH).coerceAtLeast(status)).roundToInt()) }
                .size(cardW, 220.dp),
            if (fitsBelow) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            AnimatedContent(panel, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "panel") { shown ->
                when (shown) {
                    Panel.None -> Box(Modifier)
                    Panel.Info -> Column(
                        Modifier.fillMaxWidth().glassCard(haze).padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(track.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(track.artist.ifBlank { null }, track.durationSeconds?.let { formatDuration(it) }).joinToString(" • "),
                            color = Color.White.copy(.72f), fontSize = 12.sp,
                        )
                        track.album?.takeIf { it.isNotBlank() }?.let { Text("Album: $it", color = Color.White.copy(.6f), fontSize = 12.sp) }
                        if (track.explicit) Text("Explicit", color = Color.White.copy(.6f), fontSize = 12.sp)
                    }
                    Panel.Add -> Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Pill(haze, Lucide.ListEnd, "Add to queue") {
                            CRIPlayerManager.enqueue(listOf(track)); toaster.say("Added to queue"); panel = Panel.None
                        }
                        Pill(haze, Lucide.ListStart, "Add next") {
                            CRIPlayerManager.playNext(track); toaster.say("Plays next"); panel = Panel.None
                        }
                        Pill(haze, Lucide.ListPlus, "Add to playlist") { panel = Panel.Playlists }
                    }
                    Panel.Playlists -> Column(
                        Modifier.fillMaxWidth().glassCard(haze).heightIn(max = 210.dp).verticalScroll(rememberScrollState()).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        fun put(id: String, name: String) {
                            toaster.say(if (LocalStore.add(id, track)) "Added to $name" else "Already in $name")
                            panel = Panel.None
                        }
                        Pill(haze, Lucide.Plus, "New playlist") { LocalStore.create().let { put(it.id, it.name) } }
                        LocalStore.playlists.forEach { list -> Pill(haze, Lucide.ListMusic, list.name) { put(list.id, list.name) } }
                    }
                }
            }
        }
        ToastView(toaster, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Modifier.glassCard(haze: HazeState) = frost(haze, RoundedCornerShape(18.dp), Color.White.copy(.10f))
    .border(1.dp, Color.White.copy(.22f), RoundedCornerShape(18.dp))
    .pointerInput(Unit) { detectTapGestures { } }

@Composable
private fun Pill(haze: HazeState, icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.width(190.dp).height(40.dp).frost(haze, CircleShape, Color.White.copy(.14f))
            .border(1.dp, Color.White.copy(.24f), CircleShape).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp))
    }
}
