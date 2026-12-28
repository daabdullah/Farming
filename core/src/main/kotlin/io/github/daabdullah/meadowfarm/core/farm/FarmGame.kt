package io.github.daabdullah.meadowfarm.core.farm

import kotlin.random.Random

enum class PlotStatus { WILD, PLOWED, DRY, GROWING, READY }

enum class AnimalStatus { HUNGRY, BUSY, READY }

/** Points at one running timer. */
sealed interface FarmTimer {
    data class Plot(val index: Int) : FarmTimer
    data class Animal(val index: Int) : FarmTimer

    /** The job a workshop is working on now, not the ones waiting. */
    data class Workshop(val id: String) : FarmTimer

    /** Land that is being cleared. */
    data class Area(val id: String) : FarmTimer

    /** Goods on the market stall. */
    data class Shelf(val index: Int) : FarmTimer
}

/**
 * The game rules. Every action returns false and changes nothing if it is not
 * allowed, so the screen can simply try it.
 */
class FarmGame(val content: GameContent, val state: GameState, random: Random = Random.Default) {
    /** What the screen should tell the player, oldest first. The screen removes what it has shown. */
    val news = ArrayDeque<News>()

    val storage = Storage(content, state, news)
    private val account = Account(content, state, storage, random, news)
    val farmhands = Farmhands(content, state, account)
    val land = Land(content, state, account, storage, farmhands, news)
    val quests = Quests(content, state, account, land, farmhands)
    val orders = Orders(content, state, account, storage, land, quests, random)
    val market = Market(content, state, account, storage, quests)

    /** Goes up whenever something may have changed that the screen shows. */
    var changes = 0
        private set

    /** Farm time at which [tick] has to look again: something is cleared or a new order comes. */
    private var nextUpdate = 0L

    init {
        state.check(content)
        storage.account = account
        account.toolNeeds = ::toolNeeds
        account.changed = ::update
        update()
    }

    private val now: Long get() = state.farmMillis

    // Clock

    /**
     * Moves farm time forward by the time that passed on the phone, including
     * while the app was closed. If the phone clock went backwards, farm time
     * stands still for that jump and then carries on, so no timer loses progress.
     * Returns how far the clock went back, or 0.
     */
    fun tick(phoneMillis: Long): Long {
        val passed = phoneMillis - state.phoneMillis
        state.phoneMillis = phoneMillis
        if (passed < 0) return -passed
        state.farmMillis += passed
        if (state.farmMillis >= nextUpdate) update()
        return 0
    }

    /** Does everything that happens by itself. Runs after every action and when a waiting time is over. */
    fun update() {
        land.update()
        quests.update()
        orders.update()
        market.update()
        helpIfStuck()
        var next = Long.MAX_VALUE
        for ((id, area) in state.areas) if (area.step == AreaStep.CLEARING) next = minOf(next, land.clearedAt(id))
        for (order in state.orders) if (order.items.isEmpty()) next = minOf(next, order.newAt)
        nextUpdate = next
        changes++
    }

    /** Free seeds for a player who has nothing left and nothing on the way. */
    private fun helpIfStuck() {
        val nothing = state.coins < content.crops.values.filter { it.level <= state.level }.minOf { it.seedCost } &&
            state.seeds.values.all { it == 0 } &&
            state.plots.all { it.crop == null } &&
            state.animals.all { it.fedAt == null } &&
            state.workshops.values.all { it.isEmpty() } &&
            state.shelves.all { it.amount == 0 } &&
            (state.items.entries + state.mailbox.entries).all { (id, count) -> count == 0 || !market.canSell(id) }
        if (!nothing) return
        content.economy.rescueSeeds.forEach { (crop, amount) -> account.addSeeds(crop, amount) }
        news += News.FreeSeeds
    }

    /** The tools for the next upgrades and for land that waits for its repair. */
    private fun toolNeeds(): Map<String, Int> {
        val costs = Room.entries.filter { storage.canUpgradeAtLevel(it) }.map { storage.upgradeCost(it) } +
            content.areas.keys.filter { land.step(it) == AreaStep.CLEARED }.map { land.repairCost(it) }
        val needs = LinkedHashMap<String, Int>()
        for (cost in costs) cost.items.forEach { (id, amount) -> needs[id] = (needs[id] ?: 0) + amount }
        return needs
    }

    // Paying

    /** Gems that would replace what is missing, or 0 if the player has everything. */
    fun gemsFor(cost: Cost): Int = account.gemsFor(cost)

    internal fun pay(cost: Cost, gemsAgreed: Int = 0): Boolean = account.pay(cost, gemsAgreed)

    // Fields

