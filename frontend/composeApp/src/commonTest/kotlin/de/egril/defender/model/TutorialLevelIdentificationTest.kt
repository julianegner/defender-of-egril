package de.egril.defender.model

import de.egril.defender.editor.OfficialContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests that the tutorial is identified by its editor level ID, not by its numeric game ID.
 * The numeric ID depends on the position of the level among the loaded levels and therefore changes.
 */
class TutorialLevelIdentificationTest {
    private fun buildLevel(
        id: Int,
        name: String,
        editorLevelId: String?,
    ): Level =
        Level(
            id = id,
            name = name,
            gridWidth = 10,
            gridHeight = 6,
            startPositions = listOf(Position(0, 2)),
            targetPositions = listOf(Position(9, 2)),
            pathCells = (0..9).map { Position(it, 2) }.toSet(),
            attackerWaves = emptyList(),
            editorLevelId = editorLevelId,
        )

    @Test
    fun tutorialLevelIsActiveRegardlessOfNumericId() {
        val level =
            buildLevel(
                id = 2,
                name = "Welcome to Defender of Egril",
                editorLevelId = OfficialContent.TUTORIAL_LEVEL_ID,
            )
        val state = GameState(level)
        assertTrue(state.tutorialState.value.isActive)
    }

    @Test
    fun levelWithNumericIdOneIsNotTutorialWithoutTutorialEditorId() {
        val state = GameState(buildLevel(id = 1, name = "Welcome to Defender of Egril", editorLevelId = null))
        assertFalse(state.tutorialState.value.isActive)
    }

    @Test
    fun sandboxLevelWithNumericIdOneIsNotTutorial() {
        val state = GameState(buildLevel(id = 1, name = "Sandbox", editorLevelId = "sandbox"))
        assertFalse(state.tutorialState.value.isActive)
    }

    @Test
    fun tutorialEditorLevelIdIsOfficialWelcomeLevel() {
        assertEquals("welcome_to_defender_of_egril", OfficialContent.TUTORIAL_LEVEL_ID)
        assertTrue(OfficialContent.isOfficialLevel(OfficialContent.TUTORIAL_LEVEL_ID))
    }
}
