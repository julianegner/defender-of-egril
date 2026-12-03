package de.egril.defender.editor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class WorldMapPlacementTest {
    private fun level(
        id: String,
        prerequisites: Set<String> = emptySet(),
    ) = EditorLevel(
        id = id,
        mapId = "map",
        title = "Title $id",
        startCoins = 100,
        enemySpawns = emptyList(),
        availableTowers = emptySet(),
        prerequisites = prerequisites,
    )

    private fun location(
        id: String,
        x: Int,
        y: Int,
        vararg levelIds: String,
    ) = WorldMapLocationData(id = id, name = id, position = WorldMapPoint(x, y), levelIds = levelIds.toList())

    private fun placedIds(map: WorldMapData): Set<String> = map.locations.flatMap { it.levelIds }.toSet()

    @Test
    fun findUnplacedLevelsReturnsLevelsNotOnAnyLocation() {
        val levels = listOf(level("a"), level("b"), level("c"))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a")))

        assertEquals(listOf("b", "c"), findUnplacedLevels(levels, map).map { it.id })
    }

    @Test
    fun noUnplacedLevelsProducesEmptyProposal() {
        val levels = listOf(level("a"))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a")))

        val proposal = proposeLevelPlacement(levels, map)

        assertTrue(proposal.suggestions.isEmpty())
        assertEquals(map, proposal.updatedWorldMap)
    }

    @Test
    fun everyUnplacedLevelGetsALocation() {
        val levels = listOf(level("a"), level("b"), level("c"), level("d"), level("e"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map)

        assertEquals(setOf("start", "a", "b", "c", "d", "e"), placedIds(proposal.updatedWorldMap))
        assertEquals(5, proposal.suggestions.size)
    }

    @Test
    fun levelsWithoutPrerequisitesGetChainedAfterDeepestPlacedEnd() {
        val levels = listOf(level("start"), level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map)
        val updated = proposal.updatedLevels.associateBy { it.id }

        assertEquals(setOf("start"), updated.getValue("a").prerequisites)
        assertEquals(setOf("a"), updated.getValue("b").prerequisites)
    }

    @Test
    fun prerequisiteChainIsAcyclic() {
        val levels = listOf(level("a"), level("b"), level("c"), level("d"), level("e"))
        val proposal = proposeLevelPlacement(levels, WorldMapData())

        val allLevels = levels.associateBy { it.id }.toMutableMap()
        proposal.updatedLevels.forEach { allLevels[it.id] = it }
        for (start in levels) {
            val seen = mutableSetOf<String>()
            var queue = listOf(start.id)
            while (queue.isNotEmpty()) {
                val next = queue.flatMap { allLevels.getValue(it).prerequisites }
                assertFalse(next.contains(start.id), "cycle through ${start.id}")
                queue = next.filter { seen.add(it) }
            }
        }
    }

    @Test
    fun existingPrerequisitesAreKept() {
        val levels = listOf(level("start"), level("a"), level("b", prerequisites = setOf("start")))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map)

        assertTrue(proposal.updatedLevels.none { it.id == "b" })
    }

    @Test
    fun locationsHoldAtMostMaxLevels() {
        val levels = (1..10).map { level("l$it") }
        val proposal = proposeLevelPlacement(levels, WorldMapData())

        proposal.updatedWorldMap.locations.forEach {
            assertTrue(it.levelIds.size <= PLACEMENT_MAX_LEVELS_PER_LOCATION, "location ${it.id} too full")
        }
    }

    @Test
    fun newLocationsAreConnectedToPredecessorLocation() {
        val levels = listOf(level("start"), level("a"), level("b"), level("c"), level("d"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map)
        val locationOf =
            proposal.updatedWorldMap.locations
                .flatMap { loc -> loc.levelIds.map { it to loc.id } }
                .toMap()

        proposal.suggestions.filter { it.isNewLocation && it.predecessorLevelId != null }.forEach { s ->
            val predLoc = locationOf.getValue(s.predecessorLevelId!!)
            assertTrue(
                proposal.updatedWorldMap.paths.any {
                    (it.fromLocationId == predLoc && it.toLocationId == s.locationId) ||
                        (it.fromLocationId == s.locationId && it.toLocationId == predLoc)
                },
                "no path for ${s.levelId}",
            )
        }
    }

    @Test
    fun newLocationsGetDistinctPositions() {
        val levels = (1..12).map { level("l$it") }
        val proposal = proposeLevelPlacement(levels, WorldMapData())

        val positions = proposal.updatedWorldMap.locations.map { it.position }
        assertEquals(positions.size, positions.toSet().size)
    }

    @Test
    fun locationIdsAreUnique() {
        val levels = (1..8).map { level("l$it") }
        val proposal = proposeLevelPlacement(levels, WorldMapData())

        val ids = proposal.updatedWorldMap.locations.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun suggestionsDescribePredecessorAndLocation() {
        val levels = listOf(level("start"), level("a"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val suggestion = proposeLevelPlacement(levels, map).suggestions.single()

        assertEquals("a", suggestion.levelId)
        assertEquals("start", suggestion.predecessorLevelId)
        assertNotNull(suggestion.predecessorTitle)
        assertTrue(suggestion.setsPrerequisite)
        assertEquals("loc_start", suggestion.locationId)
        assertFalse(suggestion.isNewLocation)
    }

    @Test
    fun excludedLevelsAreNotPlaced() {
        val levels = listOf(level("start"), level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map, levels.map { it.id }, setOf("b"))

        assertEquals(setOf("start", "a"), placedIds(proposal.updatedWorldMap))
        assertEquals(listOf("a"), proposal.suggestions.map { it.levelId })
    }

    @Test
    fun customOrderControlsChainOfUnplacedLevels() {
        val levels = listOf(level("start"), level("a"), level("b"), level("c"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start")))

        val proposal = proposeLevelPlacement(levels, map, listOf("c", "b", "a"))

        val byLevel = proposal.updatedLevels.associateBy { it.id }
        assertEquals(setOf("start"), byLevel.getValue("c").prerequisites)
        assertEquals(setOf("c"), byLevel.getValue("b").prerequisites)
        assertEquals(setOf("b"), byLevel.getValue("a").prerequisites)
        assertEquals(listOf("c", "b", "a"), proposal.suggestions.map { it.levelId })
    }

    @Test
    fun alreadyPlacedLevelsActAsAnchorsForLaterLevels() {
        val levels = listOf(level("start"), level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_start", 500, 500, "start"), location("loc_a", 600, 500, "a")))

        val proposal = proposeLevelPlacement(levels, map, listOf("start", "a", "b"))

        assertEquals(setOf("start", "a", "b"), placedIds(proposal.updatedWorldMap))
        assertEquals(listOf("b"), proposal.suggestions.map { it.levelId })
        assertEquals(setOf("a"), proposal.updatedLevels.single { it.id == "b" }.prerequisites)
    }

    @Test
    fun positionOverrideIsUsedForNewLocation() {
        val levels = listOf(level("a"), level("x"), level("y"), level("b", setOf("a")))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a", "x", "y")))
        val override = WorldMapPoint(500, 600)
        val proposal =
            proposeLevelPlacement(
                levels = levels,
                worldMap = map,
                orderedLevelIds = listOf("a", "x", "y", "b"),
                positionOverrides = mapOf("b" to override),
            )
        val newLocation = proposal.updatedWorldMap.locations.single { it.levelIds == listOf("b") }
        assertEquals(override, newLocation.position)
    }

    @Test
    fun restrictToBothKeepsWholeProposal() {
        val levels = listOf(level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a")))
        val proposal = proposeLevelPlacement(levels, map)

        val restricted = proposal.restrictTo(LevelPlacementMode.BOTH, map)

        assertEquals(proposal, restricted)
    }

    @Test
    fun restrictToLocationsOnlyDoesNotWriteLevels() {
        val levels = listOf(level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a")))
        val proposal = proposeLevelPlacement(levels, map)

        val restricted = proposal.restrictTo(LevelPlacementMode.LOCATIONS_ONLY, map)

        assertTrue(restricted.updatedLevels.isEmpty())
        assertEquals(proposal.updatedWorldMap, restricted.updatedWorldMap)
    }

    @Test
    fun restrictToOrderOnlyKeepsOriginalWorldMap() {
        val levels = listOf(level("a"), level("b"))
        val map = WorldMapData(locations = listOf(location("loc_a", 100, 100, "a")))
        val proposal = proposeLevelPlacement(levels, map)

        val restricted = proposal.restrictTo(LevelPlacementMode.ORDER_ONLY, map)

        assertEquals(map, restricted.updatedWorldMap)
        assertEquals(proposal.updatedLevels, restricted.updatedLevels)
    }
}
