package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class QuestsTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val content = farm.content
    private val quests = game.quests

    private fun harvest(crop: String, fields: Int) = repeat(fields) {
        state.items[crop] = 0
        state.plots[0].apply { plowed = true; this.crop = crop; wateredAt = START - DAY }
        assertTrue(game.harvest(0))
    }

    @Test
    fun onlyQuestsWhoseFeaturesExistAreInTheGame() {
        // 7 needs a dairy, 10 fishing and 12 goat cheese.
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 8, 9, 16), content.quests.keys.toList())
        assertEquals(listOf("Harvest 12 wheat", "Collect 3 eggs", "Plant 6 corn"), content.quests.getValue(1).tasks.map { it.text })
    }

    @Test
    fun everyTaskIsPossibleAtTheLevelOfItsQuest() {
        for ((level, quest) in content.quests) for (task in quest.tasks) {
            val from = when (task.kind) {
                TaskKind.HARVEST, TaskKind.PLANT -> content.crop(task.target).level
                TaskKind.COLLECT -> content.animals.values.first { it.product == task.target }.level
                TaskKind.MAKE -> content.recipe(task.target).let { maxOf(it.level, content.workshop(it.workshop).level) }
                TaskKind.BUY, TaskKind.BREED -> content.animal(task.target).level
                TaskKind.BUILD -> content.breeding.fromLevel
                TaskKind.OPEN, TaskKind.REPAIR -> content.area(task.target).level
                TaskKind.WELCOME -> content.farmhands.first { it.name == task.target }.level
                TaskKind.ORDER -> 3
                TaskKind.SELL -> 6
            }
            assertTrue(from <= level, "quest $level: ${task.text}")
        }
    }

    @Test
    fun theFirstQuestCountsAndPays() {
        assertEquals(listOf(1), quests.open())
        harvest("wheat", 5)
        assertEquals(10, quests.progress(1, 0))
        assertFalse(quests.claim(1))
        harvest("wheat", 2)
        assertEquals(12, quests.progress(1, 0)) // stops at the goal
        repeat(3) { state.animals[it % 2].fedAt = START - DAY; assertEquals(1, game.livestock.collect(it % 2)) }
        state.coins = 6
        repeat(6) { state.plots[it].apply { plowed = true; crop = null }; assertTrue(game.plant(it, "corn")) }
        assertTrue(quests.isFinished(1))
        state.xp = 0
        val tools = listOf("plank", "nail", "brick").sumOf { farm.everywhere(it) }
        val coins = state.coins
        assertTrue(quests.claim(1))
        assertEquals(coins + 20, state.coins)
        assertEquals(1, state.xp) // 10% of 10
        assertEquals(tools + 1, listOf("plank", "nail", "brick").sumOf { farm.everywhere(it) })
        assertFalse(quests.claim(1))
        assertFalse(1 in quests.open())
    }

    @Test
    fun aQuestStartsAtItsLevelAndOldOnesStayOpen() {
        harvest("wheat", 1)
        farm.reach(3)
        assertEquals(listOf(1, 2, 3), quests.open())
        assertEquals(2, quests.progress(1, 0))
        farm.wait(30 * DAY)
        assertEquals(listOf(1, 2, 3), farm.saveAndLoad().game.quests.open())
    }

    @Test
    fun workDoneBeforeAQuestStartsDoesNotCount() {
        state.level = 5
        state.items.clear()
        game.update()
        harvest("wheat", 1)
        farm.reach(6)
        assertEquals(0, quests.progress(6, 0))
        harvest("strawberry", 1)
        assertEquals(2, quests.progress(6, 0))
    }

    @Test
    fun theSecondQuestFollowsTheRealSteps() {
        farm.reach(2)
        assertEquals(listOf(0, 0, 0), (0..2).map { quests.progress(2, it) })
        farm.open("mill_yard")
        state.coins += 50
        game.farmhands.hire()
        farm.give("wheat", 4)
        farm.give("corn", 2)
        repeat(2) { assertTrue(game.craft("poultry_feed")) }
        farm.wait(HOUR)
        game.collectWorkshop("feed_mill")
        assertEquals(listOf(1, 1, 2), (0..2).map { quests.progress(2, it) }) // batches, not pieces
        assertTrue(quests.claim(2))
    }

    @Test
    fun ordersMarketAndTheOvenCount() {
        farm.reach(6)
        assertEquals(0, quests.progress(4, 1))
        farm.open("mill_yard")
        farm.open("bakers_corner")
        assertEquals(1, quests.progress(4, 0))
        assertEquals(1, quests.progress(4, 1))
        state.orders[0].items.forEach { (id, amount) -> farm.give(id, amount) }
        assertTrue(game.orders.fill(0))
        assertEquals(1, quests.progress(3, 2))
        farm.give("egg", 4)
        game.market.place(0, "egg", 4, Price.LOW)
        assertEquals(0, quests.progress(6, 1))
        farm.wait(HOUR)
        game.market.collect(0)
        assertEquals(4, quests.progress(6, 1))
    }

    @Test
    fun aRewardThatDoesNotFitWaitsInTheMailbox() {
        farm.give("poultry_feed", game.storage.free(Room.BARN))
        state.quests.getValue(1).counts.apply { this[0] = 12; this[1] = 3; this[2] = 6 }
        assertTrue(quests.claim(1))
        assertEquals(1, state.mailbox.values.sum())
    }
}
