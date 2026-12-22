package com.justtrack.app.domain

/** Tiles that fill a space, each as big as its share, kept as close to square as they'll go. */
object Treemap {
    data class Tile(val x: Float, val y: Float, val width: Float, val height: Float)

    /** One tile for each of [sums], biggest first, in the same order. Very small ones are drawn bigger, so they can still be tapped. */
    fun of(sums: List<Long>, width: Float, height: Float, least: Float = 0.06f): List<Tile> {
        val total = sums.sum().toFloat()
        if (sums.isEmpty() || total <= 0f || width <= 0f || height <= 0f) return emptyList()
        val shares = sums.map { (it / total).coerceAtLeast(least) }
        val scale = width * height / shares.sum()
        val areas = shares.map { it * scale }
        val tiles = ArrayList<Tile>()
        var x = 0f; var y = 0f; var w = width; var h = height
        var n = 0
        while (n < areas.size) {
            val side = minOf(w, h)
            var row = listOf(areas[n])
            while (n + row.size < areas.size && worst(row + areas[n + row.size], side) <= worst(row, side)) row = row + areas[n + row.size]
            // The last row takes what's left, so rounding leaves no gap.
            val thick = if (n + row.size == areas.size) maxOf(w, h) else row.sum() / side
            var along = 0f
            row.forEach { area ->
                val long = side * area / row.sum()
                tiles += if (w >= h) Tile(x, y + along, thick, long) else Tile(x + along, y, long, thick)
                along += long
            }
            if (w >= h) { x += thick; w -= thick } else { y += thick; h -= thick }
            n += row.size
        }
        return tiles
    }

    /** How far from square the worst tile of a row is. */
    private fun worst(row: List<Float>, side: Float): Float {
        val thick = row.sum() / side
        return row.maxOf { area -> val long = area / thick; maxOf(long / thick, thick / long) }
    }
}
