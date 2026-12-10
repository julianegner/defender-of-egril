package de.egril.defender.ui.gameplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.hyperether.resources.stringResource
import de.egril.defender.model.GameState
import de.egril.defender.model.InfoType
import de.egril.defender.ui.SharedVerticalScrollbar
import de.egril.defender.ui.rememberScrollbarAdapter
import defender_of_egril.composeapp.generated.resources.*

/**
 * One row of the logbook: a story message or an info popup, both tagged with the turn they appeared in.
 */
private sealed interface LogbookEntry {
    val turn: Int

    data class Story(
        override val turn: Int,
        val title: String,
        val text: String,
    ) : LogbookEntry

    data class Info(
        override val turn: Int,
        val type: InfoType,
    ) : LogbookEntry
}

/**
 * Lists the story messages and info popups shown during the level, newest first, each with the round it appeared in.
 */
@Composable
fun StoryLogbookDialog(
    gameState: GameState,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(Res.string.story_logbook_title),
                    style = MaterialTheme.typography.headlineSmall,
                )

                // The logs are stored oldest first; the logbook shows the newest entry on top.
                val entries =
                    (
                        gameState.storyLog.mapNotNull { entry ->
                            storyMessageTitleAndText(entry.message)?.let { (title, text) ->
                                LogbookEntry.Story(entry.turn, title, text)
                            }
                        } + gameState.infoLog.map { LogbookEntry.Info(it.turn, it.type) }
                    ).sortedByDescending { it.turn }

                if (entries.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.story_logbook_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    val scrollState = rememberScrollState()
                    SelectionContainer {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 480.dp),
                        ) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(end = 12.dp)
                                        .verticalScroll(scrollState),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                entries.forEach { entry ->
                                    when (entry) {
                                        is LogbookEntry.Story ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text(
                                                        text = entry.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                    )
                                                    Text(
                                                        text = stringResource(Res.string.turn_x, entry.turn),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = entry.text,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                )
                                            }
                                        is LogbookEntry.Info ->
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = stringResource(Res.string.turn_x, entry.turn),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                CompositionLocalProvider(LocalInfoSectionMode provides true) {
                                                    InfoContent(infoType = entry.type, onDismiss = {})
                                                }
                                            }
                                    }
                                }
                            }
                            SharedVerticalScrollbar(rememberScrollbarAdapter(scrollState))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.close))
                    }
                }
            }
        }
    }
}
