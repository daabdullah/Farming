package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random

/** The Breeding Barn. What [chances] shows is exactly what decides about the baby. */
class Breeding internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val livestock: Livestock,
    private val quests: Quests,
    private val random: Random,
) {
    private val rules = content.breeding

    fun canBuild(): Boolean = !state.breedingBarn && state.level >= rules.fromLevel

    fun build(gemsAgreed: Int = 0): Boolean {
        if (!canBuild() || !account.pay(Cost(rules.buildCost), gemsAgreed)) return false
        state.breedingBarn = true
        account.changed()
        return true
    }

    fun mostPairs(level: Int = state.level): Int = rules.pairs.filterKeys { it <= level }.values.maxOrNull() ?: 0

    fun cost(typeId: String): Int = rules.coinsPerAnimalLevel * content.animal(typeId).level

    /** Tries that are still needed until an upgrade is sure. 0 means that the next one is. */
    fun triesUntilSure(typeId: String): Int = (rules.sureAfter - (state.missedUpgrades[typeId] ?: 0)).coerceAtLeast(0)

    /** The chance of every possible breed, from 0 to 1, for two parents of this type. */
    fun chances(typeId: String, breedA: String, breedB: String, sure: Boolean = triesUntilSure(typeId) == 0): Map<Breed, Double> {
        val type = content.animal(typeId)
        val result = LinkedHashMap<Breed, Double>()
        for (parent in listOf(breedA, breedB)) {
            for ((breed, chance) in chancesFrom(type, type.breed(parent), sure)) result[breed] = (result[breed] ?: 0.0) + chance / 2
        }
        return result
    }

    /** The chances once it is decided which parent is the base. */
    private fun chancesFrom(type: AnimalType, base: Breed, sure: Boolean): Map<Breed, Double> {
        val top = Rarity.entries.last()
        if (base.rarity == top) return mapOf(base to 1.0)
        val percents = rules.tierPercent.drop(if (sure) 1 else 0)
        val result = LinkedHashMap<Breed, Double>()
        percents.forEachIndexed { index, percent ->
            val tier = Rarity.entries[minOf(base.rarity.ordinal + index + (if (sure) 1 else 0), top.ordinal)]
            val breeds = if (tier == base.rarity) listOf(base) else type.breeds.filter { it.rarity == tier }
            for (breed in breeds) result[breed] = (result[breed] ?: 0.0) + percent.toDouble() / percents.sum() / breeds.size
        }
        return result
    }

    fun isAdult(index: Int): Boolean = state.animals[index].meals == null

    /** The parents may also come from the storage pasture, and they still give products. */
    fun breed(animalA: Int, animalB: Int, gemsAgreed: Int = 0): Boolean {
        val a = state.animals[animalA]
        val b = state.animals[animalB]
        if (!state.breedingBarn || state.pairs.size >= mostPairs()) return false
        if (animalA == animalB || a.type != b.type || !isAdult(animalA) || !isAdult(animalB)) return false
        if (!account.pay(Cost(cost(a.type)), gemsAgreed)) return false
        val type = content.animal(a.type)
        val base = type.breed(if (random.nextBoolean()) a.breed else b.breed)
        val baby = pick(chancesFrom(type, base, sure = triesUntilSure(type.id) == 0))
        state.missedUpgrades[type.id] = if (baby.rarity > base.rarity) 0 else (state.missedUpgrades[type.id] ?: 0) + 1
        state.pairs += GameState.Pair(type.id, baby.id, state.farmMillis)
        quests.count(TaskKind.BREED, type.id, 1)
        account.changed()
        return true
    }

    private fun pick(chances: Map<Breed, Double>): Breed {
        var roll = random.nextDouble()
        for ((breed, chance) in chances) {
            if (roll < chance) return breed
            roll -= chance
        }
        return chances.keys.last()
    }

    fun millisLeft(pair: Int): Long {
        val waiting = state.pairs[pair]
        val hours = rules.hours.getValue(content.animal(waiting.type).breed(waiting.breed).rarity)
        return (waiting.since + hours * 3_600_000L - state.farmMillis).coerceAtLeast(0)
    }

    /** Takes the baby home. While its home is full it waits here. */
    fun welcome(pair: Int): Boolean {
        val waiting = state.pairs[pair]
        if (millisLeft(pair) > 0 || !livestock.hasRoom(waiting.type)) return false
        state.pairs.removeAt(pair)
        state.animals += GameState.Animal(waiting.type, waiting.breed, meals = 0)
        livestock.discover(waiting.type, waiting.breed)
        account.changed()
        return true
    }

    internal fun finishNow(pair: Int, millisLeft: Long) {
        state.pairs[pair].since -= millisLeft
    }
}
