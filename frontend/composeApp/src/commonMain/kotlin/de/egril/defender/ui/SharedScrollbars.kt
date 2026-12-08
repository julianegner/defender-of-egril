package de.egril.defender.ui

import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.egril.defender.utils.isPlatformMobile

/**
 * Scrollbars for desktop and desktop browsers, where there is no touch scrolling.
 * Mobile platforms (native and mobile web) keep their native scrolling and show no bar.
 */
fun showDesktopScrollbars(): Boolean = !isPlatformMobile && !isMobileWebBrowser()

@Composable
private fun sharedScrollbarStyle(): ScrollbarStyle =
    ScrollbarStyle(
        minimalHeight = 16.dp,
        thickness = 8.dp,
        shape = MaterialTheme.shapes.small,
        hoverDurationMillis = 300,
        unhoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
        hoverColor = MaterialTheme.colorScheme.primary,
    )

/**
 * Vertical scrollbar at the end of a [BoxScope], shown only on desktop and desktop browsers.
 */
@Composable
fun BoxScope.SharedVerticalScrollbar(adapter: ScrollbarAdapter) {
    if (showDesktopScrollbars()) {
        VerticalScrollbar(
            adapter = adapter,
            style = sharedScrollbarStyle(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

/**
 * Horizontal scrollbar at the bottom of a [BoxScope], shown only on desktop and desktop browsers.
 */
@Composable
fun BoxScope.SharedHorizontalScrollbar(adapter: ScrollbarAdapter) {
    if (showDesktopScrollbars()) {
        HorizontalScrollbar(
            adapter = adapter,
            style = sharedScrollbarStyle(),
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
        )
    }
}
