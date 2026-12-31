package com.lxzrvi.crescendo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.widget.RemoteViews
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.MainActivity
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Favorites
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Keeps the home screen widgets showing what is playing, and turns the disc. */
object WidgetHub {
    internal const val PREFIX = "com.lxzrvi.crescendo.widget."
    private const val TOGGLE = PREFIX + "TOGGLE"
    private const val NEXT = PREFIX + "NEXT"
    private const val PREVIOUS = PREFIX + "PREVIOUS"
    private const val LIKE = PREFIX + "LIKE"
    private const val FLIP = PREFIX + "FLIP"

    private val scope = MainScope()
    private var context: Context? = null
    private var angle = 0f
    private var cover: Bitmap? = null
    private var soft: Bitmap? = null
    private var coverOf = ""
    private var flipping = 0

    fun hasWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return WidgetStyle.entries.any { manager.getAppWidgetIds(it.component(context)).isNotEmpty() }
    }

    /** Safe to call as often as liked; also readies what a widget needs when the app itself is closed. */
    fun start(from: Context) {
        if (context != null) return
        val app = from.applicationContext
        context = app
        com.lxzrvi.crescendo.data.YouTubeMusic.init(app)
        com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkResolver.init(app)
        Favorites.init(app)
        com.lxzrvi.crescendo.data.LocalStore.init(app)
        com.lxzrvi.crescendo.data.Downloads.init(app)
        com.lxzrvi.crescendo.data.Accent.init(app)
        com.lxzrvi.crescendo.data.Options.init(app)
        com.lxzrvi.crescendo.data.Online.init(app)
        com.lxzrvi.crescendo.data.PlaybackPrefs.init(app)

        scope.launch {
            var last = ""
            var lastDrawn = 0L
            CRIPlayerManager.state.collect { s ->
                val key = "${s.track?.id}|${s.playing}|${s.track?.let { Favorites.has(it.id) }}"
                val now = SystemClock.elapsedRealtime()
                /* at once for a change, otherwise every few seconds for the progress line */
                if (key != last || now - lastDrawn > 3_000) {
                    last = key
                    lastDrawn = now
                    draw()
                }
            }
        }
        scope.launch {
            val power = app.getSystemService(PowerManager::class.java)
            val manager = AppWidgetManager.getInstance(app)
            var then = SystemClock.elapsedRealtime()
            while (true) {
                val store = WidgetStore(app)
                val ids = manager.getAppWidgetIds(WidgetStyle.Disc.component(app)).filterNot { store.full(it) }
                val turning = ids.isNotEmpty() && store.spin && CRIPlayerManager.state.value.playing && power.isInteractive
                delay(if (turning) 125L else 1_000L)
                val now = SystemClock.elapsedRealtime()
                /* one turn in nine seconds, whatever the frame rate manages */
                if (turning && flipping == 0) {
                    angle = (angle + min(now - then, 250L) * .04f) % 360f
                    ids.forEach { push(app, manager, WidgetStyle.Disc, it) }
                }
                then = now
            }
        }
    }

    /** Draw every widget again, after a change of song or of looks. */
    fun refresh() {
        scope.launch { draw() }
    }

    private suspend fun draw() {
        val app = context ?: return
        val store = WidgetStore(app)
        CRIPlayerManager.state.value.track?.let {
            store.title = it.title
            store.artist = it.artist
            store.cover = it.thumbnail.orEmpty()
        }
        load(app, store.cover)
        val manager = AppWidgetManager.getInstance(app) ?: return
        WidgetStyle.entries.forEach { style ->
            manager.getAppWidgetIds(style.component(app)).forEach { push(app, manager, style, it) }
        }
    }

    internal suspend fun picture(app: Context, address: String): Bitmap? = withContext(Dispatchers.IO) {
        if (address.isBlank()) return@withContext null
        runCatching {
            val request = ImageRequest.Builder(app).data(address).allowHardware(false).size(480).build()
            (SingletonImageLoader.get(app).execute(request) as? SuccessResult)?.image?.toBitmap()
        }.getOrNull()
    }

    private suspend fun load(app: Context, address: String) {
        if (address == coverOf && cover != null) return
        val made = picture(app, address)
        coverOf = address
        cover = made
        soft = made?.let { WidgetArt.blurred(it) }
    }

    internal fun scene(app: Context, style: WidgetStyle, art: Bitmap?, blur: Bitmap?, open: Float = 0f, turn: Float = angle): Scene {
        val store = WidgetStore(app)
        val s = CRIPlayerManager.state.value
        return Scene(
            style, s.track?.title ?: store.title, s.track?.artist ?: store.artist, art, blur,
            s.playing, s.positionMs, s.durationMs, s.track?.let { Favorites.has(it.id) } == true,
            com.lxzrvi.crescendo.data.Accent.argb ?: 0xFF3B82F6.toInt(),
            store.background, store.dim, store.corners, store.darkDisc, turn, open,
        )
    }

    private fun push(app: Context, manager: AppWidgetManager, style: WidgetStyle, id: Int, open: Float? = null) {
        val options = manager.getAppWidgetOptions(id)
        val density = app.resources.displayMetrics.density
        var width = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: style.width) * density
        var height = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: style.height) * density
        /* a home screen only takes so big a picture; the turning disc is kept smaller still */
        val most = if (style == WidgetStyle.Disc) 150_000f else 420_000f
        val shrink = min(1f, sqrt(most / (width * height)))
        width *= shrink
        height *= shrink
        val full = WidgetStore(app).full(id)
        val scene = scene(app, style, cover, soft, open ?: if (full) 1f else 0f)
        val views = RemoteViews(app.packageName, R.layout.widget)
        views.setImageViewBitmap(R.id.art, WidgetArt.draw(scene, max(1, width.toInt()), max(1, height.toInt())))
        touches(app, views, style, id, full)
        runCatching { manager.updateAppWidget(id, views) }
    }

    /* the widget is ten columns by five rows of touch areas; anything unnamed opens the app */
    private fun touches(app: Context, views: RemoteViews, style: WidgetStyle, id: Int, full: Boolean) {
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
        )
        fun send(action: String) = PendingIntent.getBroadcast(
            app, id,
            Intent(app, style.provider).setAction(action).setData(Uri.parse("crescendo://widget/$id/$action"))
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        for (row in 0..4) for (column in 0..9) {
            val action = when (style) {
                WidgetStyle.Disc -> if (full || row < 3) FLIP else TOGGLE
                WidgetStyle.Square -> when {
                    row == 4 && column <= 2 -> PREVIOUS
                    row == 4 && column >= 7 -> NEXT
                    row in 1..3 && column >= 7 -> TOGGLE
                    else -> null
                }
                WidgetStyle.Tall -> when {
                    row == 4 && column <= 2 -> PREVIOUS
                    row == 4 && column >= 7 -> NEXT
                    row == 3 && column in 2..7 -> TOGGLE
                    else -> null
                }
                WidgetStyle.Strip -> if (column >= 7) TOGGLE else null
                WidgetStyle.Circle -> when {
                    row == 0 && column in 2..7 -> TOGGLE
                    row >= 3 && column <= 2 -> PREVIOUS
                    row >= 3 && column >= 7 -> NEXT
                    else -> null
                }
                WidgetStyle.Dial -> when {
                    row in 1..3 && column >= 7 -> TOGGLE
                    row == 4 && column <= 3 -> PREVIOUS
                    row == 4 && column >= 6 -> NEXT
                    else -> null
                }
                WidgetStyle.Wide -> when {
                    row == 4 && column == 0 -> PREVIOUS
                    row == 4 && column == 7 -> NEXT
                    row == 4 && column == 9 -> LIKE
                    row in 1..3 && column >= 8 -> TOGGLE
                    else -> null
                }
            }
            val cell = app.resources.getIdentifier("cell${row * 10 + column}", "id", app.packageName)
            views.setOnClickPendingIntent(cell, if (action == null) open else send(action))
        }
    }

    internal suspend fun act(app: Context, action: String, id: Int) {
        start(app)
        if (action == FLIP) {
            flip(app, id)
            return
        }
        /* after a restart the player is empty until the last queue has been put back */
        CRIPlayerManager.connect(app)
        val ready = withTimeoutOrNull(5_000) { CRIPlayerManager.state.first { it.track != null } }
        if (ready == null) {
            app.startActivity(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        when (action) {
            TOGGLE -> CRIPlayerManager.toggle()
            NEXT -> CRIPlayerManager.next()
            PREVIOUS -> CRIPlayerManager.previous()
            LIKE -> CRIPlayerManager.state.value.track?.let { Favorites.toggle(it) }
        }
        delay(400)
        draw()
    }

    /* the record comes down to fill the card, or goes back up, a frame at a time */
    private suspend fun flip(app: Context, id: Int) {
        val manager = AppWidgetManager.getInstance(app) ?: return
        val store = WidgetStore(app)
        load(app, store.cover)
        val toFull = !store.full(id)
        flipping++
        try {
            for (step in 1..9) {
                val t = step / 9f
                push(app, manager, WidgetStyle.Disc, id, if (toFull) t else 1f - t)
                delay(35)
            }
            store.setFull(id, toFull)
            push(app, manager, WidgetStyle.Disc, id)
        } finally {
            flipping--
        }
    }

    /** Ask the home screen to place one; false when it cannot be asked. */
    fun add(context: Context, style: WidgetStyle): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(style.component(context), null, null)
    }
}
