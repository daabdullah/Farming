package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random

/** The animals: buying, feeding, collecting, the storage pasture and the collection book. No animal is ever lost. */
class Livestock internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val storage: Storage,
    private val land: Land,
    private val quests: Quests,
    private val random: Random,
    private val news: ArrayDeque<News>,
) {
    private val rules = content.livestock

    // Homes

    /** Chickens are there from the start. The others need their land first. */
    fun isOpen(typeId: String): Boolean {
        val type = content.animal(typeId)
        val area = type.homes.firstNotNullOfOrNull { content.areaOf(it) }
        return state.level >= type.level && (area == null || land.step(area.id) >= AreaStep.REPAIRED)
    }

    fun homeSize(typeId: String, level: Int = state.level): Int {
        val levels = (level - content.animal(typeId).level).coerceAtLeast(0)
        return minOf(rules.homeMost, rules.homeStart + levels / rules.levelsPerStep * rules.homeStep)
    }

    /** The next level with more places, or null at the largest size. */
    fun nextHomeLevel(typeId: String): Int? = (state.level + 1..content.maxLevel).firstOrNull { homeSize(typeId, it) > homeSize(typeId) }

    /** How many live at home now, babies too. */
    fun atHome(typeId: String): Int = state.animals.count { it.type == typeId && !it.resting }

    /** Older farms may have more animals than places. They all stay. */
    fun hasRoom(typeId: String): Boolean = atHome(typeId) < homeSize(typeId)

    // Buying

    fun price(typeId: String): Int {
        val type = content.animal(typeId)
        var price = type.firstPrice.toDouble()
        repeat(state.bought[typeId] ?: 0) { price = price * (100 + rules.dearerPercent) / 100 }
        // The small extra keeps 330.0 from becoming 329.
        return (price + 1e-6).coerceAtMost(MAX_PRICE).toInt()
    }

    fun isSold(typeId: String, breedId: String): Boolean =
        content.soldBreeds(content.animal(typeId)).any { (breed, level) -> breed.id == breedId && state.level >= level }

    fun buy(typeId: String, breedId: String, gemsAgreed: Int = 0): Boolean {
        if (!isOpen(typeId) || !hasRoom(typeId) || !isSold(typeId, breedId)) return false
        if (!account.pay(Cost(price(typeId)), gemsAgreed)) return false
        state.bought[typeId] = (state.bought[typeId] ?: 0) + 1
        state.animals += GameState.Animal(typeId, breedId)
        discover(typeId, breedId)
        quests.count(TaskKind.BUY, typeId, 1)
        account.changed()
        return true
    }

    // Feeding and collecting

    fun isBaby(index: Int): Boolean = state.animals[index].meals != null

    /** Babies are hungry or busy, but never have a product. */
    fun status(index: Int): AnimalStatus {
        val animal = state.animals[index]
        return when {
            animal.fedAt == null -> AnimalStatus.HUNGRY
            millisLeft(index) > 0 -> AnimalStatus.BUSY
            animal.meals != null -> AnimalStatus.HUNGRY
            else -> AnimalStatus.READY
        }
    }

    /** A hungry animal simply waits. A baby grows up with its last meal. */
    fun feed(index: Int): Boolean {
        val animal = state.animals[index]
        if (animal.resting || status(index) != AnimalStatus.HUNGRY) return false
        val type = content.animal(animal.type)
        if (!storage.take(type.feed, 1)) return false
        val meals = animal.meals
        if (meals != null && meals + 1 >= rules.babyMeals) {
            animal.meals = null
            animal.fedAt = null
            news += News.Grown(type.id, type.breed(animal.breed))
        } else {
            if (meals != null) animal.meals = meals + 1
            animal.fedAt = state.farmMillis
        }
        account.changed()
        return true
    }

    /** Returns how many products there were, or 0. The product stays with the animal while the Barn is full. */
    fun collect(index: Int): Int {
        val animal = state.animals[index]
        if (animal.resting || status(index) != AnimalStatus.READY) return 0
        val type = content.animal(animal.type)
        if (!storage.add(type.product, 1)) return 0
        val double = random.nextInt(100) < rules.doublePercent.getValue(type.breed(animal.breed).rarity)
        if (double) storage.addReward(type.product, 1)
        val amount = if (double) 2 else 1
        animal.fedAt = null
        quests.count(TaskKind.COLLECT, type.product, amount)
        type.homes.forEach { land.madeSomething(it) }
        account.addTool()
        account.addXp(type.xp)
        account.changed()
        return amount
    }

    private val today: Long get() = state.farmMillis / DAY_MILLIS

    fun canPet(index: Int): Boolean = state.animals[index].let { !it.resting && it.petDay < today }

    fun pet(index: Int): Boolean {
        if (!canPet(index)) return false
        state.animals[index].petDay = today
        account.addXp(rules.petXp)
        account.changed()
        return true
    }

    internal fun millisLeft(index: Int): Long {
        val animal = state.animals[index]
        val fedAt = animal.fedAt ?: return 0
        val seconds = if (animal.meals != null) rules.babyMealMinutes * 60 else content.animal(animal.type).productSeconds
        return (fedAt + seconds * 1000L - state.farmMillis).coerceAtLeast(0)
    }

    // Storage pasture

    fun rest(index: Int): Boolean {
        val animal = state.animals[index]
        if (animal.resting) return false
        animal.resting = true
        account.changed()
        return true
    }

    fun bringHome(index: Int): Boolean {
        val animal = state.animals[index]
        if (!animal.resting || !hasRoom(animal.type)) return false
        animal.resting = false
        account.changed()
        return true
    }

    // Collection book

    fun isFound(typeId: String, breedId: String): Boolean = state.found[typeId]?.contains(breedId) == true

    fun foundCount(typeId: String): Int = state.found[typeId]?.size ?: 0

    /** Gives the XP of a new breed, and Gems when enough breeds of a type are found. */
    internal fun discover(typeId: String, breedId: String) {
        val found = state.found.getOrPut(typeId) { LinkedHashSet() }
        if (!found.add(breedId)) return
        val breed = content.animal(typeId).breed(breedId)
        val xp = rules.discoveryXp.getValue(breed.rarity)
        val gems = rules.collectionGems[found.size] ?: 0
        state.gems += gems
        news += News.NewBreed(typeId, breed, xp, gems)
        account.addXp(xp)
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
        const val MAX_PRICE = 999_999_999.0
    }
}
