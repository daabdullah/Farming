package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

const val START = 1_800_000_000_000L
const val SECOND = 1000L
const val MINUTE = 60 * SECOND
const val HOUR = 60 * MINUTE
const val DAY = 24 * HOUR

/** A farm for tests that can jump to a level and wait. */
class TestFarm(val content: GameContent = loadTestContent(), state: GameState = GameState.new(content, START), seed: Int = 1) {
    val game = FarmGame(content, state, Random(seed))
    val state = game.state

    fun wait(millis: Long) = game.tick(state.phoneMillis + millis)

    /** Reaches the level the normal way, so rewards and quests start. The storage stays as it is. */
    fun reach(level: Int): TestFarm {
        while (state.level < level) {
            state.xp = content.xpForNextLevel(state.level) - 1
            earnOneXp()
        }
        return this
    }

    /** Collects one egg without using up feed or space. */
    private fun earnOneXp() {
        val items = state.items.toMap()
        val quests = state.quests.mapValues { it.value.counts.toList() }
        val chances = state.missedTools
        state.items.clear()
        state.items["poultry_feed"] = 1
        state.animals[0].fedAt = null
        assertTrue(game.livestock.feed(0))
        state.animals[0].fedAt = state.farmMillis - DAY
        assertEquals(1, game.livestock.collect(0))
        state.items.clear()
        state.items.putAll(items)
        state.mailbox.clear()
        state.missedTools = chances
        for ((level, counts) in quests) counts.forEachIndexed { i, count -> state.quests.getValue(level).counts[i] = count }
    }

    fun give(item: String, amount: Int) {
        state.items[item] = game.count(item) + amount
    }

    /** Opens, clears and repairs an area. */
    fun open(area: String) {
        state.coins += content.area(area).cost
        assertTrue(game.land.buy(area))
        assertTrue(game.land.startClearing(area))
        wait(DAY)
        assertTrue(game.land.repair(area))
    }

    /** Everything of one kind the player has, wherever it is. */
    fun everywhere(item: String): Int = game.count(item) + (state.mailbox[item] ?: 0)

    fun saveAndLoad(): TestFarm = TestFarm(content, GameState.fromJson(state.toJson(), content))
}
