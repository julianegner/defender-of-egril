package de.egril.defender.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Space reserved at the end of the content so the scrollbar does not cover it. */
private val ScrollbarGutter = 12.dp

/**
 * A vertically scrollable [Column] with a [SharedVerticalScrollbar] drawn over its end.
 * [modifier] is applied to the surrounding [Box], so size and weight modifiers keep their meaning.
 */
@Composable
fun ScrollableColumnWithScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(end = ScrollbarGutter).verticalScroll(scrollState),
            verticalArrangement = verticalArrangement,
            content = content,
        )
        SharedVerticalScrollbar(rememberScrollbarAdapter(scrollState))
    }
}

/**
 * A [LazyColumn] with a [SharedVerticalScrollbar] drawn over its end.
 * [modifier] is applied to the surrounding [Box], so size and weight modifiers keep their meaning.
 */
@Composable
fun LazyColumnWithScrollbar(
    listState: LazyListState,
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    contentPadding: PaddingValues = PaddingValues(),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier = modifier) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().padding(end = ScrollbarGutter),
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement,
            content = content,
        )
        SharedVerticalScrollbar(rememberScrollbarAdapter(listState))
    }
}
