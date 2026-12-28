package com.lxzrvi.crescendo.ui.nowplaying

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.detail.DarkMenu
import com.lxzrvi.crescendo.ui.detail.MenuRow
import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.ui.detail.Separator
import dev.chrisbanes.haze.HazeState

/** Both volumes, where the sound is going, and the way to Bluetooth: the same card as the ⋮ menu. */
@Composable
internal fun OutputCard(model: NowPlayingModel, haze: HazeState, anchor: Rect, onGone: () -> Unit) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var system by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()) }
    val device = deviceName()
    val headset = device != "This device"

    PopMenu(haze, anchor, onGone) { close ->
        Level("App volume", model.volume) { model.vol(it) }
        Separator(DarkMenu)
        Level("System volume", system) {
            system = it
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(it * max), 0) }
        }
        Separator(DarkMenu)
        Device(AIRPLAY, "This phone", if (headset) "Available" else "Playing here", !headset) {}
        Device(HEADPHONES, if (headset) device else "Headset", if (headset) "Playing here" else "Not connected", headset) {}
        Separator(DarkMenu)
        MenuRow(DarkMenu, Ios.ExternalLink, "Bluetooth settings") {
            close { runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }
        }
    }
}

/** A thick pill with a speaker inside it; the percentage shows while it is held. */
@Composable
private fun Level(label: String, value: Float, set: (Float) -> Unit) {
    val apply by rememberUpdatedState(set)
    var held by remember { mutableFloatStateOf(0f) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp)) {
        Text(
            if (held > 0f) "$label  ${Math.round(value * 100)}%" else label,
            color = Color.White.copy(.6f), fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp, bottom = 6.dp),
        )
        Box(
            Modifier.fillMaxWidth().height(44.dp).clip(CircleShape).background(Color.White.copy(.12f))
                .drawBehind { drawRect(Color.White.copy(.92f), size = Size(size.width * value.coerceIn(0f, 1f), size.height)) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        held = 1f
                        apply((down.position.x / size.width).coerceIn(0f, 1f))
                        drag(down.id) { it.consume(); apply((it.position.x / size.width).coerceIn(0f, 1f)) }
                        held = 0f
                    }
                },
            Alignment.CenterStart,
        ) {
            /* dark on the white fill, light on the empty track */
            Ico(SPEAKER_HIGH, if (value > .14f) Color(0xFF221F1E) else Color.White, Modifier.padding(start = 14.dp).size(19.dp))
        }
    }
}

@Composable
private fun Device(icon: Glyph, title: String, detail: String, on: Boolean, pick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = pick).padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(Color.White.copy(if (on) .9f else .12f), CircleShape), Alignment.Center) {
            Ico(icon, if (on) Color(0xFF221F1E) else Color.White, Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(detail, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1)
        }
    }
}
