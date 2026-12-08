package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable

actual interface ScrollbarAdapter

/** Android uses native scrolling, so the adapter is a placeholder. */
private object NativeScrollbarAdapter : ScrollbarAdapter

@Composable
actual fun rememberScrollbarAdapter(scrollState: ScrollState): ScrollbarAdapter = NativeScrollbarAdapter

@Composable
actual fun rememberScrollbarAdapter(listState: LazyListState): ScrollbarAdapter = NativeScrollbarAdapter

@Composable
actual fun rememberScrollbarAdapter(gridState: LazyGridState): ScrollbarAdapter = NativeScrollbarAdapter

@Composable
actual fun BoxScope.SharedVerticalScrollbar(adapter: ScrollbarAdapter) {
    // No-op: Android uses native scroll behavior
}

@Composable
actual fun BoxScope.SharedHorizontalScrollbar(adapter: ScrollbarAdapter) {
    // No-op: Android uses native scroll behavior
}
