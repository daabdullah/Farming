package io.github.daabdullah.meadowfarm.core.farm

enum class Room { SILO, BARN }

/** The Silo for crops, the Barn for everything else, and the mailbox for rewards that do not fit. */
class Storage internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val news: ArrayDeque<News>,
) {
    /** Set by [FarmGame]. */
    internal lateinit var account: Account

    fun count(itemId: String): Int = state.items[itemId] ?: 0

    fun roomOf(itemId: String): Room = if (content.item(itemId).kind == ItemKind.CROP) Room.SILO else Room.BARN

    fun used(room: Room): Int = state.items.entries.sumOf { (id, count) -> if (roomOf(id) == room) count else 0 }

    fun capacity(room: Room): Int = content.storage.start + content.storage.step * upgrades(room)

    /** Never negative, even if an older save holds more than fits today. */
    fun free(room: Room): Int = (capacity(room) - used(room)).coerceAtLeast(0)

    fun fits(itemId: String, amount: Int): Boolean = free(roomOf(itemId)) >= amount

    /** Adds all of it or, if it does not fit, nothing. */
    internal fun add(itemId: String, amount: Int): Boolean {
        if (!fits(itemId, amount)) return false
        state.items[itemId] = count(itemId) + amount
        return true
    }

    internal fun take(itemId: String, amount: Int): Boolean {
        if (count(itemId) < amount) return false
        state.items[itemId] = count(itemId) - amount
        return true
    }

    /** What does not fit waits in the mailbox. */
    internal fun addReward(itemId: String, amount: Int) {
        val now = minOf(amount, free(roomOf(itemId)))
        if (now > 0) add(itemId, now)
        if (now < amount) {
            state.mailbox[itemId] = (state.mailbox[itemId] ?: 0) + amount - now
            news += News.Mail
        }
    }

    /** Moves as much as fits from the mailbox into storage. Returns how many. */
    fun takeMail(itemId: String): Int {
        val waiting = state.mailbox[itemId] ?: return 0
        val moved = minOf(waiting, free(roomOf(itemId)))
        if (moved == 0) return 0
        add(itemId, moved)
        if (moved == waiting) state.mailbox.remove(itemId) else state.mailbox[itemId] = waiting - moved
        account.changed()
        return moved
    }

    // Upgrades

    private fun upgrades(room: Room): Int = if (room == Room.SILO) state.siloUpgrades else state.barnUpgrades

    /** Upgrade N needs N planks, N nails and N / 2 bricks, rounded up. */
    fun upgradeCost(room: Room): Cost {
        val number = upgrades(room) + 1
        return Cost(items = mapOf("plank" to number, "nail" to number, "brick" to (number + 1) / 2))
    }

    /** The level that allows the next upgrade. */
    fun nextUpgradeLevel(room: Room): Int = (upgrades(room) + 1) * content.storage.levelsPerUpgrade

    fun canUpgradeAtLevel(room: Room): Boolean = state.level >= nextUpgradeLevel(room)

    fun upgrade(room: Room, gemsAgreed: Int = 0): Boolean {
        if (!canUpgradeAtLevel(room) || !account.pay(upgradeCost(room), gemsAgreed)) return false
        if (room == Room.SILO) state.siloUpgrades++ else state.barnUpgrades++
        account.changed()
        return true
    }
}
