package de.egril.defender.ui.editor.worldmap

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hyperether.resources.stringResource
import de.egril.defender.editor.EditorLevel
import de.egril.defender.editor.LevelPlacementMode
import de.egril.defender.editor.LevelPlacementProposal
import de.egril.defender.editor.LevelPlacementSuggestion
import de.egril.defender.editor.WorldMapData
import de.egril.defender.editor.WorldMapPoint
import de.egril.defender.editor.proposeLevelPlacement
import de.egril.defender.editor.restrictTo
import de.egril.defender.ui.ScrollableColumnWithScrollbar
import defender_of_egril.composeapp.generated.resources.*
import defender_of_egril.composeapp.generated.resources.Res

/**
 * Lets the user choose which unplaced levels to place, in which order, and previews the resulting placement.
 * Already placed levels are listed too, for context, in a distinct color.
 * Nothing is written here; [onConfirm] receives the proposal and the caller persists it.
 */
@Composable
fun PlaceNewLevelsDialog(
    levels: List<EditorLevel>,
    worldMap: WorldMapData,
    onDismiss: () -> Unit,
    onConfirm: (LevelPlacementProposal) -> Unit,
) {
    val placedIds = remember(worldMap) { worldMap.locations.flatMap { it.levelIds }.toSet() }
    var order by remember(levels) { mutableStateOf(levels.map { it.id }) }
    var excluded by remember(levels) { mutableStateOf(emptySet<String>()) }
    var hideTestLevels by remember { mutableStateOf(false) }
    var highlightOnHover by remember { mutableStateOf(true) }
    var hoveredLevelId by remember { mutableStateOf<String?>(null) }
    var positionOverrides by remember(levels) { mutableStateOf(emptyMap<String, WorldMapPoint>()) }
    var mode by remember { mutableStateOf(LevelPlacementMode.BOTH) }
    val levelsById = remember(levels) { levels.associateBy { it.id } }
    val testLevelIds = remember(levels) { levels.filter { it.testingOnly }.map { it.id }.toSet() }
    val visibleOrder = order.filter { !hideTestLevels || it !in testLevelIds }
    val effectiveExcluded = if (hideTestLevels) excluded + testLevelIds else excluded

    val proposal =
        remember(levels, worldMap, order, effectiveExcluded, positionOverrides) {
            proposeLevelPlacement(levels, worldMap, order, effectiveExcluded, positionOverrides)
        }
    val selectedChanges = remember(proposal, worldMap, mode) { proposal.restrictTo(mode, worldMap) }
    val hasChanges = selectedChanges.updatedLevels.isNotEmpty() || selectedChanges.updatedWorldMap != worldMap
    val displayedMap = if (mode == LevelPlacementMode.ORDER_ONLY) worldMap else proposal.updatedWorldMap
    val suggestionsByLevel = remember(proposal) { proposal.suggestions.associateBy { it.levelId } }
    val newLocationLevelIds =
        remember(proposal, mode) {
            if (mode == LevelPlacementMode.ORDER_ONLY) {
                emptyMap()
            } else {
                proposal.suggestions.filter { it.isNewLocation }.associate { it.locationId to it.levelId }
            }
        }
    val existingLocationIds = remember(worldMap) { worldMap.locations.map { it.id }.toSet() }

    val levelTitles = remember(levels) { levels.associate { it.id to it.title } }
    val highlightedLocationId =
        if (highlightOnHover) {
            hoveredLevelId?.let { id -> displayedMap.locations.firstOrNull { id in it.levelIds }?.id }
        } else {
            null
        }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.95f).widthIn(max = 1200.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation,
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = stringResource(Res.string.place_levels_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().height(600.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(3f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(Res.string.place_levels_intro),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(Res.string.place_levels_mode_label),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            LevelPlacementMode.entries.forEach { option ->
                                FilterChip(
                                    selected = mode == option,
                                    onClick = { mode = option },
                                    label = { Text(modeLabel(option)) },
                                )
                            }
                        }
                        PlaceLevelsMapPreview(
                            proposedMap = displayedMap,
                            existingLocationIds = existingLocationIds,
                            newLocationLevelIds = newLocationLevelIds,
                            levelTitles = levelTitles,
                            testLevelIds = testLevelIds,
                            hideTestLevels = hideTestLevels,
                            highlightedLocationId = highlightedLocationId,
                            onMoveNewLocation = { levelId, point ->
                                positionOverrides = positionOverrides + (levelId to point)
                            },
                        )
                        Text(
                            text = stringResource(Res.string.place_levels_drag_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(Res.string.place_levels_map_legend),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = hideTestLevels, onCheckedChange = { hideTestLevels = it })
                            Text(
                                stringResource(Res.string.place_levels_hide_test_levels),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = highlightOnHover, onCheckedChange = { highlightOnHover = it })
                            Text(
                                stringResource(Res.string.place_levels_highlight_toggle),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    ScrollableColumnWithScrollbar(
                        scrollState = rememberScrollState(),
                        modifier = Modifier.weight(2f).fillMaxHeight(),
                    ) {
                        if (visibleOrder.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.place_levels_none),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        visibleOrder.forEachIndexed { index, id ->
                            val level = levelsById[id] ?: return@forEachIndexed
                            LevelOrderRow(
                                title = level.title,
                                isPlaced = id in placedIds,
                                included = id !in effectiveExcluded,
                                suggestion = suggestionsByLevel[id],
                                mode = mode,
                                canMoveUp = index > 0,
                                canMoveDown = index < visibleOrder.lastIndex,
                                onIncludedChange = { checked ->
                                    excluded = if (checked) excluded - id else excluded + id
                                },
                                onMoveUp = { order = order.moveWithin(visibleOrder, id, -1) },
                                onMoveDown = { order = order.moveWithin(visibleOrder, id, 1) },
                                onHoverChanged = { hovered -> hoveredLevelId = if (hovered) id else null },
                            )
                            HorizontalDivider()
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(selectedChanges) },
                        enabled = hasChanges,
                    ) {
                        Text(stringResource(Res.string.apply))
                    }
                }
            }
        }
    }
}

