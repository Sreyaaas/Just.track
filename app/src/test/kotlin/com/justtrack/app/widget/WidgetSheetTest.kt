package com.justtrack.app.widget

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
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

/** Every widget at the sizes people drag them to, on one picture for each look. Only with SCREENSHOT_DIR set. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], qualifiers = "w400dp-h866dp-hdpi")
class WidgetSheetTest {
    @get:Rule
    val fresh = FreshDatabase()

    @Test
    fun sheet() = runBlocking {
        val dir = System.getenv("SCREENSHOT_DIR")
        assumeTrue(dir != null)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val sizes = listOf(340 to 170, 340 to 84, 250 to 80, 160 to 170, 110 to 72, 340 to 300)
        for ((name, mode, style) in listOf(Triple("light", "+notnight", WidgetStyle.CLASSIC), Triple("dark", "+night", WidgetStyle.CLASSIC), Triple("tinted", "+notnight", WidgetStyle.TINTED), Triple("amoled", "+notnight", WidgetStyle.DARK_AMOLED))) {
            RuntimeEnvironment.setQualifiers(mode)
            AppPreferences(app).setWidgetStyle(style)
            val d = app.resources.displayMetrics.density
            val sheet = Bitmap.createBitmap(((sizes.sumOf { it.first } + 90) * d).toInt(), (WidgetCatalog.entries.size * 312 * d).toInt(), Bitmap.Config.ARGB_8888)
            sheet.eraseColor(if (name == "light" || name == "tinted") 0xFF9DB4C8.toInt() else 0xFF3A4654.toInt())
            val canvas = Canvas(sheet)
            WidgetCatalog.entries.forEachIndexed { row, entry ->
                var x = 12
                sizes.forEach { (w, h) ->
                    canvas.drawBitmap(shotOf(SampleOf(entry.widget), app, DpSize(w.dp, h.dp)), x * d, (row * 312 + 6) * d, null)
                    x += w + 12
                }
            }
            sheet.saveTo(File(dir!!, "widgets-$name.png"))
        }
    }
}
