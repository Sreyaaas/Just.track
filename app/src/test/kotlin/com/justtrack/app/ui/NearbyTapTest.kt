package com.justtrack.app.ui

import com.justtrack.app.ui.trips.NearbyTap
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NearbyTapTest {
    /** Android 14 and up always agree on 517, but refuse to send a piece over 512. */
    @Test
    fun `a piece never goes over what Android will send`() {
        for (mtu in 23..517) assertEquals(true, NearbyTap.roomFor(mtu) + 2 <= maxOf(20, minOf(mtu - 3, 512)))
        assertEquals(510, NearbyTap.roomFor(517))
        assertEquals(18, NearbyTap.roomFor(23))
    }
}
