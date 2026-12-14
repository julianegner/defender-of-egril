package de.egril.defender.ui

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import de.egril.defender.game.LevelData
import de.egril.defender.iam.IamState
import de.egril.defender.model.LevelStatus
import de.egril.defender.model.WorldLevel
import de.egril.defender.ui.worldmap.DAILY_HINTS
import de.egril.defender.ui.worldmap.LevelCardsView
import org.junit.Rule
import org.junit.Test
import kotlin.test.assertTrue

/**
 * Tests for the editor info text on the community tab and the editor/community daily hints.
 */
class CommunityEditorInfoTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private fun createSampleWorldLevels(): List<WorldLevel> =
        LevelData.createLevels().take(3).map { level ->
            WorldLevel(level = level, status = LevelStatus.UNLOCKED)
        }

    @Test
    fun testCommunityTabShowsEditorInfoText() {
        composeTestRule.setContent {
            LevelCardsView(
                worldLevels = createSampleWorldLevels(),
                onLevelSelected = {},
                filterToCommunityOnly = true,
                onOpenEditor = {},
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("create your own maps and levels", substring = true)
            .assertExists()
    }

    @Test
    fun testUserLevelsTabDoesNotShowEditorInfoText() {
        composeTestRule.setContent {
            LevelCardsView(
                worldLevels = createSampleWorldLevels(),
                onLevelSelected = {},
                filterToUserLevelsOnly = true,
                onOpenEditor = {},
            )
        }

        composeTestRule.waitForIdle()

        composeTestRule
            .onNodeWithText("create your own maps and levels", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun testEditorDailyHintIsShownOnDesktop() {
        val editorHint = DAILY_HINTS.first { it.id == "editor" }
        assertTrue(editorHint.shouldShow(IamState()), "Editor hint must be eligible on desktop")
    }

    @Test
    fun testCommunityDailyHintExists() {
        assertTrue(DAILY_HINTS.any { it.id == "community" }, "Community daily hint must be in the catalog")
    }
}
