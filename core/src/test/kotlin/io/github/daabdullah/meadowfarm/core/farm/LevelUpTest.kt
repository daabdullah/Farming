package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LevelUpTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state

    @Test
    fun aLevelUpGivesCoinsGemsAndFreeSeeds() {
        farm.reach(2)
        assertEquals(250, state.coins) // 50 x level 1
        assertEquals(12, state.gems)
        assertEquals(5, state.seeds["radish"])
        val news = game.news.filterIsInstance<News.LevelUp>().single()
        assertEquals(LevelUp(2, coins = 50, gems = 2, seeds = 5), news.reward)
        farm.reach(3)
        assertEquals(350, state.coins)
    }

    @Test
    fun levelTenGivesSeedsOfBothNewCrops() {
        state.level = 9
        farm.reach(10)
        assertEquals(20, state.gems)
        assertEquals(5 to 5, state.seeds["tomato"] to state.seeds["onion"])
    }

    @Test
    fun freeSeedsAreUsedBeforeCoins() {
        farm.reach(2)
        state.coins = 1
        state.plots.forEach { it.plowed = true }
        repeat(5) { assertTrue(game.plant(it, "radish")) }
        assertEquals(1, state.coins)
        assertTrue(game.plant(5, "radish"))
        assertEquals(0, state.coins)
    }

    @Test
    fun everyLevelUpToTenShowsWhatIsNew() {
        fun names(level: Int) = farm.content.unlocks(level).map { it.kind to it.name }
        assertEquals(
            listOf(UnlockKind.CROP to "Radish", UnlockKind.AREA to "Mill Yard", UnlockKind.FARMHAND to "Kamal", UnlockKind.FIELDS to "2 more fields"),
            names(2),
        )
        assertTrue(UnlockKind.ORDERS to "Truck orders" in names(3))
        assertTrue(UnlockKind.MARKET to "Market stall" in names(6))
        assertTrue((UnlockKind.AREA to "Baker's Corner") in names(4))
        for (level in 2..10) assertTrue(farm.content.unlocks(level).count { it.kind == UnlockKind.CROP || it.kind == UnlockKind.FIELDS } >= 2)
    }
}
