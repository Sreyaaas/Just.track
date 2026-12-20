package com.justtrack.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureMenuTest {
    @Test
    fun `every section with a page is in the side menu, exactly once`() {
        val expected = Feature.entries.toSet() - Feature.TRENDS
        assertEquals(expected, Feature.inMenu.toSet())
        assertEquals(Feature.inMenu.size, Feature.inMenu.distinct().size)
    }
}
