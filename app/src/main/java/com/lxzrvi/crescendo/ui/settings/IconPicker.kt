package com.lxzrvi.crescendo.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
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

/** Every launcher icon, for both marks. Picking one also changes the mark inside the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IconPicker(colors: MusicColors) {
    val context = LocalContext.current
    val chosen = Options.int("appIcon")
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(false to "New logo", true to "Classic logo").forEach { (classic, logo) ->
            Text(logo, color = colors.fg, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
            listOf(false to "Solid", true to "Glow").forEach { (glow, title) ->
                Text(title, color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = 5,
                ) {
                    /* the saved number is the place in the whole list */
                    AppIcon.all.forEachIndexed { i, icon ->
                        if (icon.classic == classic && icon.glow == glow) Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
}
