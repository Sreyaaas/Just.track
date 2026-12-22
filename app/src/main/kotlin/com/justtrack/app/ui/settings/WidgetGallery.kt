package com.justtrack.app.ui.settings

import android.annotation.SuppressLint
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.justtrack.app.diagnostics.AppLog
import com.justtrack.app.widget.WidgetCatalog

/** All of them, top one first. What was drawn before shows at once; [redrawOn] is anything that changes how they look. */
@Composable
internal fun WidgetPreviews(redrawOn: Any?, width: Dp, under: @Composable (WidgetCatalog) -> Unit = {}) {
    val context = LocalContext.current
    val drawn = remember { mutableStateMapOf<WidgetCatalog, RemoteViews>() }
    LaunchedEffect(redrawOn, width) {
        WidgetCatalog.drawAll(context, width) { entry, views -> if (views != null) drawn[entry] = views }
    }
    WidgetCatalog.shown.forEach { entry ->
        val size = entry.sizeIn(width)
        Column {
            WidgetPreview(entry, drawn[entry] ?: remember(entry, size) { entry.lastDrawn(context, size) }, size)
            under(entry)
        }
    }
}

/**
 * One widget as it will look on the home screen, drawn by the same code and with the same numbers.
 * [views] is null until it's drawn.
 */
@Composable
private fun WidgetPreview(entry: WidgetCatalog, views: RemoteViews?, size: DpSize) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.bodyLarge)
                Text("${entry.about} · ${entry.cells}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (remember { canPlaceWidgets(context) }) TextButton(onClick = { place(context, entry) }) { Text("Add") }
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clearAndSetSemantics { contentDescription = "${entry.title} widget preview" },
        ) {
            // A new view for each drawing: one filled in after it was placed could stay empty.
            views?.let { drawn ->
                key(drawn) { AndroidView(factory = { UntouchableFrame(it, drawn) }, modifier = Modifier.fillMaxSize()) }
            }
        }
    }
}

internal fun canPlaceWidgets(context: Context): Boolean =
    runCatching { AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported }.getOrDefault(false)

private fun place(context: Context, entry: WidgetCatalog) {
    AppLog.i("Do", "Asked to add the ${entry.name} widget")
    runCatching {
        AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, entry.receiver.java), null, null)
    }
}

/** The preview is only a picture: touches go through, so the page still scrolls and nothing opens. */
@SuppressLint("ViewConstructor")
internal class UntouchableFrame(context: Context, views: RemoteViews) : FrameLayout(context) {
    init {
        runCatching { addView(views.apply(context, this)) }
            .onFailure { AppLog.i("Widget", "Couldn't draw a preview on screen: ${it.javaClass.simpleName}") }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean = false
}
