package com.justtrack.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Pull it down to put it away, like a sheet: once its list is at the top, a downward drag moves the whole
 * thing with the finger and fades it. Let go past a quarter of its height, or flick, and it slides off and
 * [onClose] runs; otherwise it springs back. Drags on parts that don't scroll (a header) work the same.
 */
@Composable
fun Modifier.pullDownToClose(onClose: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val close by rememberUpdatedState(onClose)
    var offset by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableFloatStateOf(0f) }
    var settle by remember { mutableStateOf<Job?>(null) }
    var closing by remember { mutableStateOf(false) }
    val flingPx = with(density) { 900.dp.toPx() }

    fun pull(delta: Float): Float {
        if (closing) return 0f
        settle?.cancel()
        val next = (offset + delta).coerceAtLeast(0f)
        val used = next - offset
        offset = next
        return used
    }

    fun release(velocity: Float) {
        val from = offset
        if (from <= 0f || closing) return
        val away = from > height * 0.25f || velocity > flingPx
        settle = scope.launch {
            if (away) {
                closing = true
                animate(from, maxOf(height, from), initialVelocity = velocity, animationSpec = tween(190, easing = FastOutSlowInEasing)) { v, _ -> offset = v }
                close()
            } else {
                animate(from, 0f, initialVelocity = velocity, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) { v, _ -> offset = v }
            }
        }
    }

    val connection = remember {
        object : NestedScrollConnection {
            // Pulled down and now pushing back up: bring it back up before the list scrolls.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (offset > 0f && available.y < 0f && source == NestedScrollSource.UserInput) Offset(0f, pull(available.y)) else Offset.Zero

            // The list is at its top and the finger keeps going down: the whole thing follows.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (available.y > 0f && source == NestedScrollSource.UserInput) Offset(0f, pull(available.y)) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset <= 0f) return Velocity.Zero
                release(available.y)
                return available
            }
        }
    }

    return this
        .onSizeChanged { height = it.height.toFloat() }
        .graphicsLayer {
            translationY = offset
            if (offset > 0f && height > 0f) alpha = 1f - 0.75f * (offset / height).coerceIn(0f, 1f)
        }
        .nestedScroll(connection)
        .draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { pull(it) },
            onDragStopped = { release(it) },
        )
}
