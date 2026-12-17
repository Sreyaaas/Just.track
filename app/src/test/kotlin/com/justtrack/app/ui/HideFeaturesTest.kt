package com.justtrack.app.ui

import com.justtrack.app.onThisBuild
import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import com.justtrack.app.data.TrackerRepository
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import com.justtrack.app.data.local.JustTrackDatabase
import com.justtrack.app.data.local.SavedChatEntity
import com.justtrack.app.data.local.getInstance
import com.justtrack.app.notifications.ChatReminders
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class HideFeaturesTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun menuShows(title: String): Boolean {
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            compose.onAllNodes(hasContentDescription("Open menu")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(hasContentDescription("Open menu")).onFirst().performClick()
        compose.waitForIdle()
        return compose.onAllNodes(hasText(title)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test
    fun `everything about money is shown to begin with`() {
        val prefs = AppPreferences(app).state.value
        assertTrue(Feature.entries.all { prefs.shows(it) == (it.onThisBuild && it !in com.justtrack.app.data.local.startingOff) })
        ActivityScenario.launch(MainActivity::class.java).use {
            // Trend & Heatmap is a switch inside By category, not a menu item.
            Feature.entries.filter { it != Feature.TRENDS }.forEach { feature -> assertEquals(feature.title, feature.onThisBuild && feature !in com.justtrack.app.data.local.startingOff, menuShows(feature.title)) }
        }
    }

    @Test
    fun `hidden ones leave the menu and the rest stay`() {
        val prefs = AppPreferences(app)
        val off = setOf(Feature.WISHLIST, Feature.CHATS, Feature.BILLS)
        off.forEach { prefs.setFeatureShown(it, false) }
        ActivityScenario.launch(MainActivity::class.java).use {
            // Trend & Heatmap is a switch inside By category, not a menu item.
            Feature.entries.filter { it != Feature.TRENDS }.forEach { feature -> assertEquals(feature.title, feature.onThisBuild && feature !in off && feature !in com.justtrack.app.data.local.startingOff, menuShows(feature.title)) }
        }
        assertEquals(setOf(Feature.WISHLIST, Feature.CHATS) + com.justtrack.app.data.local.startingOff, AppPreferences(app).state.value.hiddenFeatures)
    }

    @Test
    fun `hiding trips stops new spends going to one, without forgetting it`() {
        val prefs = AppPreferences(app)
        prefs.setActiveTripTag("Goa")
        prefs.setFeatureShown(Feature.TRIPS, false)
        assertNull(prefs.state.value.currentTrip)
        prefs.setFeatureShown(Feature.TRIPS, true)
        assertEquals("Goa", prefs.state.value.currentTrip)
    }

    @Test
    fun `a hidden chat's reminder waits, and the chat is kept`() = runBlocking {
        TrackerRepository(app).ensureSeeded()
        val dao = JustTrackDatabase.getInstance(app).savedChatDao()
        val id = dao.upsert(SavedChatEntity(title = "Tax slabs", url = "https://chatgpt.com/share/1", remindAtMillis = 1_000))
        AppPreferences(app).setFeatureShown(Feature.CHATS, false)
        ChatReminders.fire(app, Intent().putExtra("extra_chat_id", id))
        assertNull(dao.findById(id)!!.remindedAtMillis)
        AppPreferences(app).setFeatureShown(Feature.CHATS, true)
        ChatReminders.fire(app, Intent().putExtra("extra_chat_id", id))
        assertFalse(dao.findById(id)!!.remindedAtMillis == null)
    }
}
