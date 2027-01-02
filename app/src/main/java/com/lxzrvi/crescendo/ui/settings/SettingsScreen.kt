package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.Wallpaper
import com.lxzrvi.crescendo.ui.WallpaperLayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.lxzrvi.crescendo.ui.detail.frost
import dev.chrisbanes.haze.HazeState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import com.lxzrvi.crescendo.auth.YouTubeConnectActivity
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Accent
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.LyricsEffect
import com.lxzrvi.crescendo.data.LyricsHub
import com.lxzrvi.crescendo.data.LyricsProvider
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.data.PlaybackPrefs
import com.lxzrvi.crescendo.data.RecentSearches
import com.lxzrvi.crescendo.data.SleepTimer
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.theme.FontSettings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The sub-page that is open, by name. */
object SettingsNav {
    private val trail = mutableStateListOf<String>()
    /** The page on top. Setting a name steps into it; null leaves every page. */
    var open: String?
        get() = trail.lastOrNull()
        set(page) {
            if (page == null) trail.clear() else if (trail.lastOrNull() != page) trail.add(page)
        }
    val path: List<String> get() = trail
    fun back() {
        if (trail.isNotEmpty()) trail.removeAt(trail.lastIndex)
    }
    var query by mutableStateOf("")
}

/** The search at the head of Settings: bigger, pinned below the status bar, frosted over what passes under. */
@Composable
internal fun SettingsSearchBar(colors: MusicColors, haze: HazeState) {
    val focus = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 8.dp).height(56.dp)
            .frost(haze, CircleShape, colors.card.copy(.82f)).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ios.Search, null, tint = colors.muted, modifier = Modifier.size(22.dp))
        BasicTextField(
            SettingsNav.query, { SettingsNav.query = it }, singleLine = true,
            textStyle = TextStyle(color = colors.fg, fontSize = 17.sp), cursorBrush = SolidColor(colors.fg),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            modifier = Modifier.weight(1f).padding(start = 12.dp),
            decorationBox = { field ->
                if (SettingsNav.query.isEmpty()) Text("Search settings", color = colors.muted, fontSize = 17.sp)
                field()
            },
        )
        if (SettingsNav.query.isNotEmpty()) Icon(
            Ios.Close, "Clear", tint = colors.muted,
            modifier = Modifier.clip(CircleShape).clickable { SettingsNav.query = ""; focus.clearFocus() }.padding(6.dp).size(18.dp),
        )
    }
}

private class Opt(val words: String, val head: Pair<String, ImageVector>? = null, val draw: @Composable () -> Unit)

/** The options under one heading inside a category. */
private class Group(val name: String, val icon: ImageVector, val opts: List<Opt>)

private class Block(val name: String, val icon: ImageVector, val items: List<Opt>) {
    val opts = items.filter { it.head == null }
    val groups: List<Group> = buildList {
        var head: Pair<String, ImageVector>? = null
        val held = mutableListOf<Opt>()
        fun close() {
            head?.let { add(Group(it.first, it.second, held.toList())) }
            held.clear()
        }
        items.forEach { if (it.head != null) { close(); head = it.head } else held.add(it) }
        close()
    }
}

