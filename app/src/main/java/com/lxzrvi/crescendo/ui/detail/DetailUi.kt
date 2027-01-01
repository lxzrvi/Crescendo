package com.lxzrvi.crescendo.ui.detail

import com.lxzrvi.crescendo.ui.music.ArtRim
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.music.ExplicitMark
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeState
import com.lxzrvi.crescendo.ui.liquid
import com.styropyr0.prismal.sources.PrismalGlassLayer
import androidx.compose.foundation.interaction.PressInteraction
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.core.cri.artwork.EmbeddedArtwork
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.nowplaying.DOTS
import com.lxzrvi.crescendo.ui.nowplaying.Glyph
import com.lxzrvi.crescendo.ui.nowplaying.Ico
import com.lxzrvi.crescendo.ui.nowplaying.PAUSE
import com.lxzrvi.crescendo.ui.nowplaying.PLAY
import com.lxzrvi.crescendo.ui.nowplaying.SHUFFLE
import com.lxzrvi.crescendo.ui.nowplaying.SmallCover
import com.lxzrvi.crescendo.ui.music.formatDuration
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val BACK = Glyph(line = "M19 12H5M11 18L5 12L11 6", w = 2.2f)
internal val SHARE = Glyph(line = "M12 15V4M8 7.500L12 3.500L16 7.500M6 11H5V20H19V11H18", w = 2f)
internal val PLUS = Glyph(line = "M12 5V19M5 12H19", w = 2.4f)
internal val CHECK = Glyph(line = "M5 12.500L10 17.500L19 7", w = 2.6f)
internal val FIND = Glyph(line = "M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0zM16 16L21 21", w = 2.2f)
internal val SORT = Glyph(line = "M7 4V20M3 16L7 20L11 16M17 20V4M13 8L17 4L21 8", w = 2.2f)
internal val CLOSE = Glyph(line = "M6 6L18 18M18 6L6 18", w = 2.2f)
internal val MORE = Glyph(fill = "M10 5a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM10 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM10 19a2 2 0 1 0 4 0a2 2 0 1 0-4 0z")

internal val PageEnd = Color(0xFF0C0C0E)

/** Page colours taken from its cover. */
data class Tint(val dominant: Color, val deep: Color, val top: Color = deep)

private val DefaultTint = Tint(Color(200, 123, 45), Color(38, 23, 9))

/** Saturation-weighted average of the lower middle of the picture. */
/** The colour along the top of the cover, exact unless it is too pale for white text. */
private fun topOf(src: Bitmap): Color {
    val small = Bitmap.createScaledBitmap(src, 32, 32, true)
    var r = 0
    var g = 0
    var b = 0
    for (y in 0 until 4) for (x in 0 until 32) {
        val c = small.getPixel(x, y)
        r += android.graphics.Color.red(c); g += android.graphics.Color.green(c); b += android.graphics.Color.blue(c)
    }
    val colour = Color(r / 128, g / 128, b / 128)
    val light = android.graphics.Color.luminance(android.graphics.Color.rgb(r / 128, g / 128, b / 128))
    val k = if (light > .2f) kotlin.math.sqrt(.2f / light) else 1f
    return Color(colour.red * k, colour.green * k, colour.blue * k)
}

private fun tintOf(src: Bitmap): Tint {
    val size = 64
    val small = Bitmap.createScaledBitmap(src, size, size, true)
    var r = 0f
    var g = 0f
    var b = 0f
    var total = 0f
    for (y in (size * .45f).toInt() until (size * .95f).toInt()) for (x in (size * .15f).toInt() until (size * .85f).toInt()) {
        val c = small.getPixel(x, y)
        val cr = android.graphics.Color.red(c)
        val cg = android.graphics.Color.green(c)
        val cb = android.graphics.Color.blue(c)
        val hi = max(cr, max(cg, cb))
        val lum = (cr + cg + cb) / 3
        if (lum < 16 || lum > 240) continue
        val weight = (if (hi == 0) 0f else (hi - min(cr, min(cg, cb))).toFloat() / hi) * 2.5f + .4f
        r += cr * weight
        g += cg * weight
        b += cb * weight
        total += weight
    }
    if (total <= 0f) return DefaultTint
    val dr = (r / total).roundToInt().coerceIn(45, 235)
    val dg = (g / total).roundToInt().coerceIn(40, 215)
    val db = (b / total).roundToInt().coerceIn(30, 215)
    return Tint(
        Color(dr, dg, db),
        Color(max(10, (dr * .2f).roundToInt()), max(8, (dg * .2f).roundToInt()), max(7, (db * .2f).roundToInt())),
    )
}

