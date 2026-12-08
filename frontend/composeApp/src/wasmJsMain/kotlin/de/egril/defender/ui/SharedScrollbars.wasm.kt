package de.egril.defender.ui

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

actual typealias ScrollbarAdapter = androidx.compose.foundation.v2.ScrollbarAdapter

@Composable
actual fun rememberScrollbarAdapter(scrollState: ScrollState): ScrollbarAdapter =
    androidx.compose.foundation.rememberScrollbarAdapter(scrollState)

@Composable
actual fun rememberScrollbarAdapter(listState: LazyListState): ScrollbarAdapter =
    androidx.compose.foundation.rememberScrollbarAdapter(listState)

@Composable
actual fun rememberScrollbarAdapter(gridState: LazyGridState): ScrollbarAdapter =
    androidx.compose.foundation.rememberScrollbarAdapter(gridState)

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

@Composable
actual fun BoxScope.SharedVerticalScrollbar(adapter: ScrollbarAdapter) {
    if (showDesktopScrollbars()) {
        VerticalScrollbar(
            adapter = adapter,
            style = sharedScrollbarStyle(),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}

@Composable
actual fun BoxScope.SharedHorizontalScrollbar(adapter: ScrollbarAdapter) {
    if (showDesktopScrollbars()) {
        HorizontalScrollbar(
            adapter = adapter,
            style = sharedScrollbarStyle(),
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
        )
    }
}
