package de.egril.defender.editor

import de.egril.defender.config.LogConfig
import de.egril.defender.game.DemoMode
import de.egril.defender.utils.JsonUtils
import defender_of_egril.composeapp.generated.resources.Res

/**
 * Loads pre-built maps and levels from the repository directory in resources.
 * Repository files are stored in composeResources/files/repository/
 */
object RepositoryLoader {
    // Official levels that are not part of the sequence (e.g. the_witches_swamp) must still be loaded
    private val EXTRA_REPOSITORY_LEVEL_IDS =
        (listOf(DemoMode.DEMO_DEMO_LEVEL_ID) + OfficialContent.OFFICIAL_LEVEL_IDS.sorted()).distinct()

    private fun getRepositoryLevelIds(sequence: LevelSequence): List<String> = (sequence.sequence + EXTRA_REPOSITORY_LEVEL_IDS).distinct()

    private const val STORED_FINGERPRINT_FILE = "gamedata/repository_fingerprint.txt"

    /**
     * Copy of the repository worldmap as it was last written to official storage. Comparing the
     * user-editable official worldmap against the repository would treat every Level Editor change
     * as a repository update, which then overwrites the edit.
     */
    const val WORLDMAP_REPO_BASELINE_FILE = "gamedata/worldmap_repo_baseline.json"
    private const val OFFICIAL_WORLDMAP_FILE = "gamedata/official/worldmap.json"
    private const val FNV1A_64_OFFSET_BASIS = 1469598103934665603UL
    private const val FNV1A_64_PRIME = 1099511628211UL

