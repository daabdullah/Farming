package io.github.daabdullah.meadowfarm.core.farm

/** The farm gate, which buys at once, and the stall, where goods wait for a customer. */
class Market internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val storage: Storage,
    private val quests: Quests,
) {
    private val rules = content.market

    // Farm gate

    fun canSell(itemId: String): Boolean = content.item(itemId).kind != ItemKind.TOOL

    fun gateCoins(itemId: String, amount: Int): Int = coins(itemId, amount, rules.gatePercent)

    fun sellAtGate(itemId: String, amount: Int): Boolean {
        if (amount <= 0 || !canSell(itemId) || !storage.take(itemId, amount)) return false
        account.addCoins(gateCoins(itemId, amount))
        account.changed()
        return true
    }

    // Stall

    val shelfSize: Int get() = rules.shelfSize

    val fromLevel: Int get() = rules.fromLevel

    fun shelfCount(level: Int = state.level): Int = rules.shelves.filterKeys { it <= level }.values.maxOrNull() ?: 0

    internal fun update() {
        while (state.shelves.size < shelfCount()) state.shelves += GameState.Shelf()
    }

    fun offerCoins(itemId: String, amount: Int, price: Price): Int = coins(itemId, amount, rules.offer(price).percent)

    fun offerMinutes(price: Price): Int = rules.offer(price).minutes

    fun place(shelf: Int, itemId: String, amount: Int, price: Price): Boolean {
        if (shelf !in 0 until minOf(shelfCount(), state.shelves.size) || state.shelves[shelf].amount > 0) return false
        if (amount !in 1..rules.shelfSize || !canSell(itemId) || !storage.take(itemId, amount)) return false
        state.shelves[shelf] = GameState.Shelf(itemId, amount, price, state.farmMillis)
        account.changed()
        return true
    }

    fun millisLeft(shelf: Int): Long {
        val goods = state.shelves[shelf]
        if (goods.amount == 0) return 0
        return (goods.since + offerMinutes(goods.price) * 60_000L - state.farmMillis).coerceAtLeast(0)
    }

    fun isSold(shelf: Int): Boolean = state.shelves[shelf].amount > 0 && millisLeft(shelf) == 0L

    fun coins(shelf: Int): Int = state.shelves[shelf].let { if (it.amount == 0) 0 else offerCoins(it.item, it.amount, it.price) }

    /** Takes the Coins of a sold shelf. Returns how many. */
    fun collect(shelf: Int): Int {
        if (!isSold(shelf)) return 0
        val coins = coins(shelf)
        val amount = state.shelves[shelf].amount
        state.shelves[shelf] = GameState.Shelf()
        account.addCoins(coins)
        quests.count(TaskKind.SELL, "", amount)
        account.changed()
        return coins
    }

    /** Puts unsold goods back into storage if there is room for all of them. */
    fun takeBack(shelf: Int): Boolean {
        val goods = state.shelves[shelf]
        if (goods.amount == 0 || isSold(shelf) || !storage.add(goods.item, goods.amount)) return false
        state.shelves[shelf] = GameState.Shelf()
        account.changed()
        return true
    }

    internal fun finishNow(shelf: Int, millisLeft: Long) {
        state.shelves[shelf].since -= millisLeft
    }

    private fun coins(itemId: String, amount: Int, percent: Int): Int = content.item(itemId).sellPrice * amount * percent / 100
}
