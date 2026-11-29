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
    artwork: AlbumArtworkLoader,
    miniPlaying: Boolean,
    miniLoading: Boolean,
    miniError: String?,
    miniProgress: State<Float>,
    miniCollapsed: Boolean,
    onMiniToggle: () -> Unit,
    onMiniNext: () -> Unit,
    onMiniExpand: () -> Unit,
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
    var navPressProgress by remember { mutableStateOf(0f) }
    val searchInteraction = remember { MutableInteractionSource() }
    val searchPressed by searchInteraction.collectIsPressedAsState()

    // When the preference is off, even Prismal's nested droplet samples an opaque
    // color instead of the page. The old preference therefore remains meaningful.
    val solidColor = navigationSolidColor(dark = !isLightTheme)
    val solidDraw: DrawScope.() -> Unit = remember(solidColor) { { drawRect(solidColor) } }
    val solidBackdrop = rememberPrismalCanvasSource(solidDraw)
    val backdrop = if (liveBlur) pageBackdrop else solidBackdrop
    val legacySearchStyle = remember {
        HazeBlurStyle {
            // Prismal's Android 11-and-earlier tier samples glass but cannot blur it.
            // Haze uses its slower asynchronous RenderScript path on those devices.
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
        // Search docks the player alongside the keyboard; Home still docks on scroll.
        targetValue = if (miniSong != null && (miniCollapsed || (searching && imeVisible))) 1f else 0f,
        animationSpec = tween(440, easing = FastOutSlowInEasing),
        label = "miniPlayerDock",
    )
    val touchConnection by animateFloatAsState(
        targetValue = maxOf(navPressProgress, if (searchPressed) 1f else 0f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "liquidTouchConnection",
    )
    // Joining, stretching and splitting is synchronized to the capsule morph.
    val transitionConnection = sin((morph.coerceIn(0f, 1f) * PI).toFloat()).coerceIn(0f, 1f)
    val connection = maxOf(touchConnection, transitionConnection).coerceIn(0f, 1f)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Slightly tighter tab spacing and a 4dp inset around the 48dp selector.
        val edge = ContentSidePadding + 6.dp
        val gap = 6.dp
        val barHeight = 56.dp
        val miniSize = 52.dp
        val availableWidth = (maxWidth - edge * 2).coerceAtLeast(barHeight * 2 + gap)
        val miniSpace = if (miniSong != null) (miniSize + gap) * compact else 0.dp
        val wideWidth = (availableWidth - barHeight - gap - miniSpace).coerceAtLeast(barHeight)
        val navWidth = wideWidth * (1f - morph) + barHeight * morph
        val imeSearch = searching && imeVisible
        // The return-to-tab capsule remains below the keyboard. Only reserve the player's
        // circle to the left of the floating Search capsule above the keyboard.
        val searchWidth = (availableWidth - (if (imeSearch) 0.dp else navWidth + gap) - miniSpace)
            .coerceAtLeast(barHeight)
        val searchImeModifier = if (imeSearch) Modifier.imePadding() else Modifier
        val tabsAlpha = (1f - morph).coerceIn(0f, 1f)
        val returnAlpha = morph.coerceIn(0f, 1f)
        val controlsEnabled = !searching && morph < 0.25f

        // Glasmio's contact idea: one sampled material owns both contours, so
        // there is no bright seam through the neck. The compact mini-player is
        // a separate control, so retain the previous bridge while it docks.
        val sharedConnection = if (searching && imeVisible) 0f else connection *
            (if (miniSong == null) 1f else (1f - compact * 2f).coerceIn(0f, 1f))
        val legacyConnection = if (searching && imeVisible) 0f else (connection - sharedConnection).coerceAtLeast(0f)
        if (sharedConnection > 0.001f) {
            val pad = 12.dp
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            val padPx = with(density) { pad.toPx() }
            val widthPx = with(density) { availableWidth.toPx() }
            val navPx = with(density) { navWidth.toPx() }
            val searchPx = with(density) { searchWidth.toPx() }
            val heightPx = with(density) { barHeight.toPx() }
            val joinPx = with(density) { 38.dp.toPx() } * sharedConnection
            val shape = remember(padPx, widthPx, navPx, searchPx, heightPx, joinPx, rtl) {
                val navCenter = if (rtl) padPx + widthPx - navPx / 2f else padPx + navPx / 2f
                val searchCenter = if (rtl) padPx + searchPx / 2f else padPx + widthPx - searchPx / 2f
                GooShape(listOf(
                    GooPrimitive(navCenter, padPx + heightPx / 2f, navPx / 2f, heightPx / 2f, heightPx / 2f, 0f),
                    GooPrimitive(searchCenter, padPx + heightPx / 2f, searchPx / 2f, heightPx / 2f, heightPx / 2f, joinPx),
                ), with(density) { 2.5.dp.toPx() })
            }
            Box(
                Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                    .padding(start = edge - pad, bottom = 14.dp - pad)
                    .width(availableWidth + pad * 2).height(barHeight + pad * 2)
                    .graphicsLayer { alpha = sharedConnection }
                    .navigationUnionSurface(backdrop, density, isLightTheme, shape),
            )
        }
        if (legacyConnection > 0.001f) {
            val overlap = 16.dp
            Box(
                modifier = Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                    .padding(start = edge + navWidth - overlap, bottom = 14.dp)
                    .width(gap + miniSpace + overlap * 2).height(barHeight)
                    .graphicsLayer { alpha = legacyConnection }
                    .liquidBridge(backdrop, density, isLightTheme, connection),
            )
        }

        PrismalNavigationTabs(
            tabs = navTabs,
            selectedIndex = activeIndex,
            onTabSelected = { index -> onSelectTab(navTabs[index.coerceIn(0, navTabs.lastIndex)]) },
            backdrop = backdrop,
            isLightTheme = isLightTheme,
            controlsEnabled = controlsEnabled,
            alpha = tabsAlpha,
            sharedSurfaceProgress = sharedConnection,
            onPressProgress = { navPressProgress = it },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = edge, bottom = 14.dp)
                .width(navWidth)
                .height(barHeight),
        )

        if (returnAlpha > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = edge, bottom = 14.dp)
                    .width(navWidth)
                    .height(barHeight)
                    .graphicsLayer { alpha = returnAlpha }
                    .blockTouchThrough()
                    .clip(PrismalCapsule())
                    .clickable(enabled = searching, role = Role.Button, onClick = onReturnToTab)
                    .semantics { contentDescription = "Return to ${previousTab.label}" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - sharedConnection }
                    .prismalNavigationSurface(backdrop, density, isLightTheme, connection))
                Icon(
                    painter = painterResource(previousTab.icon),
                    contentDescription = null,
                    tint = foreground,
                    modifier = Modifier.size(25.dp),
                )
            }
        }

        if (miniSong != null) {
            val miniWidth = availableWidth * (1f - compact) + miniSize * compact
            val miniStart = if (imeSearch) edge else edge + (navWidth + gap) * compact
            // The bubble stays centered beside the compact navigation or keyboard Search bar.
            val miniBottom = (barHeight + 24.dp) * (1f - compact) +
                (14.dp + (barHeight - miniSize) / 2) * compact
            MiniPlayer(
                song = miniSong,
                artwork = artwork,
                playing = miniPlaying,
                loading = miniLoading,
                error = miniError,
                progress = miniProgress,
                compact = compact,
                onToggle = onMiniToggle,
                onNext = onMiniNext,
                onExpand = onMiniExpand,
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
                    (if (isLightTheme) Color.Black else Color.White).copy(alpha = 0.16f * (1f - connection * 0.75f)),
                    PrismalCapsule(),
                )
        } else {
            Modifier.prismalNavigationSurface(backdrop, density, isLightTheme, connection).clip(PrismalCapsule())
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(searchImeModifier)
                .navigationBarsPadding()
                .padding(end = edge, bottom = 14.dp)
                .width(searchWidth)
                .height(barHeight)
                .blockTouchThrough(),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = 1f - sharedConnection }.then(searchSurface))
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

