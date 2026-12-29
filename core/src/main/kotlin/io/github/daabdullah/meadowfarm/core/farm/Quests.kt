package io.github.daabdullah.meadowfarm.core.farm

enum class TaskKind { HARVEST, PLANT, COLLECT, MAKE, BUY, BUILD, BREED, OPEN, REPAIR, WELCOME, ORDER, SELL }

/** One task of a main quest. [target] is an item, area or name, or empty. [batches] counts crafts instead of pieces. */
data class Task(val kind: TaskKind, val target: String, val amount: Int, val text: String, val batches: Boolean = false)

data class Quest(val level: Int, val tasks: List<Task>)

/**
 * Turns the task texts of docs/content.json into tasks. A text that needs
 * something that is not in the game yet gives null, and then the whole quest waits.
 */
internal class TaskParser(
    private val crops: List<Crop>,
    private val animals: List<AnimalType>,
    private val recipes: List<Recipe>,
    private val areas: List<Area>,
    private val farmhands: List<Farmhand>,
    private val breedingBarn: String,
    private val name: (String) -> String,
) {
    fun quest(level: Int, texts: List<String>): Quest? {
        val tasks = texts.mapNotNull { task(it) }
        return if (tasks.isNotEmpty() && tasks.size == texts.size) Quest(level, tasks) else null
    }

    private fun task(text: String): Task? {
        for ((pattern, kind) in PATTERNS) {
            val groups = pattern.matchEntire(text)?.groupValues ?: continue
            val amount = groups[1].ifEmpty { "1" }.toInt()
            val target = target(kind, groups[2]) ?: return null
            return Task(kind, target, amount, text.replaceFirstChar { it.uppercase() }, batches = " batch" in text)
        }
        return null
    }

    private fun target(kind: TaskKind, words: String): String? {
        fun find(ids: List<String>) = ids.firstOrNull { words.lowercase() == name(it).lowercase() || words == name(it).lowercase() + "s" }
        return when (kind) {
            TaskKind.HARVEST, TaskKind.PLANT -> find(crops.map { it.id })
            TaskKind.COLLECT -> find(animals.map { it.product })
            TaskKind.MAKE -> find(recipes.map { it.id })
            TaskKind.BUY, TaskKind.BREED -> find(animals.map { it.id })
            TaskKind.BUILD -> find(listOf(breedingBarn))
            TaskKind.OPEN -> areas.firstOrNull { it.name == words }?.id
            TaskKind.REPAIR -> areas.firstOrNull { it.repairs == words }?.id
            TaskKind.WELCOME -> farmhands.firstOrNull { it.name == words }?.name
            TaskKind.ORDER, TaskKind.SELL -> ""
        }
    }

    private companion object {
        /** Group 1 is the amount and group 2 the thing. */
        val PATTERNS = listOf(
            Regex("harvest (\\d+) (.+)") to TaskKind.HARVEST,
            Regex("plant (\\d+) (.+)") to TaskKind.PLANT,
            Regex("collect (\\d+) (.+)") to TaskKind.COLLECT,
            Regex("(?:make|bake) (\\d+) (?:batch(?:es)? of )?(.+)") to TaskKind.MAKE,
            Regex("buy (?:a |(\\d+) )(.+)") to TaskKind.BUY,
            Regex("()build the (.+)") to TaskKind.BUILD,
            Regex("breed (\\d+) (.+)") to TaskKind.BREED,
            Regex("()open (.+)") to TaskKind.OPEN,
            Regex("()repair the (.+)") to TaskKind.REPAIR,
            Regex("()welcome (.+) home") to TaskKind.WELCOME,
            Regex("fill (\\d+)( truck)? orders") to TaskKind.ORDER,
            Regex("sell (\\d+) items at the market()") to TaskKind.SELL,
        )
    }
}

/** The main quests. They start at their level and stay open until they are finished. */
class Quests internal constructor(
    private val content: GameContent,
    private val state: GameState,
    private val account: Account,
    private val land: Land,
    private val farmhands: Farmhands,
) {
    /** Starts every quest the player has reached. */
    internal fun update() {
        for (quest in content.quests.values) {
            if (quest.level <= state.level && quest.level !in state.quests) {
                state.quests[quest.level] = GameState.QuestProgress(MutableList(quest.tasks.size) { 0 })
            }
        }
    }

    /** Levels of the quests that are not finished and paid yet, oldest first. */
    fun open(): List<Int> = state.quests.filter { !it.value.claimed }.keys.sorted()

    fun progress(level: Int, taskIndex: Int): Int {
        val task = content.quests.getValue(level).tasks[taskIndex]
        val done = when (task.kind) {
            // It does not matter when these were done.
            TaskKind.OPEN -> if (task.target in state.areas) 1 else 0
            TaskKind.REPAIR -> if (land.step(task.target) >= AreaStep.REPAIRED) 1 else 0
            TaskKind.BUILD -> if (state.breedingBarn) 1 else 0
            TaskKind.WELCOME -> if (farmhands.isHome(task.target)) 1 else 0
            else -> state.quests.getValue(level).counts[taskIndex]
        }
        return minOf(done, task.amount)
    }

    fun isFinished(level: Int): Boolean {
        val quest = content.quests.getValue(level)
        return level in state.quests && quest.tasks.indices.all { progress(level, it) >= quest.tasks[it].amount }
    }

    fun rewardCoins(level: Int): Int = content.economy.questCoinsPerLevel * level

    fun rewardXp(level: Int): Int = (content.xpForNextLevel(level) * content.economy.questXpPercent + 99) / 100

    /** Pays a finished quest once. The tool waits in the mailbox if the Barn is full. */
    fun claim(level: Int): Boolean {
        val progress = state.quests[level] ?: return false
        if (progress.claimed || !isFinished(level)) return false
        progress.claimed = true
        account.addCoins(rewardCoins(level))
        account.addTool(sure = true)
        account.addXp(rewardXp(level))
        account.changed()
        return true
    }

    /** Counts something the player did, in every open quest that asks for it. */
    internal fun count(kind: TaskKind, target: String, amount: Int, batches: Int = amount) {
        for ((level, progress) in state.quests) {
            if (progress.claimed) continue
            val tasks = content.quests[level]?.tasks ?: continue
            tasks.forEachIndexed { index, task ->
                if (task.kind == kind && (task.target.isEmpty() || task.target == target)) {
                    progress.counts[index] = minOf(task.amount, progress.counts[index] + if (task.batches) batches else amount)
                }
            }
        }
    }
}
