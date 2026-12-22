package com.justtrack.app.ui.sideincome

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.justtrack.app.data.local.PaymentStore
import com.justtrack.app.domain.MoneyFormat
import com.justtrack.app.domain.SideJob
import com.justtrack.app.domain.about
import com.justtrack.app.ui.sections.dayText
import com.justtrack.app.ui.sections.today
import java.io.File

/** One A4 page with the job, what's been paid and what's left, made on the phone. */
internal object InvoicePdf {
    private const val LEFT = 56f
    private const val RIGHT = 539f

    fun send(context: Context, job: SideJob) {
        val file = runCatching { write(context, job) }.getOrNull()
            ?: return Toast.makeText(context, "Couldn't make the invoice", Toast.LENGTH_SHORT).show()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        runCatching { context.startActivity(Intent.createChooser(send, "Send invoice")) }
    }

    internal fun write(context: Context, job: SideJob): File {
        val code = job.job.currency
        fun money(minor: Long) = MoneyFormat.format(minor, code)
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val c = page.canvas
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun text(s: String, x: Float, y: Float, size: Float, bold: Boolean = false, right: Boolean = false, color: Int = Color.rgb(20, 33, 28)) {
            p.textSize = size; p.color = color; p.textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
            p.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            c.drawText(s, x, y, p)
        }
        fun rule(y: Float) { p.color = Color.rgb(205, 214, 209); c.drawRect(LEFT, y, RIGHT, y + 1f, p) }
        fun para(s: String, y: Float, width: Int): Float {
            p.textSize = 12f; p.color = Color.rgb(20, 33, 28); p.textAlign = Paint.Align.LEFT; p.typeface = Typeface.SANS_SERIF
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, p, width).setMaxLines(8).build()
            c.save(); c.translate(LEFT, y); layout.draw(c); c.restore()
            return y + layout.height
        }
        val grey = Color.rgb(92, 106, 99)
        val from = PaymentStore.selfName(context).orEmpty()
        text("Invoice", LEFT, 92f, 34f, bold = true)
        text("No. ${job.job.id}", RIGHT, 78f, 12f, right = true, color = grey)
        text(dayText(today()), RIGHT, 96f, 12f, right = true, color = grey)
        if (from.isNotBlank()) { text("From", LEFT, 146f, 11f, color = grey); text(from.take(40), LEFT, 164f, 15f, bold = true) }
        text("To", 300f, 146f, 11f, color = grey); text(job.job.client.take(32), 300f, 164f, 15f, bold = true)
        rule(196f)
        val end = para(job.job.work.ifBlank { "Work done" }, 214f, 330)
        text(money(job.job.amountMinor), RIGHT, 226f, 12f, right = true)
        var y = maxOf(end, 232f) + 16f
        rule(y); y += 26f
        fun line(label: String, value: String) { text(label, 300f, y, 12f, color = grey); text(value, RIGHT, y, 12f, right = true); y += 22f }
        line("Total", money(job.job.amountMinor))
        if (job.paidMinor > 0L) line("Paid", "-" + money(job.paidMinor))
        job.job.about.tdsMinor.takeIf { it > 0L }?.let { line("Tax held back (TDS)", "-" + money(it)) }
        y += 14f
        text(if (job.leftMinor > 0L) "To pay" else "Paid in full", 300f, y, 15f, bold = true)
        text(money(job.leftMinor), RIGHT, y, 20f, bold = true, right = true)
        if (job.leftMinor > 0L) {
            job.job.dueEpochDay?.let { y += 22f; text("Due ${dayText(it)}", RIGHT, y, 12f, right = true, color = grey) }
            PaymentStore.handle(context)?.let { text("Pay to", LEFT, y + 50f, 11f, color = grey); text(it, LEFT, y + 68f, 15f, bold = true) }
        }
        pdf.finishPage(page)
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val name = job.job.client.filter { it.isLetterOrDigit() || it == ' ' }.trim().take(30).ifBlank { "client" }
        return File(dir, "Invoice $name ${job.job.id}.pdf").also { f -> f.outputStream().use(pdf::writeTo); pdf.close() }
    }
}
