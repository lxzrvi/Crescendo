package com.lxzrvi.crescendo.ui.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors

/** Shown once, at the top of Home, to say what Discover is for. */
@Composable
fun TryDiscover(colors: MusicColors, done: (open: Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Ios.Discover, null, tint = colors.fg, modifier = Modifier.size(26.dp))
            Text("Try Discover", color = colors.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp).weight(1f))
            Box(Modifier.size(30.dp).clip(CircleShape).background(colors.fill).clickable { done(false) }, Alignment.Center) {
                Icon(Ios.Close, "Dismiss", tint = colors.fg, modifier = Modifier.size(14.dp))
            }
        }
        Text(
            "Your music world in one place. Follow an artist, tap their photo for the latest short videos, and see new releases, covers and music news underneath.",
            color = colors.muted, fontSize = 13.sp, lineHeight = 18.sp,
        )
        Box(
            Modifier.clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFFC026D3), Color(0xFFF97316))))
                .clickable { done(true) }
                .padding(horizontal = 22.dp, vertical = 10.dp),
        ) { Text("Open Discover", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    }
}