/** The page colour of an album or playlist: the cover's dominant colour, deep enough for white text. */
internal val Tint.page: Color
    get() {
        val light = dominant.luminance()
        val k = if (light > .09f) kotlin.math.sqrt(.09f / light) else 1f
        return Color(dominant.red * k, dominant.green * k, dominant.blue * k)
    }

/** A web address scaled up for a header; files the user picked are used as they are. */
internal fun large(model: Any?): Any? = if (model is String) EmbeddedArtwork.upscale(model) else model

@Composable
internal fun rememberTint(model: Any?): Tint {
    val context = LocalContext.current
    val tint by produceState(DefaultTint, model) {
        if (model != null) value = load(context, model) ?: DefaultTint
    }
    val dominant by animateColorAsState(tint.dominant, tween(400), label = "dominant")
    val deep by animateColorAsState(tint.deep, tween(400), label = "deep")
    val top by animateColorAsState(tint.top, tween(400), label = "top")
    return Tint(dominant, deep, top)
}

private suspend fun load(context: Context, model: Any): Tint? = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context).data(large(model)).allowHardware(false).size(128).build()
        (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()?.let { tintOf(it).copy(top = topOf(it)) }
    }.getOrNull()
}

/** A cover's main colour, worked out once; null when the picture cannot be read. */
internal suspend fun mainColour(context: Context, model: Any): Color? = load(context, model)?.dominant

/**
 * The picture at its own size. Every place that shows the same address then shares one decoded copy,
 * so the flying cover and the page it lands on never decode it again (which showed as a flick).
 */
@Composable
internal fun whole(model: Any?): ImageRequest {
    val context = LocalContext.current
    return remember(model) { ImageRequest.Builder(context).data(model).size(coil3.size.Size.ORIGINAL).build() }
}

