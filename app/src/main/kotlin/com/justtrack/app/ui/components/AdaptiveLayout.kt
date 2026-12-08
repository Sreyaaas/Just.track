package com.justtrack.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The shape of the app's window in dp, read from the current configuration, so it follows
 * rotation, split screen, freeform windows and foldables opening or closing.
 *
 * Breakpoints follow Material's window size classes (compact < 600 ≤ medium < 840 ≤ expanded).
 */
@Immutable
data class WindowLayout(val widthDp: Int, val heightDp: Int) {

    val isCompactWidth: Boolean get() = widthDp < 600
    val isExpandedWidth: Boolean get() = widthDp >= 840

    /** A phone on its side: too short for the top bar, the chart and the bottom buttons stacked. */
    val isShort: Boolean get() = heightDp < 480

    /** Wide enough to show two panes side by side (landscape, tablets, open foldables). */
    val twoPane: Boolean get() = widthDp >= 600 && (widthDp >= heightDp || widthDp >= 840)

    /** Width of the side pane in a two-pane layout. */
    val sidePaneWidthDp: Int get() = (widthDp * 0.38f).toInt().coerceIn(300, 420)

    /** The entry screen puts the keypad beside the form instead of under it. */
    val entrySideBySide: Boolean get() = widthDp >= 600 && widthDp > heightDp

    companion object {
        /** Longest comfortable line for reading pages (settings, lists) on wide screens. */
        val READABLE_MAX_WIDTH: Dp = 760.dp
    }
}

val LocalWindowLayout = staticCompositionLocalOf { WindowLayout(widthDp = 400, heightDp = 800) }

/**
 * Centres a page and limits its width on wide screens; on phones it fills the screen as before.
 * The area outside keeps the page background, so it reads as one surface.
 */
@Composable
fun ReadableWidthPage(
    maxWidth: Dp = WindowLayout.READABLE_MAX_WIDTH,
    content: @Composable () -> Unit,
) {
    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = maxWidth)
                .fillMaxWidth(),
        ) {
            content()
        }
    }
}
