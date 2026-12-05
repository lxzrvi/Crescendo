package com.lxzrvi.crescendo.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.Song
import com.styropyr0.prismal.PrismalBackdrop
import dev.chrisbanes.haze.HazeInput

/** Keep the 64dp playback dock; navigation and search now live in the top chrome. */
@Composable
internal fun MiniPlayerDock(
    searching: Boolean,
    imeVisible: Boolean,
    miniSong: Song?,
    miniPreviousSong: Song?,
    miniNextSong: Song?,
    artwork: AlbumArtworkLoader,
    miniPlaying: Boolean,
    miniLoading: Boolean,
    miniError: String?,
    miniProgress: State<Float>,
    miniSheetProgress: Float,
    sheetTravelPx: Int,
    onMiniToggle: () -> Unit,
    onMiniPrevious: () -> Unit,
    onMiniNext: () -> Unit,
    onMiniOpen: () -> Unit,
    onMiniSheetDragStart: () -> Unit,
    onMiniSheetDrag: (Float) -> Unit,
    onMiniSheetDragEnd: (Boolean) -> Unit,
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
) {
    val compactTarget = miniSong != null && searching
    val compact by animateFloatAsState(
        targetValue = if (compactTarget) 1f else 0f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "miniPlayerCompact",
    )
    if (miniSong == null) return

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = (maxWidth - 24.dp).coerceAtLeast(64.dp)
        val compactWidth = minOf(104.dp, available)
        val width = lerp(available, compactWidth, compact.coerceIn(0f, 1f))
        val screenWidthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
        val searchIme = searching && imeVisible
        MiniPlayer(
            song = miniSong,
            previousSong = miniPreviousSong,
            nextSong = miniNextSong,
            artwork = artwork,
            playing = miniPlaying,
            loading = miniLoading,
            error = miniError,
            progress = miniProgress,
            compact = compact,
            barHeight = 64.dp,
            sheetProgress = miniSheetProgress,
            sheetTravelPx = sheetTravelPx,
            screenWidthPx = screenWidthPx,
            onToggle = onMiniToggle,
            onPrevious = onMiniPrevious,
            onNext = onMiniNext,
            onOpen = onMiniOpen,
            onSheetDragStart = onMiniSheetDragStart,
            onSheetDrag = onMiniSheetDrag,
            onSheetDragEnd = onMiniSheetDragEnd,
            pageBackdrop = pageBackdrop,
            pageInput = pageInput,
            liveBlur = liveBlur,
            modifier = Modifier.align(Alignment.BottomCenter)
                .then(if (searchIme) Modifier.imePadding() else Modifier)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
                .width(width)
                .height(64.dp),
        )
    }
}
