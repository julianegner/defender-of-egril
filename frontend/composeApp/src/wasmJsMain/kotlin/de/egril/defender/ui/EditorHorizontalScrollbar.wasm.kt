package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable

@Composable
actual fun BoxScope.EditorHorizontalScrollbar(scrollState: ScrollState) {
    SharedHorizontalScrollbar(adapter = rememberScrollbarAdapter(scrollState))
}
