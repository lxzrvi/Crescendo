package com.lxzrvi.crescendo.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.PowerManager
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.MainActivity
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.LocalStore
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the home screen widgets showing what is playing. All the drawing happens away from the main
 * thread, so the app itself never stutters for a widget; the turning of the disc is the launcher's job.
 */
object WidgetHub {
    internal const val PREFIX = "com.lxzrvi.crescendo.widget."
    private const val TOGGLE = PREFIX + "TOGGLE"
    private const val NEXT = PREFIX + "NEXT"
    private const val PREVIOUS = PREFIX + "PREVIOUS"
    private const val LIKE = PREFIX + "LIKE"
    private const val ADD = PREFIX + "ADD"
    private const val PICKS = "Widget picks"

    private val scope = MainScope()
    private val drawing = Mutex()
    private var context: Context? = null
    private var cover: Bitmap? = null
    private var coverOf = ""

    /* what the widgets are showing, so a change can be animated from it */
    private var shownId: String? = null
    private var shownPlaying = false
    private var shownIndex = -1

    private data class Key(val id: String?, val playing: Boolean, val liked: Boolean)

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
        LocalStore.init(app)
        com.lxzrvi.crescendo.data.Downloads.init(app)
        com.lxzrvi.crescendo.data.Accent.init(app)
        com.lxzrvi.crescendo.data.Options.init(app)
        com.lxzrvi.crescendo.data.Online.init(app)
        com.lxzrvi.crescendo.data.PlaybackPrefs.init(app)

