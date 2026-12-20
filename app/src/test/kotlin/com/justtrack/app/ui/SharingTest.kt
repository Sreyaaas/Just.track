package com.justtrack.app.ui

import com.justtrack.app.Experiments
import org.junit.Assume.assumeTrue
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.PLACES_SHARE_SHORTCUT
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.PictureText
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.TransactionType
import com.justtrack.app.domain.GrayPicture
import com.justtrack.app.domain.SeenLine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        assumeTrue("Places is on the personal build only", Experiments.PERSONAL)
        // The personal build starts with every section on; this is about someone who has Places off.
        AppPreferences(app).setFeatureShown(Feature.PLACES, false)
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
        AppPreferences(app).setFeatureShown(Feature.WATCHLIST, false)
        assertNull(share("https://www.netflix.com/title/1").pendingShare.value)
        AppPreferences(app).setFeatureShown(Feature.WATCHLIST, true)
        assertEquals(Feature.WATCHLIST, share("https://www.netflix.com/title/1").pendingShare.value?.to)
    }

    @Test
    fun `picking Places in the share sheet wins`() {
        assumeTrue("Places is on the personal build only", Experiments.PERSONAL)
        AppPreferences(app).setFeatureShown(Feature.PLACES, true)
        assertEquals(Feature.PLACES, share("https://www.myntra.com/123", PLACES_SHARE_SHORTCUT).pendingShare.value?.to)
    }

    private val today = LocalDate.now().toEpochDay()

    private fun screenshot(vararg lines: String) = TrackerViewModel(app).also { model ->
        val seen = lines.mapIndexed { i, text -> SeenLine(text, 100, 200 + i * 200, 600, if ('₹' in text) 340 + i * 200 else 240 + i * 200) }
        val blank = object : GrayPicture {
            override val width = 1080
            override val height = 2200
            override fun at(x: Int, y: Int) = 255
        }
        model.readPicture = { PictureText.Result.Found(seen, blank) }
        model.sharePicture()
    }

    private fun TrackerViewModel.sharePicture() {
        handleLaunchIntent(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, Uri.parse("content://test/1.png")))
    }

    // Reading runs off the main thread: allow up to 10 s, since build machines can be slow.
    private fun TrackerViewModel.entry(): EntrySheetRequest? {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            entryRequest.value?.takeIf { it.receipt != null }?.let { return it }
            Thread.sleep(20)
        }
        return null
    }

    @Test
    fun `a payment screenshot opens a filled-in expense`() {
        val entry = screenshot("To Ravi Kumar", "₹450", "Dinner", "Completed", "${DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).format(LocalDate.now().minusDays(1))}, 9:41 pm").entry()!!
        assertEquals(TransactionType.EXPENSE, entry.type)
        assertEquals(45_000L, entry.initialAmountMinor)
        assertEquals("Dinner, Ravi Kumar", entry.initialDescription)
        assertEquals(today - 1, entry.initialEpochDay)
        assertEquals(false, entry.receipt!!.warning)
    }

    @Test
    fun `money that came in opens as income, and a repeat is pointed out`() {
        assertEquals(TransactionType.INCOME, screenshot("From Ravi Kumar", "₹900", "Completed").entry()!!.type)
        val model = screenshot("To Anand Stores", "₹120", "Completed")
        assertEquals(false, model.entry()!!.receipt!!.warning)
        runBlocking {
            TrackerRepository(app).saveTransaction(accountId = 1L, categoryId = null, type = TransactionType.EXPENSE, amountMinor = 12_000L, currency = "INR", dateEpochDay = today, description = "Anand Stores")
        }
        model.dismissQuickEntry()
        model.sharePicture()
        assertEquals(true, model.entry()!!.receipt!!.warning)
    }

    @Test
    fun `without a text reader you can still type it in`() {
        val model = TrackerViewModel(app)
        model.readPicture = { PictureText.Result.Unavailable }
        model.sharePicture()
        val entry = model.entry()!!
        assertNull(entry.initialAmountMinor)
        assertEquals(TransactionType.EXPENSE, entry.type)
    }

    @Test
    fun `a message about a payment opens an expense, a shop link doesn't`() {
        assertEquals(125_000L, share("Paid ₹1,250 to Anand Stores via UPI").entry()!!.initialAmountMinor)
        val shop = share("Paid offer ₹999 https://www.myntra.com/123")
        assertNull(shop.entryRequest.value)
        assertNotNull(shop.pendingSharedWishlist.value)
    }

    @Test
    fun `the app still can't go online`() {
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        assertEquals(emptyList<String>(), asked.filter { "INTERNET" in it || "NETWORK" in it })
    }
}
