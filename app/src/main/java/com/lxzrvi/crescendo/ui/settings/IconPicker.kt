package com.lxzrvi.crescendo.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.AppIcon
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.ui.music.MusicColors

/** Every launcher icon side by side, drawn the way the home screen will show it. */
@Composable
internal fun IconPicker(colors: MusicColors) {
    val context = LocalContext.current
    val chosen = Options.int("appIcon")
    Column(Modifier.padding(vertical = 4.dp)) {
        listOf(false to "Solid", true to "Glow").forEach { (glow, title) ->
            Text(title, color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 14.dp, top = 6.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                /* the saved number is the place in the whole list, whichever row it is drawn in */
                items(AppIcon.all.withIndex().filter { it.value.glow == glow }) { (i, icon) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val shape = RoundedCornerShape(17.dp)
                        Box(
                            Modifier.size(58.dp)
                                .border(if (i == chosen) 2.5.dp else 1.dp, if (i == chosen) Color(0xFF3B82F6) else colors.fg.copy(.15f), shape)
                                .clip(shape).background(Brush.linearGradient(listOf(Color(icon.from), Color(icon.to))))
                                .clickable { AppIcon.use(context, i) },
                            Alignment.Center,
                        ) { Image(painterResource(icon.mark), icon.label, Modifier.requiredSize(86.dp)) }
                        Text(icon.label, color = if (i == chosen) colors.fg else colors.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                }
            }
        }
    }
}
