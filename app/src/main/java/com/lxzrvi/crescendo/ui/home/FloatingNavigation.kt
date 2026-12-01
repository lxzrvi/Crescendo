package com.lxzrvi.crescendo.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.Song
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.depth.PrismalDepthShadow
import com.styropyr0.prismal.drawPlainPrismalGlass
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import com.styropyr0.prismal.specular.PrismalSpecular
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

private val navTabs = listOf(Destination.Home, Destination.Playlist, Destination.Library, Destination.Settings)

@Composable
internal fun FloatingNavigation(
    selected: Destination,
    previousTab: Destination,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelectTab: (Destination) -> Unit,
    onOpenSearch: () -> Unit,
    onReturnToTab: () -> Unit,
    onSearchDone: () -> Unit,
    imeVisible: Boolean,
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
    miniSong: Song?,
    miniPreviousSong: Song?,
    miniNextSong: Song?,
    artwork: AlbumArtworkLoader,
    miniPlaying: Boolean,
    miniLoading: Boolean,
    miniError: String?,
    miniProgress: State<Float>,
    miniCollapsed: Boolean,
    miniSheetProgress: Float,
    sheetTravelPx: Int,
    onMiniToggle: () -> Unit,
    onMiniPrevious: () -> Unit,
    onMiniNext: () -> Unit,
    onMiniOpen: () -> Unit,
    onMiniSheetDragStart: () -> Unit,
    onMiniSheetDrag: (Float) -> Unit,
    onMiniSheetDragEnd: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isLightTheme = colors.background.luminance() >= 0.5f
    val foreground = if (isLightTheme) Color.Black else Color.White
    val searching = selected == Destination.Search
    val activeTab = if (searching) previousTab else selected
    val activeIndex = navTabs.indexOf(activeTab).coerceAtLeast(0)
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    val searchInteraction = remember { MutableInteractionSource() }

    // When the preference is off, even Prismal's nested droplet samples an opaque
    // color instead of the page. The old preference therefore remains meaningful.
    val solidColor = navigationSolidColor(dark = !isLightTheme)
    val solidDraw: DrawScope.() -> Unit = remember(solidColor) { { drawRect(solidColor) } }
    val solidBackdrop = rememberPrismalCanvasSource(solidDraw)
    val backdrop = if (liveBlur) pageBackdrop else solidBackdrop
    val legacySearchStyle = remember {
        HazeBlurStyle {
            // Prismal's legacy tier cannot use RenderEffect. Haze supplies its
            // platform-appropriate fallback; blur support varies on older devices.
            blurEnabled(true)
            blurRadius(10.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }

    val morph by animateFloatAsState(
        targetValue = if (searching) 1f else 0f,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "navigationSearchMorph",
    )
    val compact by animateFloatAsState(
        // Search always places the player immediately before the search field.
        targetValue = if (miniSong != null && (miniCollapsed || searching)) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 230f),
        label = "miniPlayerDock",
    )
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val imeSearch = searching && imeVisible
        // Keep tabs usable, and give keyboard search enough room to type.
        val canDock = if (imeSearch) navigationCanKeyboardDock(maxWidth.value) else navigationCanDock(maxWidth.value)
        val dockFraction = if (canDock) compact.coerceIn(0f, 1f) else 0f
        val geometry = navigationGeometry(maxWidth.value, dockFraction, morph, miniSong != null, imeSearch)
        // Search and the mini-player keep their original 64dp height. Only
        // the tabs shrink; their 48dp wrapper stays vertically centered for touch.
        val barHeight = geometry.barHeight.dp
        val tabTouchHeight = minOf(48.dp, barHeight)
        val tabBottom = 14.dp + (barHeight - tabTouchHeight) / 2f
        val navWidth = geometry.navWidth.dp
        val searchWidth = geometry.searchWidth.dp
        val navStart = geometry.navStart.dp
        val searchStart = geometry.searchStart.dp
        val searchImeModifier = if (imeSearch) Modifier.imePadding() else Modifier
        val tabsAlpha = (1f - morph).coerceIn(0f, 1f)
        val returnAlpha = morph.coerceIn(0f, 1f)
        val controlsEnabled = !searching && morph < 0.25f

        PrismalNavigationTabs(
            tabs = navTabs,
            selectedIndex = activeIndex,
            onTabSelected = { index -> onSelectTab(navTabs[index.coerceIn(0, navTabs.lastIndex)]) },
            backdrop = backdrop, legacyInput = pageInput, legacyStyle = legacySearchStyle, liveBlur = liveBlur,
            isLightTheme = isLightTheme,
            controlsEnabled = controlsEnabled,
            alpha = tabsAlpha,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = navStart, bottom = tabBottom)
                .width(navWidth)
                .height(tabTouchHeight),
        )

        if (returnAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = navStart, bottom = 14.dp)
                    .width(navWidth)
                    .height(barHeight)
                    .graphicsLayer { alpha = returnAlpha }
                    .blockTouchThrough()
                    .clip(PrismalCapsule())
                    .clickable(enabled = searching, role = Role.Button, onClick = onReturnToTab)
                    .semantics { contentDescription = "Return to ${previousTab.label}" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.matchParentSize().prismalNavigationSurface(backdrop, density, isLightTheme))
                Icon(
                    painter = painterResource(previousTab.icon),
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(25.dp),
                )
            }
        }

        if (miniSong != null) {
            val miniWidth = geometry.miniWidth.dp
            val miniStart = geometry.miniStart.dp
            // Both controls use the same height and therefore the same baseline.
            val miniBottom = (barHeight + 24.dp) * (1f - dockFraction) + 14.dp * dockFraction
            MiniPlayer(
                song = miniSong, previousSong = miniPreviousSong, nextSong = miniNextSong,
                artwork = artwork,
                playing = miniPlaying,
                loading = miniLoading,
                error = miniError,
                progress = miniProgress,
                compact = dockFraction,
                barHeight = barHeight,
                sheetProgress = miniSheetProgress,
                sheetTravelPx = sheetTravelPx,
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
                modifier = Modifier.align(Alignment.BottomStart)
                    .then(searchImeModifier).navigationBarsPadding()
                    .padding(start = miniStart, bottom = miniBottom)
                    .width(miniWidth),
            )
        }

        // Only the player bubble and Search follow the keyboard; the last-tab circle stays put.
        val searchSurface = if (liveBlur && !PrismalGlass.supportsBackdropBlur) {
            Modifier
                .clip(PrismalCapsule())
                .hazeBlur(input = pageInput, style = legacySearchStyle, performanceMode = HazePerformanceMode.Performance)
                .background(if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f) else Color(0xFF121212).copy(alpha = 0.4f))
                .border(
                    0.5.dp,
                    (if (isLightTheme) Color.Black else Color.White).copy(alpha = 0.16f),
                    PrismalCapsule(),
                )
        } else {
            Modifier.prismalNavigationSurface(backdrop, density, isLightTheme).clip(PrismalCapsule())
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(searchImeModifier)
                .navigationBarsPadding()
                .padding(start = searchStart, bottom = 14.dp)
                .width(searchWidth)
                .height(barHeight)
                .blockTouchThrough(),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().then(searchSurface))
            val searchIconAlpha = (1f - morph * 1.4f).coerceIn(0f, 1f)
            if (searchIconAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = searchIconAlpha }
                        .clip(PrismalCapsule())
                        .clickable(
                            interactionSource = searchInteraction,
                            indication = null,
                            enabled = !searching,
                            role = Role.Button,
                            onClick = onOpenSearch,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(Destination.Search.icon),
                        contentDescription = "Open search",
                        tint = foreground,
                        modifier = Modifier.size(25.dp),
                    )
                }
            }
            val fieldAlpha = ((morph - 0.12f) / 0.70f).coerceIn(0f, 1f)
            if (morph > 0.06f) {
                SearchInput(
                    query = query,
                    onQueryChange = onQueryChange,
                    onSearchDone = onSearchDone,
                    onCloseSearch = onReturnToTab,
                    onFocusSearch = { searchFocusRequester.requestFocus(); keyboard?.show() },
                    focusRequester = searchFocusRequester,
                    enabled = searching,
                    foreground = foreground,
                    modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fieldAlpha },
                )
            }
        }
    }
}

