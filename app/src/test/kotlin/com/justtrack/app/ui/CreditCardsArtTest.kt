package com.justtrack.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.justtrack.app.domain.CreditDesign
import com.justtrack.app.ui.cards.CreditFace
import com.justtrack.app.ui.cards.look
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
@Config(qualifiers = "w1440dp-h1600dp-xhdpi")
class CreditCardsArtTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a card is drawn as its own`() {
        mapOf(
            "HDFC Orange" to CreditDesign.SWIGGY_ORANGE,
            "Swiggy HDFC" to CreditDesign.SWIGGY_ORANGE,
            "Axis Bank Super Money" to CreditDesign.SUPERMONEY_AXIS,
            "Utkarsh Bank super.money" to CreditDesign.SUPERMONEY_UTKARSH,
            "Amazon Pay ICICI" to CreditDesign.ICICI_AMAZON,
            "Flipkart Axis" to CreditDesign.AXIS_FLIPKART,
            "SBI Cashback" to CreditDesign.SBI_CASHBACK,
            "Axis ACE" to CreditDesign.AXIS_ACE,
            "My card" to CreditDesign.PLAIN,
        ).forEach { (name, design) -> assertEquals(name, design, CreditDesign.fromName(name)) }
    }

    @Test
    fun `the name and amount can be read on every card`() {
        fun light(c: Float) = if (c <= 0.04045f) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
        CreditDesign.entries.forEach { design ->
            val (a, b) = listOf(design.look.from, design.look.ink).map { 0.2126 * light(it.red) + 0.7152 * light(it.green) + 0.0722 * light(it.blue) }.sortedDescending()
            assertTrue("$design ${(a + 0.05) / (b + 0.05)}", (a + 0.05) / (b + 0.05) >= 6)
        }
    }

    @Test
    fun `every card draws`() {
        lateinit var view: android.view.View
        compose.setContent {
            view = LocalView.current
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CreditDesign.entries.chunked(5).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { CreditFace(it, it.label, "Owed", "₹12,270", Modifier.weight(1f)) }
                        repeat(5 - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
        compose.waitForIdle()
        val image = android.graphics.Bitmap.createBitmap(view.width, view.height, android.graphics.Bitmap.Config.ARGB_8888)
        compose.runOnIdle { view.draw(android.graphics.Canvas(image)) }
        System.getenv("SCREENSHOT_DIR")?.let { dir -> File(dir, "credit-cards.png").outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
        assertTrue((0 until image.width step 20).flatMap { x -> (0 until image.height step 20).map { image.getPixel(x, it) } }.distinct().size > 10)
    }
}
