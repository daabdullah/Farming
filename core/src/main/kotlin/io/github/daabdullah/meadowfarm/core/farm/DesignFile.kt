package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The parts of docs/content.json that the game uses so far. The names match the file. */
@Serializable
internal class DesignFile(
    val crops: Map<String, Crop>,
    val animals: Map<String, Animal>,
    val workshops: Map<String, Workshop>,
    val recipes: Map<String, Recipe>,
    val farmhands: List<Farmhand>,
    val levels: List<Level>,
    @SerialName("gem_prices") val gemPrices: GemPrices,
) {
    @Serializable
    class Crop(val level: Int, val minutes: Int, @SerialName("seed_cost") val seedCost: Int, val price: Int)

    /** [breeds] go from common to epic: see [BREED_RARITIES]. */
    @Serializable
    class Animal(
        val level: Int,
        val product: String,
        val minutes: Int,
        val feed: String,
        val price: Int,
        @SerialName("first_price") val firstPrice: Int,
        val breeds: List<String>,
    )

    @Serializable
    class Workshop(val level: Int)

    @Serializable
    class Recipe(
        val workshop: String,
        val ingredients: Map<String, Int>,
        @SerialName("yield") val amount: Int,
        val minutes: Int,
        val level: Int,
        val price: Int,
    )

    @Serializable
    class Level(
        val level: Int,
        @SerialName("xp_to_next") val xpToNext: Int?,
        val fields: Int,
        val area: String?,
        @SerialName("area_cost") val areaCost: Int?,
        val quest: List<String>,
    )

    @Serializable
    class GemPrices(@SerialName("skip_timer_minutes_per_gem") val minutesPerGem: Int)

    companion object {
        /** GAME_DESIGN.md lists every animal's breeds in this order. */
        val BREED_RARITIES =
            listOf(Rarity.COMMON, Rarity.COMMON, Rarity.UNCOMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC)

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): DesignFile = json.decodeFromString(text)
    }
}

/**
 * in_game.json: which content is in the game so far, its names, and the
 * numbers of GAME_DESIGN.md that docs/content.json does not hold.
 */
@Serializable
internal class InGameFile(
    val crops: Map<String, Crop>,
    val animals: Map<String, Animal>,
    val workshops: List<String>,
    val recipes: Map<String, Reward>,
    val tools: List<String>,
    val areas: Map<String, Area>,
    val names: Map<String, String>,
    val economy: Economy,
    val storage: StorageRules,
    val orders: OrderRules,
    val market: MarketRules,
    val livestock: LivestockRules,
    val breeding: BreedingRules,
) {
    @Serializable
    class Crop(val harvest: Int, val xp: Int)

    /** [homes] are the buildings the animals live in. */
    @Serializable
    class Animal(val homes: List<String>)

    @Serializable
    class Reward(val xp: Int)

    /** [repairs] is what the quests call the broken thing, such as "oven". The [building] is a workshop or a home for animals. */
    @Serializable
    class Area(val building: String, val repairs: String, val obstacles: List<Obstacle>)

    @Serializable
    class Obstacle(val kind: String, val gives: Map<String, Int> = emptyMap())
}
