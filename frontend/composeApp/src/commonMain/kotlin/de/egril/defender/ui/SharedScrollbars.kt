package de.egril.defender.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import de.egril.defender.utils.isPlatformMobile

/**
 * Scrollbars for desktop and desktop browsers, where there is no touch scrolling.
 * Mobile platforms (native and mobile web) keep their native scrolling and show no bar.
 */
fun showDesktopScrollbars(): Boolean = !isPlatformMobile && !isMobileWebBrowser()

/**
 * Vertical scrollbar at the end of a [BoxScope], shown only on desktop and desktop browsers.
 */
@Composable
expect fun BoxScope.SharedVerticalScrollbar(adapter: ScrollbarAdapter)

/**
 * Horizontal scrollbar at the bottom of a [BoxScope], shown only on desktop and desktop browsers.
 */
@Composable
expect fun BoxScope.SharedHorizontalScrollbar(adapter: ScrollbarAdapter)
