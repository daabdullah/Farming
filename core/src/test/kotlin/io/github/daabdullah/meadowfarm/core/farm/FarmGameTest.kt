package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

fun readTestFile(name: String): String =
    checkNotNull(GameContent::class.java.classLoader.getResource(name)) { "Missing $name" }.readText()

fun loadTestContent(design: String = GameContent.designText()): GameContent = GameContent.load(::readTestFile, design)

class FarmGameTest {
    private val farm = TestFarm()
    private val content = farm.content
    private val game = farm.game
    private val state = farm.state

    private fun wait(millis: Long) = farm.wait(millis)

    private fun plantAndWater(plot: Int, crop: String) {
        assertTrue(game.plow(plot))
        assertTrue(game.plant(plot, crop))
        assertTrue(game.water(plot))
    }

    private fun give(item: String, amount: Int) = farm.give(item, amount)

    /** Level 4 with both workshops and nothing but feed in storage. */
    private fun openWorkshops() {
        farm.reach(4)
        farm.open("mill_yard")
        farm.open("bakers_corner")
        state.items.clear()
        give("poultry_feed", 10)
        state.xp = 0
        state.coins = 200
        state.gems = 10
    }

    // Start and content

    @Test
    fun newPlayersGetTheStartingAmountsFromThePlan() {
        assertEquals(200, state.coins)
        assertEquals(10, state.gems)
        assertEquals(1, state.level)
        assertEquals(6, state.plots.size)
        assertEquals(mapOf("wheat" to 12, "poultry_feed" to 10), state.items.toMap())
    }

    @Test
    fun contentMatchesThePlan() {
        assertEquals(120, content.crop("wheat").growSeconds)
        assertEquals(300, content.crop("corn").growSeconds)
        assertEquals(1200, content.animal("chicken").productSeconds)
        assertEquals(listOf(2, 2, 1, 1), Rarity.entries.map { r -> content.animal("chicken").breeds.count { it.rarity == r } })
        assertEquals(2, content.workshop("feed_mill").level)
        assertEquals(4, content.workshop("bakery").level)
        assertEquals(2, content.recipe("poultry_feed").level)
        assertEquals(4, content.recipe("corn_muffin").level)
    }

    @Test
    fun craftedGoodsSellForMoreThanTheirIngredients() {
        for (recipe in content.recipes.values) {
            val cost = recipe.ingredients.entries.sumOf { (id, amount) -> content.item(id).sellPrice * amount }
            assertTrue(content.item(recipe.id).sellPrice * recipe.amount > cost, recipe.id)
        }
    }

    @Test
    fun everyCropEarnsMoreThanItsSeed() {
        for (crop in content.crops.values) assertTrue(content.item(crop.id).sellPrice * crop.harvest > crop.seedCost)
    }

    // Crops that open with the level

    @Test
    fun everyLevelUpToTenHasItsCrops() {
        val opened = (1..10).map { level -> content.newCrops(level).map { it.id } }
        assertEquals(
            listOf(
                listOf("wheat", "corn"), listOf("radish"), listOf("alfalfa"), listOf("carrot"), listOf("lettuce"),
                listOf("strawberry"), listOf("pea"), listOf("oats"), listOf("turnip"), listOf("tomato", "onion"),
            ),
            opened,
        )
    }

    @Test
    fun onlySeedsOfReachedLevelsAreOffered() {
        assertEquals(listOf("wheat", "corn"), game.openCrops().map { it.id })
        state.level = 3
        assertEquals(listOf("wheat", "corn", "radish", "alfalfa"), game.openCrops().map { it.id })
    }

    @Test
    fun aCropCannotBePlantedBeforeItsLevel() {
        game.plow(0)
        assertFalse(game.plant(0, "radish"))
        assertEquals(200, state.coins)
        state.level = 2
        assertTrue(game.plant(0, "radish"))
    }

    @Test
    fun theMarketHidesLockedCropsUnlessThePlayerHasSome() {
        val shown = game.marketItems().map { it.id }
        assertTrue("wheat" in shown && "egg" in shown)
        assertFalse("tomato" in shown || "bread" in shown || "milk" in shown)
        give("tomato", 1)
        assertTrue("tomato" in game.marketItems().map { it.id })
    }

    // Growth

    @Test
    fun cropGoesThroughEveryStep() {
        assertEquals(PlotStatus.WILD, game.plotStatus(0))
        assertFalse(game.plant(0, "wheat"))
        assertTrue(game.plow(0))
        assertEquals(PlotStatus.PLOWED, game.plotStatus(0))
        assertFalse(game.water(0))
        assertTrue(game.plant(0, "wheat"))
        assertEquals(199, state.coins)
        assertEquals(PlotStatus.DRY, game.plotStatus(0))
        assertTrue(game.water(0))
        wait(60 * SECOND)
        assertEquals(PlotStatus.GROWING, game.plotStatus(0))
        assertEquals(0.5f, game.growth(0), 0.001f)
        assertFalse(game.harvest(0))
        wait(60 * SECOND)
        assertEquals(PlotStatus.READY, game.plotStatus(0))
        assertTrue(game.harvest(0))
        assertEquals(14, game.count("wheat"))
        assertEquals(1, state.xp)
        assertEquals(PlotStatus.WILD, game.plotStatus(0))
        assertFalse(game.harvest(0))
    }

