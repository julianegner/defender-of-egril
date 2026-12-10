package de.egril.defender.editor

import de.egril.defender.model.AttackerType
import de.egril.defender.model.BridgeType
import de.egril.defender.model.DEFAULT_AUTO_TOWER_BASE_EXTRA_COST
import de.egril.defender.model.DefenderType
import de.egril.defender.model.LevelEvents
import de.egril.defender.model.LevelSupports
import de.egril.defender.model.Position
import de.egril.defender.model.SpawnPointType
import de.egril.defender.model.SpawnSequenceEntry
import de.egril.defender.model.TargetType
import de.egril.defender.model.allSpawnEntries
import de.egril.defender.model.enemyCounts
import de.egril.defender.model.isRealVillain
import de.egril.defender.ui.common.LevelInfoEnemiesLevelData

const val DEFAULT_MAP_TOOLING_INFO = "procedural generation"

/**
 * Represents tile types in the map editor
 */
enum class TileType {
    PATH, // Path where enemies walk
    BUILD_AREA, // Area where towers can be built (adjacent to path)
    NO_PLAY, // Not playable area
    SPAWN_POINT, // Enemy spawn points
    TARGET, // Target position
    RIVER, // River tile (movable with bridges)
}

/**
 * Reasons why [EditorMap.validateReadyToUse] can fail, used to explain to the user in the UI why a
 * map is currently shown as "not ready" (see [EditorMap.getValidationIssues]).
 */
enum class MapValidationIssue {
    INVALID_MAP_DATA, // The map file could not be parsed correctly (e.g. corrupted/legacy data)
    UNSUPPORTED_SIZE, // Map dimensions exceed MapSizeLimits
    NO_SPAWN_POINT,
    NO_TARGET,
    NO_BUILDABLE_TILES, // No BUILD_AREA/river tiles and allowNoBuildableTiles is not set
    NO_PATH_FROM_SPAWN_TO_TARGET,
    ROTATABLE_ZONE_TOO_SMALL, // A movable zone flagged rotatable has fewer than MIN_ROTATABLE_REGION_TILES tiles
}

/**
 * Optional metadata for a TARGET tile in the map editor.
 * Mirrors [de.egril.defender.model.TargetInfo] but lives in the editor layer.
 */
data class EditorTargetInfo(
    val name: String = "", // Display name shown on the tile (e.g. "Marketplace")
    val type: TargetType = TargetType.STANDARD, // How the target behaves when reached
)

/**
 * Map data for the editor
 */
