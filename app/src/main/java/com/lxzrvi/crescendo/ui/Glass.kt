package com.lxzrvi.crescendo.ui

import androidx.compose.foundation.background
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
internal fun Modifier.liquid(glass: PrismalBackdrop?, shape: CornerBasedShape, tint: Color, blur: Dp = 6.dp): Modifier =
    if (glass == null) clip(shape).background(tint)
    else drawPrismalGlass(
        backdrop = glass,
        shape = { shape },
        effects = {
            vibrancy()
            prismalBlur(blur.toPx())
            prismalLens(14.dp.toPx(), 28.dp.toPx())
        },
        specular = { PrismalSpecular.Default },
        depthShadow = null,
        onDrawSurface = { drawRect(tint) },
    ).clip(shape)

/** Lets a sideways list run to both screen edges although its page is inset by [edge]. */
internal fun Modifier.bleed(edge: Dp = 20.dp): Modifier = layout { measurable, constraints ->
    val extra = edge.roundToPx() * 2
    val wide = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = wide, maxWidth = wide))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}
