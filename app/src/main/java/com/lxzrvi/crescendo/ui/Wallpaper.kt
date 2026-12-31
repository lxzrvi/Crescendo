package com.lxzrvi.crescendo.ui

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.lxzrvi.crescendo.data.Options
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/** The user's own picture behind the app, always a little soft so that text stays readable. */
object Wallpaper {
    val on: Boolean get() = Options.int("wallpaper") > 0
    val cardAlpha: Float get() = Options.float("cardAlpha", .72f)

    var picture by mutableStateOf<ImageBitmap?>(null)
        private set
    private var shown = ""
    /** How bright the picture is on the whole, 0 to 1. */
    var light by mutableFloatStateOf(.5f)
        private set

    private fun file(context: Context) = File(context.filesDir, "wallpaper.jpg")

    /** Keeps a copy of the chosen picture, no larger than a screen needs. */
    suspend fun choose(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val ok = runCatching<Unit> {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
            val read = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, read) }!!
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        }.isSuccess
        ok
    }.also { ok -> if (ok) Options.set("wallpaper", Options.int("wallpaper") + 1) }

    fun remove(context: Context) {
        file(context).delete()
        Options.set("wallpaper", 0)
        picture = null
        shown = ""
    }

    /* blur by shrinking and smoothing: it works on every Android version and costs nothing while shown */
    internal suspend fun prepare(context: Context, blur: Float) {
        val key = "${Options.int("wallpaper")}:${blur.roundToInt()}"
        if (key == shown) return
        val made = withContext(Dispatchers.Default) {
            runCatching {
                val source = BitmapFactory.decodeFile(file(context).path) ?: return@runCatching null
                val width = (720f / (1f + blur / 7f)).roundToInt().coerceAtLeast(36)
                val height = (width * source.height / source.width).coerceAtLeast(1)
                val small = Bitmap.createScaledBitmap(source, width, height, true).copy(Bitmap.Config.ARGB_8888, true)
                smooth(small, 2 + (blur / 25f).roundToInt())
                small.asImageBitmap()
            }.getOrNull()
        } ?: return
        light = withContext(Dispatchers.Default) {
            val bitmap = made.asAndroidBitmap()
            var sum = 0f
            var n = 0
            for (x in 0 until bitmap.width step 8) for (y in 0 until bitmap.height step 8) {
                val c = bitmap.getPixel(x, y)
                sum += (.2126f * (c shr 16 and 255) + .7152f * (c shr 8 and 255) + .0722f * (c and 255)) / 255f
                n++
            }
            if (n == 0) .5f else sum / n
        }
        picture = made
        shown = key
    }

    /* three passes of a box blur come out very close to a gaussian one */
    private fun smooth(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        var from = IntArray(w * h)
        bitmap.getPixels(from, 0, w, 0, 0, w, h)
        var to = IntArray(w * h)
        repeat(3) {
            for (horizontal in listOf(true, false)) {
                val lines = if (horizontal) h else w
                val length = if (horizontal) w else h
                val step = if (horizontal) 1 else w
                for (line in 0 until lines) {
                    val start = if (horizontal) line * w else line
                    var r = 0
                    var g = 0
                    var b = 0
                    for (i in -radius..radius) {
                        val c = from[start + i.coerceIn(0, length - 1) * step]
                        r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255
                    }
                    val n = radius * 2 + 1
                    for (i in 0 until length) {
                        to[start + i * step] = (0xFF shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
                        val add = from[start + (i + radius + 1).coerceAtMost(length - 1) * step]
                        val drop = from[start + (i - radius).coerceAtLeast(0) * step]
                        r += (add shr 16 and 255) - (drop shr 16 and 255)
                        g += (add shr 8 and 255) - (drop shr 8 and 255)
                        b += (add and 255) - (drop and 255)
                    }
                }
                val swap = from
                from = to
                to = swap
            }
        }
        bitmap.setPixels(from, 0, w, 0, 0, w, h)
    }
}

/** Draws the picture under a page, with a veil of the theme's own tone. Draws nothing without one. */
@Composable
fun WallpaperLayer(dark: Boolean) {
    if (!Wallpaper.on) return
    val context = LocalContext.current
    val blur = Options.float("wallpaperBlur", 12f)
    val version = Options.int("wallpaper")
    LaunchedEffect(version, blur) {
        delay(60)   // while the slider is moving, only the newest value is worked out
        Wallpaper.prepare(context, blur)
    }
    Box(Modifier.fillMaxSize()) {
        Crossfade(Wallpaper.picture, animationSpec = tween(220), label = "wallpaper") { picture ->
            if (picture != null) Image(
                picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High,
            )
        }
        Box(Modifier.fillMaxSize().background(if (dark) Color.Black.copy(.42f) else Color.White.copy(.50f)))
    }
}