data class EditorMap(
    val id: String,
    val name: String = "",
    val nameKey: String? = null, // Optional string resource key for translation (e.g., "map_spiral_challenge")
    val width: Int,
    val height: Int,
    val tiles: Map<String, TileType>, // "x,y" -> TileType
    val readyToUse: Boolean = false, // True if map has valid path from spawn to target
    val worldMapPosition: Position? = null, // Position on world map (x,y as permille 0-1000, null = auto-calculate)
    val riverTiles: Map<String, de.egril.defender.model.RiverTile> = emptyMap(), // "x,y" -> RiverTile (for tiles with TileType.RIVER)
    val isOfficial: Boolean = false, // True if map is from official repository (read-only in editor)
    val author: String = "", // Optional author name
    val isCommunity: Boolean = false, // True if map is a community-shared map from the backend
    val communityAuthorUsername: String = "", // Username of the community author (only set if isCommunity == true)
    val targetInfoMap: Map<String, EditorTargetInfo> = emptyMap(), // "x,y" -> EditorTargetInfo for TARGET tiles
    val spawnPointInfoMap: Map<String, SpawnPointType> = emptyMap(), // "x,y" -> SpawnPointType for SPAWN_POINT tiles (LAND or WATER)
    val mapToolingInfo: String = DEFAULT_MAP_TOOLING_INFO, // Free-form map tooling text; known standard values are localized at runtime
    val allowNoBuildableTiles: Boolean = false, // True if a map may be ready without any BUILD_AREA tiles
    val allowNoDirectPath: Boolean = false, // True if this map may have no direct spawn-to-target path (portals added in level editor will bridge the gap)
    val tileZones: List<de.egril.defender.model.TileZone> = emptyList(), // Alternative terrain states (tides, shifting rivers) switched by level events
    val isValid: Boolean = true,
) {
    fun hasSupportedSize(): Boolean = MapSizeLimits.isWithinLimits(width, height)

    /** Movable zones flagged rotatable that are too small to rotate without drifting. */
    fun rotatableZonesTooSmall(): List<de.egril.defender.model.TileZone> = tileZones.filter { it.movable && it.rotatable && it.tiles.size < de.egril.defender.model.MIN_ROTATABLE_REGION_TILES }

    fun canRenderMinimap(): Boolean = isValid && hasSupportedSize()

    fun getTileType(
        x: Int,
        y: Int,
    ): TileType = tiles["$x,$y"] ?: TileType.NO_PLAY

    fun getSpawnPoints(): List<Position> =
        tiles
            .filter { it.value == TileType.SPAWN_POINT }
            .map {
                val parts = it.key.split(",")
                Position(parts[0].toInt(), parts[1].toInt())
            }

    /**
     * Returns the type of a spawn point at [position].
     * Defaults to LAND when no explicit metadata exists (backward compatible).
     */
    fun getSpawnPointType(position: Position): SpawnPointType = spawnPointInfoMap["${position.x},${position.y}"] ?: SpawnPointType.LAND

    /**
     * Returns spawn points compatible with [attackerType] based on LAND/WATER flags.
     */
    fun getCompatibleSpawnPoints(attackerType: AttackerType): List<Position> {
        val spawnPoints = getSpawnPoints()
        return spawnPoints.filter { pos ->
            when (getSpawnPointType(pos)) {
                SpawnPointType.WATER -> attackerType.canSpawnOnWater
                SpawnPointType.LAND -> attackerType.canSpawnOnLand
            }
        }
    }

    fun getTarget(): Position? = getTargets().firstOrNull()

    fun getTargets(): List<Position> =
        tiles
            .filter { it.value == TileType.TARGET }
            .map {
                val parts = it.key.split(",")
                Position(parts[0].toInt(), parts[1].toInt())
            }

    fun getPathCells(): Set<Position> =
        tiles
            .filter { it.value == TileType.PATH }
            .map {
                val parts = it.key.split(",")
                Position(parts[0].toInt(), parts[1].toInt())
            }.toSet()

    fun getBuildAreas(): Set<Position> =
        tiles
            .filter { it.value == TileType.BUILD_AREA }
            .map {
                val parts = it.key.split(",")
                Position(parts[0].toInt(), parts[1].toInt())
            }.toSet()

    fun hasBuildAreas(): Boolean = getBuildAreas().isNotEmpty()

    fun hasBuildablePlacementTiles(): Boolean = hasBuildAreas() || getRiverCells().isNotEmpty()

    fun getRiverCells(): Set<Position> =
        tiles
            .filter { it.value == TileType.RIVER }
            .map {
                val parts = it.key.split(",")
                Position(parts[0].toInt(), parts[1].toInt())
            }.toSet()

    fun getRiverTile(
        x: Int,
        y: Int,
    ): de.egril.defender.model.RiverTile? = riverTiles["$x,$y"]

    /**
     * Get all river tiles as a map keyed by Position
     */
    fun getRiverTilesMap(): Map<Position, de.egril.defender.model.RiverTile> =
        riverTiles.mapKeys { (key, _) ->
            val parts = key.split(",")
            Position(parts[0].toInt(), parts[1].toInt())
        }

    /**
     * Returns every reason [validateReadyToUse] would currently fail for, so the UI can explain to
     * the user why a map is not ready instead of just showing a plain "not ready" flag.
     * An empty result is equivalent to `validateReadyToUse(includeRiversAsWalkable) == true`.
     */
    fun getValidationIssues(includeRiversAsWalkable: Boolean = true): List<MapValidationIssue> {
        val issues = mutableListOf<MapValidationIssue>()
        if (!isValid) issues += MapValidationIssue.INVALID_MAP_DATA
        if (!hasSupportedSize()) issues += MapValidationIssue.UNSUPPORTED_SIZE
        if (rotatableZonesTooSmall().isNotEmpty()) issues += MapValidationIssue.ROTATABLE_ZONE_TOO_SMALL
        if (!canRenderMinimap()) return issues

        val spawnPoints = getSpawnPoints()
        val targets = getTargets()
        val hasSpawnPoint = spawnPoints.isNotEmpty()
        val hasTarget = targets.isNotEmpty()
        if (!hasSpawnPoint) issues += MapValidationIssue.NO_SPAWN_POINT
        if (!hasTarget) issues += MapValidationIssue.NO_TARGET
        if (!hasBuildablePlacementTiles() && !allowNoBuildableTiles) issues += MapValidationIssue.NO_BUILDABLE_TILES

        if (!hasSpawnPoint || !hasTarget || allowNoDirectPath) return issues

        val requiredSpawns = spawnPoints.filter { getSpawnPointType(it) != SpawnPointType.WATER }
        if (requiredSpawns.isEmpty()) return issues

        val traversableCells = getPathCells().toMutableSet()
        if (includeRiversAsWalkable) traversableCells.addAll(getRiverCells())
        traversableCells.addAll(spawnPoints)
        traversableCells.addAll(targets)

        val allConnected = requiredSpawns.all { spawn -> targets.any { target -> hasPathBFS(spawn, target, traversableCells) } }
        if (!allConnected) issues += MapValidationIssue.NO_PATH_FROM_SPAWN_TO_TARGET

        return issues
    }

    /**
     * Validates if map is ready to use:
     * - Has at least one spawn point
     * - Has at least one target
     * - All LAND spawn points have a continuous path to at least one target.
     *   WATER spawn points are allowed to be disconnected.
     *
     * @param includeRiversAsWalkable If true, river cells are considered walkable for validation
     */
    fun validateReadyToUse(includeRiversAsWalkable: Boolean = true): Boolean {
        if (!canRenderMinimap()) return false
        if (rotatableZonesTooSmall().isNotEmpty()) return false

        val spawnPoints = getSpawnPoints()
        val targets = getTargets()
        val pathCells = getPathCells()
        val riverCells = getRiverCells()
        val hasBuildablePlacementTiles = hasBuildablePlacementTiles()

        if (spawnPoints.isEmpty()) return false
        if (targets.isEmpty()) return false
        if (!hasBuildablePlacementTiles && !allowNoBuildableTiles) return false

        // When allowNoDirectPath is set, skip the spawn-to-target connectivity check.
        // The level editor is responsible for verifying that portals bridge the gap.
        if (allowNoDirectPath) return true

        val requiredSpawns = spawnPoints.filter { getSpawnPointType(it) != SpawnPointType.WATER }
        if (requiredSpawns.isEmpty()) return true

        // Build set of traversable cells (spawn points + path cells + all targets)
        val traversableCells = pathCells.toMutableSet()

        // Add river cells only if requested (for levels with bridge-building enemies)
        if (includeRiversAsWalkable) {
            traversableCells.addAll(riverCells)
        }

        traversableCells.addAll(spawnPoints)
        traversableCells.addAll(targets)

        // Check if there's a path from all spawn points to any target using BFS
        return requiredSpawns.all { spawn ->
            targets.any { target ->
                hasPathBFS(spawn, target, traversableCells)
            }
        }
    }

    /**
     * Validates that portals bridge the gap when [allowNoDirectPath] is true.
     * Returns true if, when portals teleport enemies from their exit positions to tiles adjacent
     * to their entry positions (note: entry = where enemies step in, exit = where they appear),
     * every spawn point can still reach at least one target.
     *
     * @param portals The initial portals defined by the level.
     * @param includeRiversAsWalkable If true, river cells are included as walkable.
     */
    fun validateReadyToUseWithPortals(
        portals: List<InitialPortal>,
        includeRiversAsWalkable: Boolean = true,
    ): Boolean {
        if (!canRenderMinimap()) return false

        val spawnPoints = getSpawnPoints()
        val targets = getTargets()
        val pathCells = getPathCells()
        val riverCells = getRiverCells()
        val hasBuildablePlacementTiles = hasBuildablePlacementTiles()

        if (spawnPoints.isEmpty()) return false
        if (targets.isEmpty()) return false
        if (!hasBuildablePlacementTiles && !allowNoBuildableTiles) return false
        val requiredSpawns = spawnPoints.filter { getSpawnPointType(it) != SpawnPointType.WATER }
        if (requiredSpawns.isEmpty()) return true
        if (portals.isEmpty()) return false

        val traversableCells = pathCells.toMutableSet()
        if (includeRiversAsWalkable) {
            traversableCells.addAll(riverCells)
        }
        traversableCells.addAll(spawnPoints)
        traversableCells.addAll(targets)
        // Portal tiles themselves are traversable
        for (portal in portals) {
            traversableCells.add(portal.entryPosition)
            traversableCells.add(portal.exitPosition)
        }

        return requiredSpawns.all { spawn ->
            targets.any { target ->
                hasPathBFSWithPortals(spawn, target, traversableCells, portals)
            }
        }
    }

    private fun hasPathBFSWithPortals(
        start: Position,
        end: Position,
        validCells: Set<Position>,
        portals: List<InitialPortal>,
    ): Boolean {
        if (start == end) return true

        val queue = ArrayDeque<Position>()
        queue.add(start)
        val visited = mutableSetOf(start)
        val usedPortals = mutableSetOf<InitialPortal>()

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()

            // Check if current position is a portal entry – if so, also enqueue the exit
            for (portal in portals) {
                if (portal.entryPosition == current && portal !in usedPortals) {
                    usedPortals.add(portal)
                    if (portal.exitPosition == end) return true
                    if (portal.exitPosition !in visited) {
                        visited.add(portal.exitPosition)
                        queue.add(portal.exitPosition)
                    }
                }
            }

            val neighbors =
                listOf(
                    Position(current.x + 1, current.y),
                    Position(current.x - 1, current.y),
                    Position(current.x, current.y + 1),
                    Position(current.x, current.y - 1),
                    Position(current.x + if (current.y % 2 == 0) -1 else 1, current.y + 1),
                    Position(current.x + if (current.y % 2 == 0) -1 else 1, current.y - 1),
                )

            for (neighbor in neighbors) {
                if (neighbor == end) return true
                if (neighbor !in visited && neighbor in validCells) {
                    visited.add(neighbor)
                    queue.add(neighbor)
                }
            }
        }

        return false
    }

    private fun hasPathBFS(
        start: Position,
        end: Position,
        validCells: Set<Position>,
    ): Boolean {
        if (start == end) return true

        val queue = mutableListOf(start)
        val visited = mutableSetOf(start)

        while (queue.isNotEmpty()) {
            val current = queue.removeAt(0)

            // Check neighbors (using hex neighbors)
            val neighbors =
                listOf(
                    Position(current.x + 1, current.y),
                    Position(current.x - 1, current.y),
                    Position(current.x, current.y + 1),
                    Position(current.x, current.y - 1),
                    Position(current.x + if (current.y % 2 == 0) -1 else 1, current.y + 1),
                    Position(current.x + if (current.y % 2 == 0) -1 else 1, current.y - 1),
                )

            for (neighbor in neighbors) {
                if (neighbor == end) return true

                if (neighbor !in visited && neighbor in validCells) {
                    visited.add(neighbor)
                    queue.add(neighbor)
                }
            }
        }

        return false
    }
}

