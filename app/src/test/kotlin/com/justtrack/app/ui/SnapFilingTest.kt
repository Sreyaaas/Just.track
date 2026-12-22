package com.justtrack.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.domain.Snap
import com.justtrack.app.ui.bills.Assistant
import com.justtrack.app.ui.bills.BillScanTarget
import com.justtrack.app.ui.bills.SnapTarget
import com.justtrack.app.ui.bills.sendWithPhotos
import com.justtrack.app.ui.onme.OnMeStore
import com.justtrack.app.ui.sections.SectionsViewModel
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class SnapFilingTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val db get() = JustTrackDatabase.getInstance(app)

    @After
    fun shut() {
        SnapTarget.close()
        BillScanTarget.open = false
    }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 15_000
        while (!done()) {
            check(System.currentTimeMillis() < end) { "Never happened: $what" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(20)
        }
    }

    @Test
    fun `each thing is filed in its place, and Undo takes all of it back`() {
        val sections = SectionsViewModel(app)
        val today = LocalDate.now().toEpochDay()
        val before = runBlocking { db.transactionDao().getAll().size }
        fun counts() = runBlocking {
            listOf(
                db.transactionDao().getAll().size - before, OnMeStore.all(app).size, db.cardDao().observeCoupons().first().size,
                db.placeDao().observeAll().first().size, db.todoDao().observeLists().first().size, db.recurringBillDao().getAll().size, db.refundDao().getAll().size,
            )
        }
        val start = counts()
        sections.fileSnap(
            listOf(
                Snap.Found(Snap.Kind.PAID, "Swiggy", 41_200, today - 1), Snap.Found(Snap.Kind.RECEIVED, "Asha", 50_000),
                Snap.Found(Snap.Kind.BILL, "Airtel", 59_900, today + 5, every = "month"), Snap.Found(Snap.Kind.BILL, "School fee", 900_000, today + 9),
                Snap.Found(Snap.Kind.REFUND, "Shoes", 199_900), Snap.Found(Snap.Kind.PROMISE, "Send the form", who = "Meera", day = today + 1),
                Snap.Found(Snap.Kind.COUPON, "20% off", who = "Myntra", code = "NEW20"), Snap.Found(Snap.Kind.PLACE, "Blue Tokai"),
                Snap.Found(Snap.Kind.TODO, "Buy a gift"), Snap.Found(Snap.Kind.TODO, "Iron the kurta"),
            ),
            null,
        ) { null }
        until("saved") { sections.undo.offer.value != null }
        assertEquals("10 things saved", sections.undo.offer.value!!.message)
        // The fee is due once, so it's a reminder and not a bill that comes back every month.
        // A build without On me has nowhere for that, so there it's a bill.
        val onMe = com.justtrack.app.data.local.AppPreferences(app).state.value.shows(com.justtrack.app.data.local.Feature.ON_ME)
        assertEquals(if (onMe) listOf(2, 2, 1, 1, 1, 1, 1) else listOf(2, 1, 1, 1, 1, 2, 1), counts().zip(start) { a, b -> a - b })
        assertEquals(today - 1, runBlocking { db.transactionDao().getAll().single { it.description == "Swiggy" }.dateEpochDay })
        sections.runUndo(sections.undo.offer.value!!)
        until("undone") { counts() == start }
    }

    @Test
    fun `only pages that are on are offered to the AI`() {
        val prefs = com.justtrack.app.data.local.AppPreferences(app).state.value
        val kinds = com.justtrack.app.ui.bills.snapKinds(prefs)
        assertEquals(prefs.shows(com.justtrack.app.data.local.Feature.LISTS), Snap.Kind.TODO in kinds)
        assertEquals(prefs.shows(com.justtrack.app.data.local.Feature.ON_ME), Snap.Kind.PROMISE in kinds)
        val none = Snap.anythingPrompt("today", listOf("Food"), kinds = Snap.kindsWith(bills = true, coupons = true, onMe = false, places = false, lists = false))
        listOf("promise (", "waiting (", "place (", "todo (").forEach { assertTrue(it, it !in none) }
    }

    @Test
    fun `a shared message waits on the page with its words`() {
        org.junit.Assume.assumeTrue("Sort out anything comes later", com.justtrack.app.ComingLater.SORT_ANYTHING)
        val share = Intent(Intent.ACTION_SEND).setClassName(app, "com.justtrack.app.SortItOut").setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Fees due on Friday, bring the ID card")
        com.justtrack.app.ShareTargets.publish(app)
        ActivityScenario.launch<MainActivity>(share).use {
            compose.waitUntil(15_000) {
                shadowOf(Looper.getMainLooper()).idle()
                compose.onAllNodes(hasText("Sort out anything")).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals("Fees due on Friday, bring the ID card", SnapTarget.text)
        }
    }

    @Test
    fun `photos go out with the question, readable by that app only`() {
        // Making the copies needs Android's own file paths, which these tests don't have on Windows.
        val kept = listOf(Uri.parse("content://${app.packageName}.files/share/ai/1.jpg"), Uri.parse("content://${app.packageName}.files/share/ai/2.jpg"))
        while (shadowOf(app).nextStartedActivity != null) Unit
        assertTrue(sendWithPhotos(app, Assistant.CHATGPT, "What is this?", kept))
        val sent = shadowOf(app).nextStartedActivity
        assertEquals("com.openai.chatgpt", sent.`package`)
        assertEquals("What is this?", sent.getStringExtra(Intent.EXTRA_TEXT))
        assertTrue(sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertEquals(2, sent.clipData!!.itemCount)
    }
}