/** A single live-sampled surface for the joined navigation and Search capsules. */
private fun Modifier.navigationUnionSurface(
    backdrop: PrismalBackdrop,
    density: Density,
    isLightTheme: Boolean,
    shape: GooShape,
): Modifier = drawPlainPrismalGlass(
    backdrop = backdrop,
    shape = { shape },
    effects = {
        applyPrismalGlassEffects(
            density = density, adaptiveLuminance = false, luminance = 0.5f,
            blurRadiusPx = with(density) { 10.dp.toPx() },
            refractionHeightPx = 0f, refractionAmountPx = 0f,
        )
    },
    onDrawSurface = {
        drawRect(if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f)
            else Color(0xFF121212).copy(alpha = 0.4f))
    },
    onDrawFront = {
        val outline = shape.createOutline(size, layoutDirection, density) as? Outline.Generic
        if (outline != null) drawPath(outline.path,
            if (isLightTheme) Color.Black.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.24f),
            style = Stroke(width = with(density) { 0.7.dp.toPx() }))
    },
)

/** The same base capsule material used by Prismal's tab bar, for the separate Search control. */
private fun Modifier.prismalNavigationSurface(
    backdrop: PrismalBackdrop,
    density: Density,
    isLightTheme: Boolean,
    connection: Float,
): Modifier = drawPrismalGlass(
    backdrop = backdrop,
    shape = { PrismalCapsule() },
    specular = { PrismalSpecular.Default.copy(alpha = 1f - connection * 0.75f) },
    depthShadow = { PrismalDepthShadow.Default.copy(alpha = 1f - connection * 0.85f) },
    effects = {
        applyPrismalGlassEffects(
            density = density,
            adaptiveLuminance = false,
            luminance = 0.5f,
            // Search visibly blurs the live content directly beneath it.
            blurRadiusPx = with(density) { 10.dp.toPx() },
            refractionHeightPx = with(density) { 16.dp.toPx() },
            refractionAmountPx = with(density) { 28.dp.toPx() },
        )
    },
    onDrawSurface = {
        drawRect(
            if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f)
            else Color(0xFF121212).copy(alpha = 0.4f),
        )
    },
)

