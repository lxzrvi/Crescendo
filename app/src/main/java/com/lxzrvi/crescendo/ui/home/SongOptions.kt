@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lxzrvi.crescendo.ui.home

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.data.PlaybackRepeatMode
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.roundToInt

/** Playback-only entries are supplied by the player's three-dot button. */
internal data class PlayerMenuActions(
    val shuffleEnabled: Boolean,
    val repeatMode: PlaybackRepeatMode,
    val onToggleShuffle: () -> Unit,
    val onCycleRepeat: () -> Unit,
)

internal data class SongOptionsTarget(
    val song: Song, val bounds: Rect, val anchor: SongAnchor, val playerActions: PlayerMenuActions? = null,
)

internal class SongOptionsController {
    var target by mutableStateOf<SongOptionsTarget?>(null)
        private set
    var visible by mutableStateOf(false)
        private set

    fun open(song: Song, anchor: SongAnchor, playerActions: PlayerMenuActions? = null) {
        target = SongOptionsTarget(song, anchor.bounds, anchor, playerActions)
        visible = true
    }

    fun dismiss() { visible = false }
}

internal val LocalSongOptions = staticCompositionLocalOf<SongOptionsController?> { null }

/** Geometry changes during scroll without forcing each song row to recompose. */
internal class SongAnchor {
    var bounds: Rect = Rect.Zero
}

internal fun Modifier.songAnchor(anchor: SongAnchor): Modifier =
    onGloballyPositioned { anchor.bounds = it.boundsInRoot() }

