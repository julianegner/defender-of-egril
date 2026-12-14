package de.egril.defender.ui.worldmap

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.hyperether.resources.stringResource
import de.egril.defender.editor.getCommunityLevel
import de.egril.defender.editor.getLevel
import de.egril.defender.model.LevelStatus
import de.egril.defender.model.WorldLevel
import de.egril.defender.save.CommunityFileInfo
import de.egril.defender.ui.IconGridScrollbar
import de.egril.defender.ui.a11y.accessibilityVisualFilter
import de.egril.defender.ui.icon.InfoIcon
import de.egril.defender.ui.isEditorAvailable
import de.egril.defender.ui.settings.AppSettings
import defender_of_egril.composeapp.generated.resources.*

/**
 * Grid view of level cards - alternative to the image-based world map.
 * Displays all levels as clickable cards in a responsive grid layout.
 *
 * @param worldLevels List of all levels to display
 * @param onLevelSelected Callback when a level is selected
 * @param showUserLevelsTab If true, shows tabs to filter between Official, Community, and User Levels
 * @param filterToUserLevelsOnly If true, only shows user levels (ignores showUserLevelsTab)
 * @param filterToCommunityOnly If true, only shows community levels (ignores showUserLevelsTab)
 * @param remoteCommunityLevels List of community level metadata available on the server
 * @param downloadingLevelId The fileId of a community level currently being downloaded, or null
 * @param onDownloadRemoteLevel Callback when a remote-only level card is clicked to trigger download
 * @param onOpenEditor Callback to open the level editor, linked from the community info text (desktop only)
 * @param modifier Modifier for the layout
 */
