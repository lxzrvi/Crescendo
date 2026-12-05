@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.home

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.pager.PagerState
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.ui.theme.BorelFamily
import com.lxzrvi.crescendo.ui.theme.SfProFamily
import com.styropyr0.prismal.PrismalBackdrop
import dev.chrisbanes.haze.HazeInput
import kotlinx.coroutines.Dispatchers
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal val appTabDestinations = listOf(
    Destination.Home,
    Destination.Liked,
    Destination.Playlist,
    Destination.Library,
)

internal data class TopBarSlotWidths(val brand: Float, val profile: Float, val gap: Float, val search: Float)

/** Search grows leftward while the profile keeps a fixed, right-aligned slot. */
internal fun topBarSlotWidths(rowWidth: Float, expansion: Float): TopBarSlotWidths {
    val available = rowWidth.coerceAtLeast(48f)
    val progress = expansion.coerceIn(0f, 1f)
    val collapsedSearch = minOf(48f, available)
    val gap = minOf(8f, (available - collapsedSearch).coerceAtLeast(0f))
    val profile = minOf(48f, (available - collapsedSearch - gap).coerceAtLeast(0f))
    val maximumSearch = (available - profile - gap).coerceAtLeast(collapsedSearch)
    val search = collapsedSearch + (maximumSearch - collapsedSearch) * progress
    val brand = (available - profile - gap - search).coerceAtLeast(0f)
    return TopBarSlotWidths(brand, profile, gap, search)
}

/** Crescendo wordmark, a left-of-profile expanding search field, and a fixed profile button. */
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
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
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
        val surface = if (isLightTheme) Color.White.copy(alpha = 0.30f)
            else colors.surfaceContainerHigh.copy(alpha = 0.38f)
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
                        // Borel's baseline sits visually high; lower the wordmark
                        // slightly so it centers with the 48dp search/profile controls.
                        translationY = with(density) { 4.dp.toPx() } * (1f - morph)
                    },
                )
            }
            Box(
                modifier = Modifier.width(searchWidth).height(48.dp)
                    .prismalLiveSurface(
                        backdrop = pageBackdrop, fallbackInput = pageInput, liveBlur = liveBlur,
                        tint = surface, cornerRadius = 24.dp, blurRadius = 7.dp,
                        refractionHeight = 10.dp, refractionAmount = 16.dp,
                    ),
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
            Spacer(Modifier.width(profileGap))
            Box(
                modifier = Modifier.width(profileWidth).height(48.dp).clipToBounds(),
                contentAlignment = Alignment.Center,
            ) {
                if (profileWidth > 0.dp) {
                    ProfileHeaderCircle(
                        profileName = profileName,
                        photoVersion = profilePhotoVersion,
                        expanded = profileExpanded,
                        surface = surface,
                        pageBackdrop = pageBackdrop, pageInput = pageInput, liveBlur = liveBlur,
                        onClick = onProfileClick,
                        modifier = Modifier.requiredSize(48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileHeaderCircle(
    profileName: String,
    photoVersion: Long,
    expanded: Boolean,
    surface: Color,
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val store = remember(context) { BackgroundPhotoStore(context, "crescendo_profile_photo") }
    val photo by produceState<Bitmap?>(null, photoVersion, store) {
        value = if (photoVersion > 0L) withContext(Dispatchers.IO) { store.load(maxSide = 96) } else null
    }
    Box(
        modifier = modifier.clip(CircleShape).prismalLiveSurface(
            backdrop = pageBackdrop, fallbackInput = pageInput, liveBlur = liveBlur,
            tint = surface, cornerRadius = 24.dp, blurRadius = 7.dp,
            refractionHeight = 10.dp, refractionAmount = 16.dp,
        ).clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "Profile, ${profileName.ifBlank { "Listener" }}"
                this.selected = expanded
            },
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            Image(
                bitmap = photo!!.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(2.dp).clip(CircleShape),
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_profile_filled),
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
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

/** Compact text-only tabs; selection is typographic, never an accent-filled pill. */
@Composable
internal fun SmoothSwipeTabRow(
    pagerState: PagerState,
    onTabSelected: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = appTabDestinations
    if (tabs.isEmpty()) return
    val selectedPage by remember(pagerState) {
        androidx.compose.runtime.derivedStateOf { pagerState.currentPage }
    }
    val colors = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 42.dp.toPx() }
    val latestTabSelected by rememberUpdatedState(onTabSelected)
    Row(
        modifier = modifier.fillMaxWidth().height(46.dp).padding(horizontal = 12.dp)
            .pointerInput(selectedPage, rtl, swipeThresholdPx) {
                var dragDistance = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, amount ->
                        dragDistance += amount
                        change.consume()
                    },
                    onDragEnd = {
                        if (abs(dragDistance) >= swipeThresholdPx) {
                            val physicalDirection = if (dragDistance < 0f) 1 else -1
                            val direction = if (rtl) -physicalDirection else physicalDirection
                            val target = (selectedPage + direction).coerceIn(0, tabs.lastIndex)
                            if (target != selectedPage) latestTabSelected(tabs[target])
                        }
                        dragDistance = 0f
                    },
                    onDragCancel = { dragDistance = 0f },
                )
            },
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, tab ->
            val selectedTab = index == selectedPage
            Box(
                modifier = Modifier.fillMaxHeight().padding(horizontal = 3.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = { onTabSelected(tab) },
                    )
                    .semantics {
                        contentDescription = tab.label
                        selected = selectedTab
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tab.label,
                    color = if (selectedTab) colors.primary else colors.onBackground.copy(alpha = 0.68f),
                    fontFamily = SfProFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