/**
 * Enemy spawn configuration
 */
data class EditorEnemySpawn(
    val attackerType: AttackerType,
    val level: Int = 1,
    val spawnTurn: Int,
    val spawnPoint: Position? = null, // Fixed spawn point for this enemy (null for backward compatibility)
    val unitId: String? = null, // Spawn loops only: logical id bound to the spawned unit (for "while unit alive" loops)
    // Spawn loops only: spawn only in the first iteration of the enclosing loop. Always on for villains.
    val firstIterationOnly: Boolean = attackerType.isRealVillain,
) {
    val healthPoints: Int get() = attackerType.health * level

    /** Villains exist only once per level, so they always spawn only in the first iteration. */
    val spawnsInFirstIterationOnly: Boolean get() = firstIterationOnly || attackerType.isRealVillain

    /** Unit id used by spawn loops: villains are always identified by their name. */
    val loopUnitId: String? get() = if (attackerType.isRealVillain) attackerType.villainUnitId else unitId
}

/** Fixed spawn-loop unit id of a villain (its name), so "while unit alive" loops can always refer to it. */
val AttackerType.villainUnitId: String get() = displayName

/**
 * Initial defender (tower) placement for level start
 */
data class InitialDefender(
    val type: DefenderType,
    val position: Position,
    val level: Int = 1,
    val dragonName: String? = null, // Dragon's name (for dragon's lair only)
    val onTowerBase: Boolean = false, // True if this tower should be placed on a barricade at this position
)

