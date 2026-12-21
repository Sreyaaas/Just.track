package com.justtrack.app.ui

import android.app.Application
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.domain.SharedExpense
import com.justtrack.app.domain.SharedTrip
import com.justtrack.app.domain.TripNfcProtocol
import com.justtrack.app.domain.TripNfcReceiveResult
import com.justtrack.app.domain.TripShare
import com.justtrack.app.domain.TripShareFile
import com.justtrack.app.ui.trips.TripNfcHostService
import com.justtrack.app.ui.trips.TripNfcPayload
import com.justtrack.app.ui.trips.TripTapSyncSheet
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNfcAdapter

@RunWith(RobolectricTestRunner::class)
class TripTapSyncTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    @After
    fun cleanUp() {
        TripNfcHostService.disarm()
    }

    @Test
    fun `payload round-trips through gzip and rejects oversized output`() {
        val file = TripShareFile(
            senderName = "Sam",
            trip = SharedTrip("Goa", members = listOf("Sam", "Asha")),
            expenses = List(25) { idx ->
                SharedExpense(
                    key = 1000L + idx,
                    dateEpochDay = 20_000L + idx,
                    totalMinor = 50_000L,
                    currency = "INR",
                    note = "Dinner $idx",
                    paidBy = "Sam",
                    shares = mapOf("Sam" to 25_000L, "Asha" to 25_000L),
                )
            },
        )
        val json = TripShare.encode(file)
        val (bytes, gzipped) = TripNfcPayload.encode(json)
        assertTrue(gzipped)
        assertTrue(bytes.size < json.toByteArray().size)
        assertEquals(json, TripNfcPayload.decode(bytes, gzipped = true))
        assertNull(TripNfcPayload.decode(bytes, gzipped = true, maxBytes = 100))
    }

    @Test
    fun `host service refuses taps when disarmed and serves full trip when armed`() {
        val service = Robolectric.setupService(TripNfcHostService::class.java)
        TripNfcHostService.disarm()

        val refused = service.processCommandApdu(TripNfcProtocol.buildSelectAidApdu(), null)
        assertArrayEquals(TripNfcProtocol.SW_NOT_FOUND, refused)
        assertEquals(TripNfcHostService.HostState.Idle, TripNfcHostService.hostState.value)

        val json = TripShare.encode(
            TripShareFile(
                senderName = "Sam",
                trip = SharedTrip("Goa", members = listOf("Sam", "Asha")),
                expenses = listOf(
                    SharedExpense(100L, 20_000L, 12_000L, "INR", note = "Cab", paidBy = "Sam"),
                ),
            ),
        )
        val (bytes, gzipped) = TripNfcPayload.encode(json)
        TripNfcHostService.arm(bytes, gzipped)
        assertEquals(TripNfcHostService.HostState.Waiting, TripNfcHostService.hostState.value)

        val received = TripNfcProtocol.receive(transceive = { cmd ->
            service.processCommandApdu(cmd, null)
        })
        assertTrue(received is TripNfcReceiveResult.Success)
        val ok = received as TripNfcReceiveResult.Success
        assertEquals(json, TripNfcPayload.decode(ok.bytes, ok.gzipped))
        assertEquals(TripNfcHostService.HostState.Sent, TripNfcHostService.hostState.value)
    }

    @Test
    fun `receive sheet asks to turn NFC on when disabled`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)
        shadowOf(NfcAdapter.getDefaultAdapter(app)).setEnabled(false)

        compose.setContent {
            TripTapSyncSheet(
                tripName = null,
                initialSenderName = "",
                onBuildShare = { _, _, _ -> },
                onReceivedJson = { false },
                onDismiss = {},
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Turn on NFC, or Bluetooth below", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Turn on NFC").assertIsDisplayed()
    }

    @Test
    fun `receive sheet handles non-trip tap gracefully`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)
        val nfc = shadowOf(NfcAdapter.getDefaultAdapter(app))
        nfc.setEnabled(true)

        compose.setContent {
            TripTapSyncSheet(
                tripName = null,
                initialSenderName = "",
                onBuildShare = { _, _, _ -> },
                onReceivedJson = { false },
                onDismiss = {},
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Hold your phone's back to your friend's phone", substring = true).assertIsDisplayed()
        nfc.dispatchTagDiscovered(ShadowNfcAdapter.createMockTag())
        compose.waitForIdle()
        compose.onNodeWithText("Couldn't read a trip from that tap", substring = true).assertIsDisplayed()
    }

    @Test
    fun `send sheet arms host service when name is present`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION, true)
        shadowOf(NfcAdapter.getDefaultAdapter(app)).setEnabled(true)

        val sampleJson = TripShare.encode(
            TripShareFile(
                senderName = "Sam",
                trip = SharedTrip("Goa", members = listOf("Sam", "Asha")),
                expenses = emptyList(),
            ),
        )

        compose.setContent {
            TripTapSyncSheet(
                tripName = "Goa",
                initialSenderName = "Sam",
                onBuildShare = { _, _, onReady -> onReady("Goa.justtrip.json", sampleJson) },
                onReceivedJson = { false },
                onDismiss = {},
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Ready. Your friend opens Receive", substring = true).assertIsDisplayed()
        assertEquals(TripNfcHostService.HostState.Waiting, TripNfcHostService.hostState.value)
    }

    @Test
    fun `switching to receive disarms host service and ignores late share callback`() {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION, true)
        shadowOf(NfcAdapter.getDefaultAdapter(app)).setEnabled(true)

        var deferredReady: ((String, String) -> Unit)? = null
        val sampleJson = TripShare.encode(
            TripShareFile(
                senderName = "Sam",
                trip = SharedTrip("Goa", members = listOf("Sam", "Asha")),
                expenses = emptyList(),
            ),
        )

        compose.setContent {
            TripTapSyncSheet(
                tripName = "Goa",
                initialSenderName = "Sam",
                onBuildShare = { _, _, onReady -> deferredReady = onReady },
                onReceivedJson = { false },
                onDismiss = {},
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Getting the trip ready…").assertIsDisplayed()

        compose.onNodeWithText("Receive").performClick()
        compose.waitForIdle()

        // Even if the earlier async export finishes now, it must not re-arm HCE in Receive mode.
        deferredReady?.invoke("Goa.justtrip.json", sampleJson)
        compose.waitForIdle()
        assertEquals(TripNfcHostService.HostState.Idle, TripNfcHostService.hostState.value)
    }

    @Test
    fun `interrupted transfer recovers on next tap`() {
        val service = Robolectric.setupService(TripNfcHostService::class.java)
        val json = TripShare.encode(
            TripShareFile(
                senderName = "Sam",
                trip = SharedTrip("Goa", members = listOf("Sam", "Asha")),
                expenses = List(15) { i ->
                    SharedExpense(200L + i, 20_000L + i, 10_000L, "INR", note = "Item $i", paidBy = "Sam")
                },
            ),
        )
        val (bytes, gzipped) = TripNfcPayload.encode(json)
        TripNfcHostService.arm(bytes, gzipped)

        // Deactivation while still Waiting does not mark Interrupted.
        service.onDeactivated(0)
        assertEquals(TripNfcHostService.HostState.Waiting, TripNfcHostService.hostState.value)

        // Start transfer, then pull phone away before ACK.
        service.processCommandApdu(TripNfcProtocol.buildSelectAidApdu(), null)
        service.processCommandApdu(TripNfcProtocol.buildGetChunkApdu(0), null)
        service.onDeactivated(0)
        assertEquals(TripNfcHostService.HostState.Interrupted, TripNfcHostService.hostState.value)

        // Next tap completes cleanly.
        val received = TripNfcProtocol.receive(transceive = { cmd ->
            service.processCommandApdu(cmd, null)
        })
        assertTrue(received is TripNfcReceiveResult.Success)
        assertEquals(TripNfcHostService.HostState.Sent, TripNfcHostService.hostState.value)
    }
}
