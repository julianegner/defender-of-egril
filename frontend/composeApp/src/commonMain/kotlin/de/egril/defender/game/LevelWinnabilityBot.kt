package de.egril.defender.game

import de.egril.defender.model.AttackType
import de.egril.defender.model.DefenderType
import de.egril.defender.model.GameState
import de.egril.defender.model.Level
import de.egril.defender.model.Position
import kotlin.math.roundToInt

/** How the bot ranks affordable towers against each candidate tile. */
enum class BotTowerPreference {
    /** Highest path coverage first, cheaper towers break ties. */
    BEST_COVERAGE,

    /** Path coverage per coin spent, favouring efficient towers. */
    COVERAGE_PER_COST,

    /** Cheapest affordable tower first, so the bot builds as many towers as possible. */
    CHEAPEST,
}

/** Result of one headless bot run. [Undecided] means the bot neither won nor lost within the turn limit. */
sealed interface BotRunOutcome {
    data class Won(
        val turns: Int,
        val healthLeft: Int,
    ) : BotRunOutcome

    data object Lost : BotRunOutcome

    data object Undecided : BotRunOutcome
}

/**
 * Extra resources the bot may start with. [coinMultiplier] and [healthMultiplier] scale the level's
 * start values; [mines] lets the bot build and dig Dwarven Mines; [spellMana] gives it that much mana for
 * spells (0 disables spells).
 */
data class BotLoadout(
    val coinMultiplier: Double = 1.0,
    val healthMultiplier: Double = 1.0,
    val mines: Boolean = false,
    val spellMana: Int = 0,
)

/**
 * Plays a [Level] headlessly with a simple greedy policy, using the same engine call sequence as the
 * UI turn loop but without animation delays.
 *
 * The bot places attack towers, upgrades them with spare coins and optionally builds and digs mines or
 * casts a few spells. It cannot use the other spells, manual tactics or the ability trees. So
 * [BotRunOutcome.Undecided] does not prove that a level is unwinnable.
 */
object LevelWinnabilityBot {
    const val MAX_TURNS = 200

    private const val MAX_PLACEMENTS_PER_PHASE = 200
    private const val MAX_BOT_TOWER_LEVEL = 3
    private const val MAX_MINES = 2
    private const val MINE_START_TURN = 2
    private const val MAX_DIGS_PER_TURN = 10

    fun run(
        level: Level,
        preference: BotTowerPreference,
        loadout: BotLoadout = BotLoadout(),
        maxTurns: Int = MAX_TURNS,
        coverage: BotCoverageCache = BotCoverageCache(),
    ): BotRunOutcome {
        // Sandbox levels can never be won, so simulating them is pointless.
        if (level.isSandbox) return BotRunOutcome.Undecided

        val state = GameState(withScaledResources(level, loadout))
        state.initializePrePlacedElements()
        val spellsEnabled = loadout.spellMana > 0
        if (spellsEnabled) BotSpells.grantMana(state, loadout.spellMana)
        val engine = GameEngine(state)
        val placement = PlacementPlan(state.level, preference, coverage)

        placement.placeTowers(state, engine, useInstantTowers = false)
        engine.startFirstPlayerTurn()

        while (state.turnNumber.value < maxTurns) {
            if (state.isLevelWon()) return won(state)
            if (state.isLevelLost()) return BotRunOutcome.Lost

            placement.placeTowers(state, engine, useInstantTowers = spellsEnabled)
            if (loadout.mines) {
                placeMine(state, engine)
                digWithMines(state, engine)
            }
            upgradeTowers(state, engine)
            if (spellsEnabled) BotSpells.castAvailable(state, engine)
            engine.autoDefenderAttacks()
            playEnemyTurn(state, engine)
        }
        return if (state.isLevelWon()) won(state) else BotRunOutcome.Undecided
    }

    private fun won(state: GameState): BotRunOutcome.Won =
        BotRunOutcome.Won(turns = state.turnNumber.value, healthLeft = state.healthPoints.value)

    private fun withScaledResources(
        level: Level,
        loadout: BotLoadout,
    ): Level {
        if (loadout.coinMultiplier == 1.0 && loadout.healthMultiplier == 1.0) return level
        return level.copy(
            initialCoins = (level.initialCoins * loadout.coinMultiplier).roundToInt(),
            healthPoints = (level.healthPoints * loadout.healthMultiplier).roundToInt().coerceAtLeast(1),
        )
    }

    /** Spends spare coins on upgrades for ready towers, cheapest upgrade first, up to [MAX_BOT_TOWER_LEVEL]. */
    private fun upgradeTowers(
        state: GameState,
        engine: GameEngine,
    ) {
        var upgraded = true
        while (upgraded) {
            upgraded = false
            val candidate =
                state.defenders
                    .filter { it.isReady && it.type.attackType != AttackType.NONE && it.level.value < MAX_BOT_TOWER_LEVEL }
                    .filter { state.canUpgradeDefender(it) }
                    .minByOrNull { it.upgradeCost }
            if (candidate != null && engine.upgradeDefender(candidate.id)) upgraded = true
        }
    }

    /** Builds at most [MAX_MINES] mines from income, on build tiles, once the game has started. */
    private fun placeMine(
        state: GameState,
        engine: GameEngine,
    ) {
        if (state.turnNumber.value < MINE_START_TURN) return
        if (state.defenders.count { it.type == DefenderType.DWARVEN_MINE } >= MAX_MINES) return
        if (DefenderType.DWARVEN_MINE !in state.level.availableTowers) return
        if (state.coins.value < DefenderType.DWARVEN_MINE.baseCost) return
        val position =
            state.level.buildAreas
                .sortedWith(compareBy({ it.y }, { it.x }))
                .firstOrNull { engine.canPlaceDefenderAt(DefenderType.DWARVEN_MINE, it) }
                ?: return
        engine.placeDefender(DefenderType.DWARVEN_MINE, position)
    }

