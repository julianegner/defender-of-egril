package de.egril.defender.game

import androidx.compose.runtime.mutableStateOf
import de.egril.defender.model.Attacker
import de.egril.defender.model.AttackerType
import de.egril.defender.model.GameState
import de.egril.defender.model.Level
import de.egril.defender.model.Position
import kotlin.test.Test
import kotlin.test.assertEquals

class SnotlingOverflowTest {
    private val maxPerTile = 250

    private fun corridorLevel(): Level =
        Level(
            id = 2,
            name = "Snotling Overflow Test",
            gridWidth = 9,
            gridHeight = 4,
            startPositions = listOf(Position(0, 0)),
            targetPositions = listOf(Position(8, 0)),
            pathCells = (0 until 9).map { x -> Position(x, 0) }.toSet(),
            attackerWaves = emptyList(),
            initialCoins = 100,
            healthPoints = 10,
        )

    private fun addAttacker(
        state: GameState,
        type: AttackerType,
        position: Position,
        health: Int,
    ): Attacker {
        val attacker =
            Attacker(
                id = state.nextAttackerId.value++,
                type = type,
                position = mutableStateOf(position),
                level = mutableStateOf(1),
                currentTarget = mutableStateOf(Position(8, 0)),
            )
        attacker.currentHealth.value = health
        state.attackers.add(attacker)
        return attacker
    }

    private fun snotlingsAt(
        state: GameState,
        position: Position,
    ): Int =
        state.attackers
            .filter { !it.isDefeated.value && it.type == AttackerType.SNOTLING && it.position.value == position }
            .sumOf { it.currentHealth.value }

    @Test
    fun overflowSpreadsToFreeNeighborsAndTheRestStaysOnOrigin() {
        val state = GameState(corridorLevel())
        val abilities = EnemyAbilitySystem(state, PathfindingSystem(state))
        val origin = addAttacker(state, AttackerType.SNOTLING, Position(4, 0), 300)

        abilities.processSnotlingGrowth()

        // 300 grows to 375, so 125 overflow; both free neighbors take part of it and the rest stays on origin.
        assertEquals(375, origin.currentHealth.value + snotlingsAt(state, Position(3, 0)) + snotlingsAt(state, Position(5, 0)))
        assertEquals(375 - 125, origin.currentHealth.value)
        assertEquals(125, snotlingsAt(state, Position(3, 0)) + snotlingsAt(state, Position(5, 0)))
    }

    @Test
    fun overflowStaysOnOriginWhenNeighborsAreOccupiedByOtherUnits() {
        val state = GameState(corridorLevel())
        val abilities = EnemyAbilitySystem(state, PathfindingSystem(state))
        val origin = addAttacker(state, AttackerType.SNOTLING, Position(4, 0), 300)
        addAttacker(state, AttackerType.GOBLIN, Position(3, 0), 20)
        addAttacker(state, AttackerType.GOBLIN, Position(5, 0), 20)

        abilities.processSnotlingGrowth()

        assertEquals(330, origin.currentHealth.value, "A stuck tile grows by 1.1 only, so 300 becomes 330 and nothing is spread")
    }

    @Test
    fun stuckStackIsCappedAtHardMaximum() {
        val state = GameState(corridorLevel())
        val abilities = EnemyAbilitySystem(state, PathfindingSystem(state))
        val origin = addAttacker(state, AttackerType.SNOTLING, Position(4, 0), 1000)
        addAttacker(state, AttackerType.GOBLIN, Position(3, 0), 20)
        addAttacker(state, AttackerType.GOBLIN, Position(5, 0), 20)

        abilities.processSnotlingGrowth()

        assertEquals(999, origin.currentHealth.value)
    }

    @Test
    fun saturatedNeighborsDoNotBounceOverflowAndNoSnotlingIsLost() {
        val state = GameState(corridorLevel())
        val abilities = EnemyAbilitySystem(state, PathfindingSystem(state))
        addAttacker(state, AttackerType.SNOTLING, Position(3, 0), maxPerTile)
        addAttacker(state, AttackerType.SNOTLING, Position(4, 0), 300)
        addAttacker(state, AttackerType.SNOTLING, Position(5, 0), maxPerTile)

        abilities.processSnotlingGrowth()

        // Each stack grows once. Overflow only moves snotlings, so the total is the sum of grown counts;
        // the origin is stuck between two full stacks and grows by 1.1.
        val total =
            state.attackers
                .filter { !it.isDefeated.value && it.type == AttackerType.SNOTLING }
                .sumOf { it.currentHealth.value }
        assertEquals(312 + 330 + 312, total, "Snotlings must be neither created nor lost")
    }
}