@Composable
internal fun SongOptionsHost(
    controller: SongOptionsController,
    liked: Set<String>,
    input: HazeInput.Sources,
    liveBlur: Boolean,
    darkSurface: Boolean,
    onLike: (Song) -> Unit,
    onShare: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToPlaylist: (Song) -> Unit,
    onDetails: (Song) -> Unit,
    onFindArtist: (Song) -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (controller.visible) 1f else 0f,
        animationSpec = if (controller.visible) spring(dampingRatio = 0.90f, stiffness = 420f)
            else tween(200, easing = FastOutSlowInEasing),
        label = "songOptionsGrowth",
    )
    val target = controller.target
    if (target == null || (!controller.visible && progress <= 0.001f)) return
    BackHandler(enabled = controller.visible) { controller.dismiss() }
    val song = target.song
    val foreground = if (darkSurface) Color.White else Color(0xFF17191F)
    val tint = if (darkSurface) Color(0xFF08090B).copy(alpha = 0.82f)
        else Color.White.copy(alpha = 0.91f)
    val fallback = if (darkSurface) Color(0xF508090B) else Color(0xFAFFFFFF)
    val style = remember(fallback) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(24.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(fallback))
        }
    }
    val sheen = remember(darkSurface) { Brush.verticalGradient(listOf(
        Color.White.copy(alpha = if (darkSurface) 0.12f else 0.20f), Color.Transparent,
    )) }
    val interaction = remember { MutableInteractionSource() }
    var hostPosition by remember { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { hostPosition = it.positionInRoot() }) {
        val density = LocalDensity.current
        val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        // Anchor bounds are physical root coordinates, not logical start/end offsets.
        val bounds = target.bounds.translate(-hostPosition)
        val placement = with(density) {
            placeSongMenu(
                anchorLeft = bounds.left.roundToInt(), anchorTop = bounds.top.roundToInt(),
                anchorRight = bounds.right.roundToInt(), anchorBottom = bounds.bottom.roundToInt(),
                windowWidth = constraints.maxWidth, windowHeight = constraints.maxHeight,
                topInset = statusInset.roundToPx(), bottomInset = navInset.roundToPx(),
                requestedWidth = 252.dp.roundToPx(),
                requestedHeight = (if (target.playerActions == null) 252.dp else 344.dp).roundToPx(),
                gap = 6.dp.roundToPx(), margin = 8.dp.roundToPx(), minimumHeight = 110.dp.roundToPx(),
            )
        }
        val originX = ((bounds.center.x - placement.x) / placement.width.coerceAtLeast(1)).coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress.coerceIn(0f, 1f) * 0.36f }
            .background(Color.Black)
            .clickable(interactionSource = interaction, indication = null, enabled = controller.visible,
                role = Role.Button) { controller.dismiss() }
            .semantics { contentDescription = "Dismiss song options" })
        if (bounds.width > 0f && bounds.height > 0f) {
            // Show only floating metadata, without a separate plate or halo.
            // The dimmed, blurred page supplies depth behind this selection.
            val marginPx = with(density) { 8.dp.roundToPx() }
            val previewWidthPx = minOf(with(density) { 240.dp.roundToPx() },
                (constraints.maxWidth - 2 * marginPx).coerceAtLeast(1))
            val previewHeightPx = with(density) { 66.dp.roundToPx() }
            val previewX = (bounds.center.x - previewWidthPx / 2f).roundToInt()
                .coerceIn(marginPx, (constraints.maxWidth - marginPx - previewWidthPx).coerceAtLeast(marginPx))
            val desiredY = if (placement.above) maxOf(bounds.top, (placement.y + placement.height + marginPx).toFloat())
                else minOf(bounds.bottom - previewHeightPx, (placement.y - marginPx - previewHeightPx).toFloat())
            val minY = with(density) { statusInset.roundToPx() } + marginPx
            val maxY = (constraints.maxHeight - with(density) { navInset.roundToPx() } - marginPx - previewHeightPx)
                .coerceAtLeast(minY)
            Column(Modifier.align(AbsoluteAlignment.TopLeft)
                .absoluteOffset { IntOffset(previewX, desiredY.roundToInt().coerceIn(minY, maxY)) }
                .width(with(density) { previewWidthPx.toDp() })
                .graphicsLayer {
                    alpha = progress.coerceIn(0f, 1f)
                    val p = progress.coerceIn(0f, 1f)
                    scaleX = 0.96f + 0.04f * p
                    scaleY = 0.96f + 0.04f * p
                }) {
                Text(song.title, color = foreground, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = foreground.copy(alpha = 0.77f), fontSize = 13.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatSongDuration(song.durationMs) ?: "Unknown duration",
                    color = foreground.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1)
            }
        }
        Column(
            Modifier.align(AbsoluteAlignment.TopLeft).absoluteOffset { IntOffset(placement.x, placement.y) }
                .width(with(density) { placement.width.toDp() }).height(with(density) { placement.height.toDp() })
                .graphicsLayer {
                    val p = progress.coerceIn(0f, 1.08f)
                    transformOrigin = TransformOrigin(originX, if (placement.above) 1f else 0f)
                    scaleX = 0.88f + 0.12f * p
                    scaleY = 0.84f + 0.16f * p
                    translationY = (if (placement.above) 6.dp.toPx() else -6.dp.toPx()) * (1f - p)
                    alpha = ((p - 0.05f) / 0.45f).coerceIn(0f, 1f)
                }
                .shadow(14.dp, RoundedCornerShape(22.dp), clip = false)
                .clip(RoundedCornerShape(22.dp)).blockTouchThrough()
                .then(if (liveBlur) Modifier.hazeBlur(input = input, style = style,
                    performanceMode = HazePerformanceMode.Balanced) else Modifier)
                .background(if (liveBlur) tint else fallback).background(sheen)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                MenuIcon(
                    description = if (song.historyKey in liked) "Remove ${song.title} from liked songs" else "Like ${song.title}",
                    icon = if (song.historyKey in liked) R.drawable.ic_heart_filled else R.drawable.ic_heart,
                    color = if (song.historyKey in liked) MaterialTheme.colorScheme.primary else foreground,
                    enabled = controller.visible,
                ) { controller.dismiss(); onLike(song) }
                MenuIcon("Share ${song.title}", R.drawable.ic_share, foreground, controller.visible) {
                    controller.dismiss(); onShare(song)
                }
                MenuIcon("Delete ${song.title}", R.drawable.ic_delete, Color(0xFFFF5A5F), controller.visible) {
                    controller.dismiss(); onDelete(song)
                }
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(0.7.dp)
                .background(foreground.copy(alpha = 0.18f)))
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                target.playerActions?.let { actions ->
                    MenuOption(if (actions.shuffleEnabled) "Shuffle: on" else "Shuffle: off",
                        R.drawable.ic_shuffle, foreground, controller.visible) {
                        controller.dismiss(); actions.onToggleShuffle()
                    }
                    MenuOption("Repeat: ${actions.repeatMode.name.lowercase()}",
                        R.drawable.ic_repeat, foreground, controller.visible) {
                        controller.dismiss(); actions.onCycleRepeat()
                    }
                }
                MenuOption("Add to playlist", R.drawable.ic_nav_playlist, foreground, controller.visible) {
                    controller.dismiss(); onAddToPlaylist(song)
                }
                MenuOption("Play next", R.drawable.ic_queue, foreground, controller.visible) {
                    controller.dismiss(); onPlayNext(song)
                }
                MenuOption("Song details", R.drawable.ic_info, foreground, controller.visible) {
                    controller.dismiss(); onDetails(song)
                }
                MenuOption("Find artist", R.drawable.ic_nav_search, foreground, controller.visible) {
                    controller.dismiss(); onFindArtist(song)
                }
            }
        }
    }
}

@Composable
private fun MenuIcon(description: String, @DrawableRes icon: Int, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun MenuOption(label: String, @DrawableRes icon: Int, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = color.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(13.dp))
        Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
