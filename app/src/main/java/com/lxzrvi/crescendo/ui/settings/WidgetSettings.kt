package com.lxzrvi.crescendo.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

/** The looks shared by every widget, and each shape with a live preview and an Add button. */
@Composable
internal fun WidgetSettings(colors: MusicColors) {
    val context = LocalContext.current
    val store = remember { WidgetStore(context) }
    /* counts up on every change, so the previews are drawn again */
    var changes by remember { mutableIntStateOf(0) }
    var background by remember { mutableIntStateOf(store.background) }
    var darkDisc by remember { mutableStateOf(store.darkDisc) }
    var spin by remember { mutableStateOf(store.spin) }
    var dim by remember { mutableStateOf(store.dim) }
    var corners by remember { mutableStateOf(store.corners) }
    fun changed() {
        changes++
        WidgetHub.refresh()
    }
    val art by produceState<Bitmap?>(null) {
        value = WidgetHub.picture(context.applicationContext, CRIPlayerManager.state.value.track?.thumbnail ?: store.cover)
    }
    val soft = remember(art) { art?.let { WidgetArt.blurred(it) } }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors) {
            Line(colors, Ios.Picture, "Background")
            Segments(colors, listOf("Cover", "Blurred", "Accent"), background) { background = it; store.background = it; changed() }
            Slide(colors, "Darkness", dim, 0f..1f, .05f, { "${(it * 100).toInt()}%" }) { dim = it; store.dim = it; changed() }
            Slide(colors, "Roundness", corners, 0f..1f, .05f, { "${(it * 100).toInt()}%" }) { corners = it; store.corners = it; changed() }
            Toggle(colors, Ios.Disc, "Spin the disc", spin, "While music plays and the screen is on. Uses a little more battery") {
                spin = it; store.spin = it; changed()
            }
            Toggle(colors, Ios.Moon, "Dark disc card", darkDisc, null) { darkDisc = it; store.darkDisc = it; changed() }
        }
        WidgetStyle.entries.forEach { style ->
            Card(colors) {
                Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val preview = remember(style, art, soft, changes) {
                        val wide = style.width >= 300
                        val scale = if (wide) 2.2f else 2.4f
                        WidgetArt.draw(
                            WidgetHub.scene(context.applicationContext, style, art, soft, turn = 0f),
                            (style.width * scale).toInt(), (style.height * scale).toInt(),
                        ).asImageBitmap()
                    }
                    Image(preview, style.label, Modifier.width((if (style.width >= 300) 300 else 170).dp))
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(style.label, color = colors.fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            "Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(CircleShape).background(Color(0xFF2563EB)).clickable {
                                if (!WidgetHub.add(context, style)) say(context, "Long-press your home screen and pick Widgets, then Crescendo")
                            }.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    if (style == WidgetStyle.Disc) Text(
                        "Tap the record for the full cover, tap again to bring it back. Tap the text to play or pause.",
                        color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}
