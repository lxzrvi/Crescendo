package com.lxzrvi.crescendo.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.data.LyricsRepository
import com.lxzrvi.crescendo.data.LyricsResult
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.data.activeLyricIndex
import com.lxzrvi.crescendo.ui.theme.AppText
import kotlinx.coroutines.launch

/** Online lookup happens only while this panel is present and local sources failed. */
@Composable
internal fun LyricsPanel(
    song: Song,
    repository: LyricsRepository,
    online: Boolean,
    elapsedMs: Long,
    onSeekToMs: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val latestSong by rememberUpdatedState(song)
    var importing by remember { mutableStateOf(false) }
    var importTarget by remember { mutableStateOf<Song?>(null) }
    var importError by remember(song.historyKey) { mutableStateOf<String?>(null) }
    var revision by remember(song.historyKey) { mutableIntStateOf(0) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = importTarget
        importTarget = null
        if (uri != null && target != null) scope.launch {
            importing = true
            val ok = repository.importLocal(target, uri)
            importing = false
            if (target.historyKey == latestSong.historyKey) {
                if (ok) { importError = null; revision++ }
                else importError = "Couldn't read that file. Choose a UTF-8 or UTF-16 .lrc or text file."
            }
        }
    }
    val result by produceState<LyricsResult?>(null, song.historyKey, online, revision, repository) {
        value = null
        value = repository.load(song, online)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Lyrics", color = Color.White, style = AppText.sectionHeading)
            TextButton(enabled = !importing, onClick = {
                importTarget = song
                picker.launch(arrayOf("*/*"))
            }, modifier = Modifier.semantics { contentDescription = "Choose local lyrics file" }) {
                Text(if (importing) "Importing…" else "Choose file", color = Color.White.copy(alpha = 0.82f), fontSize = 12.sp)
            }
        }
        if (importError != null) {
            Text(importError.orEmpty(), color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, lineHeight = 16.sp)
        }
        when (val state = result) {
            null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.CenterStart) {
                CircularProgressIndicator(Modifier.size(25.dp), strokeWidth = 2.dp, color = Color.White)
            }
            is LyricsResult.Failed -> {
                Text(state.message, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
                TextButton(onClick = { revision++ }) { Text("Try again", color = Color.White) }
            }
            is LyricsResult.Unavailable -> {
                Text(state.message, color = Color.White.copy(alpha = 0.72f), fontSize = 14.sp, lineHeight = 21.sp)
                if (online) TextButton(onClick = { revision++ }) { Text("Try again", color = Color.White) }
            }
            is LyricsResult.Found -> {
                val document = state.document
                val sourceUrl = when (document.source) {
                    "LRCLIB" -> "https://lrclib.net/"
                    "SyncLRC" -> "https://synclrc.dev/"
                    else -> null
                }
                Text(document.source + if (document.synced.isNotEmpty()) " · Synced" else " · Plain text",
                    color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp,
                    modifier = if (sourceUrl == null) Modifier else Modifier.clickable(role = Role.Button) {
                        runCatching { uriHandler.openUri(sourceUrl) }
                    }.semantics { contentDescription = "Lyrics source ${document.source}, open provider website" })
                Spacer(Modifier.height(8.dp))
                if (document.synced.isNotEmpty()) {
                    val listState = rememberLazyListState()
                    val active = activeLyricIndex(document.synced, elapsedMs)
                    LaunchedEffect(song.historyKey, active) {
                        if (active >= 0 && !listState.isScrollInProgress) {
                            listState.animateScrollToItem((active - 1).coerceAtLeast(0))
                        }
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), state = listState,
                        contentPadding = PaddingValues(bottom = 28.dp)) {
                        itemsIndexed(document.synced, key = { index, line -> "$index:${line.timeMs}" }) { index, line ->
                            Text(line.text, color = Color.White.copy(alpha = if (index == active) 1f else 0.52f),
                                fontSize = if (index == active) 20.sp else 18.sp, lineHeight = 26.sp,
                                fontWeight = if (index == active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onSeekToMs(line.timeMs) }
                                    .semantics { contentDescription = "${line.text}, seek to ${formatPlayerTime(line.timeMs)}" }
                                    .padding(vertical = 7.dp))
                        }
                    }
                } else {
                    Text(document.plain.orEmpty(), color = Color.White.copy(alpha = 0.86f), fontSize = 16.sp,
                        lineHeight = 25.sp, modifier = Modifier.fillMaxWidth().weight(1f)
                            .verticalScroll(rememberScrollState()).padding(bottom = 28.dp))
                }
            }
        }
    }
}
