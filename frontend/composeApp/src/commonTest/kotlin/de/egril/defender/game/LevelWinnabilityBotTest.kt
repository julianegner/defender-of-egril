package de.egril.defender.game

import de.egril.defender.model.AttackerType
import de.egril.defender.model.DefenderType
import de.egril.defender.model.Level
import de.egril.defender.model.PlannedEnemySpawn
import de.egril.defender.model.Position
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class LevelWinnabilityBotTest {
    private val pathRow = (0..10).map { Position(it, 4) }

    private fun level(
        coins: Int = 200,
        healthPoints: Int = 10,
        buildAreas: Set<Position> = (1..9).flatMap { x -> listOf(Position(x, 3), Position(x, 5)) }.toSet(),
        spawns: List<PlannedEnemySpawn> =
            listOf(
                PlannedEnemySpawn(AttackerType.GOBLIN, spawnTurn = 1, level = 1),
                PlannedEnemySpawn(AttackerType.GOBLIN, spawnTurn = 2, level = 1),
                PlannedEnemySpawn(AttackerType.ORK, spawnTurn = 3, level = 1),
            ),
        isSandbox: Boolean = false,
    ) = Level(
        id = 9100,
        name = "Winnability Test",
        gridWidth = 15,
        gridHeight = 10,
        startPositions = listOf(Position(10, 4)),
        targetPositions = listOf(Position(0, 4)),
        pathCells = pathRow.toSet(),
        buildAreas = buildAreas,
        attackerWaves = emptyList(),
        initialCoins = coins,
        healthPoints = healthPoints,
        directSpawnPlan = spawns,
        availableTowers = setOf(DefenderType.SPIKE_TOWER, DefenderType.BOW_TOWER),
        isSandbox = isSandbox,
    )

    @Test
    fun botWinsSimpleLevelWithBuildableTilesNextToPath() {
        BotTowerPreference.entries.forEach { preference ->
            val outcome = LevelWinnabilityBot.run(level(), preference)
            assertIs<BotRunOutcome.Won>(outcome, "Preference $preference should win the simple level")
        }
    }

    @Test
    fun botLosesWhenNoTowerCanBePlaced() {
        val outcome = LevelWinnabilityBot.run(level(buildAreas = emptySet(), healthPoints = 1), BotTowerPreference.BEST_COVERAGE)
        assertIs<BotRunOutcome.Lost>(outcome)
    }

    @Test
    fun botNeverWinsSandboxLevels() {
        val outcome = LevelWinnabilityBot.run(level(isSandbox = true), BotTowerPreference.BEST_COVERAGE)
        assertEquals(BotRunOutcome.Undecided, outcome)
    }

    @Test
    fun scaledStartCoinsTurnALosingRunIntoAWin() {
        val poor = level(coins = 40, healthPoints = 10)
        val richOutcome = LevelWinnabilityBot.run(poor, BotTowerPreference.BEST_COVERAGE, loadout = BotLoadout(coinMultiplier = 5.0))
        assertIs<BotRunOutcome.Won>(richOutcome)
        assertTrue(richOutcome.healthLeft in 0..10)
    }

    @Test
    fun minesAndSpellsLoadoutRunsWithoutErrorsOnLevelWithoutMines() {
        val loadout = BotLoadout(coinMultiplier = 3.0, healthMultiplier = 2.0, mines = true, spellMana = 200)
        val outcome = LevelWinnabilityBot.run(level(coins = 100), BotTowerPreference.BEST_COVERAGE, loadout = loadout)
        assertTrue(outcome is BotRunOutcome.Won || outcome is BotRunOutcome.Lost || outcome is BotRunOutcome.Undecided)
    }
}
