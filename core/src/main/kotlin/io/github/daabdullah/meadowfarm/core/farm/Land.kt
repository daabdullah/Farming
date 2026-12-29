package io.github.daabdullah.meadowfarm.core.farm

/** The steps of a land area, in order. */
enum class AreaStep { LOCKED, FOR_SALE, OVERGROWN, CLEARING, CLEARED, REPAIRED, COMPLETE }

/** Pay, clear, repair and make the first product. */
class Land internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val storage: Storage,
    private val farmhands: Farmhands,
    private val news: ArrayDeque<News>,
) {
    fun step(areaId: String): AreaStep {
        val saved = state.areas[areaId]
        if (saved != null) return saved.step
        val area = content.area(areaId)
        val earlierAreOpen = content.areas.values.takeWhile { it !== area }.all { it.id in state.areas }
        return if (earlierAreOpen && state.level >= area.level) AreaStep.FOR_SALE else AreaStep.LOCKED
    }

    /** Marium, until the first lumberjack is home. */
    val clearer: String get() = farmhands.home().firstOrNull { it.job == LUMBERJACK }?.name ?: content.economy.guide

    fun buy(areaId: String, gemsAgreed: Int = 0): Boolean {
        val area = content.area(areaId)
        if (step(areaId) != AreaStep.FOR_SALE || !account.pay(Cost(area.cost), gemsAgreed)) return false
        state.areas[areaId] = GameState.Area(AreaStep.OVERGROWN)
        account.addXp(content.economy.areaXpPerLevel * area.level)
        account.changed()
        return true
    }

    fun startClearing(areaId: String): Boolean {
        if (step(areaId) != AreaStep.OVERGROWN) return false
        state.areas.getValue(areaId).apply {
            step = AreaStep.CLEARING
            clearingSince = state.farmMillis
        }
        account.changed()
        return true
    }

    /** How many obstacles are gone. They are cleared one after another. */
    fun cleared(areaId: String): Int {
        val obstacles = content.area(areaId).obstacles
        val step = step(areaId)
        if (step != AreaStep.CLEARING) return if (step > AreaStep.CLEARING) obstacles.size else 0
        var left = state.farmMillis - state.areas.getValue(areaId).clearingSince
        for (index in obstacles.indices) {
            left -= obstacles[index].seconds * 1000L
            if (left < 0) return index
        }
        return obstacles.size
    }

    /** Farm time at which the land is free. */
    internal fun clearedAt(areaId: String): Long =
        state.areas.getValue(areaId).clearingSince + content.area(areaId).obstacles.sumOf { it.seconds } * 1000L

    internal fun finishNow(areaId: String, millisLeft: Long) {
        state.areas.getValue(areaId).clearingSince -= millisLeft
    }

    /** Hands out the materials when clearing is over. */
    internal fun update() {
        for ((id, saved) in state.areas) {
            if (saved.step != AreaStep.CLEARING || clearedAt(id) > state.farmMillis) continue
            saved.step = AreaStep.CLEARED
            for (obstacle in content.area(id).obstacles) obstacle.gives.forEach { (item, amount) -> storage.addReward(item, amount) }
            news += News.Cleared(id)
        }
    }

    fun repairCost(areaId: String) = Cost(items = content.area(areaId).repair)

    fun repair(areaId: String, gemsAgreed: Int = 0): Boolean {
        if (step(areaId) != AreaStep.CLEARED || !account.pay(repairCost(areaId), gemsAgreed)) return false
        state.areas.getValue(areaId).step = AreaStep.REPAIRED
        account.changed()
        return true
    }

    /** The first product of its workshop or animals completes an area. */
    internal fun madeSomething(buildingId: String) {
        val area = content.areaOf(buildingId) ?: return
        val saved = state.areas[area.id] ?: return
        if (saved.step != AreaStep.REPAIRED) return
        saved.step = AreaStep.COMPLETE
        news += News.Completed(area.id)
    }

    private companion object {
        const val LUMBERJACK = "Lumberjack"
    }
}
