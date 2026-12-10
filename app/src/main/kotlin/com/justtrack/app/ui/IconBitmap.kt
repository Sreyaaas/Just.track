package com.justtrack.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath

/** Draws one of the app's icons outside a Compose screen, for widgets and the share sheet. */
fun ImageVector.drawOn(canvas: Canvas, left: Float, top: Float, sizePx: Float, color: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    canvas.save()
    canvas.translate(left, top)
    canvas.scale(sizePx / viewportWidth, sizePx / viewportHeight)
    drawGroup(canvas, root, paint)
    canvas.restore()
}

fun ImageVector.toBitmap(sizePx: Int, color: Int = android.graphics.Color.WHITE): Bitmap =
    Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).also {
        drawOn(Canvas(it), 0f, 0f, sizePx.toFloat(), color)
    }

private fun drawGroup(canvas: Canvas, group: VectorGroup, paint: Paint) {
    canvas.save()
    canvas.translate(group.translationX + group.pivotX, group.translationY + group.pivotY)
    canvas.rotate(group.rotation)
    canvas.scale(group.scaleX, group.scaleY)
    canvas.translate(-group.pivotX, -group.pivotY)
    for (node in group) {
        when (node) {
            is VectorGroup -> drawGroup(canvas, node, paint)
            is VectorPath -> {
                val solid = paint.alpha
                paint.alpha = (solid * node.fillAlpha).toInt()
                val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
                path.fillType = if (node.pathFillType == androidx.compose.ui.graphics.PathFillType.EvenOdd) {
                    android.graphics.Path.FillType.EVEN_ODD
                } else {
                    android.graphics.Path.FillType.WINDING
                }
                canvas.drawPath(path, paint)
                paint.alpha = solid
            }
        }
    }
    canvas.restore()
}