    @Test
    fun unwateredAndForgottenCropsNeverDie() {
        game.plow(0)
        game.plant(0, "corn")
        plantAndWater(1, "corn")
        wait(400L * 24 * 60 * MINUTE)
        assertEquals(PlotStatus.DRY, game.plotStatus(0))
        assertEquals(PlotStatus.READY, game.plotStatus(1))
    }

    // Animals

    @Test
    fun chickenEatsLaysAndWaitsForever() {
        assertEquals(0, game.livestock.collect(0))
        assertTrue(game.livestock.feed(0))
        assertFalse(game.livestock.feed(0))
        assertEquals(9, game.count("poultry_feed"))
        wait(20 * MINUTE - 1)
        assertEquals(0, game.livestock.collect(0))
        wait(1)
        assertEquals(AnimalStatus.READY, game.livestock.status(0))
        wait(100L * 24 * 60 * MINUTE)
        assertEquals(1, game.livestock.collect(0))
        assertEquals(1, game.count("egg"))
        assertEquals(AnimalStatus.HUNGRY, game.livestock.status(0))
    }

    @Test
    fun cannotFeedWithoutFeed() {
        state.items["poultry_feed"] = 0
        assertFalse(game.livestock.feed(0))
        assertEquals(0, game.count("poultry_feed"))
    }

    // Crafting

    @Test
    fun workshopsStayClosedUntilTheirLevel() {
        give("wheat", 10)
        assertFalse(game.craft("bread"))
        farm.reach(4)
        assertFalse(game.craft("bread")) // the oven is still broken
        openWorkshops()
        give("wheat", 10)
        assertTrue(game.craft("bread"))
        assertEquals(7, game.count("wheat"))
    }

