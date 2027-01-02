package com.lxzrvi.crescendo.ui

import com.lxzrvi.crescendo.data.UiPrefs
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import kotlinx.coroutines.launch
import com.styropyr0.prismal.shapes.PrismalCapsule
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.prismalBlur
import com.styropyr0.prismal.effects.prismalLens
import com.styropyr0.prismal.effects.vibrancy
import com.styropyr0.prismal.specular.PrismalSpecular

/**
 * Clear glass over whatever [glass] has recorded: a light live blur, a bending rim and a specular edge.
 * The surface must not be inside the layer it samples.
 */
internal fun Modifier.liquid(glass: PrismalBackdrop?, shape: CornerBasedShape, tint: Color, blur: Dp = 6.dp, rim: Boolean = true): Modifier =
    if (glass == null || !UiPrefs.liquid) clip(shape).background(tint.solid())
    else drawPrismalGlass(
        backdrop = glass,
        shape = { shape },
        effects = {
            vibrancy()
            prismalBlur(blur.toPx())
            prismalLens(14.dp.toPx(), 28.dp.toPx())
        },
        specular = { if (rim) PrismalSpecular.Default else null },
        depthShadow = null,
        onDrawSurface = { drawRect(tint) },
    ).clip(shape)

/** Only a live blur of what lies behind: no lens, no rim, none of the glass look. */
internal fun Modifier.liveBlur(glass: PrismalBackdrop?, shape: CornerBasedShape, tint: Color, blur: Dp = 18.dp): Modifier =
    if (glass == null || !UiPrefs.liquid) clip(shape).background(tint.solid())
    else drawPrismalGlass(
        backdrop = glass,
        shape = { shape },
        effects = { prismalBlur(blur.toPx()) },
        specular = { null },
        depthShadow = null,
        onDrawSurface = { drawRect(tint) },
    ).clip(shape)

/** With glass switched off a see-through fill needs more body to stay readable. */
internal fun Color.solid(): Color = if (UiPrefs.liquid) this else copy(alpha = (alpha * 2.2f).coerceAtMost(.96f))

/** Lets a sideways list run to both screen edges although its page is inset by [edge]. */
internal fun Modifier.bleed(edge: Dp = 20.dp): Modifier = layout { measurable, constraints ->
    val extra = edge.roundToPx() * 2
    val wide = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

/** The bar's own material: see-through, lightly blurred, bending at the rim. */
internal fun barTint(dark: Boolean): Color = if (dark) Color(0x66121212) else Color(0x66FAFAFA)

/** A floating glass pill that swells under the finger, like the Prismal tab bar. */
@Composable
internal fun Modifier.liquidPill(glass: PrismalBackdrop, tint: Color, press: Animatable<Float, *> = remember { Animatable(0f) }): Modifier {
    val scope = rememberCoroutineScope()
    val watched = pointerInput(Unit) {
        awaitEachGesture {
            /* only watches; the pill's own taps and swipes keep working */
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            scope.launch { press.animateTo(1f, spring(1f, 1000f)) }
            try {
                do { val event = awaitPointerEvent(PointerEventPass.Initial) } while (event.changes.any { it.pressed })
            } finally {
                scope.launch { press.animateTo(0f, spring(.6f, 250f)) }
            }
        }
    }
    if (!UiPrefs.liquid) return watched
        .graphicsLayer { val scale = 1f + 16.dp.toPx() / size.width.coerceAtLeast(1f) * press.value; scaleX = scale; scaleY = scale }
        .clip(PrismalCapsule()).background(tint.copy(alpha = .96f))
    return watched.drawPrismalGlass(
        backdrop = glass,
        shape = { PrismalCapsule() },
        effects = {
            vibrancy()
            prismalBlur(4.dp.toPx())
            prismalLens(16.dp.toPx(), 28.dp.toPx())
        },
        specular = { PrismalSpecular.Default },
        layerBlock = {
            val scale = 1f + 16.dp.toPx() / size.width.coerceAtLeast(1f) * press.value
            scaleX = scale
            scaleY = scale
        },
        onDrawSurface = { drawRect(tint) },
    )
}
