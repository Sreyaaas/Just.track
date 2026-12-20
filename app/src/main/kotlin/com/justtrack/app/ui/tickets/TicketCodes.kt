package com.justtrack.app.ui.tickets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import java.io.File

/** Barcodes and QR codes on a ticket: found on the phone (ZXing, no network), and drawn again to show at the gate. */
object TicketCodes {
    private val formats = listOf(BarcodeFormat.QR_CODE, BarcodeFormat.PDF_417, BarcodeFormat.AZTEC, BarcodeFormat.DATA_MATRIX)

    /** Every code on [picture], as (text, format), biggest picture parts first. */
    fun find(picture: Bitmap): List<Pair<String, String>> {
        val bmp = shrink(picture)
        val pixels = IntArray(bmp.width * bmp.height).also { bmp.getPixels(it, 0, bmp.width, 0, 0, bmp.width, bmp.height) }
        val source = RGBLuminanceSource(bmp.width, bmp.height, pixels)
        val hints = mapOf(DecodeHintType.POSSIBLE_FORMATS to formats, DecodeHintType.TRY_HARDER to true)
        val reader = GenericMultipleBarcodeReader(MultiFormatReader())
        val found = runCatching { reader.decodeMultiple(BinaryBitmap(HybridBinarizer(source)), hints).toList() }.getOrDefault(emptyList())
            .ifEmpty { runCatching { reader.decodeMultiple(BinaryBitmap(HybridBinarizer(source.invert())), hints).toList() }.getOrDefault(emptyList()) }
        return found.mapNotNull { r -> r.text?.trim()?.takeIf { it.isNotEmpty() }?.let { it to r.barcodeFormat.name } }.distinctBy { it.first }
    }

    private fun shrink(b: Bitmap): Bitmap {
        val most = 2400
        val big = maxOf(b.width, b.height)
        if (big <= most) return b
        val f = most.toFloat() / big
        return Bitmap.createScaledBitmap(b, (b.width * f).toInt(), (b.height * f).toInt(), true)
    }

    /** The code drawn again, black on white, [width] wide. Null if it can't be drawn. */
    fun draw(text: String, format: String, width: Int): Bitmap? = runCatching {
        val f = BarcodeFormat.valueOf(format)
        val height = if (f == BarcodeFormat.PDF_417) width / 3 else width
        val matrix = MultiFormatWriter().encode(text, f, width, height, mapOf(EncodeHintType.MARGIN to 2, EncodeHintType.CHARACTER_SET to "UTF-8"))
        val pixels = IntArray(matrix.width * matrix.height) { i -> if (matrix.get(i % matrix.width, i / matrix.width)) Color.BLACK else Color.WHITE }
        Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
    }.getOrNull()
}

/** The screenshot or PDF each ticket came from, kept in the app's own folder so the real ticket is always at hand. */
object TicketFiles {
    private fun dir(context: Context) = File(context.filesDir, "tickets").apply { mkdirs() }

    fun file(context: Context, name: String): File? = name.takeIf { it.isNotBlank() }?.let { File(dir(context), it) }?.takeIf { it.exists() }

    /** Copies [uri] in for ticket [id]; the name to keep on the ticket, or null if it couldn't be read. */
    fun keep(context: Context, uri: Uri, id: Long, pdf: Boolean): String? = runCatching {
        val name = "$id." + if (pdf) "pdf" else "img"
        val out = File(dir(context), name)
        context.contentResolver.openInputStream(uri)?.use { input -> out.outputStream().use { input.copyTo(it) } } ?: return null
        name
    }.getOrNull()

    fun delete(context: Context, name: String) {
        file(context, name)?.delete()
    }
}