@Composable
fun LevelCardsView(
    worldLevels: List<WorldLevel>,
    onLevelSelected: (Int) -> Unit,
    showUserLevelsTab: Boolean = false,
    filterToUserLevelsOnly: Boolean = false,
    filterToCommunityOnly: Boolean = false,
    remoteCommunityLevels: List<CommunityFileInfo> = emptyList(),
    downloadingLevelId: String? = null,
    onDownloadRemoteLevel: ((CommunityFileInfo) -> Unit)? = null,
    onOpenEditor: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var selectedTabIndex by remember { mutableStateOf(0) }

    // IDs of locally-downloaded community levels so we can exclude them from the remote-only list
    val localCommunityLevelIds =
        remember(worldLevels) {
            worldLevels
                .mapNotNull { it.level.editorLevelId }
                .filter { id ->
                    de.egril.defender.editor.EditorStorage
                        .getCommunityLevel(id)
                        ?.isCommunity == true
                }.toSet()
        }

    // Remote-only levels: server has them but they are not yet downloaded locally
    val remoteOnlyLevels =
        remember(remoteCommunityLevels, localCommunityLevelIds) {
            remoteCommunityLevels.filter { it.fileId !in localCommunityLevelIds }
        }

    // Filter levels based on tab selection or direct filter
    val filteredLevels =
        remember(worldLevels, selectedTabIndex, showUserLevelsTab, filterToUserLevelsOnly, filterToCommunityOnly) {
            when {
                filterToCommunityOnly -> {
                    // Direct filter: only community levels
                    worldLevels.filter { worldLevel ->
                        worldLevel.level.isCommunity
                    }
                }
                filterToUserLevelsOnly -> {
                    // Direct filter: only user levels (not official, not community)
                    worldLevels.filter { worldLevel ->
                        val editorLevel =
                            de.egril.defender.editor.EditorStorage
                                .getLevel(worldLevel.level.editorLevelId ?: "")
                                ?: de.egril.defender.editor.EditorStorage
                                    .getCommunityLevel(worldLevel.level.editorLevelId ?: "")
                        editorLevel?.isOfficial == false && editorLevel.isCommunity == false
                    }
                }
                showUserLevelsTab -> {
                    when (selectedTabIndex) {
                        0 -> {
                            // Official tab
                            worldLevels.filter { worldLevel ->
                                val editorLevel =
                                    de.egril.defender.editor.EditorStorage
                                        .getLevel(worldLevel.level.editorLevelId ?: "")
                                        ?: de.egril.defender.editor.EditorStorage
                                            .getCommunityLevel(worldLevel.level.editorLevelId ?: "")
                                editorLevel?.isOfficial == true
                            }
                        }
                        1 -> {
                            // Community tab – locally-downloaded community levels
                            worldLevels.filter { worldLevel ->
                                worldLevel.level.isCommunity
                            }
                        }
                        else -> {
                            // User Levels tab
                            worldLevels.filter { worldLevel ->
                                val editorLevel =
                                    de.egril.defender.editor.EditorStorage
                                        .getLevel(worldLevel.level.editorLevelId ?: "")
                                        ?: de.egril.defender.editor.EditorStorage
                                            .getCommunityLevel(worldLevel.level.editorLevelId ?: "")
                                editorLevel?.isOfficial == false && editorLevel.isCommunity == false
                            }
                        }
                    }
                }
                else -> {
                    // No filtering
                    worldLevels
                }
            }
        }

    // Which remote-only levels to show (only in community tab)
    val showRemoteOnly =
        filterToCommunityOnly ||
            (showUserLevelsTab && selectedTabIndex == 1)

    Column(
        modifier =
            modifier.accessibilityVisualFilter(
                highContrastEnabled = AppSettings.highContrastEnabled.value,
                colorBlindPalette = AppSettings.colorBlindPalette.value,
            ),
    ) {
        // Show tabs if requested
        if (showUserLevelsTab) {
            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = { Text(stringResource(Res.string.official)) },
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = { Text(stringResource(Res.string.community_levels)) },
                )
                Tab(
                    selected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    text = { Text(stringResource(Res.string.user_levels)) },
                )
            }
        }

        val gridState = rememberLazyGridState()
        // Level cards grid
        if (showRemoteOnly) {
            CommunityEditorInfo(
                onOpenEditor = onOpenEditor,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = 350.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                // Locally-downloaded levels
                items(filteredLevels) { worldLevel ->
                    LevelCard(
                        worldLevel = worldLevel,
                        onClick = {
                            if (worldLevel.status != LevelStatus.LOCKED) {
                                onLevelSelected(worldLevel.level.id)
                            }
                        },
                    )
                }
                // Remote-only community levels (shown in community tab only)
                if (showRemoteOnly) {
                    items(remoteOnlyLevels) { fileInfo ->
                        RemoteCommunityLevelCard(
                            fileInfo = fileInfo,
                            isDownloading = fileInfo.fileId == downloadingLevelId,
                            onClick = { onDownloadRemoteLevel?.invoke(fileInfo) },
                        )
                    }
                }
            }
            IconGridScrollbar(gridState)
        }
    }
}

/**
 * Info box on the community tab that tells the player they can create their own maps and levels.
 * On desktop the word "editor" is a link to the level editor; elsewhere the editor is unavailable,
 * so the text only states that.
 */
@Composable
private fun CommunityEditorInfo(
    onOpenEditor: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val editorAvailable = isEditorAvailable()
    val linkWord = stringResource(Res.string.community_editor_link)
    val text =
        if (editorAvailable) {
            stringResource(Res.string.community_editor_info_desktop, linkWord)
        } else {
            stringResource(Res.string.community_editor_info_mobile)
        }
    val annotatedText =
        buildAnnotatedString {
            val linkStart = text.indexOf(linkWord)
            if (editorAvailable && onOpenEditor != null && linkStart >= 0) {
                append(text.substring(0, linkStart))
                withLink(
                    LinkAnnotation.Clickable(
                        tag = "community_editor",
                        styles =
                            TextLinkStyles(
                                style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                            ),
                        linkInteractionListener = { onOpenEditor() },
                    ),
                ) {
                    append(linkWord)
                }
                append(text.substring(linkStart + linkWord.length))
            } else {
                append(text)
            }
        }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfoIcon(size = 18.dp)
            Text(text = annotatedText, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
