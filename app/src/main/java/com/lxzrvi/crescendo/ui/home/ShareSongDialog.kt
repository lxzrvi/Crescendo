package com.lxzrvi.crescendo.ui.home

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** A private preview followed by Android's real sharesheet, never a fake target picker. */
@Composable
internal fun ShareSongDialog(
    song: Song,
    artwork: AlbumArtworkLoader,
    onDismiss: () -> Unit,
    onError: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by androidx.compose.runtime.remember(song.id) { mutableStateOf(false) }
    val shade by produceState(Color(0xFF803849), song.id, song.dateModified) {
        val cover = artwork.load(song, 512)
        value = cover?.let { artwork.edgePalette(song, it)?.swatches?.firstOrNull() }
            ?.let { Color(it) } ?: Color(0xFF803849)
    }
    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp) {
            Column(Modifier.fillMaxWidth().heightIn(max = 680.dp).verticalScroll(rememberScrollState())
                .padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Share this song", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("A little music, beautifully shared.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(lerp(shade, Color.Black, 0.48f), Color(0xFF101016))))
                    .padding(16.dp)) {
                    Text("CRESCENDO  /  NOW PLAYING", color = Color.White.copy(alpha = 0.78f),
                        fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    SongArtwork(song, artwork, Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp)), 360.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(song.title, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.album, color = Color.White.copy(alpha = 0.52f), fontSize = 11.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                ShareAction("Share card", "Send this cover and song info as an image", busy) {
                    busy = true
                    scope.launch {
                        try {
                            val uri = renderShareCard(context, song, artwork)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_TITLE, "${song.title} · ${song.artist}")
                                putExtra(Intent.EXTRA_TEXT, "${song.title} — ${song.artist}\nShared from Crescendo")
                                clipData = ClipData.newUri(context.contentResolver, "Crescendo song card", uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Share song card")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            onDismiss()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            onError("Couldn't create the share card. Please try again.")
                            onDismiss()
                        } finally { busy = false }
                    }
                }
                ShareAction("Share audio", "Send the file with song details; previews vary by app", busy) {
                    shareLocalSong(context, song, onError)
                    onDismiss()
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            }
        }
    }
}

@Composable
private fun ShareAction(title: String, subtitle: String, busy: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
        .background(colors.primaryContainer.copy(alpha = 0.65f))
        .clickable(enabled = !busy, role = Role.Button, onClick = onClick).padding(horizontal = 15.dp, vertical = 12.dp)) {
        Text(title, color = colors.onSurface, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

/** Render on a worker thread and expose only a temporary, read-only cache URI. */
private suspend fun renderShareCard(context: Context, song: Song, artwork: AlbumArtworkLoader): android.net.Uri {
    val cover = artwork.load(song, 512)
    val palette = cover?.let { artwork.edgePalette(song, it) }
    return withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val now = System.currentTimeMillis()
        directory.listFiles()?.sortedByDescending { it.lastModified() }?.forEachIndexed { index, file ->
            if (index >= 20 || now - file.lastModified() > 24L * 60 * 60 * 1000) file.delete()
        }
        val output = File(directory, "song-${UUID.randomUUID()}.png")
        val bitmap = Bitmap.createBitmap(1080, 1350, Bitmap.Config.ARGB_8888)
        var softwareCover: Bitmap? = null
        try {
            val canvas = AndroidCanvas(bitmap)
            val accent = Color(palette?.swatches?.firstOrNull() ?: 0xFF803849.toInt())
            val top = lerp(accent, Color.Black, 0.54f).toArgb()
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 1080f, 1350f, top, AndroidColor.rgb(13, 13, 20), Shader.TileMode.CLAMP)
            }
            canvas.drawRect(0f, 0f, 1080f, 1350f, paint)
            val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.argb(210, 255, 255, 255)
                textSize = 27f
                typeface = ResourcesCompat.getFont(context, R.font.sf_pro_display_bold)
            }
            canvas.drawText("CRESCENDO  /  NOW PLAYING", 90f, 103f, label)
            val destination = RectF(90f, 150f, 990f, 1050f)
            val save = canvas.save()
            val clip = android.graphics.Path().apply { addRoundRect(destination, 34f, 34f, android.graphics.Path.Direction.CW) }
            canvas.clipPath(clip)
            if (cover != null) {
                val source = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
                if (source !== cover) softwareCover = source
                if (source != null) {
                    val edge = minOf(source.width, source.height)
                    val x = (source.width - edge) / 2
                    val y = (source.height - edge) / 2
                    canvas.drawBitmap(source, Rect(x, y, x + edge, y + edge), destination,
                        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                }
            } else {
                canvas.drawColor(AndroidColor.rgb(47, 46, 54))
                val note = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.LTGRAY; textSize = 220f; textAlign = Paint.Align.CENTER }
                canvas.drawText("♪", 540f, 675f, note)
            }
            canvas.restoreToCount(save)
            fun text(value: String, y: Float, size: Float, opacity: Int, bold: Boolean, lines: Int) {
                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AndroidColor.argb(opacity, 255, 255, 255)
                    textSize = size
                    typeface = ResourcesCompat.getFont(context,
                        if (bold) R.font.sf_pro_display_bold else R.font.sf_pro_display_regular)
                }
                val layout = StaticLayout.Builder.obtain(value, 0, value.length, textPaint, 900)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_LTR)
                    .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(lines).build()
                canvas.save()
                canvas.translate(90f, y)
                layout.draw(canvas)
                canvas.restore()
            }
            text(song.title, 1080f, 52f, 255, true, 2)
            text(song.artist, 1205f, 38f, 205, false, 1)
            text(song.album, 1253f, 29f, 155, false, 1)
            text("SHARED FROM CRESCENDO", 1301f, 22f, 145, true, 1)
            output.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        } finally {
            softwareCover?.recycle()
            bitmap.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.shares", output)
    }
}
