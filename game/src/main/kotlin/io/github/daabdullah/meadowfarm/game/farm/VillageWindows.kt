package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.utils.Align
import io.github.daabdullah.meadowfarm.core.farm.AreaStep
import io.github.daabdullah.meadowfarm.core.farm.Cost
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.GameContent
import io.github.daabdullah.meadowfarm.core.farm.Task
import io.github.daabdullah.meadowfarm.core.farm.TaskKind
import io.github.daabdullah.meadowfarm.core.farm.formatTimeLeft

// The windows for land, fields, quests and farmhands.

private const val FARMHANDS_PAGE = 8

/** Leads through one step after another: pay, clear, repair. */
internal fun FarmUi.buildLand(id: String) = with(windowLayer) {
    val area = game.content.area(id)
    val step = game.land.step(id)
    val (x, y) = frame(area.name, 760f, 430f)
    icon(area.building, x + 160f, y + 230f, 240f, if (step >= AreaStep.REPAIRED) 1f else 0.7f)
    val building = game.content.name(area.building)
    val animals = game.content.animalIn(area.building)
    fun title(text: String) = text(text, x + 310f, y + 334f, 0.76f)
    fun line(text: String) = text(text, x + 310f, y + 296f, 0.58f, 400f, wrap = true, color = UiLayer.SOFT_INK)
    when (step) {
        AreaStep.LOCKED -> title("Opens at level ${area.level}")
        AreaStep.FOR_SALE -> {
            title("Open this land?")
            line("An old $building stands here, hidden behind weeds.")
            coinButton("OPEN", area.cost, x + 400f, y + 40f, 300f, 74f) { payOrAsk(Cost(area.cost)) { game.land.buy(id, it) } }
        }
        AreaStep.OVERGROWN -> {
            title("Clear the land")
            line("${game.land.clearer} will clear it in ${formatTimeLeft(area.obstacles.sumOf { it.seconds } * 1000L)} and keep the wood and nails for the repair.")
            button("CLEAR", x + 400f, y + 40f, 300f, 74f) { actions.act { game.land.startClearing(id) } }
        }
        AreaStep.CLEARING -> {
            val timer = FarmTimer.Area(id)
            title("${game.land.clearer} is working")
            line("${game.land.cleared(id)} of ${area.obstacles.size} cleared. Ready in ${formatTimeLeft(game.millisLeft(timer))}.")
            gemButton(timer, x + 510f, y + 40f, Window.Land(id))
            button("WAIT", x + 310f, y + 40f, 180f, 64f, style = "ui_red") { open(null) }
        }
        AreaStep.CLEARED -> {
            val cost = game.land.repairCost(id)
            title("Repair the ${area.repairs}")
            needs(cost.items, x + 356f, y + 250f, step = 120f, size = 72f)
            button("REPAIR", x + 400f, y + 40f, 300f, 74f) {
                payOrAsk(cost) { gems ->
                    game.land.repair(id, gems).also { if (it) open(if (animals != null) Window.Animals(animals.id) else Window.WorkshopWindow(area.building)) }
                }
            }
        }
        AreaStep.REPAIRED, AreaStep.COMPLETE -> title("$building is ready")
    }
}

internal fun FarmUi.buildNewField() = with(windowLayer) {
    val cost = game.fieldCost()
    val (x, y) = frame("New field", 600f, 320f)
    icon("soil_wild", x + 130f, y + 190f, 170f)
    text("Add a field here?", x + 240f, y + 222f, 0.72f)
    text("You have ${game.state.plots.size} of ${game.fieldLimit()} fields.", x + 240f, y + 182f, 0.56f, color = UiLayer.SOFT_INK)
    coinButton("BUY", cost.coins, x + 160f, y + 40f, 280f, 72f) {
        payOrAsk(cost, back = null) { gems -> game.buyField(gems).also { if (it) open(null) } }
    }
}