/** Cover, with the app's default picture when there is none or it cannot load. */
@Composable
internal fun Picture(model: Any?, modifier: Modifier) {
    Box(modifier) {
        var failed by remember(model) { mutableStateOf(model == null) }
        if (failed) Image(painterResource(R.drawable.cover_default_dark), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        if (model != null) {
            AsyncImage(whole(model), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop, onError = { failed = true })
            AsyncImage(whole(large(model)), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Springs smaller while pressed. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Modifier.bounce(shape: Shape, to: Float = .9f, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) to else 1f, spring(.45f, 600f), label = "bounce")
    return graphicsLayer { scaleX = s; scaleY = s }.clip(shape)
        .combinedClickable(source, indication = null, onLongClick = onLongClick, onClick = onClick)
}

/** Blurs whatever [haze] holds behind this shape, with [fill] over it. */
internal fun Modifier.frost(haze: HazeState?, shape: Shape, fill: Color): Modifier {
    val clipped = clip(shape)
    return if (haze == null) clipped.background(fill) else clipped.hazeEffect(
        haze,
        HazeStyle(
            backgroundColor = Color.Black,
            tints = listOf(HazeTint(fill)),
            blurRadius = if (UiPrefs.liquid) 24.dp else 0.dp,
            noiseFactor = 0f,
            fallbackTint = HazeTint(Color.Black.copy(alpha = .35f)),
        ),
    )
}

/** A plain tap: the button stays where it is. */
@Composable
internal fun Modifier.press(onClick: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)

@Composable
internal fun GlassButton(glyph: Glyph, size: Dp = 46.dp, fill: Color = Color.White.copy(.14f), glass: PrismalGlassLayer? = null, blur: Dp = 6.dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).press(onClick).liquid(glass, CircleShape, fill, blur),
        Alignment.Center,
    ) { Ico(glyph, Color.White, Modifier.size(size * .48f)) }
}

/** Fades and lifts in when [generation] changes, rows one after another; [dx] slides from a side. */
@Composable
internal fun Modifier.rise(generation: Int, index: Int, since: Long, dx: Int = 0): Modifier {
    val fresh = remember(generation) { System.currentTimeMillis() - since < 600 }
    val enter = remember(generation) { Animatable(if (fresh) 0f else 1f) }
    LaunchedEffect(generation) {
        if (fresh) {
            delay(60L + min(index, 10) * 38L)
            enter.animateTo(1f, tween(420, easing = Ease))
        }
    }
    return graphicsLayer {
        val left = 1f - enter.value
        alpha = enter.value
        translationY = if (dx == 0) left * 18.dp.toPx() else 0f
        translationX = left * dx.dp.toPx()
    }
}

/** Shuffle circle, PLAY / PAUSE pill and the add circle. */
@Composable
internal fun ActionRow(tint: Tint, playing: Boolean, shuffled: Boolean, added: Boolean, onShuffle: () -> Unit, onPlay: () -> Unit, onAdd: (Rect) -> Unit, glass: PrismalGlassLayer? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
        GlassButton(SHUFFLE, 54.dp, if (shuffled) tint.dominant.copy(.5f) else Color.White.copy(.14f), glass, onClick = onShuffle)
        Row(
            Modifier.height(54.dp).press(onPlay).liquid(glass, CircleShape, tint.dominant.copy(.4f)).padding(horizontal = 34.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Ico(if (playing) PAUSE else PLAY, Color.White, Modifier.size(18.dp))
            Text(
                if (playing) "PAUSE" else "PLAY", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp, modifier = Modifier.padding(start = 10.dp),
            )
        }
        val plus = remember { arrayOf(Rect.Zero) }
        Box(Modifier.onGloballyPositioned { plus[0] = it.boundsInRoot() }) {
            GlassButton(if (added) CHECK else PLUS, 54.dp, if (added) tint.dominant.copy(.5f) else Color.White.copy(.14f), glass) { onAdd(plus[0]) }
        }
    }
}

/** What the player is doing, as far as a page cares. */
internal data class Now(val id: String?, val playing: Boolean, val shuffled: Boolean)

@Composable
internal fun rememberNow(): Now {
    val now by produceState(CRIPlayerManager.state.value.let { Now(it.track?.id, it.playing, it.shuffle) }) {
        CRIPlayerManager.state.collect { value = Now(it.track?.id, it.playing, it.shuffle) }
    }
    return now
}

/** Play pill: pause / resume when this list is what is on, otherwise start it. */
internal fun playOrPause(tracks: List<Track>, now: Now) {
    if (tracks.isEmpty()) return
    if (tracks.any { it.id == now.id }) CRIPlayerManager.toggle()
    else CRIPlayerManager.play(if (now.shuffled) tracks.shuffled() else tracks, 0)
}

@Composable
internal fun SongRow(
    track: Track, tint: Tint, active: Boolean, modifier: Modifier, say: (String) -> Unit,
    /** Replaces the card a long press usually opens. */
    onHold: (() -> Unit)? = null,
    /** Non-null while several songs are being picked. */
    picked: Boolean? = null,
    onClick: () -> Unit,
) {
    val spot = remember { CoverSpot() }
    val hold = rememberHold(true)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).bounce(RoundedCornerShape(14.dp), .97f, { if (onHold != null) onHold() else hold.open(track) }, onClick)
            .then(hold.modifier)
            .background(Color.White.copy(if (picked == true) .18f else if (active) .08f else 0f)).padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallCover(track, spot.track().size(44.dp).clip(RoundedCornerShape(8.dp)).border(.8.dp, ArtRim, RoundedCornerShape(8.dp)))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track.title, color = if (active) androidx.compose.ui.graphics.lerp(tint.dominant, Color.White, .6f) else Color.White, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (track.explicit) ExplicitMark(Color.White.copy(.75f))
            }
            Text(
                track.durationSeconds?.let { formatDuration(it) } ?: track.artist, color = Color.White.copy(.55f),
                fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (picked != null) Box(
            Modifier.padding(horizontal = 6.dp).size(22.dp).clip(CircleShape)
                .background(if (picked) Color.White else Color.Transparent).border(1.5.dp, Color.White.copy(.6f), CircleShape),
            Alignment.Center,
        ) { if (picked) Ico(CHECK, Color.Black, Modifier.size(14.dp)) }
        else Box(Modifier.size(34.dp).bounce(CircleShape, .82f) { hold.open(track) }, Alignment.Center) {
            Ico(MORE, Color.White.copy(.7f), Modifier.size(17.dp))
        }
    }
}

internal fun share(context: Context, title: String, url: String) {
    context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "$title\n$url"), "Share"),
    )
}

/** Toast inside the page, near the top. */
class Toaster {
    var text by mutableStateOf("")
        private set
    var id by mutableIntStateOf(0)
        private set
    fun say(message: String) { text = message; id++ }
}

@Composable
internal fun ToastView(toaster: Toaster, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(toaster.id) {
        if (toaster.id > 0) {
            visible = true
            delay(1600)
            visible = false
        }
    }
    AnimatedVisibility(visible, modifier.statusBarsPadding().padding(top = 62.dp), fadeIn() + slideInVertically { -it }, fadeOut()) {
        Text(
            toaster.text, color = Color.White, fontSize = 12.sp,
            modifier = Modifier.background(Color(0xEE1A1A1C), CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
