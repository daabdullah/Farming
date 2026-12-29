package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OldSavesTest {
    /** Saved at level 4 by the version before land areas: 12 fields, both workshops open. */
    private val farm = TestFarm(state = GameState.fromJson(readTestFile("old_saves/version_1.json"), loadTestContent()))
    private val game = farm.game
    private val state = farm.state

    @Test
    fun nothingOfTheOldFarmIsLost() {
        assertEquals(GameState.VERSION, state.version)
        assertEquals(12, state.plots.size)
        assertEquals(6, state.animals.size)
        assertEquals(701 to 23, state.coins to state.gems)
        assertEquals(17, game.count("wheat"))
        assertTrue(game.isOpen("feed_mill") && game.isOpen("bakery"))
    }

    @Test
    fun theNewFeaturesStart() {
        assertEquals(listOf(1, 2, 3, 4), game.quests.open())
        assertEquals(3, state.orders.size)
        assertEquals("Kamal", game.farmhands.next()?.name)
        assertEquals(50, game.storage.capacity(Room.BARN))
    }

    /** Saved at level 9 by the version before cows. Its six chickens are more than a home holds today. */
    @Test
    fun aFarmFromBeforeTheCowsKeepsEverything() {
        val farm = TestFarm(state = GameState.fromJson(readTestFile("old_saves/version_2.json"), loadTestContent()))
        assertEquals(GameState.VERSION, farm.state.version)
        assertEquals(6, farm.game.livestock.atHome("chicken"))
        assertTrue(!farm.game.livestock.hasRoom("sheep") || !farm.game.livestock.isOpen("sheep"))
        assertEquals(setOf("leghorn", "rhode_island_red"), farm.state.found.getValue("chicken"))
        assertEquals(AreaStep.FOR_SALE, farm.game.land.step("cow_meadow"))
        assertEquals(AreaStep.LOCKED, farm.game.land.step("sheep_hill"))
        assertEquals(1234 to 31, farm.state.coins to farm.state.gems)
        assertEquals(3, farm.game.count("egg"))
        farm.wait(DAY)
        assertEquals(1, farm.game.livestock.collect(1))
        assertEquals(listOf(5, 8, 9), farm.game.quests.open().filter { it in listOf(5, 8, 9) })
    }

    @Test
    fun landThatCameLaterIsNotGivenAwayToOldFarms() {
        assertEquals(setOf("mill_yard", "bakers_corner"), state.areas.keys)
    }

    @Test
    fun everythingIsTheSameAfterSavingAndLoading() {
        farm.reach(6)
        farm.give("egg", 3)
        game.market.place(0, "egg", 3, Price.HIGH)
        game.storage.addReward("plank", 90)
        val text = state.toJson()
        assertEquals(text, GameState.fromJson(text, farm.content).toJson())
        val later = farm.saveAndLoad()
        assertEquals(text, later.state.toJson())
    }
}
