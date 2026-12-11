package com.justtrack.app.ui

import android.app.Application
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.domain.TappedCard
import com.justtrack.app.ui.cards.TapToFill
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNfcAdapter

@RunWith(RobolectricTestRunner::class)
class TapToFillTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val filled = mutableListOf<TappedCard>()

    private fun show(on: Boolean): ShadowNfcAdapter {
        shadowOf(app.packageManager).setSystemFeature(PackageManager.FEATURE_NFC, true)
        val nfc = shadowOf(NfcAdapter.getDefaultAdapter(app))
        nfc.setEnabled(on)
        compose.setContent { TapToFill { filled += it } }
        compose.waitForIdle()
        return nfc
    }

    @Test
    fun `something that isn't a card fills nothing in`() {
        val nfc = show(on = true)
        compose.onNodeWithText("Hold a card", substring = true).assertIsDisplayed()
        nfc.dispatchTagDiscovered(ShadowNfcAdapter.createMockTag())
        compose.waitForIdle()
        compose.onNodeWithText("Couldn't tell what that card is", substring = true).assertIsDisplayed()
        assertEquals(emptyList<TappedCard>(), filled)
    }

    @Test
    fun `asks to turn NFC on`() {
        show(on = false)
        compose.onNodeWithText("Turn on").assertIsDisplayed()
    }
}
