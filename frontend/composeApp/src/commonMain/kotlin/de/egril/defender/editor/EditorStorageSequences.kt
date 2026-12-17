package de.egril.defender.editor

import de.egril.defender.config.LogConfig

fun EditorStorage.getLevelSequence(): LevelSequence {
    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
        println("EditorStorage: Retrieving level sequence...")
    }
    if (levelSequenceCache != null) {
        return levelSequenceCache!!
    }

    // Try to load from official sequence file first
    var json = fileStorage.readFile(OFFICIAL_SEQUENCE_FILE)

    // Fall back to legacy sequence file for backward compatibility
    if (json == null) {
        json = fileStorage.readFile(LEGACY_SEQUENCE_FILE)
    }

    if (json != null) {
        val sequence = EditorJsonSerializer.deserializeSequence(json)
        if (sequence != null && sequence.sequence.isNotEmpty()) {
            levelSequenceCache = sequence
            return sequence
        }
    }

    // Return empty sequence if not found - let init handle creation
    return LevelSequence(emptyList())
}

/**
 * Get the user level sequence from USER_SEQUENCE_FILE.
 * Returns empty sequence if file doesn't exist.
 */
fun EditorStorage.getUserLevelSequence(): LevelSequence {
    if (userLevelSequenceCache != null) {
        return userLevelSequenceCache!!
    }

    // Try to load from user sequence file
    val json = fileStorage.readFile(USER_SEQUENCE_FILE)
    if (json != null) {
        val sequence = EditorJsonSerializer.deserializeSequence(json)
        if (sequence != null) {
            userLevelSequenceCache = sequence
            return sequence
        }
    }

    // Return empty sequence if not found
    return LevelSequence(emptyList())
}

fun EditorStorage.updateLevelSequence(sequence: LevelSequence) {
    // Save to OFFICIAL_SEQUENCE_FILE
    levelSequenceCache = sequence
    val json = EditorJsonSerializer.serializeSequence(sequence)
    fileStorage.writeFile(OFFICIAL_SEQUENCE_FILE, json)
}

/**
 * Update the user level sequence.
 */
fun EditorStorage.updateUserLevelSequence(sequence: LevelSequence) {
    userLevelSequenceCache = sequence
    val json = EditorJsonSerializer.serializeSequence(sequence)
    fileStorage.writeFile(USER_SEQUENCE_FILE, json)
}

// ==================== World Map Data ====================

/**
 * Get the world map data containing locations and paths.
 * If no world map data exists, returns an empty WorldMapData.
 */
fun EditorStorage.getWorldMapData(): WorldMapData {
    if (worldMapDataCache != null) {
        return worldMapDataCache!!
    }

    // Try to load from official worldmap file first
    var json = fileStorage.readFile(OFFICIAL_WORLDMAP_FILE)

    // Fall back to legacy worldmap file for backward compatibility
    if (json == null) {
        json = fileStorage.readFile(LEGACY_WORLDMAP_FILE)
    }

    if (json != null) {
        val data = EditorJsonSerializer.deserializeWorldMapData(json)
        if (data != null) {
            worldMapDataCache = data
            return data
        }
    }

    return WorldMapData()
}

/**
 * Save the world map data to OFFICIAL_WORLDMAP_FILE.
 */
fun EditorStorage.saveWorldMapData(data: WorldMapData) {
    worldMapDataCache = data
    val json = EditorJsonSerializer.serializeWorldMapData(data)
    fileStorage.writeFile(OFFICIAL_WORLDMAP_FILE, json)
}

/**
 * Check if a level is ready to play by its ID.
 */
fun EditorStorage.isLevelReadyToPlay(levelId: String): Boolean {
    val level = getLevel(levelId) ?: return false
    return isLevelReadyToPlay(level)
}

/**
 * Checks if a level is ready to play.
 * A level is ready if:
 * - It has at least one available tower
 * - It has at least one enemy spawn configured, unless it is a sandbox level
 * - Start coins are greater than zero
 * - Start health points are greater than zero
 * - Its associated map is ready to use (has valid path from spawn to target)
 *
 * For levels with ORK, EVIL_WIZARD, or EWHAD enemies, river tiles are considered
 * walkable during validation (they can build bridges). For other levels, rivers
 * must not be required for a valid path.
 *
 * @param level The level to check
 * @return true if the level is ready to play, false otherwise
 */
fun EditorStorage.isLevelReadyToPlay(level: EditorLevel): Boolean = getLevelReadinessIssues(level).isEmpty()

/**
 * Validates the prerequisites configuration for all levels.
 * Checks for:
 * - Non-existent prerequisite level IDs
 * - Circular dependencies
 * - Path connectivity to "the_final_stand" level
 * @return PrerequisiteValidationResult with detailed validation information
 */
