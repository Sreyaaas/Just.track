package com.justtrack.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.datastore.preferences.core.emptyPreferences
import androidx.glance.GlanceId
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.compose
import androidx.glance.appwidget.provideContent
import java.io.File

/** Puts a widget through the same steps a launcher does and returns the picture. */
internal suspend fun shotOf(widget: GlanceAppWidget, context: Context, size: DpSize): Bitmap {
    val views = widget.compose(context, size = size, state = emptyPreferences())
    val density = context.resources.displayMetrics.density
    val width = (size.width.value * density).toInt()
    val height = (size.height.value * density).toInt()
    val parent = FrameLayout(context)
    parent.addView(views.apply(context, parent))
    parent.measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
    )
    parent.layout(0, 0, width, height)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { parent.draw(Canvas(it)) }
}

internal fun Bitmap.saveTo(file: File) {
    file.parentFile?.mkdirs()
    file.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }
}

/** The widget with the picker's made-up data. */
internal class SampleOf<T : Any>(private val widget: LiveWidget<T>) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sample = widget.sample(context)
        provideContent { GlanceTheme { widget.Content(context, sample) } }
    }
}