    fun plotStatus(index: Int): PlotStatus {
        val plot = state.plots[index]
        return when {
            plot.crop == null -> if (plot.plowed) PlotStatus.PLOWED else PlotStatus.WILD
            plot.wateredAt == null -> PlotStatus.DRY
            plotMillisLeft(plot) > 0 -> PlotStatus.GROWING
            else -> PlotStatus.READY
        }
    }

    /** From 0 (just planted) to 1 (ready). */
    fun growth(index: Int): Float {
        val plot = state.plots[index]
        val crop = content.crops[plot.crop] ?: return 0f
        if (plot.wateredAt == null) return 0f
        return 1f - plotMillisLeft(plot).toFloat() / (crop.growSeconds * 1000L)
    }

    /** The crops the player may plant. */
    fun openCrops(): List<Crop> = content.crops.values.filter { it.level <= state.level }

    /** Everything that can be sold. Crops that are still locked are left out unless the player has some. */
    fun marketItems(): List<Item> = content.items.values.filter { item ->
        market.canSell(item.id) && (count(item.id) > 0 || (content.crops[item.id]?.level ?: 0) <= state.level)
    }

    fun fieldLimit(): Int = content.fieldLimit(state.level)

    fun fieldCost() = Cost(content.economy.coinsPerFieldAndLevel * state.level)

    /** Adds a field at the next place on the map. */
    fun buyField(gemsAgreed: Int = 0): Boolean {
        if (state.plots.size >= fieldLimit() || !account.pay(fieldCost(), gemsAgreed)) return false
        state.plots += GameState.Plot()
        update()
        return true
    }