@Composable
private fun modeLabel(mode: LevelPlacementMode): String =
    when (mode) {
        LevelPlacementMode.BOTH -> stringResource(Res.string.place_levels_mode_both)
        LevelPlacementMode.LOCATIONS_ONLY -> stringResource(Res.string.place_levels_mode_locations)
        LevelPlacementMode.ORDER_ONLY -> stringResource(Res.string.place_levels_mode_order)
    }

/**
 * Moves [id] one step up (-1) or down (+1) among [visibleOrder], swapping it with its visible neighbour.
 * Hidden levels keep their positions in the full order.
 */
private fun List<String>.moveWithin(
    visibleOrder: List<String>,
    id: String,
    delta: Int,
): List<String> {
    val from = visibleOrder.indexOf(id)
    val target = visibleOrder.getOrNull(from + delta) ?: return this
    val result = toMutableList()
    val i = result.indexOf(id)
    val j = result.indexOf(target)
    result[i] = target
    result[j] = id
    return result
}

@Composable
private fun LevelOrderRow(
    title: String,
    isPlaced: Boolean,
    included: Boolean,
    suggestion: LevelPlacementSuggestion?,
    mode: LevelPlacementMode,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onIncludedChange: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onHoverChanged: (Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    LaunchedEffect(hovered) { onHoverChanged(hovered) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).hoverable(interactionSource),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isPlaced) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    text = stringResource(Res.string.place_levels_already_placed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        } else {
            Checkbox(checked = included, onCheckedChange = onIncludedChange)
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium)
                if (included && suggestion != null) {
                    if (mode != LevelPlacementMode.LOCATIONS_ONLY) {
                        Text(
                            text =
                                "${stringResource(Res.string.place_levels_prerequisite)}: " +
                                    (suggestion.predecessorTitle ?: stringResource(Res.string.place_levels_no_prerequisite)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (mode != LevelPlacementMode.ORDER_ONLY) {
                        Text(
                            text =
                                "${stringResource(Res.string.place_levels_location)}: ${suggestion.locationName}" +
                                    if (suggestion.isNewLocation) " ${stringResource(Res.string.place_levels_new_marker)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        TextButton(onClick = onMoveUp, enabled = canMoveUp) {
            Text(stringResource(Res.string.place_levels_move_up))
        }
        TextButton(onClick = onMoveDown, enabled = canMoveDown) {
            Text(stringResource(Res.string.place_levels_move_down))
        }
    }
}