    private fun digWithMines(
        state: GameState,
        engine: GameEngine,
    ) {
        state.defenders
            .filter { it.type == DefenderType.DWARVEN_MINE && it.isReady }
            .forEach { mine ->
                var digs = 0
                while (mine.actionsRemaining.value > 0 && digs < MAX_DIGS_PER_TURN && engine.performMineDig(mine.id) != null) {
                    digs++
                }
            }
    }

    /** Same order as the UI enemy turn, minus animation delays. */
    private fun playEnemyTurn(
        state: GameState,
        engine: GameEngine,
    ) {
        engine.startEnemyTurn()
        if (state.scriptedVictory.value) return

        val movements = engine.calculateEnemyTurnMovements()
        for (step in movements.allMovementSteps) {
            for ((attackerId, newPosition) in step) {
                engine.applyMovement(attackerId, newPosition)
            }
        }
        movements.attackersStoppedByBarricade.forEach { (attacker, position) ->
            engine.attackBarricade(position, attacker)
        }

        engine.spawnEnemyTurnAttackers()
        for (step in engine.calculateNewlySpawnedMovements()) {
            for ((attackerId, newPosition) in step) {
                engine.applyMovement(attackerId, newPosition)
            }
        }

        engine.completeEnemyTurn()
        engine.applyPendingMorvathFog()
        engine.processPendingSnotlingCannonArrivals()
        engine.processPendingBargeDeletions()
    }

    /**
     * Precomputes how many enemy path cells each grid tile covers for each tower type, so the
     * per-placement search only needs cheap lookups.
     */
    private class PlacementPlan(
        level: Level,
        private val preference: BotTowerPreference,
        cache: BotCoverageCache,
    ) {
        private val towerTypes: List<DefenderType> =
            level.availableTowers
                .filter { it.attackType != AttackType.NONE && it.baseCost > 0 }
                .sortedBy { it.ordinal }

        // Per type, candidates sorted by coverage (highest first). The score only depends on coverage and
        // the type, so the first legal candidate of each type is that type's best choice.
        private val candidates: Map<DefenderType, List<Pair<Position, Int>>> =
            towerTypes.associateWith { type -> cache.candidates(level, type) }

        fun placeTowers(
            state: GameState,
            engine: GameEngine,
            useInstantTowers: Boolean,
        ) {
            repeat(MAX_PLACEMENTS_PER_PHASE) {
                val choice = bestChoice(state, engine) ?: return
                val instant = useInstantTowers && BotSpells.canAffordInstantTower(state)
                if (!engine.placeDefender(choice.first, choice.second, instantDeploy = instant)) return
                if (instant) BotSpells.spendInstantTower(state)
            }
        }

        private fun bestChoice(
            state: GameState,
            engine: GameEngine,
        ): Pair<DefenderType, Position>? {
            var best: Pair<DefenderType, Position>? = null
            var bestScore = Double.NEGATIVE_INFINITY
            for (type in towerTypes) {
                if (state.coins.value < type.baseCost) continue
                val (position, covered) =
                    candidates.getValue(type).firstOrNull { (position, _) -> engine.canPlaceDefenderAt(type, position) }
                        ?: continue
                val score = score(type, covered)
                if (score > bestScore) {
                    bestScore = score
                    best = type to position
                }
            }
            return best
        }

        private fun score(
            type: DefenderType,
            covered: Int,
        ): Double =
            when (preference) {
                BotTowerPreference.BEST_COVERAGE -> covered - type.baseCost * 0.001
                BotTowerPreference.COVERAGE_PER_COST -> covered.toDouble() / type.baseCost
                BotTowerPreference.CHEAPEST -> -type.baseCost * 1000.0 + covered
            }
    }

    /**
     * Shares the per-level tower coverage between the runs of one check. Coverage is the same for every
     * run of a level, and computing it means scanning every grid tile against every path cell.
     */
    class BotCoverageCache {
        private val byKey = HashMap<String, List<Pair<Position, Int>>>()

        internal fun candidates(
            level: Level,
            type: DefenderType,
        ): List<Pair<Position, Int>> {
            val key = "${level.id}|${type.name}|${level.gridWidth}x${level.gridHeight}|${level.pathCells.hashCode()}"
            return byKey.getOrPut(key) { coverageOf(type, level).entries.map { it.key to it.value }.sortedByDescending { it.second } }
        }

        private fun coverageOf(
            type: DefenderType,
            level: Level,
        ): Map<Position, Int> {
            val minDistance = maxOf(1, type.minRange)
            val pathCells = level.pathCells
            // Tower bases can be barricades on any tile (no BUILD_AREA needed), so every grid tile is a candidate.
            // canPlaceDefenderAt decides which candidates are actually legal.
            val result = LinkedHashMap<Position, Int>()
            for (x in 0 until level.gridWidth) {
                for (y in 0 until level.gridHeight) {
                    val position = Position(x, y)
                    val covered =
                        pathCells.count { path ->
                            position.distanceTo(path) in minDistance..type.baseRange
                        }
                    if (covered > 0) result[position] = covered
                }
            }
            return result
        }
    }
}
