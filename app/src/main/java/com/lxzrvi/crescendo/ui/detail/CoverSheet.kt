package com.lxzrvi.crescendo.ui.detail

import com.lxzrvi.crescendo.ui.music.ArtRim
import androidx.compose.ui.geometry.Rect
import dev.chrisbanes.haze.HazeState
import androidx.activity.compose.BackHandler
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
import com.composables.icons.lucide.Lucide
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
    /** The button it belongs to; the card opens beside it. */
    val anchor: Rect? = null,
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
        add(CoverAction(Ios.Play, "Play") { CRIPlayerManager.play(songs, 0) })
        add(CoverAction(Ios.Shuffle, "Shuffle play") { CRIPlayerManager.play(songs.shuffled(), 0) })
        add(CoverAction(Ios.ListPlus, "Play next") {
            songs.asReversed().forEach { CRIPlayerManager.playNext(it) }
            say("Playing next")
        })
        add(CoverAction(Ios.ListEnd, "Add to queue") {
            CRIPlayerManager.enqueue(songs)
            say("Added to queue")
        })
    }
    val saved = Saved.has(card.id)
    add(CoverAction(if (saved) Ios.Check else Ios.Plus, if (saved) "Remove from Library" else "Add to Library") {
        say(if (Saved.toggle(card)) "Added to Library" else "Removed from Library")
    })
    add(CoverAction(Ios.Picture, "Change picture", run = change))
    if (hasCustom) add(CoverAction(Ios.Trash, "Use original picture") {
        CustomCovers.remove(card.id)
        say("Original picture restored")
    })
    if (picture != null) {
        add(CoverAction(Ios.Maximize, "View picture", view = true))
        /* writing to the gallery needs no permission from Android 10 */
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(CoverAction(Ios.Download, "Save to gallery") {
            saving.launch { say(if (savePicture(app, picture, name)) "Saved to Pictures" else "Couldn't save") }
        })
    }
    add(CoverAction(Ios.Share, "Share") { share(context, name, url) })
    add(CoverAction(Ios.Copy, "Copy link") {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(name, url))
        say("Link copied")
    })
    add(CoverAction(Ios.ExternalLink, "Open in YouTube Music") {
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

/** The compact card of a cover: the same glass as the player's menu. */
@Composable
internal fun CoverSheet(haze: HazeState) {
    val request = CoverMenu.request ?: return
    key(request) { Sheet(request, haze) }
}

@Composable
private fun Sheet(request: CoverRequest, haze: HazeState) {
    var viewing by remember { mutableStateOf(false) }
    if (viewing) {
        BackHandler { viewing = false; CoverMenu.dismiss() }
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(.95f))
                .pointerInput(Unit) { detectTapGestures { viewing = false; CoverMenu.dismiss() } },
            Alignment.Center,
        ) {
            AsyncImage(large(request.picture), null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        return
    }
    PopMenu(haze, request.anchor, onGone = { if (!viewing) CoverMenu.dismiss() }) { close ->
        if (request.anchor == null) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Picture(request.picture, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).border(.8.dp, ArtRim, RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(request.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(request.subtitle, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (request.anchor == null) Separator(DarkMenu)
        request.actions.forEach { action ->
            MenuRow(DarkMenu, action.icon, action.label) {
                if (action.view) viewing = true else close(action.run)
            }
        }
    }
}
