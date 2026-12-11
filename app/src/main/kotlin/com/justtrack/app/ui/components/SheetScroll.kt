package com.justtrack.app.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/**
 * Scrolls what's inside a bottom sheet. A plain verticalScroll hands whatever speed is left at either end to the
 * sheet, which then bounces up and down. Here the sheet only moves when it's pulled down from the top.
 */
@Composable
fun Modifier.sheetScroll(state: ScrollState = rememberScrollState()): Modifier {
    val keep = remember(state) {
        object : NestedScrollConnection {
            private var startedInside = false

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (available.y < 0f) Offset(0f, available.y) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                startedInside = state.value > 0
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                if (available.y < 0f || startedInside) Velocity(0f, available.y) else Velocity.Zero
        }
    }
    return nestedScroll(keep).verticalScroll(state)
}
