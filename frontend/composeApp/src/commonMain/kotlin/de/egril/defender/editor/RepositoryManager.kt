package de.egril.defender.editor

import de.egril.defender.config.LogConfig
import de.egril.defender.utils.runBlockingCompat

/**
 * Manages repository data operations, including detection and restoration.
 */
object RepositoryManager {
    // Internal so tests can point the restore flow at a temporary directory instead of the real game data.
    internal var fileStorage: FileStorage = getFileStorage()
    private const val GAMEDATA_DIR = "gamedata"
    private const val GAMEDATA_BACKUP_PREFIX = "gamedata-"

    /**
     * Callback invoked after a successful restore from repository on non-WASM platforms.
     * Set by GameViewModel to reload world map data after the user acknowledges the result.
     */
    var onDataRestored: (() -> Unit)? = null

    /**
     * Restore game data from repository.
     * This will:
     * 1. Backup current gamedata folder to gamedata-N (where N is the lowest available number)
     * 2. Copy repository files to a new gamedata folder
     *
     * @return The absolute path to the backup folder, or null if restoration failed
     */
    suspend fun restoreFromRepository(): String? {
        try {
            // Check if repository has files
            if (!RepositoryLoader.hasRepositoryFiles()) {
                println("No repository files found")
                return null
            }

            // Find the next available backup folder name
            val backupFolderName = findNextBackupFolderName()

            // Backup current gamedata if it exists
            if (fileStorage.fileExists(GAMEDATA_DIR)) {
                val renamed = fileStorage.renameDirectory(GAMEDATA_DIR, backupFolderName)
                if (!renamed) {
                    println("Failed to backup gamedata folder")
                    return null
                }
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Backed up gamedata to $backupFolderName")
                }
            }

            // Create new gamedata directory
            fileStorage.createDirectory(GAMEDATA_DIR)
            fileStorage.createDirectory("$GAMEDATA_DIR/maps")
            fileStorage.createDirectory("$GAMEDATA_DIR/levels")

            // Load and save repository files
            val success = RepositoryLoader.loadAndSaveRepositoryFiles(fileStorage)

            if (!success) {
                println("Failed to load repository files")
                rollbackFromBackup(backupFolderName)
                return null
            }

            // Copy user and community data from backup back to new gamedata so that
            // player-created and downloaded content is preserved after the update.
            // A failed copy must not look like success: roll back so the original data stays intact.
            if (fileStorage.fileExists(backupFolderName) && !copyUserDataFromBackup(backupFolderName)) {
                println("Failed to copy user data from backup; rolling back")
                rollbackFromBackup(backupFolderName)
                return null
            }

            // Return the absolute path to the backup folder
            return fileStorage.getAbsolutePath(backupFolderName)
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error restoring from repository: ${e.message}")
            }
            e.printStackTrace()
            return null
        }
    }

    /**
     * Restores the original gamedata from [backupFolderName]. The backup is only renamed, never deleted,
     * and the freshly created gamedata folder is removed only when the backup is confirmed to exist.
     */
    private fun rollbackFromBackup(backupFolderName: String) {
        if (!fileStorage.fileExists(backupFolderName)) {
            println("No backup '$backupFolderName' found; leaving gamedata untouched")
            return
        }
        if (!fileStorage.deleteDirectory(GAMEDATA_DIR)) {
            println("Could not remove new gamedata; backup '$backupFolderName' kept as is")
            return
        }
        if (!fileStorage.renameDirectory(backupFolderName, GAMEDATA_DIR)) {
            println("Could not restore '$backupFolderName' to gamedata; backup kept as is")
        }
    }

    /**
     * Restore game data from repository synchronously.
     * This is a blocking wrapper around the suspending function.
     */
    fun restoreFromRepositoryBlocking(): String? =
        runBlockingCompat {
            restoreFromRepository()
        }

    /**
     * Copy user and community subdirectories from a backup folder to the current gamedata
     * directory. This preserves player-created maps/levels and community-downloaded content
     * after a repository restore replaces the official content.
     */
    private fun copyUserDataFromBackup(backupFolderName: String): Boolean {
        for (subDir in listOf("community", "user")) {
            val sourceDir = "$backupFolderName/$subDir"
            val targetDir = "$GAMEDATA_DIR/$subDir"
            if (fileStorage.fileExists(sourceDir)) {
                val copied = fileStorage.copyDirectory(sourceDir, targetDir)
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    if (copied) {
                        println("Copied $subDir data from $backupFolderName to $targetDir")
                    } else {
                        println("Failed to copy $subDir data from $backupFolderName to $targetDir")
                    }
                }
                if (!copied) return false
            }
        }
        return true
    }

    /**
     * Find the next available backup folder name (gamedata-1, gamedata-2, etc.)
     */
    private fun findNextBackupFolderName(): String {
        var counter = 1
        while (fileStorage.fileExists("$GAMEDATA_BACKUP_PREFIX$counter")) {
            counter++
        }
        return "$GAMEDATA_BACKUP_PREFIX$counter"
    }

    /**
     * Check if repository files exist
     */
    suspend fun hasRepositoryFiles(): Boolean = RepositoryLoader.hasRepositoryFiles()

    /**
     * Data class to hold information about new repository files
     */
    data class NewRepositoryData(
        val newMaps: List<String>,
        val newLevels: List<String>,
        val hasNewSequence: Boolean,
        val hasNewWorldMap: Boolean,
        val worldMapData: WorldMapData? = null, // Cache the loaded worldmap data to avoid redundant loading
    )

    /**
     * Detect new map and level files in repository that are not in gamedata/official.
     * Returns null immediately if the stored version already matches the bundled version.
     * @return NewRepositoryData with lists of new files, or null if no changes found
     */
    suspend fun detectNewRepositoryFiles(): NewRepositoryData? {
        try {
            // Check if repository has files
            if (!RepositoryLoader.hasRepositoryFiles()) {
                println("No repository files found")
                return null
            }

            // Fast path: if version matches, no changes needed
            val bundledVersion = RepositoryLoader.loadVersion()
            val bundledFingerprint = RepositoryLoader.loadFingerprint()
            val storedVersion = fileStorage.readFile("$GAMEDATA_DIR/version.txt")?.trim()
            val storedFingerprint = fileStorage.readFile("$GAMEDATA_DIR/repository_fingerprint.txt")?.trim()
            if (
                bundledVersion != null &&
                bundledVersion == storedVersion &&
                bundledFingerprint != null &&
                bundledFingerprint == storedFingerprint
            ) {
                // Also verify that official maps and worldmap.json are actually present in
                // persistent storage. If a previous sync wrote files only to the in-memory
                // fallback (due to a localStorage quota overflow), they will be absent after a
                // page reload even though the version file is still intact. In that case we must
                // fall through so the sync is performed and the files are restored.
                val officialMapFiles = fileStorage.listFiles("$GAMEDATA_DIR/official/maps")
                val worldMapExists = fileStorage.readFile("$GAMEDATA_DIR/official/worldmap.json") != null
                if (officialMapFiles.isNotEmpty() && worldMapExists) {
                    if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                        println("Repository data is up to date (version $storedVersion), no sync needed")
                    }
                    return null
                }
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    if (officialMapFiles.isEmpty()) {
                        println("Version matches ($storedVersion) but official maps are missing - checking for updates")
                    } else {
                        println("Version matches ($storedVersion) but worldmap.json is missing - checking for updates")
                    }
                }
                // Fall through to the full update check below
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println(
                    "Repository data changed (stored version: $storedVersion, bundled version: $bundledVersion, " +
                        "stored fingerprint: $storedFingerprint, bundled fingerprint: $bundledFingerprint) - " +
                        "checking for updates",
                )
            }

            // Check if official gamedata exists
            if (!fileStorage.fileExists("$GAMEDATA_DIR/official")) {
                println("Official gamedata directory doesn't exist - all repository files are new")
                // All files are new if official gamedata doesn't exist
                val sequence = RepositoryLoader.loadSequence()
                if (sequence == null) return null

                // Load all map IDs and level IDs from sequence
                val levelIds = sequence.sequence
                val mapIds = mutableSetOf<String>()
                for (levelId in levelIds) {
                    val level = RepositoryLoader.loadLevel(levelId)
                    if (level != null) {
                        mapIds.add(level.mapId)
                    }
                }

                return NewRepositoryData(
                    newMaps = mapIds.toList(),
                    newLevels = levelIds,
                    hasNewSequence = true,
                    hasNewWorldMap = true,
                    worldMapData = RepositoryLoader.loadWorldMapData(),
                )
            }

            // Compare repository files with official gamedata files
            val existingMaps =
                fileStorage
                    .listFiles("$GAMEDATA_DIR/official/maps")
                    .filter { it.endsWith(".json") }
                    .map { it.removeSuffix(".json") }
                    .toSet()

            val existingLevels =
                fileStorage
                    .listFiles("$GAMEDATA_DIR/official/levels")
                    .filter { it.endsWith(".json") }
                    .map { it.removeSuffix(".json") }
                    .toSet()

            // Load repository sequence to get all level and map IDs
            val repoSequence = RepositoryLoader.loadSequence()
            if (repoSequence == null) {
                println("Could not load repository sequence")
                return null
            }

            // Track new maps and levels
            val newMaps = mutableSetOf<String>()
            val newLevels = mutableListOf<String>()

            // Check each level in repository sequence
            for (levelId in repoSequence.sequence) {
                // Check if level is new
                if (!existingLevels.contains(levelId)) {
                    newLevels.add(levelId)
                }

                // Load level to get map ID
                val level = RepositoryLoader.loadLevel(levelId)
                if (level != null && !existingMaps.contains(level.mapId)) {
                    newMaps.add(level.mapId)
                }
            }

            // Check if sequence is different
            val currentSequenceJson = fileStorage.readFile("$GAMEDATA_DIR/official/sequence.json")
            val currentSequence = currentSequenceJson?.let { EditorJsonSerializer.deserializeSequence(it) }
            val hasNewSequence =
                currentSequence == null ||
                    currentSequence.sequence != repoSequence.sequence

            // Compare against the last synced repository copy, not the user-editable official file,
            // so Level Editor worldmap changes are not mistaken for repository updates.
            val baselineWorldMapData =
                fileStorage
                    .readFile(RepositoryLoader.WORLDMAP_REPO_BASELINE_FILE)
                    ?.let { EditorJsonSerializer.deserializeWorldMapData(it) }
            val repoWorldMapData = RepositoryLoader.loadWorldMapData()
            val hasNewWorldMap =
                if (repoWorldMapData != null) {
                    if (baselineWorldMapData != null) {
                        baselineWorldMapData != repoWorldMapData
                    } else {
                        val currentWorldMapJson = fileStorage.readFile("$GAMEDATA_DIR/official/worldmap.json")
                        val currentWorldMapData = currentWorldMapJson?.let { EditorJsonSerializer.deserializeWorldMapData(it) }
                        currentWorldMapData == null || currentWorldMapData != repoWorldMapData
                    }
                } else {
                    false
                }

            // Return null if no new files found
            if (newMaps.isEmpty() && newLevels.isEmpty() && !hasNewSequence && !hasNewWorldMap) {
                println("No new repository files detected")
                return null
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println(
                    "Detected new repository files: ${newMaps.size} maps, ${newLevels.size} levels, sequence changed: $hasNewSequence, worldmap changed: $hasNewWorldMap",
                )
            }
            return NewRepositoryData(
                newMaps = newMaps.toList(),
                newLevels = newLevels,
                hasNewSequence = hasNewSequence,
                hasNewWorldMap = hasNewWorldMap,
                worldMapData = repoWorldMapData, // Cache the loaded worldmap data
            )
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error detecting new repository files: ${e.message}")
            }
            e.printStackTrace()
            return null
        }
    }

    /**
     * Sync all official content from repository to gamedata.
     * When any difference is detected (new files, changed sequence, changed worldmap,
     * or updated level/map content), all official content is refreshed from the repository.
     * User data in gamedata/user/ is never touched.
     *
     * @return true if sync was performed and successful
     */
    suspend fun syncNewRepositoryFiles(): Boolean {
        try {
            // Detect if there is anything to update
            val newData = detectNewRepositoryFiles()
            if (newData == null) {
                println("No repository changes detected, skipping sync")
                return false
            }

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println(
                    "Repository changes detected (${newData.newMaps.size} new maps, " +
                        "${newData.newLevels.size} new levels, sequence changed: ${newData.hasNewSequence}, " +
                        "worldmap changed: ${newData.hasNewWorldMap}) - performing full official content sync",
                )
            }

            // Ensure official gamedata directories exist
            fileStorage.createDirectory(GAMEDATA_DIR)
            fileStorage.createDirectory("$GAMEDATA_DIR/official")
            fileStorage.createDirectory("$GAMEDATA_DIR/official/maps")
            fileStorage.createDirectory("$GAMEDATA_DIR/official/levels")

            // Do a full sync of all official content from repository.
            // This covers new files, updated files (same ID, changed content), sequence, and worldmap.
            val success = RepositoryLoader.loadAndSaveRepositoryFiles(fileStorage)

            if (!success) {
                if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                    println("Full official content sync failed")
                }
                return false
            }

            // Invalidate EditorStorage caches so the world map reload reads fresh data
            EditorStorage.clearOfficialDataCache()

            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Successfully synced all official content from repository")
            }
            return true
        } catch (e: Exception) {
            if (LogConfig.ENABLE_LEVEL_LOADING_LOGGING) {
                println("Error syncing repository files: ${e.message}")
            }
            e.printStackTrace()
            return false
        }
    }

    /**
     * Sync new files from repository synchronously.
     */
    fun syncNewRepositoryFilesBlocking(): Boolean =
        runBlockingCompat {
            syncNewRepositoryFiles()
        }

    /**
     * Detect new repository files synchronously.
     */
    fun detectNewRepositoryFilesBlocking(): NewRepositoryData? =
        runBlockingCompat {
            detectNewRepositoryFiles()
        }
}