        scope.launch {
            CRIPlayerManager.state
                /* still fetching a song counts as playing, or the cover would flash between songs */
                .map { s -> Key(s.track?.id, s.playing || s.buffering, s.track?.let { Favorites.has(it.id) } == true) }
                .distinctUntilChanged()
                .conflate()
                .collect {
                    delay(120)
                    draw(animate = true)
                }
        }
        /* the time and the progress move once a second, and only while someone can see them */
        scope.launch {
            val power = app.getSystemService(PowerManager::class.java)
            while (true) {
                delay(1_000)
                if (CRIPlayerManager.state.value.playing && power.isInteractive) tick(app)
            }
        }
    }

    /** Draw every widget again, after a change of looks. */
    fun refresh() {
        scope.launch { draw(animate = false) }
    }

    /** The player is going away: leave the widgets at rest, or the disc would turn for ever. */
    fun stopped(context: Context) {
        val app = context.applicationContext
        val manager = AppWidgetManager.getInstance(app) ?: return
        shownPlaying = false
        manager.getAppWidgetIds(WidgetStyle.Disc.component(app)).forEach { pushDisc(app, manager, it, scene(app, cover, playing = false)) }
    }

    private suspend fun draw(animate: Boolean) = drawing.withLock {
        val app = context ?: return@withLock
        val manager = AppWidgetManager.getInstance(app) ?: return@withLock
        val s = CRIPlayerManager.state.value
        val store = WidgetStore(app)
        s.track?.let {
            store.title = it.title
            store.artist = it.artist
            store.cover = it.thumbnail.orEmpty()
        }
        val discs = manager.getAppWidgetIds(WidgetStyle.Disc.component(app))
        val studios = manager.getAppWidgetIds(WidgetStyle.Studio.component(app))
        if (discs.isEmpty() && studios.isEmpty()) return@withLock

        val playing = s.playing || s.buffering
        val id = s.track?.id
        val changed = animate && shownId != null && id != null && id != shownId
        val way = if (s.index < shownIndex) 1 else -1
        load(app, store.cover)
        val now = scene(app, cover, playing)

        withContext(Dispatchers.Default) {
            if (discs.isNotEmpty()) {
                /* the old record leaves to one side and the new one comes in from the other */
                if (changed && playing && shownPlaying) for (step in 1..5) {
                    discs.forEach { slide(app, manager, it, way * step / 5f) }
                    delay(22)
                }
                if (animate && shownId != null && playing != shownPlaying) for (step in 1..9) {
                    val t = step / 10f
                    discs.forEach { morph(app, manager, it, now, if (playing) 1f - t else t) }
                    delay(28)
                }
                if (changed && playing && shownPlaying) {
                    discs.forEach { pushDisc(app, manager, it, now, -way * 1f) }
                    for (step in 4 downTo 0) {
                        discs.forEach { slide(app, manager, it, -way * step / 5f) }
                        delay(22)
                    }
                } else discs.forEach { pushDisc(app, manager, it, now) }
            }
            studios.forEach { pushStudio(app, manager, it, now, whole = true) }
        }
        shownId = id
        shownPlaying = playing
        shownIndex = s.index
    }

    private suspend fun tick(app: Context) = drawing.withLock {
        val manager = AppWidgetManager.getInstance(app) ?: return@withLock
        val now = scene(app, cover, true)
        withContext(Dispatchers.Default) {
            manager.getAppWidgetIds(WidgetStyle.Disc.component(app)).forEach { id ->
                val size = size(app, manager, WidgetStyle.Disc, id)
                val views = RemoteViews(app.packageName, R.layout.widget_disc_view)
                views.setImageViewBitmap(R.id.art, card(app, now, size, 0f, false))
                runCatching { manager.partiallyUpdateAppWidget(id, views) }
            }
            manager.getAppWidgetIds(WidgetStyle.Studio.component(app)).forEach { pushStudio(app, manager, it, now, whole = false) }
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
    }

    internal fun scene(app: Context, art: Bitmap?, playing: Boolean = CRIPlayerManager.state.value.playing): Scene {
        val store = WidgetStore(app)
        val s = CRIPlayerManager.state.value
        return Scene(
            s.track?.title ?: store.title, s.track?.artist ?: store.artist, art, playing, s.positionMs, s.durationMs,
            s.track?.let { Favorites.has(it.id) } == true, com.lxzrvi.crescendo.data.Accent.argb ?: 0xFF3B82F6.toInt(),
        )
    }

    /* the widget's size on this home screen, in pixels */
    private fun size(app: Context, manager: AppWidgetManager, style: WidgetStyle, id: Int): Pair<Int, Int> {
        val options = manager.getAppWidgetOptions(id)
        val density = app.resources.displayMetrics.density
        val w = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: style.width) * density
        val h = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: style.height) * density
        return max(1, w.roundToInt()) to max(1, h.roundToInt())
    }

    /* a home screen only takes so big a picture */
    private fun shrink(size: Pair<Int, Int>, most: Float) = min(1f, sqrt(most / (size.first.toFloat() * size.second)))

    private fun card(app: Context, scene: Scene, size: Pair<Int, Int>, open: Float, record: Boolean): Bitmap {
        val store = WidgetStore(app)
        val k = shrink(size, 220_000f)
        return WidgetArt.card(scene, max(1, (size.first * k).toInt()), max(1, (size.second * k).toInt()), store.corners, store.darkDisc, open, record)
    }

    /* the turning view is laid exactly where the record belongs, by padding its holder */
    private fun place(views: RemoteViews, size: Pair<Int, Int>, shift: Float) {
        val (cx, cy, r) = WidgetArt.record(size.first.toFloat(), size.second.toFloat())
        val x = cx + shift * size.first
        views.setViewPadding(
            R.id.holder, (x - r).roundToInt(), (cy - r).roundToInt(),
            (size.first - x - r).roundToInt(), (size.second - cy - r).roundToInt(),
        )
    }

    private fun slide(app: Context, manager: AppWidgetManager, id: Int, shift: Float) {
        val views = RemoteViews(app.packageName, R.layout.widget_disc_view)
        place(views, size(app, manager, WidgetStyle.Disc, id), shift)
        runCatching { manager.partiallyUpdateAppWidget(id, views) }
    }

    /* one step of the record coming down to be the cover, or going back */
    private fun morph(app: Context, manager: AppWidgetManager, id: Int, scene: Scene, open: Float) {
        val views = RemoteViews(app.packageName, R.layout.widget_disc_view)
        views.setViewVisibility(R.id.holder, View.INVISIBLE)
        views.setImageViewBitmap(R.id.art, card(app, scene, size(app, manager, WidgetStyle.Disc, id), open, true))
        runCatching { manager.partiallyUpdateAppWidget(id, views) }
    }

    private fun pushDisc(app: Context, manager: AppWidgetManager, id: Int, scene: Scene, shift: Float = 0f) {
        val size = size(app, manager, WidgetStyle.Disc, id)
        val spinning = scene.playing && WidgetStore(app).spin
        val views = RemoteViews(app.packageName, R.layout.widget_disc_view)
        views.setImageViewBitmap(R.id.art, card(app, scene, size, if (scene.playing) 0f else 1f, scene.playing && !spinning))
        views.setViewVisibility(R.id.holder, if (spinning) View.VISIBLE else View.INVISIBLE)
        if (spinning) {
            place(views, size, shift)
            val (_, _, r) = WidgetArt.record(size.first.toFloat(), size.second.toFloat())
            /* one picture for all the frames: it is sent to the home screen only once */
            val disc = WidgetArt.disc(scene.cover, scene.accent, (2 * r).toInt().coerceIn(64, 420))
            for (i in 0 until 360) views.setImageViewBitmap(frame(app, i), disc)
        }
        views.setOnClickPendingIntent(R.id.back, send(app, WidgetStyle.Disc, id, PREVIOUS))
        views.setOnClickPendingIntent(R.id.middle, send(app, WidgetStyle.Disc, id, TOGGLE))
        views.setOnClickPendingIntent(R.id.on, send(app, WidgetStyle.Disc, id, NEXT))
        views.setOnClickPendingIntent(R.id.words, opening(app))
        runCatching { manager.updateAppWidget(id, views) }
    }

    private val frames = IntArray(360)
    private fun frame(app: Context, i: Int): Int {
        if (frames[i] == 0) frames[i] = app.resources.getIdentifier("f$i", "id", app.packageName)
        return frames[i]
    }

    private fun pushStudio(app: Context, manager: AppWidgetManager, id: Int, scene: Scene, whole: Boolean) {
        val size = size(app, manager, WidgetStyle.Studio, id)
        val config = WidgetStore(app).studio
        val density = app.resources.displayMetrics.density
        val k = shrink(size, 400_000f)
        val w = max(1, (size.first * k).toInt())
        val h = max(1, (size.second * k).toInt())
        val views = RemoteViews(app.packageName, R.layout.widget_studio_view)
        views.setImageViewBitmap(R.id.art, WidgetArt.studio(scene, config, w, h, density * k))
        if (!whole) {
            runCatching { manager.partiallyUpdateAppWidget(id, views) }
            return
        }
        views.setOnClickPendingIntent(R.id.root, opening(app))
        val places = WidgetArt.places(scene, config, size.first.toFloat(), size.second.toFloat(), density)
        val holders = intArrayOf(R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5)
        val touches = intArrayOf(R.id.t0, R.id.t1, R.id.t2, R.id.t3, R.id.t4, R.id.t5)
        listOf(
            Part.Previous to PREVIOUS, Part.Cover to TOGGLE, Part.Like to LIKE,
            Part.Add to ADD, Part.Play to TOGGLE, Part.Next to NEXT,
        ).forEachIndexed { i, (part, action) ->
            val r = places[part]
            views.setViewVisibility(holders[i], if (r == null) View.GONE else View.VISIBLE)
            if (r != null) {
                /* a little larger than what is drawn, so small buttons are easy to hit */
                val extra = 8 * density
                views.setViewPadding(
                    holders[i], max(0f, r.left - extra).toInt(), max(0f, r.top - extra).toInt(),
                    max(0f, size.first - r.right - extra).toInt(), max(0f, size.second - r.bottom - extra).toInt(),
                )
                views.setOnClickPendingIntent(touches[i], send(app, WidgetStyle.Studio, id, action))
            }
        }
        runCatching { manager.updateAppWidget(id, views) }
    }

    private fun opening(app: Context) = PendingIntent.getActivity(
        app, 0, Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun send(app: Context, style: WidgetStyle, id: Int, action: String) = PendingIntent.getBroadcast(
        app, id,
        Intent(app, style.provider).setAction(action).setData(Uri.parse("crescendo://widget/$id/$action"))
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    internal suspend fun act(app: Context, action: String) {
        start(app)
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
            ADD -> CRIPlayerManager.state.value.track?.let { track ->
                val list = LocalStore.playlists.firstOrNull { it.name == PICKS } ?: LocalStore.create(PICKS)
                val added = LocalStore.add(list.id, track)
                Toast.makeText(app, if (added) "Added to $PICKS" else "Already in $PICKS", Toast.LENGTH_SHORT).show()
            }
        }
        delay(400)
    }

    /** Ask the home screen to place one; false when it cannot be asked. */
    fun add(context: Context, style: WidgetStyle): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(style.component(context), null, null)
    }
}
