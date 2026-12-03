package de.egril.defender.editor

/** Maximum number of levels the placement proposal puts on one location. */
const val PLACEMENT_MAX_LEVELS_PER_LOCATION = 3

private const val PLACEMENT_CENTER = 500
private const val PLACEMENT_STEP = 80
private const val PLACEMENT_MIN_DISTANCE = 45
private const val PLACEMENT_MAX_SCALE = 4

private val PLACEMENT_DIRECTIONS =
    listOf(1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)

/**
 * One proposed placement of an unplaced level.
 *
 * @property predecessorLevelId level that must be won before this level (its prerequisite), or null if none
 * @property locationId id of the location the level is placed on (existing or newly created)
 * @property isNewLocation true if [locationId] is a location created by this proposal
 */
data class LevelPlacementSuggestion(
    val levelId: String,
    val levelTitle: String,
    val predecessorLevelId: String?,
    val predecessorTitle: String?,
    val locationId: String,
    val locationName: String,
    val isNewLocation: Boolean,
    val setsPrerequisite: Boolean,
)

/**
 * Result of [proposeLevelPlacement]: the suggestions plus the full data to write back.
 */
data class LevelPlacementProposal(
    val suggestions: List<LevelPlacementSuggestion>,
    val updatedLevels: List<EditorLevel>,
    val updatedWorldMap: WorldMapData,
)

/** Levels that are not assigned to any world map location, in the order of [levels]. */
fun findUnplacedLevels(
    levels: List<EditorLevel>,
    worldMap: WorldMapData,
): List<EditorLevel> {
    val placed = worldMap.locations.flatMap { it.levelIds }.toSet()
    return levels.filter { it.id !in placed }
}

/**
 * Proposes locations, world map positions, paths and prerequisites for unplaced levels.
 *
 * The sequence is [orderedLevelIds] without [excludedLevelIds]; placed levels in it act as anchors.
 * Each unplaced level gets a predecessor: its existing prerequisite if it has one, otherwise the
 * nearest earlier included level in the sequence, or the deepest placed "chain end" if there is none.
 * The level joins the predecessor's location while that location has room; otherwise a new location
 * is created next to it, connected by a road. Prerequisites are only added to levels that have none.
 * A new location for a level listed in [positionOverrides] is put at that point instead of an automatic one.
 */
fun proposeLevelPlacement(
    levels: List<EditorLevel>,
    worldMap: WorldMapData,
    orderedLevelIds: List<String> = levels.map { it.id },
    excludedLevelIds: Set<String> = emptySet(),
    positionOverrides: Map<String, WorldMapPoint> = emptyMap(),
): LevelPlacementProposal {
    val levelsById = levels.associateBy { it.id }
    val sequence =
        orderedLevelIds
            .distinct()
            .filter { it !in excludedLevelIds }
            .mapNotNull { levelsById[it] }
    val placedIds = worldMap.locations.flatMap { it.levelIds }.toSet()
    if (sequence.none { it.id !in placedIds }) return LevelPlacementProposal(emptyList(), emptyList(), worldMap)

    val locations = worldMap.locations.toMutableList()
    val paths = worldMap.paths.toMutableList()
    val locationOfLevel = mutableMapOf<String, String>()
    locations.forEach { loc -> loc.levelIds.forEach { locationOfLevel[it] = loc.id } }
    val levelIdsOfLocation = mutableMapOf<String, MutableList<String>>()
    locations.forEach { levelIdsOfLocation[it.id] = it.levelIds.toMutableList() }

    val updatedLevels = linkedMapOf<String, EditorLevel>()
    val suggestions = mutableListOf<LevelPlacementSuggestion>()
    var previousId: String? = findChainEnd(levels, locationOfLevel.keys)

    for (level in sequence) {
        if (level.id in locationOfLevel) {
            previousId = level.id
            continue
        }
        val hasPrerequisite = level.prerequisites.isNotEmpty()
        val predecessorId =
            if (hasPrerequisite) {
                level.prerequisites.sorted().firstOrNull { it in locationOfLevel } ?: level.prerequisites.sorted().first()
            } else {
                previousId
            }
        val predecessorLocationId = predecessorId?.let { locationOfLevel[it] }
        val attachTo =
            predecessorLocationId?.takeIf { (levelIdsOfLocation[it]?.size ?: 0) < PLACEMENT_MAX_LEVELS_PER_LOCATION }

        val locationId: String
        val isNew: Boolean
        if (attachTo != null) {
            locationId = attachTo
            isNew = false
            levelIdsOfLocation.getValue(attachTo).add(level.id)
            val index = locations.indexOfFirst { it.id == attachTo }
            locations[index] = locations[index].copy(levelIds = levelIdsOfLocation.getValue(attachTo).toList())
        } else {
            val origin = predecessorLocationId?.let { id -> locations.first { it.id == id }.position }
            val position =
                positionOverrides[level.id]
                    ?: freePosition(origin ?: WorldMapPoint(PLACEMENT_CENTER, PLACEMENT_CENTER), locations.map { it.position })
            locationId = uniqueLocationId("loc_${level.id}", locations.map { it.id })
            locations.add(
                WorldMapLocationData(
                    id = locationId,
                    name = level.title,
                    position = position,
                    levelIds = listOf(level.id),
                ),
            )
            levelIdsOfLocation[locationId] = mutableListOf(level.id)
            isNew = true
            if (predecessorLocationId != null && paths.none { connects(it, predecessorLocationId, locationId) }) {
                paths.add(WorldMapPathData(fromLocationId = predecessorLocationId, toLocationId = locationId))
            }
        }
        locationOfLevel[level.id] = locationId

        if (!hasPrerequisite && predecessorId != null) {
            updatedLevels[level.id] = level.copy(prerequisites = setOf(predecessorId))
        }

        suggestions +=
            LevelPlacementSuggestion(
                levelId = level.id,
                levelTitle = level.title,
                predecessorLevelId = predecessorId,
                predecessorTitle = predecessorId?.let { levelsById[it]?.title ?: it },
                locationId = locationId,
                locationName = locations.first { it.id == locationId }.name,
                isNewLocation = isNew,
                setsPrerequisite = !hasPrerequisite && predecessorId != null,
            )
        previousId = level.id
    }

    return LevelPlacementProposal(
        suggestions = suggestions,
        updatedLevels = updatedLevels.values.toList(),
        updatedWorldMap = WorldMapData(locations = locations, paths = paths),
    )
}

