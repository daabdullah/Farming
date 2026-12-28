package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LandTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val land = game.land

    @Test
    fun anAreaGoesFromPayingToItsFirstProduct() {
        assertEquals(AreaStep.LOCKED, land.step("mill_yard"))
        assertFalse(land.buy("mill_yard"))
        farm.reach(2)
        state.coins = 25
        val xp = state.xp
        assertEquals(AreaStep.FOR_SALE, land.step("mill_yard"))
        assertTrue(land.buy("mill_yard"))
        assertEquals(5, state.coins)
        assertEquals(xp + 10, state.xp) // 5 x level 2
        assertFalse(land.buy("mill_yard"))
        assertFalse(game.isOpen("feed_mill"))

        assertEquals(AreaStep.OVERGROWN, land.step("mill_yard"))
        assertFalse(land.repair("mill_yard"))
        assertTrue(land.startClearing("mill_yard"))
        assertFalse(land.startClearing("mill_yard"))
        assertEquals(AreaStep.CLEARING, land.step("mill_yard"))
        assertEquals(0, land.cleared("mill_yard"))
        farm.wait(10 * SECOND)
        assertEquals(1, land.cleared("mill_yard"))
        farm.wait(game.millisLeft(FarmTimer.Area("mill_yard")) - 1)
        assertEquals(AreaStep.CLEARING, land.step("mill_yard"))
        farm.wait(1)
        assertEquals(AreaStep.CLEARED, land.step("mill_yard"))
        assertEquals(1, game.count("plank"))
        assertEquals(1, game.count("nail"))

        assertFalse(game.isOpen("feed_mill"))
        assertTrue(land.repair("mill_yard"))
        assertEquals(0, game.count("plank"))
        assertEquals(AreaStep.REPAIRED, land.step("mill_yard"))
        assertTrue(game.isOpen("feed_mill"))

        farm.give("wheat", 2)
        farm.give("corn", 1)
        assertTrue(game.craft("poultry_feed"))
        farm.wait(5 * MINUTE)
        assertEquals(AreaStep.REPAIRED, land.step("mill_yard"))
        game.collectWorkshop("feed_mill")
        assertEquals(AreaStep.COMPLETE, land.step("mill_yard"))
    }

    @Test
    fun areasOpenInOrder() {
        farm.reach(4)
        state.coins = 1000
        assertEquals(AreaStep.LOCKED, land.step("bakers_corner"))
        assertFalse(land.buy("bakers_corner"))
        assertTrue(land.buy("mill_yard"))
        assertTrue(land.buy("bakers_corner"))
    }

    @Test
    fun landNeedsItsCoins() {
        farm.reach(2)
        state.coins = 19
        assertFalse(land.buy("mill_yard"))
        assertEquals(19, state.coins)
        assertTrue(land.buy("mill_yard", gemsAgreed = 1))
        assertEquals(0, state.coins)
    }

    @Test
    fun clearingAlwaysGivesEnoughToRepairEvenWithAFullBarn() {
        for (area in farm.content.areas.values) {
            for ((tool, needed) in area.repair) {
                assertTrue(area.obstacles.sumOf { it.gives[tool] ?: 0 } >= needed, "${area.id} $tool")
            }
            val up = { n: Int -> (area.level + n - 1) / n }
            val expected = mapOf("plank" to up(2), "nail" to up(3), "brick" to area.level / 5).filterValues { it > 0 }
            assertEquals(expected, area.repair, area.id)
        }
        farm.reach(2)
        state.coins = 100
        land.buy("mill_yard")
        land.startClearing("mill_yard")
        farm.give("poultry_feed", game.storage.free(Room.BARN))
        farm.wait(DAY)
        assertEquals(1, state.mailbox["plank"])
        assertEquals(1, state.mailbox["nail"])
        farm.wait(DAY)
        assertEquals(1, farm.everywhere("plank")) // given only once
    }

    @Test
    fun clearingContinuesWhileTheAppIsClosedAndCanBeFinishedWithGems() {
        farm.reach(2)
        state.coins = 100
        land.buy("mill_yard")
        land.startClearing("mill_yard")
        val later = farm.saveAndLoad()
        later.wait(30 * DAY)
        assertEquals(AreaStep.CLEARED, later.game.land.step("mill_yard"))
        assertEquals(1, later.game.count("plank"))

        assertTrue(game.finishNow(FarmTimer.Area("mill_yard")))
        assertEquals(AreaStep.CLEARED, land.step("mill_yard"))
        assertEquals(1, game.count("plank"))
    }

    @Test
    fun clearingTimesFollowTheDesign() {
        val seconds = farm.content.areas.values.flatMap { it.obstacles }.associate { it.kind to it.seconds }
        assertEquals(10, seconds["weeds"])
        assertEquals(60, seconds["small_tree"])
        assertEquals(180, seconds["rock"])
    }

    @Test
    fun mariumClearsUntilTheLumberjackIsHome() {
        farm.reach(2)
        assertEquals("Marium", land.clearer)
        state.coins = 100
        game.farmhands.hire()
        assertEquals("Kamal", land.clearer)
    }

    // Fields

    @Test
    fun fieldsHaveALimitPerLevelAndCostFiveTimesTheLevel() {
        assertEquals(6, state.plots.size)
        assertEquals(6, game.fieldLimit())
        assertFalse(game.buyField())
        farm.reach(2)
        state.coins = 25
        assertEquals(10, game.fieldCost().coins)
        assertTrue(game.buyField())
        assertTrue(game.buyField())
        assertEquals(8, state.plots.size)
        assertEquals(5, state.coins)
        assertFalse(game.buyField())
        farm.reach(3)
        state.coins = 14
        assertFalse(game.buyField()) // costs 15
        assertEquals(8, state.plots.size)
        state.coins = 15
        assertTrue(game.buyField())
        assertEquals(0, state.coins)
    }

    @Test
    fun fieldsStopWhereTheMapEnds() {
        farm.state.level = 60
        assertEquals(farm.content.economy.fieldPlaces, game.fieldLimit())
        for (level in 1..10) assertEquals(listOf(6, 8, 10, 12, 14, 16, 18, 20, 22, 24)[level - 1], farm.content.fieldLimit(level))
    }
}
