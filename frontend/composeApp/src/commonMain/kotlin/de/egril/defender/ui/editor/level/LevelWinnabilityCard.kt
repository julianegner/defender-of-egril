package de.egril.defender.ui.editor.level

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.hyperether.resources.stringResource
import de.egril.defender.editor.LevelWinnabilityResult
import de.egril.defender.game.BotLoadout
import de.egril.defender.model.DefenderType
import de.egril.defender.ui.common.SelectableText
import de.egril.defender.ui.editor.localizedText
import de.egril.defender.ui.getLocalizedName
import defender_of_egril.composeapp.generated.resources.Res
import defender_of_egril.composeapp.generated.resources.winnability_check_button
import defender_of_egril.composeapp.generated.resources.winnability_check_help
import defender_of_egril.composeapp.generated.resources.winnability_check_running
import defender_of_egril.composeapp.generated.resources.winnability_check_title
import defender_of_egril.composeapp.generated.resources.winnability_req_coins
import defender_of_egril.composeapp.generated.resources.winnability_req_health
import defender_of_egril.composeapp.generated.resources.winnability_req_normal
import defender_of_egril.composeapp.generated.resources.winnability_req_spells
import defender_of_egril.composeapp.generated.resources.winnability_result_no_affordable_tower
import defender_of_egril.composeapp.generated.resources.winnability_result_not_proven
import defender_of_egril.composeapp.generated.resources.winnability_result_not_ready
import defender_of_egril.composeapp.generated.resources.winnability_result_sandbox
import defender_of_egril.composeapp.generated.resources.winnability_result_winnable
import defender_of_egril.composeapp.generated.resources.winnability_score_label

/** Design-tab card that runs the level winnability check on demand and shows its outcome. */
@Composable
internal fun LevelWinnabilityCard(
    result: LevelWinnabilityResult?,
    running: Boolean,
    onCheck: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(Res.string.winnability_check_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            SelectableText(stringResource(Res.string.winnability_check_help))
            Button(onClick = onCheck, enabled = !running) {
                Text(
                    stringResource(
                        if (running) Res.string.winnability_check_running else Res.string.winnability_check_button,
                    ),
                )
            }
            if (result != null) {
                WinnabilityResultText(result)
            }
        }
    }
}

@Composable
private fun WinnabilityResultText(result: LevelWinnabilityResult) {
    when (result) {
        LevelWinnabilityResult.Sandbox ->
            Text(stringResource(Res.string.winnability_result_sandbox))

        is LevelWinnabilityResult.NotReady -> {
            Text(stringResource(Res.string.winnability_result_not_ready))
            result.issues.forEach { issue ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("•")
                    Text(issue.localizedText())
                }
            }
        }

        LevelWinnabilityResult.NoAffordableTower ->
            Text(stringResource(Res.string.winnability_result_no_affordable_tower))

        is LevelWinnabilityResult.Winnable -> {
            Text(
                text =
                    stringResource(
                        Res.string.winnability_result_winnable,
                        result.turns,
                        result.loadout.requirementText(),
                    ),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            LinearProgressIndicator(
                progress = { result.score / 100f },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(stringResource(Res.string.winnability_score_label, result.score))
        }

        is LevelWinnabilityResult.NotProven ->
            Text(
                stringResource(
                    Res.string.winnability_result_not_proven,
                    result.highestLoadout.requirementText(),
                ),
            )
    }
}

/** Describes the extra resources a bot needed, e.g. "1.5x start coins, Dwarven Mine, spells". */
@Composable
private fun BotLoadout.requirementText(): String {
    val parts =
        buildList {
            if (coinMultiplier != 1.0) add(stringResource(Res.string.winnability_req_coins, multiplierLabel(coinMultiplier)))
            if (healthMultiplier != 1.0) add(stringResource(Res.string.winnability_req_health, multiplierLabel(healthMultiplier)))
            if (mines) add(DefenderType.DWARVEN_MINE.getLocalizedName())
            if (spellMana > 0) add(stringResource(Res.string.winnability_req_spells, spellMana.toString()))
        }
    return if (parts.isEmpty()) stringResource(Res.string.winnability_req_normal) else parts.joinToString(", ")
}

/** Formats a resource factor for display, e.g. 1.0 -> "1x", 1.5 -> "1.5x". */
private fun multiplierLabel(multiplier: Double): String = if (multiplier % 1.0 == 0.0) "${multiplier.toInt()}x" else "${multiplier}x"