fun EditorStorage.validateAllPrerequisites(): PrerequisiteValidationResult {
    val allLevels = getAllLevels()
    val allLevelIds = allLevels.map { it.id }.toSet()

    val missingLevelIds = mutableSetOf<String>()
    val circularDependencies = mutableSetOf<String>()

    // Check for missing level IDs in prerequisites
    for (level in allLevels) {
        for (prereq in level.prerequisites) {
            if (prereq !in allLevelIds) {
                missingLevelIds.add(prereq)
            }
        }
    }

    // Check for circular dependencies using DFS
    // Use a single visited set that persists across all calls
    val visited = mutableSetOf<String>()

    fun detectCycle(
        levelId: String,
        currentPath: MutableSet<String>,
    ): Boolean {
        if (levelId in currentPath) {
            return true // Cycle detected
        }
        if (levelId in visited) {
            return false // Already processed without cycle
        }

        currentPath.add(levelId)
        val level = allLevels.find { it.id == levelId }
        if (level != null) {
            for (prereq in level.prerequisites) {
                if (prereq in allLevelIds && detectCycle(prereq, currentPath)) {
                    circularDependencies.add(levelId)
                    circularDependencies.add(prereq)
                    currentPath.remove(levelId)
                    return true
                }
            }
        }
        currentPath.remove(levelId)
        visited.add(levelId)
        return false
    }

    for (level in allLevels) {
        if (level.id !in visited) {
            if (detectCycle(level.id, mutableSetOf())) {
                circularDependencies.add(level.id)
            }
        }
    }

    // Find entry points (levels with no prerequisites)
    val entryPoints = allLevels.filter { it.prerequisites.isEmpty() }.map { it.id }.toSet()

    // Find "the_final_stand" level
    val finalStandId = "the_final_stand"
    val hasFinalStand = finalStandId in allLevelIds

    // Check if final stand is reachable from entry points (traverse in reverse)
    var disconnectedFromFinal = false
    if (hasFinalStand && entryPoints.isNotEmpty()) {
        // Build a reverse graph: which levels depend on this level
        val dependents = mutableMapOf<String, MutableSet<String>>()
        for (level in allLevels) {
            for (prereq in level.prerequisites) {
                dependents.getOrPut(prereq) { mutableSetOf() }.add(level.id)
            }
        }

        // BFS from entry points to see if we can reach final stand
        val reachable = mutableSetOf<String>()
        val queue = ArrayDeque(entryPoints)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current in reachable) continue
            reachable.add(current)

            // Add all levels that depend on this level
            dependents[current]?.forEach { dependent ->
                if (dependent !in reachable) {
                    queue.add(dependent)
                }
            }
        }

        disconnectedFromFinal = finalStandId !in reachable
    } else if (hasFinalStand && entryPoints.isEmpty()) {
        // No entry points but have final stand - disconnected
        disconnectedFromFinal = true
    }

    // Find unreachable levels (levels that can't be reached from any entry point)
    val unreachableLevels = mutableSetOf<String>()
    if (entryPoints.isNotEmpty()) {
        val reachable = mutableSetOf<String>()
        val queue = ArrayDeque(entryPoints)

        // Build forward graph
        val dependents = mutableMapOf<String, MutableSet<String>>()
        for (level in allLevels) {
            for (prereq in level.prerequisites) {
                dependents.getOrPut(prereq) { mutableSetOf() }.add(level.id)
            }
        }

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current in reachable) continue
            reachable.add(current)

            dependents[current]?.forEach { dependent ->
                if (dependent !in reachable) {
                    queue.add(dependent)
                }
            }
        }

        unreachableLevels.addAll(allLevelIds - reachable)
    }

    val isValid =
        missingLevelIds.isEmpty() &&
            circularDependencies.isEmpty() &&
            !disconnectedFromFinal

    return PrerequisiteValidationResult(
        isValid = isValid,
        missingLevelIds = missingLevelIds,
        circularDependencies = circularDependencies,
        unreachableLevels = unreachableLevels,
        disconnectedFromFinal = disconnectedFromFinal,
    )
}

/**
 * Check if a specific level is unlocked based on prerequisites and won levels.
 * @param levelId The level to check
 * @param wonLevelIds Set of level IDs that have been won
 * @return true if the level is unlocked
 */
fun EditorStorage.isLevelUnlocked(
    levelId: String,
    wonLevelIds: Set<String>,
): Boolean {
    val level = getLevel(levelId) ?: return false

    // No prerequisites means level is always unlocked
    if (level.prerequisites.isEmpty()) {
        return true
    }

    // Count how many prerequisites are fulfilled
    val fulfilledCount = level.prerequisites.count { it in wonLevelIds }
    val requiredCount = level.getEffectiveRequiredCount()

    return fulfilledCount >= requiredCount
}

