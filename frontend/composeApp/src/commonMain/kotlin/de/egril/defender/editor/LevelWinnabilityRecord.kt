package de.egril.defender.editor

import de.egril.defender.game.BotTowerPreference
import de.egril.defender.utils.JsonUtils

/**
 * Bump when the bot, its resource setups or its scoring change. Stored results with another version
 * are ignored and recomputed.
 */
const val WINNABILITY_BOT_VERSION = 1

private const val RECORD_KEY = "winnabilityCheck"

/**
 * A stored simulation result, kept inside the level file. [contentHash] fingerprints the level and its
 * map, so an edited level is recomputed. Structural results (not ready, no affordable tower) are not stored.
 */
data class LevelWinnabilityRecord(
    val contentHash: String,
    val botVersion: Int,
    val won: Boolean,
    val loadoutIndex: Int,
    val preference: BotTowerPreference?,
    val turns: Int,
    val score: Int,
)

/** Rebuilds the check result from a stored record, or null if the record does not describe a result. */
fun LevelWinnabilityRecord.toResult(): LevelWinnabilityResult? =
    when {
        won && preference != null && loadoutIndex in WINNABILITY_LOADOUTS.indices ->
            LevelWinnabilityResult.Winnable(preference, turns, WINNABILITY_LOADOUTS[loadoutIndex], score)
        !won ->
            LevelWinnabilityResult.NotProven(
                BotTowerPreference.entries.size * WINNABILITY_LOADOUTS.size,
                WINNABILITY_LOADOUTS.last(),
            )
        else -> null
    }

/** Creates a record for a simulation result. Returns null for structural results, which are not stored. */
fun LevelWinnabilityResult.toRecord(contentHash: String): LevelWinnabilityRecord? =
    when (this) {
        is LevelWinnabilityResult.Winnable ->
            LevelWinnabilityRecord(
                contentHash = contentHash,
                botVersion = WINNABILITY_BOT_VERSION,
                won = true,
                loadoutIndex = WINNABILITY_LOADOUTS.indexOf(loadout),
                preference = preference,
                turns = turns,
                score = score,
            )
        is LevelWinnabilityResult.NotProven ->
            LevelWinnabilityRecord(
                contentHash = contentHash,
                botVersion = WINNABILITY_BOT_VERSION,
                won = false,
                loadoutIndex = -1,
                preference = null,
                turns = 0,
                score = 0,
            )
        else -> null
    }

/**
 * Fingerprint of everything the simulation depends on: the level without its own record, its map and the
 * bot version. Equal fingerprints mean a stored result is still valid.
 */
fun EditorLevel.winnabilityContentHash(map: EditorMap?): String {
    val mapJson = map?.let { EditorJsonSerializer.serializeMap(it) }.orEmpty()
    val content = EditorJsonSerializer.serializeLevel(copy(winnabilityCheck = null)) + "\n" + mapJson + "\nbot:" + WINNABILITY_BOT_VERSION
    return fnv1aHex(content)
}

/** 64-bit FNV-1a hash as hex. Stable across platforms, unlike String.hashCode on some targets. */
private fun fnv1aHex(text: String): String {
    var hash = -3750763034362895579L // FNV offset basis 0xcbf29ce484222325
    for (ch in text) {
        hash = (hash xor ch.code.toLong()) * 1099511628211L // FNV prime
    }
    return hash.toULong().toString(16)
}

/** Single-line JSON object placed after the other level fields. */
internal fun LevelWinnabilityRecord.toJsonField(): String =
    ",\n  \"$RECORD_KEY\": {\"contentHash\": \"$contentHash\", \"botVersion\": $botVersion, \"won\": $won, " +
        "\"loadoutIndex\": $loadoutIndex, \"preference\": \"${preference?.name.orEmpty()}\", \"turns\": $turns, \"score\": $score}"

private val EXISTING_RECORD_REGEX = Regex(",\\s*\"$RECORD_KEY\"\\s*:\\s*\\{[^{}]*\\}")

/**
 * Writes this record into an existing level JSON text, replacing any older record. Only the record is
 * touched, so the rest of the file keeps its formatting. Used for the repository level files.
 */
internal fun LevelWinnabilityRecord.insertInto(levelJson: String): String {
    val withoutExisting = levelJson.replace(EXISTING_RECORD_REGEX, "")
    // The file ends with "\n}" for the data object and "\n}" for the root object; insert before the data one.
    val rootEnd = withoutExisting.lastIndexOf("\n}")
    require(rootEnd > 0) { "Level JSON has no closing root object" }
    val dataEnd = withoutExisting.lastIndexOf("\n}", startIndex = rootEnd - 1)
    require(dataEnd >= 0) { "Level JSON has no closing data object" }
    return withoutExisting.substring(0, dataEnd) + toJsonField() + withoutExisting.substring(dataEnd)
}

internal fun parseLevelWinnabilityRecord(dataJson: String): LevelWinnabilityRecord? {
    val section = EditorJsonScanner.extractObjectSection(dataJson, RECORD_KEY)
    if (section.isEmpty()) return null
    val hash = JsonUtils.extractValue(section, "contentHash")
    if (hash.isEmpty()) return null
    return LevelWinnabilityRecord(
        contentHash = hash,
        botVersion = JsonUtils.extractValue(section, "botVersion").toIntOrNull() ?: return null,
        won = JsonUtils.extractValue(section, "won").toBoolean(),
        loadoutIndex = JsonUtils.extractValue(section, "loadoutIndex").toIntOrNull() ?: -1,
        preference = BotTowerPreference.entries.firstOrNull { it.name == JsonUtils.extractValue(section, "preference") },
        turns = JsonUtils.extractValue(section, "turns").toIntOrNull() ?: 0,
        score = JsonUtils.extractValue(section, "score").toIntOrNull() ?: 0,
    )
}
