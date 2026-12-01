package com.lxzrvi.crescendo.ui.home

import kotlin.math.roundToInt
import kotlin.random.Random

/** Select distinct hue bins from a tiny cover, giving colorful, bright pixels more weight. */
internal fun playerCoverColors(pixels: IntArray, count: Int): List<Int> {
    if (count <= 0) return emptyList()
    val bins = 12
    val weight = FloatArray(bins)
    val red = FloatArray(bins)
    val green = FloatArray(bins)
    val blue = FloatArray(bins)
    for (pixel in pixels) {
        val opacity = ((pixel ushr 24) and 255) / 255f
        if (opacity <= 0f) continue
        val r = (pixel ushr 16) and 255
        val g = (pixel ushr 8) and 255
        val b = pixel and 255
        val max = maxOf(r, g, b).toFloat()
        val min = minOf(r, g, b).toFloat()
        val delta = max - min
        val saturation = if (max <= 0f) 0f else delta / max
        val hue = if (delta <= 0f) 0f else when (max.toInt()) {
            r -> ((g - b) / delta + if (g < b) 6f else 0f) * 60f
            g -> ((b - r) / delta + 2f) * 60f
            else -> ((r - g) / delta + 4f) * 60f
        }
        val bin = ((hue / 360f) * bins).toInt().coerceIn(0, bins - 1)
        val w = (0.15f + saturation) * (0.25f + max / 255f) * opacity
        weight[bin] += w
        red[bin] += r * w
        green[bin] += g * w
        blue[bin] += b * w
    }
    return (0 until bins).filter { weight[it] > 0f }.sortedByDescending { weight[it] }.take(count).map { bin ->
        val r = (red[bin] / weight[bin]).roundToInt().coerceIn(0, 255)
        val g = (green[bin] / weight[bin]).roundToInt().coerceIn(0, 255)
        val b = (blue[bin] / weight[bin]).roundToInt().coerceIn(0, 255)
        (0xff shl 24) or (r shl 16) or (g shl 8) or b
    }
}

internal data class PlayerColorBlob(
    val color: Int,
    val x: Float,
    val y: Float,
    val size: Float,
    val squash: Float,
    val angle: Float,
    val alpha: Float,
)

/** Stable per-song layout: changing track changes the organic color arrangement. */
internal fun playerColorBlobs(songId: String, colors: List<Int>): List<PlayerColorBlob> {
    val random = Random(songId.hashCode())
    return colors.mapIndexed { index, color ->
        PlayerColorBlob(
            color = color,
            x = 0.08f + random.nextFloat() * 0.84f,
            y = 0.50f + random.nextFloat() * 0.50f,
            size = 0.42f + random.nextFloat() * 0.42f,
            squash = 0.55f + random.nextFloat() * 0.6f,
            angle = random.nextFloat() * 180f - 90f,
            alpha = (0.62f + 0.22f * ((index + 1) % 3)).coerceIn(0f, 1f),
        )
    }
}