internal fun say(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

private fun open(context: Context, intent: Intent) {
    runCatching { context.startActivity(intent) }.onFailure { say(context, "Nothing on this phone can open that") }
}

private val DarkGrounds = listOf(0xFF000000, 0xFF0A0A0D, 0xFF0D1117, 0xFF110E16, 0xFF0E1311)
private val LightGrounds = listOf(0xFFEFEFEF, 0xFFF2F2F7, 0xFFFFFFFF, 0xFFEEF2F6, 0xFFF5F3FF, 0xFFFEF2F2)
private val AccentChoices = listOf(0xFF3B82F6, 0xFF1DB954, 0xFFA855F7, 0xFFEC4899, 0xFFF97316, 0xFF06B6D4, 0xFF22C55E, 0xFFF5F5F7)
private val SleepChoices = listOf(5, 10, 15, 30, 45, 60)
private val ClearDays = listOf(0, 1, 7, 30)

/** The order of Home's sections. */
val HomeSections = listOf(
    "reque" to "Recommendations", "quick" to "Quick picks", "top" to "Top picks",
    "shelves" to "More sections", "artists" to "Suggested artists",
)

fun homeOrder(): List<String> {
    val saved = Options.text("homeOrder").split(',').filter { key -> HomeSections.any { it.first == key } }
    return saved + HomeSections.map { it.first }.filterNot { it in saved }
}

private fun secs(v: Float) = "${v.toInt()}s"
private fun percent(v: Float) = "${(v * 100).toInt()}%"

/** The list on the Settings tab: the profile card, then each group in its card. */
@Composable
fun SettingsHome(vm: MusicViewModel, colors: MusicColors) {
    val context = LocalContext.current
    val account by vm.account.collectAsStateWithLifecycle()
    val connected by vm.connected.collectAsStateWithLifecycle()
    val query = SettingsNav.query
    val connect = { open(context, Intent(context, YouTubeConnectActivity::class.java)) }
    fun logOut() {
        Confirm.ask = Ask(
            "Are you sure you want to log out?",
            "Your music library stays safe in your Google account. But suggestions and other things kept on this phone " +
                "may not be saved, and you may not find them again, so think once more.",
            "Log out",
        ) { vm.disconnectYouTube() }
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(if (Options.int("density") == 1) 14.dp else 22.dp)) {
        if (query.isBlank()) AccountCard(
            if (connected) account?.name ?: "YouTube Music" else "Sign in",
            if (connected) account?.email ?: account?.handle ?: "Connected" else "YouTube Music: your mixes, likes and playlists",
            account?.photoUrl?.takeIf { connected }, colors,
            if (connected) Modifier else Modifier.clickable { connect() },
        ) {
            if (connected) Box(
                Modifier.size(40.dp).clip(CircleShape).background(colors.fill).clickable { logOut() }, Alignment.Center,
            ) { Icon(Ios.Unlink, "Log out", tint = Danger, modifier = Modifier.size(19.dp)) }
            else Icon(Ios.ChevronRight, null, tint = colors.fg, modifier = Modifier.size(18.dp))
        }

        val q = query.trim()
        if (q.isEmpty()) blocks(colors).forEach { block ->
            Card(colors) {
                val inside = block.groups.joinToString(", ") { it.name }
                Step(colors, block.name, inside.ifEmpty { null }, block.icon) { SettingsNav.open = "cat:${block.name}" }
            }
        } else blocks(colors).forEach { block ->
            val found = if (block.name.contains(q, true)) block.opts else block.opts.filter { it.words.contains(q, true) }
            if (found.isNotEmpty()) Column {
                Label(colors, block.name)
                Card(colors) { found.forEach { it.draw() } }
            }
        }
        if (query.isBlank()) SupportCard(colors, closable = false)
        ConfirmHost(colors)
    }
}

@Composable
private fun blocks(colors: MusicColors): List<Block> {
    val context = LocalContext.current
    fun opt(words: String, draw: @Composable () -> Unit) = Opt(words, draw = draw)
    fun head(name: String, icon: ImageVector) = Opt(name, name to icon) {}
    fun go(page: String, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String? = null, words: String = "") =
        opt("$title $words") { Go(colors, icon, title, value) { SettingsNav.open = page } }
    fun flag(key: String, default: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, detail: String? = null) =
        opt("$title ${detail.orEmpty()}") { Toggle(colors, icon, title, Options.flag(key, default), detail) { Options.set(key, it) } }
    val sleep = SleepTimer.label

    return listOf(
        Block("Appearance", Ios.Sparkles, listOf(
            head("Theme and colours", Ios.Moon),
            opt("theme mode light dark system") {
                Line(colors, Ios.Moon, "Theme")
                Segments(colors, listOf("Light", "Dark", "System"), listOf(1, 2, 0).indexOf(Options.int("theme")).coerceAtLeast(0)) { Options.set("theme", listOf(1, 2, 0)[it]) }
            },
            go("accent", Ios.Sparkles, "Accent colour", words = "theme custom hex"),
            go("ground", Ios.Picture, "App background", words = "solid colour"),
            opt("home colours glow") { Toggle(colors, Ios.Home, "Home colours", UiPrefs.homeGlow, "Soft colours at the top of Home") { UiPrefs.homeGlow(it) } },
            head("App icon and logo", Ios.Disc),
            go("icons", Ios.Disc, "App icon and logo", words = "launcher new classic old black white"),
            head("Text and size", Ios.Maximize),
            opt("font typeface") { Go(colors, Ios.Note, "Font", FontSettings.current.label) { FontCard.open = true } },
            opt("font size text") {
                Slide(colors, "Font size", UiPrefs.textScale * 14f, 12f..20f, 1f, { "${it.toInt()}" }) { UiPrefs.textScale(it / 14f) }
            },
            opt("ui size scale") {
                Line(colors, Ios.Maximize, "UI size")
                val scales = listOf(.9f, 1f, 1.1f)
                Segments(colors, listOf("Small", "Default", "Big"), scales.indices.minByOrNull { kotlin.math.abs(scales[it] - UiPrefs.uiScale) } ?: 1) { UiPrefs.uiScale(scales[it]) }
            },
            opt("layout density compact comfortable") {
                Line(colors, Ios.ListMusic, "Layout density")
                Segments(colors, listOf("Comfortable", "Compact"), Options.int("density")) { Options.set("density", it) }
            },
            head("Effects", Ios.Cloud),
            opt("liquid effect glass blur") { Toggle(colors, Ios.Disc, "Liquid effect", UiPrefs.liquid, "Live blur and glass across the app") { UiPrefs.liquid(it) } },
            opt("status bar blur header") { Toggle(colors, Ios.Cloud, "Header blur", UiPrefs.statusBlur, "Blur what scrolls under the clock") { UiPrefs.statusBlur(it) } },
            opt("skip opening animation reduce") { Toggle(colors, Ios.Sparkles, "Skip opening animation", UiPrefs.skipIntro) { UiPrefs.skipIntro(it) } },
        )),
        Block("Home & Navigation", Ios.Home, listOf(
            head("Suggestions carousel", Ios.Picture),
            opt("suggestions carousel style curved gallery cards") {
                Line(colors, Ios.Picture, "Suggestions on Home")
                Segments(colors, listOf("Curved", "Gallery"), Options.int("suggestStyle")) { Options.set("suggestStyle", it) }
            },
            opt("suggestions carousel height size tall short") {
                if (Options.int("suggestStyle") == 0) Slide(colors, "Carousel height", Options.float("curveHeight", 1f), .7f..1.25f, .05f, ::percent) { Options.set("curveHeight", it) }
                else Line(colors, Ios.Info, "Carousel height", "Choose the Curved style to change it")
            },
            head("Home screen widget", Ios.PicturePlus),
            go("widgets", Ios.PicturePlus, "Home screen widgets", words = "add customize disc player studio layout"),
            head("Home page", Ios.ListMusic),
            opt("open app on start tab") {
                Line(colors, Ios.Library, "Open the app on")
                Segments(colors, listOf("Home", "Library"), UiPrefs.startTab) { UiPrefs.startTab(it) }
            },
            go("home", Ios.Home, "Arrange Home sections"),
            head("Navigation bar", Ios.Discover),
            flag("discoverTab", false, Ios.Discover, "Add Discover to navbar", "A fourth tab; the card on Home goes away"),
        )),
        Block("Player & Gestures", Ios.CirclePlay, listOf(
            head("Now playing", Ios.Disc),
            opt("now playing player style ios material expressive m3 crescendo cover small full background bg") {
                Line(colors, Ios.Disc, "Now playing style")
                Segments(colors, listOf("Crescendo", "iOS", "M3"), listOf(2, 0, 1).indexOf(Options.int("playerStyle", 2)).coerceAtLeast(0)) { Options.set("playerStyle", listOf(2, 0, 1)[it]) }
                Unfold(Options.int("playerStyle", 2) == 2) {
                    Column {
                        Line(colors, Ios.Picture, "Cover")
                        Segments(colors, listOf("Cover Small", "Cover Full BG"), Options.int("cresCover", 1)) { Options.set("cresCover", it) }
                    }
                }
                Unfold(Options.int("playerStyle", 2) == 1) {
                    Column {
                        Line(colors, Ios.Picture, "Player background")
                        Segments(colors, listOf("Blurred cover", "Solid colour"), Options.int("m3bg")) { Options.set("m3bg", it) }
                    }
                }
            },
            opt("audio quality line") { Toggle(colors, Ios.Info, "Audio quality line", UiPrefs.qualityLine, "Under the progress bar") { UiPrefs.qualityLine(it) } },
            opt("keep screen on") { Toggle(colors, Ios.Maximize, "Keep screen on", UiPrefs.keepAwake, "While the player is open") { UiPrefs.keepAwake(it) } },
            head("Mini player", Ios.ArrowRight),
            opt("swipe mini player") { Toggle(colors, Ios.ArrowRight, "Swipe mini player", UiPrefs.miniSwipe, "Left or right changes the song") { UiPrefs.miniSwipe(it) } },
            opt("swipe down to close") { Toggle(colors, Ios.ChevronDown, "Swipe down to close", UiPrefs.miniClose, "Pulling the mini player down stops playback") { UiPrefs.miniClose(it) } },
            head("Lyrics", Ios.Note),
            go("lyrics", Ios.Note, "Lyrics", words = "size effect translation source"),
            head("Touch", Ios.Accessibility),
            flag("haptics", true, Ios.Accessibility, "Touch vibration", "Tabs, search and settings"),
        )),
        Block("Covers & Artwork", Ios.Picture, listOf(
            opt("cover quality moving covers wi-fi only automatic artwork sharpen thumbnails sources cache limit clear cached") { ArtworkSettingsRows(colors) },
        )),
        Block("Playback", Ios.Shuffle, listOf(
            head("Queue and start", Ios.History),
            opt("online offline mode") {
                Line(colors, Ios.Wifi, "Mode", "Offline plays only what is on this phone")
                Segments(colors, listOf("Online", "Offline"), if (Options.flag("offlineMode")) 1 else 0) { Options.set("offlineMode", it == 1) }
            },
            flag("remember", true, Ios.History, "Remember last played", "Reopen with the same queue and place"),
            opt("autoplay endless radio") {
                val state by CRIPlayerManager.state.collectAsStateWithLifecycle()
                Toggle(colors, Ios.Radio, "Autoplay", state.endless, "Similar songs when the queue runs low") { if (it != state.endless) CRIPlayerManager.toggleEndless() }
            },
            opt("gapless") { Line(colors, Ios.ArrowRight, "Gapless playback", "Albums run on without a break") { Badge(colors, "Always on") } },
            head("Transitions", Ios.Shuffle),
            go("crossfade", Ios.Shuffle, "Crossfade", PlaybackPrefs.crossfade.let { if (it == 0) "Off" else "${it}s" }),
            go("fade", Ios.Speaker, "Fade in and out", if (Options.flag("fade")) "On" else "Off"),
            head("Speed and timer", Ios.Timer),
            opt("sleep timer") {
                val names = listOf("Off") + SleepChoices.map { "$it min" } + "End of song"
                val chosen = when {
                    sleep == null -> 0
                    sleep == "After this song" -> names.lastIndex
                    else -> -1
                }
                Drop(colors, Ios.Timer, "Sleep timer", if (chosen < 0) names + sleep.orEmpty() else names, if (chosen < 0) names.size else chosen) {
                    when {
                        it == 0 -> SleepTimer.off()
                        it <= SleepChoices.size -> SleepTimer.after(SleepChoices[it - 1])
                        it == SleepChoices.size + 1 -> SleepTimer.afterSong()
                    }
                }
            },
            opt("playback speed") { Slide(colors, "Speed", PlaybackPrefs.speed, .5f..2f, .05f, { "%.2fx".format(it) }) { PlaybackPrefs.speed(it) } },
            opt("pitch") { Slide(colors, "Pitch", PlaybackPrefs.pitch, .8f..1.2f, .01f, { "%.2fx".format(it) }) { PlaybackPrefs.pitch(it) } },
            opt("skip silence") { Toggle(colors, Ios.ArrowRight, "Skip silence", PlaybackPrefs.skipSilence, "Jumps over quiet gaps") { PlaybackPrefs.skipSilence(it) } },
            opt("stop when swiped away") { Toggle(colors, Ios.Close, "Stop when app is swiped away", PlaybackPrefs.stopOnClose) { PlaybackPrefs.stopOnClose(it) } },
        )),
        Block("Audio & Effects", Ios.Speaker, listOf(
            head("Quality", Ios.Speaker),
            opt("audio quality streaming bitrate") {
                Line(colors, Ios.Speaker, "Audio quality", "From the next song")
                Segments(colors, listOf("Data saver", "Normal", "Best"), PlaybackPrefs.quality) { PlaybackPrefs.quality(it) }
            },
            head("Equaliser", Ios.Radio),
            opt("equaliser equalizer eq") { Go(colors, Ios.Radio, "Equaliser", if (PlaybackPrefs.eq) "On" else "Off") { EqPanel.open = true } },
            opt("my eq preset save custom") {
                Line(colors, Ios.Plus, "Save equaliser as my preset", click = {
                    Options.set("myEq", PlaybackPrefs.gains.joinToString(";"))
                    say(context, "Saved")
                })
                if (Options.text("myEq").isNotEmpty()) Line(colors, Ios.CirclePlay, "Use my preset", click = {
                    PlaybackPrefs.gains(Options.text("myEq").split(';').mapNotNull { it.toFloatOrNull() })
                    PlaybackPrefs.eq(true)
                    say(context, "Applied")
                })
            },
            head("Sound", Ios.Sparkles),
            opt("sound bass treble surround boost") {
                Slide(colors, "Bass boost", PlaybackPrefs.bass, 0f..1f, .05f, ::percent) { PlaybackPrefs.bass(it) }
                Slide(colors, "Treble boost", Options.float("treble"), 0f..1f, .05f, ::percent) { Options.set("treble", it) }
                Slide(colors, "Virtual surround", PlaybackPrefs.surround, 0f..1f, .05f, ::percent) { PlaybackPrefs.surround(it) }
                Slide(colors, "Volume boost", PlaybackPrefs.boost, 0f..1f, .05f, ::percent) { PlaybackPrefs.boost(it) }
            },
            flag("levelling", false, Ios.Sparkles, "Loudness levelling", "Evens out loud and quiet songs (Android 9+)"),
            flag("mono", false, Ios.Disc, "Mono audio", "Both ears hear the same"),
            opt("balance left right") {
                Slide(colors, "Balance", Options.float("balance") * 100f, -100f..100f, 5f, { if (it == 0f) "Centre" else if (it < 0) "L ${-it.toInt()}" else "R ${it.toInt()}" }) { Options.set("balance", it / 100f) }
            },
            head("Space and reverb", Ios.Cloud),
            opt("spatial 3d 8d surround headphones sound") {
                Line(colors, Ios.Disc, "Spatial audio", "Use headphones. Bass stays centred while voices and beats move")
                Drop(colors, Ios.Sparkles, "Effect", listOf("Off", "Wide stage", "Front room", "8D orbit", "Voices and beats apart"), Options.int("spatial")) { Options.set("spatial", it) }
                if (Options.int("spatial") != 0) {
                    Slide(colors, "Width", Options.float("spatialWidth", .7f), 0f..1.5f, .1f, ::percent) { Options.set("spatialWidth", it) }
                    Slide(colors, "Bass weight", Options.float("spatialBass"), 0f..1f, .1f, ::percent) { Options.set("spatialBass", it) }
                }
                if (Options.int("spatial") >= 2) Slide(colors, "Depth", Options.float("spatialDepth", .8f), .1f..1f, .1f, ::percent) { Options.set("spatialDepth", it) }
                if (Options.int("spatial") >= 3) Slide(colors, "Seconds per turn", Options.float("spatialTurn", 10f), 4f..24f, 1f, ::secs) { Options.set("spatialTurn", it) }
            },
            opt("reverb room hall studio") {
                Drop(colors, Ios.Cloud, "Reverb", listOf("Off", "Room", "Hall", "Studio"), Options.int("reverb")) { Options.set("reverb", it) }
                if (Options.int("reverb") != 0) Slide(colors, "Reverb strength", Options.float("reverbLevel", .5f), 0f..1f, .05f, ::percent) { Options.set("reverbLevel", it) }
            },
            opt("dolby atmos phone sound effects system equaliser") { PhoneSound(colors) },
        )),
        Block("Music Preferences", Ios.Note, listOf(
            head("Languages and genres", Ios.Note),
            opt("languages hindi punjabi english") { Chips(colors, "Languages", listOf("Hindi", "Punjabi", "English", "Tamil", "Telugu", "Bengali", "Marathi", "Haryanvi", "Bhojpuri", "Korean"), "langs") },
            opt("genres pop rock lofi") { Chips(colors, "Genres", listOf("Pop", "Hip hop", "Romantic", "Lofi", "Devotional", "Rock", "Classical", "EDM", "Ghazal", "Indie"), "genres") },
            head("Filters", Ios.Shield),
            flag("clean", false, Ios.Shield, "Hide explicit songs", "Left out of queues and autoplay"),
            flag("personal", true, Ios.Sparkles, "Personal recommendations", "Built from what you listen to"),
            opt("reset preferences") {
                Line(colors, Ios.Trash, "Reset music preferences", tone = Danger, click = {
                    Confirm.ask = Ask("Reset preferences?", "Languages, genres and filters go back to the start.", "Reset") {
                        Options.set("langs", ""); Options.set("genres", ""); Options.set("clean", false); Options.set("personal", true)
                    }
                })
            },
        )),
        Block("Search", Ios.Search, listOf(
            flag("suggest", true, Ios.Search, "Search suggestions", "Words offered while you type"),
            opt("save search history") { Toggle(colors, Ios.History, "Save search history", UiPrefs.saveSearches) { UiPrefs.saveSearches(it) } },
            opt("clear search history") {
                Line(colors, Ios.Trash, "Clear search history", "${RecentSearches.items.size} saved", tone = Danger, click = {
                    Confirm.ask = Ask("Clear history?", "All recent searches are removed.", "Clear") { RecentSearches.clear() }
                })
            },
        )),
        Block("Downloads & Storage", Ios.Download, listOf(
            head("Downloads", Ios.Download),
            flag("wifiOnly", false, Ios.Wifi, "Download on Wi-Fi only"),
            go("downloads", Ios.Download, "Manage downloads", "${Downloads.tracks.size}"),
            opt("delete all downloads") {
                Line(colors, Ios.Trash, "Delete all downloads", tone = Danger, click = {
                    Confirm.ask = Ask("Delete all downloads?", "${Downloads.tracks.size} saved songs are removed from this phone.", "Delete") {
                        Downloads.tracks.map { it.id }.forEach { Downloads.remove(it) }
                        say(context, "Deleted")
                    }
                })
            },
            head("Storage and data", Ios.HardDrive),
            flag("dataSaver", false, Ios.Cloud, "Mobile data saver", "Lowest audio quality on mobile data"),
            go("storage", Ios.HardDrive, "Storage usage"),
            opt("auto delete cache daily weekly monthly") {
                Drop(colors, Ios.Clock, "Clear image cache", listOf("Never", "Daily", "Weekly", "Monthly"), ClearDays.indexOf(Options.int("clearDays")).coerceAtLeast(0)) { Options.set("clearDays", ClearDays[it]) }
            },
            opt("clear cache now") {
                Line(colors, Ios.Trash, "Clear cache now", tone = Danger, click = {
                    Confirm.ask = Ask("Clear cache?", "Covers are downloaded again when needed.", "Clear") {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        say(context, "Cleared")
                    }
                })
            },
        )),
        Block("Calls & Devices", Ios.Bell, listOf(
            opt("pause during calls other apps resume") { Toggle(colors, Ios.Bell, "Pause for calls and other apps", PlaybackPrefs.pauseForOthers, "Comes back after a call") { PlaybackPrefs.pauseForOthers(it) } },
            opt("pause on disconnect headphones") { Toggle(colors, Ios.Speaker, "Pause on disconnect", PlaybackPrefs.pauseOnUnplug, "Headphones or Bluetooth") { PlaybackPrefs.pauseOnUnplug(it) } },
            flag("btPlay", false, Ios.CirclePlay, "Bluetooth auto play", "While the player is still running"),
        )),
        Block("About", Ios.Info, listOf(
            opt("battery optimisation background") {
                Go(colors, Ios.Timer, "Battery optimisation", detail = "Let music keep playing in the background") { open(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            },
            go("faq", Ios.Info, "Help and FAQs"),
            opt("report a problem contact") {
                Go(colors, Ios.Mail, "Report a problem") { open(context, Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/lxzrvi/Crescendo/issues"))) }
            },
            go("privacy", Ios.Lock, "Privacy"),
            opt("about app version") {
                val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
                Line(colors, Ios.Info, "Crescendo", "Music player by Lx") { Badge(colors, version) }
            },
        )),
    )
}

private val Titles = mapOf(
    "accent" to "Accent colour", "ground" to "App background", "crossfade" to "Crossfade", "fade" to "Fade in and out",
    "downloads" to "Downloads", "storage" to "Storage usage", "home" to "Home sections", "lyrics" to "Lyrics", "widgets" to "Widgets",
    "faq" to "Help and FAQs", "privacy" to "Privacy", "icons" to "App icon and logo",
)

/** The open sub-page, over the whole screen. */
@Composable
fun SettingsSubPage(colors: MusicColors, visible: Boolean) {
    val target = SettingsNav.open.takeIf { visible }
    var last by remember { mutableStateOf("accent") }
    if (target != null) last = target
    BackHandler(target != null) { SettingsNav.back() }
    AnimatedVisibility(
        visible = target != null,
        enter = slideInHorizontally(tween(320)) { it / 3 } + fadeIn(tween(220)),
        exit = slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(180)),
    ) {
        Box(Modifier.fillMaxSize().background(colors.bg).pointerInput(Unit) {}) {
        WallpaperLayer(colors.dark)
        /* each level slides over the one it came from */
        AnimatedContent(
            last, transitionSpec = { fadeIn(tween(240)) + slideInHorizontally(tween(300)) { it / 5 } togetherWith fadeOut(tween(160)) }, label = "page",
        ) { page ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .statusBarsPadding().padding(PaddingValues(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 204.dp)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(colors.card).clickable { SettingsNav.back() }, Alignment.Center) {
                    Icon(Ios.ChevronLeft, "Back", tint = colors.fg, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.padding(start = 12.dp)) {
                    val trail = SettingsNav.path.take(SettingsNav.path.indexOf(page) + 1).ifEmpty { listOf(page) }
                    Text(title(page), color = colors.fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Settings › " + trail.joinToString(" › ") { title(it) }, color = colors.muted, fontSize = 11.5.sp)
                }
            }
            when {
                page.startsWith("cat:") -> Category(page.removePrefix("cat:"), colors)
                page.startsWith("grp:") -> GroupPage(page.removePrefix("grp:"), colors)
                else -> Page(page, colors)
            }
            ConfirmHost(colors)
        }
        }
        }
    }
}

private fun title(page: String) =
    if (page.startsWith("cat:") || page.startsWith("grp:")) page.drop(4).substringAfter('/') else Titles[page].orEmpty()

/** One category: a card for each heading, or the options themselves when it has none. */
@Composable
private fun Category(name: String, colors: MusicColors) {
    val block = blocks(colors).firstOrNull { it.name == name } ?: return
    if (block.groups.isEmpty()) Card(colors) { block.opts.forEach { it.draw() } }
    else block.groups.forEach { group ->
        Card(colors) {
            /* a heading with a page of its own needs no page before it */
            Step(colors, group.name, null, group.icon) { SettingsNav.open = Direct[group.name] ?: "grp:$name/${group.name}" }
        }
    }
}

@Composable
private fun GroupPage(at: String, colors: MusicColors) {
    val group = blocks(colors).firstOrNull { it.name == at.substringBefore('/') }
        ?.groups?.firstOrNull { it.name == at.substringAfter('/') } ?: return
    Card(colors) { group.opts.forEach { it.draw() } }
}

/* headings that only lead to one page */
private val Direct = mapOf("App icon and logo" to "icons", "Home screen widget" to "widgets", "Lyrics" to "lyrics")

@Composable
private fun Page(name: String, colors: MusicColors) {
    val context = LocalContext.current
    when (name) {
        "accent" -> Card(colors) {
            Toggle(colors, Ios.Picture, "From the playing cover", Accent.argb == null) { Accent.set(if (it) null else AccentChoices[0].toInt()) }
            Swatches(Accent.argb, AccentChoices, colors.fg) { Accent.set(it) }
            Line(colors, Ios.Sparkles, "Custom colour", "Colour square and hex code", click = { AccentPick.colors = colors }) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(accent))
            }
        }
        "ground" -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val scope = rememberCoroutineScope()
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) scope.launch { if (!Wallpaper.choose(context, uri)) say(context, "That picture could not be opened") }
            }
            Card(colors) {
                Line(colors, Ios.Picture, if (Wallpaper.on) "Change picture" else "Use my own picture", click = { pick.launch("image/*") })
                if (Wallpaper.on) {
                    Slide(colors, "Blur", Options.float("wallpaperBlur", 12f), 0f..100f, 1f, { "${it.toInt()}" }) { Options.set("wallpaperBlur", it) }
                    Slide(colors, "Card opacity", Wallpaper.cardAlpha, .2f..1f, .05f, ::percent) { Options.set("cardAlpha", it) }
                    Line(colors, Ios.Trash, "Remove picture", tone = Danger, click = { Wallpaper.remove(context) })
                }
                Line(
                    colors, Ios.Info, "About the blur",
                    "Your picture is softened on purpose. Nothing is wrong with it: a sharp picture makes text and buttons harder to read.",
                )
            }
            val key = if (colors.dark) "groundDark" else "groundLight"
            Card(colors) {
                Toggle(colors, Ios.Picture, "Default", Options.int(key) == 0) { Options.set(key, if (it) 0 else (if (colors.dark) DarkGrounds[2] else LightGrounds[1]).toInt()) }
                Swatches(Options.int(key).takeIf { it != 0 }, if (colors.dark) DarkGrounds else LightGrounds, colors.fg) { Options.set(key, it) }
            }
        }
        "crossfade" -> Card(colors) {
            val seconds = PlaybackPrefs.crossfade
            Toggle(colors, Ios.Shuffle, "Crossfade", seconds > 0, "The next song starts under the end of this one") { PlaybackPrefs.crossfade(if (it) 6 else 0) }
            if (seconds > 0) {
                Slide(colors, "Length", seconds.toFloat(), 1f..30f, 1f, ::secs) { if (it.toInt() != PlaybackPrefs.crossfade) PlaybackPrefs.crossfade(it.toInt()) }
                Drop(colors, Ios.Sparkles, "Blend style", listOf("Even (recommended)", "Straight", "Gentle", "Full overlap", "Early entry"), Options.int("fadeCurve")) { Options.set("fadeCurve", it) }
                Slide(colors, "Skip quiet ending", Options.float("fadeTrim"), 0f..10f, 1f, ::secs) { Options.set("fadeTrim", it) }
                Toggle(colors, null, "Keep albums gapless", Options.flag("fadeAlbums"), "No blend between songs of one album") { Options.set("fadeAlbums", it) }
            }
        }
        "fade" -> Card(colors) {
            Toggle(colors, Ios.Speaker, "Fade in and out", Options.flag("fade")) { Options.set("fade", it) }
            if (Options.flag("fade")) {
                Slide(colors, "Fade in", Options.float("fadeIn", 2f), 1f..10f, 1f, ::secs) { Options.set("fadeIn", it) }
                Slide(colors, "Fade out at song end", Options.float("fadeOut", 3f), 1f..10f, 1f, ::secs) { Options.set("fadeOut", it) }
                Toggle(colors, null, "Fade in on start", Options.flag("fadeStart", true)) { Options.set("fadeStart", it) }
                Toggle(colors, null, "Fade out on pause and song end", Options.flag("fadeStop", true)) { Options.set("fadeStop", it) }
            }
        }
        "icons" -> Card(colors) {
            Line(colors, Ios.Info, "Icon and logo", "The opening animation follows it. The home screen may take a moment.")
            IconPicker(colors)
        }
        "downloads" -> Card(colors) {
            if (Downloads.tracks.isEmpty()) Line(colors, Ios.Download, "Nothing downloaded yet")
            Downloads.tracks.forEach { track ->
                Line(colors, Ios.Note, track.title, track.artist) {
                    Icon(Ios.Trash, "Delete", tint = Danger, modifier = Modifier.clip(CircleShape).clickable { Downloads.remove(track.id) }.padding(6.dp).size(18.dp))
                }
            }
        }
        "storage" -> {
            fun size(f: File?): Long = f?.walkBottomUp()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
            val used by produceState<Triple<Long, Long, Long>?>(null, Downloads.tracks.size) {
                value = withContext(Dispatchers.IO) {
                    Triple(size(File(context.filesDir, "downloads")), size(File(context.cacheDir, "cri_artwork")), size(context.cacheDir))
                }
            }
            fun mb(bytes: Long) = "%.1f MB".format(bytes / 1048576.0)
            Card(colors) {
                Line(colors, Ios.Download, "Downloaded songs") { Badge(colors, used?.let { mb(it.first) } ?: "…") }
                Line(colors, Ios.Picture, "Cover images") { Badge(colors, used?.let { mb(it.second) } ?: "…") }
                Line(colors, Ios.Folder, "Other cache") { Badge(colors, used?.let { mb((it.third - it.second).coerceAtLeast(0)) } ?: "…") }
            }
        }
        "widgets" -> WidgetSettings(colors)
        "home" -> Card(colors) {
            val order = homeOrder()
            fun move(from: Int, to: Int) {
                if (to !in order.indices) return
                Options.set("homeOrder", order.toMutableList().also { it.add(to, it.removeAt(from)) }.joinToString(","))
            }
            order.forEachIndexed { i, key ->
                Line(colors, null, HomeSections.first { it.first == key }.second) {
                    listOf("↑" to i - 1, "↓" to i + 1).forEach { (arrow, to) ->
                        Box(Modifier.padding(start = 8.dp).size(34.dp).clip(CircleShape).background(colors.fill).clickable { move(i, to) }, Alignment.Center) {
                            Text(arrow, color = colors.fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        "lyrics" -> {
            LaunchedEffect(Unit) { LyricsHub.init(context) }
            Card(colors) {
                Drop(colors, Ios.Globe, "Source", LyricsProvider.entries.map { it.label }, LyricsHub.provider.ordinal) { LyricsHub.chooseProvider(LyricsProvider.entries[it]) }
                Drop(colors, Ios.Sparkles, "Line effect", LyricsEffect.entries.map { it.label }, LyricsHub.effect.ordinal) { LyricsHub.chooseEffect(LyricsEffect.entries[it]) }
                Drop(colors, Ios.Globe, "Translate to", LyricsHub.languages.map { it.second }, LyricsHub.languages.indexOfFirst { it.first == LyricsHub.language }) { LyricsHub.chooseLanguage(LyricsHub.languages[it].first) }
                Toggle(colors, null, "Keep the original line", LyricsHub.both) { LyricsHub.chooseBoth(it) }
                Toggle(colors, null, "Synced lyrics", LyricsHub.timed, "Off shows a plain page") { LyricsHub.chooseTimed(it) }
                Slide(colors, "Line size", LyricsHub.size, 16f..32f, 1f, { "${it.toInt()}" }) { LyricsHub.chooseSize(it) }
                Slide(colors, "Main line size", LyricsHub.mainSize, 20f..40f, 1f, { "${it.toInt()}" }) { LyricsHub.chooseMainSize(it) }
            }
        }
        "faq" -> Card(colors) {
            Line(colors, null, "A song will not play", "Check the connection, then press play again to fetch it afresh.")
            Line(colors, null, "My playlists are missing", "Connect YouTube Music from the card at the top of Settings.")
            Line(colors, null, "Music stops in the background", "Open Battery optimisation and allow Crescendo to run.")
            Line(colors, null, "No lyrics", "Change the source in Settings › Lyrics, or add your own file from the lyrics screen.")
        }
        "privacy" -> Card(colors) {
            Line(colors, null, "Stored on this phone", "Likes, history, playlists, searches and settings stay in the app's own storage.")
            Line(colors, null, "What goes online", "Searches and song requests go to YouTube; lyrics, covers and suggestions go to their providers.")
        }
    }
}
