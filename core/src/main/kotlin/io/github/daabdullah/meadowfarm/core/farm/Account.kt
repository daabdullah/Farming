package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random

/** What something costs. */
data class Cost(val coins: Int = 0, val items: Map<String, Int> = emptyMap())

/** What a level-up gave. [seeds] is the number of fields that get free seeds of each new crop. */
data class LevelUp(val level: Int, val coins: Int, val gems: Int, val seeds: Int)

/** Things the screen should tell the player. */
sealed interface News {
    data class LevelUp(val reward: io.github.daabdullah.meadowfarm.core.farm.LevelUp) : News
    data class Cleared(val area: String) : News
    data class Completed(val area: String) : News
    /** A breed that was not in the collection book yet. [gems] are for finding several of its type. */
    data class NewBreed(val type: String, val breed: Breed, val xp: Int, val gems: Int) : News

    /** A baby grew up. */
    data class Grown(val type: String, val breed: Breed) : News
    data class FoundTool(val item: String) : News

    /** Rewards went to the mailbox because the storage is full. */
    data object Mail : News
    data object FreeSeeds : News
}

/** Coins, Gems, XP and tools. Every payment of the game goes through [pay], so nothing falls below zero. */
internal class Account(
    private val content: GameContent,
    private val state: GameState,
    private val storage: Storage,
    private val random: Random,
    private val news: ArrayDeque<News>,
) {
    /** The tools that are needed for something the player could do now, set by [FarmGame]. */
    var toolNeeds: () -> Map<String, Int> = { emptyMap() }

    /** Runs after every change, set by [FarmGame]. */
    var changed: () -> Unit = {}

    /** Gems that would replace the Coins and items that are missing. 0 if nothing is missing. */
    fun gemsFor(cost: Cost): Int {
        val economy = content.economy
        val coins = (cost.coins - state.coins).coerceAtLeast(0).toLong()
        val goods = cost.items.entries.sumOf { (id, amount) ->
            (amount - storage.count(id)).coerceAtLeast(0).toLong() * content.item(id).sellPrice
        }
        return (roundUp(coins, economy.coinsPerGemAndLevel * state.level) + roundUp(goods, economy.goodsValuePerGemAndLevel * state.level)).toInt()
    }

    /** Takes the Coins and items. Missing ones cost Gems, but never more than the player agreed to. */
    fun pay(cost: Cost, gemsAgreed: Int = 0): Boolean {
        val gems = gemsFor(cost)
        if (gems > gemsAgreed || gems > state.gems) return false
        state.gems -= gems
        state.coins -= minOf(cost.coins, state.coins)
        for ((id, amount) in cost.items) storage.take(id, minOf(amount, storage.count(id)))
        return true
    }

    fun spendGems(amount: Int): Boolean {
        if (state.gems < amount) return false
        state.gems -= amount
        return true
    }

    fun addCoins(amount: Int) {
        state.coins = (state.coins + amount.toLong()).coerceAtMost(MAX_AMOUNT).toInt()
    }

    fun addXp(amount: Int) {
        state.xp += amount
        while (state.level < content.maxLevel && state.xp >= content.xpForNextLevel(state.level)) {
            state.xp -= content.xpForNextLevel(state.level)
            levelUp()
        }
    }

    private fun levelUp() {
        val economy = content.economy
        val coins = economy.levelUpCoinsPerLevel * state.level
        state.level++
        val gems = economy.gemsForReaching(state.level)
        addCoins(coins)
        state.gems += gems
        for (crop in content.newCrops(state.level)) addSeeds(crop.id, economy.freeSeedFields)
        news += News.LevelUp(LevelUp(state.level, coins, gems, economy.freeSeedFields))
    }

    fun addSeeds(crop: String, amount: Int) {
        state.seeds[crop] = (state.seeds[crop] ?: 0) + amount
    }

    /**
     * Work sometimes turns up a tool, but only one that is needed. After some
     * misses in a row the next chance is sure, and with [sure] it always is.
     */
    fun addTool(sure: Boolean = false) {
        val missing = toolNeeds().mapValues { (id, needed) -> needed - storage.count(id) - (state.mailbox[id] ?: 0) }.filterValues { it > 0 }.keys
        if (!sure) {
            if (missing.isEmpty()) return
            val rules = content.storage
            if (state.missedTools < rules.sureAfterMisses && random.nextInt(100) >= rules.toolChancePercent) {
                state.missedTools++
                return
            }
            state.missedTools = 0
        }
        val tool = missing.ifEmpty { content.tools }.random(random)
        storage.addReward(tool, 1)
        news += News.FoundTool(tool)
    }

    private fun roundUp(amount: Long, by: Int): Long = (amount + by - 1) / by

    private companion object {
        const val MAX_AMOUNT = 999_999_999L
    }
}
