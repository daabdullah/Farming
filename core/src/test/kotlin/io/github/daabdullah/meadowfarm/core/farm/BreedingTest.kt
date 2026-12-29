package io.github.daabdullah.meadowfarm.core.farm

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BreedingTest {
    private val content = loadTestContent()
    private val farm = TestFarm(content)
    private val game = farm.game
    private val state = farm.state
    private val breeding = game.breeding
    private val livestock = game.livestock

    private fun barn(level: Int = 8) {
        state.level = level
        state.coins = 1_000_000
        assertTrue(breeding.build())
    }

    private fun add(type: String, breed: String): Int {
        state.animals += GameState.Animal(type, breed)
        return state.animals.lastIndex
    }

    /** Breeds the same two parents many times through the real rules. Returns how often each breed came. */
    private fun many(times: Int, a: Int, b: Int, sureCounts: Boolean = false): Map<String, Int> {
        val seen = HashMap<String, Int>()
        repeat(times) {
            state.coins = 1_000_000
            if (!sureCounts) state.missedUpgrades.clear()
            check(breeding.breed(a, b))
            seen.merge(state.pairs.last().breed, 1, Int::plus)
            state.pairs.clear()
        }
        return seen
    }

    private fun assertMatches(expected: Map<Breed, Double>, seen: Map<String, Int>, times: Int) {
        assertEquals(1.0, expected.values.sum(), 1e-9)
        assertEquals(expected.keys.map { it.id }.toSet(), seen.keys)
        for ((breed, chance) in expected) {
            assertTrue(abs(seen.getValue(breed.id) / times.toDouble() - chance) < 0.006, "${breed.name}: ${seen[breed.id]} of $times, stated $chance")
        }
    }

    @Test
    fun hundredThousandBreedingsMatchTheChancesOnTheScreen() {
        barn()
        // Leghorn with Leghorn: 70% common, 25% uncommon (two breeds), 5% rare
        val a = add("chicken", "leghorn")
        val shown = breeding.chances("chicken", "leghorn", "leghorn", sure = false)
        assertEquals(mapOf("leghorn" to 70, "plymouth_rock" to 12, "sussex" to 12, "silkie" to 5), shown.entries.associate { it.key.id to (it.value * 100 + 1e-6).toInt() })
        assertMatches(shown, many(TIMES, 0, a), TIMES)
    }

    @Test
    fun differentParentsAreTheBaseEquallyOften() {
        barn()
        val a = add("sheep", "merino")
        val b = add("sheep", "jacob") // rare
        val shown = breeding.chances("sheep", "merino", "jacob", sure = false)
        // Half of 70% Merino, half of 5% + 70% Jacob, half of 30% epic
        assertEquals(0.35, shown.getValue(content.animal("sheep").breed("merino")), 1e-9)
        assertEquals(0.375, shown.getValue(content.animal("sheep").breed("jacob")), 1e-9)
        assertEquals(0.15, shown.getValue(content.animal("sheep").breed("valais_blacknose")), 1e-9)
        assertMatches(shown, many(TIMES, a, b), TIMES)
    }

    @Test
    fun nothingIsBetterThanEpic() {
        barn()
        val a = add("goat", "nigerian_dwarf")
        val b = add("goat", "nigerian_dwarf")
        assertEquals(mapOf("nigerian_dwarf" to 1000), many(1000, a, b, sureCounts = true))
        assertEquals(mapOf("nigerian_dwarf" to 1.0), breeding.chances("goat", "nigerian_dwarf", "nigerian_dwarf", sure = true).mapKeys { it.key.id })
    }

    @Test
    fun afterEightTriesWithoutAnUpgradeTheNextIsSureInAHundredThousandBreedings() {
        barn()
        val a = add("cow", "holstein")
        val b = add("cow", "holstein")
        var row = 0
        var longest = 0
        var upgrades = 0
        repeat(TIMES) {
            state.coins = 1_000_000
            assertEquals(8 - row, breeding.triesUntilSure("cow"))
            check(breeding.breed(a, b))
            val upgraded = state.pairs.last().breed != "holstein"
            state.pairs.clear()
            if (row == 8) assertTrue(upgraded, "the ninth try was not upgraded")
            if (upgraded) { row = 0; upgrades++ } else row++
            longest = maxOf(longest, row)
        }
        assertEquals(8, longest)
        // On average an upgrade takes (1 - 0.7^8) / 0.3 + 0.7^8 tries.
        val missed = Math.pow(0.7, 8.0)
        val expected = 1 / ((1 - missed) / 0.3 + missed)
        assertTrue(abs(upgrades / TIMES.toDouble() - expected) < 0.006, "$upgrades upgrades, expected ${expected * TIMES}")
    }

    @Test
    fun aSureUpgradeKeepsTheSharesOfOneAndTwoTiers() {
        barn()
        val shown = breeding.chances("horse", "morgan", "morgan", sure = true)
        assertEquals(25.0 / 30, shown.filterKeys { it.rarity == Rarity.UNCOMMON }.values.sum(), 1e-9)
        assertEquals(5.0 / 30, shown.filterKeys { it.rarity == Rarity.RARE }.values.sum(), 1e-9)
        val a = add("horse", "morgan")
        val b = add("horse", "morgan")
        val seen = HashMap<String, Int>()
        repeat(TIMES) {
            state.coins = 1_000_000
            state.missedUpgrades["horse"] = 8
            check(breeding.breed(a, b))
            seen.merge(state.pairs.last().breed, 1, Int::plus)
            state.pairs.clear()
        }
        assertMatches(shown, seen, TIMES)
    }

    @Test
    fun eachTypeCountsItsOwnTries() {
        barn(40)
        state.missedUpgrades["cow"] = 5
        assertEquals(3, breeding.triesUntilSure("cow"))
        assertEquals(8, breeding.triesUntilSure("chicken"))
        assertEquals(3, farm.saveAndLoad().game.breeding.triesUntilSure("cow"))
    }

    @Test
    fun theBarnIsBuiltAtLevelEight() {
        state.coins = 1000
        assertFalse(breeding.build())
        state.level = 8
        assertFalse(breeding.breed(0, 1))
        assertTrue(breeding.build())
        assertEquals(600, state.coins) // 50 x level 8
        assertFalse(breeding.build())
        assertTrue(farm.saveAndLoad().state.breedingBarn)
    }

    @Test
    fun oneTwoAndThreePairs() {
        assertEquals(listOf(0, 1, 1, 2, 2, 3, 3), listOf(7, 8, 19, 20, 39, 40, 60).map { breeding.mostPairs(it) })
        barn(20)
        assertTrue(breeding.breed(0, 1))
        assertTrue(breeding.breed(0, 1))
        assertFalse(breeding.breed(0, 1))
    }

    @Test
    fun parentsMustBeTwoAdultsOfOneTypeAndItCostsTenTimesTheLevel() {
        barn()
        val cow = add("cow", "holstein")
        assertFalse(breeding.breed(0, 0))
        assertFalse(breeding.breed(0, cow))
        state.animals[1].meals = 2
        assertFalse(breeding.breed(0, 1))
        state.animals[1].meals = null
        state.coins = 9
        assertFalse(breeding.breed(0, 1))
        assertEquals(0, state.pairs.size)
        state.coins = 10
        assertTrue(breeding.breed(0, 1))
        assertEquals(0, state.coins)
        assertEquals(listOf(10, 50, 90, 120, 160, 220), content.animals.keys.map { breeding.cost(it) })
    }

    @Test
    fun parentsStillGiveProducts() {
        barn()
        assertTrue(livestock.feed(0))
        assertTrue(breeding.breed(0, 1))
        farm.wait(20 * MINUTE)
        assertEquals(1, livestock.collect(0))
    }

    @Test
    fun theTimeDependsOnTheBaby() {
        for ((breed, hours) in listOf("holstein" to 1, "ayrshire" to 4, "red_chittagong" to 12, "highland" to 24)) {
            state.pairs.clear()
            state.pairs += GameState.Pair("cow", breed, state.farmMillis)
            assertEquals(hours * HOUR, breeding.millisLeft(0))
            assertFalse(breeding.welcome(0))
            assertEquals(hours, game.gemCost(FarmTimer.Pair(0)))
        }
    }

    @Test
    fun aBabyNeedsThreeMealsAnHourApart() {
        barn()
        state.pairs += GameState.Pair("chicken", "silkie", state.farmMillis - DAY)
        val xp = state.xp
        assertTrue(breeding.welcome(0))
        assertEquals(xp + 150, state.xp)
        val baby = state.animals.lastIndex
        assertTrue(livestock.isBaby(baby))
        farm.give("poultry_feed", 10)
        assertTrue(livestock.feed(baby))
        assertFalse(livestock.feed(baby))
        farm.wait(HOUR - 1)
        assertFalse(livestock.feed(baby))
        farm.wait(1)
        assertTrue(livestock.feed(baby))
        assertEquals(0, livestock.collect(baby))
        farm.wait(30 * DAY)
        assertEquals(0, livestock.collect(baby))
        assertTrue(livestock.isBaby(baby))
        assertTrue(livestock.feed(baby))
        assertFalse(livestock.isBaby(baby))
        assertEquals(AnimalStatus.HUNGRY, livestock.status(baby))
        assertTrue(livestock.feed(baby))
        farm.wait(20 * MINUTE)
        assertTrue(livestock.collect(baby) > 0)
    }

    @Test
    fun aBabyWaitsInTheBarnWhileItsHomeIsFull() {
        barn()
        repeat(4) { add("chicken", "leghorn") }
        assertFalse(livestock.hasRoom("chicken"))
        assertTrue(breeding.breed(0, 1))
        farm.wait(400 * DAY)
        assertFalse(breeding.welcome(0))
        assertEquals(1, farm.saveAndLoad().state.pairs.size)
        assertFalse(breeding.breed(0, 1))
        assertTrue(livestock.rest(0))
        assertTrue(breeding.welcome(0))
        assertEquals(0, state.pairs.size)
    }

    @Test
    fun breedingGoesOnWhileTheAppIsClosedAndGemsFinishIt() {
        for (away in listOf(MINUTE, 8 * HOUR, 30 * DAY)) {
            state.pairs.clear()
            state.pairs += GameState.Pair("cow", "red_chittagong", state.farmMillis)
            val later = farm.saveAndLoad()
            later.wait(away)
            assertEquals((12 * HOUR - away).coerceAtLeast(0), later.game.breeding.millisLeft(0))
        }
        state.gems = 11
        assertFalse(game.finishNow(FarmTimer.Pair(0)))
        state.gems = 12
        assertTrue(game.finishNow(FarmTimer.Pair(0)))
        assertEquals(0, state.gems)
        assertEquals(0, breeding.millisLeft(0))
    }

    @Test
    fun theBreedingQuestCanBeFinished() {
        farm.reach(8)
        state.coins = 1000
        assertTrue(breeding.build())
        assertTrue(breeding.breed(0, 1))
        assertEquals(listOf(1, 1, 0), (0..2).map { game.quests.progress(8, it) })
    }

    private companion object {
        const val TIMES = 100_000
    }
}
