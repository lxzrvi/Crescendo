package com.lxzrvi.crescendo.widget

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences

/** The two widgets. [width] and [height] are the usual size in dp. */
enum class WidgetStyle(val label: String, val provider: Class<out CrescendoWidget>, val width: Int, val height: Int) {
    Disc("Spinning disc", DiscWidget::class.java, 180, 180),
    Studio("Widget studio", StudioWidget::class.java, 340, 84);

    fun component(context: Context) = ComponentName(context, provider)
}

/** The things that can be placed on a studio widget. */
enum class Part(val label: String) {
    Previous("Previous"), Cover("Cover"), Title("Song name"), Artist("Artist"), Time("Time"),
    Like("Like"), Add("Add"), Play("Play"), Next("Next")
}

/** Where a part sits inside the card, as fractions of it, and how big. Text starts at [x]; the rest is centred on it. */
data class Spot(val x: Float, val y: Float, val size: Float = 1f, val shown: Boolean = true)

/** Everything the listener can change on the studio widget. Margins and paddings are in dp. */
data class Studio(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
    val padX: Float = 14f,
    val padY: Float = 8f,
    val round: Float = 1f,
    val coverRound: Float = .15f,
    val card: Int = -1,
    val cardAlpha: Float = 1f,
    val text: Int = -0x1000000,
    val buttons: Int = -0x1000000,
    /** 0 a plain colour, 1 the cover, blurred. */
    val background: Int = 0,
    val blur: Float = .6f,
    val spots: Map<Part, Spot> = DefaultSpots,
) {
    fun spot(part: Part) = spots[part] ?: DefaultSpots.getValue(part)
    fun move(part: Part, spot: Spot) = copy(spots = spots + (part to spot))
}

val DefaultSpots: Map<Part, Spot> = mapOf(
    Part.Previous to Spot(.03f, .5f),
    Part.Cover to Spot(.16f, .5f),
    Part.Title to Spot(.26f, .37f),
    Part.Artist to Spot(.26f, .68f),
    Part.Time to Spot(.63f, .5f),
    Part.Like to Spot(.74f, .5f),
    Part.Add to Spot(.85f, .5f),
    Part.Play to Spot(.5f, .85f, shown = false),
    Part.Next to Spot(.97f, .5f),
)

/** How the widgets look, and what they showed last (so they have something to draw after a restart). */
internal class WidgetStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    var corners: Float
        get() = prefs.getFloat("corners", .5f)
        set(v) = prefs.edit().putFloat("corners", v).apply()
    var spin: Boolean
        get() = prefs.getBoolean("spin", true)
        set(v) = prefs.edit().putBoolean("spin", v).apply()
    var darkDisc: Boolean
        get() = prefs.getBoolean("darkDisc", false)
        set(v) = prefs.edit().putBoolean("darkDisc", v).apply()

    var studio: Studio
        get() {
            val d = Studio()
            fun f(key: String, or: Float) = prefs.getFloat("s.$key", or)
            fun i(key: String, or: Int) = prefs.getInt("s.$key", or)
            return Studio(
                f("left", d.left), f("top", d.top), f("right", d.right), f("bottom", d.bottom),
                f("padX", d.padX), f("padY", d.padY), f("round", d.round), f("coverRound", d.coverRound),
                i("card", d.card), f("cardAlpha", d.cardAlpha), i("text", d.text), i("buttons", d.buttons),
                i("background", d.background), f("blur", d.blur),
                Part.entries.associateWith { part ->
                    val saved = prefs.getString("s.part." + part.name, null)?.split(',')
                    val x = saved?.getOrNull(0)?.toFloatOrNull()
                    val y = saved?.getOrNull(1)?.toFloatOrNull()
                    val size = saved?.getOrNull(2)?.toFloatOrNull()
                    if (x == null || y == null || size == null) DefaultSpots.getValue(part)
                    else Spot(x, y, size, saved.getOrNull(3) == "1")
                },
            )
        }
        set(v) {
            val edit = prefs.edit()
                .putFloat("s.left", v.left).putFloat("s.top", v.top).putFloat("s.right", v.right).putFloat("s.bottom", v.bottom)
                .putFloat("s.padX", v.padX).putFloat("s.padY", v.padY).putFloat("s.round", v.round).putFloat("s.coverRound", v.coverRound)
                .putInt("s.card", v.card).putFloat("s.cardAlpha", v.cardAlpha).putInt("s.text", v.text).putInt("s.buttons", v.buttons)
                .putInt("s.background", v.background).putFloat("s.blur", v.blur)
            v.spots.forEach { (part, s) -> edit.putString("s.part." + part.name, "${s.x},${s.y},${s.size},${if (s.shown) 1 else 0}") }
            edit.apply()
        }

    var title: String
        get() = prefs.getString("title", "") ?: ""
        set(v) = prefs.edit().putString("title", v).apply()
    var artist: String
        get() = prefs.getString("artist", "") ?: ""
        set(v) = prefs.edit().putString("artist", v).apply()
    var cover: String
        get() = prefs.getString("cover", "") ?: ""
        set(v) = prefs.edit().putString("cover", v).apply()
}
