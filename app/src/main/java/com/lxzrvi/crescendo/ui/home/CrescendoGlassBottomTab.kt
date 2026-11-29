/*
 * Adapted from PrismalAGSL v1.0.7, Copyright (c) 2026 Saurav Sajeev.
 * Distributed under the MIT license; see third_party/PrismalAGSL-MIT.txt.
 * Crescendo keeps the Prismal renderer and changes sizing and drag tracking.
 */
package com.lxzrvi.crescendo.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.shapes.PrismalCapsule

internal val LocalCrescendoBottomTabScale = staticCompositionLocalOf { { 1f } }

/** Index of the tab that should appear selected (follows the droplet while dragging). */
val LocalCrescendoBottomTabHighlightedIndex = staticCompositionLocalOf { { 0 } }

/**
 * Single tab item for use inside [CrescendoGlassBottomTabs].
 *
 * Must be placed in the [androidx.compose.foundation.layout.RowScope] [content] lambda
 * of [CrescendoGlassBottomTabs].
 */
@Composable
fun RowScope.CrescendoGlassBottomTab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val scale = LocalCrescendoBottomTabScale.current
    Column(
        modifier
            .clip(PrismalCapsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .fillMaxHeight()
            .weight(1f)
            .graphicsLayer {
                val s = scale()
                scaleX = s
                scaleY = s
            },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content
    )
}
