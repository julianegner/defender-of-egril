package de.egril.defender.editor

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepositoryImageCacheTest {
    private class MemoryStorage : FileStorage {
        val text = mutableMapOf<String, String>()
        val binary = mutableMapOf<String, ByteArray>()

        override fun writeFile(
            path: String,
            content: String,
        ) {
            text[path] = content
        }

        override fun readFile(path: String): String? = text[path]

        override fun listFiles(directory: String): List<String> = binary.keys.filter { it.startsWith("$directory/") }.map { it.removePrefix("$directory/") }

        override fun fileExists(path: String): Boolean = path in text || path in binary

        override fun createDirectory(path: String) {}

        override fun deleteFile(path: String) {
            text.remove(path)
            binary.remove(path)
        }

        override fun renameDirectory(
            oldPath: String,
            newPath: String,
        ): Boolean = error("Not used")

        override fun copyDirectory(
            sourcePath: String,
            targetPath: String,
        ): Boolean = error("Not used")

        override fun deleteDirectory(path: String): Boolean = error("Not used")

        override fun getAbsolutePath(path: String): String = path

        override fun writeBinaryFile(
            path: String,
            content: ByteArray,
        ) {
            binary[path] = content
        }

        override fun readBinaryFile(path: String): ByteArray? = binary[path]
    }

    private val image = byteArrayOf(1, 2, 3)

    @Test
    fun storedImageIsCurrentOnlyForTheSameBundledHash() =
        runTest {
            val storage = MemoryStorage()
            assertFalse(RepositoryImageCache.isCurrent(storage, "maps/a.png", "hash-1"))

            RepositoryImageCache.store(storage, "maps/a.png", "hash-1", image)

            assertContentEquals(image, RepositoryImageCache.readCached(storage, "maps/a.png"))
            assertTrue(RepositoryImageCache.isCurrent(storage, "maps/a.png", "hash-1"))
            assertFalse(RepositoryImageCache.isCurrent(storage, "maps/a.png", "hash-2"))
        }

    @Test
    fun cacheEntriesAreTrackedPerImage() =
        runTest {
            val storage = MemoryStorage()
            RepositoryImageCache.store(storage, "maps/a.png", "hash-a", image)
            RepositoryImageCache.store(storage, "maps/b.png", "hash-b", byteArrayOf(9))

            assertTrue(RepositoryImageCache.isCurrent(storage, "maps/a.png", "hash-a"))
            assertTrue(RepositoryImageCache.isCurrent(storage, "maps/b.png", "hash-b"))
            assertEquals(
                2,
                storage.text
                    .getValue("gamedata/repository_image_hashes.txt")
                    .lines()
                    .size,
            )
        }

    @Test
    fun imagesWithoutBundledHashAreNeverCached() =
        runTest {
            val storage = MemoryStorage()

            RepositoryImageCache.store(storage, "maps/unknown.png", null, image)

            assertNull(RepositoryImageCache.readCached(storage, "maps/unknown.png"))
            assertFalse(RepositoryImageCache.isCurrent(storage, "maps/unknown.png", null))
            assertFalse(storage.fileExists("gamedata/repository_image_hashes.txt"))
        }
}
