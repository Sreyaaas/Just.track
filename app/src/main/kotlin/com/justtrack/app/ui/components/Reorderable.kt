package com.justtrack.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/**
 * A short list you can put in your own order: hold the handle on a row and drag it, and the others step
 * out of its way. [onOrder] gets the new order when the row is let go.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    onOrder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    onPickUp: () -> Unit = {},
    row: @Composable (item: T, handle: Modifier, lifted: Boolean) -> Unit,
) {
    var order by remember { mutableStateOf(items) }
    var dragging by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    if (dragging == null && order.map(keyOf) != items.map(keyOf)) order = items
    val latestOrder by rememberUpdatedState(onOrder)
    val pickUp by rememberUpdatedState(onPickUp)

    Column(modifier) {
        order.forEach { item ->
            val k = keyOf(item)
            key(k) {
                val lifted = dragging == k
                val scale by animateFloatAsState(if (lifted) 1.03f else 1f, label = "lift")
                val handle = Modifier.pointerInput(k) {
                    detectDragGestures(
                        onDragStart = { dragging = k; offset = 0f; pickUp() },
                        onDragEnd = { dragging = null; offset = 0f; latestOrder(order) },
                        onDragCancel = { dragging = null; offset = 0f; latestOrder(order) },
                    ) { change, drag ->
                        change.consume()
                        offset += drag.y
                        val i = order.indexOfFirst { keyOf(it) == k }
                        if (i < 0) return@detectDragGestures
                        val next = order.getOrNull(i + 1)
                        val prev = order.getOrNull(i - 1)
                        if (next != null) {
                            val h = (heights[keyOf(next)] ?: 0).toFloat()
                            if (h > 0f && offset > h / 2f) {
                                order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                                offset -= h
                            }
                        }
                        if (prev != null) {
                            val h = (heights[keyOf(prev)] ?: 0).toFloat()
                            if (h > 0f && offset < -h / 2f) {
                                order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                                offset += h
                            }
                        }
                    }
                }
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .onSizeChanged { heights[k] = it.height }
                        .zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer {
                            if (lifted) {
                                translationY = offset
                                scaleX = scale
                                scaleY = scale
                                shadowElevation = 12f
                            }
                        },
                ) {
                    row(item, handle, lifted)
                }
            }
        }
    }
}

/** The grip to drag a row by. */
@Composable
fun DragGrip(handle: Modifier) {
    Icon(
        Icons.Rounded.DragHandle,
        contentDescription = "Drag to reorder",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = handle.size(40.dp).padding(8.dp),
    )
}
