package com.lxzrvi.crescendo.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.widget.WidgetArt
import com.lxzrvi.crescendo.widget.WidgetHub
import com.lxzrvi.crescendo.widget.WidgetStore
import com.lxzrvi.crescendo.widget.WidgetStyle

/** The spinning disc widget's looks, with a preview in a few shapes. */
@Composable
internal fun WidgetSettings(colors: MusicColors) {
    val context = LocalContext.current
    val store = remember { WidgetStore(context) }
    val art by produceState<Bitmap?>(null) {
        value = WidgetHub.picture(context.applicationContext, CRIPlayerManager.state.value.track?.thumbnail ?: store.cover)
    }
    DiscCard(colors, store, art)
}

/* home screen shapes, in dp */
private val Shapes = listOf("1×2" to (90 to 180), "2×2" to (180 to 180), "4×2" to (320 to 160))

@Composable
private fun AddButton(colors: MusicColors, style: WidgetStyle) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(style.label, color = colors.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            "Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(CircleShape).background(Color(0xFF2563EB)).clickable {
                if (!WidgetHub.add(context, style)) say(context, "Long-press your home screen and pick Widgets, then Crescendo")
            }.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun Hint(colors: MusicColors, text: String) =
    Text(text, color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

@Composable
private fun DiscCard(colors: MusicColors, store: WidgetStore, art: Bitmap?) {
    val context = LocalContext.current
    var dark by remember { mutableStateOf(store.darkDisc) }
    var spin by remember { mutableStateOf(store.spin) }
    var corners by remember { mutableFloatStateOf(store.corners) }
    var paused by remember { mutableStateOf(false) }
    var shape by remember { mutableIntStateOf(1) }
    Card(colors) {
        val (wide, tall) = Shapes[shape].second
        val preview = remember(art, dark, corners, paused, shape) {
            val scene = WidgetHub.scene(context.applicationContext, art, playing = !paused)
            WidgetArt.card(scene, wide * 3, tall * 3, corners, dark, if (paused) 1f else 0f, !paused).asImageBitmap()
        }
        Segments(colors, Shapes.map { it.first }, shape) { shape = it }
        Box(Modifier.fillMaxWidth().height(204.dp).padding(12.dp), Alignment.Center) {
            Image(preview, "Spinning disc", Modifier.size((wide * .95f).dp, (tall * .95f).dp).clickable { paused = !paused })
        }
        Hint(colors, "Long-press the widget on your home screen and drag its edges: the disc and the words fit themselves to any size. Tap to pause and see the whole cover; the left and right edges change the song.")
        Toggle(colors, Ios.Disc, "Spin the disc", spin, "Your home screen turns it, so the app can stay closed") {
            spin = it; store.spin = it; WidgetHub.refresh()
        }
        Toggle(colors, Ios.Moon, "Dark card", dark, null) { dark = it; store.darkDisc = it; WidgetHub.refresh() }
        Slide(colors, "Roundness", corners, 0f..1f, .05f, { "${(it * 100).toInt()}%" }) { corners = it; store.corners = it; WidgetHub.refresh() }
        AddButton(colors, WidgetStyle.Disc)
    }
}