/**
 * Initial attacker (enemy) placement for level start
 */
data class InitialAttacker(
    val type: AttackerType,
    val position: Position,
    val level: Int = 1,
    val currentHealth: Int? = null, // Optional custom health (null = full health)
    val dragonName: String? = null, // Dragon's name (for dragons only)
)

/**
 * Initial trap placement for level start
 */
data class InitialTrap(
    val position: Position,
    val damage: Int,
    val type: String = "DWARVEN", // Trap type as string for serialization ("DWARVEN" or "MAGICAL")
)

/**
 * Initial barricade placement for level start
 */
data class InitialBarricade(
    val position: Position,
    val healthPoints: Int,
    val supportsTower: Boolean = false, // True if this barricade should support a tower (HP >= 100)
    val name: String? = null, // Optional display name (e.g. "North Gate") for named gates
    val isGate: Boolean = false, // True if the gate icon should be shown regardless of neighbours
) {
    /** Check if this barricade can support a tower (has at least [TOWER_BASE_MIN_HP] HP) */
    fun canSupportTower(): Boolean = healthPoints >= TOWER_BASE_MIN_HP

    companion object {
        /** Minimum HP required for a barricade to serve as a tower base */
        const val TOWER_BASE_MIN_HP = 100
    }
}

/**
 * Initial bridge placement for level start.
 */