/** The gap is filled by a continuously curved, live-sampled liquid neck. */
private fun Modifier.liquidBridge(
    backdrop: PrismalBackdrop,
    density: Density,
    isLightTheme: Boolean,
    connection: Float,
): Modifier = drawPlainPrismalGlass(
    backdrop = backdrop,
    shape = { LiquidBridgeShape(connection) },
    effects = {
        // A generic curved shape cannot use Prismal's rounded-rect lens, but can
        // sample and blur the same page pixels as its two neighboring capsules.
        applyPrismalGlassEffects(
            density = density,
            adaptiveLuminance = false,
            luminance = 0.5f,
            blurRadiusPx = with(density) { 6.dp.toPx() },
            refractionHeightPx = 0f,
            refractionAmountPx = 0f,
        )
    },
    onDrawSurface = {
        drawRect(
            if (isLightTheme) Color(0xFFFAFAFA).copy(alpha = 0.4f)
            else Color(0xFF121212).copy(alpha = 0.4f),
        )
    },
    onDrawFront = {
        drawPath(
            path = LiquidBridgeShape(connection).path(size, density),
            color = if (isLightTheme) Color.Black.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.28f),
            style = Stroke(width = with(density) { 1.dp.toPx() }),
        )
    },
)

private data class LiquidBridgeShape(val connection: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(path(size, density))

    fun path(size: Size, density: Density): Path {
        val width = size.width
        val height = size.height
        val radius = height / 2f
        val overlap = with(density) { 16.dp.toPx() }.coerceAtMost(width / 2f)
        val circleX = (radius - overlap).coerceAtLeast(0f)
        val circleY = sqrt((radius * radius - circleX * circleX).coerceAtLeast(0f))
        val edgeY = radius - circleY
        val tangent = if (circleY > 0f) circleX / circleY else 0f
        val lead = overlap * 0.24f
        val midX = width / 2f
        val halfNeck = radius * (0.04f + 0.57f * connection.coerceIn(0f, 1f))
        val topMiddle = radius - halfNeck
        val bottomMiddle = radius + halfNeck
        val path = Path().apply {
            moveTo(0f, edgeY)
            cubicTo(lead, edgeY + lead * tangent, midX * 0.55f, topMiddle, midX, topMiddle)
            cubicTo(midX + midX * 0.45f, topMiddle, width - lead, edgeY + lead * tangent, width, edgeY)
            lineTo(width, height - edgeY)
            cubicTo(width - lead, height - edgeY - lead * tangent, midX + midX * 0.45f, bottomMiddle, midX, bottomMiddle)
            cubicTo(midX * 0.55f, bottomMiddle, lead, height - edgeY - lead * tangent, 0f, height - edgeY)
            close()
        }
        return path
    }
}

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
    Row(
        modifier = modifier.padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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
