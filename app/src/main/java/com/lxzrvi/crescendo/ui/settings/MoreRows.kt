package com.lxzrvi.crescendo.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import com.lxzrvi.crescendo.data.RecentSearches
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.music.MusicColors

@Composable
private fun Toggle(colors: MusicColors, title: String, meta: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(meta, color = colors.muted, fontSize = 11.sp)
        }
        Switch(
            on, set,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface, checkedTrackColor = colors.fg,
                uncheckedThumbColor = colors.muted, uncheckedTrackColor = colors.fill, uncheckedBorderColor = colors.fill,
            ),
        )
    }
}

/** What sits behind things: the colours on Home and the blur under the status bar. */
@Composable
fun BackgroundRows(colors: MusicColors) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Toggle(colors, "Home colours", "Soft colours at the top of Home", UiPrefs.homeGlow) { UiPrefs.homeGlow(it) }
        Toggle(colors, "Status bar blur", "Blur what scrolls under the clock", UiPrefs.statusBlur) { UiPrefs.statusBlur(it) }
    }
}

@Composable
fun BehaviourRows(colors: MusicColors) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Toggle(colors, "Swipe mini player", "Left or right changes the song", UiPrefs.miniSwipe) { UiPrefs.miniSwipe(it) }
        Toggle(colors, "Swipe down to close", "Pulling the mini player down stops playback", UiPrefs.miniClose) { UiPrefs.miniClose(it) }
        Toggle(colors, "Audio quality line", "Codec and bitrate under the progress bar", UiPrefs.qualityLine) { UiPrefs.qualityLine(it) }
        Toggle(colors, "Keep screen on", "While the player is open and playing", UiPrefs.keepAwake) { UiPrefs.keepAwake(it) }
        Toggle(colors, "Skip opening animation", "Go straight to the app", UiPrefs.skipIntro) { UiPrefs.skipIntro(it) }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text("Open the app on", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                listOf("Home", "Library").forEachIndexed { i, name ->
                    val on = i == UiPrefs.startTab
                    Box(
                        Modifier.weight(1f).height(34.dp).clip(CircleShape).background(if (on) colors.fg else colors.fill).clickable { UiPrefs.startTab(i) },
                        Alignment.Center,
                    ) { Text(name, color = if (on) colors.bg else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
fun StorageRows(colors: MusicColors) {
    val context = LocalContext.current
    fun action(title: String, meta: String, run: () -> Unit): @Composable () -> Unit = {
        Column(
            Modifier.fillMaxWidth().clickable { run(); Toast.makeText(context, "Cleared", Toast.LENGTH_SHORT).show() }
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(meta, color = colors.muted, fontSize = 11.sp)
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Toggle(colors, "Save searches", "Keep a list of recent searches", UiPrefs.saveSearches) { UiPrefs.saveSearches(it) }
        action("Clear search history", "${RecentSearches.items.size} saved") { RecentSearches.clear() }()
        action("Clear image cache", "Covers are downloaded again when needed") {
            val loader = SingletonImageLoader.get(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }()
    }
}
