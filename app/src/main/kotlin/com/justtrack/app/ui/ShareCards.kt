package com.justtrack.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.justtrack.app.R
import java.io.File

/**
 * The pictures the app shares: a ticket as a pass, a film or book as a poster card. Drawn on a plain canvas,
 * so they look the same on every phone and in every chat.
 */
internal object ShareCards {
    const val W = 1080

    /** A little drawing kit over one canvas: fonts, wrapping text, rounded boxes. */
    class Pen(context: Context, val c: Canvas) {
        val face: Typeface = runCatching { ResourcesCompat.getFont(context, R.font.google_sans) }.getOrNull() ?: Typeface.DEFAULT
        val bold: Typeface = Typeface.create(face, Typeface.BOLD)
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)

        fun text(s: String, x: Float, y: Float, size: Float, color: Int, b: Boolean = false, room: Float = W - x - 70f, align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f) {
            p.textSize = size; p.color = color; p.typeface = if (b) bold else face; p.textAlign = align; p.letterSpacing = spacing
            c.drawText(TextUtils.ellipsize(s, p, room, TextUtils.TruncateAt.END).toString(), x, y, p)
            p.textAlign = Paint.Align.LEFT; p.letterSpacing = 0f
        }

        /** Shrinks [s] until it fits [room], down to 60% of [size]. */
        fun fit(s: String, x: Float, y: Float, size: Float, color: Int, room: Float, align: Paint.Align = Paint.Align.LEFT) {
            p.typeface = bold; p.textSize = size
            while (p.measureText(s) > room && p.textSize > size * 0.6f) p.textSize -= 2f
            text(s, x, y, p.textSize, color, b = true, room = room, align = align)
        }

        /** Wraps [s] in [width], at most [lines] lines; returns the height used. */
        fun para(s: String, x: Float, y: Float, size: Float, color: Int, width: Int, lines: Int, b: Boolean = false): Float {
            p.textSize = size; p.color = color; p.typeface = if (b) bold else face
            val layout = StaticLayout.Builder.obtain(s, 0, s.length, p, width).setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, 1.1f).build()
            c.save(); c.translate(x, y); layout.draw(c); c.restore()
            return layout.height.toFloat()
        }

        fun height(s: String, size: Float, width: Int, lines: Int, b: Boolean = false): Float {
            p.textSize = size; p.typeface = if (b) bold else face
            return StaticLayout.Builder.obtain(s, 0, s.length, p, width).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, 1.1f).build().height.toFloat()
        }

        fun box(r: RectF, radius: Float, color: Int) {
            val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            c.drawRoundRect(r, radius, radius, f)
        }

        fun gradient(r: RectF, radius: Float, from: Int, to: Int) {
            val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(r.left, r.top, r.right, r.bottom, from, to, Shader.TileMode.CLAMP) }
            c.drawRoundRect(r, radius, radius, f)
        }

        fun drawable(context: Context, res: Int, r: RectF, tint: Int? = null) {
            val d = ContextCompat.getDrawable(context, res)?.mutate() ?: return
            if (tint != null) d.setTint(tint)
            d.setBounds(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
            d.draw(c)
        }

        /** The app's mark and name, small, at the foot of a card. */
        fun signature(context: Context, cx: Float, y: Float, color: Int) {
            val name = "just.track"
            p.textSize = 30f; p.typeface = bold
            val half = (p.measureText(name) + 44f) / 2
            com.justtrack.app.ui.insights.drawIcon(context, c, cx - half + 18f, y - 11f, 40f)
            text(name, cx - half + 44f, y, 30f, color, b = true)
        }

        /** A ticket's tear line: notches cut from both edges and a dashed line between. */
        fun tear(left: Float, right: Float, y: Float, bg: Int, line: Int) {
            box(RectF(left - 26f, y - 26f, left + 26f, y + 26f), 26f, bg)
            box(RectF(right - 26f, y - 26f, right + 26f, y + 26f), 26f, bg)
            val dash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = line; strokeWidth = 4f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 14f), 0f); style = Paint.Style.STROKE }
            c.drawPath(Path().apply { moveTo(left + 44f, y); lineTo(right - 44f, y) }, dash)
        }
    }

    fun share(context: Context, picture: Bitmap, name: String, caption: String? = null, title: String = "Share", pkg: String? = null) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "$name.png")
        file.outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!caption.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (pkg != null && runCatching { context.startActivity(Intent(send).setPackage(pkg)) }.isSuccess) return
        try {
            context.startActivity(Intent.createChooser(send, title))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app here can share it", Toast.LENGTH_SHORT).show()
        }
    }
}
