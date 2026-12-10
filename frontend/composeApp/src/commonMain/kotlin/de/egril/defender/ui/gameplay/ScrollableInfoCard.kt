package de.egril.defender.ui.gameplay

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hyperether.resources.stringResource
import de.egril.defender.ui.SharedVerticalScrollbar
import de.egril.defender.ui.rememberScrollbarAdapter
import defender_of_egril.composeapp.generated.resources.*

/**
 * True while info contents are rendered as sections of a combined popup or of the storybook.
 * In that mode [ScrollableInfoCard] renders only its title and content, because the enclosing view supplies the card and its button.
 */
internal val LocalInfoSectionMode = compositionLocalOf { false }

/**
 * Reusable scrollable info card for tutorial/info dialogs.
 * Makes content scrollable to ensure buttons are visible on small screens.
 *
 * @param title Optional title composable (displayed above the scrollable content)
 * @param containerColor Background color for the card
 * @param onDismiss Callback when the dismiss button is clicked
 * @param buttonText Text for the dismiss button
 * @param buttonColor Color for the dismiss button (defaults to primary)
 * @param width Card width (default 300.dp)
 * @param maxHeight Maximum height for the card (default 400.dp for scrollability)
 * @param content Scrollable content composable
 */
@Composable
fun ScrollableInfoCard(
    title: @Composable (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    onDismiss: () -> Unit,
    buttonText: String = stringResource(Res.string.got_it),
    buttonColor: Color = MaterialTheme.colorScheme.primary,
    width: Dp = 300.dp,
    maxHeight: Dp = 400.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalInfoSectionMode.current) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            title?.invoke()
            content()
        }
        return
    }

    Card(
        modifier =
            Modifier
                .width(width)
                .heightIn(max = maxHeight)
                .padding(8.dp),
        shape = RoundedCornerShape(12.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = containerColor,
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Title (if provided)
            if (title != null) {
                title()
            }

            // Scrollable content area
            Box(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(),
            ) {
                val scrollState = rememberScrollState()
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(end = 12.dp)
                            .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    content = content,
                )
                SharedVerticalScrollbar(rememberScrollbarAdapter(scrollState))
            }

            // Dismiss button (always visible at the bottom)
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = buttonColor,
                    ),
            ) {
                Text(
                    text = buttonText,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}
