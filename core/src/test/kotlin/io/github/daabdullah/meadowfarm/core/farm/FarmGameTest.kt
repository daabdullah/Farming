package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val START = 1_800_000_000_000L
private const val SECOND = 1000L
private const val MINUTE = 60 * SECOND

fun loadTestContent(): GameContent = GameContent.load { name ->
    checkNotNull(GameContent::class.java.classLoader.getResource(name)) { "Missing $name" }.readText()
}

class FarmGameTest {
    private val content = loadTestContent()
    private val game = FarmGame(content, GameState.new(content, START))
    private val state = game.state

    private fun wait(millis: Long) = game.tick(state.phoneMillis + millis)

    private fun plantAndWater(plot: Int, crop: String) {
        assertTrue(game.plow(plot))
        assertTrue(game.plant(plot, crop))
        assertTrue(game.water(plot))
    }

    private fun give(item: String, amount: Int) {
        state.items[item] = game.count(item) + amount
    }

    // Start and content

    @Test
    fun newPlayersGetTheStartingAmountsFromThePlan() {
        assertEquals(200, state.coins)
        assertEquals(10, state.gems)
        assertEquals(1, state.level)
        assertEquals(mapOf("poultry_feed" to 10), state.items.toMap())
    }

    @Test
    fun contentMatchesThePlan() {
        assertEquals(120, content.crop("wheat").growSeconds)
        assertEquals(300, content.crop("corn").growSeconds)
        assertEquals(1200, content.animal("chicken").productSeconds)
        assertEquals(listOf(2, 2, 1, 1), Rarity.entries.map { r -> content.animal("chicken").breeds.count { it.rarity == r } })
        assertEquals(2, content.workshop("feed_mill").level)
        assertEquals(4, content.workshop("bakery").level)
        assertEquals(2, content.recipeLevel(content.recipe("poultry_feed")))
        assertEquals(4, content.recipeLevel(content.recipe("corn_muffin")))
    }

    @Test
    fun craftedGoodsSellForAboutThirtyPercentMoreThanTheirIngredients() {
        for (recipe in content.recipes.values) {
            val cost = recipe.ingredients.entries.sumOf { (id, amount) -> content.item(id).sellPrice * amount }
            val ratio = content.item(recipe.id).sellPrice * recipe.amount / cost.toDouble()
            assertTrue(ratio in 1.25..1.35, "${recipe.id} sells for $ratio times its ingredients")
        }
    }

    @Test
    fun everyCropEarnsMoreThanItsSeed() {
        for (crop in content.crops.values) assertTrue(content.item(crop.id).sellPrice * crop.harvest > crop.seedCost)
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
        assertEquals(197, state.coins)
        assertEquals(PlotStatus.DRY, game.plotStatus(0))
        assertTrue(game.water(0))
        wait(60 * SECOND)
        assertEquals(PlotStatus.GROWING, game.plotStatus(0))
        assertEquals(0.5f, game.growth(0), 0.001f)
        assertFalse(game.harvest(0))
        wait(60 * SECOND)
        assertEquals(PlotStatus.READY, game.plotStatus(0))
        assertTrue(game.harvest(0))
        assertEquals(3, game.count("wheat"))
        assertEquals(2, state.xp)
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
        assertFalse(game.collect(0))
        assertTrue(game.feed(0))
        assertFalse(game.feed(0))
        assertEquals(9, game.count("poultry_feed"))
        wait(20 * MINUTE - 1)
        assertFalse(game.collect(0))
        wait(1)
        assertEquals(AnimalStatus.READY, game.animalStatus(0))
        wait(100L * 24 * 60 * MINUTE)
        assertTrue(game.collect(0))
        assertEquals(1, game.count("egg"))
        assertEquals(AnimalStatus.HUNGRY, game.animalStatus(0))
    }

    @Test
    fun cannotFeedWithoutFeed() {
        state.items["poultry_feed"] = 0
        assertFalse(game.feed(0))
        assertEquals(0, game.count("poultry_feed"))
    }

    // Crafting

    @Test
    fun workshopsStayClosedUntilTheirLevel() {
        give("wheat", 10)
        assertFalse(game.craft("bread"))
        state.level = 3
        assertFalse(game.craft("bread"))
        state.level = 4
        assertTrue(game.craft("bread"))
        assertEquals(7, game.count("wheat"))
    }

