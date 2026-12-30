package com.lxzrvi.crescendo.ui.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors

private const val PROFILE = "https://github.com/lxzrvi"
private const val PROJECTS = "https://github.com/lxzrvi?tab=repositories"

/** The developer's own Buy Me a Coffee page. Empty until there is one: nobody else's page is linked. */
private const val COFFEE = ""

/**
 * "Support the developer". It opens at the top of Settings the first time; the cross sends it to the
 * bottom for good.
 */
@Composable
internal fun SupportCard(colors: MusicColors, closable: Boolean) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF7C5CFF), Color(0xFFEC4899))))
            .clickable { open = true }.padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Ios.Sparkles, null, tint = Color.White, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text("Support the developer", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text("Meet lxzrvi and help Crescendo grow", color = Color.White.copy(.85f), fontSize = 12.sp)
        }
        if (closable) Box(
            Modifier.align(Alignment.Top).size(30.dp).clip(CircleShape).background(Color.Black.copy(.22f))
                .clickable { Options.set("supportMoved", true) },
            Alignment.Center,
        ) { Icon(Ios.Close, "Move to the bottom", tint = Color.White, modifier = Modifier.size(14.dp)) }
    }
    if (open) About(colors) { open = false }
}

@Composable
private fun About(colors: MusicColors, close: () -> Unit) {
    val context = LocalContext.current
    fun go(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
    Dialog(onDismissRequest = close) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.card).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Hi, I am lxzrvi", color = colors.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "Crescendo is my music app, written in Kotlin with Jetpack Compose. It grows round by round: " +
                    "an idea, a build, a test on my own phone, and then the fixes.",
                color = colors.muted, fontSize = 13.sp, lineHeight = 19.sp,
            )
            Button("Buy me a coffee", Color(0xFFFFDD00), Color.Black) { if (COFFEE.isNotEmpty()) go(COFFEE) else say(context, "Coming soon") }
            Button("Check my other projects", colors.fill, colors.fg) { go(PROJECTS) }
            Button("Support on GitHub", colors.fill, colors.fg) { go(PROFILE) }
        }
    }
}

@Composable
private fun Button(label: String, fill: Color, ink: Color, click: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(CircleShape).background(fill).clickable(onClick = click).padding(vertical = 13.dp),
        Alignment.Center,
    ) { Text(label, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
}
