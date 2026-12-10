package de.egril.defender.game

import de.egril.defender.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests for combining auto-triggered info popups, closing them at turn end, and logging them to the storybook
 */
class InfoPopupsTest {
    @Test
    fun testPresentedInfosAreCombinedInOnePopup() {
        val gameState = createTestGameState()

        gameState.presentInfo(InfoType.DRAGON_INFO)
        gameState.presentInfo(InfoType.GREED_INFO)

        assertEquals(
            listOf(InfoType.DRAGON_INFO, InfoType.GREED_INFO),
            gameState.infoState.value.activeInfos,
            "Both infos should share one popup",
        )
    }

    @Test
    fun testPresentedInfoIsShownOnlyOnce() {
        val gameState = createTestGameState()

        gameState.presentInfo(InfoType.DRAGON_INFO)
        gameState.closeInfoPopups()
        gameState.presentInfo(InfoType.DRAGON_INFO)

        assertFalse(gameState.infoState.value.shouldShowOverlay(), "Seen info should not reopen")
        assertEquals(1, gameState.infoLog.size, "Info should be logged once")
    }

    @Test
    fun testCloseInfoPopupsClosesAllAndKeepsStorybookEntries() {
        val gameState = createTestGameState()
        gameState.presentInfo(InfoType.DRAGON_INFO)
        gameState.presentInfo(InfoType.RIVER_INFO)

        gameState.closeInfoPopups()

        assertFalse(gameState.infoState.value.shouldShowOverlay(), "All popups should close at turn end")
        assertEquals(2, gameState.infoLog.size, "Closed infos should remain in the storybook")
    }

    @Test
    fun testInfoLogRecordsTurnNumber() {
        val gameState = createTestGameState()
        gameState.turnNumber.value = 3

        gameState.presentInfo(InfoType.RED_WITCH_INFO)

        assertEquals(InfoLogEntry(turn = 3, type = InfoType.RED_WITCH_INFO), gameState.infoLog.single())
    }

    @Test
    fun testStandaloneInfoIsNotCombinedAndNotLogged() {
        val gameState = createTestGameState()
        gameState.presentInfo(InfoType.DRAGON_INFO)

        gameState.presentInfo(InfoType.SPECIAL_TOWERS_INFO)
        assertEquals(listOf(InfoType.DRAGON_INFO), gameState.infoState.value.activeInfos, "Standalone waits while another info is open")

        gameState.closeInfoPopups()
        gameState.presentInfo(InfoType.SPECIAL_TOWERS_INFO)
        assertEquals(listOf(InfoType.SPECIAL_TOWERS_INFO), gameState.infoState.value.activeInfos, "Standalone opens alone")

        gameState.presentInfo(InfoType.GREED_INFO)
        assertEquals(listOf(InfoType.SPECIAL_TOWERS_INFO), gameState.infoState.value.activeInfos, "Nothing combines with a standalone info")
        assertEquals(
            listOf(InfoType.DRAGON_INFO),
            gameState.infoLog.map { it.type },
            "Standalone infos are not recorded in the storybook",
        )
    }

    @Test
    fun testCloseInfoPopupsReleasesMineWarning() {
        val gameState = createTestGameState()
        gameState.mineWarnings.add(42)

        gameState.presentInfo(InfoType.MINE_WARNING, mineId = 42)
        assertEquals(42, gameState.infoState.value.mineWarningId, "Open mine warning should track its mine")

        gameState.closeInfoPopups()

        assertTrue(gameState.mineWarnings.isEmpty(), "Closing the mine warning should release the mine")
    }

    private fun createTestGameState(): GameState {
        val level =
            Level(
                id = 1,
                name = "Test Level",
                gridWidth = 10,
                gridHeight = 6,
                startPositions = listOf(Position(0, 3)),
                targetPositions = listOf(Position(9, 3)),
                pathCells = (0..9).map { Position(it, 3) }.toSet(),
                buildAreas = setOf(Position(0, 1), Position(1, 1)),
                attackerWaves = listOf(AttackerWave(listOf(AttackerType.GOBLIN))),
                initialCoins = 100,
                healthPoints = 10,
                availableTowers = setOf(DefenderType.SPIKE_TOWER),
            )
        return GameState(level = level)
    }
}
