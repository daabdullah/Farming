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
    val version: Int = VERSION,
    var farmMillis: Long,
    var phoneMillis: Long,
    var coins: Int,
    var gems: Int,
    var level: Int = 1,
    var xp: Int = 0,
    val items: MutableMap<String, Int>,
    val plots: List<Plot>,
    val animals: List<Animal>,
    val workshops: Map<String, MutableList<Job>>,
) {
    @Serializable
    class Plot(var plowed: Boolean = false, var crop: String? = null, var wateredAt: Long? = null)

    @Serializable
    class Animal(val type: String, val breed: String, var fedAt: Long? = null)

    /** A waiting job has a start time in the future. */
    @Serializable
    class Job(val recipe: String, var startedAt: Long)

    fun toJson(): String = Json.encodeToString(this)

    /** Throws if the save could not have come from this game. */
    fun check(content: GameContent) {
        require(version == VERSION) { "Unknown save version $version" }
        require(coins >= 0 && gems >= 0 && xp >= 0) { "Negative amounts" }
        require(level in 1..content.economy.maxLevel) { "Bad level $level" }
        require(plots.isNotEmpty()) { "No plots" }
        items.forEach { (id, count) ->
            content.item(id)
            require(count >= 0) { "Negative count of $id" }
        }
        plots.forEach { plot -> plot.crop?.let { content.crop(it) } }
        animals.forEach { content.animal(it.type) }
        require(workshops.keys == content.workshops.keys) { "Workshops do not match" }
        workshops.values.flatten().forEach { content.recipe(it.recipe) }
    }

    companion object {
        const val VERSION = 1

        fun new(content: GameContent, phoneMillis: Long): GameState {
            val economy = content.economy
            return GameState(
                farmMillis = phoneMillis,
                phoneMillis = phoneMillis,
                coins = economy.startCoins,
                gems = economy.startGems,
                items = economy.startItems.toMutableMap(),
                plots = List(economy.startPlots) { Plot() },
                animals = economy.startAnimals.map { Animal(it.type, it.breed) },
                workshops = content.workshops.keys.associateWith { mutableListOf() },
            )
        }

        fun fromJson(text: String, content: GameContent): GameState =
            Json.decodeFromString<GameState>(text).also { it.check(content) }
    }
}