    @Test
    fun jobsRunOneAfterAnotherAndTheQueueHasALimit() {
        openWorkshops()
        give("wheat", 12)
        repeat(2) { assertTrue(game.craft("bread")) }
        assertFalse(game.craft("bread"))
        assertEquals(6, game.count("wheat"))
        state.level = 9 // 5 levels after the Bakery
        assertTrue(game.craft("bread"))
        assertFalse(game.craft("bread"))
        state.level = 14
        assertTrue(game.craft("bread"))
        assertFalse(game.craft("bread"))
        wait(15 * MINUTE)
        assertEquals(1, game.jobs("bakery").count { game.isDone(it) })
        wait(15 * MINUTE)
        assertEquals(2, game.collectWorkshop("bakery").size)
        assertEquals(2, game.count("bread"))
        assertEquals(4, state.xp)
        assertEquals(15 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
        assertTrue(game.collectWorkshop("bakery").isEmpty())
    }

    @Test
    fun aJobAddedAfterAnIdleTimeStartsNow() {
        openWorkshops()
        give("wheat", 6)
        game.craft("bread")
        wait(60 * MINUTE)
        game.craft("bread")
        assertEquals(15 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
    }

    @Test
    fun craftingNeedsEveryIngredient() {
        openWorkshops()
        give("corn", 5)
        assertFalse(game.craft("corn_muffin"))
        assertEquals(5, game.count("corn"))
        give("egg", 1)
        assertTrue(game.craft("corn_muffin"))
        assertEquals(3, game.count("corn"))
        assertEquals(0, game.count("egg"))
    }

    // Selling and currencies

    @Test
    fun coinsNeverGoBelowZero() {
        state.coins = 1
        (0..2).forEach { game.plow(it) }
        assertTrue(game.plant(0, "corn"))
        assertFalse(game.plant(1, "corn"))
        assertFalse(game.plant(2, "wheat"))
        assertEquals(0, state.coins)
        assertEquals(PlotStatus.PLOWED, game.plotStatus(1))
    }

    @Test
    fun gemsNeverGoBelowZero() {
        state.gems = 0
        plantAndWater(0, "wheat")
        assertFalse(game.finishNow(FarmTimer.Plot(0)))
        assertEquals(0, state.gems)
        assertEquals(PlotStatus.GROWING, game.plotStatus(0))
    }

    // Finishing early

    @Test
    fun gemCostIsOnePerHourRoundedUp() {
        val timer = FarmTimer.Plot(0)
        plantAndWater(0, "wheat")
        val watered = state.plots[0].wateredAt!!
        val hour = 60 * MINUTE
        for ((left, cost) in listOf(3 * hour to 3, 2 * hour + 1 to 3, 2 * hour to 2, hour + 1 to 2, hour to 1, 1L to 1, 0L to 0)) {
            state.plots[0].wateredAt = watered + left - 2 * MINUTE
            assertEquals(left, game.millisLeft(timer))
            assertEquals(cost, game.gemCost(timer), "with $left ms left")
        }
    }

    @Test
    fun gemsFinishCropsAnimalsAndJobs() {
        openWorkshops()
        give("wheat", 6)
        plantAndWater(0, "corn")
        game.livestock.feed(0)
        game.craft("bread")
        game.craft("bread")
        assertTrue(game.finishNow(FarmTimer.Plot(0)))
        assertTrue(game.finishNow(FarmTimer.Animal(0)))
        assertTrue(game.finishNow(FarmTimer.Workshop("bakery")))
        assertEquals(7, state.gems)
        assertEquals(PlotStatus.READY, game.plotStatus(0))
        assertEquals(AnimalStatus.READY, game.livestock.status(0))
        assertEquals(1, game.jobs("bakery").count { game.isDone(it) })
        assertEquals(15 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
    }

    @Test
    fun finishedOrIdleTimersNeverCostGems() {
        assertFalse(game.finishNow(FarmTimer.Plot(0)))
        assertFalse(game.finishNow(FarmTimer.Animal(0)))
        assertFalse(game.finishNow(FarmTimer.Workshop("bakery")))
        plantAndWater(0, "wheat")
        wait(2 * MINUTE)
        assertFalse(game.finishNow(FarmTimer.Plot(0)))
        assertEquals(10, state.gems)
    }

    // Levels

    @Test
    fun levelUpGivesTwoGems() {
        state.xp = 9
        plantAndWater(0, "corn")
        wait(5 * MINUTE)
        game.harvest(0)
        assertEquals(2, state.level)
        assertEquals(0, state.xp)
        assertEquals(12, state.gems)
    }

    @Test
    fun everyTenthLevelGivesTenGems() {
        val rewards = (2..60).associateWith { content.economy.gemsForReaching(it) }
        assertEquals(setOf(10, 20, 30, 40, 50, 60), rewards.filterValues { it == 10 }.keys)
        assertTrue(rewards.values.all { it == 2 || it == 10 })
        state.level = 9
        state.xp = content.xpForNextLevel(9) - 1
        game.livestock.feed(0)
        wait(20 * MINUTE)
        game.livestock.collect(0)
        assertEquals(10, state.level)
        assertEquals(20, state.gems)
    }

    @Test
    fun levelStopsAtTheMaximum() {
        state.level = 60
        state.xp = 1_000_000
        game.livestock.feed(0)
        wait(20 * MINUTE)
        game.livestock.collect(0)
        assertEquals(60, state.level)
        assertEquals(10, state.gems)
    }

    // Clock

    @Test
    fun timersContinueWhileTheAppIsClosed() {
        plantAndWater(0, "wheat")
        game.livestock.feed(0)
        val saved = state.toJson()
        val later = FarmGame(content, GameState.fromJson(saved, content))
        assertEquals(0L, later.tick(START + 5 * MINUTE))
        assertEquals(PlotStatus.READY, later.plotStatus(0))
        assertEquals(15 * MINUTE, later.millisLeft(FarmTimer.Animal(0)))
    }

    @Test
    fun clockGoingBackwardsPausesTimersAndLosesNothing() {
        plantAndWater(0, "corn")
        plantAndWater(1, "wheat")
        wait(2 * MINUTE)
        assertEquals(PlotStatus.READY, game.plotStatus(1))
        assertEquals(3 * MINUTE, game.millisLeft(FarmTimer.Plot(0)))

        val back = 24 * 60 * MINUTE
        assertEquals(back, game.tick(state.phoneMillis - back))
        assertEquals(3 * MINUTE, game.millisLeft(FarmTimer.Plot(0)))
        assertEquals(PlotStatus.READY, game.plotStatus(1))

        wait(MINUTE)
        assertEquals(2 * MINUTE, game.millisLeft(FarmTimer.Plot(0)))
    }

    @Test
    fun clockGoingBackwardsWhileClosedLosesNothing() {
        plantAndWater(0, "corn")
        wait(MINUTE)
        val later = FarmGame(content, GameState.fromJson(state.toJson(), content))
        later.tick(START - 1000 * MINUTE)
        assertEquals(4 * MINUTE, later.millisLeft(FarmTimer.Plot(0)))
        later.tick(START - 996 * MINUTE)
        assertEquals(PlotStatus.READY, later.plotStatus(0))
    }

    @Test
    fun timeTextIsShortAndRoundsUp() {
        assertEquals("1h 5m", formatTimeLeft(65 * MINUTE))
        assertEquals("2m 0s", formatTimeLeft(2 * MINUTE - 1))
        assertEquals("1s", formatTimeLeft(1))
    }

    @Test
    fun impossibleSavesAreRejected() {
        val text = state.toJson()
        for ((good, bad) in listOf("\"coins\":200" to "\"coins\":-1", "\"gems\":10" to "\"gems\":-1", "leghorn\"" to "leghorn", "poultry_feed\":10" to "gold\":10", "\"version\":3" to "\"version\":4")) {
            assertTrue(text.contains(good), good)
            assertFailsWith<IllegalArgumentException>(bad) { GameState.fromJson(text.replaceFirst(good, bad), content) }
        }
    }
}
