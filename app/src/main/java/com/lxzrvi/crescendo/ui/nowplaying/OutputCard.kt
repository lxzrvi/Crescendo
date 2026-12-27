package com.lxzrvi.crescendo.ui.nowplaying

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.UiPrefs
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlinx.coroutines.launch

/** "Audio output": both volumes, where the sound is going, and the way to Bluetooth. */
@Composable
internal fun OutputCard(model: NowPlayingModel, haze: HazeState, onGone: () -> Unit) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var system by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()) }
    val device = deviceName()
    val headset = device != "This device"
    val open = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var pulled by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(.86f, 320f)) }
    fun close() {
        scope.launch {
            open.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
            onGone()
        }
    }
    BackHandler { close() }
    fun bluetooth() {
        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        close()
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(.46f)).pointerInput(Unit) { detectTapGestures { close() } },
        )
        val shape = RoundedCornerShape(40.dp)
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp).fillMaxWidth()
                .graphicsLayer { translationY = (1f - open.value) * (size.height + 40.dp.toPx()) + pulled }
                .clip(shape)
                .hazeEffect(
                    haze,
                    HazeStyle(
                        backgroundColor = Color(0xFF221F1E), tints = listOf(HazeTint(Color(0xFF221F1E).copy(if (UiPrefs.liquid) .72f else .97f))),
                        blurRadius = if (UiPrefs.liquid) 32.dp else 0.dp, noiseFactor = 0f, fallbackTint = HazeTint(Color(0xF2221F1E)),
                    ),
                )
                .border(0.6.dp, Color.White.copy(.14f), shape)
                .pointerInput(Unit) { detectTapGestures { } }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (pulled > 80.dp.toPx()) close() else pulled = 0f },
                        onDragCancel = { pulled = 0f },
                    ) { change, dy -> change.consume(); pulled = (pulled + dy).coerceAtLeast(0f) }
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Audio output", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Level("App Volume", model.volume, Modifier.weight(1f)) { model.vol(it) }
                Level("System Volume", system, Modifier.weight(1f)) {
                    system = it
                    runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(it * max), 0) }
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(.08f))) {
                Device("This phone", if (headset) "Available" else "Playing here", !headset) {}
                Device(if (headset) device else "Headset", if (headset) "Playing here" else "No headset connected", headset) {
                    if (!headset) bluetooth()
                }
            }
            Text(
                "Open Bluetooth Settings  ›", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.White.copy(.08f))
                    .clickable { bluetooth() }.padding(horizontal = 18.dp, vertical = 17.dp),
            )
        }
    }
}

/** A thick level bar: white fill, the percentage shown while it is held. */
@Composable
private fun Level(label: String, value: Float, modifier: Modifier, set: (Float) -> Unit) {
    val apply by rememberUpdatedState(set)
    var held by remember { mutableFloatStateOf(0f) }
    Column(modifier) {
        Text(label, color = Color.White.copy(.7f), fontSize = 12.sp, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        Box(
            Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(20.dp)).background(Color.White.copy(.12f))
                .drawBehind { drawRect(Color.White.copy(.94f), size = Size(size.width * value.coerceIn(0f, 1f), size.height)) }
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
            Alignment.Center,
        ) {
            if (held > 0f) Text(
                "${Math.round(value * 100)}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(Color(0xFF181615), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun Device(title: String, detail: String, on: Boolean, pick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color.White.copy(if (on) .12f else 0f)).clickable(onClick = pick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(Color.White.copy(.14f), CircleShape), Alignment.Center) {
            Ico(HEADPHONES, Color.White, Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            Text(detail, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1)
        }
        if (on) Text("✓", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
