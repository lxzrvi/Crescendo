@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.PagerState
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.ui.theme.BorelFamily
import com.lxzrvi.crescendo.ui.theme.SfProFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext
import kotlin.math.abs

internal val appTabDestinations = listOf(
    Destination.Home,
    Destination.Playlist,
    Destination.Library,
    Destination.Settings,
)

internal data class TopBarSlotWidths(val brand: Float, val profile: Float, val gap: Float, val search: Float)

/** Widths for the header row; the profile yields room as search expands from the right. */
internal fun topBarSlotWidths(rowWidth: Float, expansion: Float): TopBarSlotWidths {
    val available = rowWidth.coerceAtLeast(48f)
    val progress = expansion.coerceIn(0f, 1f)
    val collapsedSearch = minOf(64f, available)
    val maxGap = minOf(8f, (available - collapsedSearch).coerceAtLeast(0f))
    val maxProfile = (available - collapsedSearch - maxGap - 72f).coerceAtLeast(0f).coerceAtMost(122f)
    val profile = maxProfile * (1f - progress)
    val gap = maxGap * (1f - progress)
    val search = collapsedSearch + (available - collapsedSearch) * progress
    val brand = (available - profile - gap - search).coerceAtLeast(0f)
    return TopBarSlotWidths(brand, profile, gap, search)
}

