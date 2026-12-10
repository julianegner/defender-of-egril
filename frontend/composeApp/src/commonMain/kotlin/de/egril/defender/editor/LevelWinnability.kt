package de.egril.defender.editor

import de.egril.defender.game.BotLoadout
import de.egril.defender.game.BotRunOutcome
import de.egril.defender.game.BotTowerPreference
import de.egril.defender.game.LevelWinnabilityBot
import de.egril.defender.model.AttackType
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

/** Outcome of [EditorStorage.checkLevelWinnability]. Only [Winnable] proves that a level can be won. */
sealed interface LevelWinnabilityResult {
    /** Sandbox levels cannot be won, so no check is run. */
    data object Sandbox : LevelWinnabilityResult

    /** The level fails the structural readiness checks, so it cannot be played at all. */
    data class NotReady(
        val issues: List<LevelReadinessIssue>,
    ) : LevelWinnabilityResult

    /** No attack tower can be bought with the starting coins. */
    data object NoAffordableTower : LevelWinnabilityResult

    /**
     * The bot won the level with [loadout], the first (easiest) resource setup in
     * [WINNABILITY_LOADOUTS] that let it win. [score] ranges from 0 to 100.
     */
    data class Winnable(
        val preference: BotTowerPreference,
        val turns: Int,
        val loadout: BotLoadout,
        val score: Int,
    ) : LevelWinnabilityResult

    /**
     * The bot could not win with any strategy up to [highestLoadout]. This is inconclusive: the bot does
     * not use manual tactics or the full ability trees, so a human may still win the level.
     */
    data class NotProven(
        val strategiesTried: Int,
        val highestLoadout: BotLoadout,
    ) : LevelWinnabilityResult
}

/**
 * Resource setups tried in increasing order of generosity. The first setup that lets the bot win sets
 * the score: an earlier setup scores higher.
 */
val WINNABILITY_LOADOUTS: List<BotLoadout> =
    listOf(
        BotLoadout(),
        BotLoadout(coinMultiplier = 1.5),
        BotLoadout(coinMultiplier = 2.0),
        BotLoadout(coinMultiplier = 3.0),
        BotLoadout(coinMultiplier = 5.0),
        BotLoadout(coinMultiplier = 10.0),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 2.0),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 3.0),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 5.0),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0, mines = true),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0, mines = true, spellMana = 100),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0, mines = true, spellMana = 200),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0, mines = true, spellMana = 300),
        BotLoadout(coinMultiplier = 10.0, healthMultiplier = 10.0, mines = true, spellMana = 500),
    )

/** Score is 80 for the easiest setup, falling linearly to 0 for the last one; up to 20 more for health left. */
private const val WINNABILITY_MAX_TIER_SCORE = 80
private const val WINNABILITY_HEALTH_BONUS = 20

internal fun winnabilityScore(
    loadoutIndex: Int,
    healthLeft: Int,
    maxHealth: Int,
): Int {
    val tierScore = WINNABILITY_MAX_TIER_SCORE * (WINNABILITY_LOADOUTS.size - loadoutIndex) / WINNABILITY_LOADOUTS.size
    val healthFraction = healthLeft.toDouble() / maxHealth.coerceAtLeast(1)
    return tierScore + (WINNABILITY_HEALTH_BONUS * healthFraction.coerceIn(0.0, 1.0)).roundToInt()
}

/**
 * Returns the stored simulation result if it still matches the level and map, otherwise null.
 * Does not run the bot.
 */
fun EditorStorage.cachedLevelWinnability(level: EditorLevel): LevelWinnabilityResult? {
    val record = level.winnabilityCheck ?: return null
    if (record.botVersion != WINNABILITY_BOT_VERSION) return null
    if (record.contentHash != level.winnabilityContentHash(getMap(level.mapId))) return null
    return record.toResult()
}

/** Returns [level] with the simulation outcome of [result] stored in it. Structural results leave it unchanged. */
fun EditorStorage.withWinnabilityRecord(
    level: EditorLevel,
    result: LevelWinnabilityResult,
): EditorLevel {
    val record = result.toRecord(level.winnabilityContentHash(getMap(level.mapId))) ?: return level
    return level.copy(winnabilityCheck = record)
}

/**
 * Checks whether [level] can be won: first the structural readiness rules, then a cheap affordability
 * check, then headless bot simulations. The bot tries every tower preference with each resource setup in
 * [WINNABILITY_LOADOUTS], from normal resources upwards, and stops at the first win. The result is a graded
 * score, not a yes/no. A stored result is reused unless [force] is set or the level or map changed.
 * Runs at the default difficulty. Callers should run this off the UI thread.
 */
fun EditorStorage.checkLevelWinnability(
    level: EditorLevel,
    force: Boolean = false,
    onRun: ((RunProgress) -> Unit)? = null,
): LevelWinnabilityResult {
    if (!force) cachedLevelWinnability(level)?.let { return it }
    if (level.isSandbox) return LevelWinnabilityResult.Sandbox

    val readinessIssues = getLevelReadinessIssues(level)
    if (readinessIssues.isNotEmpty()) return LevelWinnabilityResult.NotReady(readinessIssues)

    val numericId =
        -level.id
            .hashCode()
            .absoluteValue
            .coerceAtLeast(1)
    val gameLevel =
        convertToGameLevel(level, numericId)
            ?: return LevelWinnabilityResult.NotReady(listOf(LevelReadinessIssue.MapMissing))

    val canAffordAttackTower =
        gameLevel.availableTowers.any { type ->
            type.attackType != AttackType.NONE && type.baseCost <= gameLevel.initialCoins
        }
    if (!canAffordAttackTower) return LevelWinnabilityResult.NoAffordableTower

    var attempts = 0
    val totalRuns = WINNABILITY_LOADOUTS.size * BotTowerPreference.entries.size
    val coverage = LevelWinnabilityBot.BotCoverageCache()
    WINNABILITY_LOADOUTS.forEachIndexed { index, loadout ->
        BotTowerPreference.entries.forEach { preference ->
            attempts++
            onRun?.invoke(RunProgress(attempts, totalRuns, index, loadout, preference))
            val outcome = LevelWinnabilityBot.run(gameLevel, preference, loadout = loadout, coverage = coverage)
            if (outcome is BotRunOutcome.Won) {
                val score = winnabilityScore(index, outcome.healthLeft, gameLevel.healthPoints)
                return LevelWinnabilityResult.Winnable(preference, outcome.turns, loadout, score)
            }
        }
    }
    return LevelWinnabilityResult.NotProven(attempts, WINNABILITY_LOADOUTS.last())
}

/** Progress of a check: run [run] of [totalRuns], using [preference] and the resource setup at [loadoutIndex]. */
data class RunProgress(
    val run: Int,
    val totalRuns: Int,
    val loadoutIndex: Int,
    val loadout: BotLoadout,
    val preference: BotTowerPreference,
)