/** The same base capsule material used by Prismal's tab bar, for the separate Search control. */
private fun Modifier.prismalNavigationSurface(
    backdrop: PrismalBackdrop,
    density: Density,
    isLightTheme: Boolean,
): Modifier = drawPrismalGlass(
    backdrop = backdrop,
    shape = { PrismalCapsule() },
    effects = {
        applyPrismalGlassEffects(
            density = density,
            adaptiveLuminance = false,
            luminance = 0.5f,
            // Search visibly blurs the live content directly beneath it.
            blurRadiusPx = with(density) { 12.dp.toPx() },
            refractionHeightPx = with(density) { 19.dp.toPx() },
            refractionAmountPx = with(density) { 32.dp.toPx() },
        )
    },
    onDrawSurface = {
        drawRect(
            if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f)
            else Color(0xFF121212).copy(alpha = 0.4f),
        )
    },
)

@Composable
private fun SearchInput(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearchDone: () -> Unit,
    onCloseSearch: () -> Unit,
    onFocusSearch: () -> Unit,
    focusRequester: FocusRequester,
    enabled: Boolean,
    foreground: Color,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier) {
        val showFocusButton = maxWidth >= 180.dp
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The field itself can receive focus; on narrow screens omit the
            // redundant focus button rather than squeezing typing to zero width.
            if (showFocusButton) {
                Box(
                    Modifier.size(40.dp).clip(PrismalCapsule())
                        .clickable(enabled = enabled, role = Role.Button, onClick = onFocusSearch)
                        .semantics { contentDescription = "Focus search" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(Destination.Search.icon), contentDescription = null,
                        tint = foreground, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(4.dp))
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                enabled = enabled,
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
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(40.dp).clip(PrismalCapsule())
                    .clickable(enabled = enabled, role = Role.Button) {
                        if (query.isNotEmpty()) onQueryChange("") else onCloseSearch()
                    }
                    .semantics { contentDescription = if (query.isNotEmpty()) "Clear search" else "Close search" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null,
                    tint = foreground.copy(alpha = 0.78f), modifier = Modifier.size(19.dp))
            }
        }
    }
}
