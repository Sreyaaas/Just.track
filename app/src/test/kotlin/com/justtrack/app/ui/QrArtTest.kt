package com.justtrack.app.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.justtrack.app.ui.insights.qrBitmap
import com.justtrack.app.ui.insights.requestCard
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QrArtTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** Reads the picture back the way another phone would, at [width] pixels across. */
    private fun scan(picture: Bitmap, width: Int): String {
        val small = Bitmap.createScaledBitmap(picture, width, picture.height * width / picture.width, true)
        val pixels = IntArray(small.width * small.height).also { small.getPixels(it, 0, small.width, 0, 0, small.width, small.height) }
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(small.width, small.height, pixels)))).text
    }

    @Test
    fun `the decorated code still scans`() {
        listOf(
            "upi://pay?pa=a@upi&pn=A&am=1.00&cu=INR",
            "upi://pay?pa=someone.name@okaxis&pn=Someone%20Name&am=1250.00&cu=INR&tn=Dinner%20and%202%20more",
            "upi://pay?pa=a.very.long.name.1234567890@okhdfcbank&pn=A%20Very%20Long%20Name%20Indeed&am=123456.78&cu=INR&tn=" + "Spiti%20trip%20".repeat(6),
        ).forEach { link ->
            val qr = qrBitmap(app, link, 720)!!
            listOf(720, 420, 300).forEach { assertEquals(link, scan(qr, it)) }
            val card = requestCard(app, qr, "₹1,250", "Dinner and 2 more", "someone.name@okaxis")
            listOf(1000, 600, 450).forEach { assertEquals(link, scan(card, it)) }
            val listed = requestCard(app, qr, "₹1,250", "", "someone.name@okaxis", listOf("Movie tickets" to "₹450", "A very long name for one dinner in the hills" to "₹620", "Cab" to "₹180", "Chai" to "₹20", "Snacks" to "₹30"))
            listOf(1000, 600, 450).forEach { assertEquals(link, scan(listed, it)) }
        }
    }

    @Test
    fun `draws the card`() {
        val card = requestCard(app, qrBitmap(app, "upi://pay?pa=someone.name@okaxis&pn=Someone&am=1250.00&cu=INR&tn=Dinner", 720)!!, "₹1,250", "Dinner and 2 more", "someone.name@okaxis")
        System.getenv("SCREENSHOT_DIR")?.let { dir -> File(dir, "qr-card.png").outputStream().use { card.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
