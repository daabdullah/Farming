package io.github.daabdullah.meadowfarm.core.farm

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LivestockTest {
    private val content = loadTestContent()
    private val farm = TestFarm(content)
    private val game = farm.game
    private val state = farm.state
    private val livestock = game.livestock

    private val types = listOf("chicken", "cow", "sheep", "goat", "horse", "rabbit")

    /** All land with animals, at a high level. */
    private fun openEverything(level: Int = 60) {
        state.level = level
        state.barnUpgrades = 400
        for (area in content.areas.keys) farm.open(area)
        state.coins = 1_000_000
    }

    @Test
    fun allThirtySixBreedsAreInTheGame() {
        assertEquals(types, content.animals.keys.toList())
        assertEquals(36, content.animals.values.sumOf { it.breeds.size })
        for (type in content.animals.values) {
            assertEquals(listOf(Rarity.COMMON, Rarity.COMMON, Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC), type.breeds.map { it.rarity })
            assertEquals(6, type.breeds.map { it.id }.toSet().size)
            assertTrue(type.feed in content.recipes, type.id)
            // The first chicken feed is a gift.
            assertTrue(content.recipe(type.feed).level <= maxOf(2, type.level), type.id)
        }
    }

    @Test
    fun aNewFarmHasTwoFreeChickens() {
        assertEquals(2, state.animals.size)
        assertEquals(4, livestock.homeSize("chicken"))
        assertEquals(30, livestock.price("chicken"))
        assertEquals(setOf("leghorn", "rhode_island_red"), state.found.getValue("chicken").toSet())
    }

    @Test
    fun homesGrowByTwoEveryFiveLevelsUpToTwelve() {
        val sizes = listOf(5, 9, 10, 14, 15, 20, 25, 30, 60).map { livestock.homeSize("cow", it) }
        assertEquals(listOf(4, 4, 6, 6, 8, 10, 12, 12, 12), sizes)
        assertEquals(6, livestock.nextHomeLevel("chicken"))
        state.level = 60
        assertNull(livestock.nextHomeLevel("rabbit"))
    }

    @Test
    fun eachFurtherAnimalCostsTenPercentMore() {
        openEverything()
        val prices = List(5) { livestock.price("cow").also { assertTrue(livestock.buy("cow", "holstein")) } }
        assertEquals(listOf(150, 165, 181, 199, 219), prices)
        assertEquals(1_000_000 - prices.sum(), state.coins)
        assertEquals(270, livestock.price("sheep"))
    }

    @Test
    fun animalsNeedTheirLevelTheirLandAndAPlace() {
        state.coins = 10_000
        assertFalse(livestock.buy("cow", "holstein"))
        assertTrue(livestock.buy("chicken", "leghorn"))
        assertFalse(livestock.buy("chicken", "rhode_island_red")) // sold from level 4
        assertFalse(livestock.buy("chicken", "ayam_cemani"))
        assertTrue(livestock.buy("chicken", "leghorn"))
        assertFalse(livestock.buy("chicken", "leghorn")) // the coop is full
        state.level = 5
        assertFalse(livestock.buy("cow", "holstein"))
        for (area in listOf("mill_yard", "bakers_corner", "cow_meadow")) farm.open(area)
        assertTrue(livestock.buy("cow", "holstein"))
        assertFalse(livestock.buy("cow", "jersey"))
        state.level = 8
        assertTrue(livestock.buy("cow", "jersey"))
        assertEquals(10_000 - 30 - 33 - 150 - 165, state.coins)
    }

    @Test
    fun missingCoinsCostGemsOnlyIfThePlayerAgrees() {
        state.coins = 5
        assertFalse(livestock.buy("chicken", "leghorn"))
        assertEquals(5 to 10, state.coins to state.gems)
        assertTrue(livestock.buy("chicken", "leghorn", gemsAgreed = 1))
        assertEquals(0 to 9, state.coins to state.gems)
    }

    @Test
    fun everyTypeGivesItsProductAfterItsTime() {
        openEverything()
        for (type in content.animals.values) {
            val index = state.animals.size
            assertTrue(livestock.buy(type.id, type.breeds[0].id))
            state.items.clear()
            assertFalse(livestock.feed(index))
            farm.give(type.feed, 1)
            assertTrue(livestock.feed(index))
            assertFalse(livestock.feed(index))
            farm.wait(type.productSeconds * SECOND - 1)
            assertEquals(AnimalStatus.BUSY, livestock.status(index))
            farm.wait(1)
            assertEquals(AnimalStatus.READY, livestock.status(index))
            val area = type.homes.firstNotNullOfOrNull { content.areaOf(it) }
            if (area != null) assertEquals(AreaStep.REPAIRED, game.land.step(area.id))
            val before = game.count(type.product)
            assertEquals(1, livestock.collect(index)) // common breeds never give two
            assertEquals(before + 1, game.count(type.product))
            if (area != null) assertEquals(AreaStep.COMPLETE, game.land.step(area.id))
            assertEquals(AnimalStatus.HUNGRY, livestock.status(index))
            assertEquals((content.item(type.product).sellPrice + 9) / 10, type.xp)
        }
    }

    @Test
    fun rarerBreedsGiveTwoProductsAsOftenAsStated() {
        openEverything()
        for ((breed, percent) in listOf("plymouth_rock" to 10, "silkie" to 25, "ayam_cemani" to 50)) {
            state.animals += GameState.Animal("chicken", breed)
            val index = state.animals.lastIndex
            var double = 0
            repeat(20_000) {
                state.items["egg"] = 0
                state.animals[index].fedAt = state.farmMillis - DAY
                if (livestock.collect(index) == 2) double++
                state.level = 60
            }
            assertTrue(abs(double / 200.0 - percent) < 1.5, "$breed: $double")
        }
    }

    @Test
    fun aFullBarnLosesNothing() {
        state.animals += GameState.Animal("chicken", "ayam_cemani")
        repeat(40) {
            state.items.clear()
            state.mailbox.clear()
            farm.give("poultry_feed", 49)
            state.animals[2].fedAt = state.farmMillis - DAY
            val amount = livestock.collect(2)
            assertEquals(amount, farm.everywhere("egg"))
            assertEquals(1, game.count("egg"))
        }
        state.items["poultry_feed"] = 50
        state.items["egg"] = 0
        state.animals[2].fedAt = state.farmMillis - DAY
        assertEquals(0, livestock.collect(2))
        assertEquals(AnimalStatus.READY, livestock.status(2))
    }

    @Test
    fun aHungryAnimalWaitsForever() {
        farm.wait(400 * DAY)
        assertEquals(2, state.animals.size)
        assertEquals(AnimalStatus.HUNGRY, livestock.status(0))
    }

    @Test
    fun pettingGivesOneXpOnceADay() {
        val xp = state.xp
        assertTrue(livestock.pet(0))
        assertFalse(livestock.pet(0))
        assertTrue(livestock.pet(1))
        assertEquals(xp + 2, state.xp)
        farm.wait(DAY)
        assertTrue(livestock.pet(0))
        assertFalse(farm.saveAndLoad().game.livestock.pet(0))
    }

    @Test
    fun restingAnimalsMakeRoomAndAreNeverLost() {
        state.coins = 10_000
        livestock.buy("chicken", "leghorn")
        livestock.buy("chicken", "leghorn")
        assertFalse(livestock.hasRoom("chicken"))
        assertTrue(livestock.rest(0))
        assertFalse(livestock.rest(0))
        assertFalse(livestock.feed(0))
        assertTrue(livestock.buy("chicken", "leghorn"))
        assertFalse(livestock.bringHome(0))
        val later = farm.saveAndLoad()
        later.wait(400 * DAY)
        assertEquals(5, later.state.animals.size)
        assertTrue(later.game.livestock.rest(1))
        assertTrue(later.game.livestock.bringHome(0))
        assertEquals(4, later.game.livestock.atHome("chicken"))
    }

    @Test
    fun theProductWaitsWhileAnAnimalRests() {
        assertTrue(livestock.feed(0))
        assertTrue(livestock.rest(0))
        farm.wait(DAY)
        assertEquals(0, livestock.collect(0))
        assertTrue(livestock.bringHome(0))
        assertEquals(1, livestock.collect(0))
    }

    @Test
    fun newBreedsGiveXpOnceAndCollectionsGiveGems() {
        state.level = 59
        val chicken = content.animal("chicken")
        val gems = state.gems
        val expected = mapOf("plymouth_rock" to (50 to 5), "sussex" to (50 to 0), "silkie" to (150 to 0), "ayam_cemani" to (400 to 20))
        for ((breed, reward) in expected) {
            state.xp = 0
            livestock.discover("chicken", breed)
            assertEquals(reward.first, state.xp)
            assertEquals(News.NewBreed("chicken", chicken.breed(breed), reward.first, reward.second), game.news.last { it is News.NewBreed })
            livestock.discover("chicken", breed)
            assertEquals(reward.first, state.xp)
        }
        assertEquals(gems + 25, state.gems)
        assertEquals(6, livestock.foundCount("chicken"))
    }

    @Test
    fun theLevelCardsShowAnimalsBreedsAndTheBarn() {
        fun names(level: Int) = content.unlocks(level).map { it.kind to it.id }
        assertTrue(UnlockKind.ANIMAL to "cow" in names(5))
        assertTrue(UnlockKind.BREED to "cow_jersey" in names(8))
        assertTrue(UnlockKind.BREEDING to "breeding_barn" in names(8))
        assertTrue(UnlockKind.BREED to "chicken_rhode_island_red" in names(4))
        assertTrue(UnlockKind.ANIMAL to "rabbit" in names(22))
    }
}
