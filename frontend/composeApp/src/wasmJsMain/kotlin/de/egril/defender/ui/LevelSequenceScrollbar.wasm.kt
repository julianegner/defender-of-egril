package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable

/**
 * WASM implementation of LevelSequenceScrollbar.
 * Shown on desktop browsers only; mobile web keeps native scrolling.
 */
@Composable
actual fun BoxScope.LevelSequenceScrollbar(
    horizontalScrollState: ScrollState,
    verticalScrollState: ScrollState,
) {
    SharedHorizontalScrollbar(adapter = rememberScrollbarAdapter(horizontalScrollState))
    SharedVerticalScrollbar(adapter = rememberScrollbarAdapter(verticalScrollState))
}
