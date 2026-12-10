package de.egril.defender.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextDecoration
import com.hyperether.resources.stringResource
import defender_of_egril.composeapp.generated.resources.Res
import defender_of_egril.composeapp.generated.resources.player_ability_points

/**
 * Shows the player's unspent ability points below the player name.
 * Rendered as an underlined label so it reads as a link to the player profile,
 * where the points can be spent. Clicks are handled by the enclosing clickable container.
 */
@Composable
internal fun PlayerAbilityPointsLabel(availableAbilityPoints: Int) {
    Text(
        text = stringResource(Res.string.player_ability_points, availableAbilityPoints),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.tertiary,
        textDecoration = TextDecoration.Underline,
    )
}
