package com.lxzrvi.crescendo.ui.music

import com.lxzrvi.crescendo.data.completions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.Ios
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** What people search for that starts like this, while it is being typed. */
@Composable
fun SearchSuggestions(query: String, colors: MusicColors, pick: (String) -> Unit, fill: (String) -> Unit) {
    var found by remember { mutableStateOf(emptyList<String>()) }
    LaunchedEffect(query) {
        delay(160)
        found = withContext(Dispatchers.IO) { runCatching { completions(query) }.getOrDefault(emptyList()) }
    }
    val shown = found.filterNot { it.equals(query, ignoreCase = true) }
    if (shown.isEmpty()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).padding(vertical = 4.dp)) {
        shown.forEach { text ->
            Row(Modifier.fillMaxWidth().clickable { pick(text) }.padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ios.Search, null, tint = colors.muted, modifier = Modifier.size(15.dp))
                Text(text, color = colors.fg, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
                Box(Modifier.size(36.dp).clip(CircleShape).clickable { fill(text) }, Alignment.Center) {
                    Icon(Ios.ArrowUpRight, "Use these words", tint = colors.muted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
