package io.github.daabdullah.meadowfarm.core.farm

enum class PlotStatus { WILD, PLOWED, DRY, GROWING, READY }

enum class AnimalStatus { HUNGRY, BUSY, READY }

/** Points at one running timer. */
sealed interface FarmTimer {
    data class Plot(val index: Int) : FarmTimer
    data class Animal(val index: Int) : FarmTimer

    /** The job a workshop is working on now, not the ones waiting. */
    data class Workshop(val id: String) : FarmTimer
}

/**
 * The game rules. Every action returns false and changes nothing if it is not
 * allowed, so the screen can simply try it.
 */
class FarmGame(val content: GameContent, val state: GameState) {
    init {
        state.check(content)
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
        return 0
    }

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

    /** Everything the market shows: crops that are still locked are left out unless the player has some. */
    fun marketItems(): List<Item> =
        content.items.values.filter { item -> count(item.id) > 0 || (content.crops[item.id]?.level ?: 0) <= state.level }

    fun plow(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.WILD) return false
        state.plots[index].plowed = true
        return true
    }

    fun plant(index: Int, cropId: String): Boolean {
        val crop = content.crop(cropId)
        if (plotStatus(index) != PlotStatus.PLOWED || state.level < crop.level) return false
        if (!spendCoins(crop.seedCost)) return false
        state.plots[index].crop = cropId
        return true
    }

    /** Growing starts when a crop is watered. An unwatered crop waits and never dies. */
    fun water(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.DRY) return false
        state.plots[index].wateredAt = now
        return true
    }

    fun harvest(index: Int): Boolean {
        if (plotStatus(index) != PlotStatus.READY) return false
        val plot = state.plots[index]
        val crop = content.crop(plot.crop!!)
        plot.crop = null
        plot.wateredAt = null
        plot.plowed = false
        addItem(crop.id, crop.harvest)
        addXp(crop.xp)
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
        if (!takeItem(content.animal(animal.type).feed, 1)) return false
        animal.fedAt = now
        return true
    }

    fun collect(index: Int): Boolean {
        if (animalStatus(index) != AnimalStatus.READY) return false
        val animal = state.animals[index]
        val type = content.animal(animal.type)
        animal.fedAt = null
        addItem(type.product, 1)
        addXp(type.xp)
        return true
    }

    // Workshops

    fun isOpen(workshopId: String): Boolean = state.level >= content.workshop(workshopId).level

    fun jobs(workshopId: String): List<GameState.Job> = state.workshops.getValue(workshopId)

    fun isDone(job: GameState.Job): Boolean = jobMillisLeft(job) == 0L

    fun canCraft(recipeId: String): Boolean {
        val recipe = content.recipe(recipeId)
        return isOpen(recipe.workshop) &&
            state.level >= recipe.level &&
            jobs(recipe.workshop).size < content.workshop(recipe.workshop).queueSlots &&
            recipe.ingredients.all { (id, amount) -> count(id) >= amount }
    }

    fun craft(recipeId: String): Boolean {
        if (!canCraft(recipeId)) return false
        val recipe = content.recipe(recipeId)
        recipe.ingredients.forEach { (id, amount) -> check(takeItem(id, amount)) }
        val jobs = state.workshops.getValue(recipe.workshop)
        val previousEnd = jobs.lastOrNull()?.let { jobEnd(it) } ?: now
        jobs += GameState.Job(recipeId, maxOf(now, previousEnd))
        return true
    }

    /** Takes every finished item out of the workshop. Returns the finished recipes. */
    fun collectWorkshop(workshopId: String): List<Recipe> {
        val jobs = state.workshops.getValue(workshopId)
        val done = jobs.filter { isDone(it) }
        jobs.removeAll(done)
        return done.map { job ->
            content.recipe(job.recipe).also {
                addItem(it.id, it.amount)
                addXp(it.xp)
            }
        }
    }

    // Selling

    fun count(itemId: String): Int = state.items[itemId] ?: 0

    fun sell(itemId: String, amount: Int): Boolean {
        val price = content.item(itemId).sellPrice
        if (amount <= 0 || !takeItem(itemId, amount)) return false
        state.coins = (state.coins + price.toLong() * amount).coerceAtMost(MAX_AMOUNT).toInt()
        return true
    }

    // Finishing early

    /** Milliseconds left, or 0 if nothing is running. */
    fun millisLeft(timer: FarmTimer): Long = when (timer) {
        is FarmTimer.Plot -> state.plots[timer.index].let { if (it.wateredAt == null) 0 else plotMillisLeft(it) }
        is FarmTimer.Animal -> state.animals[timer.index].let { if (it.fedAt == null) 0 else animalMillisLeft(it) }
        is FarmTimer.Workshop -> jobs(timer.id).firstOrNull { !isDone(it) }?.let { jobMillisLeft(it) } ?: 0
    }

    /** One Gem for each started hour. The exact time is in the content. */
    fun gemCost(timer: FarmTimer): Int {
        val millisPerGem = content.minutesPerGem * 60_000L
        return ((millisLeft(timer) + millisPerGem - 1) / millisPerGem).toInt()
    }

    fun finishNow(timer: FarmTimer): Boolean {
        val left = millisLeft(timer)
        if (left <= 0 || !spendGems(gemCost(timer))) return false
        when (timer) {
            is FarmTimer.Plot -> state.plots[timer.index].let { it.wateredAt = it.wateredAt!! - left }
            is FarmTimer.Animal -> state.animals[timer.index].let { it.fedAt = it.fedAt!! - left }
            // The jobs waiting behind this one move up too.
            is FarmTimer.Workshop -> jobs(timer.id).filter { !isDone(it) }.forEach { it.startedAt -= left }
        }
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

    private fun spendCoins(amount: Int): Boolean {
        if (state.coins < amount) return false
        state.coins -= amount
        return true
    }

    private fun spendGems(amount: Int): Boolean {
        if (state.gems < amount) return false
        state.gems -= amount
        return true
    }

    private fun addItem(id: String, amount: Int) {
        state.items[id] = count(id) + amount
    }

    private fun takeItem(id: String, amount: Int): Boolean {
        if (count(id) < amount) return false
        state.items[id] = count(id) - amount
        return true
    }

    private fun addXp(amount: Int) {
        state.xp += amount
        while (state.level < content.maxLevel && state.xp >= content.xpForNextLevel(state.level)) {
            state.xp -= content.xpForNextLevel(state.level)
            state.level++
            state.gems += content.economy.gemsForReaching(state.level)
        }
    }

    private companion object {
        const val MAX_AMOUNT = 999_999_999L
    }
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
