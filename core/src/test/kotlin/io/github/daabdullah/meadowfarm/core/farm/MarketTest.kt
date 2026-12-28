package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MarketTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val market = game.market

    @Test
    fun theFarmGateBuysAnythingAtHalfPriceAtAnyLevel() {
        farm.give("egg", 3)
        state.coins = 0
        assertTrue(market.sellAtGate("egg", 2))
        assertEquals(10, state.coins)
        assertEquals(1, game.count("egg"))
        assertEquals(0, state.xp)
        farm.give("bread", 1)
        assertTrue(market.sellAtGate("bread", 1)) // half of 15, rounded down
        assertEquals(17, state.coins)
        for (amount in listOf(0, -5, 2)) assertFalse(market.sellAtGate("egg", amount))
        assertEquals(1, game.count("egg"))
    }

    @Test
    fun shelvesOpenWithTheLevel() {
        assertEquals(listOf(0, 0, 4, 4, 8, 8), listOf(1, 5, 6, 22, 23, 60).map { market.shelfCount(it) })
        farm.give("egg", 5)
        assertFalse(market.place(0, "egg", 5, Price.NORMAL))
        farm.reach(6)
        assertTrue(market.place(0, "egg", 5, Price.NORMAL))
        assertEquals(0, game.count("egg"))
        farm.give("egg", 5)
        assertFalse(market.place(0, "egg", 5, Price.NORMAL)) // taken
        assertFalse(market.place(4, "egg", 5, Price.NORMAL)) // no such shelf
        assertFalse(market.place(1, "egg", 11, Price.NORMAL))
        assertFalse(market.place(1, "egg", 6, Price.NORMAL)) // more than owned
        assertFalse(market.place(1, "egg", 0, Price.NORMAL))
        assertEquals(5, game.count("egg"))
    }

    @Test
    fun pricesDecideHowLongItTakes() {
        farm.reach(6)
        for ((price, expected) in listOf(Price.LOW to (5 * MINUTE to 80), Price.NORMAL to (30 * MINUTE to 100), Price.HIGH to (2 * HOUR to 120))) {
            farm.give("egg", 10)
            state.coins = 0
            assertTrue(market.place(1, "egg", 10, price))
            assertEquals(expected.second, market.coins(1))
            farm.wait(expected.first - 1)
            assertFalse(market.isSold(1))
            assertEquals(0, market.collect(1))
            farm.wait(1)
            assertTrue(market.isSold(1))
            assertEquals(expected.second, market.collect(1))
            assertEquals(expected.second, state.coins)
            assertEquals(0, market.collect(1))
        }
    }

    @Test
    fun salesAreRightAfterAMinuteEightHoursAndThirtyDaysAway() {
        farm.reach(6)
        farm.give("egg", 9)
        Price.entries.forEachIndexed { shelf, price -> market.place(shelf, "egg", 3, price) }
        for ((away, sold) in listOf(MINUTE to 0, 8 * HOUR to 3, 30 * DAY to 3)) {
            val later = farm.saveAndLoad()
            later.wait(away)
            assertEquals(sold, (0..2).count { later.game.market.isSold(it) })
        }
    }

    @Test
    fun goodsCanBeTakenBackButNeverGetLost() {
        farm.reach(6)
        state.items.clear()
        farm.give("egg", 5)
        market.place(0, "egg", 5, Price.HIGH)
        farm.give("bread", 48)
        assertFalse(market.takeBack(0)) // only 2 places left
        assertEquals(5, state.shelves[0].amount)
        state.items["bread"] = 0
        assertTrue(market.takeBack(0))
        assertEquals(5, game.count("egg"))
        assertFalse(market.takeBack(0))
        market.place(0, "egg", 5, Price.LOW)
        farm.wait(HOUR)
        assertFalse(market.takeBack(0)) // already sold
        assertEquals(40, market.collect(0))
    }

    @Test
    fun gemsFinishASale() {
        farm.reach(6)
        farm.give("egg", 1)
        market.place(2, "egg", 1, Price.HIGH)
        assertEquals(2, game.gemCost(FarmTimer.Shelf(2)))
        assertTrue(game.finishNow(FarmTimer.Shelf(2)))
        assertTrue(market.isSold(2))
    }

    @Test
    fun aPlayerWithNothingGetsWheatSeeds() {
        state.coins = 0
        state.items.clear()
        game.update()
        assertEquals(6, state.seeds["wheat"])
        assertTrue(News.FreeSeeds in game.news)
        repeat(6) {
            assertTrue(game.plow(it))
            assertTrue(game.plant(it, "wheat"))
        }
        assertEquals(0, state.coins)
        game.update()
        assertEquals(0, state.seeds["wheat"] ?: 0) // crops are on the way
    }

    @Test
    fun aPlayerWhoStillHasSomethingGetsNoSeeds() {
        val ways = listOf<(TestFarm) -> Unit>(
            { it.state.coins = 1 },
            { it.state.items["egg"] = 1 },
            { it.state.mailbox["egg"] = 1 },
            { it.state.plots[0].apply { plowed = true; crop = "wheat" } },
            { it.state.animals[0].fedAt = START },
        )
        for (way in ways) {
            val farm = TestFarm()
            farm.state.coins = 0
            farm.state.items.clear()
            way(farm)
            farm.game.update()
            assertEquals(emptyMap(), farm.state.seeds.toMap())
        }
    }
}
