package com.justtrack.app.ui

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import com.justtrack.app.ui.home.opensMenuNearEdge
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EdgeMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a swipe near the left edge opens the menu, and other swipes stay with the page`() {
        var opened = 0
        var dragged = 0f
        compose.setContent {
            Box(Modifier.fillMaxSize().opensMenuNearEdge(true) { opened++ }) {
                Box(Modifier.fillMaxSize().draggable(rememberDraggableState { dragged += it }, Orientation.Horizontal))
            }
        }
        fun swipe(fromDp: Float, toDp: Float, down: Float = 0f) = compose.onRoot().performTouchInput { swipe(Offset(fromDp * density, 200f), Offset(toDp * density, 200f + down * density), 150) }
        swipe(45f, 200f)
        compose.runOnIdle { assertEquals(1, opened); assertEquals(0f, dragged, 0.01f) }
        swipe(45f, 50f, down = 150f)
        swipe(60f, 5f)
        compose.runOnIdle { assertEquals(1, opened); dragged = 0f }
        swipe(120f, 260f)
        compose.runOnIdle { assertEquals(1, opened); assert(dragged > 0f) }
    }
}
