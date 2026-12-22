package com.justtrack.app.widget

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.WidgetStyle
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.ui.SampleData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Every widget goes through what a launcher does with it, on old and new Android. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w400dp-h866dp-xhdpi")
class WidgetsTest {
    @get:Rule
    val fresh = FreshDatabase()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = AppPreferences(app)
    private val sizes = listOf(
        DpSize(110.dp, 56.dp), DpSize(160.dp, 170.dp), DpSize(250.dp, 80.dp), DpSize(340.dp, 84.dp), DpSize(340.dp, 170.dp), DpSize(400.dp, 420.dp),
    )

    private fun wordsOn(widget: LiveWidget<*>, size: DpSize = widget.placedSize): List<String> = runBlocking {
        val views = widget.compose(app, size = size, state = emptyPreferences())
        val found = mutableListOf<String>()
        fun walk(view: View) {
            if (view is TextView && view.text.isNotBlank()) found += view.text.toString()
            if (view is ViewGroup) repeat(view.childCount) { walk(view.getChildAt(it)) }
        }
        walk(views.apply(app, FrameLayout(app)))
        found
    }

    private fun checkAll(at: List<DpSize>) = WidgetCatalog.entries.forEach { entry ->
        at.forEach { size -> assertTrue("${entry.name} at $size is empty", wordsOn(entry.widget, size).any { it.isNotBlank() }) }
    }

    @Test
    fun `every widget draws on a new phone with nothing in it`() = checkAll(sizes)

    @Test
    fun `every widget draws at every size`() = runBlocking {
        SampleData.fill(app)
        prefs.setMonthlyBudgetMinor(30_000_00)
        checkAll(sizes)
    }

    @Test
    fun `every widget draws in every look and over budget`() = runBlocking {
        SampleData.fill(app)
        prefs.setMonthlyBudgetMinor(1_000_00)
        WidgetStyle.entries.forEach { style ->
            prefs.setWidgetStyle(style)
            checkAll(listOf(DpSize(340.dp, 170.dp)))
        }
    }

    @Test
    fun `hidden amounts stay hidden on every widget`() = runBlocking {
        SampleData.fill(app)
        prefs.setMonthlyBudgetMinor(30_000_00)
        prefs.setWidgetHideAmounts(true)
        WidgetCatalog.entries.forEach { entry ->
            listOf(DpSize(340.dp, 84.dp), DpSize(340.dp, 170.dp)).forEach { size ->
                wordsOn(entry.widget, size).forEach { assertFalse("${entry.name} at $size shows $it", "₹" in it && entry != WidgetCatalog.CHATS) }
            }
        }
    }

    @Test
    fun `the trip widget shows the trip with money to settle`() = runBlocking {
        SampleData.fill(app)
        val words = wordsOn(WidgetCatalog.TRIP.widget)
        assertTrue(words.toString(), words.containsAll(listOf("Spiti", "Ended 4 days ago · 4 people", "₹4,210", "your share", "₹5,430", "owed to you")))

        prefs.setActiveTripTag("Goa")
        val goa = wordsOn(WidgetCatalog.TRIP.widget)
        assertTrue(goa.toString(), goa.containsAll(listOf("Goa", "40 days to go", "₹7,500 of ₹18,000 saved")))
    }

    @Test
    fun `the chats widget puts pinned chats first and counts the rest`() = runBlocking {
        SampleData.fill(app)
        val words = wordsOn(WidgetCatalog.CHATS.widget)
        assertEquals(listOf("Saved chats", "3 more", "Spiti in five days, without rushing"), words.take(3))

        JustTrackDatabase.getInstance(app).savedChatDao().deleteAll()
        assertTrue("No chats saved yet" in wordsOn(WidgetCatalog.CHATS.widget))
    }

    @Test
    fun `every widget in the app is in the list, the manifest and the refresh`() {
        val declared = app.packageManager.getPackageInfo(app.packageName, android.content.pm.PackageManager.GET_RECEIVERS)
            .receivers!!.map { it.name }.filter { it.endsWith("WidgetReceiver") && it.startsWith("com.justtrack") }.toSet()
        assertEquals(declared, WidgetCatalog.entries.filter { !it.isPersonal || com.justtrack.app.Experiments.PERSONAL }.map { it.receiver.java.name }.toSet())
    }

    @Test
    fun `all widgets can be drawn at the same time`() = runBlocking {
        SampleData.fill(app)
        // The widgets page starts all of these at once.
        repeat(15) { round ->
            val drawing = WidgetCatalog.entries.map { entry -> async(Dispatchers.Default) { entry.draw(app, DpSize(340.dp, (150 + round).dp)) } }
            // They're drawn on the main thread, which is this one: let it work instead of only waiting.
            val giveUp = System.currentTimeMillis() + 60_000
            while (drawing.any { !it.isCompleted } && System.currentTimeMillis() < giveUp) {
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(16))
                kotlinx.coroutines.delay(5)
            }
            assertTrue("Still drawing after a minute", drawing.all { it.isCompleted })
            val missing = WidgetCatalog.entries.zip(drawing.awaitAll()).filter { it.second == null }.map { it.first.name }
            assertEquals("Round $round", emptyList<String>(), missing)
        }
    }

    /** The text that doesn't fit, with the widget laid out as a launcher would. */
    private fun cutOff(widget: LiveWidget<*>, size: DpSize): List<String> = runBlocking {
        val density = app.resources.displayMetrics.density
        val width = (size.width.value * density).toInt()
        val height = (size.height.value * density).toInt()
        val root = FrameLayout(app)
        root.addView(SampleOf(widget).compose(app, size = size, state = emptyPreferences()).apply(app, root))
        root.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, width, height)
        val found = mutableListOf<String>()
        fun walk(view: View, top: Int, bottom: Int) {
            if (view is TextView && view.text.isNotBlank()) {
                val words = view.layout?.height ?: 0
                if (words > view.height + 2 || top < 0 || top + view.height > bottom + 2) found += view.text.toString()
            }
            if (view is ViewGroup) repeat(view.childCount) { n ->
                val child = view.getChildAt(n)
                walk(child, top + child.top, minOf(bottom, top + view.height))
            }
        }
        walk(root, 0, height)
        found
    }

    @Test
    fun `no text is cut off at any height`() {
        val problems = mutableListOf<String>()
        for (textSize in listOf(1f, 1.15f)) {
            org.robolectric.RuntimeEnvironment.setFontScale(textSize)
            WidgetCatalog.entries.forEach { entry ->
                for (height in listOf(72, 80, 84, 98, 100, 112, 120, 130, 140, 150, 166, 180, 220)) {
                    val cut = cutOff(entry.widget, DpSize(entry.widget.placedSize.width, height.dp))
                    if (cut.isNotEmpty()) problems += "${entry.name} $height x$textSize $cut"
                }
            }
        }
        assertEquals("", problems.joinToString(" | "))
    }
}
