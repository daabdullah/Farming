package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random

/** The truck board. */
class Orders internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val storage: Storage,
    private val land: Land,
    private val quests: Quests,
    private val random: Random,
) {
    private val rules = content.orders

    fun boardSize(level: Int = state.level): Int =
        if (level < rules.fromLevel) 0 else minOf(rules.most, rules.start + (level - rules.fromLevel) / rules.levelsPerExtra)

    /** Puts up new orders where a place is free and the waiting time is over. */
    internal fun update() {
        while (state.orders.size < boardSize()) state.orders += GameState.Order()
        for (index in state.orders.indices) {
            val order = state.orders[index]
            if (order.items.isEmpty() && order.newAt <= state.farmMillis) state.orders[index] = newOrder()
        }
    }

    fun millisUntilNew(index: Int): Long {
        val order = state.orders[index]
        return if (order.items.isEmpty()) (order.newAt - state.farmMillis).coerceAtLeast(0) else 0
    }

    fun canFill(index: Int): Boolean =
        state.orders[index].items.let { items -> items.isNotEmpty() && items.all { (id, amount) -> storage.count(id) >= amount } }

    fun fill(index: Int, gemsAgreed: Int = 0): Boolean {
        val order = state.orders[index]
        if (order.items.isEmpty() || !account.pay(Cost(items = order.items), gemsAgreed)) return false
        clear(index)
        account.addCoins(order.coins)
        quests.count(TaskKind.ORDER, "", 1)
        account.addTool()
        account.addXp(order.xp)
        account.changed()
        return true
    }

    fun skip(index: Int): Boolean {
        if (state.orders[index].items.isEmpty()) return false
        clear(index)
        account.changed()
        return true
    }

    private fun clear(index: Int) {
        state.orders[index] = GameState.Order(newAt = state.farmMillis + rules.newAfterMinutes * 60_000L)
    }

    // New orders

    /** Everything the player could make now, from the first seed to the last step. */
    internal fun makeable(): Set<String> {
        val ids = content.crops.values.filter { it.level <= state.level }.mapTo(LinkedHashSet()) { it.id }
        do {
            val before = ids.size
            for (recipe in content.recipes.values) {
                val open = state.level >= recipe.level && isOpen(recipe.workshop)
                if (open && ids.containsAll(recipe.ingredients.keys)) ids += recipe.id
            }
            for (animal in state.animals) {
                if (animal.resting || animal.meals != null) continue
                val type = content.animal(animal.type)
                if (type.feed in ids) ids += type.product
            }
        } while (ids.size > before)
        return ids
    }

    private fun isOpen(workshopId: String): Boolean {
        val area = content.areaOf(workshopId) ?: return state.level >= content.workshop(workshopId).level
        return land.step(area.id) >= AreaStep.REPAIRED
    }

    private fun newOrder(): GameState.Order {
        val makeable = makeable()
        val quick = makeable.filter { isQuick(it) }
        // At least one order on the board can be done soon.
        val needsQuick = state.orders.none { order -> order.items.isNotEmpty() && order.items.keys.all { isQuick(it) } }
        val left = (if (needsQuick) quick else makeable).toMutableList()
        val types = rules.types.last { it.fromLevel <= state.level }
        val items = LinkedHashMap<String, Int>()
        repeat(random.nextInt(types.least, types.most + 1)) {
            if (left.isEmpty()) return@repeat
            val id = pick(left)
            left -= id
            items[id] = amount(content.item(id))
        }
        val value = items.entries.sumOf { (id, amount) -> content.item(id).sellPrice * amount }
        return GameState.Order(
            items = items,
            coins = (value * rules.payPercent + 99) / 100,
            xp = (value + rules.valuePerXp - 1) / rules.valuePerXp,
        )
    }

    private fun isQuick(id: String): Boolean = content.crops[id].let { it != null && it.growSeconds <= rules.quickMinutes * 60 }

    /** First a group by its weight, then any item of that group. */
    private fun pick(ids: List<String>): String {
        val groups = ids.groupBy { id ->
            when {
                id in content.crops -> rules.cropWeight
                id in content.recipes -> rules.craftedWeight
                else -> rules.animalWeight
            }
        }
        var roll = random.nextInt(groups.keys.sum())
        for ((weight, group) in groups) {
            if (roll < weight) return group.random(random)
            roll -= weight
        }
        return ids.random(random)
    }

    private fun amount(item: Item): Int {
        if (item.kind == ItemKind.CROP) {
            return random.nextInt(rules.cropLeast, rules.cropMost + 1) + state.level / rules.levelsPerExtraCrop
        }
        return random.nextInt(1, (if (item.sellPrice >= rules.valuableFrom) rules.valuableMost else rules.goodsMost) + 1)
    }
}
