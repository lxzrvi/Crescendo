@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.lxzrvi.crescendo.ui.home

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.MusicLibraryState
import com.lxzrvi.crescendo.data.MusicPreferences
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.ui.theme.styledCorner
import com.lxzrvi.crescendo.ui.theme.AppText
import com.lxzrvi.crescendo.ui.theme.SfProFamily
import com.styropyr0.prismal.PrismalBackdrop
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val ContentSidePadding = 10.dp
private val DurationAutoSize = TextAutoSize.StepBased(minFontSize = 5.sp, maxFontSize = 10.sp, stepSize = 0.5.sp)

@Composable
internal fun HomeMusicPage(
    library: MusicLibraryState,
    featuredSongs: List<Song>,
    quickSongs: List<Song>,
    profileName: String,
    greetingSeed: Long,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    animateHero: Boolean,
    liveBlur: Boolean,
    pageInput: HazeInput.Sources,
    wallpaperInput: HazeInput.Sources,
    openAllSongsMenu: AllSongsMenu?,
    onAllSongsMenuChange: (AllSongsMenu?) -> Unit,
    onSongClick: (Song) -> Unit,
    onShuffle: () -> Unit,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    listState: LazyListState,
    quickState: PagerState,
    contentTopInset: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    // This independent background source is a sibling of the page, so an
    // in-page blur cannot recursively capture itself.
    val showMoreGlass = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(16.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var collapsing by remember { mutableStateOf(false) }
    val context = LocalContext.current
    // Keep the All Songs grid predictable: artwork always uses five equal columns.
    val columnCount = 5
    val displayPrefs = remember(context) { context.getSharedPreferences("all_songs_display", Context.MODE_PRIVATE) }
    var sortOrder by remember(displayPrefs) {
        val saved = displayPrefs.getString("sort", null)
        mutableStateOf(AllSongsSort.entries.firstOrNull { it.name == saved } ?: AllSongsSort.TitleAscending)
    }
    val songs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    // Sorting can be expensive for large local libraries; never do it during a
    // frame. On a library reload, immediately discard results from the old list.
    val sortedState = remember(songs) { mutableStateOf(songs) }
    LaunchedEffect(songs, sortOrder) {
        sortedState.value = withContext(Dispatchers.Default) {
            sortAllSongs(songs, sortOrder) { song ->
                SortSongKeys(song.id, song.title, song.artist, song.album, song.dateAdded, song.durationMs)
            }
        }
    }
    val sortedSongs = sortedState.value
    val topSongs = featuredSongs
    val topIds = remember(topSongs) { topSongs.map { it.id } }
    val carousel = remember(topIds, scope) { HeroCarouselState(scope) }
    val latestCarousel by rememberUpdatedState(carousel)
    val scrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) latestCarousel.boostFromScroll(consumed.y)
                return Offset.Zero
            }
        }
    }
    val carouselPosition = remember(carousel) { derivedStateOf { carousel.position } }
    val featuredIndex by remember(carousel, topIds) {
        derivedStateOf { carouselIndex(carousel.position, topIds.size) }
    }
    val featured = topSongs.getOrNull(featuredIndex)
    val quickPages = remember(quickSongs) { quickPickPages(quickSongs) }

    fun nextQuickPicks() {
        if (quickPages.isNotEmpty()) {
            val next = (quickState.currentPage + 1) % QUICK_PICK_PAGES
            scope.launch { quickState.animateScrollToPage(next) }
        }
    }
    fun toggleAllSongs() {
        if (collapsing) return
        if (!showAll) {
            showAll = true
        } else {
            scope.launch {
                collapsing = true
                try {
                    // When Show Less is far down a long library, return to the
                    // first rows before removing the remaining lazy items.
                    if (listState.firstVisibleItemIndex > COLLAPSED_ALL_SONG_ROWS) {
                        listState.animateScrollToItem(1)
                    }
                    showAll = false
                } finally {
                    collapsing = false
                }
            }
        }
    }

    // Freeze the held artwork under its menu; resume the same carousel afterwards.
    val songMenuOpen = LocalSongOptions.current?.target != null
    // The hero and its heading share one lazy item; stop the frame-clock loop
    // once the actual artwork has scrolled away, not when the whole item does.
    val movingHeroHeightPx = with(LocalDensity.current) { 430.dp.roundToPx() }
    LaunchedEffect(topIds, animateHero, carousel, songMenuOpen, movingHeroHeightPx) {
        if (songMenuOpen) carousel.freeze()
        else if (animateHero && topIds.size > 1) {
            snapshotFlow {
                val layout = listState.layoutInfo
                !listState.isScrollInProgress &&
                    layout.visibleItemsInfo.firstOrNull { it.key == "home-hero" }?.let {
                        it.offset < layout.viewportEndOffset && it.offset + movingHeroHeightPx > layout.viewportStartOffset
                    } == true
            }.distinctUntilChanged().collectLatest { visible ->
                    if (visible) carousel.runAutomatic(topIds.size)
                }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // Capture BoxWithConstraints values before entering LazyColumn's
        // different layout scope, where its implicit receiver is hidden.
        val heroCoverSize = (maxWidth * 0.54f).coerceIn(148.dp, 242.dp)
        val allRows = remember(sortedSongs, columnCount) { allSongsRows(sortedSongs, columnCount) }
        val shownRows = remember(allRows, showAll) { visibleAllSongsRows(allRows, showAll) }
        val cardWidth = ((maxWidth - ContentSidePadding * 2 - 6.dp * (columnCount - 1)) / columnCount)
            .coerceAtLeast(1.dp)
        // Keep the existing peek of the next column, but never make a page wider
        // than the content area on a narrow window.
        val quickColumnWidth = (maxWidth - ContentSidePadding * 2 - 36.dp).coerceIn(190.dp, 360.dp)
            .coerceAtMost((maxWidth - ContentSidePadding * 2).coerceAtLeast(1.dp))
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().nestedScroll(scrollConnection),
            // HomeHero owns the initial chrome spacer so its moving artwork can bleed behind it.
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = "home-hero") {
                HomeHero(
                    song = featured,
                    songs = topSongs,
                    carouselPosition = carouselPosition,
                    coverSize = heroCoverSize,
                    artwork = artwork,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    profileName = profileName,
                    greetingSeed = greetingSeed,
                    shuffleEnabled = shuffleEnabled,
                    animate = animateHero && !listState.isScrollInProgress,
                    liveBlur = liveBlur,
                    topChromeInset = contentTopInset,
                    canSwipe = topSongs.size > 1,
                    onPlay = onSongClick,
                    onShuffle = onShuffle,
                    onDragStart = carousel::beginDrag,
                    onDragBy = carousel::dragBy,
                    onTrackDrag = { fraction -> carousel.dragToFraction(fraction, topSongs.size) },
                    onDragEnd = carousel::endDrag,
                    onSwipe = carousel::advance,
                    quickContent = { heroInput ->
                        if (library is MusicLibraryState.Ready && songs.isNotEmpty()) {
                            if (quickPages.isNotEmpty()) {
                                SectionHeading(
                                    "Quick Picks",
                                    moreDescription = "Next quick picks page",
                                    onMore = ::nextQuickPicks,
                                )
                                HorizontalPager(
                                    state = quickState,
                                    pageSize = PageSize.Fixed(quickColumnWidth),
                                    pageSpacing = 12.dp,
                                    contentPadding = PaddingValues(horizontal = ContentSidePadding),
                                    key = { it },
                                ) { page ->
                                    Column(modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        quickPages[page].forEach { song ->
                                            SongListRow(song = song, artwork = artwork,
                                                playing = isPlaying && currentSong?.id == song.id,
                                                showDuration = true, artworkCorner = 12.dp,
                                                onClick = { onSongClick(song) })
                                        }
                                    }
                                }
                                Spacer(Modifier.height(26.dp))
                            }
                            // Keep the heading inside the fading hero scene; its
                            // popup samples the page in a separate window.
                            AllSongsHeading(
                                songCount = songs.size,
                                sort = sortOrder,
                                onSortChange = { value ->
                                    sortOrder = value
                                    displayPrefs.edit().putString("sort", value.name).apply()
                                },
                                heroInput = heroInput, pageInput = pageInput, liveBlur = liveBlur,
                                openMenu = openAllSongsMenu, onOpenMenuChange = onAllSongsMenuChange,
                            )
                        }
                    },
                )
            }
            when (library) {
                MusicLibraryState.Loading -> item(key = "loading") { LoadingLibrary() }
                is MusicLibraryState.Error -> item(key = "error") { LibraryMessage(library.message) }
                is MusicLibraryState.Ready -> {
                    if (songs.isEmpty()) {
                        item(key = "empty") {
                            LibraryMessage("No music found yet. Add songs, then pull down to refresh.")
                        }
                    } else {
                        items(shownRows, key = { "all-song-row:${it.first().id}" }, contentType = { "song-grid-row" }) { row ->
                            Row(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = tween(300, easing = FastOutSlowInEasing),
                                    fadeOutSpec = tween(220, easing = FastOutSlowInEasing),
                                    placementSpec = tween(320, easing = FastOutSlowInEasing),
                                ).fillMaxWidth()
                                    .padding(start = ContentSidePadding, end = ContentSidePadding, bottom = 7.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                row.forEach { song ->
                                    SongGridCard(
                                        song = song,
                                        artwork = artwork,
                                        artworkSize = cardWidth,
                                        playing = isPlaying && currentSong?.id == song.id,
                                        onClick = { onSongClick(song) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(columnCount - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        if (allRows.size > COLLAPSED_ALL_SONG_ROWS) {
                            item(key = "all-toggle", contentType = "all-toggle") {
                                Box(
                                    Modifier.animateItem(
                                        fadeInSpec = tween(300), fadeOutSpec = tween(220),
                                        placementSpec = tween(320, easing = FastOutSlowInEasing),
                                    ).fillMaxWidth().padding(horizontal = ContentSidePadding, vertical = 14.dp)
                                        .heightIn(min = 46.dp).clip(RoundedCornerShape(24.dp))
                                        .then(if (liveBlur) Modifier.hazeBlur(input = wallpaperInput,
                                            style = showMoreGlass, performanceMode = HazePerformanceMode.Performance) else Modifier)
                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f))
                                        .clickable(enabled = !collapsing, role = Role.Button, onClick = ::toggleAllSongs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(if (showAll) "Show Less" else "Show All",
                                        color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SectionHeading(
    title: String,
    note: String? = null,
    moreDescription: String = "More",
    onMore: (() -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(modifier = Modifier.padding(start = ContentSidePadding, end = ContentSidePadding, top = 20.dp, bottom = 10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                color = colors.onBackground,
                style = AppText.sectionHeading,
                letterSpacing = (-0.25).sp,
                modifier = Modifier.weight(1f).then(
                    if (onTitleClick != null) Modifier.clip(RoundedCornerShape(8.dp))
                        .clickable(role = Role.Button, onClick = onTitleClick)
                        .semantics { contentDescription = "$title, expand or collapse" }
                    else Modifier,
                ),
            )
            if (onMore != null) {
                Row(
                    modifier = Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onMore)
                        .semantics { contentDescription = moreDescription }
                        .padding(start = 8.dp, end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("More", color = colors.onBackground.copy(alpha = 0.68f), fontSize = 14.sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(painter = painterResource(R.drawable.ic_onboarding_chevron), contentDescription = null,
                        tint = colors.onBackground.copy(alpha = 0.68f),
                        modifier = Modifier.size(12.dp).graphicsLayer { scaleX = if (rtl) -1f else 1f })
                }
            }
        }
        if (note != null) Text(note, color = colors.onBackground.copy(alpha = 0.52f),
            fontSize = 12.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Equal-height metadata slots; only the square artwork is rounded and clipped. */
@Composable
private fun SongGridCard(
    song: Song,
    artwork: AlbumArtworkLoader,
    artworkSize: Dp,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val titleHeight = with(density) { 15.sp.toDp() }
    val artistHeight = with(density) { 14.sp.toDp() }
    val durationHeight = with(density) { 13.sp.toDp() }
    val duration = formatSongDuration(song.durationMs)
    val songOptions = LocalSongOptions.current
    val anchor = remember(song.id) { SongAnchor() }
    Column(
        modifier = modifier.songAnchor(anchor).combinedClickable(
            role = Role.Button, onClick = onClick, onLongClickLabel = "Song options",
            onLongClick = if (songOptions == null) null else { { songOptions.open(song, anchor) } },
        ).semantics {
                contentDescription = listOfNotNull(song.title, song.artist,
                    duration ?: "Duration unavailable", if (playing) "Playing" else null).joinToString(", ")
            },
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(styledCorner(9.dp)))) {
            // Request the actual column width, including larger two-column covers.
            SongArtwork(song, artwork, Modifier.fillMaxSize(), artworkSize)
            if (playing) PlayingBadge(Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        // Metadata lives outside the rounded artwork, so corner clipping can
        // never cut its first/last characters. Reserve the same slots for every song.
        Column(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
            Box(Modifier.fillMaxWidth().height(titleHeight), contentAlignment = Alignment.CenterStart) {
                Text(song.title, color = if (playing) colors.primary else colors.onBackground,
                    style = AppText.cardTitle,
                    softWrap = false, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth())
            }
            Box(Modifier.fillMaxWidth().height(artistHeight), contentAlignment = Alignment.CenterStart) {
                Text(song.artist, color = colors.onBackground.copy(alpha = 0.60f),
                    style = AppText.cardArtist, softWrap = false, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
            }
            Box(Modifier.fillMaxWidth().height(durationHeight), contentAlignment = Alignment.CenterStart) {
                // Narrow five-column cells shrink only the time if necessary;
                // the complete duration remains available to accessibility services.
                BasicText(duration ?: "—", modifier = Modifier.fillMaxWidth(),
                    style = TextStyle(color = colors.onBackground.copy(alpha = 0.55f),
                        fontFamily = SfProFamily, fontSize = 10.sp, lineHeight = 13.sp),
                    autoSize = DurationAutoSize, softWrap = false, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

internal fun formatSongDuration(durationMs: Long): String? {
    if (durationMs <= 0L) return null
    val seconds = durationMs / 1000
    val hours = seconds / 3600
    val minutes = (seconds / 60) % 60
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$remainder"
    else "${seconds / 60}:$remainder"
}

@Composable
internal fun SongListRow(
    song: Song,
    artwork: AlbumArtworkLoader,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDuration: Boolean = false,
    artworkCorner: Dp = 10.dp,
    showMore: Boolean = false,
    liked: Boolean = false,
    onFavoriteToggle: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val songOptions = LocalSongOptions.current
    val anchor = remember(song.id) { SongAnchor() }
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 62.dp).songAnchor(anchor),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(styledCorner(12.dp)))
                .combinedClickable(role = Role.Button, onClick = onClick, onLongClickLabel = "Song options",
                    onLongClick = if (songOptions == null) null else { { songOptions.open(song, anchor) } })
                .semantics {
                    contentDescription = listOfNotNull(song.title, song.artist,
                        if (showDuration) formatSongDuration(song.durationMs) else null,
                        if (playing) "Playing" else null).joinToString(", ")
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(styledCorner(artworkCorner)))) {
                SongArtwork(song, artwork, Modifier.fillMaxSize(), 54.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    color = if (playing) colors.primary else colors.onBackground,
                    style = AppText.songTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.artist,
                    color = colors.onBackground.copy(alpha = 0.59f),
                    style = AppText.songArtist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (playing) {
                PlayingWave(colors.primary, Modifier.padding(start = 6.dp, end = 3.dp).size(17.dp))
            }
            if (showDuration) formatSongDuration(song.durationMs)?.let { duration ->
                Text(duration, color = colors.onBackground.copy(alpha = 0.52f), fontSize = 11.sp,
                    maxLines = 1, modifier = Modifier.padding(start = 8.dp, end = 3.dp))
            }
        }
        if (onFavoriteToggle != null) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onFavoriteToggle)
                    .semantics { contentDescription = if (liked) "Remove ${song.title} from liked songs" else "Like ${song.title}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (liked) R.drawable.ic_heart_filled else R.drawable.ic_heart),
                    contentDescription = null,
                    tint = if (liked) colors.primary else colors.onBackground.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
            }
        } else if (showMore && songOptions != null) {
            Box(Modifier.size(42.dp).clip(CircleShape)
                .clickable(role = Role.Button) { songOptions.open(song, anchor) }
                .semantics { contentDescription = "Options for ${song.title}" }, contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = null,
                    tint = colors.onBackground.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
internal fun SongArtwork(song: Song, artwork: AlbumArtworkLoader, modifier: Modifier, requestedSize: Dp) {
    val requestedPx = with(LocalDensity.current) { requestedSize.roundToPx() }
    // Reuse a cached thumbnail immediately when a lazy item returns onscreen.
    // Keying the state also prevents a previous song's cover flashing on reuse.
    key(song.id, song.dateModified, requestedPx, artwork) {
        val bitmap by produceState<Bitmap?>(artwork.cached(song, requestedPx)) {
            if (value == null) value = artwork.load(song, requestedPx)
        }
        ArtworkImage(bitmap, modifier)
    }
}

@Composable
internal fun ArtworkImage(bitmap: Bitmap?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = modifier.background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_onboarding_music),
                contentDescription = null,
                tint = colors.onBackground.copy(alpha = 0.30f),
                modifier = Modifier.fillMaxSize(0.24f),
            )
        }
    }
}

@Composable
private fun PlayingBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        PlayingWave(MaterialTheme.colorScheme.onPrimary, Modifier.size(14.dp))
    }
}

@Composable
internal fun MusicListPage(
    destination: Destination,
    library: MusicLibraryState,
    query: String,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    appearance: NavigationAppearance,
    onAppearanceChange: (NavigationAppearance) -> Unit,
    musicPreferences: MusicPreferences,
    onMusicPreferencesChange: (MusicPreferences) -> Unit,
    sleepDeadlineMs: Long,
    onSleepTimer: (Int) -> Unit,
    profileName: String,
    onProfileNameChange: (String) -> Unit,
    settingsBackdrop: PrismalBackdrop,
    listState: LazyListState,
    contentTopInset: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val songs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    val filtered = remember(songs, query, destination) {
        val needle = query.trim()
        if (destination != Destination.Search || needle.isEmpty()) songs else songs.filter { song ->
            song.title.contains(needle, ignoreCase = true) ||
                song.artist.contains(needle, ignoreCase = true) ||
                song.album.contains(needle, ignoreCase = true)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ContentSidePadding,
            end = ContentSidePadding,
            top = contentTopInset + 18.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        item(key = "heading") {
            Text(
                destination.label,
                color = colors.onBackground,
                style = AppText.pageHeading,
                modifier = Modifier.padding(end = 56.dp, bottom = 18.dp),
            )
        }
        when (destination) {
            Destination.Library, Destination.Search -> {
                when (library) {
                    MusicLibraryState.Loading -> item(key = "loading") { LoadingLibrary() }
                    is MusicLibraryState.Error -> item(key = "error") { LibraryMessage(library.message, false) }
                    is MusicLibraryState.Ready -> {
                        if (filtered.isEmpty()) {
                            item(key = "empty") {
                                LibraryMessage(
                                    if (songs.isEmpty()) "No music found on this device."
                                    else "No songs match your search.",
                                    false,
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { song ->
                                SongListRow(
                                    song = song,
                                    artwork = artwork,
                                    playing = isPlaying && currentSong?.id == song.id,
                                    onClick = { onSongClick(song) },
                                )
                            }
                        }
                    }
                }
            }
            Destination.Playlist -> item(key = "playlist-empty") {
                LibraryMessage("Your playlists will appear here.", false)
            }
            Destination.Settings -> item(key = "appearance") {
                NavigationBlurSettings(appearance = appearance, onChange = onAppearanceChange,
                    music = musicPreferences, onMusicChange = onMusicPreferencesChange,
                    sleepDeadlineMs = sleepDeadlineMs, onSleepTimer = onSleepTimer,
                    profileName = profileName, onProfileNameChange = onProfileNameChange, backdrop = settingsBackdrop)
            }
            Destination.Home, Destination.Liked -> Unit
        }
    }
}

@Composable
internal fun LikedSongsPage(
    library: MusicLibraryState,
    liked: Set<String>,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    onLike: (Song) -> Unit,
    listState: LazyListState,
    contentTopInset: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val songs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    val likedSongs = remember(songs, liked) { songs.filter { it.historyKey in liked } }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ContentSidePadding,
            end = ContentSidePadding,
            top = contentTopInset + 18.dp,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (library) {
            MusicLibraryState.Loading -> item(key = "liked-loading") { LoadingLibrary() }
            is MusicLibraryState.Error -> item(key = "liked-error") { LibraryMessage(library.message, false) }
            is MusicLibraryState.Ready -> {
                if (likedSongs.isEmpty()) {
                    item(key = "liked-empty") {
                        LibraryMessage("Tap the heart beside a song to save it here.", false)
                    }
                } else {
                    items(likedSongs, key = { it.id }) { song ->
                        SongListRow(
                            song = song,
                            artwork = artwork,
                            playing = isPlaying && currentSong?.id == song.id,
                            onClick = { onSongClick(song) },
                            showDuration = true,
                            liked = true,
                            onFavoriteToggle = { onLike(song) },
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(180),
                                fadeOutSpec = tween(160),
                                placementSpec = tween(220, easing = FastOutSlowInEasing),
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MusicSearchResultsPage(
    query: String,
    candidates: List<Song>,
    library: MusicLibraryState,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    onSongClick: (Song) -> Unit,
    listState: LazyListState,
    contentTopInset: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val needle = query.trim()
    val filteredState = remember(candidates) { androidx.compose.runtime.mutableStateOf(emptyList<Song>()) }
    LaunchedEffect(candidates, needle) {
        filteredState.value = withContext(Dispatchers.Default) {
            if (needle.isEmpty()) candidates else candidates.filter { song ->
                song.title.contains(needle, ignoreCase = true) ||
                    song.artist.contains(needle, ignoreCase = true) ||
                    song.album.contains(needle, ignoreCase = true)
            }
        }
    }
    val filtered = filteredState.value
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ContentSidePadding, end = ContentSidePadding,
            top = contentTopInset + 12.dp, bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        when (library) {
            MusicLibraryState.Loading -> item(key = "search-loading") { LoadingLibrary() }
            is MusicLibraryState.Error -> item(key = "search-error") { LibraryMessage(library.message, false) }
            is MusicLibraryState.Ready -> {
                if (filtered.isEmpty()) {
                    item(key = "search-empty") { LibraryMessage("No songs match your search.", false) }
                } else items(filtered, key = { it.id }) { song ->
                    SongListRow(
                        song = song, artwork = artwork,
                        playing = isPlaying && currentSong?.id == song.id,
                        onClick = { onSongClick(song) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingLibrary() {
    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(25.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun LibraryMessage(message: String, inset: Boolean = true) {
    Text(
        text = message,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.62f),
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = Modifier.padding(start = if (inset) ContentSidePadding else 0.dp, end = if (inset) ContentSidePadding else 0.dp, top = 24.dp),
    )
}
