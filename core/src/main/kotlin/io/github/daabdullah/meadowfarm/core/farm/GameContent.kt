package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class Item(val id: String, val name: String, val sellPrice: Int)

/** A crop's harvest is the item with the same id. */
data class Crop(val id: String, val level: Int, val growSeconds: Int, val seedCost: Int, val harvest: Int, val xp: Int)

enum class Rarity { COMMON, UNCOMMON, RARE, EPIC }

data class Breed(val id: String, val name: String, val rarity: Rarity)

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

data class Workshop(val id: String, val name: String, val level: Int, val queueSlots: Int)

/** A recipe makes the item with the same id. */
data class Recipe(
    val id: String,
    val workshop: String,
    val ingredients: Map<String, Int>,
    val amount: Int,
    val seconds: Int,
    val xp: Int,
    val level: Int,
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
    val levelUpGems: Int,
    val tenthLevelGems: Int,
) {
    fun gemsForReaching(level: Int): Int = if (level % 10 == 0) tenthLevelGems else levelUpGems
}

/** All content of the game so far. Mistakes in the files fail at start-up, not during play. */
class GameContent(
    items: List<Item>,
    crops: List<Crop>,
    animals: List<AnimalType>,
    workshops: List<Workshop>,
    recipes: List<Recipe>,
    val economy: Economy,
    /** XP needed to finish each level, starting with level 1. The last level has none. */
    private val xpToNext: List<Int>,
    /** How many minutes of waiting one Gem skips. */
    val minutesPerGem: Int,
) {
    val items = items.associateBy { it.id }
    val crops = crops.associateBy { it.id }
    val animals = animals.associateBy { it.id }
    val workshops = workshops.associateBy { it.id }
    val recipes = recipes.associateBy { it.id }

    val maxLevel: Int = xpToNext.size + 1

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
        require(xpToNext.all { it > 0 }) { "Bad XP in the level table" }
        require(minutesPerGem > 0) { "Bad Gem price for skipping time" }
    }

    fun item(id: String): Item = requireNotNull(items[id]) { "Unknown item: $id" }
    fun crop(id: String): Crop = requireNotNull(crops[id]) { "Unknown crop: $id" }
    /** The crops that open at [level], in the order of the design. */
    fun newCrops(level: Int): List<Crop> = crops.values.filter { it.level == level }

    fun animal(id: String): AnimalType = requireNotNull(animals[id]) { "Unknown animal: $id" }
    fun workshop(id: String): Workshop = requireNotNull(workshops[id]) { "Unknown workshop: $id" }
    fun recipe(id: String): Recipe = requireNotNull(recipes[id]) { "Unknown recipe: $id" }

    /** XP needed to go from [level] to the next one. Only for levels below [maxLevel]. */
    fun xpForNextLevel(level: Int): Int = xpToNext[level - 1]

    companion object {
        /** The text of docs/content.json, which is packed into the game when it is built. */
        fun designText(): String =
            checkNotNull(GameContent::class.java.getResourceAsStream("/content.json")) { "Missing content.json" }
                .use { it.readBytes().toString(Charsets.UTF_8) }

        /**
         * Prices, times and levels come from [design]. Names and the numbers that file
         * does not hold come from in_game.json. [read] returns the text of a file in the content folder.
         */
        fun load(read: (String) -> String, design: String = designText()): GameContent =
            combine(DesignFile.parse(design), Json.decodeFromString(read("in_game.json")))

        private fun combine(design: DesignFile, inGame: InGameFile): GameContent {
            fun name(id: String) = requireNotNull(inGame.names[id]) { "No name for $id" }
            fun <T> Map<String, T>.find(id: String): T = requireNotNull(this[id]) { "content.json has no $id" }

            val prices = LinkedHashMap<String, Int>()
            val crops = inGame.crops.map { (id, extra) ->
                val crop = design.crops.find(id)
                prices[id] = crop.price
                Crop(id, crop.level, crop.minutes * 60, crop.seedCost, extra.harvest, extra.xp)
            }
            val animals = inGame.animals.map { (id, extra) ->
                val animal = design.animals.find(id)
                prices[animal.product] = animal.price
                AnimalType(id, name(id), animal.level, animal.feed, animal.product, animal.minutes * 60, extra.xp, breeds(animal.breeds))
            }
            val recipes = inGame.recipes.map { (id, extra) ->
                val recipe = design.recipes.find(id)
                prices[id] = recipe.price
                Recipe(id, recipe.workshop, recipe.ingredients, recipe.amount, recipe.minutes * 60, extra.xp, recipe.level)
            }
            return GameContent(
                items = prices.map { (id, price) -> Item(id, name(id), price) },
                crops = crops,
                animals = animals,
                workshops = inGame.workshops.map { (id, extra) ->
                    Workshop(id, name(id), design.workshops.find(id).level, extra.queueSlots)
                },
                recipes = recipes,
                economy = inGame.economy,
                xpToNext = xpToNext(design.levels),
                minutesPerGem = design.gemPrices.minutesPerGem,
            )
        }

        private fun breeds(names: List<String>): List<Breed> {
            require(names.size == DesignFile.BREED_RARITIES.size) { "Wrong number of breeds: $names" }
            return names.zip(DesignFile.BREED_RARITIES) { name, rarity -> Breed(breedId(name), name, rarity) }
        }

        /** "Rhode Island Red" is saved as "rhode_island_red". */
        private fun breedId(name: String): String =
            name.map { if (it in 'A'..'Z') it + 32 else if (it in 'a'..'z') it else '_' }.joinToString("")

        private fun xpToNext(levels: List<DesignFile.Level>): List<Int> {
            require(levels.map { it.level } == (1..levels.size).toList()) { "The level table is not in order" }
            return levels.dropLast(1).map { requireNotNull(it.xpToNext) { "Level ${it.level} has no XP" } }
        }
    }
}
