package de.egril.defender.ui.gameplay

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import de.egril.defender.game.canManuallyTargetAttacker
import de.egril.defender.model.AttackType
import de.egril.defender.model.Defender
import de.egril.defender.model.FieldEffectType
import de.egril.defender.model.GameState
import de.egril.defender.model.Position
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Press duration from which a tap counts as a long tap (mobile / mobile web attack gesture). */
internal val LONG_TAP_THRESHOLD: Duration = 500.milliseconds

/**
 * Records the modifier state and press duration of the most recent pointer press.
 * Read from the click handler, which runs after the release, to decide whether a click
 * should directly trigger an attack.
 */
internal class ManualAttackGestureTracker {
    var ctrlPressedOnLastPress: Boolean = false
    var touchPressedOnLastPress: Boolean = false
        private set
    private var pressMark: TimeSource.Monotonic.ValueTimeMark? = null
    var lastPressDuration: Duration = Duration.ZERO
        private set

    fun onPress(
        ctrlPressed: Boolean,
        touch: Boolean,
    ) {
        ctrlPressedOnLastPress = ctrlPressed
        touchPressedOnLastPress = touch
        pressMark = TimeSource.Monotonic.markNow()
    }

    fun onRelease() {
        lastPressDuration = pressMark?.elapsedNow() ?: Duration.ZERO
        pressMark = null
    }

    /** A long touch press. Mouse long-presses do not count, so desktop mouse use is unaffected. */
    val isLongTap: Boolean get() = touchPressedOnLastPress && lastPressDuration >= LONG_TAP_THRESHOLD
}

/**
 * Observes pointer presses without consuming them, so taps and map panning keep working.
 */
internal fun Modifier.manualAttackGestureTracking(tracker: ManualAttackGestureTracker): Modifier =
    pointerInput(tracker) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                when (event.type) {
                    PointerEventType.Press ->
                        tracker.onPress(
                            ctrlPressed = event.keyboardModifiers.isCtrlPressed,
                            touch = event.changes.firstOrNull()?.type == PointerType.Touch,
                        )
                    PointerEventType.Release -> tracker.onRelease()
                    else -> Unit
                }
            }
        }
    }

internal sealed interface ManualAttackTarget {
    data class Attacker(
        val attackerId: Int,
    ) : ManualAttackTarget

    data class Ground(
        val position: Position,
    ) : ManualAttackTarget
}

/**
 * Single source of the manual targeting rules, used by both the map selection and the
 * attack gestures. Returns what a tower selecting or attacking [position] would target, or
 * null when [position] is not a valid target. Does not check whether the tower can act.
 *
 * - AREA/LASTING towers target any enemy-occupiable tile in range; a visible enemy is the attacker.
 * - Single-target towers target a visible enemy, an active bridge, an inactive gargoyle or shadow fog.
 */
internal fun GameState.manualTargetAt(
    defender: Defender,
    position: Position,
): ManualAttackTarget? {
    val range = effectiveRange(defender)
    val distance = defender.position.value.distanceTo(position)
    if (distance < defender.type.minRange || distance > range) return null

    val hasShadowFog = fieldEffects.any { it.type == FieldEffectType.SHADOW_FOG && it.position == position }
    val attacker = attackers.find { it.position.value == position && !it.isDefeated.value }
    val visibleAttacker = attacker?.takeIf { !hasShadowFog && canManuallyTargetAttacker(it) }

    val isAreaAttack = defender.type.attackType == AttackType.AREA || defender.type.attackType == AttackType.LASTING
    if (isAreaAttack) {
        if (!level.isEnemyOccupiable(position)) return null
        return visibleAttacker?.let { ManualAttackTarget.Attacker(it.id) } ?: ManualAttackTarget.Ground(position)
    }

    if (visibleAttacker != null) return ManualAttackTarget.Attacker(visibleAttacker.id)
    val bridgeAtPosition = getBridgeAt(position)
    val inactiveGargoyle = gargoyles.any { it.position.value == position && !it.isActive.value }
    val isBlindTarget = bridgeAtPosition?.isActive == true || inactiveGargoyle || hasShadowFog
    return if (isBlindTarget) ManualAttackTarget.Ground(position) else null
}

/**
 * Resolves the target a manual attack at [position] would hit. Adds the readiness checks
 * on top of [manualTargetAt] because only a tower that can act may attack.
 */
internal fun GameState.manualAttackTargetAt(
    defender: Defender,
    position: Position,
): ManualAttackTarget? {
    if (defender.type.attackType == AttackType.NONE || !defender.isReady || defender.actionsRemaining.value <= 0) {
        return null
    }
    val target = manualTargetAt(defender, position) ?: return null
    if (target is ManualAttackTarget.Attacker) {
        val attacker = attackers.find { it.id == target.attackerId } ?: return null
        if (!defender.canAttack(attacker, effectiveRange(defender))) return null
    }
    return target
}