/** Which part of a [LevelPlacementProposal] is written: locations and positions, the sequence, or both. */
enum class LevelPlacementMode {
    BOTH,
    LOCATIONS_ONLY,
    ORDER_ONLY,
}

/**
 * Restricts [this] proposal to the changes selected by [mode].
 * [originalMap] is the world map before the proposal; it is kept unchanged for [LevelPlacementMode.ORDER_ONLY].
 */
fun LevelPlacementProposal.restrictTo(
    mode: LevelPlacementMode,
    originalMap: WorldMapData,
): LevelPlacementProposal =
    when (mode) {
        LevelPlacementMode.BOTH -> this
        LevelPlacementMode.LOCATIONS_ONLY -> copy(updatedLevels = emptyList())
        LevelPlacementMode.ORDER_ONLY -> copy(updatedWorldMap = originalMap)
    }

/** Writes the levels and world map of [proposal] to storage. */
fun EditorStorage.applyLevelPlacement(proposal: LevelPlacementProposal) {
    proposal.updatedLevels.forEach { saveLevel(it) }
    saveWorldMapData(proposal.updatedWorldMap)
}

/**
 * The placed level that ends the deepest prerequisite chain and is not a prerequisite of any other level.
 * Returns null if no level is placed yet.
 */
private fun findChainEnd(
    levels: List<EditorLevel>,
    placedIds: Set<String>,
): String? {
    val levelsById = levels.associateBy { it.id }
    val usedAsPrerequisite = levels.flatMap { it.prerequisites }.toSet()
    val memo = mutableMapOf<String, Int>()

    fun depth(
        id: String,
        visiting: MutableSet<String>,
    ): Int {
        memo[id]?.let { return it }
        if (!visiting.add(id)) return 0 // circular prerequisites: treat as depth 0
        val d = levelsById[id]?.prerequisites.orEmpty().maxOfOrNull { depth(it, visiting) + 1 } ?: 0
        visiting.remove(id)
        memo[id] = d
        return d
    }

    return levels
        .filter { it.id in placedIds && it.id !in usedAsPrerequisite }
        .maxByOrNull { depth(it.id, mutableSetOf()) }
        ?.id
}

private fun connects(
    path: WorldMapPathData,
    a: String,
    b: String,
): Boolean = (path.fromLocationId == a && path.toLocationId == b) || (path.fromLocationId == b && path.toLocationId == a)

private fun uniqueLocationId(
    base: String,
    existing: List<String>,
): String {
    if (base !in existing) return base
    var n = 2
    while ("${base}_$n" in existing) n++
    return "${base}_$n"
}

/**
 * Picks a point one step away from [origin] in the first direction that keeps a minimum distance
 * to all [existing] points. Falls back to the farther rings and finally to the first direction.
 */
private fun freePosition(
    origin: WorldMapPoint,
    existing: List<WorldMapPoint>,
): WorldMapPoint {
    for (scale in 1..PLACEMENT_MAX_SCALE) {
        for ((dx, dy) in PLACEMENT_DIRECTIONS) {
            val candidate =
                WorldMapPoint(
                    (origin.x + dx * PLACEMENT_STEP * scale).coerceIn(0, 1000),
                    (origin.y + dy * PLACEMENT_STEP * scale).coerceIn(0, 1000),
                )
            val free = existing.all { maxOf(kotlin.math.abs(it.x - candidate.x), kotlin.math.abs(it.y - candidate.y)) >= PLACEMENT_MIN_DISTANCE }
            if (free) return candidate
        }
    }
    val (dx, dy) = PLACEMENT_DIRECTIONS.first()
    return WorldMapPoint(
        (origin.x + dx * PLACEMENT_STEP).coerceIn(0, 1000),
        (origin.y + dy * PLACEMENT_STEP).coerceIn(0, 1000),
    )
}
