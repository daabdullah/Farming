package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Everything that is saved. Timers store the farm time at which they started.
 *
 * Farm time only ever moves forward: see [FarmGame.tick].
 */
@Serializable
class GameState(
    /** Saves of version 1 do not say so. */
    var version: Int = 1,
    var farmMillis: Long,
    var phoneMillis: Long,
    var coins: Int,
    var gems: Int,
    var level: Int = 1,
    var xp: Int = 0,
    val items: MutableMap<String, Int>,
    val plots: MutableList<Plot>,
    val animals: MutableList<Animal>,
    val workshops: MutableMap<String, MutableList<Job>>,
    /** Rewards that did not fit into storage. */
    val mailbox: MutableMap<String, Int> = LinkedHashMap(),
    /** Free seeds, by crop. */
    val seeds: MutableMap<String, Int> = LinkedHashMap(),
    var siloUpgrades: Int = 0,
    var barnUpgrades: Int = 0,
    /** Chances for a tool in a row that gave nothing. */
    var missedTools: Int = 0,
    /** The areas that have been paid for. */
    val areas: MutableMap<String, Area> = LinkedHashMap(),
    val orders: MutableList<Order> = ArrayList(),
    val shelves: MutableList<Shelf> = ArrayList(),
    /** Started main quests, by level. */
    val quests: MutableMap<Int, QuestProgress> = LinkedHashMap(),
    /** How many farmhands are home. They come strictly in order. */
    var farmhands: Int = 0,
    /** How many animals of each type were bought. It sets the price of the next one. */
    val bought: MutableMap<String, Int> = LinkedHashMap(),
    /** The breeds in the collection book, by animal type. */
    val found: MutableMap<String, MutableSet<String>> = LinkedHashMap(),
    var breedingBarn: Boolean = false,
    val pairs: MutableList<Pair> = ArrayList(),
    /** Breedings in a row without an upgrade, by animal type. */
    val missedUpgrades: MutableMap<String, Int> = LinkedHashMap(),
) {
    @Serializable
    class Plot(var plowed: Boolean = false, var crop: String? = null, var wateredAt: Long? = null)

    /**
     * A baby has eaten [meals] times; grown animals have none. A [resting] animal is in the storage pasture.
     * [petDay] is the last day on which it was petted.
     */
    @Serializable
    class Animal(
        val type: String,
        val breed: String,
        var fedAt: Long? = null,
        var meals: Int? = null,
        var resting: Boolean = false,
        var petDay: Long = -1,
    )

    /** Two parents in the Breeding Barn. The [breed] of the baby is already decided. */
    @Serializable
    class Pair(val type: String, val breed: String, var since: Long)

    /** A waiting job has a start time in the future. */
    @Serializable
    class Job(val recipe: String, var startedAt: Long)

    @Serializable
    class Area(var step: AreaStep, var clearingSince: Long = 0)

    /** Without items, a new order comes at [newAt]. */
    @Serializable
    data class Order(val items: Map<String, Int> = emptyMap(), val coins: Int = 0, val xp: Int = 0, val newAt: Long = 0)

    /** Empty while [amount] is 0. */
    @Serializable
    class Shelf(val item: String = "", val amount: Int = 0, val price: Price = Price.NORMAL, var since: Long = 0)

    @Serializable
    class QuestProgress(val counts: MutableList<Int>, var claimed: Boolean = false)

    fun toJson(): String = Json.encodeToString(this)

    /** Throws if the save could not have come from this game. */
    fun check(content: GameContent) {
        require(version == VERSION) { "Unknown save version $version" }
        require(coins >= 0 && gems >= 0 && xp >= 0) { "Negative amounts" }
        require(level in 1..content.maxLevel) { "Bad level $level" }
        require(plots.isNotEmpty()) { "No plots" }
        for ((id, count) in items.entries + mailbox.entries) {
            content.item(id)
            require(count >= 0) { "Negative count of $id" }
        }
        seeds.forEach { (id, count) ->
            content.crop(id)
            require(count >= 0) { "Negative seeds of $id" }
        }
        require(siloUpgrades >= 0 && barnUpgrades >= 0 && missedTools >= 0) { "Negative upgrades" }
        areas.forEach { (id, area) ->
            content.area(id)
            require(area.step >= AreaStep.OVERGROWN) { "Bad step of $id" }
        }
        for (order in orders) {
            require(order.coins >= 0 && order.xp >= 0) { "Bad order" }
            order.items.forEach { (id, amount) ->
                content.item(id)
                require(amount > 0) { "Bad order of $id" }
            }
        }
        for (shelf in shelves) {
            require(shelf.amount >= 0) { "Bad shelf" }
            if (shelf.amount > 0) content.item(shelf.item)
        }
        quests.forEach { (level, progress) ->
            val quest = requireNotNull(content.quests[level]) { "Unknown quest $level" }
            require(progress.counts.size == quest.tasks.size && progress.counts.all { it >= 0 }) { "Bad quest $level" }
        }
        require(farmhands in 0..content.farmhands.size) { "Bad number of farmhands" }
        plots.forEach { plot -> plot.crop?.let { content.crop(it) } }
        for (animal in animals) {
            content.animal(animal.type).breed(animal.breed)
            require((animal.meals ?: 0) in 0 until content.livestock.babyMeals) { "Bad meals of a baby" }
        }
        found.forEach { (type, breeds) -> breeds.forEach { content.animal(type).breed(it) } }
        pairs.forEach { content.animal(it.type).breed(it.breed) }
        require((bought.values + missedUpgrades.values).all { it >= 0 }) { "Negative animals" }
        (bought.keys + missedUpgrades.keys).forEach { content.animal(it) }
        require(workshops.keys == content.workshops.keys) { "Workshops do not match" }
        workshops.values.flatten().forEach { content.recipe(it.recipe) }
    }

    /** Brings a save of an older version up to date. */
    private fun upgrade(content: GameContent) {
        if (version == 1) {
            // Workshops used to open with the level alone, so their land is already there.
            for (id in listOf("mill_yard", "bakers_corner")) if (content.area(id).level <= level) areas[id] = Area(AreaStep.COMPLETE)
            version = 2
        }
        if (version == 2) {
            // The collection book starts with the animals that are already there.
            for (animal in animals) found.getOrPut(animal.type) { LinkedHashSet() } += animal.breed
            version = 3
        }
        // Workshops added by an update
        for (id in content.workshops.keys) workshops.getOrPut(id) { mutableListOf() }
    }

    companion object {
        const val VERSION = 3

        fun new(content: GameContent, phoneMillis: Long): GameState {
            val economy = content.economy
            return GameState(
                version = VERSION,
                farmMillis = phoneMillis,
                phoneMillis = phoneMillis,
                coins = economy.startCoins,
                gems = economy.startGems,
                items = economy.startItems.toMutableMap(),
                plots = MutableList(economy.startPlots) { Plot() },
                animals = economy.startAnimals.mapTo(ArrayList()) { Animal(it.type, it.breed) },
                found = economy.startAnimals.groupBy({ it.type }, { it.breed }).mapValuesTo(LinkedHashMap()) { it.value.toMutableSet() },
                workshops = content.workshops.keys.associateWithTo(LinkedHashMap()) { mutableListOf() },
            )
        }

        fun fromJson(text: String, content: GameContent): GameState =
            Json.decodeFromString<GameState>(text).also {
                it.upgrade(content)
                it.check(content)
            }
    }
}