    @Test
    fun jobsRunOneAfterAnotherAndTheQueueHasALimit() {
        state.level = 4
        give("wheat", 12)
        repeat(3) { assertTrue(game.craft("bread")) }
        assertFalse(game.craft("bread"))
        assertEquals(3, game.count("wheat"))
        wait(3 * MINUTE)
        assertEquals(1, game.jobs("bakery").count { game.isDone(it) })
        wait(3 * MINUTE)
        assertEquals(2, game.collectWorkshop("bakery").size)
        assertEquals(2, game.count("bread"))
        assertEquals(12, state.xp)
        assertEquals(3 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
        assertTrue(game.collectWorkshop("bakery").isEmpty())
    }

    @Test
    fun aJobAddedAfterAnIdleTimeStartsNow() {
        state.level = 4
        give("wheat", 6)
        game.craft("bread")
        wait(60 * MINUTE)
        game.craft("bread")
        assertEquals(3 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
    }

    @Test
    fun craftingNeedsEveryIngredient() {
        state.level = 4
        give("corn", 5)
        give("egg", 1)
        assertFalse(game.craft("corn_muffin"))
        assertEquals(5, game.count("corn"))
        give("egg", 1)
        assertTrue(game.craft("corn_muffin"))
        assertEquals(3, game.count("corn"))
        assertEquals(0, game.count("egg"))
    }

    // Selling and currencies

    @Test
    fun sellingGivesCoinsAndNoXp() {
        give("bread", 3)
        assertTrue(game.sell("bread", 2))
        assertEquals(216, state.coins)
        assertEquals(1, game.count("bread"))
        assertEquals(0, state.xp)
    }

    @Test
    fun cannotSellMoreThanOwnedOrOddAmounts() {
        give("bread", 1)
        assertFalse(game.sell("bread", 2))
        assertFalse(game.sell("bread", 0))
        assertFalse(game.sell("bread", -5))
        assertEquals(200, state.coins)
        assertEquals(1, game.count("bread"))
    }

    @Test
    fun coinsNeverGoBelowZero() {
        state.coins = 7
        (0..2).forEach { game.plow(it) }
        assertTrue(game.plant(0, "corn"))
        assertFalse(game.plant(1, "corn"))
        assertFalse(game.plant(2, "wheat"))
        assertEquals(2, state.coins)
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
    fun gemCostIsOnePerThirtyMinutesRoundedUp() {
        val slow = content.crop("wheat").copy(growSeconds = 90 * 60)
        val slowContent = GameContent(
            content.items.values.toList(), listOf(slow, content.crop("corn")), content.animals.values.toList(),
            content.workshops.values.toList(), content.recipes.values.toList(), content.economy,
        )
        val slowGame = FarmGame(slowContent, GameState.new(slowContent, START))
        slowGame.plow(0)
        slowGame.plant(0, "wheat")
        slowGame.water(0)
        val timer = FarmTimer.Plot(0)
        val costs = listOf(0L to 3, 1L to 3, 30 * MINUTE to 2, 60 * MINUTE - 1 to 2, 60 * MINUTE to 1, 90 * MINUTE - 1 to 1, 90 * MINUTE to 0)
        for ((passed, cost) in costs) {
            slowGame.tick(START + passed)
            assertEquals(cost, slowGame.gemCost(timer), "after $passed ms")
        }
    }

    @Test
    fun gemsFinishCropsAnimalsAndJobs() {
        state.level = 4
        give("wheat", 6)
        plantAndWater(0, "corn")
        game.feed(0)
        game.craft("bread")
        game.craft("bread")
        assertTrue(game.finishNow(FarmTimer.Plot(0)))
        assertTrue(game.finishNow(FarmTimer.Animal(0)))
        assertTrue(game.finishNow(FarmTimer.Workshop("bakery")))
        assertEquals(7, state.gems)
        assertEquals(PlotStatus.READY, game.plotStatus(0))
        assertEquals(AnimalStatus.READY, game.animalStatus(0))
        assertEquals(1, game.jobs("bakery").count { game.isDone(it) })
        assertEquals(3 * MINUTE, game.millisLeft(FarmTimer.Workshop("bakery")))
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
    fun levelUpGivesTwoGemsAndKeepsExtraXp() {
        state.xp = 19
        plantAndWater(0, "corn")
        wait(5 * MINUTE)
        game.harvest(0)
        assertEquals(2, state.level)
        assertEquals(3, state.xp)
        assertEquals(12, state.gems)
        assertTrue(game.isOpen("feed_mill"))
        assertFalse(game.isOpen("bakery"))
    }

    @Test
    fun everyTenthLevelGivesTenGems() {
        val rewards = (2..60).associateWith { content.economy.gemsForReaching(it) }
        assertEquals(setOf(10, 20, 30, 40, 50, 60), rewards.filterValues { it == 10 }.keys)
        assertTrue(rewards.values.all { it == 2 || it == 10 })
        state.level = 9
        state.xp = content.economy.xpForNextLevel(9) - 1
        game.feed(0)
        wait(20 * MINUTE)
        game.collect(0)
        assertEquals(10, state.level)
        assertEquals(20, state.gems)
    }

    @Test
    fun levelStopsAtTheMaximum() {
        state.level = 60
        state.xp = 1_000_000
        game.feed(0)
        wait(20 * MINUTE)
        game.collect(0)
        assertEquals(60, state.level)
        assertEquals(10, state.gems)
    }

    // Clock

    @Test
    fun timersContinueWhileTheAppIsClosed() {
        plantAndWater(0, "wheat")
        game.feed(0)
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
        for ((good, bad) in listOf("\"coins\":200" to "\"coins\":-1", "\"gems\":10" to "\"gems\":-1", "leghorn\"" to "leghorn", "poultry_feed\":10" to "gold\":10")) {
            assertTrue(text.contains(good), good)
            assertFailsWith<IllegalArgumentException>(bad) { GameState.fromJson(text.replaceFirst(good, bad), content) }
        }
    }
}
