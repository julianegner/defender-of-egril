package de.egril.defender.game

import de.egril.defender.model.ActiveSpellEffect
import de.egril.defender.model.Attacker
import de.egril.defender.model.AttackType
import de.egril.defender.model.Defender
import de.egril.defender.model.GameState
import de.egril.defender.model.Position
import de.egril.defender.model.SpellType
import de.egril.defender.model.hexDistanceTo

/**
 * The subset of player spells the winnability bot casts: heal, area and aimed damage, the instant-tower
 * mode and one-turn tower buffs (double level, double reach). The effects mirror the in-game spells, but
 * they are not shared with the UI, so keep them in sync when the in-game spell rules change.
 */
internal object BotSpells {
    private const val AREA_RADIUS = 2
    private const val AREA_DAMAGE = 50
    private const val AIMED_DAMAGE = 80
    private const val HEAL_AMOUNT = 3
    private const val HEAL_THRESHOLD = 3
    private const val MIN_TARGETS_FOR_AREA = 2
    private val BUFF_SPELLS = listOf(SpellType.DOUBLE_TOWER_LEVEL, SpellType.DOUBLE_TOWER_REACH)

    fun grantMana(
        state: GameState,
        mana: Int,
    ) {
        state.maxMana.value = mana
        state.currentMana.value = mana
    }

    fun canAffordInstantTower(state: GameState): Boolean = canAfford(state, SpellType.INSTANT_TOWER)

    fun spendInstantTower(state: GameState) = spend(state, SpellType.INSTANT_TOWER)

    /**
     * Casts heal when low on health, then area and aimed damage, then one-turn buffs on the tower that
     * covers the most enemies. Each spell is cast only when its mana is available.
     */
    fun castAvailable(
        state: GameState,
        engine: GameEngine,
    ) {
        if (state.healthPoints.value <= HEAL_THRESHOLD && canAfford(state, SpellType.HEAL)) {
            spend(state, SpellType.HEAL)
            state.healthPoints.value = (state.healthPoints.value + HEAL_AMOUNT).coerceAtMost(state.level.healthPoints)
        }

        if (canAfford(state, SpellType.ATTACK_AREA)) {
            val center = bestAreaCenter(state)
            if (center != null) {
                spend(state, SpellType.ATTACK_AREA)
                state.attackers
                    .filter { !it.isDefeated.value && it.position.value.hexDistanceTo(center) <= AREA_RADIUS }
                    .forEach { damage(state, it, AREA_DAMAGE) }
                engine.processDefeatedAttackers()
            }
        }

        if (canAfford(state, SpellType.ATTACK_AIMED)) {
            val target = frontAttacker(state)
            if (target != null) {
                spend(state, SpellType.ATTACK_AIMED)
                damage(state, target, AIMED_DAMAGE)
                engine.processDefeatedAttackers()
            }
        }

        for (spell in BUFF_SPELLS) {
            if (!canAfford(state, spell)) continue
            val tower = bestUnbuffedTower(state, engine, spell) ?: continue
            spend(state, spell)
            state.activeSpellEffects.add(
                ActiveSpellEffect(spell = spell, defenderId = tower.id, turnsRemaining = 1, castTurn = state.turnNumber.value),
            )
        }
    }

    private fun canAfford(
        state: GameState,
        spell: SpellType,
    ): Boolean = state.currentMana.value >= spell.manaCost

    private fun spend(
        state: GameState,
        spell: SpellType,
    ) {
        state.currentMana.value -= spell.manaCost
    }

    /** The ready attack tower that covers the most living enemies, skipping towers already buffed by [spell]. */
    private fun bestUnbuffedTower(
        state: GameState,
        engine: GameEngine,
        spell: SpellType,
    ): Defender? {
        val alive = state.attackers.filter { !it.isDefeated.value }
        return state.defenders
            .filter { it.isReady && it.type.attackType != AttackType.NONE }
            .filter { tower -> state.activeSpellEffects.none { it.spell == spell && it.defenderId == tower.id } }
            .map { tower ->
                val range = engine.getEffectiveRange(tower)
                tower to alive.count { it.position.value.hexDistanceTo(tower.position.value) <= range }
            }.filter { (_, covered) -> covered > 0 }
            .maxByOrNull { (_, covered) -> covered }
            ?.first
    }

    /** The enemy position with the most living attackers within [AREA_RADIUS], if that reaches [MIN_TARGETS_FOR_AREA]. */
    private fun bestAreaCenter(state: GameState): Position? {
        val alive = state.attackers.filter { !it.isDefeated.value }
        val best =
            alive
                .map { it.position.value }
                .distinct()
                .maxByOrNull { center -> alive.count { it.position.value.hexDistanceTo(center) <= AREA_RADIUS } }
                ?: return null
        val count = alive.count { it.position.value.hexDistanceTo(best) <= AREA_RADIUS }
        return if (count >= MIN_TARGETS_FOR_AREA) best else null
    }

    /** The living attacker closest to a level target, i.e. the one about to breach. */
    private fun frontAttacker(state: GameState): Attacker? =
        state.attackers
            .filter { !it.isDefeated.value && !state.isProtectedByObsidianProtector(it) }
            .minByOrNull { attacker -> state.level.targetPositions.minOfOrNull { attacker.position.value.hexDistanceTo(it) } ?: 0 }

    private fun damage(
        state: GameState,
        attacker: Attacker,
        amount: Int,
    ) {
        if (state.isProtectedByObsidianProtector(attacker)) return
        val effective = (amount - state.runeGlyphWardArmor(attacker)).coerceAtLeast(0)
        attacker.recordDamageTaken(minOf(attacker.currentHealth.value, effective))
        attacker.currentHealth.value = (attacker.currentHealth.value - effective).coerceAtLeast(0)
        if (attacker.currentHealth.value <= 0) attacker.isDefeated.value = true
    }
}
