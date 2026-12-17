package com.justtrack.app.ui

import android.app.Application
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.justtrack.app.MainActivity
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.Feature
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FeaturePickerTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `a new install picks what it tracks, and is asked only once`() {
        app.getSharedPreferences("just_track_prefs", 0).edit().clear().commit()
        assertTrue(AppPreferences(app).needsFeaturePick() || com.justtrack.app.Experiments.PERSONAL)
        if (com.justtrack.app.Experiments.PERSONAL) return
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(10_000) { compose.onAllNodes(hasText("What do you want to track?")).fetchSemanticsNodes().isNotEmpty() }
            compose.onAllNodes(hasText("Investments")).onFirst().performClick()
            compose.onAllNodes(hasText("Trips")).onFirst().performClick()
            compose.onAllNodes(hasText("Start tracking")).onFirst().performClick()
            compose.waitForIdle()
        }
        val prefs = AppPreferences(app)
        assertFalse(prefs.needsFeaturePick())
        assertTrue(prefs.state.value.shows(Feature.INVESTMENTS))
        assertFalse(prefs.state.value.shows(Feature.TRIPS))
    }
}
