package de.egril.defender.winnability

import de.egril.defender.config.GameLogBuffer
import de.egril.defender.editor.EditorJsonSerializer
import de.egril.defender.editor.EditorStorage
import de.egril.defender.editor.RunProgress
import de.egril.defender.editor.WINNABILITY_LOADOUTS
import de.egril.defender.editor.cachedLevelWinnability
import de.egril.defender.editor.checkLevelWinnability
import de.egril.defender.editor.getMap
import de.egril.defender.editor.insertInto
import de.egril.defender.editor.toRecord
import de.egril.defender.editor.winnabilityContentHash
import de.egril.defender.game.BotLoadout
import java.io.File
import java.time.LocalTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Developer tool, run via the `precomputeLevelWinnability` Gradle task and never from the app.
 *
 * The parent process starts one child JVM per level file, with a fixed number of workers. Each child
 * computes that level and writes the result into its JSON file, so the files never race. Every level
 * gets its own log file that shows its runs (number, resource setup, tower preference) and game output.
 *
 * Parent usage: <levels dir> [--sync-gamedata] [--log-dir=<dir>] [--workers=<n>]
 */
private const val CHILD_FLAG = "--child"
private const val SYNC_FLAG = "--sync-gamedata"
private const val LOG_DIR_OPTION = "--log-dir="
private const val WORKERS_OPTION = "--workers="
private const val TIMEOUT_OPTION = "--timeout-min="
private const val DEFAULT_TIMEOUT_MINUTES = 60L
private const val TIMEOUT_EXIT_CODE = 2
private const val CHILD_MAX_HEAP = "-Xmx1g"
private const val MAX_DEFAULT_WORKERS = 8

fun main(args: Array<String>) {
    if (CHILD_FLAG in args) {
        val file = File(args[args.indexOf(CHILD_FLAG) + 1])
        exitProcess(computeLevel(file))
    }
    runParent(args)
}

private fun runParent(args: Array<String>) {
    val levelsDir = File(args.firstOrNull { !it.startsWith("--") } ?: error("Usage: <levels dir> [options]"))
    require(levelsDir.isDirectory) { "Not a directory: ${levelsDir.absolutePath}" }
    val logDir =
        File(args.firstOrNull { it.startsWith(LOG_DIR_OPTION) }?.removePrefix(LOG_DIR_OPTION) ?: "build/winnability-logs")
            .apply { mkdirs() }
    val workers =
        args.firstOrNull { it.startsWith(WORKERS_OPTION) }?.removePrefix(WORKERS_OPTION)?.toIntOrNull()
            ?: (Runtime.getRuntime().availableProcessors() - 2).coerceIn(1, MAX_DEFAULT_WORKERS)
    val timeoutMinutes =
        args.firstOrNull { it.startsWith(TIMEOUT_OPTION) }?.removePrefix(TIMEOUT_OPTION)?.toLongOrNull()
            ?: DEFAULT_TIMEOUT_MINUTES
    if (SYNC_FLAG in args) syncFromGamedata(levelsDir)

    val files = levelsDir.listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }
    val javaBin = File(System.getProperty("java.home"), "bin/java").path
    val classpath = System.getProperty("java.class.path")
    val running = ConcurrentHashMap.newKeySet<Process>()
    Runtime.getRuntime().addShutdownHook(Thread { running.forEach { it.destroyForcibly() } })

    log("${files.size} level file(s), $workers worker(s), logs in ${logDir.absolutePath}")
    val pool = Executors.newFixedThreadPool(workers)
    val results =
        files.mapIndexed { index, file ->
            val name = file.nameWithoutExtension
            val label = "[${index + 1}/${files.size}] $name"
            pool.submit<Int> {
                val logFile = File(logDir, "$name.log")
                log("START $label  log: ${logFile.path}")
                val process =
                    ProcessBuilder(
                        javaBin,
                        CHILD_MAX_HEAP,
                        "-cp",
                        classpath,
                        "de.egril.defender.winnability.PrecomputeLevelWinnabilityKt",
                        CHILD_FLAG,
                        file.absolutePath,
                    ).redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.to(logFile))
                        .start()
                running.add(process)
                val finished = process.waitFor(timeoutMinutes, TimeUnit.MINUTES)
                val code =
                    if (finished) {
                        process.exitValue()
                    } else {
                        process.destroyForcibly()
                        log("TIMEOUT $label after $timeoutMinutes min, nothing stored, rerun later")
                        TIMEOUT_EXIT_CODE
                    }
                running.remove(process)
                log("END   $label  exit=$code")
                code
            }
        }
    pool.shutdown()
    val failures = results.count { it.get() != 0 }
    log("Finished: ${results.size - failures} ok, $failures failed. Per-level logs: ${logDir.absolutePath}")
}

