package de.egril.defender.ui.editor.worldmap

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import de.egril.defender.ui.SharedVerticalScrollbar

@Composable
actual fun BoxScope.EditorListScrollbar(listState: LazyListState) {
    SharedVerticalScrollbar(adapter = rememberScrollbarAdapter(listState))
}
