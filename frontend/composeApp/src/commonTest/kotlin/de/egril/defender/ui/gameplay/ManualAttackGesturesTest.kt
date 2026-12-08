package de.egril.defender.ui.gameplay

import androidx.compose.runtime.mutableStateOf
import de.egril.defender.game.GameEngine
import de.egril.defender.model.Attacker
import de.egril.defender.model.AttackerType
import de.egril.defender.model.AttackerWave
import de.egril.defender.model.DefenderType
import de.egril.defender.model.GameState
import de.egril.defender.model.Level
import de.egril.defender.model.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManualAttackGesturesTest {
    private fun createTestLevel(): Level {
        val pathCells = (0..9).map { Position(it, 3) }.toMutableSet()
        pathCells.add(Position(5, 2))
        return Level(
            id = 1,
            name = "Manual Attack Test",
            gridWidth = 12,
            gridHeight = 8,
            startPositions = listOf(Position(0, 3)),
            targetPositions = listOf(Position(11, 3)),
            pathCells = pathCells,
            buildAreas = setOf(Position(5, 0)),
            attackerWaves = listOf(AttackerWave(listOf(AttackerType.GOBLIN))),
            initialCoins = 10000,
            healthPoints = 10,
        )
    }

    /** Creates a ready tower at (5,0) with one action left, plus an enemy at [enemyPosition]. */
    private fun setupState(
        towerType: DefenderType,
        enemyPosition: Position? = Position(5, 2),
    ): Triple<GameState, de.egril.defender.model.Defender, Int?> {
        val state = GameState(createTestLevel())
        val engine = GameEngine(state)
        assertTrue(engine.placeDefender(towerType, Position(5, 0)))
        val defender = state.defenders.first()
        defender.buildTimeRemaining.value = 0
        defender.actionsRemaining.value = 1
        var enemyId: Int? = null
        if (enemyPosition != null) {
            enemyId = 42
            state.attackers.add(
                Attacker(
                    id = enemyId,
                    type = AttackerType.GOBLIN,
                    position = mutableStateOf(enemyPosition),
                ),
            )
        }
        return Triple(state, defender, enemyId)
    }

    @Test
    fun singleTargetTowerSelectsVisibleEnemyInRange() {
        val (state, defender, enemyId) = setupState(DefenderType.BOW_TOWER)
        assertEquals(ManualAttackTarget.Attacker(enemyId!!), state.manualTargetAt(defender, Position(5, 2)))
        assertEquals(ManualAttackTarget.Attacker(enemyId), state.manualAttackTargetAt(defender, Position(5, 2)))
    }

    @Test
    fun emptyPathTileIsNotATargetForSingleTargetTower() {
        val (state, defender, _) = setupState(DefenderType.BOW_TOWER, enemyPosition = null)
        assertNull(state.manualTargetAt(defender, Position(5, 2)))
    }

    @Test
    fun tileOutOfRangeIsNeverATarget() {
        val (state, defender, _) = setupState(DefenderType.BOW_TOWER)
        val farPosition = Position(9, 3)
        assertNull(state.manualTargetAt(defender, farPosition))
        assertNull(state.manualAttackTargetAt(defender, farPosition))
    }

    @Test
    fun areaTowerTargetsEmptyEnemyOccupiableTileAsGround() {
        val (state, defender, _) = setupState(DefenderType.WIZARD_TOWER, enemyPosition = null)
        assertEquals(ManualAttackTarget.Ground(Position(5, 3)), state.manualAttackTargetAt(defender, Position(5, 3)))
    }

    @Test
    fun areaTowerCannotTargetTileWhereEnemiesCannotStand() {
        val (state, defender, _) = setupState(DefenderType.WIZARD_TOWER, enemyPosition = null)
        assertNull(state.manualAttackTargetAt(defender, Position(5, 0)))
    }

    @Test
    fun selectionStillWorksWhileTowerIsNotReady() {
        val (state, defender, enemyId) = setupState(DefenderType.BOW_TOWER)
        defender.buildTimeRemaining.value = 1
        assertEquals(ManualAttackTarget.Attacker(enemyId!!), state.manualTargetAt(defender, Position(5, 2)))
        assertNull(state.manualAttackTargetAt(defender, Position(5, 2)))
    }

    @Test
    fun attackNeedsRemainingActions() {
        val (state, defender, _) = setupState(DefenderType.BOW_TOWER)
        defender.actionsRemaining.value = 0
        assertNull(state.manualAttackTargetAt(defender, Position(5, 2)))
    }

    @Test
    fun mousePressIsNeverALongTap() {
        val tracker = ManualAttackGestureTracker()
        tracker.onPress(ctrlPressed = false, touch = false)
        tracker.onRelease()
        assertFalse(tracker.isLongTap)
    }

    @Test
    fun ctrlModifierIsRecordedOnPress() {
        val tracker = ManualAttackGestureTracker()
        tracker.onPress(ctrlPressed = true, touch = false)
        assertTrue(tracker.ctrlPressedOnLastPress)
        tracker.onRelease()
        tracker.onPress(ctrlPressed = false, touch = false)
        assertFalse(tracker.ctrlPressedOnLastPress)
    }

    @Test
    fun shortTouchTapIsNotALongTap() {
        val tracker = ManualAttackGestureTracker()
        tracker.onPress(ctrlPressed = false, touch = true)
        tracker.onRelease()
        assertFalse(tracker.isLongTap)
    }
}
