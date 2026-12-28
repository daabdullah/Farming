package io.github.daabdullah.meadowfarm.core.farm

/** The neighbours who come home. Only their number is saved, so nobody can be skipped. */
class Farmhands internal constructor(private val content: GameContent, private val state: GameState, private val account: Account) {
    fun home(): List<Farmhand> = content.farmhands.subList(0, state.farmhands)

    fun isHome(name: String): Boolean = home().any { it.name == name }

    /** Who comes next, or null if everybody is home. */
    fun next(): Farmhand? = content.farmhands.getOrNull(state.farmhands)

    /** True if the player's level allows the next one. */
    fun canHire(): Boolean = next().let { it != null && state.level >= it.level }

    fun hire(gemsAgreed: Int = 0): Boolean {
        val next = next() ?: return false
        if (!canHire() || !account.pay(Cost(next.cost), gemsAgreed)) return false
        state.farmhands++
        account.changed()
        return true
    }
}
