package com.justtrack.app.data.local

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.domain.PayService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PayWaysTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private fun upi(id: String, bank: String? = null) = PayWay(PayService.UPI, id, bank)
    private fun ids() = PaymentStore.ways(app).map { it.shown }

    @Test
    fun `the one saved before is kept as the main one`() {
        PaymentStore.setMethod(app, PayService.UPI, "asha@okaxis")
        assertEquals(listOf("asha@okaxis"), ids())
        PaymentStore.saveWay(app, null, upi("asha@ybl", "HDFC"))
        assertEquals(listOf("asha@okaxis", "asha@ybl"), ids())
        assertEquals("asha@okaxis", PaymentStore.main(app)?.shown)
        assertEquals("asha@okaxis", PaymentStore.handle(app))
    }

    @Test
    fun `the main one can change, and everything that uses one follows`() {
        PaymentStore.saveWay(app, null, upi("a@okaxis", "Axis"))
        PaymentStore.saveWay(app, null, upi("b@ybl", "HDFC"))
        PaymentStore.setMain(app, upi("b@ybl"))
        assertEquals("b@ybl", PaymentStore.handle(app))
        assertEquals("HDFC", PaymentStore.main(app)?.bank)
        assertEquals(listOf("a@okaxis", "b@ybl"), ids())
    }

    @Test
    fun `changing one keeps its place and stays main, and the same one twice is one`() {
        PaymentStore.saveWay(app, null, upi("a@okaxis"))
        PaymentStore.saveWay(app, null, upi("b@ybl"))
        PaymentStore.saveWay(app, upi("a@okaxis"), upi("a@okhdfcbank", "HDFC"))
        assertEquals(listOf("a@okhdfcbank", "b@ybl"), ids())
        assertEquals("a@okhdfcbank", PaymentStore.handle(app))
        PaymentStore.saveWay(app, null, upi("B@ybl", "SBI"))
        assertEquals(2, ids().size)
        assertEquals("SBI", PaymentStore.ways(app).last().bank)
    }

    @Test
    fun `removing the main one hands over to the next, and the last leaves none`() {
        PaymentStore.saveWay(app, null, upi("a@okaxis"))
        PaymentStore.saveWay(app, null, upi("b@ybl"))
        PaymentStore.removeWay(app, upi("a@okaxis"))
        assertEquals("b@ybl", PaymentStore.handle(app))
        PaymentStore.removeWay(app, upi("b@ybl"))
        assertNull(PaymentStore.main(app))
        assertEquals(emptyList<String>(), ids())
    }
}