/** Computes one level file. Returns the process exit code. */
private fun computeLevel(file: File): Int {
    // Game events would flood the per-level log; the progress lines below are what matters here.
    GameLogBuffer.echoToConsole = false
    EditorStorage.ensureInitialized()
    val original = file.readText()
    val level = EditorJsonSerializer.deserializeLevel(original)
    if (level == null) {
        log("SKIP ${file.name}: not a readable level")
        return 0
    }
    val skipReason =
        when {
            level.isSandbox -> "sandbox levels cannot be won"
            level.testingOnly || level.id.startsWith("demo") -> "test or demo level"
            else -> null
        }
    if (skipReason != null) {
        log("SKIP ${level.id}: $skipReason")
        return 0
    }
    if (EditorStorage.cachedLevelWinnability(level) != null) {
        log("KEPT ${level.id}: valid stored result, not recomputed")
        return 0
    }

    return try {
        val result =
            EditorStorage.checkLevelWinnability(level, force = true) { progress ->
                log("${level.id} run ${progress.run}/${progress.totalRuns} | ${describe(progress)}")
            }
        val map = EditorStorage.getMap(level.mapId)
        val record = result.toRecord(level.winnabilityContentHash(map))
        if (record == null) {
            log("SKIP ${level.id}: structural result $result, nothing stored")
            0
        } else {
            file.writeText(record.insertInto(original))
            log("DONE ${level.id}: $result")
            0
        }
    } catch (e: Exception) {
        log("ERROR ${level.id}: ${e::class.simpleName}: ${e.message}")
        e.printStackTrace(System.out)
        1
    }
}

private fun describe(progress: RunProgress): String {
    val loadout: BotLoadout = progress.loadout
    val setup =
        buildList {
            add("setup ${progress.loadoutIndex + 1}/${WINNABILITY_LOADOUTS.size}")
            add("coins x${loadout.coinMultiplier}")
            add("HP x${loadout.healthMultiplier}")
            if (loadout.mines) add("mines")
            if (loadout.spellMana > 0) add("mana ${loadout.spellMana}")
        }.joinToString(", ")
    return "$setup | preference ${progress.preference}"
}

private fun log(message: String) {
    println("${LocalTime.now().withNano(0)} $message")
}

/** Copies every repository level file that has a newer editor-saved copy in the gamedata folder. */
private fun syncFromGamedata(levelsDir: File) {
    val gamedataDir = File(System.getProperty("user.home"), ".defender-of-egril/gamedata/official/levels")
    if (!gamedataDir.isDirectory) {
        log("SYNC skipped: no gamedata folder at ${gamedataDir.absolutePath}")
        return
    }
    var synced = 0
    for (repoFile in levelsDir.listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }) {
        val savedFile = File(gamedataDir, repoFile.name)
        if (!savedFile.isFile) continue
        val saved = savedFile.readText()
        if (saved != repoFile.readText()) {
            repoFile.writeText(saved)
            synced++
            log("SYNC ${repoFile.name} from gamedata")
        }
    }
    log("Synced $synced level file(s) from gamedata.")
}
