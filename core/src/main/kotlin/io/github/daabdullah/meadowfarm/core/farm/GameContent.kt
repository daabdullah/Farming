package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class Item(val id: String, val name: String, val sellPrice: Int)

/** A crop's harvest is the item with the same id. */
@Serializable
data class Crop(val id: String, val level: Int, val growSeconds: Int, val seedCost: Int, val harvest: Int, val xp: Int)

enum class Rarity { COMMON, UNCOMMON, RARE, EPIC }

@Serializable
data class Breed(val id: String, val name: String, val rarity: Rarity)

@Serializable
data class AnimalType(
    val id: String,
    val name: String,
    val level: Int,
    val feed: String,
    val product: String,
    val productSeconds: Int,
    val xp: Int,
    val breeds: List<Breed>,
)

@Serializable
data class Workshop(val id: String, val name: String, val level: Int, val queueSlots: Int)

/** A recipe makes the item with the same id. [level] is only set when it differs from the usual rule. */
@Serializable
data class Recipe(
    val id: String,
    val workshop: String,
    val ingredients: Map<String, Int>,
    val amount: Int,
    val seconds: Int,
    val xp: Int,
    val level: Int? = null,
)

@Serializable
data class StartAnimal(val type: String, val breed: String)

@Serializable
data class Economy(
    val startCoins: Int,
    val startGems: Int,
    val startItems: Map<String, Int>,
    val startAnimals: List<StartAnimal>,
    val startPlots: Int,
    val maxLevel: Int,
    val xpStep: Int,
    val levelUpGems: Int,
    val tenthLevelGems: Int,
    val minutesPerGem: Int,
) {
    /** XP needed to go from [level] to the next one. */
    fun xpForNextLevel(level: Int): Int = xpStep * level * (level + 1)

    fun gemsForReaching(level: Int): Int = if (level % 10 == 0) tenthLevelGems else levelUpGems
}

/** Everything read from the JSON files. Mistakes in the files fail at start-up, not during play. */
class GameContent(
    items: List<Item>,
    crops: List<Crop>,
    animals: List<AnimalType>,
    workshops: List<Workshop>,
    recipes: List<Recipe>,
    val economy: Economy,
) {
    val items = items.associateBy { it.id }
    val crops = crops.associateBy { it.id }
    val animals = animals.associateBy { it.id }
    val workshops = workshops.associateBy { it.id }
    val recipes = recipes.associateBy { it.id }

    init {
        for (crop in crops) {
            item(crop.id)
            require(crop.growSeconds > 0 && crop.seedCost >= 0 && crop.harvest > 0) { "Bad numbers for crop ${crop.id}" }
        }
        for (animal in animals) {
            item(animal.feed)
            item(animal.product)
            require(animal.productSeconds > 0) { "Bad numbers for animal ${animal.id}" }
        }
        for (recipe in recipes) {
            item(recipe.id)
            workshop(recipe.workshop)
            recipe.ingredients.keys.forEach { item(it) }
            require(recipe.seconds > 0 && recipe.amount > 0 && recipe.ingredients.values.all { it > 0 }) {
                "Bad numbers for recipe ${recipe.id}"
            }
        }
        for (item in items) require(item.sellPrice > 0) { "Bad price for ${item.id}" }
        for (start in economy.startAnimals) {
            require(animal(start.type).breeds.any { it.id == start.breed }) { "Unknown breed ${start.breed}" }
        }
        economy.startItems.keys.forEach { item(it) }
    }

    fun item(id: String): Item = requireNotNull(items[id]) { "Unknown item: $id" }
    fun crop(id: String): Crop = requireNotNull(crops[id]) { "Unknown crop: $id" }
    fun animal(id: String): AnimalType = requireNotNull(animals[id]) { "Unknown animal: $id" }
    fun workshop(id: String): Workshop = requireNotNull(workshops[id]) { "Unknown workshop: $id" }
    fun recipe(id: String): Recipe = requireNotNull(recipes[id]) { "Unknown recipe: $id" }

    /** A recipe opens with its workshop and its ingredients, unless it has its own level. */
    fun recipeLevel(recipe: Recipe): Int =
        recipe.level ?: maxOf(workshop(recipe.workshop).level, recipe.ingredients.keys.maxOf { itemLevel(it) })

    private fun itemLevel(id: String): Int = listOfNotNull(
        crops[id]?.level,
        animals.values.firstOrNull { it.product == id }?.level,
        recipes[id]?.let { recipeLevel(it) },
    ).minOrNull() ?: 1

    companion object {
        /** [read] returns the text of a file in the content folder. */
        fun load(read: (String) -> String): GameContent = GameContent(
            items = Json.decodeFromString(read("items.json")),
            crops = Json.decodeFromString(read("crops.json")),
            animals = Json.decodeFromString(read("animals.json")),
            workshops = Json.decodeFromString(read("workshops.json")),
            recipes = Json.decodeFromString(read("recipes.json")),
            economy = Json.decodeFromString(read("economy.json")),
        )
    }
}