    fun plow(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.WILD) return false
        state.plots[index].plowed = true
        update()
        return true
    }

    fun plant(index: Int, cropId: String): Boolean {
        val crop = content.crop(cropId)
        if (plotStatus(index) != PlotStatus.PLOWED || state.level < crop.level) return false
        val free = state.seeds[cropId] ?: 0
        if (free > 0) state.seeds[cropId] = free - 1 else if (!account.pay(Cost(crop.seedCost))) return false
        state.plots[index].crop = cropId
        quests.count(TaskKind.PLANT, cropId, 1)
        update()
        return true
    }

    /** Growing starts when a crop is watered. An unwatered crop waits and never dies. */
    fun water(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.DRY) return false
        state.plots[index].wateredAt = now
        update()
        return true
    }

    /** A ready crop stays on the field while the Silo is full. */
    fun harvest(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.READY) return false
        val plot = state.plots[index]
        val crop = content.crop(plot.crop!!)
        if (!storage.add(crop.id, crop.harvest)) return false
        plot.crop = null
        plot.wateredAt = null
        plot.plowed = false
        quests.count(TaskKind.HARVEST, crop.id, crop.harvest)
        account.addTool()
        account.addXp(crop.xp)
        update()
        return true
    }

    // Animals

    fun animalStatus(index: Int): AnimalStatus {
        val animal = state.animals[index]
        return when {
            animal.fedAt == null -> AnimalStatus.HUNGRY
            animalMillisLeft(animal) > 0 -> AnimalStatus.BUSY
            else -> AnimalStatus.READY
        }
    }

    fun feed(index: Int): Boolean {
        if (animalStatus(index) != AnimalStatus.HUNGRY) return false
        val animal = state.animals[index]
        if (!storage.take(content.animal(animal.type).feed, 1)) return false
        animal.fedAt = now
        update()
        return true
    }

    /** The product stays with the animal while the Barn is full. */
    fun collect(index: Int): Boolean {
        if (animalStatus(index) != AnimalStatus.READY) return false
        val animal = state.animals[index]
        val type = content.animal(animal.type)
        if (!storage.add(type.product, 1)) return false
        animal.fedAt = null
        quests.count(TaskKind.COLLECT, type.product, 1)
        account.addTool()
        account.addXp(type.xp)
        update()
        return true
    }

    // Workshops

    /** A workshop works as soon as its land is repaired. */
    fun isOpen(workshopId: String): Boolean {
        val area = content.areaOf(workshopId) ?: return state.level >= content.workshop(workshopId).level
        return land.step(area.id) >= AreaStep.REPAIRED
    }

    fun queueSlots(workshopId: String): Int {
        val levels = state.level - content.workshop(workshopId).level
        return content.economy.queueSlots + content.economy.queueSlotAfterLevels.count { levels >= it }
    }

    fun jobs(workshopId: String): List<GameState.Job> = state.workshops.getValue(workshopId)

    fun isDone(job: GameState.Job): Boolean = jobMillisLeft(job) == 0L

    /** True if the recipe is open and there is a free place in the queue, whatever the storage holds. */
    fun hasPlaceFor(recipeId: String): Boolean {
        val recipe = content.recipe(recipeId)
        return isOpen(recipe.workshop) && state.level >= recipe.level && jobs(recipe.workshop).size < queueSlots(recipe.workshop)
    }

    fun craft(recipeId: String, gemsAgreed: Int = 0): Boolean {
        val recipe = content.recipe(recipeId)
        if (!hasPlaceFor(recipeId) || !account.pay(Cost(items = recipe.ingredients), gemsAgreed)) return false
        val jobs = state.workshops.getValue(recipe.workshop)
        val previousEnd = jobs.lastOrNull()?.let { jobEnd(it) } ?: now
        jobs += GameState.Job(recipeId, maxOf(now, previousEnd))
        update()
        return true
    }

    /** Takes the finished items that fit into the Barn. The others wait. Returns the recipes of what was taken. */
    fun collectWorkshop(workshopId: String): List<Recipe> {
        val jobs = state.workshops.getValue(workshopId)
        val taken = jobs.filter { isDone(it) && content.recipe(it.recipe).let { recipe -> storage.add(recipe.id, recipe.amount) } }
        if (taken.isEmpty()) return emptyList()
        jobs.removeAll(taken)
        val recipes = taken.map { content.recipe(it.recipe) }
        for (recipe in recipes) {
            quests.count(TaskKind.MAKE, recipe.id, recipe.amount, batches = 1)
            account.addTool()
            account.addXp(recipe.xp)
        }
        land.madeSomething(workshopId)
        update()
        return recipes
    }

    fun count(itemId: String): Int = storage.count(itemId)

    // Finishing early

    /** Milliseconds left, or 0 if nothing is running. */
    fun millisLeft(timer: FarmTimer): Long = when (timer) {
        is FarmTimer.Plot -> state.plots[timer.index].let { if (it.wateredAt == null) 0 else plotMillisLeft(it) }
        is FarmTimer.Animal -> state.animals[timer.index].let { if (it.fedAt == null) 0 else animalMillisLeft(it) }
        is FarmTimer.Workshop -> jobs(timer.id).firstOrNull { !isDone(it) }?.let { jobMillisLeft(it) } ?: 0
        is FarmTimer.Area -> if (land.step(timer.id) == AreaStep.CLEARING) (land.clearedAt(timer.id) - now).coerceAtLeast(0) else 0
        is FarmTimer.Shelf -> market.millisLeft(timer.index)
    }

    /** One Gem for each started hour. The exact time is in the content. */
    fun gemCost(timer: FarmTimer): Int {
        val millisPerGem = content.minutesPerGem * 60_000L
        return ((millisLeft(timer) + millisPerGem - 1) / millisPerGem).toInt()
    }

    fun finishNow(timer: FarmTimer): Boolean {
        val left = millisLeft(timer)
        if (left <= 0 || !account.spendGems(gemCost(timer))) return false
        when (timer) {
            is FarmTimer.Plot -> state.plots[timer.index].let { it.wateredAt = it.wateredAt!! - left }
            is FarmTimer.Animal -> state.animals[timer.index].let { it.fedAt = it.fedAt!! - left }
            // The jobs waiting behind this one move up too.
            is FarmTimer.Workshop -> jobs(timer.id).filter { !isDone(it) }.forEach { it.startedAt -= left }
            is FarmTimer.Area -> land.finishNow(timer.id, left)
            is FarmTimer.Shelf -> market.finishNow(timer.index, left)
        }
        update()
        return true
    }

    // Helpers

    private fun plotMillisLeft(plot: GameState.Plot): Long =
        left(plot.wateredAt!!, content.crop(plot.crop!!).growSeconds)

    private fun animalMillisLeft(animal: GameState.Animal): Long =
        left(animal.fedAt!!, content.animal(animal.type).productSeconds)

    private fun jobMillisLeft(job: GameState.Job): Long = left(job.startedAt, content.recipe(job.recipe).seconds)

    private fun jobEnd(job: GameState.Job): Long = job.startedAt + content.recipe(job.recipe).seconds * 1000L

    private fun left(startedAt: Long, seconds: Int): Long = (startedAt + seconds * 1000L - now).coerceAtLeast(0)
}

/** Short text such as "1h 5m", "2m 10s" or "45s". Rounds up, so it never shows 0s while running. */
fun formatTimeLeft(millis: Long): String {
    val seconds = (millis + 999) / 1000
    return when {
        seconds >= 3600 -> "${seconds / 3600}h ${seconds % 3600 / 60}m"
        seconds >= 60 -> "${seconds / 60}m ${seconds % 60}s"
        else -> "${seconds}s"
    }
}
