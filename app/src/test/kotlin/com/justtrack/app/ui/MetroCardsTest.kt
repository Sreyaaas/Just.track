package com.justtrack.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.justtrack.app.data.local.CardEntity
import com.justtrack.app.data.local.CardKind
import com.justtrack.app.domain.MetroDesign
import com.justtrack.app.ui.cards.MetroFace
import com.justtrack.app.ui.cards.look
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
@Config(qualifiers = "w1240dp-h1200dp-xhdpi")
class MetroCardsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a card is drawn as its own metro`() {
        fun of(name: String, design: String = "", kind: CardKind = CardKind.METRO) = MetroDesign.of(CardEntity(name = name, kind = kind, design = design))
        assertEquals(MetroDesign.BHARAT_YATRA, of("My Bharat Yatra card"))
        assertEquals(MetroDesign.NAMMA, of("Namma Metro"))
        assertEquals(MetroDesign.DELHI, of("DMRC"))
        assertEquals(MetroDesign.PLAIN, of("Metro card"))
        assertEquals(MetroDesign.KOCHI, of("Namma Metro", "KOCHI"))
        assertNull(of("Namma Metro", kind = CardKind.WALLET))
    }

    @Test
    fun `the name and balance can be read on every card`() {
        fun light(c: Float) = if (c <= 0.04045f) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        MetroDesign.entries.forEach { design ->
            val (sky, ink) = listOf(design.look.sky, design.look.ink).map { 0.2126 * light(it.red) + 0.7152 * light(it.green) + 0.0722 * light(it.blue) }
            assertTrue("$design", (sky + 0.05) / (ink + 0.05) >= 7)
        }
    }

    @Test
    fun `every card draws`() {
        lateinit var view: android.view.View
        compose.setContent {
            view = LocalView.current
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MetroDesign.entries.chunked(4).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { MetroFace(it, it.label, "₹1,227", Modifier.weight(1f)) }
                        repeat(4 - row.size) { androidx.compose.foundation.layout.Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        compose.waitForIdle()
        val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(image)) }
        System.getenv("SCREENSHOT_DIR")?.let { dir -> File(dir, "metro-cards.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        assertTrue((0 until image.width step 20).flatMap { x -> (0 until image.height step 20).map { image.getPixel(x, it) } }.distinct().size > 10)
    }
}
