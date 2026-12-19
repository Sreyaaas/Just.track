package com.justtrack.app.ui.watchlist

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.asAndroidBitmap
import com.justtrack.app.data.local.WatchItemEntity
import com.justtrack.app.data.local.WatchKind
import com.justtrack.app.ui.ShareCards

/** A film, show, book or game as a poster card for a chat: the poster, the name, where it's on, and your stars. */
internal object WatchPicture {
    private fun emoji(k: WatchKind) = when (k) { WatchKind.MOVIE -> "🎬"; WatchKind.SERIES -> "📺"; WatchKind.BOOK -> "📚"; WatchKind.GAME -> "🎮" }

    /** The poster's own colour, darkened, so the card around it matches. */
    private fun tone(b: Bitmap?): Int {
        if (b == null) return 0xFF2A1B4A.toInt()
        val px = Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0)
        val hsv = FloatArray(3).also { Color.colorToHSV(px, it) }
        hsv[1] = (hsv[1] * 0.9f).coerceAtMost(0.7f); hsv[2] = 0.28f
        return Color.HSVToColor(hsv)
    }

    fun draw(context: Context, item: WatchItemEntity): Bitmap {
        val poster = Posters.load(context, Posters.key(item), 1100)?.asAndroidBitmap()
        val probe = ShareCards.Pen(context, Canvas(Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)))
        val w = ShareCards.W
        val artW = 700f
        val artH = poster?.let { (artW * it.height / it.width).coerceIn(500f, 1050f) } ?: artW
        val titleH = probe.height(item.title, 68f, w - 160, 3, b = true)
        val h = (110f + artH + 70f + titleH + 70f + (if (item.rating > 0) 100f else 0f) + 170f).toInt()

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val pen = ShareCards.Pen(context, c)
        val base = tone(poster)
        pen.gradient(RectF(0f, 0f, w.toFloat(), h.toFloat()), 0f, base, 0xFF0B0B10.toInt())

        val art = RectF((w - artW) / 2, 110f, (w + artW) / 2, 110f + artH)
        // A soft shadow under the poster.
        pen.box(RectF(art.left + 10f, art.top + 24f, art.right - 10f, art.bottom + 24f), 40f, 0x55000000)
        if (poster != null) {
            val scale = maxOf(art.width() / poster.width, art.height() / poster.height)
            val m = Matrix().apply {
                setScale(scale, scale)
                postTranslate(art.left + (art.width() - poster.width * scale) / 2, art.top + (art.height() - poster.height * scale) / 2)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(poster, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) } }
            c.drawRoundRect(art, 40f, 40f, paint)
        } else {
            pen.gradient(art, 40f, 0xFF6D4AFF.toInt(), 0xFFE5488A.toInt())
            pen.text(emoji(item.kind), w / 2f, art.centerY() + 90f, 260f, 0xFFFFFFFF.toInt(), align = Paint.Align.CENTER)
        }

        var y = art.bottom + 90f
        val white = 0xFFFFFFFF.toInt()
        val soft = 0xB3FFFFFF.toInt()
        // Centred title, wrapped.
        probe.p.textSize = 68f
        c.save(); c.translate(80f, y - 10f)
        android.text.StaticLayout.Builder.obtain(item.title, 0, item.title.length, android.text.TextPaint(pen.p).apply { textSize = 68f; typeface = pen.bold; color = white }, w - 160)
            .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).setMaxLines(3).setEllipsize(android.text.TextUtils.TruncateAt.END).setLineSpacing(0f, 1.05f).build().draw(c)
        c.restore()
        y += titleH + 40f
        val sub = listOfNotNull(
            item.kind.label,
            item.whereTo.takeIf { it.isNotBlank() }?.let { if (item.kind == WatchKind.BOOK) it else "On $it" },
        ).joinToString("  ·  ")
        pen.text(sub, w / 2f, y, 36f, soft, b = true, room = w - 160f, align = Paint.Align.CENTER)
        if (item.rating > 0) {
            y += 95f
            val stars = "★".repeat(item.rating.coerceIn(1, 5)) + "☆".repeat(5 - item.rating.coerceIn(1, 5))
            pen.text(stars, w / 2f, y, 64f, 0xFFFFC83D.toInt(), align = Paint.Align.CENTER, spacing = 0.15f)
        }
        // A pill at the foot.
        val pill = RectF(w / 2f - 230f, h - 120f, w / 2f + 230f, h - 50f)
        pen.box(pill, 35f, 0x26FFFFFF)
        pen.text("Recommended on just.track", w / 2f, pill.centerY() + 11f, 30f, soft, b = true, align = Paint.Align.CENTER)
        return bmp
    }
}
