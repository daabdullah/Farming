package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ItemKind { CROP, GOODS, TOOL }

/** Tools have a value for Gem prices but cannot be sold. */
data class Item(val id: String, val name: String, val sellPrice: Int, val kind: ItemKind)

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

data class Workshop(val id: String, val name: String, val level: Int)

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

/** Something that is in the way on new land. */
data class Obstacle(val kind: String, val seconds: Int, val gives: Map<String, Int>)

data class Area(
    val id: String,
    val name: String,
    val level: Int,
    val cost: Int,
    val workshop: String,
    /** What the repair fixes, such as "oven". */
    val repairs: String,
    val obstacles: List<Obstacle>,
    /** The tools the repair needs. */
    val repair: Map<String, Int>,
)

@Serializable
data class Farmhand(val number: Int, val level: Int, val name: String, val job: String, val cost: Int, val note: String)

enum class UnlockKind { CROP, AREA, ORDERS, MARKET, FARMHAND, FIELDS }

/** One card of the level-up window. [id] is the crop, area or name. */
data class Unlock(val kind: UnlockKind, val id: String, val name: String)

/** All content of the game so far. Mistakes in the files fail at start-up, not during play. */
class GameContent(
    items: List<Item>,
    crops: List<Crop>,
    animals: List<AnimalType>,
    workshops: List<Workshop>,
    recipes: List<Recipe>,
    areas: List<Area>,
    val farmhands: List<Farmhand>,
    /** The main quests that can be finished with what is in the game, by level. */
    val quests: Map<Int, Quest>,
    val economy: Economy,
    val storage: StorageRules,
    val orders: OrderRules,
    val market: MarketRules,
    private val fieldLimits: List<Int>,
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

    /** In the order in which they open. */
    val areas = areas.sortedBy { it.level }.associateBy { it.id }
    val tools: List<String> = items.filter { it.kind == ItemKind.TOOL }.map { it.id }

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
        economy.rescueSeeds.keys.forEach { crop(it) }
        for (area in areas) {
            workshop(area.workshop)
            for ((tool, needed) in area.repair) {
                require(item(tool).kind == ItemKind.TOOL)
                require(area.obstacles.sumOf { it.gives[tool] ?: 0 } >= needed) { "Clearing ${area.id} gives too few of $tool" }
            }
        }
        require(farmhands.map { it.number } == (1..farmhands.size).toList()) { "The farmhands are not in order" }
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

    fun area(id: String): Area = requireNotNull(areas[id]) { "Unknown area: $id" }

    /** The area a workshop stands in, if it has one. */
    fun areaOf(workshopId: String): Area? = areas.values.firstOrNull { it.workshop == workshopId }

    /** The most fields a player of this level may own. */
    fun fieldLimit(level: Int): Int = minOf(fieldLimits[level - 1], economy.fieldPlaces)

    /** Everything that is new at [level], one card each. */
    fun unlocks(level: Int): List<Unlock> = buildList {
        newCrops(level).forEach { add(Unlock(UnlockKind.CROP, it.id, item(it.id).name)) }
        areas.values.filter { it.level == level }.forEach { add(Unlock(UnlockKind.AREA, it.id, it.name)) }
        if (level == orders.fromLevel) add(Unlock(UnlockKind.ORDERS, "", "Truck orders"))
        if (level == market.fromLevel) add(Unlock(UnlockKind.MARKET, "", "Market stall"))
        farmhands.filter { it.level == level }.forEach { add(Unlock(UnlockKind.FARMHAND, it.name, it.name)) }
        val fields = fieldLimit(level) - fieldLimit(maxOf(1, level - 1))
        if (fields > 0) add(Unlock(UnlockKind.FIELDS, "", if (fields == 1) "1 more field" else "$fields more fields"))
    }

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

            val items = LinkedHashMap<String, Item>()
            fun addItem(id: String, price: Int, kind: ItemKind) {
                items[id] = Item(id, name(id), price, kind)
            }
            val crops = inGame.crops.map { (id, extra) ->
                val crop = design.crops.find(id)
                addItem(id, crop.price, ItemKind.CROP)
                Crop(id, crop.level, crop.minutes * 60, crop.seedCost, extra.harvest, extra.xp)
            }
            val animals = inGame.animals.map { (id, extra) ->
                val animal = design.animals.find(id)
                addItem(animal.product, animal.price, ItemKind.GOODS)
                AnimalType(id, name(id), animal.level, animal.feed, animal.product, animal.minutes * 60, extra.xp, breeds(animal.breeds))
            }
            val recipes = inGame.recipes.map { (id, extra) ->
                val recipe = design.recipes.find(id)
                addItem(id, recipe.price, ItemKind.GOODS)
                Recipe(id, recipe.workshop, recipe.ingredients, recipe.amount, recipe.minutes * 60, extra.xp, recipe.level)
            }
            inGame.tools.forEach { addItem(it, inGame.economy.toolValue, ItemKind.TOOL) }
            val areas = inGame.areas.map { (id, extra) -> area(id, extra, design, inGame.economy) }
            val parser = TaskParser(crops, animals, recipes, areas, design.farmhands, ::name)
            return GameContent(
                items = items.values.toList(),
                crops = crops,
                animals = animals,
                workshops = inGame.workshops.map { Workshop(it, name(it), design.workshops.find(it).level) },
                recipes = recipes,
                areas = areas,
                farmhands = design.farmhands,
                quests = design.levels.mapNotNull { parser.quest(it.level, it.quest) }.associateBy { it.level },
                economy = inGame.economy,
                storage = inGame.storage,
                orders = inGame.orders,
                market = inGame.market,
                fieldLimits = design.levels.map { it.fields },
                xpToNext = xpToNext(design.levels),
                minutesPerGem = design.gemPrices.minutesPerGem,
            )
        }

        private fun area(id: String, extra: InGameFile.Area, design: DesignFile, economy: Economy): Area {
            val level = requireNotNull(design.levels.firstOrNull { it.area != null && plainId(it.area) == id }) { "content.json has no $id" }
            val obstacles = extra.obstacles.map {
                Obstacle(it.kind, requireNotNull(economy.clearSeconds[it.kind]) { "No time for ${it.kind}" }, it.gives)
            }
            // Section 2 of the design: planks level / 2 and nails level / 3, rounded up. Bricks level / 5, rounded down.
            val repair = mapOf("plank" to (level.level + 1) / 2, "nail" to (level.level + 2) / 3, "brick" to level.level / 5)
            return Area(id, level.area!!, level.level, level.areaCost ?: 0, extra.workshop, extra.repairs, obstacles, repair.filterValues { it > 0 })
        }

        /** "Baker's Corner" is saved as "bakers_corner". */
        private fun plainId(name: String) = name.lowercase().replace("'", "").replace(' ', '_')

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
