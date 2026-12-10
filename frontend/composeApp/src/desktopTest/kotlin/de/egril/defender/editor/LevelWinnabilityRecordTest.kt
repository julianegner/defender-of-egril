package de.egril.defender.editor

import de.egril.defender.game.BotTowerPreference
import de.egril.defender.model.DefenderType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class LevelWinnabilityRecordTest {
    private val record =
        LevelWinnabilityRecord(
            contentHash = "abc123",
            botVersion = WINNABILITY_BOT_VERSION,
            won = true,
            loadoutIndex = 3,
            preference = BotTowerPreference.COVERAGE_PER_COST,
            turns = 13,
            score = 42,
        )

    private fun level(startCoins: Int) =
        EditorLevel(
            id = "winnability_roundtrip",
            mapId = "map_unknown",
            title = "Roundtrip",
            startCoins = startCoins,
            enemySpawns = emptyList(),
            availableTowers = setOf(DefenderType.SPIKE_TOWER),
        )

    @Test
    fun recordSurvivesLevelJsonRoundTrip() {
        val withRecord = level(100).copy(winnabilityCheck = record)

        val json = EditorJsonSerializer.serializeLevel(withRecord)
        val parsed = EditorJsonSerializer.deserializeLevel(json)

        assertEquals(record, parsed?.winnabilityCheck)
    }

    @Test
    fun levelWithoutRecordHasNoStoredResult() {
        val json = EditorJsonSerializer.serializeLevel(level(100))

        assertNull(EditorJsonSerializer.deserializeLevel(json)?.winnabilityCheck)
    }

    @Test
    fun contentHashIgnoresStoredRecordButReactsToLevelChanges() {
        val base = level(100)
        val hash = base.winnabilityContentHash(map = null)

        assertEquals(hash, base.copy(winnabilityCheck = record).winnabilityContentHash(map = null))
        assertNotEquals(hash, level(200).winnabilityContentHash(map = null))
    }

    @Test
    fun insertIntoAddsRecordInsideDataObjectAndReplacesOldOne() {
        val plainJson = EditorJsonSerializer.serializeLevel(level(100))
        val first = record.insertInto(plainJson)
        val replaced = record.copy(score = 7).insertInto(first)

        assertEquals(1, Regex("winnabilityCheck").findAll(replaced).count())
        assertEquals(record.copy(score = 7), EditorJsonSerializer.deserializeLevel(replaced)?.winnabilityCheck)
        assertEquals(record, EditorJsonSerializer.deserializeLevel(first)?.winnabilityCheck)
    }

    @Test
    fun storedWinResultConvertsBackToSameResult() {
        val result = record.toResult()

        assertEquals(
            LevelWinnabilityResult.Winnable(
                preference = BotTowerPreference.COVERAGE_PER_COST,
                turns = 13,
                loadout = WINNABILITY_LOADOUTS[3],
                score = 42,
            ),
            result,
        )
    }
}
