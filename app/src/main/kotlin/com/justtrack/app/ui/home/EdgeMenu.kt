package com.justtrack.app.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** How far in from the left a swipe can start and still open the menu. The very edge itself is Android's, for going back. */
private val REACH = 72.dp

/**
 * Opens the side menu on a swipe to the right that starts near the left edge. It looks before the rows and strips
 * under the finger do, since those would take a sideways swipe for themselves. Taps and scrolling are left alone.
 */
internal fun Modifier.opensMenuNearEdge(enabled: Boolean, onOpen: () -> Unit): Modifier = if (!enabled) this else pointerInput(onOpen) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.position.x > REACH.toPx()) return@awaitEachGesture
        var opened = false
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) { if (opened) change.consume(); break }
            val moved = change.position - down.position
            if (!opened) {
                // Going up, down or back to the left first, it's somebody else's.
                if (abs(moved.y) > viewConfiguration.touchSlop || moved.x < -viewConfiguration.touchSlop) break
                if (moved.x > viewConfiguration.touchSlop) { opened = true; onOpen() }
            }
            if (opened) change.consume()
        }
    }
}
