package com.justtrack.app.ui

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.PLACES_SHARE_SHORTCUT
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Where something shared from another app ends up. */
@RunWith(RobolectricTestRunner::class)
class SharingTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val reel = "https://www.instagram.com/reel/abc/"

    private fun share(text: String, shortcut: String? = null) = TrackerViewModel(app).also {
        it.handleLaunchIntent(
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SHORTCUT_ID, shortcut),
        )
    }

    @Test
    fun `an Instagram link goes to the wishlist until Places is turned on`() {
        share(reel).let {
            assertNull(it.pendingShare.value)
            assertNotNull(it.pendingSharedWishlist.value)
        }
        AppPreferences(app).setFeatureShown(Feature.PLACES, true)
        share(reel).let {
            assertEquals(Feature.PLACES, it.pendingShare.value?.to)
            assertNull(it.pendingSharedWishlist.value)
        }
    }

    @Test
    fun `a shop link still goes to the wishlist, and can be moved`() {
        AppPreferences(app).setFeatureShown(Feature.PLACES, true)
        val model = share("Nice shoes https://www.myntra.com/123")
        assertNull(model.pendingShare.value)
        model.saveSharedTo(Feature.PLACES)
        assertEquals("Nice shoes https://www.myntra.com/123", model.pendingShare.value?.text)
        model.saveSharedTo(Feature.WISHLIST)
        assertNull(model.pendingShare.value)
        assertEquals("https://www.myntra.com/123", model.pendingSharedWishlist.value?.url)
    }

    @Test
    fun `films go to the watchlist once it's on`() {
        assertNull(share("https://www.netflix.com/title/1").pendingShare.value)
        AppPreferences(app).setFeatureShown(Feature.WATCHLIST, true)
        assertEquals(Feature.WATCHLIST, share("https://www.netflix.com/title/1").pendingShare.value?.to)
    }

    @Test
    fun `picking Places in the share sheet wins`() {
        AppPreferences(app).setFeatureShown(Feature.PLACES, true)
        assertEquals(Feature.PLACES, share("https://www.myntra.com/123", PLACES_SHARE_SHORTCUT).pendingShare.value?.to)
    }
}
