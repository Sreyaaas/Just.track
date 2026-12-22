package com.justtrack.app.ui

import android.app.Application
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.ui.settings.UntouchableFrame
import com.justtrack.app.ui.settings.WidgetPreviews
import com.justtrack.app.widget.WidgetCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28, 35], qualifiers = "w360dp-h640dp-xhdpi")
class WidgetsPageTest {
    @get:Rule(order = 0)
    val fresh = FreshDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun previews(view: View = compose.activity.window.decorView): List<UntouchableFrame> = when (view) {
        is UntouchableFrame -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { previews(view.getChildAt(it)) }
        else -> emptyList()
    }

    private fun showsWords(view: View): Boolean = when (view) {
        is TextView -> view.text.isNotBlank() && view.width > 0 && view.height > 0
        is ViewGroup -> (0 until view.childCount).any { showsWords(view.getChildAt(it)) }
        else -> false
    }

    @Test
    fun `every preview shows up, also the ones further down`() {
        runBlocking { SampleData.fill(ApplicationProvider.getApplicationContext<Application>()) }
        compose.setContent {
            MaterialTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    WidgetPreviews(redrawOn = null, width = 328.dp)
                }
            }
        }
        repeat(600) {
            if (previews().count(::showsWords) == WidgetCatalog.shown.size) return@repeat
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
            compose.waitForIdle()
        }
        assertEquals(WidgetCatalog.shown.size, previews().count(::showsWords))
    }
}
