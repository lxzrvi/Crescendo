package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.Ios
import android.text.format.Formatter
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Lucide
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkCache
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkSettings
import com.lxzrvi.crescendo.ui.music.MusicColors
import kotlinx.coroutines.launch

private val qualityNames = listOf("Low", "Medium", "High")

/** Settings card for the CRI artwork resolver: source toggles, cache limit, cache usage and clearing. */
@Composable
fun ArtworkSettingsCard(colors: MusicColors, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var usage by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(expanded) { if (expanded) usage = CRIArtworkCache.diskUsageBytes(ctx) }

    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface).animateContentSize()
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(colors.fg), contentAlignment = Alignment.Center) {
                Icon(Ios.Picture, null, tint = colors.surface, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Artwork", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${qualityNames[CRIArtworkSettings.quality]} quality • " + if (CRIArtworkSettings.automatic) "${CRIArtworkSettings.cacheLimitMb} MB cache" else "online covers off",
                    color = colors.muted, fontSize = 12.sp
                )
            }
            Icon(Ios.ChevronDown, null, tint = colors.muted, modifier = Modifier.size(18.dp))
        }
        AnimatedVisibility(expanded) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) {
                Text("Cover quality", color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 6.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                    qualityNames.forEachIndexed { q, name ->
                        val on = CRIArtworkSettings.quality == q
                        Box(
                            Modifier.weight(1f).height(34.dp).clip(CircleShape)
                                .background(if (on) colors.fg else colors.fill)
                                .clickable { CRIArtworkSettings.quality = q },
                            Alignment.Center
                        ) { Text(name, color = if (on) colors.surface else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                    }
                }
                Toggle(colors, "Automatic Artwork", "Look up missing or low-res covers online", CRIArtworkSettings.automatic) { CRIArtworkSettings.automatic = it }
                Toggle(colors, "YouTube Thumbnails", "i.ytimg.com video frames", CRIArtworkSettings.youtube) { CRIArtworkSettings.youtube = it }
                Toggle(colors, "iTunes", "Apple's search API, square covers", CRIArtworkSettings.itunes) { CRIArtworkSettings.itunes = it }
                Toggle(colors, "MusicBrainz", "Cover Art Archive, 1 request / second", CRIArtworkSettings.musicBrainz) { CRIArtworkSettings.musicBrainz = it }
                Toggle(colors, "Deezer", "Public search, XL covers", CRIArtworkSettings.deezer) { CRIArtworkSettings.deezer = it }
                Toggle(colors, "Last.fm", "Needs an API key – off by default", CRIArtworkSettings.lastFm) { CRIArtworkSettings.lastFm = it }
                if (CRIArtworkSettings.lastFm) {
                    OutlinedTextField(
                        CRIArtworkSettings.lastFmApiKey, { CRIArtworkSettings.lastFmApiKey = it },
                        Modifier.fillMaxWidth().padding(bottom = 8.dp), singleLine = true,
                        placeholder = { Text("Last.fm API key", color = colors.muted) },
                    )
                }
                Toggle(colors, "Sharpen thumbnails", "Ask for larger copies of blurry pictures; uses a bit more data", CRIArtworkSettings.sharpen) { CRIArtworkSettings.sharpen = it }
                Toggle(colors, "Manual Replacement", "“Custom artwork…” in the Now Playing menu", CRIArtworkSettings.manualReplacement) { CRIArtworkSettings.manualReplacement = it }

                Text("Cache Limit", color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    CRIArtworkSettings.cacheLimitChoicesMb.forEach { mb ->
                        val on = CRIArtworkSettings.cacheLimitMb == mb
                        Box(
                            Modifier.weight(1f).height(34.dp).clip(CircleShape)
                                .background(if (on) colors.fg else colors.fill)
                                .clickable { CRIArtworkSettings.cacheLimitMb = mb },
                            Alignment.Center
                        ) {
                            Text(if (mb >= 1000) "${mb / 1000} GB" else "$mb MB", color = if (on) colors.surface else colors.fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
                Text("New limit applies after the next launch.", color = colors.muted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))

                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Cached artwork", color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(
                            if (usage < 0) "…" else "${Formatter.formatShortFileSize(ctx, usage)} • ${CRIArtworkCache.entries()} tracks",
                            color = colors.muted, fontSize = 12.sp
                        )
                    }
                    Box(
                        Modifier.clip(CircleShape).background(colors.fill)
                            .clickable { scope.launch { CRIArtworkCache.clear(ctx); usage = CRIArtworkCache.diskUsageBytes(ctx) } }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { Text("Clear", color = colors.fg, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }
    }
}

@Composable
private fun Toggle(colors: MusicColors, title: String, meta: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(meta, color = colors.muted, fontSize = 11.sp)
        }
        Switch(
            on, set,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface, checkedTrackColor = colors.fg,
                uncheckedThumbColor = colors.muted, uncheckedTrackColor = colors.fill, uncheckedBorderColor = colors.fill,
            ),
        )
    }
}
