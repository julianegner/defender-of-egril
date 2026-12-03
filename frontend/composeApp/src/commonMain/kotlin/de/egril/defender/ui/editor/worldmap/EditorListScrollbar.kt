package de.egril.defender.ui.editor.worldmap

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable

/**
 * Vertical scrollbar for lazy lists inside editor dialogs.
 * Editors are desktop-only; other platforms rely on native scrolling.
 */
@Composable
expect fun BoxScope.EditorListScrollbar(listState: LazyListState)
