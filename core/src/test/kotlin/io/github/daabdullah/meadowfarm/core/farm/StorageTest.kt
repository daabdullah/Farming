package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorageTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val storage = game.storage

    private fun fill(room: Room) {
        val item = if (room == Room.SILO) "corn" else "poultry_feed"
        farm.give(item, storage.free(room))
        assertEquals(0, storage.free(room))
    }

    private fun readyPlot(index: Int, crop: String) {
        state.plots[index].apply { plowed = true; this.crop = crop; wateredAt = START - DAY }
    }

    @Test
    fun cropsGoToTheSiloAndTheRestToTheBarn() {
        state.items.clear()
        listOf("wheat" to 3, "egg" to 2, "bread" to 4, "plank" to 1).forEach { (id, n) -> farm.give(id, n) }
        assertEquals(3, storage.used(Room.SILO))
        assertEquals(7, storage.used(Room.BARN))
        assertEquals(50, storage.capacity(Room.SILO))
        assertEquals(50, storage.capacity(Room.BARN))
    }

    @Test
    fun aFullSiloStopsTheHarvestAndTheCropStaysReady() {
        readyPlot(0, "wheat")
        fill(Room.SILO)
        state.items["corn"] = game.count("corn") - 1 // room for one, but a field gives two
        assertFalse(game.harvest(0))
        assertEquals(PlotStatus.READY, game.plotStatus(0))
        assertEquals(0, state.xp)
        state.items["corn"] = game.count("corn") - 1
        assertTrue(game.harvest(0))
    }

    @Test
    fun aFullBarnLeavesTheEggWithTheChicken() {
        state.animals[0].fedAt = START - DAY
        fill(Room.BARN)
        assertEquals(0, game.livestock.collect(0))
        assertEquals(AnimalStatus.READY, game.livestock.status(0))
        state.items["poultry_feed"] = 0
        assertEquals(1, game.livestock.collect(0))
    }

    @Test
    fun finishedGoodsWaitOnTheShelfWhenTheBarnIsFull() {
        farm.reach(4)
        farm.open("mill_yard")
        farm.open("bakers_corner")
        farm.give("wheat", 6)
        repeat(2) { assertTrue(game.craft("bread")) }
        farm.wait(DAY)
        fill(Room.BARN)
        assertTrue(game.collectWorkshop("bakery").isEmpty())
        assertEquals(2, game.jobs("bakery").size)
        state.items["poultry_feed"] = game.count("poultry_feed") - 1
        assertEquals(1, game.collectWorkshop("bakery").size)
        assertEquals(1, game.jobs("bakery").size)
        assertEquals(1, game.count("bread"))
    }

    @Test
    fun rewardsThatDoNotFitWaitInTheMailboxForever() {
        fill(Room.BARN)
        storage.addReward("plank", 3)
        assertEquals(0, game.count("plank"))
        assertEquals(3, state.mailbox["plank"])
        farm.wait(400 * DAY)
        val later = farm.saveAndLoad()
        assertEquals(3, later.state.mailbox["plank"])
        later.state.items["poultry_feed"] = later.game.count("poultry_feed") - 2
        assertEquals(2, later.game.storage.takeMail("plank"))
        assertEquals(2, later.game.count("plank"))
        assertEquals(1, later.state.mailbox["plank"])
        assertEquals(0, later.game.storage.takeMail("plank"))
        later.state.items["poultry_feed"] = 0
        assertEquals(1, later.game.storage.takeMail("plank"))
        assertTrue(later.state.mailbox.isEmpty())
    }

    @Test
    fun partOfARewardThatFitsGoesStraightToTheBarn() {
        fill(Room.BARN)
        state.items["poultry_feed"] = game.count("poultry_feed") - 1
        storage.addReward("nail", 3)
        assertEquals(1, game.count("nail"))
        assertEquals(2, state.mailbox["nail"])
    }

    @Test
    fun upgradesFollowTheDesign() {
        assertFalse(storage.canUpgradeAtLevel(Room.SILO))
        farm.reach(6)
        assertEquals(mapOf("plank" to 1, "nail" to 1, "brick" to 1), storage.upgradeCost(Room.SILO).items)
        assertFalse(storage.upgrade(Room.SILO))
        listOf("plank", "nail", "brick").forEach { farm.give(it, 20) }
        assertTrue(storage.upgrade(Room.SILO))
        assertEquals(75, storage.capacity(Room.SILO))
        assertEquals(50, storage.capacity(Room.BARN))
        assertEquals(19, game.count("brick"))
        assertEquals(mapOf("plank" to 2, "nail" to 2, "brick" to 1), storage.upgradeCost(Room.SILO).items)
        assertTrue(storage.upgrade(Room.SILO))
        assertEquals(mapOf("plank" to 3, "nail" to 3, "brick" to 2), storage.upgradeCost(Room.SILO).items)
        assertTrue(storage.upgrade(Room.SILO))
        assertFalse(storage.canUpgradeAtLevel(Room.SILO)) // one every 2 levels
        assertFalse(storage.upgrade(Room.SILO))
        assertEquals(125, storage.capacity(Room.SILO))
        assertTrue(storage.upgrade(Room.BARN))
        assertEquals(8, storage.nextUpgradeLevel(Room.SILO))
    }

    @Test
    fun aMissingToolComesAfterFiveMissesAtTheLatest() {
        for (seed in 1..40) {
            val farm = TestFarm(seed = seed).reach(2)
            var harvests = 0
            while (listOf("plank", "nail", "brick").none { farm.everywhere(it) > 0 }) {
                farm.state.plots[0].apply { plowed = true; crop = "wheat"; wateredAt = START - DAY }
                assertTrue(farm.game.harvest(0))
                assertTrue(++harvests <= 6, "seed $seed")
            }
        }
    }

    @Test
    fun toolsStopWhenNothingNeedsThem() {
        val farm = TestFarm().reach(2)
        repeat(300) {
            farm.state.items["wheat"] = 0
            farm.state.plots[0].apply { plowed = true; crop = "wheat"; wateredAt = START - DAY }
            farm.game.harvest(0)
            farm.state.level = 2
            farm.state.xp = 0
        }
        // Both first upgrades together
        assertEquals(listOf(2, 2, 2), listOf("plank", "nail", "brick").map { farm.everywhere(it) })
    }

    @Test
    fun toolsCannotBeSoldByMistake() {
        farm.give("plank", 2)
        assertFalse(game.market.sellAtGate("plank", 1))
        assertFalse(game.marketItems().any { it.id == "plank" })
    }

    // Paying with Gems for what is missing

    @Test
    fun gemsReplaceMissingCoinsAndItems() {
        farm.reach(2)
        state.coins = 10
        assertEquals(0, game.gemsFor(Cost(10)))
        assertEquals(1, game.gemsFor(Cost(11)))
        assertEquals(1, game.gemsFor(Cost(60))) // 25 Coins x level 2
        assertEquals(2, game.gemsFor(Cost(61)))
        assertEquals(5, game.gemsFor(Cost(items = mapOf("plank" to 1)))) // 100 / (10 x 2)
        assertEquals(1, game.gemsFor(Cost(items = mapOf("egg" to 2))))
        farm.give("egg", 2)
        assertEquals(0, game.gemsFor(Cost(items = mapOf("egg" to 2))))
    }

    @Test
    fun gemsAreNeverSpentWithoutAgreementOrBelowZero() {
        state.coins = 10
        state.gems = 3
        val cost = Cost(60) // 50 missing = 2 Gems at level 1
        assertFalse(game.pay(cost))
        assertFalse(game.pay(cost, gemsAgreed = 1))
        assertEquals(10 to 3, state.coins to state.gems)
        assertTrue(game.pay(cost, gemsAgreed = 2))
        assertEquals(0 to 1, state.coins to state.gems)
        assertFalse(game.pay(Cost(1000), gemsAgreed = 1000))
        assertEquals(0 to 1, state.coins to state.gems)
    }
}
