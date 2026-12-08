package de.egril.defender.ui.mousepointer

import androidx.compose.ui.input.pointer.PointerIcon
import de.egril.defender.ui.gameplay.GAME_HEX_RADIUS_DP
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Width of the attack pointer in pixels: the width of a pointy-top grid hexagon. */
val MANUAL_ATTACK_POINTER_WIDTH_PX: Int = (GAME_HEX_RADIUS_DP * sqrt(3f)).roundToInt()

/**
 * Cursor shown over a selected, attackable enemy (a further click performs the attack).
 *
 * With a custom mouse pointer active, [PointerIcon.Crosshair] is used as a marker: the platform
 * pointer layer replaces it with the attack pointer image (`mouse_pointer_attack.png`). Without a
 * custom pointer the system hand is shown instead.
 */
fun manualAttackPointerIcon(customPointerActive: Boolean): PointerIcon =
    if (customPointerActive) PointerIcon.Crosshair else PointerIcon.Hand
