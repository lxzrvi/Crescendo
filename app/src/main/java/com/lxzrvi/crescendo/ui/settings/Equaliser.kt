package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import android.media.AudioManager
import android.media.audiofx.Equalizer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.PlaybackPrefs
import kotlin.math.roundToInt

private val Ink = Color(0xFF1C1C1E)
private val Tile = Color(0xFF2C2C2E)
private val Blue = Color(0xFF0A84FF)
private val Green = Color(0xFF30D158)

/** The equaliser, opened from Settings or from the player's menu. */
object EqPanel {
    var open by mutableStateOf(false)
}

/** Centre frequencies and range of this phone's equaliser; null if it has none. */
private fun bands(audio: AudioManager): Pair<List<Float>, Float>? = runCatching {
    val e = Equalizer(0, audio.generateAudioSessionId())
    val hz = List(e.numberOfBands.toInt()) { e.getCenterFreq(it.toShort()) / 1000f }
    val top = e.bandLevelRange[1] / 100f
    e.release()
    hz to top
}.getOrNull()

@Composable
fun EqPanelHost() {
    if (!EqPanel.open) return
    /* over the open player there is no page to blur, so the card is solid there */
    val haze = if (NowPlayingSheet.progress.value > .5f) NowPlayingSheet.playerHaze else NowPlayingSheet.haze
    val context = LocalContext.current
    val found = remember { bands(context.getSystemService(AudioManager::class.java)) }
    PopMenu(haze, null, onGone = { EqPanel.open = false }, wanted = 360.dp) { _ ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Equaliser", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Switch(
                    PlaybackPrefs.eq, { PlaybackPrefs.eq(it) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Green, checkedThumbColor = Color.White, uncheckedThumbColor = Color.White, uncheckedTrackColor = Tile, uncheckedBorderColor = Tile),
                )
            }
            if (found == null) Text("This phone has no equaliser", color = Color.White.copy(.6f), fontSize = 13.sp, modifier = Modifier.padding(vertical = 12.dp))
            else {
                val (hz, top) = found
                val gains = List(hz.size) { PlaybackPrefs.gains.getOrElse(it) { 0f } }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp), Arrangement.spacedBy(8.dp)) {
                    PlaybackPrefs.presets.forEach { name ->
                        val wanted = hz.map { PlaybackPrefs.preset(name, it).coerceIn(-top, top) }
                        val on = PlaybackPrefs.eq && wanted.indices.all { kotlin.math.abs(wanted[it] - gains[it]) < .05f }
                        Text(
                            name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(CircleShape).background(if (on) Blue else Tile)
                                .clickable { PlaybackPrefs.gains(wanted); PlaybackPrefs.eq(true) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceEvenly) {
                    hz.forEachIndexed { i, f ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%+d".format(gains[i].roundToInt()), color = Color.White.copy(.6f), fontSize = 11.sp)
                            VerticalBar(gains[i] / top, PlaybackPrefs.eq) { v ->
                                PlaybackPrefs.gains(gains.toMutableList().also { it[i] = v * top })
                                if (!PlaybackPrefs.eq) PlaybackPrefs.eq(true)
                            }
                            Text(if (f >= 1000) "${(f / 1000).roundToInt()}k" else "${f.roundToInt()}", color = Color.White.copy(.6f), fontSize = 11.sp)
                        }
                    }
                }
            }
            Level("Bass boost", PlaybackPrefs.bass) { PlaybackPrefs.bass(it) }
            Level("Surround", PlaybackPrefs.surround) { PlaybackPrefs.surround(it) }
            Level("Volume boost", PlaybackPrefs.boost) { PlaybackPrefs.boost(it) }
        }
    }
}

/** -1..1, filled from the middle. */
@Composable
private fun VerticalBar(value: Float, on: Boolean, set: (Float) -> Unit) {
    val apply by rememberUpdatedState(set)
    Box(
        Modifier.padding(vertical = 6.dp).width(34.dp).height(170.dp)
            .drawBehind {
                /* no thumb: the fill runs from the middle and ends in a round tip */
                val w = 14.dp.toPx()
                val x = (size.width - w) / 2
                val r = CornerRadius(w / 2)
                val y = w / 2 + (1f - (value.coerceIn(-1f, 1f) + 1f) / 2f) * (size.height - w)
                val mid = size.height / 2
                drawRoundRect(Tile, Offset(x, 0f), Size(w, size.height), r)
                drawRoundRect(
                    if (on) Blue else Color.White.copy(.35f), Offset(x, minOf(y, mid) - w / 2),
                    Size(w, kotlin.math.abs(mid - y) + w), r,
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun at(y: Float) {
                        val knob = 7.dp.toPx()
                        apply((1f - 2f * ((y - knob) / (size.height - 2 * knob))).coerceIn(-1f, 1f))
                    }
                    at(down.position.y)
                    drag(down.id) { it.consume(); at(it.position.y) }
                }
            },
    )
}

@Composable
private fun Level(name: String, value: Float, set: (Float) -> Unit) {
    val apply by rememberUpdatedState(set)
    Text(name, color = Color.White.copy(.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    Box(
        Modifier.fillMaxWidth().height(32.dp).clip(CircleShape).background(Tile)
            .drawBehind {
                val tip = size.height
                drawRoundRect(Blue, size = Size(tip + (size.width - tip) * value.coerceIn(0f, 1f), tip), cornerRadius = CornerRadius(tip / 2))
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    fun at(x: Float) = apply((x / size.width).coerceIn(0f, 1f))
                    at(down.position.x)
                    drag(down.id) { it.consume(); at(it.position.x) }
                }
            },
    )
}
