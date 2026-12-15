@file:OptIn(org.jetbrains.compose.resources.InternalResourceApi::class)

package de.egril.defender.ui.infopage

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.hyperether.resources.stringResource
import defender_of_egril.composeapp.generated.resources.Res
import defender_of_egril.composeapp.generated.resources.installation_toc_title
import kotlinx.coroutines.launch

/**
 * Shows [content] with an optional floating table of contents pinned to the top-right corner.
 *
 * The table of contents is shown at the top of the page. After the user scrolled down, an "X"
 * button hides it; scrolling back to the top shows it again.
 *
 * @param entries table-of-contents titles with the requester of their target section, or null to hide it
 */
@Composable
fun FloatingTableOfContentsLayout(
    scrollState: ScrollState,
    entries: List<Pair<String, BringIntoViewRequester>>?,
    content: @Composable () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        SelectionContainer { content() }
        if (entries != null) {
            FloatingTableOfContents(scrollState = scrollState, entries = entries)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BoxScope.FloatingTableOfContents(
    scrollState: ScrollState,
    entries: List<Pair<String, BringIntoViewRequester>>,
) {
    val scope = rememberCoroutineScope()
    val isScrolled by remember { derivedStateOf { scrollState.value > 0 } }
    var dismissed by remember { mutableStateOf(false) }

    LaunchedEffect(isScrolled) {
        if (!isScrolled) dismissed = false
    }

    if (!(isScrolled && dismissed)) {
        Surface(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 16.dp)
                    .widthIn(max = 260.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(Res.string.installation_toc_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    // Always laid out so the panel keeps its size; only visibility changes.
                    Text(
                        text = "X",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier =
                            Modifier
                                .alpha(if (isScrolled) 1f else 0f)
                                .clickable(enabled = isScrolled) { dismissed = true },
                    )
                }
                entries.forEach { (title, requester) ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        modifier =
                            Modifier
                                .padding(start = 16.dp, top = 4.dp)
                                .clickable { scope.launch { requester.bringIntoView() } },
                    )
                }
            }
        }
    }
}
