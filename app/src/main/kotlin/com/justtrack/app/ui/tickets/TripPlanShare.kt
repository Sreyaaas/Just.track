package com.justtrack.app.ui.tickets

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.justtrack.app.R
import com.justtrack.app.domain.Tickets
import com.justtrack.app.domain.TripTimeline
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The trip's day-by-day plan for people who don't have the app: times, what leaves, lands and checks in, and seats.
 * Booking IDs and QR codes stay on this phone.
 */
internal object TripPlanShare {
    private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
    private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())

    private fun day(d: Long, year: Int): String = LocalDate.ofEpochDay(d).let { if (it.year == year) it.format(dayFmt) else it.format(dayYearFmt) }

    private fun year(days: List<TripTimeline.Day>) = days.firstOrNull()?.let { LocalDate.ofEpochDay(it.day).year } ?: LocalDate.now().year

    fun text(trip: String?, days: List<TripTimeline.Day>): String = buildString {
        val y = year(days)
        append("🗓️ ").append(trip?.takeIf { it.isNotBlank() } ?: "Trip plan").append('\n')
        days.forEach { d ->
            append('\n').append('*').append(day(d.day, y)).append("*\n")
            d.items.forEach { i ->
                append(i.minute?.let { Tickets.time(it) } ?: "—").append("  ").append(i.title)
                if (i.detail.isNotBlank()) append(" (").append(i.detail).append(')')
                append('\n')
            }
        }
    }.trimEnd()

    fun image(context: Context, trip: String?, days: List<TripTimeline.Day>): Bitmap {
        val w = 1080
        val rows = days.sumOf { d -> d.items.sumOf { if (it.detail.isBlank()) 84 else 118 } + 100 }
        val h = 230 + rows + 130
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val ink = 0xFF0B4436.toInt()
        val soft = 0xFF4F6F64.toInt()
        c.drawColor(0xFFF2FAF6.toInt())
        val face = runCatching { ResourcesCompat.getFont(context, R.font.google_sans) }.getOrNull() ?: Typeface.DEFAULT
        val bold = Typeface.create(face, Typeface.BOLD)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun text(s: String, x: Float, y: Float, size: Float, color: Int, b: Boolean = false, room: Float = w - x - 60f) {
            p.textSize = size; p.color = color; p.typeface = if (b) bold else face
            c.drawText(TextUtils.ellipsize(s, p, room, TextUtils.TruncateAt.END).toString(), x, y, p)
        }
        text(trip?.takeIf { it.isNotBlank() } ?: "Trip plan", 70f, 130f, 64f, ink, b = true)
        val first = days.firstOrNull()?.day
        val last = days.lastOrNull()?.day
        val y0 = year(days)
        if (first != null && last != null) text(if (first == last) day(first, y0) else "${day(first, y0)} – ${day(last, y0)}", 70f, 190f, 36f, soft)
        var y = 230f
        days.forEach { d ->
            y += 70f
            text(day(d.day, y0), 70f, y, 40f, 0xFF2FB795.toInt(), b = true)
            y += 30f
            d.items.forEach { i ->
                val tall = i.detail.isNotBlank()
                p.color = 0xFFFFFFFF.toInt()
                c.drawRoundRect(RectF(60f, y, w - 60f, y + (if (tall) 104f else 70f)), 28f, 28f, p)
                text(i.minute?.let { Tickets.time(it) } ?: "", 95f, y + 48f, 36f, soft, room = 150f)
                text(i.title, 260f, y + 48f, 38f, ink, b = true)
                if (tall) text(i.detail, 260f, y + 90f, 30f, soft)
                y += if (tall) 118f else 84f
            }
        }
        text("Made with just.track", 70f, h - 60f, 30f, soft)
        return bmp
    }

    fun share(context: Context, trip: String?, days: List<TripTimeline.Day>, asImage: Boolean) {
        val body = text(trip, days)
        val send = Intent(Intent.ACTION_SEND)
        if (asImage) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "trip-plan.png")
            file.outputStream().use { image(context, trip, days).compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            send.type = "image/png"
            send.putExtra(Intent.EXTRA_STREAM, uri)
            send.clipData = ClipData.newRawUri(null, uri)
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else {
            send.type = "text/plain"
            send.putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            context.startActivity(Intent.createChooser(send, "Share the plan"))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app here can share it", Toast.LENGTH_SHORT).show()
        }
    }
}
