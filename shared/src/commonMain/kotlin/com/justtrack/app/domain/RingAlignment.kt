package com.justtrack.app.domain

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lines the donut up with its icon ring.
 *
 * Slices are drawn clockwise in the same order as the ring icons, but the icons sit on evenly spaced
 * slots while slices vary in size, so a 50% slice could end up opposite its own icon. This picks a
 * rotation for the donut that puts (weighted by size) every slice as close as possible to its icon,
 * then nudges each icon toward the middle of its slice while keeping a minimum spacing between icons.
 *
 * All angles are degrees clockwise from 12 o'clock.
 */
object RingAlignment {

    data class Layout(
        /** Rotation to add to the donut's start angle. */
        val donutRotation: Float,
        /** Angle of each ring icon, same order as the input nodes. */
        val nodeAngles: List<Float>,
    )

    /**
     * @param sliceFractions share of each slice that owns a ring icon (index i ↔ icon i). Need not sum to 1:
     *   they are measured against [totalFraction] (the whole donut, including slices without an icon).
     * @param nodeCount total ring icons; icons past [sliceFractions] have no slice (zero spend).
     * @param minGapFactor minimum spacing between neighbouring icons, as a fraction of an even slot.
     */
    fun layout(
        sliceFractions: List<Float>,
        nodeCount: Int,
        totalFraction: Float = 1f,
        minGapFactor: Float = 0.8f,
    ): Layout {
        if (nodeCount <= 0) return Layout(0f, emptyList())
        val slot = 360f / nodeCount
        val evenSlots = List(nodeCount) { it * slot }
        val total = totalFraction.takeIf { it > 0f } ?: 1f
        val m = minOf(sliceFractions.size, nodeCount)
        if (m == 0) return Layout(0f, evenSlots)

        // Slice midpoints before rotation.
        var cumulative = 0f
        val mids = FloatArray(m)
        for (i in 0 until m) {
            val f = sliceFractions[i].coerceAtLeast(0f) / total
            mids[i] = (cumulative + f / 2f) * 360f
            cumulative += f
        }

        // Size-weighted circular mean of (icon slot - slice midpoint).
        var sx = 0.0
        var sy = 0.0
        for (i in 0 until m) {
            val w = sliceFractions[i].coerceAtLeast(0f).toDouble()
            val d = ((evenSlots[i] - mids[i])).toDouble() * kotlin.math.PI / 180.0
            sx += w * cos(d)
            sy += w * sin(d)
        }
        val rotation = if (sx == 0.0 && sy == 0.0) 0f else (atan2(sy, sx) * 180.0 / kotlin.math.PI).toFloat()

        // Fit icon angles to their targets (slice middles; zero-spend icons spread over the leftover arc)
        // keeping clockwise order and a minimum gap. Bigger slices weigh more, so they stay put.
        val desired = FloatArray(nodeCount)
        for (i in 0 until m) desired[i] = mids[i] + rotation
        if (nodeCount > m) {
            val arcStart = desired[m - 1]
            val arcEnd = desired[0] + 360f
            val step = (arcEnd - arcStart) / (nodeCount - m + 1)
            for (k in 0 until nodeCount - m) desired[m + k] = arcStart + step * (k + 1)
        }
        val weights = DoubleArray(nodeCount) { i ->
            if (i < m) sliceFractions[i].coerceAtLeast(0.02f).toDouble() else 0.005
        }
        val minGap = slot * minGapFactor.coerceIn(0f, 1f)
        val angles = cyclicFit(desired, weights, minGap) ?: run {
            // Fallback: even slots (always far enough apart), turned to sit closest to the targets.
            var fx = 0.0
            var fy = 0.0
            for (i in 0 until nodeCount) {
                val d = ((desired[i] - evenSlots[i])).toDouble() * kotlin.math.PI / 180.0
                fx += weights[i] * cos(d)
                fy += weights[i] * sin(d)
            }
            val shift = (atan2(fy, fx) * 180.0 / kotlin.math.PI).toFloat()
            FloatArray(nodeCount) { evenSlots[it] + shift }
        }
        return Layout(
            donutRotation = wrap180(rotation),
            nodeAngles = angles.map { wrap360(it) },
        )
    }

    /**
     * Ordered fit on a circle. The circle is cut where neighbouring targets have the most room, the
     * icons are fitted in order from there, and the result is accepted only if the gap across the cut
     * also holds. Returns null otherwise.
     */
    private fun cyclicFit(desired: FloatArray, weights: DoubleArray, gap: Float): FloatArray? {
        val n = desired.size
        if (n == 1) return floatArrayOf(desired[0])
        var cut = 0
        var widest = -1f
        for (i in 0 until n) {
            val room = wrap360(desired[(i + 1) % n] - desired[i])
            if (room > widest) {
                widest = room
                cut = i
            }
        }
        val order = IntArray(n) { (cut + 1 + it) % n }
        val targets = FloatArray(n)
        targets[0] = desired[order[0]]
        for (k in 1 until n) targets[k] = targets[k - 1] + wrap360(desired[order[k]] - desired[order[k - 1]])
        val fit = orderedFit(targets, DoubleArray(n) { weights[order[it]] }, gap) ?: return null
        if (fit[0] + 360f - fit[n - 1] < gap - 0.5f) return null
        val out = FloatArray(n)
        for (k in 0 until n) out[order[k]] = fit[k]
        return out
    }

    /**
     * Weighted least-squares fit x_i ≈ target_i subject to x_{i+1} - x_i >= gap, via pool-adjacent-violators
     * on y_i = x_i - i * gap (which turns the gap constraint into y being non-decreasing).
     */
    private fun orderedFit(targets: FloatArray, weights: DoubleArray, gap: Float): FloatArray? {
        val n = targets.size
        if (n == 0) return null
        val blockValue = DoubleArray(n)
        val blockWeight = DoubleArray(n)
        val blockSize = IntArray(n)
        var blocks = 0
        for (i in 0 until n) {
            blockValue[blocks] = (targets[i] - i * gap).toDouble()
            blockWeight[blocks] = weights[i]
            blockSize[blocks] = 1
            blocks++
            while (blocks > 1 && blockValue[blocks - 2] > blockValue[blocks - 1]) {
                val w = blockWeight[blocks - 2] + blockWeight[blocks - 1]
                blockValue[blocks - 2] = (blockValue[blocks - 2] * blockWeight[blocks - 2] + blockValue[blocks - 1] * blockWeight[blocks - 1]) / w
                blockWeight[blocks - 2] = w
                blockSize[blocks - 2] += blockSize[blocks - 1]
                blocks--
            }
        }
        val out = FloatArray(n)
        var idx = 0
        for (b in 0 until blocks) {
            repeat(blockSize[b]) {
                out[idx] = (blockValue[b] + idx * gap).toFloat()
                idx++
            }
        }
        return out
    }

    /** Wraps to (-180, 180]. */
    fun wrap180(deg: Float): Float {
        var d = deg % 360f
        if (d > 180f) d -= 360f
        if (d <= -180f) d += 360f
        return d
    }

    /** Wraps to [0, 360). */
    fun wrap360(deg: Float): Float {
        val d = deg % 360f
        return if (d < 0f) d + 360f else d
    }

    /** Smallest absolute angle between two directions. */
    fun distance(a: Float, b: Float): Float = abs(wrap180(a - b))
}