/** Crescendo wordmark, profile pill, and a right-anchored expanding search field. */
@Composable
internal fun CrescendoTopBar(
    profileName: String,
    profilePhotoVersion: Long,
    profileExpanded: Boolean,
    searching: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onProfileClick: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onSearchDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isLightTheme = colors.background.luminance() >= 0.5f
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val morph by animateFloatAsState(
        targetValue = if (searching) 1f else 0f,
        animationSpec = tween(430, easing = FastOutSlowInEasing),
        label = "topSearchMorph",
    )

    LaunchedEffect(searching) {
        if (searching) {
            delay(240)
            focusRequester.requestFocus()
            keyboard?.show()
        } else {
            focusManager.clearFocus(force = true)
            keyboard?.hide()
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().height(64.dp)) {
        val rowWidth = (maxWidth - 24.dp).coerceAtLeast(48.dp)
        val slots = topBarSlotWidths(rowWidth.value, morph)
        val profileWidth = slots.profile.dp
        val searchWidth = slots.search.dp
        val profileGap = slots.gap.dp
        val foreground = colors.onBackground
        val surface = if (isLightTheme) Color.White.copy(alpha = 0.66f)
            else colors.surfaceContainerHigh.copy(alpha = 0.72f)
        val outline = foreground.copy(alpha = if (isLightTheme) 0.11f else 0.16f)
        val capsule = RoundedCornerShape(50)

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.width(slots.brand.dp).fillMaxHeight().clipToBounds(),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = "Crescendo",
                    fontFamily = BorelFamily,
                    fontStyle = FontStyle.Normal,
                    color = foreground.copy(alpha = 1f - morph),
                    fontSize = if (slots.brand < 120f) 23.sp else 27.sp,
                    lineHeight = 39.sp,
                    maxLines = 1,
                    modifier = Modifier.graphicsLayer {
                        alpha = 1f - morph
                        translationX = -with(density) { 42.dp.toPx() } * morph
                    },
                )
            }
            Box(
                modifier = Modifier.width(profileWidth).height(48.dp).clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                if (profileWidth > 0.dp) {
                    ProfileHeaderPill(
                        profileName = profileName,
                        photoVersion = profilePhotoVersion,
                        expanded = profileExpanded,
                        surface = surface,
                        outline = outline,
                        onClick = onProfileClick,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - morph },
                    )
                }
            }
            Spacer(Modifier.width(profileGap))
            Box(
                modifier = Modifier.width(searchWidth).height(64.dp)
                    .clip(capsule)
                    .background(surface)
                    .border(0.8.dp, outline, capsule),
                contentAlignment = Alignment.Center,
            ) {
                if (morph < 0.52f) {
                    Box(
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = if (searching) (1f - morph / 0.52f).coerceIn(0f, 1f) else 1f
                        }.clip(capsule)
                            .clickable(
                                enabled = !searching,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClick = onOpenSearch,
                            )
                            .semantics { contentDescription = "Open music search" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(Destination.Search.icon),
                            contentDescription = null,
                            tint = foreground,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (searching && morph > 0.40f) {
                    TopSearchInput(
                        query = query,
                        onQueryChange = onQueryChange,
                        onSearchDone = onSearchDone,
                        onClose = onCloseSearch,
                        focusRequester = focusRequester,
                        foreground = foreground,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            alpha = ((morph - 0.34f) / 0.66f).coerceIn(0f, 1f)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileHeaderPill(
    profileName: String,
    photoVersion: Long,
    expanded: Boolean,
    surface: Color,
    outline: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val store = remember(context) { BackgroundPhotoStore(context, "crescendo_profile_photo") }
    val photo by produceState<Bitmap?>(null, photoVersion, store) {
        value = if (photoVersion > 0L) withContext(Dispatchers.IO) { store.load(maxSide = 96) } else null
    }
    val capsule = RoundedCornerShape(50)
    Row(
        modifier = modifier.clip(capsule).background(surface).border(0.8.dp, outline, capsule)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "Profile, $profileName"
                this.selected = expanded
            }
            .padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_profile_filled),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            text = profileName.ifBlank { "Listener" },
            color = colors.onSurface,
            fontFamily = SfProFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun TopSearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxSize().padding(start = 10.dp, end = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(Destination.Search.icon),
            contentDescription = null,
            tint = foreground.copy(alpha = 0.70f),
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(7.dp))
        BasicTextField(
            value = query,
            onValueChange = { onQueryChange(it.take(120)) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = foreground),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchDone() }),
            modifier = Modifier.weight(1f).fillMaxHeight().focusRequester(focusRequester)
                .semantics { contentDescription = "Search songs, artists, or albums" },
            decorationBox = { innerTextField ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search your music",
                            color = foreground.copy(alpha = 0.55f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
            },
        )
        Spacer(Modifier.width(5.dp))
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(50))
                .clickable(role = Role.Button, onClick = onClose)
                .semantics { contentDescription = "Close search" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = null,
                tint = foreground.copy(alpha = 0.78f),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/** Pager-driven tab strip: selection follows fractional swipe progress, not only settled pages. */
@Composable
internal fun SmoothSwipeTabRow(
    pagerState: PagerState,
    onTabSelected: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = appTabDestinations
    if (tabs.isEmpty()) return
    val tabListState = rememberLazyListState()
    val tabWidthsPx = remember { mutableStateMapOf<Int, Int>() }
    val liveProgress by remember(pagerState, tabs.size) {
        androidx.compose.runtime.derivedStateOf {
            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                .coerceIn(0f, (tabs.lastIndex).toFloat())
        }
    }
    LaunchedEffect(pagerState, tabs.size) {
        snapshotFlow { pagerState.currentPage + pagerState.currentPageOffsetFraction }
            .distinctUntilChanged()
            .collect { rawProgress ->
                val progress = rawProgress.coerceIn(0f, tabs.lastIndex.toFloat())
                val index = progress.toInt().coerceIn(0, tabs.lastIndex)
                val fraction = progress - index
                val widthPx = tabWidthsPx[index] ?: 0
                tabListState.scrollToItem(index, (fraction * widthPx).toInt().coerceAtLeast(0))
            }
    }
    val colors = MaterialTheme.colorScheme
    LazyRow(
        state = tabListState,
        userScrollEnabled = false,
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(start = 22.dp, end = 150.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().height(46.dp),
    ) {
        itemsIndexed(tabs, key = { index, tab -> "${tab.name}-$index" }) { index, tab ->
            val distance = abs(index - liveProgress)
            val focus = 1f - distance.coerceIn(0f, 1f)
            val alpha = 0.50f + 0.50f * focus
            val scale = 0.94f + 0.06f * focus
            val focused = distance < 0.5f
            Text(
                text = tab.label,
                color = if (focused) colors.primary else colors.onBackground.copy(alpha = alpha),
                fontFamily = SfProFamily,
                fontSize = 22.sp,
                fontWeight = if (focused) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier
                    .onGloballyPositioned { tabWidthsPx[index] = it.size.width }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                    ) { onTabSelected(tab) }
                    .semantics {
                        contentDescription = tab.label
                        selected = focused
                    },
            )
        }
    }
}
