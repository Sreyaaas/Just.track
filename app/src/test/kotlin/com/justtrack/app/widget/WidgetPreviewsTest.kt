package com.justtrack.app.widget

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.FreshDatabase
import com.justtrack.app.data.local.AppPreferences
import com.justtrack.app.data.local.WidgetStyle
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the pictures the widget picker shows before Android 15, from the real widgets. Run it after changing
 * how a widget looks: WIDGET_PREVIEWS=1 ./gradlew :app:testDebugUnitTest --tests "*WidgetPreviewsTest*"
 *
 * Android 11 is used because there the widgets draw their own rounded corners, so the picture has them too.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "w400dp-h866dp-xhdpi")
class WidgetPreviewsTest {
    @get:Rule
    val fresh = FreshDatabase()

    @Test
    fun `draw the picker pictures`() = runBlocking {
        assumeTrue(System.getenv("WIDGET_PREVIEWS") == "1")
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppPreferences(app).setWidgetStyle(WidgetStyle.CLASSIC)
        for ((folder, mode) in listOf("drawable-nodpi" to "+notnight", "drawable-night-nodpi" to "+night")) {
            RuntimeEnvironment.setQualifiers(mode)
            WidgetCatalog.entries.forEach { entry ->
                val file = File("src/main/res/$folder/widget_preview_${entry.name.lowercase()}.webp")
                file.parentFile!!.mkdirs()
                val picture = shotOf(SampleOf(entry.widget), app, entry.widget.placedSize)
                @Suppress("DEPRECATION")
                file.outputStream().use { picture.compress(Bitmap.CompressFormat.WEBP, 90, it) }
            }
        }
    }
}
