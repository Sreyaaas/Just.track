package com.justtrack.app.ui

import android.app.Application
import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.MainActivity
import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ReportBugTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `one tap opens a filled-in GitHub issue`() {
        compose.onNodeWithContentDescription("Open menu").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Settings")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Settings").performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasText("Report a bug")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Report a bug").performScrollTo().performClick()

        val app = shadowOf(ApplicationProvider.getApplicationContext<Application>())
        var opened: Intent? = null
        compose.waitUntil(10_000) {
            shadowOf(Looper.getMainLooper()).idle()
            opened = opened ?: app.nextStartedActivity
            opened != null
        }
        assertEquals(Intent.ACTION_VIEW, opened!!.action)
        val url = URLDecoder.decode(opened!!.dataString!!, "UTF-8")
        assertTrue(url, url.startsWith("https://github.com/Sreyaaas/Just.track/issues/new?labels=bug&title=Problem on Home ("))
        assertTrue(url, url.contains("Opened Settings"))
        assertTrue(url, url.contains("### Phone"))
    }
}
