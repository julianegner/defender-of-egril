package de.egril.defender.editor

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Storage cache for official repository images (map backgrounds and zone images).
 *
 * Images are copied into storage only when they are first needed, so startup never reads them.
 * A cached copy is reused while the hash recorded for it equals the hash of the bundled file from
 * [RepositoryManifest]. Unchanged images are therefore not downloaded again, and changed images are.
 */
object RepositoryImageCache {
    private const val OFFICIAL_ROOT = "gamedata/official"
    private const val HASH_INDEX_FILE = "gamedata/repository_image_hashes.txt"
    private val indexMutex = Mutex()

    /** Returns the cached copy of the image at [relativePath] (e.g. "maps/x.png") without checking freshness. */
    fun readCached(
        storage: FileStorage,
        relativePath: String,
    ): ByteArray? = storage.readBinaryFile("$OFFICIAL_ROOT/$relativePath")

    /** True if the cached copy was stored from a bundled file with exactly [bundledHash]. */
    suspend fun isCurrent(
        storage: FileStorage,
        relativePath: String,
        bundledHash: String?,
    ): Boolean {
        if (bundledHash == null) return false
        return indexMutex.withLock { readIndex(storage)[relativePath] == bundledHash }
    }

    /** Stores [bytes] as the cached copy of [relativePath] and records the [bundledHash] it came from. */
    suspend fun store(
        storage: FileStorage,
        relativePath: String,
        bundledHash: String?,
        bytes: ByteArray,
    ) {
        if (bundledHash == null) return
        indexMutex.withLock {
            storage.writeBinaryFile("$OFFICIAL_ROOT/$relativePath", bytes)
            val index = readIndex(storage) + (relativePath to bundledHash)
            storage.writeFile(HASH_INDEX_FILE, index.entries.joinToString("\n") { "${it.key}\t${it.value}" })
        }
    }

    private fun readIndex(storage: FileStorage): Map<String, String> =
        storage
            .readFile(HASH_INDEX_FILE)
            ?.lines()
            ?.mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size == 2) parts[0] to parts[1] else null
            }?.toMap()
            .orEmpty()
}
