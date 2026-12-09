package com.justtrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingAlignmentTest {

    private fun sliceMid(fractions: List<Float>, index: Int, rotation: Float): Float {
        val before = fractions.take(index).sum()
        return RingAlignment.wrap360((before + fractions[index] / 2f) * 360f + rotation)
    }

    @Test
    fun bigSliceSitsNextToItsIcon() {
        val fractions = listOf(0.5f, 0.2f, 0.15f, 0.1f, 0.05f)
        val layout = RingAlignment.layout(fractions, nodeCount = 8)
        val slot = 360f / 8
        val mid = sliceMid(fractions, 0, layout.donutRotation)
        assertTrue(
            "icon ${layout.nodeAngles[0]} vs slice mid $mid",
            RingAlignment.distance(layout.nodeAngles[0], mid) <= slot / 2f,
        )
    }

    @Test
    fun everySliceIsCloserThanWithoutAlignment() {
        val fractions = listOf(0.5f, 0.2f, 0.15f, 0.1f, 0.05f)
        val n = 8
        val layout = RingAlignment.layout(fractions, nodeCount = n)
        val weightedAligned = fractions.indices.sumOf { i ->
            (fractions[i] * RingAlignment.distance(layout.nodeAngles[i], sliceMid(fractions, i, layout.donutRotation))).toDouble()
        }
        val weightedNaive = fractions.indices.sumOf { i ->
            (fractions[i] * RingAlignment.distance(i * 360f / n, sliceMid(fractions, i, 0f))).toDouble()
        }
        assertTrue("aligned=$weightedAligned naive=$weightedNaive", weightedAligned < weightedNaive)
    }

    @Test
    fun iconsKeepMinimumGap() {
        val fractions = listOf(0.9f, 0.04f, 0.03f, 0.02f, 0.01f)
        val n = 8
        val layout = RingAlignment.layout(fractions, nodeCount = n)
        val sorted = layout.nodeAngles.sorted()
        val minGap = 360f / n * 0.8f
        for (i in sorted.indices) {
            val next = if (i == sorted.lastIndex) sorted[0] + 360f else sorted[i + 1]
            assertTrue("gap ${next - sorted[i]} < $minGap", next - sorted[i] >= minGap - 1f)
        }
    }

    @Test
    fun evenSlicesNeedNoRotation() {
        val layout = RingAlignment.layout(List(4) { 0.25f }, nodeCount = 4)
        // Slot 0 is at 0°, slice 0 mid at 45° -> rotate back by 45°.
        assertEquals(-45f, layout.donutRotation, 0.5f)
    }

    @Test
    fun emptyInputsAreSafe() {
        assertEquals(0, RingAlignment.layout(emptyList(), 0).nodeAngles.size)
        assertEquals(6, RingAlignment.layout(emptyList(), 6).nodeAngles.size)
    }
}
