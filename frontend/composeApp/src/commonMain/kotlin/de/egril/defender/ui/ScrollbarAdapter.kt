package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable

/**
 * Scroll adapter used by the shared scrollbars. The Compose scrollbar API is only available on
 * desktop and wasm, so each platform provides its own implementation.
 */
expect interface ScrollbarAdapter

@Composable
expect fun rememberScrollbarAdapter(scrollState: ScrollState): ScrollbarAdapter

@Composable
expect fun rememberScrollbarAdapter(listState: LazyListState): ScrollbarAdapter

@Composable
expect fun rememberScrollbarAdapter(gridState: LazyGridState): ScrollbarAdapter
