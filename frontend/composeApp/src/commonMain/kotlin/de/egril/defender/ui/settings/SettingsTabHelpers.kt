package de.egril.defender.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.egril.defender.ui.ScrollableColumnWithScrollbar

@Composable
internal fun ScrollableSettingsTabContent(
    scrollState: ScrollState,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        ScrollableColumnWithScrollbar(
            scrollState = scrollState,
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight),
        ) {
            content()
        }
    }
}

/**
 * Helper composable that wraps a setting with a number shortcut chip when hints are enabled.
 */
@Composable
internal fun NumberedSetting(
    number: Int,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        de.egril.defender.ui.gameplay
            .ShortcutKeyChip(text = number.toString())
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            content()
        }
    }
}
