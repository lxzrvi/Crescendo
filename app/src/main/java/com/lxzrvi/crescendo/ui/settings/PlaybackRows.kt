package com.lxzrvi.crescendo.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.PlaybackPrefs
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors

@Composable
fun PlaybackRows(colors: MusicColors) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().clickable { EqPanel.open = true }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Equaliser", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text(if (PlaybackPrefs.eq) "On" else "Off", color = colors.muted, fontSize = 13.sp)
            Icon(Ios.ChevronRight, null, tint = colors.muted, modifier = Modifier.padding(start = 6.dp).size(16.dp))
        }
        Choice(colors, "Audio quality (from the next song)", listOf(0, 1, 2), PlaybackPrefs.quality, { listOf("Data saver", "Normal", "Best")[it] }) { PlaybackPrefs.quality(it) }
        Choice(colors, "Crossfade", listOf(0, 3, 6, 9, 12), PlaybackPrefs.crossfade, { if (it == 0) "Off" else "${it}s" }) { PlaybackPrefs.crossfade(it) }
        Choice(colors, "Speed", listOf(.75f, 1f, 1.25f, 1.5f, 2f), PlaybackPrefs.speed, { "${it}x" }) { PlaybackPrefs.speed(it) }
        Choice(colors, "Pitch", listOf(.9f, .95f, 1f, 1.05f, 1.1f), PlaybackPrefs.pitch, { "${it}x" }) { PlaybackPrefs.pitch(it) }
        Flip(colors, "Skip silence", "Jumps over quiet gaps in songs", PlaybackPrefs.skipSilence) { PlaybackPrefs.skipSilence(it) }
        Flip(colors, "Pause when unplugged", "Headphones or Bluetooth disconnect", PlaybackPrefs.pauseOnUnplug) { PlaybackPrefs.pauseOnUnplug(it) }
        Flip(colors, "Pause for other apps", "Calls, videos and other players", PlaybackPrefs.pauseForOthers) { PlaybackPrefs.pauseForOthers(it) }
        Flip(colors, "Stop when app is swiped away", "Otherwise music keeps playing", PlaybackPrefs.stopOnClose) { PlaybackPrefs.stopOnClose(it) }
    }
}

@Composable
private fun <T> Choice(colors: MusicColors, title: String, options: List<T>, chosen: T, label: (T) -> String, pick: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val on = option == chosen
                Box(
                    Modifier.weight(1f).height(34.dp).clip(CircleShape).background(if (on) colors.fg else colors.fill).clickable { pick(option) },
                    Alignment.Center,
                ) { Text(label(option), color = if (on) colors.bg else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun Flip(colors: MusicColors, title: String, meta: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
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
