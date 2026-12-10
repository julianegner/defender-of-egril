package de.egril.defender.model

/**
 * Types of single tutorial info popups that can be shown
 */
enum class InfoType {
    DRAGON_INFO, // Dragon behavior explanation
    GREED_INFO, // Dragon greed explanation (greed > 0)
    VERY_GREEDY_INFO, // Dragon very greedy explanation (greed > 5)
    MINE_WARNING, // Mine under threat from dragon
    ONE_HP_WARNING, // Warning when player starts with only 1 HP
    MAGICAL_TRAP_INFO, // Magical trap unlocked at wizard level 10
    EXTENDED_AREA_INFO, // Extended area attack unlocked at level 20 (wizard/alchemy)
    BARRICADE_INFO, // Barricade ability unlocked at level 10 (spike/spear towers)
    SPIKE_BARBS_INFO, // Spike barbs unlocked at level 10 (spike tower)
    WIZARD_FIRST_USE, // First time placing a wizard tower
    ALCHEMY_FIRST_USE, // First time placing an alchemy tower
    BALLISTA_FIRST_USE, // First time placing a ballista tower
    MINE_FIRST_USE, // First time placing a dwarven mine
    RIVER_INFO, // River, bridge, and raft mechanics explanation
    MINE_ON_RIVER_WARNING, // Warning when trying to place mine on river
    GREEN_WITCH_INFO, // Green witch healing ability explanation
    RED_WITCH_INFO, // Red witch tower disabling ability explanation
    AUTO_ATTACK_INFO, // Auto-attack feature explanation (first time available)
    SPECIAL_TOWERS_INFO, // Special towers info from level header (shown once per game)
    TOWER_INFO, // Tower info dialog (shown for selected tower)
    NONE, // No info to show
}

/**
 * Info popups that are never combined with other infos. They replace the whole overlay and are
 * only opened by an explicit player action (tower or special towers icon).
 */
val InfoType.isStandalone: Boolean
    get() = this == InfoType.TOWER_INFO || this == InfoType.SPECIAL_TOWERS_INFO

/**
 * One info popup as recorded in the storybook.
 */
data class InfoLogEntry(
    val turn: Int,
    val type: InfoType,
)

/**
 * State for managing info popups.
 * Several infos can be open at once; they are shown together in one combined popup ([activeInfos]).
 */
data class InfoState(
    val activeInfos: List<InfoType> = emptyList(), // Infos shown in the overlay, in display order
    val seenInfos: Set<InfoType> = emptySet(),
    val mineWarningId: Int? = null, // For mine warnings, track which mine
    val towerInfoId: Int? = null, // For tower info dialog, track which tower
) {
    /**
     * The first open info, or [InfoType.NONE] when no info is open
     */
    val currentInfo: InfoType
        get() = activeInfos.firstOrNull() ?: InfoType.NONE

    /**
     * Check if we should show the info overlay
     */
    fun shouldShowOverlay(): Boolean = activeInfos.isNotEmpty()

    /**
     * Check if a standalone info (see [isStandalone]) is currently open
     */
    fun isShowingStandalone(): Boolean = activeInfos.any { it.isStandalone }

    /**
     * Check if an info has been seen
     */
    fun hasSeen(type: InfoType): Boolean = type in seenInfos

    /**
     * Show a specific info type, replacing all infos that are currently open
     */
    fun showInfo(
        type: InfoType,
        mineId: Int? = null,
        towerId: Int? = null,
    ): InfoState =
        copy(
            activeInfos = listOf(type),
            mineWarningId = if (type == InfoType.MINE_WARNING) mineId else null,
            towerInfoId = if (type == InfoType.TOWER_INFO) towerId else null,
        )

    /**
     * Add an info to the combined popup. It is marked as seen so it is not triggered again.
     */
    fun addInfo(
        type: InfoType,
        mineId: Int? = null,
    ): InfoState {
        if (type in activeInfos) return this
        return copy(
            activeInfos = activeInfos + type,
            seenInfos = seenInfos + type,
            mineWarningId = if (type == InfoType.MINE_WARNING) mineId else mineWarningId,
        )
    }

    /**
     * Close all open infos and mark them as seen
     */
    fun dismissInfo(): InfoState =
        copy(
            activeInfos = emptyList(),
            seenInfos = seenInfos + activeInfos,
            mineWarningId = null,
            towerInfoId = null,
        )

    /**
     * Clear all seen infos (useful for testing or reset)
     */
    fun clearSeenInfos(): InfoState = copy(seenInfos = emptySet())
}
