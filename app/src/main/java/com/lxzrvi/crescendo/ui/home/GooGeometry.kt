package com.lxzrvi.crescendo.ui.home

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** A circle or rounded capsule in local pixels, with its own smooth-union radius. */
internal data class GooPrimitive(
    val cx: Float,
    val cy: Float,
    val halfWidth: Float,
    val halfHeight: Float,
    val radius: Float,
    val join: Float,
)

internal data class GooPoint(val x: Float, val y: Float)

internal fun gooSmoothMin(a: Float, b: Float, amount: Float): Float {
    if (amount <= 0.0001f) return min(a, b)
    val h = (amount - abs(a - b)).coerceAtLeast(0f) / amount
    return min(a, b) - h * h * amount * 0.25f
}

internal fun gooDistance(nodes: List<GooPrimitive>, x: Float, y: Float): Float {
    if (nodes.isEmpty()) return Float.POSITIVE_INFINITY
    fun distance(node: GooPrimitive): Float {
        val radius = node.radius.coerceIn(0f, min(node.halfWidth, node.halfHeight))
        val dx = abs(x - node.cx) - (node.halfWidth - radius)
        val dy = abs(y - node.cy) - (node.halfHeight - radius)
        val outsideX = max(dx, 0f)
        val outsideY = max(dy, 0f)
        return sqrt(outsideX * outsideX + outsideY * outsideY) + min(max(dx, dy), 0f) - radius
    }
    var field = distance(nodes.first())
    for (index in 1 until nodes.size) field = gooSmoothMin(field, distance(nodes[index]), nodes[index].join)
    return field
}

/**
 * Trace the zero contour of the smooth union. Neighboring cells share edge IDs,
 * so loops remain closed even while the springs move and separate the lobes.
 * Coordinates and cell size are physical pixels, not density-independent pixels.
 */
internal fun gooContours(
    width: Float,
    height: Float,
    cellSize: Float,
    nodes: List<GooPrimitive>,
): List<List<GooPoint>> {
    if (width <= 0f || height <= 0f || cellSize <= 0f || nodes.isEmpty()) return emptyList()
    val columns = ceil(width / cellSize).toInt().coerceIn(1, 240)
    val rows = ceil(height / cellSize).toInt().coerceIn(1, 240)
    val dx = width / columns
    val dy = height / rows
    val values = FloatArray((columns + 1) * (rows + 1))
    fun value(x: Int, y: Int) = values[y * (columns + 1) + x]
    for (y in 0..rows) for (x in 0..columns) {
        values[y * (columns + 1) + x] = gooDistance(nodes, x * dx, y * dy)
    }
    val horizontalCount = columns * (rows + 1)
    val points = HashMap<Int, GooPoint>()
    val links = HashMap<Int, MutableList<Int>>()
    fun horizontal(x: Int, y: Int): Int {
        val id = y * columns + x
        if (id !in points) {
            val a = value(x, y)
            val b = value(x + 1, y)
            val t = (a / (a - b)).coerceIn(0f, 1f)
            points[id] = GooPoint((x + t) * dx, y * dy)
        }
        return id
    }
    fun vertical(x: Int, y: Int): Int {
        val id = horizontalCount + y * (columns + 1) + x
        if (id !in points) {
            val a = value(x, y)
            val b = value(x, y + 1)
            val t = (a / (a - b)).coerceIn(0f, 1f)
            points[id] = GooPoint(x * dx, (y + t) * dy)
        }
        return id
    }
    fun connect(a: Int, b: Int) {
        if (a == b) return
        links.getOrPut(a) { ArrayList(2) }.add(b)
        links.getOrPut(b) { ArrayList(2) }.add(a)
    }
    for (y in 0 until rows) for (x in 0 until columns) {
        val a = value(x, y) < 0f
        val b = value(x + 1, y) < 0f
        val c = value(x + 1, y + 1) < 0f
        val d = value(x, y + 1) < 0f
        val edges = ArrayList<Int>(4)
        if (a != b) edges.add(horizontal(x, y))
        if (b != c) edges.add(vertical(x + 1, y))
        if (d != c) edges.add(horizontal(x, y + 1))
        if (a != d) edges.add(vertical(x, y))
        when (edges.size) {
            2 -> connect(edges[0], edges[1])
            4 -> {
                // Resolve the two saddle cases consistently using the actual center field.
                val centerInside = gooDistance(nodes, (x + 0.5f) * dx, (y + 0.5f) * dy) < 0f
                if (centerInside == a) {
                    connect(edges[0], edges[1]); connect(edges[2], edges[3])
                } else {
                    connect(edges[0], edges[3]); connect(edges[1], edges[2])
                }
            }
        }
    }
    val visited = HashSet<Int>()
    val contours = ArrayList<List<GooPoint>>()
    for (start in links.keys) {
        if (start in visited) continue
        val loop = ArrayList<GooPoint>()
        var previous = -1
        var current = start
        var closed = false
        while (current !in visited) {
            visited.add(current)
            points[current]?.let(loop::add)
            val next = links[current]?.firstOrNull { it != previous && (it !in visited || it == start) } ?: break
            previous = current
            current = next
            if (current == start) { closed = true; break }
        }
        // Open contours would fill unpredictably. Hosts give the field padding so
        // real outlines do not touch the grid edge; skip any malformed remnants.
        if (closed && loop.size >= 3) contours.add(loop)
    }
    return contours
}