data class InitialBridge(
    val position: Position,
    val type: BridgeType,
    val healthPoints: Int,
    val isIndestructible: Boolean = false,
) {
    companion object {
        const val DEFAULT_WOODEN_HEALTH = 50
        const val DEFAULT_STONE_HEALTH = 100
    }
}

/**
 * Initial fief placement for level start
 */
data class InitialFief(
    val position: Position,
    val type: de.egril.defender.model.FiefType,
)

/**
 * Initial mushroom placement for level start.
 * Mushrooms boost horde units (goblins, orks, ogres, snotlings) and witches:
 * - 2x walking range for 2 turns
 * - 2x level for 2 turns (witches can use their ability twice for 2 turns)
 * Only horde units and witches eat the mushroom; other units leave it in place.
 */
data class InitialMushroom(
    val position: Position,
)

/**
 * Pre-placed gargoyle guardian. Stands on a path or buildable tile and is not controlled by the player.
 * Its health and damage scale with [level] (see GargoyleRules).
 */
data class InitialGargoyle(
    val position: Position,
    val level: Int = 1,
)

/**
 * Pre-placed portal pair for level start.
 * Any enemy that steps onto [entryPosition] is instantly teleported to the best free tile
 * adjacent to [exitPosition].  Portals persist for the whole level and are reset between turns.
 */
data class InitialPortal(
    val entryPosition: Position,
    val exitPosition: Position,
)

/**
 * Wrapper for all initial placement data
 * This groups defenders, attackers, traps, barricades, fiefs, mushrooms, and portals in a single object
 */
data class InitialData(
    val defenders: List<InitialDefender> = emptyList(),
    val attackers: List<InitialAttacker> = emptyList(),
    val traps: List<InitialTrap> = emptyList(),
    val barricades: List<InitialBarricade> = emptyList(),
    val bridges: List<InitialBridge> = emptyList(),
    val fiefs: List<InitialFief> = emptyList(),
    val mushrooms: List<InitialMushroom> = emptyList(),
    val gargoyles: List<InitialGargoyle> = emptyList(),
    val portals: List<InitialPortal> = emptyList(),
    /** Tiles where the player may place towers, traps and barricades. Empty means unrestricted. */
    val placementAreas: List<Position> = emptyList(),
) {
    companion object {
        val EMPTY = InitialData()
    }
}

/**
 * Waypoint configuration for the editor
 * Stores waypoint position and the next target position (another waypoint or final target)
 */
data class EditorWaypoint(
    val position: Position,
    val nextTargetPosition: Position,
)

/**
 * Result of waypoint validation containing detailed information
 */
data class WaypointValidationResult(
    val isValid: Boolean,
    val circularDependencies: Set<Position> = emptySet(), // Positions involved in circular paths
    val unconnectedWaypoints: Set<Position> = emptySet(), // Waypoints without connections
    val waypointChains: List<WaypointChain> = emptyList(), // All waypoint chains from spawn to target
)

/**
 * Represents a chain of waypoints from a spawn point to the target
 */
data class WaypointChain(
    val startPosition: Position, // Spawn point or first waypoint
    val positions: List<Position>, // Intermediate waypoints
    val endPosition: Position?, // Target or null if incomplete
    val hasCircularDependency: Boolean = false,
)

/**
 * Level configuration for the editor
 */
