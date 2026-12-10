package de.egril.defender.game

import de.egril.defender.model.GameState
import de.egril.defender.model.InfoLogEntry
import de.egril.defender.model.InfoType
import de.egril.defender.model.isStandalone

/**
 * Opens an info that the game triggers by itself.
 *
 * The info joins the popup already open, so several infos share one popup. Each info is shown once
 * and recorded in the storybook; standalone infos are not recorded because they are reopened from the header.
 * A standalone info waits until no other info is open, and nothing is opened while a standalone info is shown.
 */
fun GameState.presentInfo(
    type: InfoType,
    mineId: Int? = null,
) {
    val current = infoState.value
    if (type in current.activeInfos || current.isShowingStandalone()) return
    if (type.isStandalone && current.shouldShowOverlay()) return
    if (type != InfoType.MINE_WARNING && current.hasSeen(type)) return

    infoState.value = current.addInfo(type, mineId)
    if (!type.isStandalone) {
        infoLog.add(InfoLogEntry(turn = turnNumber.value, type = type))
    }
}

/**
 * Closes all open info popups and releases the mine warning they report, if any.
 * Called when the player ends the turn, so popups do not carry over into the next turn.
 */
fun GameState.closeInfoPopups() {
    val current = infoState.value
    if (!current.shouldShowOverlay()) return

    current.mineWarningId?.let { mineWarnings.remove(it) }
    infoState.value = current.dismissInfo()
}
