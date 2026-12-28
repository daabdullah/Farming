package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable

@Serializable
data class StartAnimal(val type: String, val breed: String)

@Serializable
data class Economy(
    val startCoins: Int,
    val startGems: Int,
    val startItems: Map<String, Int>,
    val startAnimals: List<StartAnimal>,
    val startPlots: Int,
    /** How many fields the map has room for so far. */
    val fieldPlaces: Int,
    val coinsPerFieldAndLevel: Int,
    val levelUpGems: Int,
    val tenthLevelGems: Int,
    val levelUpCoinsPerLevel: Int,
    val freeSeedFields: Int,
    /** For a player who has nothing left at all. */
    val rescueSeeds: Map<String, Int>,
    val coinsPerGemAndLevel: Int,
    val goodsValuePerGemAndLevel: Int,
    val toolValue: Int,
    val queueSlots: Int,
    /** One more slot this many levels after a workshop opens. */
    val queueSlotAfterLevels: List<Int>,
    val areaXpPerLevel: Int,
    /** Who clears the land until the first lumberjack is home. */
    val guide: String,
    val clearSeconds: Map<String, Int>,
    val questXpPercent: Int,
    val questCoinsPerLevel: Int,
) {
    fun gemsForReaching(level: Int): Int = if (level % 10 == 0) tenthLevelGems else levelUpGems
}

@Serializable
data class StorageRules(
    val start: Int,
    val step: Int,
    val levelsPerUpgrade: Int,
    val toolChancePercent: Int,
    val sureAfterMisses: Int,
)

@Serializable
data class OrderRules(
    val fromLevel: Int,
    val start: Int,
    val levelsPerExtra: Int,
    val most: Int,
    val types: List<Types>,
    val cropWeight: Int,
    val animalWeight: Int,
    val craftedWeight: Int,
    val cropLeast: Int,
    val cropMost: Int,
    val levelsPerExtraCrop: Int,
    val goodsMost: Int,
    val valuableFrom: Int,
    val valuableMost: Int,
    val payPercent: Int,
    val valuePerXp: Int,
    val newAfterMinutes: Int,
    val quickMinutes: Int,
) {
    /** How many different items an order has from this level on. */
    @Serializable
    data class Types(val fromLevel: Int, val least: Int, val most: Int)
}

enum class Price { LOW, NORMAL, HIGH }

@Serializable
data class MarketRules(
    /** The number of shelves from each level on. */
    val shelves: Map<Int, Int>,
    val shelfSize: Int,
    val gatePercent: Int,
    val low: Offer,
    val normal: Offer,
    val high: Offer,
) {
    @Serializable
    data class Offer(val percent: Int, val minutes: Int)

    val fromLevel: Int get() = shelves.keys.min()

    fun offer(price: Price): Offer = when (price) {
        Price.LOW -> low
        Price.NORMAL -> normal
        Price.HIGH -> high
    }
}
