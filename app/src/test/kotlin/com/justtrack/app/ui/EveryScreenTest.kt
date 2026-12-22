package com.justtrack.app.ui

import com.justtrack.app.onThisBuild
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.AppThemeStyle
import com.justtrack.app.data.local.HomeBackdropStyle
import com.justtrack.app.data.local.MainLayoutStyle
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Opens and draws every screen on phones unlike the one the app is built on. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35])
class EveryScreenTest(
    private val phone: String,
    private val qualifiers: String,
    private val fontScale: Float,
    layoutName: String,
    private val withData: Boolean,
) {
    private val layout = MainLayoutStyle.valueOf(layoutName)

    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var activity: MainActivity
    private var drawn = 0

    @Test
    fun opensEveryScreen() {
        RuntimeEnvironment.setQualifiers(qualifiers)
        RuntimeEnvironment.setFontScale(fontScale)
        AppPreferences(app).apply {
            setMainLayoutStyle(layout)
            setThemeStyle(AppThemeStyle.entries[layout.ordinal * 3 % AppThemeStyle.entries.size])
            setHomeBackdropStyle(HomeBackdropStyle.entries[layout.ordinal % HomeBackdropStyle.entries.size])
        }
        Feature.entries.forEach { AppPreferences(app).setFeatureShown(it, true) }
        if (withData) runBlocking { SampleData.fill(app) }

        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java)).use { scenario ->
            scenario.onActivity { activity = it }
            compose.waitUntil(20_000) {
                shadowOf(Looper.getMainLooper()).idle()
                compose.onAllNodes(hasContentDescription("Open menu")).fetchSemanticsNodes().isNotEmpty()
            }
            draw()
            compose.onAllNodes(hasText("SPENT") and hasClickAction()).let { centre ->
                if (centre.fetchSemanticsNodes().isNotEmpty()) {
                    centre.onFirst().performClick()
                    draw()
                    // The other side's totals load in the background.
                    compose.waitUntil(20_000) {
                        shadowOf(Looper.getMainLooper()).idle()
                        compose.onAllNodes(hasText("RECEIVED") and hasClickAction()).fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onAllNodes(hasText("RECEIVED") and hasClickAction()).onFirst().performClick()
                    draw()
                }
            }
            tapIcon("Spend Analysis")
            listOf("3 months", "6 months", "Year").forEach { range ->
                compose.onAllNodes(hasText(range)).onFirst().performScrollTo().performClick()
                draw()
            }
            goBack()
            for (page in listOf("Trips", "Investments", "Wishlist", "Saved chats", "Settle up", "Bills & subscriptions", "Cards & coupons", "Side income", "Places", "Watchlist", "Tickets", "Metro", "Lists", "On me").filter { t -> com.justtrack.app.data.local.Feature.entries.none { it.title == t && !it.onThisBuild } }) {
                tapIcon("Open menu")
                compose.onAllNodes(hasText(page)).onLast().performScrollTo().performClick()
                draw()
                goBack()
            }
            tapIcon("Open menu")
            compose.onAllNodes(hasText("Settings")).onLast().performScrollTo().performClick()
            draw()
            for (page in listOf("Home screen", "Keypad & vibration", "Budget & money", "Reminders & lock", "Features", "Categories", "Widgets", "Backup & import", "Help & about")) {
                compose.onAllNodes(hasText(page)).onFirst().performScrollTo().performClick()
                draw()
                goBack()
            }
            goBack()
            tapIcon("Add Expense")
        }
    }

    private fun tapIcon(label: String) {
        compose.onAllNodes(hasContentDescription(label)).onFirst().performClick()
        draw()
    }

    private fun goBack() {
        activity.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
        draw()
    }

    /** Some mistakes, like a gradient with no size, only show up when the screen is painted. */
    private fun draw() {
        repeat(3) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(500)
        }
        compose.waitForIdle()
        val view = activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        activity.runOnUiThread { view.draw(Canvas(bitmap)) }
        // Set SCREENSHOT_DIR to look at them.
        System.getenv("SCREENSHOT_DIR")?.let { folder ->
            File(folder, phone).apply { mkdirs() }.resolve("%02d.png".format(++drawn)).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        bitmap.recycle()
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun phones(): List<Array<Any>> = listOf(
            arrayOf("small old phone", "en-rIN-w320dp-h480dp-hdpi", 1f, "DONUT_RING", true),
            arrayOf("Redmi in Hindi", "hi-rIN-w393dp-h873dp-xhdpi", 1.15f, "PIE_PLUS_RECENT", true),
            arrayOf("Arabic, right to left", "ar-rEG-ldrtl-w360dp-h740dp-xhdpi", 1f, "DONUT_RING", true),
            arrayOf("Marathi digits", "mr-rIN-w360dp-h800dp-xhdpi", 1f, "CATEGORY_BARS", true),
            arrayOf("German", "de-rDE-w360dp-h800dp-xhdpi", 1f, "MINIMAL_CARDS", true),
            arrayOf("largest text", "en-rIN-w360dp-h740dp-xhdpi", 2f, "DAILY_TIMELINE", true),
            arrayOf("sideways", "en-rIN-w800dp-h360dp-land-xhdpi", 1f, "DONUT_RING", true),
            arrayOf("tablet", "en-rIN-w1000dp-h700dp-land-mdpi", 1f, "PIE_PLUS_RECENT", true),
            arrayOf("split screen", "en-rIN-w360dp-h320dp-xhdpi", 1.3f, "DONUT_RING", true),
            arrayOf("first launch", "en-rIN-w360dp-h740dp-xhdpi", 1f, "DONUT_RING", false),
            arrayOf("first launch, cards", "en-rIN-w411dp-h891dp-xhdpi", 1f, "MINIMAL_CARDS", false),
        )
    }
}
