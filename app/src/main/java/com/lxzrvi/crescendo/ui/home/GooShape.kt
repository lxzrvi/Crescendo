package com.lxzrvi.crescendo.ui.home

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** One clip for all the moving glass lobes, including any holes between them. */
internal class GooShape(private val nodes: List<GooPrimitive>, private val cellSize: Float) : Shape {
    private var lastSize: Size? = null
    private var lastOutline: Outline? = null

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (lastSize == size) lastOutline?.let { return it }
        val path = Path().apply {
            fillType = PathFillType.EvenOdd
            for (contour in gooContours(size.width, size.height, cellSize, nodes)) {
                val last = contour.last()
                val first = contour.first()
                moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
                contour.forEachIndexed { index, point ->
                    val next = contour[(index + 1) % contour.size]
                    quadraticTo(point.x, point.y, (point.x + next.x) / 2f, (point.y + next.y) / 2f)
                }
                close()
            }
        }
        return Outline.Generic(path).also { lastSize = size; lastOutline = it }
    }
}
