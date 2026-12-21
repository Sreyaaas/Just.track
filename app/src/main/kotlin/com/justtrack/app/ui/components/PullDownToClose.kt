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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A page that moves like a sheet: [offset] is how far down it sits (0 open, [height] gone). Pulled down from
 * its top it follows the finger and goes away or springs back; something outside it (a button below) can
 * also pull it up into view with [pullFromOutside] and let go with [releaseFromOutside].
 */
class PullSheet internal constructor(private val scope: CoroutineScope, private val flingPx: Float) {
    var offset by mutableFloatStateOf(0f)
    var height by mutableFloatStateOf(0f)
    /** True while a pull from outside is bringing it up, so it skips its usual way in. */
    var risingByHand by mutableStateOf(false)
        private set
    private var settle: Job? = null
    private var closing = false

    internal fun pull(delta: Float): Float {
        if (closing) return 0f
        settle?.cancel()
        val next = (offset + delta).coerceIn(0f, if (height > 0f) height else Float.MAX_VALUE)
        val used = next - offset
        offset = next
        return used
    }

    /** Let go: past a fifth of the way, or flicked, it goes; otherwise it springs back open. */
    internal fun release(velocity: Float, onClose: () -> Unit) {
        val from = offset
        if (from <= 0f || closing) return
        settle(away = from > height * 0.2f || velocity > flingPx, from, velocity, onClose)
    }

    private fun settle(away: Boolean, from: Float, velocity: Float, onClose: () -> Unit) {
        settle?.cancel()
        settle = scope.launch {
            if (away) {
                closing = true
                animate(from, maxOf(height, from), initialVelocity = velocity, animationSpec = tween(190, easing = FastOutSlowInEasing)) { v, _ -> offset = v }
                onClose()
                closing = false
                offset = 0f
            } else {
                animate(from, 0f, initialVelocity = velocity, animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) { v, _ -> offset = v }
            }
            risingByHand = false
        }
    }

    /**
     * A drag on something outside it. Up while it's closed: [onOpen] shows it at the bottom and it rises with
     * the finger. While it's open, the drag moves it either way.
     */
    fun pullFromOutside(delta: Float, isOpen: Boolean, onOpen: () -> Unit) {
        if (closing) return
        if (!isOpen) {
            if (delta >= 0f || height <= 0f) return
            settle?.cancel()
            risingByHand = true
            offset = height
            onOpen()
        }
        pull(delta)
    }

    /** Let go of a drag from outside: open if it came up a fifth of the way or was flicked up, else close. */
    fun releaseFromOutside(velocity: Float, isOpen: Boolean, onClose: () -> Unit) {
        if (!isOpen || closing) return
        val from = offset
        val wasRising = risingByHand
        val away = when {
            velocity < -flingPx -> false
            velocity > flingPx -> true
            wasRising -> from > height * 0.8f
            else -> from > height * 0.2f
        }
        if (from <= 0f && !away) { risingByHand = false; return }
        settle(away, from, velocity, onClose)
    }
}

@Composable
fun rememberPullSheet(): PullSheet {
    val scope = rememberCoroutineScope()
    val fling = with(LocalDensity.current) { 900.dp.toPx() }
    return remember { PullSheet(scope, fling) }
}

/**
 * Pull it down to put it away, like a sheet: once its list is at the top, a downward drag moves the whole
 * thing with the finger and fades it. Let go past a fifth of its height, or flick, and it slides off and
 * [onClose] runs; otherwise it springs back. Drags on parts that don't scroll (a header) work the same.
 */
@Composable
fun Modifier.pullDownToClose(sheet: PullSheet, onClose: () -> Unit): Modifier {
    val latestClose = androidx.compose.runtime.rememberUpdatedState(onClose)
    val connection = remember(sheet) {
        object : NestedScrollConnection {
            // Pulled down and now pushing back up: bring it back up before the list scrolls.
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (sheet.offset > 0f && available.y < 0f && source == NestedScrollSource.UserInput) Offset(0f, sheet.pull(available.y)) else Offset.Zero

            // The list is at its top and the finger keeps going down: the whole thing follows.
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (available.y > 0f && source == NestedScrollSource.UserInput) Offset(0f, sheet.pull(available.y)) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (sheet.offset <= 0f) return Velocity.Zero
                sheet.release(available.y) { latestClose.value() }
                return available
            }
        }
    }

    return this
        .onSizeChanged { sheet.height = it.height.toFloat() }
        .graphicsLayer {
            val o = sheet.offset
            translationY = o
            if (o > 0f && sheet.height > 0f) alpha = 1f - 0.75f * (o / sheet.height).coerceIn(0f, 1f)
        }
        .nestedScroll(connection)
        .draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { sheet.pull(it) },
            onDragStopped = { sheet.release(it) { latestClose.value() } },
        )
}
