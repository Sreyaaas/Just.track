package com.justtrack.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.justtrack.app.ui.metro.MetroBoard
import com.justtrack.app.ui.metro.MetroData
import com.justtrack.app.ui.metro.boardNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h1000dp-xhdpi")
class MetroBoardTest {
    @get:Rule
    val compose = createComposeRule()

    private val net = MetroData.network(ApplicationProvider.getApplicationContext(), "bengaluru")!!
    private val route = net.route(net.findStation("Indiranagar")!!.id, net.findStation("Jayanagar")!!.id)!!

    @Test
    fun `the board follows the day`() {
        val leg = route.legs.first()
        assertEquals("First train, estimated", boardNow(net, leg, 4 * 60, 2)!!.label)
        val noon = boardNow(net, leg, 12 * 60 + 3, 2)!!
        assertEquals("Next train, estimated", noon.label)
        assertTrue(noon.near!! in 0f..1f)
        assertTrue(noon.detail, noon.detail.startsWith("then ") && "last ~" in noon.detail)
        assertTrue(boardNow(net, leg, 23 * 60, 2)!!.urgent)
        assertEquals("No more trains tonight", boardNow(net, leg, 23 * 60 + 58, 2)!!.label)
    }

    @Test
    fun `every time of day draws`() {
        lateinit var view: android.view.View
        compose.setContent {
            view = LocalView.current
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(9 * 60 + 4, 12 * 60 + 1, 23 * 60).forEach { minute ->
                    MetroBoard(net, route, "Your usual ride", boardNow(net, route.legs.first(), minute, 2)!!, listOf("25 min ride", "₹60", "change at Majestic"))
                }
            }
        }
        compose.waitForIdle()
        val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(image)) }
        System.getenv("SCREENSHOT_DIR")?.let { dir -> File(dir, "metro-board.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        assertTrue((0 until image.width step 20).flatMap { x -> (0 until image.height step 20).map { image.getPixel(x, it) } }.distinct().size > 5)
    }
}
