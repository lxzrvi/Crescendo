package com.lxzrvi.crescendo.ui.settings

import com.lxzrvi.crescendo.ui.Ios
import android.text.format.Formatter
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
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.ui.music.MusicColors
import kotlinx.coroutines.launch

private val qualityNames = listOf("Low", "Medium", "High")

/** Covers and thumbnails: built from the same pieces as every other settings card. */
@Composable
internal fun ArtworkSettingsRows(colors: MusicColors) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var usage by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(Unit) { usage = CRIArtworkCache.diskUsageBytes(ctx) }
    val art = CRIArtworkSettings
    Column {
        Line(colors, Ios.Picture, "Cover quality")
        Segments(colors, qualityNames, art.quality) { art.quality = it }
        Toggle(colors, Ios.Sparkles, "Moving covers", Options.flag("motion", true), "Apple Music animated artwork, on records that have it") { Options.set("motion", it) }
        Toggle(colors, Ios.Wifi, "Moving covers on Wi-Fi only", Options.flag("motionWifi")) { Options.set("motionWifi", it) }
        Toggle(colors, Ios.Sparkles, "Automatic artwork", art.automatic, "Look up missing or low-res covers") { art.automatic = it }
        Toggle(colors, Ios.PicturePlus, "Sharpen thumbnails", art.sharpen, "Larger copies of blurry pictures, a bit more data") { art.sharpen = it }
        Line(colors, Ios.Globe, "Artwork sources", "Where missing covers are looked for")
        Toggle(colors, Ios.Picture, "YouTube thumbnails", art.youtube) { art.youtube = it }
        Toggle(colors, Ios.Picture, "iTunes", art.itunes) { art.itunes = it }
        Toggle(colors, Ios.Picture, "MusicBrainz", art.musicBrainz) { art.musicBrainz = it }
        Toggle(colors, Ios.Picture, "Deezer", art.deezer) { art.deezer = it }
        Toggle(colors, Ios.Picture, "Last.fm", art.lastFm, "Needs an API key") { art.lastFm = it }
        if (art.lastFm) OutlinedTextField(
            art.lastFmApiKey, { art.lastFmApiKey = it },
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), singleLine = true,
            placeholder = { Text("Last.fm API key", color = colors.muted) },
        )
        Line(colors, Ios.Cloud, "Cache limit", "Applies after the next launch")
        val limits = art.cacheLimitChoicesMb
        Segments(colors, limits.map { if (it >= 1000) "${it / 1000} GB" else "$it MB" }, limits.indexOf(art.cacheLimitMb).coerceAtLeast(0)) { art.cacheLimitMb = limits[it] }
        Line(
            colors, Ios.Trash, "Clear cached artwork",
            if (usage < 0) "…" else "${Formatter.formatShortFileSize(ctx, usage)} • ${CRIArtworkCache.entries()} tracks",
            click = { scope.launch { CRIArtworkCache.clear(ctx); usage = CRIArtworkCache.diskUsageBytes(ctx) } },
        )
    }
}
