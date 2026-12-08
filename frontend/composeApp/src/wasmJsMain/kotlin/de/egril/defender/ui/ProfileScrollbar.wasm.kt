package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable

/**
 * WASM implementation of ProfileTabScrollbar.
 * Shown on desktop browsers only; mobile web keeps native scrolling.
 */
@Composable
actual fun BoxScope.ProfileTabScrollbar(scrollState: ScrollState) {
    SharedVerticalScrollbar(adapter = rememberScrollbarAdapter(scrollState))
}
