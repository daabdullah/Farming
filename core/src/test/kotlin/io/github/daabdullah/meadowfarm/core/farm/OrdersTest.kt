package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OrdersTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val content = farm.content
    private val orders = game.orders

    @Test
    fun theBoardOpensAtLevelThreeAndGrows() {
        farm.reach(2)
        assertEquals(0, state.orders.size)
        farm.reach(3)
        assertEquals(3, state.orders.count { it.items.isNotEmpty() })
        assertEquals(listOf(0, 0, 3, 3, 4, 5, 9, 9), listOf(1, 2, 3, 8, 9, 15, 39, 60).map { orders.boardSize(it) })
    }

    /** What could be made, worked out separately from the game's own rule. */
    private fun makeable(farm: TestFarm): Set<String> {
        val open = farm.content.crops.values.filter { it.level <= farm.state.level }.map { it.id }.toMutableSet()
        repeat(5) {
            for (recipe in farm.content.recipes.values) {
                if (recipe.level <= farm.state.level && farm.game.isOpen(recipe.workshop) && open.containsAll(recipe.ingredients.keys)) open += recipe.id
            }
            for (animal in farm.state.animals.map { farm.content.animal(it.type) }) if (animal.feed in open) open += animal.product
        }
        return open
    }

    @Test
    fun ordersOnlyAskForWhatThePlayerCanMakeNow() {
        val asked = HashMap<Set<String>, MutableSet<String>>()
        for (seed in 1..30) for (areas in 0..2) for (level in listOf(4, 6, 10, 12, 35, 60)) {
            val farm = TestFarm(content, seed = seed)
            farm.state.level = level
            if (areas > 0) farm.open("mill_yard")
            if (areas > 1) farm.open("bakers_corner")
            farm.game.update()
            val allowed = makeable(farm)
            repeat(12) {
                for ((index, order) in farm.state.orders.withIndex()) {
                    assertTrue(allowed.containsAll(order.items.keys), "level $level, areas $areas: ${order.items}")
                    asked.getOrPut(allowed) { HashSet() } += order.items.keys
                    farm.game.orders.skip(index)
                }
                farm.wait(10 * MINUTE)
            }
        }
        // Everything that can be made is asked for sooner or later.
        for ((allowed, seen) in asked) assertEquals(allowed, seen)
    }

    @Test
    fun amountsRewardsAndTypesFollowTheDesign() {
        for (level in listOf(3, 10, 11, 30, 31, 60)) {
            val farm = TestFarm(content, seed = level)
            farm.state.level = level
            farm.open("mill_yard")
            if (level >= 4) farm.open("bakers_corner")
            repeat(60) {
                for ((index, order) in farm.state.orders.withIndex()) {
                    val types = when { level <= 10 -> 1..2; level <= 30 -> 2..3; else -> 3..4 }
                    assertTrue(order.items.size in types, "level $level: ${order.items}")
                    for ((id, amount) in order.items) {
                        val range = if (content.item(id).kind == ItemKind.CROP) 3 + level / 10..6 + level / 10 else 1..3
                        assertTrue(amount in range, "level $level: $amount $id")
                    }
                    val value = order.items.entries.sumOf { (id, amount) -> content.item(id).sellPrice * amount }
                    assertEquals((value * 120 + 99) / 100, order.coins)
                    assertEquals((value + 7) / 8, order.xp)
                    farm.game.orders.skip(index)
                }
                farm.wait(10 * MINUTE)
            }
        }
    }

    @Test
    fun aNewOrderNeverLeavesTheBoardWithoutAQuickOne() {
        for (seed in 1..60) {
            val farm = TestFarm(content, seed = seed)
            farm.state.level = 10
            farm.game.update()
            repeat(20) { round ->
                val board = farm.state.orders.filter { it.items.isNotEmpty() }
                assertTrue(board.any { order -> order.items.keys.all { (content.crops[it]?.growSeconds ?: 9999) <= 600 } }, "seed $seed")
                farm.game.orders.skip((round + seed) % 3)
                farm.wait(10 * MINUTE)
            }
        }
    }

    @Test
    fun fillingTakesTheItemsAndPays() {
        farm.reach(3)
        state.items.clear()
        state.coins = 0
        state.xp = 0
        val order = state.orders[0]
        assertFalse(orders.canFill(0))
        assertFalse(orders.fill(0))
        order.items.forEach { (id, amount) -> farm.give(id, amount + 1) }
        assertTrue(orders.canFill(0))
        assertTrue(orders.fill(0))
        order.items.keys.forEach { assertEquals(1, game.count(it)) }
        assertEquals(order.coins, state.coins)
        assertEquals(order.xp, state.xp)
        assertTrue(state.orders[0].items.isEmpty())
        assertFalse(orders.fill(0))
    }

    @Test
    fun aFinishedOrSkippedOrderIsReplacedAfterTenMinutes() {
        farm.reach(3)
        val others = state.orders.drop(1)
        assertTrue(orders.skip(0))
        assertFalse(orders.skip(0))
        assertEquals(10 * MINUTE, orders.millisUntilNew(0))
        farm.wait(10 * MINUTE - 1)
        assertTrue(state.orders[0].items.isEmpty())
        farm.wait(1)
        assertTrue(state.orders[0].items.isNotEmpty())
        assertEquals(others, state.orders.drop(1)) // the others wait for the player
        farm.wait(30 * DAY)
        assertEquals(others, state.orders.drop(1))
    }

    @Test
    fun missingItemsCanBeBoughtWithGems() {
        farm.reach(3)
        state.items.clear()
        state.gems = 100
        val gems = game.gemsFor(Cost(items = state.orders[0].items))
        assertTrue(gems > 0)
        assertFalse(orders.fill(0, gemsAgreed = gems - 1))
        assertTrue(orders.fill(0, gemsAgreed = gems))
        assertEquals(100 - gems, state.gems)
    }
}