data class EditorLevel(
    val id: String,
    val mapId: String,
    val title: String,
    val titleKey: String? = null, // Optional string resource key for title translation (e.g., "level_first_battle_title")
    val subtitle: String = "",
    val subtitleKey: String? = null, // Optional string resource key for subtitle translation (e.g., "level_first_battle_subtitle")
    val startCoins: Int,
    val startHealthPoints: Int = 10,
    val enemySpawns: List<EditorEnemySpawn>,
    val availableTowers: Set<DefenderType>, // Which towers can be built
    val waypoints: List<EditorWaypoint> = emptyList(), // Waypoints for complex pathing
    val prerequisites: Set<String> = emptySet(), // Level IDs that must be won to unlock this level
    val requiredPrerequisiteCount: Int? = null, // Number of prerequisites needed (null = all required)
    val testingOnly: Boolean = false, // If true, level is only shown when "show testing levels" setting is enabled
    val allowAutoAttack: Boolean = true, // If true, shows auto-attack button in end turn confirmation dialog
    val connectedToPreviousLevel: Boolean = false, // If true, player can carry over towers/coins from the previous level (must be on the same map)
    val winnabilityCheck: LevelWinnabilityRecord? = null, // Stored bot winnability result; recomputed when the level or its map changes
    val autoTowerBase: Boolean = false, // If true, towers can be built on PATH tiles; a 150 HP tower base barricade is placed underneath
    val autoTowerBaseExtraCost: Int = DEFAULT_AUTO_TOWER_BASE_EXTRA_COST, // Extra coins charged for a tower built on a PATH tile
    val isSandbox: Boolean = false, // If true, level is a Sandbox: free building/spawning, no scripted events, cannot be won, no XP
    val waaghEnabled: Boolean = false, // If true, Waaagh! horde mechanics are active for this level
    val isOfficial: Boolean = false, // True if level is from official repository (read-only in editor)
    val author: String = "", // Optional author name
    val isCommunity: Boolean = false, // True if level is a community-shared level from the backend
    val communityAuthorUsername: String = "", // Username of the community author (only set if isCommunity == true)
    val communityDescription: String = "", // Short description shown on the community card
    // Player-usable supports (placable objects + spell tokens) available in this level
    val supports: LevelSupports = LevelSupports(),
    // Scripted events (conditions + actions + predefined story messages) for this level
    val events: LevelEvents = LevelEvents(),
    // Initial placements (optional) - new nested structure
    val initialData: InitialData? = null,
    // Legacy fields for backward compatibility (deprecated - use initialData instead)
    @Deprecated("Use initialData.defenders instead") val initialDefenders: List<InitialDefender> = emptyList(),
    @Deprecated("Use initialData.attackers instead") val initialAttackers: List<InitialAttacker> = emptyList(),
    @Deprecated("Use initialData.traps instead") val initialTraps: List<InitialTrap> = emptyList(),
    @Deprecated("Use initialData.barricades instead") val initialBarricades: List<InitialBarricade> = emptyList(),
    val singleHitTargetOrder: List<Position> = emptyList(), // Ordered SINGLE_HIT targets; empty disables sequencing
    val spawnGroups: List<SpawnSequenceEntry>? = null, // Optional spawn sequence of turns and nested loops (issue #694); when non-null, replaces the flat enemySpawns at runtime
) {
    /**
     * Get effective initial data, handling both new and legacy formats
     */
    fun getEffectiveInitialData(): InitialData {
        // If new format exists, use it
        if (initialData != null) {
            return initialData
        }
        // Fall back to legacy format
        @Suppress("DEPRECATION")
        return InitialData(
            defenders = initialDefenders,
            attackers = initialAttackers,
            traps = initialTraps,
            barricades = initialBarricades,
        )
    }

    /**
     * Get the effective required prerequisite count.
     * Returns the size of prerequisites if requiredPrerequisiteCount is null or larger than prerequisites size.
     */
    fun getEffectiveRequiredCount(): Int =
        when {
            prerequisites.isEmpty() -> 0
            requiredPrerequisiteCount == null -> prerequisites.size
            requiredPrerequisiteCount >= prerequisites.size -> prerequisites.size
            else -> requiredPrerequisiteCount
        }

    /**
     * Checks if this level is ready to play (level-specific checks only).
     * A level is ready if:
     * - It has at least one available tower
     * - It has at least one enemy spawn configured through a flat plan or spawn group, unless it is a sandbox level
     * - Start coins are greater than zero
     * - Start health points are greater than zero
     *
     * Note: This does NOT check if the associated map is ready.
     * Use EditorStorage.isLevelReadyToPlay() for a complete readiness check including map validation.
     * - All waypoints eventually lead to the final target (checked separately with map context)
     */
    fun isReadyToPlay(): Boolean =
        hasTowerSelectionOptions() &&
            (isSandbox || hasConfiguredSpawns()) &&
            (isSandbox || spawnGroups?.let { spawnGroupIssues(it, stoppedLoopIds = events.stoppedSpawnLoopIds()).isEmpty() } != false) &&
            startCoins > 0 &&
            startHealthPoints > 0

    fun hasConfiguredSpawns(): Boolean =
        if (spawnGroups != null) {
            spawnGroups.allSpawnEntries().any { it.count > 0 }
        } else {
            enemySpawns.isNotEmpty()
        }

    fun configuredSpawnCount(): Long =
        if (spawnGroups == null) {
            enemySpawns.size.toLong()
        } else {
            spawnGroups.allSpawnEntries().sumOf { it.count.coerceAtLeast(0).toLong() }
        }

    /** All configured spawn entries; for spawn loops each entry once, at its position in the editor timeline. */
    fun configuredSpawnEntries(): List<EditorEnemySpawn> = spawnGroups?.let { spawnTimelineFromSequence(it).spawns } ?: enemySpawns

    /**
     * Returns true when the level has at least one tower choice or enough initial setup to
     * compensate for an empty tower selection.
     */
    fun hasTowerSelectionOptions(): Boolean =
        availableTowers.isNotEmpty() ||
            getEffectiveInitialData().defenders.isNotEmpty() ||
            supports.isNotEmpty()

    /**
     * Returns true when the initial setup already includes a tower base (a barricade that can
     * support a tower).
     */
    fun hasInitialTowerBases(): Boolean = getEffectiveInitialData().barricades.any { it.supportsTower }

    /**
     * Returns true when a level can satisfy a no-buildable-tile map by using supports, tower bases,
     * or auto tower bases (towers placed on path tiles with a base barricade).
     */
    fun hasNoBuildableTileFallback(): Boolean = supports.isNotEmpty() || hasInitialTowerBases() || autoTowerBase

    /**
     * Validates that all waypoints form valid chains that eventually lead to a target.
     * This ensures enemies following waypoints will reach one of the targets.
     * @param targetPositions List of valid target positions from the map
     * @return true if waypoints are valid (or if there are no waypoints)
     */
    fun validateWaypoints(targetPositions: List<Position>): Boolean {
        if (waypoints.isEmpty()) return true // No waypoints is valid
        if (targetPositions.isEmpty()) return false // No targets is invalid

        // Build a map of waypoint position to next target
        val waypointMap = waypoints.associateBy { it.position }
        val waypointPositions = waypointMap.keys
        val targetSet = targetPositions.toSet()

        // Check each waypoint can eventually reach a target
        return waypoints.all { waypoint ->
            val visited = mutableSetOf<Position>()
            var current = waypoint.nextTargetPosition

            // Follow the chain until we reach a target or detect a loop
            while (current !in targetSet) {
                if (current in visited) {
                    // Loop detected - this waypoint will never reach a target
                    return@all false
                }
                visited.add(current)

                // If current is a waypoint, follow it
                val nextWaypoint = waypointMap[current]
                if (nextWaypoint != null) {
                    current = nextWaypoint.nextTargetPosition
                } else if (current in targetSet) {
                    // Reached a target
                    break
                } else {
                    // Current is not a waypoint and not a target - assume it's valid (enemies will path there)
                    // This allows waypoints to point to intermediate positions
                    break
                }
            }

            true
        }
    }

    /**
     * Performs detailed waypoint validation and returns comprehensive results.
     * @param targetPositions List of valid target positions from the map
     * @param spawnPoints List of spawn points from the map
     * @return WaypointValidationResult with detailed validation information
     */
    fun validateWaypointsDetailed(
        targetPositions: List<Position>,
        spawnPoints: List<Position>,
    ): WaypointValidationResult {
        // If there are multiple targets, waypoints are required
        if (targetPositions.size > 1 && waypoints.isEmpty()) {
            return WaypointValidationResult(isValid = false)
        }

        if (waypoints.isEmpty()) {
            return WaypointValidationResult(isValid = true)
        }

        if (targetPositions.isEmpty()) {
            return WaypointValidationResult(isValid = false)
        }

        val waypointMap = waypoints.associateBy { it.position }
        val waypointPositions = waypointMap.keys
        val circularDeps = mutableSetOf<Position>()
        val chains = mutableListOf<WaypointChain>()
        val targetSet = targetPositions.toSet()

        // Find waypoints that are sources (have a next target) but not targets (no incoming)
        val targetsSet = waypoints.map { it.nextTargetPosition }.toSet()
        val sourcesSet = waypoints.map { it.position }.toSet()

        // Unconnected: waypoints that are either:
        // 1. Sources without being targets (no incoming connection)
        // 2. Targets without being sources (no outgoing connection)
        val unconnectedPositions = mutableSetOf<Position>()

        // Find waypoints without incoming connections (except if they're spawn points)
        sourcesSet.forEach { pos ->
            if (pos !in targetsSet && pos !in spawnPoints) {
                unconnectedPositions.add(pos)
            }
        }

        // Find waypoints without outgoing connections (except if they point to a target)
        targetsSet.forEach { pos ->
            if (pos !in sourcesSet && pos !in targetSet) {
                unconnectedPositions.add(pos)
            }
        }

        // Build chains starting from each spawn point and waypoint source
        val allStarts = (spawnPoints + sourcesSet).distinct()

        for (start in allStarts) {
            val chain = mutableListOf<Position>()
            val visited = mutableSetOf<Position>()
            var current = start
            var hasCircular = false
            var reachedTarget: Position? = null

            // Follow the chain
            while (true) {
                val waypoint = waypointMap[current]
                if (waypoint == null) {
                    // Not a waypoint - check if it's a target
                    if (current in targetSet) {
                        reachedTarget = current
                    }
                    break
                }

                if (current in visited) {
                    // Circular dependency detected
                    hasCircular = true
                    circularDeps.add(current)
                    // Add all positions in the cycle
                    val cycleStart = current
                    var pos = waypoint.nextTargetPosition
                    while (pos != cycleStart && pos in waypointMap) {
                        circularDeps.add(pos)
                        pos = waypointMap[pos]!!.nextTargetPosition
                    }
                    break
                }

                visited.add(current)
                chain.add(current)
                current = waypoint.nextTargetPosition

                if (current in targetSet) {
                    reachedTarget = current
                    break
                }
            }

            // Only add chains that start from spawn points or unconnected waypoints
            if (start in spawnPoints || start in unconnectedPositions) {
                chains.add(
                    WaypointChain(
                        startPosition = start,
                        positions = chain,
                        endPosition = reachedTarget ?: current,
                        hasCircularDependency = hasCircular,
                    ),
                )
            }
        }

        val isValid = circularDeps.isEmpty() && unconnectedPositions.isEmpty()

        return WaypointValidationResult(
            isValid = isValid,
            circularDependencies = circularDeps,
            unconnectedWaypoints = unconnectedPositions,
            waypointChains = chains,
        )
    }

    fun toLevelInfoEnemiesLevelData(index: Int): LevelInfoEnemiesLevelData {
        val sequenceCounts = spawnGroups?.enemyCounts()
        val enemyCountMap = sequenceCounts?.counts ?: enemySpawns.groupingBy { it.attackerType }.eachCount()

        return LevelInfoEnemiesLevelData(
            id = "" + index,
            name = this.title,
            subtitle = this.subtitle,
            titleKey = this.titleKey, // Include translation key
            subtitleKey = this.subtitleKey, // Include translation key
            initialCoins = startCoins,
            healthPoints = startHealthPoints,
            enemyTypeCounts = enemyCountMap,
            endlessLoop = sequenceCounts?.endless == true,
        )
    }
}

/**
 * Result of prerequisite validation containing detailed information
 */
data class PrerequisiteValidationResult(
    val isValid: Boolean,
    val missingLevelIds: Set<String> = emptySet(), // Level IDs that don't exist
    val circularDependencies: Set<String> = emptySet(), // Level IDs involved in circular dependencies
    val unreachableLevels: Set<String> = emptySet(), // Levels that can't be reached from entry points
    val disconnectedFromFinal: Boolean = false, // True if "the_final_stand" is not connected to entry points
)

/**
 * Level sequence configuration
 * @deprecated Kept for backward compatibility - use level prerequisites instead
 */
data class LevelSequence(
    val sequence: List<String>, // List of level IDs in order
)

/**
 * Exception thrown when critical repository data files are missing or empty
 */
class MissingRepositoryDataException(
    val missingCategories: List<String>,
) : Exception("Missing or empty repository data categories: ${missingCategories.joinToString(", ")}")
