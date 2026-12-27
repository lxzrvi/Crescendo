package com.lxzrvi.crescendo.ui.detail

import com.lxzrvi.crescendo.ui.Ios
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.ListEnd
import com.composables.icons.lucide.ListPlus
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Maximize2
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Plus
import com.composables.icons.lucide.Share2
import com.composables.icons.lucide.Shuffle
import com.composables.icons.lucide.Trash2
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.CustomCovers
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One row of the sheet. [view] opens the picture full screen instead of closing the sheet. */
internal class CoverAction(val icon: ImageVector, val label: String, val view: Boolean = false, val run: () -> Unit = {})

internal class CoverRequest(
    val id: String,
    val title: String,
    val subtitle: String,
    val picture: Any?,
    val tint: Tint,
    val actions: List<CoverAction>,
)

/** What the long-pressed cover asked for. The sheet is drawn above the dock, outside the page. */
internal object CoverMenu {
    var request by mutableStateOf<CoverRequest?>(null)
        private set

    fun show(next: CoverRequest) { request = next }

    /** Closes the sheet; with [id] only if it belongs to that page. */
    fun dismiss(id: String? = null) { if (id == null || request?.id == id) request = null }
}

private val saving: CoroutineScope by lazy { MainScope() }

internal fun coverActions(
    context: Context,
    card: MediaCard,
    name: String,
    url: String,
    songs: List<Track>,
    picture: Any?,
    hasCustom: Boolean,
    change: () -> Unit,
    say: (String) -> Unit,
): List<CoverAction> = buildList {
    val app = context.applicationContext
    if (songs.isNotEmpty()) {
        add(CoverAction(Lucide.Play, "Play") { CRIPlayerManager.play(songs, 0) })
        add(CoverAction(Lucide.Shuffle, "Shuffle play") { CRIPlayerManager.play(songs.shuffled(), 0) })
        add(CoverAction(Lucide.ListPlus, "Play next") {
            songs.asReversed().forEach { CRIPlayerManager.playNext(it) }
            say("Playing next")
        })
        add(CoverAction(Lucide.ListEnd, "Add to queue") {
            CRIPlayerManager.enqueue(songs)
            say("Added to queue")
        })
    }
    val saved = Saved.has(card.id)
    add(CoverAction(if (saved) Lucide.Check else Ios.Plus, if (saved) "Remove from Library" else "Add to Library") {
        say(if (Saved.toggle(card)) "Added to Library" else "Removed from Library")
    })
    add(CoverAction(Lucide.Image, "Change picture", run = change))
    if (hasCustom) add(CoverAction(Ios.Trash, "Use original picture") {
        CustomCovers.remove(card.id)
        say("Original picture restored")
    })
    if (picture != null) {
        add(CoverAction(Lucide.Maximize2, "View picture", view = true))
        /* writing to the gallery needs no permission from Android 10 */
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(CoverAction(Ios.Download, "Save to gallery") {
            saving.launch { say(if (savePicture(app, picture, name)) "Saved to Pictures" else "Couldn't save") }
        })
    }
    add(CoverAction(Lucide.Share2, "Share") { share(context, name, url) })
    add(CoverAction(Lucide.Copy, "Copy link") {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, url))
        say("Link copied")
    })
    add(CoverAction(Lucide.ExternalLink, "Open in YouTube Music") {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.onFailure { say("No app can open this") }
    })
}

private suspend fun savePicture(context: Context, model: Any, name: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context).data(large(model)).allowHardware(false).build()
        val bitmap = (SingletonImageLoader.get(context).execute(request) as SuccessResult).image.toBitmap()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name.filter { it.isLetterOrDigit() || it == ' ' }.trim().ifEmpty { "cover" } + ".jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Crescendo")
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)!!
        context.contentResolver.openOutputStream(uri)!!.use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
    }.isSuccess
}

/** Floating sheet that slides up from the bottom and leaves the same way. */
@Composable
internal fun CoverSheet() {
    val request = CoverMenu.request ?: return
    key(request) { Sheet(request) }
}

@Composable
private fun Sheet(request: CoverRequest) {
    val scope = rememberCoroutineScope()
    val open = remember { Animatable(0f) }
    var viewing by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = .86f, stiffness = 320f)) }

    fun close(then: () -> Unit = {}) {
        if (leaving) return
        leaving = true
        scope.launch {
            open.animateTo(0f, tween(240))
            CoverMenu.dismiss()
            then()
        }
    }

    PredictiveBackHandler(!leaving) { events ->
        try {
            events.collect { if (!viewing) open.snapTo(1f - .3f * it.progress) }
            if (viewing) viewing = false else close()
        } catch (e: CancellationException) {
            scope.launch { open.animateTo(1f, spring(dampingRatio = .86f, stiffness = 320f)) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        /* scrim: a tap closes, and nothing reaches what is behind */
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(.55f))
                .pointerInput(Unit) { detectTapGestures { close() } }
        )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                /* from fully below the screen edge to its place */
                .graphicsLayer { translationY = (1f - open.value) * (size.height + 80.dp.toPx()) }
                .clip(RoundedCornerShape(30.dp))
                .background(request.tint.deep)
                .background(request.tint.dominant.copy(.16f))
                .border(1.dp, Color.White.copy(.16f), RoundedCornerShape(30.dp))
                .pointerInput(Unit) {}
        ) {
            /* handle and header: pull down to close */
            Column(
                Modifier.fillMaxWidth().pointerInput(Unit) {
                    var dy = 0f
                    val tracker = VelocityTracker()
                    fun settle() {
                        if (dy > 90.dp.toPx() || tracker.calculateVelocity().y > 800f) close()
                        else scope.launch { open.animateTo(1f, spring(dampingRatio = .86f, stiffness = 320f)) }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { dy = 0f; tracker.resetTracking() },
                        onDragEnd = { settle() },
                        onDragCancel = { settle() },
                    ) { change, amount ->
                        change.consume()
                        dy += amount
                        tracker.addPosition(change.uptimeMillis, change.position)
                        scope.launch { open.snapTo(1f - (dy / (420.dp.toPx())).coerceIn(0f, 1f)) }
                    }
                }.padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.padding(top = 10.dp).size(36.dp, 4.dp).background(Color.White.copy(.4f), CircleShape))
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Picture(request.picture, Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)))
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(request.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(request.subtitle, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(.1f)))
            }
            Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
                request.actions.forEach { action ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { if (action.view) viewing = true else close(action.run) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(34.dp).background(Color.White.copy(.1f), CircleShape), Alignment.Center) {
                            Icon(action.icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Text(action.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 14.dp))
                    }
                }
            }
        }
        if (viewing) Box(
            Modifier.fillMaxSize().background(Color.Black.copy(.95f)).pointerInput(Unit) { detectTapGestures { viewing = false } },
            Alignment.Center,
        ) {
            AsyncImage(large(request.picture), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
    }
}
