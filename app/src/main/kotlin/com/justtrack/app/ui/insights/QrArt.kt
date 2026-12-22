package com.justtrack.app.ui.insights

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.AdaptiveIconDrawable
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import com.justtrack.app.R

private const val INK = 0xFF0B4436.toInt()
private const val SOFT = 0xFF4F6F64.toInt()
private const val MINT = 0xFFC9F2E1.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/**
 * A QR code with round dots and the app's icon in the middle. It carries enough spare data (level H, about 30%)
 * that the icon, which hides about 5%, doesn't stop it scanning.
 */
internal fun qrBitmap(context: Context, content: String, sizePx: Int): Bitmap? = runCatching {
    val code = Encoder.encode(content, ErrorCorrectionLevel.H, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")).matrix
    val n = code.width
    val cell = sizePx / (n + 4f)
    val edge = cell * 2
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK }
    fun box(x: Float, y: Float, size: Float, round: Float, colour: Int) {
        paint.color = colour
        canvas.drawRoundRect(RectF(edge + x * cell, edge + y * cell, edge + (x + size) * cell, edge + (y + size) * cell), round * cell, round * cell, paint)
    }
    fun dark(x: Int, y: Int) = x in 0 until n && y in 0 until n && code.get(x, y).toInt() == 1
    for (y in 0 until n) for (x in 0 until n) {
        val corner = (x < 7 || x >= n - 7) && y < 7 || x < 7 && y >= n - 7
        if (corner || !dark(x, y)) continue
        box(x.toFloat(), y.toFloat(), 1f, 0.5f, INK)
        // Joins dots that touch, so a scanner sees solid lines.
        if (dark(x + 1, y)) canvas.drawRect(edge + (x + 0.5f) * cell, edge + y * cell, edge + (x + 1.5f) * cell, edge + (y + 1) * cell, paint)
        if (dark(x, y + 1)) canvas.drawRect(edge + x * cell, edge + (y + 0.5f) * cell, edge + (x + 1) * cell, edge + (y + 1.5f) * cell, paint)
    }
    listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (x, y) ->
        box(x.toFloat(), y.toFloat(), 7f, 2.1f, INK)
        box(x + 1f, y + 1f, 5f, 1.4f, WHITE)
        box(x + 2f, y + 2f, 3f, 1f, INK)
    }
    val badge = n * 0.22f
    val at = (n - badge) / 2
    box(at, at, badge, badge * 0.28f, WHITE)
    drawIcon(context, canvas, sizePx / 2f, sizePx / 2f, badge * cell * 0.82f)
    bitmap
}.getOrNull()

internal fun drawIcon(context: Context, canvas: Canvas, x: Float, y: Float, size: Float) {
    val icon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher) ?: return
    val half = size / 2
    canvas.save()
    canvas.clipPath(Path().apply { addRoundRect(RectF(x - half, y - half, x + half, y + half), size * 0.26f, size * 0.26f, Path.Direction.CW) })
    // An icon's layers are half as big again as the part that shows.
    val layers = if (icon is AdaptiveIconDrawable) listOfNotNull(icon.background, icon.foreground) else listOf(icon)
    val reach = if (icon is AdaptiveIconDrawable) half * 1.5f else half
    layers.forEach {
        it.setBounds((x - reach).toInt(), (y - reach).toInt(), (x + reach).toInt(), (y + reach).toInt())
        it.draw(canvas)
    }
    canvas.restore()
}

/** The QR with the amount and what it's for, so the picture makes sense on its own in a chat. Several [items] are listed with their amounts, so nobody has to ask "for what?". */
internal fun requestCard(context: Context, qr: Bitmap, amount: String, note: String, payTo: String, items: List<Pair<String, String>> = emptyList()): Bitmap {
    val width = 1000
    val hasNote = note.isNotBlank()
    val listed = if (items.size < 2) emptyList() else if (items.size <= 4) items else items.take(3) + ("${items.size - 3} more" to "")
    val panelTop = if (listed.isNotEmpty()) 250f + listed.size * 62f else if (hasNote) 290f else 230f
    val height = (panelTop + 960f).toInt()
    val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(card)
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawColor(MINT)

    // Confetti, kept clear of the words.
    val bits = listOf(0xFFF98168, 0xFFFBCB6B, 0xFF2FB795, 0xFFB58BE0, 0xFF6FB8EA).map { it.toInt() }
    listOf(70f to 80f, 165f to 165f, 60f to 225f, 235f to 50f, 925f to 85f, 835f to 170f, 940f to 225f, 770f to 48f).forEachIndexed { i, (x, y) ->
        paint.color = bits[i % bits.size]
        if (i % 3 == 0) {
            canvas.save()
            canvas.rotate(25f + i * 20f, x, y)
            canvas.drawRoundRect(RectF(x - 20f, y - 8f, x + 20f, y + 8f), 8f, 8f, paint)
            canvas.restore()
        } else {
            canvas.drawCircle(x, y, 11f + i % 2 * 4f, paint)
        }
    }

    val face = runCatching { ResourcesCompat.getFont(context, R.font.google_sans) }.getOrNull() ?: Typeface.DEFAULT
    paint.textAlign = Paint.Align.CENTER
    fun line(text: String, y: Float, size: Float, color: Int, room: Float, bold: Boolean = false) {
        paint.textSize = size
        paint.color = color
        paint.typeface = if (bold) Typeface.create(face, Typeface.BOLD) else face
        while (paint.measureText(text) > room && paint.textSize > size * 0.6f) paint.textSize -= 2f
        canvas.drawText(TextUtils.ellipsize(text, paint, room, TextUtils.TruncateAt.END).toString(), width / 2f, y, paint)
    }
    line(amount, 160f, 108f, INK, 560f, bold = true)
    if (listed.isEmpty()) { if (hasNote) line(note.trim(), 236f, 46f, SOFT, 640f) }
    listed.forEachIndexed { i, (what, cost) ->
        val y = 252f + i * 62f
        paint.textSize = 42f; paint.typeface = face; paint.color = INK
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText(cost, 890f, y, paint)
        val room = 760f - paint.measureText(cost)
        paint.textAlign = Paint.Align.LEFT; paint.color = SOFT
        canvas.drawText(TextUtils.ellipsize(what, paint, room, TextUtils.TruncateAt.END).toString(), 110f, y, paint)
        paint.textAlign = Paint.Align.CENTER
    }

    paint.color = WHITE
    canvas.drawRoundRect(RectF(90f, panelTop, 910f, panelTop + 840f), 56f, 56f, paint)
    canvas.drawBitmap(qr, null, RectF(140f, panelTop + 25f, 860f, panelTop + 745f), Paint(Paint.FILTER_BITMAP_FLAG))
    line(payTo, panelTop + 798f, 40f, INK, 740f)

    paint.textSize = 38f
    paint.typeface = Typeface.create(face, Typeface.BOLD)
    val name = "just.track"
    val half = paint.measureText(name) / 2
    val y = panelTop + 900f
    drawIcon(context, canvas, width / 2f - half - 8f, y, 50f)
    paint.color = INK
    canvas.drawText(name, width / 2f + 30f, y + 13f, paint)
    return card
}