internal fun FarmUi.buildQuest(level: Int?) = with(windowLayer) {
    val w = 860f
    val h = 540f
    val quests = game.quests
    val (x, y) = frame("Main quest", w, h)
    val open = quests.open()
    if (level == null || level !in open) {
        val next = open.lastOrNull()
        icon("icon_trophy", x + w / 2f, y + 320f, 130f)
        val coming = game.content.quests.keys.firstOrNull { it > game.state.level }
        val text = when {
            next != null -> "Well done!"
            coming != null -> "All quests are finished. The next one starts at level $coming."
            else -> "All quests are finished. More are coming with new parts of the village."
        }
        text(text, x + 60f, y + 210f, 0.68f, w - 120f, Align.center, wrap = true)
        if (next != null) button("NEXT QUEST", x + w / 2f - 150f, y + 60f, 300f, 70f) { open(Window.Quests(next)) }
        return@with
    }
    val quest = game.content.quests.getValue(level)
    text("Level $level", x, y + h - 74f, 0.7f, w, Align.center)
    val at = open.indexOf(level)
    if (open.size > 1) {
        button("<", x - 84f, y + h / 2f - 45f, 72f, 90f, at > 0) { open(Window.Quests(open[at - 1])) }
        button(">", x + w + 12f, y + h / 2f - 45f, 72f, 90f, at < open.size - 1) { open(Window.Quests(open[at + 1])) }
    }
    quest.tasks.forEachIndexed { index, task ->
        val rowY = y + h - 196f - index * 104f
        val done = quests.progress(level, index)
        val ready = done >= task.amount
        box(if (ready) "ui_card_gold" else "ui_card", x + 28f, rowY, w - 56f, 96f)
        text(task.text, x + 56f, rowY + 66f, 0.66f)
        box("ui_bar", x + 54f, rowY + 14f, 420f, 32f)
        if (done > 0) box("ui_fill", x + 56f, rowY + 16f, maxOf(28f, 416f * done / task.amount), 28f)
        text("$done / ${task.amount}", x + 54f, rowY + 30f, 0.5f, 420f, Align.center, outlined = true)
        if (ready) text("Done!", x + w - 220f, rowY + 48f, 0.72f, 170f, Align.center)
        else button("SHOW ME", x + w - 220f, rowY + 17f, 170f, 62f) { actions.showMe(task) }
    }
    icon("icon_coin", x + 70f, y + 66f, 46f)
    text("+${quests.rewardCoins(level)}", x + 98f, y + 66f, 0.66f)
    icon("icon_hammer", x + 226f, y + 66f, 50f)
    text("+1 tool", x + 256f, y + 66f, 0.62f)
    text("+${quests.rewardXp(level)} XP", x + 390f, y + 66f, 0.62f)
    button("COLLECT", x + w - 290f, y + 32f, 240f, 70f, quests.isFinished(level)) { actions.act { quests.claim(level) } }
}

/** All forty, in the order in which they come home. */
internal fun FarmUi.buildFarmhands() = with(windowLayer) {
    val w = 1010f
    val h = 600f
    val all = game.content.farmhands
    val home = game.state.farmhands
    val pages = (all.size + FARMHANDS_PAGE - 1) / FARMHANDS_PAGE
    page = page.coerceIn(0, pages - 1)
    val (x, y) = frame("Farmhands", w, h)
    pager(x, y, w, h, pages)
    text("$home of ${all.size} lanterns are lit", x, y + h - 66f, 0.6f, w, Align.center, UiLayer.SOFT_INK)
    all.drop(page * FARMHANDS_PAGE).take(FARMHANDS_PAGE).forEachIndexed { index, farmhand ->
        val cardX = x + 28f + index % 2 * 480f
        val cardY = y + h - 200f - index / 2 * 118f
        val isHome = farmhand.number <= home
        val isNext = farmhand.number == home + 1
        box(if (isHome) "ui_card_gold" else "ui_card", cardX, cardY, 472f, 110f)
        icon("icon_lantern", cardX + 46f, cardY + 56f, 82f, if (isHome) 1f else 0.4f)
        text(farmhand.name, cardX + 92f, cardY + 84f, 0.68f)
        text(farmhand.job, cardX + 92f, cardY + 54f, 0.52f, color = UiLayer.SOFT_INK)
        when {
            isHome -> {
                text("Home", cardX + 330f, cardY + 84f, 0.62f, 120f, Align.right)
                text(farmhand.note, cardX + 92f, cardY + 24f, 0.4f, color = UiLayer.SOFT_INK)
            }
            isNext && game.farmhands.canHire() -> {
                coinButton("HIRE", farmhand.cost, cardX + 258f, cardY + 24f, 200f, 64f) { payOrAsk(Cost(farmhand.cost)) { game.farmhands.hire(it) } }
            }
            else -> {
                text("Level ${farmhand.level}", cardX + 330f, cardY + 70f, 0.6f, 120f, Align.right)
                if (isNext) text("Comes next", cardX + 300f, cardY + 38f, 0.46f, 150f, Align.right, UiLayer.SOFT_INK)
            }
        }
    }
}

/** Where a task can be done: a building of the map, or null for the fields. */
internal fun buildingFor(task: Task, content: GameContent): String? = when (task.kind) {
    TaskKind.HARVEST, TaskKind.PLANT -> null
    TaskKind.COLLECT -> content.homeOf(content.animals.values.first { it.product == task.target }.id)
    TaskKind.BUY -> content.homeOf(task.target)
    TaskKind.BUILD, TaskKind.BREED -> content.breeding.building
    TaskKind.MAKE -> content.recipe(task.target).workshop
    TaskKind.OPEN, TaskKind.REPAIR -> content.area(task.target).building
    TaskKind.WELCOME -> "banyan_tree"
    TaskKind.ORDER -> "order_board"
    TaskKind.SELL -> "market"
}
