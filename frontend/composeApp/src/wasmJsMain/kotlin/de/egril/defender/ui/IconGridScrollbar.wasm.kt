package de.egril.defender.ui

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable

/**
 * WASM implementation of IconGridScrollbar.
 * Shown on desktop browsers only; mobile web keeps native scrolling.
 */
@Composable
actual fun BoxScope.IconGridScrollbar(gridState: LazyGridState) {
    SharedVerticalScrollbar(adapter = rememberScrollbarAdapter(gridState))
}