    private suspend fun readRepositoryBytes(path: String): ByteArray =
        try {
            Res.readBytes("files/repository/$path")
        } catch (primaryException: Exception) {
            val fallbackBytes = readPlatformRepositoryBytes(path)
            if (fallbackBytes != null) {
                fallbackBytes
            } else {
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Platform repository fallback could not load $path: ${primaryException.message}")
                }
                throw primaryException
            }
        }

    private suspend fun readRepositoryBytesOrNull(path: String): ByteArray? =
        try {
            readRepositoryBytes(path)
        } catch (_: Exception) {
            null
        }

    private suspend fun copyBundledTileZoneImages(
        storage: FileStorage,
        map: EditorMap,
    ) {
        map.tileZones.indices.forEach { index ->
            val name =
                de.egril.defender.ui.MapImageProvider
                    .tileZoneImageFileName(map.id, index)
            readRepositoryBytesOrNull("maps/$name")?.let { image ->
                storage.writeBinaryFile("gamedata/official/maps/$name", image)
            }
        }
    }

    private suspend fun loadRepositoryTemplateIds(path: String): List<String> {
        val bytes = readRepositoryBytesOrNull(path) ?: return emptyList()
        return EditorTemplateJsonSerializer.deserializeTemplateIndex(bytes.decodeToString())
    }

    private suspend fun syncRepositoryTemplatesToStorage(storage: FileStorage) {
        syncTemplateDirectory(
            storage = storage,
            indexPath = "editor/map_templates_index.json",
            repositoryDirectory = "editor/map-templates",
            storageDirectory = "gamedata/official/editor/map-templates",
        )
        syncTemplateDirectory(
            storage = storage,
            indexPath = "editor/spawn_templates_index.json",
            repositoryDirectory = "editor/spawn-templates",
            storageDirectory = "gamedata/official/editor/spawn-templates",
        )
    }

    private suspend fun syncTemplateDirectory(
        storage: FileStorage,
        indexPath: String,
        repositoryDirectory: String,
        storageDirectory: String,
    ) {
        val templateIds = loadRepositoryTemplateIds(indexPath)
        storage.createDirectory(storageDirectory)
        val expectedFiles = templateIds.map { "$it.json" }.toSet()
        storage
            .listFiles(storageDirectory)
            .filter { it.endsWith(".json") && it !in expectedFiles }
            .forEach { staleFile ->
                storage.deleteFile("$storageDirectory/$staleFile")
            }
        for (templateId in templateIds) {
            val json = readRepositoryBytes("$repositoryDirectory/$templateId.json").decodeToString()
            storage.writeFile("$storageDirectory/$templateId.json", json)
        }
    }

    /**
     * Builds a stable repository fingerprint using FNV-1a over each file path and file payload.
     * Zero and 0xFF separator bytes are inserted between the path, payload, and file boundary so
     * different path/content combinations cannot collapse into the same byte stream. 0xFF is used
     * for the file boundary because UTF-8 path bytes cannot contain it, which keeps boundaries
     * unambiguous even when file contents contain arbitrary binary data.
     */
    private class RepositoryFingerprintBuilder {
        private var hash = FNV1A_64_OFFSET_BASIS

        fun addFile(
            path: String,
            bytes: ByteArray,
        ) {
            update(path.encodeToByteArray())
            update(byteArrayOf(0))
            update(bytes)
            update(byteArrayOf(0xFF.toByte()))
        }

        /** Returns the 64-bit FNV-1a hash as a zero-padded 16-character hexadecimal string. */
        fun build(): String = hash.toString(16).padStart(16, '0')

        private fun update(bytes: ByteArray) {
            for (byte in bytes) {
                hash = (hash xor byte.toUByte().toULong()) * FNV1A_64_PRIME
            }
        }
    }

    suspend fun loadFingerprint(): String? {
        return try {
            // Keep this file order stable so identical repository content always produces the same
            // fingerprint across app launches and updates.
            val sequenceBytes = readRepositoryBytes("sequence.json")
            val sequence =
                EditorJsonSerializer.deserializeSequence(sequenceBytes.decodeToString()) ?: run {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Could not deserialize repository sequence while building fingerprint")
                    }
                    return null
                }
            val builder = RepositoryFingerprintBuilder()
            builder.addFile("sequence.json", sequenceBytes)

            readRepositoryBytesOrNull("version.txt")?.let { builder.addFile("version.txt", it) }
            readRepositoryBytesOrNull("dragon_names.json")?.let { builder.addFile("dragon_names.json", it) }
            readRepositoryBytesOrNull("worldmap.json")?.let { builder.addFile("worldmap.json", it) }
            readRepositoryBytesOrNull("editor/map_templates_index.json")?.let { builder.addFile("editor/map_templates_index.json", it) }
            readRepositoryBytesOrNull("editor/spawn_templates_index.json")?.let { builder.addFile("editor/spawn_templates_index.json", it) }

            val levelIds = getRepositoryLevelIds(sequence)
            val mapIds = linkedSetOf<String>()
            val eventImageFiles = linkedSetOf<String>()
            for (levelId in levelIds) {
                val levelPath = "levels/$levelId.json"
                val levelBytes = readRepositoryBytes(levelPath)
                builder.addFile(levelPath, levelBytes)
                val level =
                    EditorJsonSerializer.deserializeLevel(levelBytes.decodeToString()) ?: run {
                        if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                            println("Could not deserialize repository level $levelId while building fingerprint")
                        }
                        return null
                    }
                mapIds.add(level.mapId)
                level.events.events
                    .flatMap { it.allActions() }
                    .filter { it.type == de.egril.defender.model.EventActionType.SHOW_MAP_IMAGE }
                    .mapNotNull { it.mapImage }
                    .filter { it.isValid() }
                    .forEach { eventImageFiles.add(it.fileName) }
            }

            for (fileName in eventImageFiles.sorted()) {
                readRepositoryBytesOrNull("levels/$fileName")?.let { builder.addFile("levels/$fileName", it) }
            }
            for (mapId in mapIds.sorted()) { // Sorting keeps the fingerprint stable across launches.
                val mapPath = "maps/$mapId.json"
                val mapBytes = readRepositoryBytes(mapPath)
                builder.addFile(mapPath, mapBytes)
                readRepositoryBytesOrNull("maps/$mapId.png")?.let { builder.addFile("maps/$mapId.png", it) }
                val bundledMap = EditorJsonSerializer.deserializeMap(mapBytes.decodeToString())
                bundledMap?.tileZones?.indices?.forEach { index ->
                    val file =
                        de.egril.defender.ui.MapImageProvider
                            .tileZoneImageFileName(mapId, index)
                    readRepositoryBytesOrNull("maps/$file")?.let { builder.addFile("maps/$file", it) }
                }
            }

            for (templateId in loadRepositoryTemplateIds("editor/map_templates_index.json").sorted()) {
                val path = "editor/map-templates/$templateId.json"
                readRepositoryBytesOrNull(path)?.let { builder.addFile(path, it) }
            }
            for (templateId in loadRepositoryTemplateIds("editor/spawn_templates_index.json").sorted()) {
                val path = "editor/spawn-templates/$templateId.json"
                readRepositoryBytesOrNull(path)?.let { builder.addFile(path, it) }
            }

            builder.build()
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load repository fingerprint: ${e.message}")
            }
            null
        }
    }

    /**
     * Check if repository files exist in resources
     */
    suspend fun hasRepositoryFiles(): Boolean =
        try {
            // Try to read the sequence file to see if repository exists
            val bytes = readRepositoryBytes("sequence.json")
            bytes.isNotEmpty()
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Repository files not found: ${e.message}")
            }
            false
        }

    /**
     * Load version from repository
     */
    suspend fun loadVersion(): String? =
        try {
            val bytes = readRepositoryBytes("version.txt")
            bytes.decodeToString().trim()
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load version from repository: ${e.message}")
            }
            null
        }

    /**
     * Load sequence from repository
     */
    suspend fun loadSequence(): LevelSequence? =
        try {
            val bytes = readRepositoryBytes("sequence.json")
            val json = bytes.decodeToString()
            EditorJsonSerializer.deserializeSequence(json)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load sequence from repository: ${e.message}")
            }
            null
        }

    /**
     * Load a map from repository
     */
    suspend fun loadMap(mapId: String): EditorMap? =
        try {
            val bytes = readRepositoryBytes("maps/$mapId.json")
            val json = bytes.decodeToString()
            EditorJsonSerializer.deserializeMap(json)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load map $mapId from repository: ${e.message}")
            }
            null
        }

    /**
     * Load a level from repository
     */
    suspend fun loadLevel(levelId: String): EditorLevel? =
        try {
            val bytes = readRepositoryBytes("levels/$levelId.json")
            val json = bytes.decodeToString()
            EditorJsonSerializer.deserializeLevel(json)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load level $levelId from repository: ${e.message}")
            }
            null
        }

    /**
     * Load dragon names from repository
     */
    suspend fun loadDragonNames(): List<String>? =
        try {
            val bytes = readRepositoryBytes("dragon_names.json")
            val json = bytes.decodeToString()
            parseDragonNames(json)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load dragon names from repository: ${e.message}")
            }
            null
        }

    /**
     * Load world map data from repository
     */
    suspend fun loadWorldMapData(): WorldMapData? =
        try {
            val bytes = readRepositoryBytes("worldmap.json")
            val json = bytes.decodeToString()
            EditorJsonSerializer.deserializeWorldMapData(json)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Could not load worldmap.json from repository: ${e.message}")
            }
            null
        }

    /**
     * Parse dragon names from JSON.
     * Supports both old format (plain {"names": [...]}) and new format with metadata wrapper.
     */
    private fun parseDragonNames(json: String): List<String>? =
        try {
            // Handle new metadata wrapper format
            val dataJson = EditorJsonSerializer.extractDataSection(json)
            // Extract the names array from JSON
            val namesSection = dataJson.substringAfter("\"names\": [").substringBefore("]")
            val names =
                JsonUtils
                    .splitJsonArray(namesSection)
                    .map { it.trim().removeSurrounding("\"") }
                    .filter { it.isNotBlank() }

            if (names.isEmpty()) null else names
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error parsing dragon names: ${e.message}")
            }
            null
        }

    /**
     * Refreshes the official worldmap.json in [storage] from the bundled repository resources.
     * This is called in the fast path to ensure the worldmap stays current even when a full
     * sync is skipped — for example, if it was modified via the Level Editor or lost due to
     * a storage quota overflow.
     */
    private suspend fun refreshWorldMapInStorage(storage: FileStorage) {
        val worldMapData = loadWorldMapData() ?: return
        saveRepositoryWorldMap(storage, worldMapData)
    }

    /**
     * Writes the repository worldmap to official storage and records it as the sync baseline.
     * If the official file was edited locally (differs from the previous baseline), the edit is kept.
     */
    private fun saveRepositoryWorldMap(
        storage: FileStorage,
        worldMapData: WorldMapData,
    ) {
        val repoJson = EditorJsonSerializer.serializeWorldMapData(worldMapData)
        val currentJson = storage.readFile(OFFICIAL_WORLDMAP_FILE)
        val previousBaselineJson = storage.readFile(WORLDMAP_REPO_BASELINE_FILE)
        storage.writeFile(WORLDMAP_REPO_BASELINE_FILE, repoJson)
        if (currentJson != null && previousBaselineJson != null && currentJson != previousBaselineJson) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Keeping locally modified official worldmap.json")
            }
            return
        }
        storage.writeFile(OFFICIAL_WORLDMAP_FILE, repoJson)
    }

    /**
     * Refreshes official map JSON files in [storage] when the bundled mapToolingInfo differs.
     *
     * This keeps existing installations consistent when official map metadata changes while
     * the fast-path sync is active (version + fingerprint match).
     */
    private suspend fun refreshOfficialMapToolingInfoInStorage(storage: FileStorage) {
        val sequence = loadSequence() ?: return
        val mapIds = mutableSetOf<String>()
        for (levelId in sequence.sequence) {
            val level = loadLevel(levelId) ?: continue
            mapIds.add(level.mapId)
        }

        for (mapId in mapIds) {
            val bundledMap = loadMap(mapId) ?: continue
            val storedMapJson = storage.readFile("gamedata/official/maps/$mapId.json") ?: continue
            val storedMap = EditorJsonSerializer.deserializeMap(storedMapJson) ?: continue
            if (storedMap.mapToolingInfo != bundledMap.mapToolingInfo) {
                storage.writeFile(
                    "gamedata/official/maps/$mapId.json",
                    EditorJsonSerializer.serializeMap(bundledMap.copy(isOfficial = true)),
                )
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Refreshed official map tooling info for $mapId from repository (fast path)")
                }
            }
        }
    }

    /**
     * Load all repository files and save them to file storage.
     * Skips the full reload if the stored version already matches the bundled version.
     * @param storage File storage to save to
     * @param onProgress Optional progress callback invoked as (loaded, total, currentFilename)
     * @return true if repository files were successfully loaded and saved (or already up to date)
     */
    suspend fun loadAndSaveRepositoryFiles(
        storage: FileStorage,
        onProgress: ((loaded: Int, total: Int, filename: String) -> Unit)? = null,
    ): Boolean {
        return try {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Loading repository files...")
            }

            // Fast path: skip full reload if stored version matches bundled version
            val bundledVersion = loadVersion()
            val bundledFingerprint = loadFingerprint()
            val storedVersion = storage.readFile("gamedata/version.txt")?.trim()
            val storedFingerprint = storage.readFile(STORED_FINGERPRINT_FILE)?.trim()
            if (
                bundledVersion != null &&
                bundledVersion == storedVersion &&
                bundledFingerprint != null &&
                bundledFingerprint == storedFingerprint
            ) {
                // Also verify that official maps are actually present in persistent storage.
                // If a previous sync wrote maps only to the in-memory fallback (due to a
                // localStorage quota overflow), they will be absent after a page reload even
                // though the version file is still intact.  In that case we must re-sync so
                // the maps end up in the in-memory store for the current session.
                val officialMapFiles = storage.listFiles("gamedata/official/maps")
                if (officialMapFiles.isNotEmpty()) {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Repository data is up to date (version $storedVersion), skipping reload")
                    }
                    // Always refresh worldmap.json from the bundled repository to ensure it stays
                    // current. It may have been lost due to a storage quota overflow, or modified
                    // via the Level Editor, so we overwrite it here regardless of the fast path.
                    refreshWorldMapInStorage(storage)
                    refreshOfficialMapToolingInfoInStorage(storage)
                    syncRepositoryTemplatesToStorage(storage)
                    return true
                }
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Version matches ($storedVersion) but official maps are missing - performing full sync to restore data")
                }
                // Fall through to full sync below
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println(
                    "Repository data changed (stored version: $storedVersion, bundled version: $bundledVersion, " +
                        "stored fingerprint: $storedFingerprint, bundled fingerprint: $bundledFingerprint) - " +
                        "reloading all official data",
                )
            }

            // Load sequence first
            val sequence = loadSequence()
            if (sequence == null || sequence.sequence.isEmpty()) {
                println("Repository sequence is empty or invalid")
                return false
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Found ${sequence.sequence.size} levels in repository sequence")
            }

            val mapTemplateIds = loadRepositoryTemplateIds("editor/map_templates_index.json")
            val spawnTemplateIds = loadRepositoryTemplateIds("editor/spawn_templates_index.json")

            // Estimated total: levels (N) + maps upper-bound (N, since each level may need a unique map) + 1 worldmap file
            val levelIds = getRepositoryLevelIds(sequence)
            val estimatedTotal = levelIds.size * 2 + 1 + mapTemplateIds.size + spawnTemplateIds.size
            var loaded = 0

            // Track which maps we need to load
            val mapsToLoad = mutableSetOf<String>()

            // Load all levels in the sequence
            var successCount = 0
            for (levelId in levelIds) {
                val level = loadLevel(levelId)
                if (level != null) {
                    // Mark level as official and save to official directory
                    val officialLevel = level.copy(isOfficial = true)
                    val levelJson = EditorJsonSerializer.serializeLevel(officialLevel)
                    storage.writeFile("gamedata/official/levels/$levelId.json", levelJson)
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Loaded and saved official level: $levelId")
                    }

                    // Track the map ID
                    mapsToLoad.add(level.mapId)
                    successCount++
                } else {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("WARNING: Could not load level $levelId from repository")
                    }
                }
                loaded++
                onProgress?.invoke(loaded, estimatedTotal, "$levelId.json")
            }

            // Now that we know the actual number of unique maps, compute the real total:
            // N levels + M unique maps + 1 worldmap file (M ≤ N since maps are shared across levels)
            val actualTotal =
                levelIds.size + mapsToLoad.size + 1 + mapTemplateIds.size + spawnTemplateIds.size

            // Load all required maps
            var mapCount = 0
            for (mapId in mapsToLoad) {
                val map = loadMap(mapId)
                if (map != null) {
                    // Mark map as official and save to official directory
                    val officialMap = map.copy(isOfficial = true)
                    val mapJson = EditorJsonSerializer.serializeMap(officialMap)
                    storage.writeFile("gamedata/official/maps/$mapId.json", mapJson)
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Loaded and saved official map: $mapId")
                    }
                    // Also copy the map image PNG if available
                    try {
                        val pngBytes = readRepositoryBytes("maps/$mapId.png")
                        storage.writeBinaryFile("gamedata/official/maps/$mapId.png", pngBytes)
                        if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                            println("Loaded and saved official map image: $mapId.png")
                        }
                    } catch (e: Exception) {
                        // PNG might not exist, that's OK
                    }
                    copyBundledTileZoneImages(storage, officialMap)
                    mapCount++
                } else {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("WARNING: Could not load map $mapId from repository")
                    }
                }
                loaded++
                onProgress?.invoke(loaded, actualTotal, "$mapId.json")
            }

            // Always save sequence to official directory from repository to keep it up to date
            val sequenceJson = EditorJsonSerializer.serializeSequence(sequence)
            storage.writeFile("gamedata/official/sequence.json", sequenceJson)
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Saved official sequence")
            }

            // Always load and save world map data from repository to official directory
            val worldMapData = loadWorldMapData()
            if (worldMapData != null) {
                saveRepositoryWorldMap(storage, worldMapData)
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Loaded and saved official worldmap.json from repository")
                }
            } else {
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("No worldmap.json in repository, skipping")
                }
            }
            loaded++
            onProgress?.invoke(loaded, actualTotal, "worldmap.json")

            storage.createDirectory("gamedata/official/editor/map-templates")
            for (templateId in mapTemplateIds) {
                val json = readRepositoryBytes("editor/map-templates/$templateId.json").decodeToString()
                storage.writeFile("gamedata/official/editor/map-templates/$templateId.json", json)
                loaded++
                onProgress?.invoke(loaded, actualTotal, "$templateId.json")
            }

            storage.createDirectory("gamedata/official/editor/spawn-templates")
            for (templateId in spawnTemplateIds) {
                val json = readRepositoryBytes("editor/spawn-templates/$templateId.json").decodeToString()
                storage.writeFile("gamedata/official/editor/spawn-templates/$templateId.json", json)
                loaded++
                onProgress?.invoke(loaded, actualTotal, "$templateId.json")
            }

            // Save version file (use bundledVersion if available, otherwise fall back to hardcoded)
            storage.writeFile("gamedata/version.txt", bundledVersion ?: "10")
            if (bundledFingerprint != null) {
                storage.writeFile(STORED_FINGERPRINT_FILE, bundledFingerprint)
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Repository files loaded successfully: $successCount levels, $mapCount maps")
            }
            successCount > 0
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error loading repository files: ${e.message}")
            }
            e.printStackTrace()
            false
        }
    }

    /**
     * Loads the first level in the sequence and its map first, calls [onFirstLevelReady] once that
     * minimal data is available, then continues loading the remaining levels and maps in the
     * background (within the same coroutine).
     *
     * This is used when the user arrives via the /tutorial deep link so the tutorial level becomes
     * playable as soon as possible, while the rest of the game data loads in the background.
     *
     * If the stored data is already up to date [onFirstLevelReady] is called immediately and the
     * full load is skipped (same fast-path behaviour as [loadAndSaveRepositoryFiles]).
     *
     * @param storage        File storage to write to.
     * @param onFirstLevelReady Callback invoked once the first level + its map are in storage.
     * @param onProgress     Optional progress callback (loaded, total, currentFilename).
     * @return true if the load succeeded.
     */
    suspend fun loadAndSaveRepositoryFilesWithPriority(
        storage: FileStorage,
        onFirstLevelReady: suspend () -> Unit,
        onProgress: ((loaded: Int, total: Int, filename: String) -> Unit)? = null,
    ): Boolean {
        return try {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Loading repository files with priority for first level...")
            }

            // Fast path: if data is already up to date, signal ready immediately.
            val bundledVersion = loadVersion()
            val bundledFingerprint = loadFingerprint()
            val storedVersion = storage.readFile("gamedata/version.txt")?.trim()
            val storedFingerprint = storage.readFile(STORED_FINGERPRINT_FILE)?.trim()
            if (
                bundledVersion != null &&
                bundledVersion == storedVersion &&
                bundledFingerprint != null &&
                bundledFingerprint == storedFingerprint
            ) {
                val officialMapFiles = storage.listFiles("gamedata/official/maps")
                if (officialMapFiles.isNotEmpty()) {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Repository data is up to date (version $storedVersion), signalling ready immediately")
                    }
                    // Always refresh worldmap.json from the bundled repository to ensure it stays
                    // current. It may have been lost due to a storage quota overflow, or modified
                    // via the Level Editor, so we overwrite it here regardless of the fast path.
                    refreshWorldMapInStorage(storage)
                    refreshOfficialMapToolingInfoInStorage(storage)
                    syncRepositoryTemplatesToStorage(storage)
                    onFirstLevelReady()
                    return true
                }
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Version matches ($storedVersion) but official maps are missing - performing full sync to restore data")
                }
                // Fall through to full sync below
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println(
                    "Repository data changed (stored version: $storedVersion, bundled version: $bundledVersion, " +
                        "stored fingerprint: $storedFingerprint, bundled fingerprint: $bundledFingerprint) - " +
                        "priority load for first level then loading remaining data",
                )
            }

            val sequence = loadSequence()
            if (sequence == null || sequence.sequence.isEmpty()) {
                println("Repository sequence is empty or invalid")
                return false
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Found ${sequence.sequence.size} levels in repository sequence (priority mode)")
            }

            val levelIds = getRepositoryLevelIds(sequence)

            // Save sequence and worldmap first so they are available after onFirstLevelReady().
            val sequenceJson = EditorJsonSerializer.serializeSequence(sequence)
            storage.writeFile("gamedata/official/sequence.json", sequenceJson)

            val worldMapData = loadWorldMapData()
            if (worldMapData != null) {
                saveRepositoryWorldMap(storage, worldMapData)
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Saved official worldmap.json (priority phase)")
                }
            }

            // Estimated total: levels (N) + maps upper-bound (N) + 1 worldmap
            val estimatedTotal = levelIds.size * 2 + 1
            var loaded = 0

            // --- Priority phase: load the first level and its map ---
            val priorityLevelId = sequence.sequence.first()
            val priorityLevel = loadLevel(priorityLevelId)
            var priorityMapId: String? = null
            if (priorityLevel != null) {
                val officialLevel = priorityLevel.copy(isOfficial = true)
                storage.writeFile(
                    "gamedata/official/levels/$priorityLevelId.json",
                    EditorJsonSerializer.serializeLevel(officialLevel),
                )
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Loaded and saved priority level: $priorityLevelId")
                }
                priorityMapId = priorityLevel.mapId
                val map = loadMap(priorityMapId)
                if (map != null) {
                    val officialMap = map.copy(isOfficial = true)
                    storage.writeFile(
                        "gamedata/official/maps/$priorityMapId.json",
                        EditorJsonSerializer.serializeMap(officialMap),
                    )
                    try {
                        val pngBytes = readRepositoryBytes("maps/$priorityMapId.png")
                        storage.writeBinaryFile("gamedata/official/maps/$priorityMapId.png", pngBytes)
                    } catch (_: Exception) {
                        // PNG might not exist, that's OK
                    }
                    copyBundledTileZoneImages(storage, officialMap)
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Loaded and saved priority map: $priorityMapId")
                    }
                }
            }
            loaded += 2
            onProgress?.invoke(loaded, estimatedTotal, "$priorityLevelId.json")

            // Priority data is ready – notify the caller so the tutorial can start.
            onFirstLevelReady()

            // --- Background phase: load the remaining levels and maps ---
            val mapsToLoad = mutableSetOf<String>()
            if (priorityMapId != null) mapsToLoad.add(priorityMapId)

            var successCount = if (priorityLevel != null) 1 else 0
            val extraLevelIds = EXTRA_REPOSITORY_LEVEL_IDS.filter { it !in sequence.sequence }
            for (levelId in sequence.sequence.drop(1) + extraLevelIds) {
                val level = loadLevel(levelId)
                if (level != null) {
                    val officialLevel = level.copy(isOfficial = true)
                    storage.writeFile(
                        "gamedata/official/levels/$levelId.json",
                        EditorJsonSerializer.serializeLevel(officialLevel),
                    )
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Loaded and saved official level: $levelId")
                    }
                    mapsToLoad.add(level.mapId)
                    successCount++
                } else {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("WARNING: Could not load level $levelId from repository")
                    }
                }
                loaded++
                onProgress?.invoke(loaded, estimatedTotal, "$levelId.json")
            }

            val actualTotal = levelIds.size + mapsToLoad.size + 1
            var mapCount = if (priorityMapId != null) 1 else 0
            for (mapId in mapsToLoad) {
                if (mapId == priorityMapId) {
                    // Already loaded in the priority phase – advance the counter to keep progress accurate.
                    loaded++
                    onProgress?.invoke(loaded, actualTotal, "$mapId.json")
                    continue
                }
                val map = loadMap(mapId)
                if (map != null) {
                    val officialMap = map.copy(isOfficial = true)
                    storage.writeFile(
                        "gamedata/official/maps/$mapId.json",
                        EditorJsonSerializer.serializeMap(officialMap),
                    )
                    try {
                        val pngBytes = readRepositoryBytes("maps/$mapId.png")
                        storage.writeBinaryFile("gamedata/official/maps/$mapId.png", pngBytes)
                        if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                            println("Loaded and saved official map image: $mapId.png")
                        }
                    } catch (_: Exception) {
                        // PNG might not exist, that's OK
                    }
                    copyBundledTileZoneImages(storage, officialMap)
                    mapCount++
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Loaded and saved official map: $mapId")
                    }
                } else {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("WARNING: Could not load map $mapId from repository")
                    }
                }
                loaded++
                onProgress?.invoke(loaded, actualTotal, "$mapId.json")
            }

            // Save version/fingerprint now that everything is loaded.
            storage.writeFile("gamedata/version.txt", bundledVersion ?: "10")
            if (bundledFingerprint != null) {
                storage.writeFile(STORED_FINGERPRINT_FILE, bundledFingerprint)
            }
            syncRepositoryTemplatesToStorage(storage)

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Repository files loaded successfully (priority mode): $successCount levels, $mapCount maps")
            }
            successCount > 0
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error loading repository files (priority mode): ${e.message}")
            }
            e.printStackTrace()
            false
        }
    }
}
