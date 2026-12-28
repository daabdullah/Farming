package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.farm.FarmGame
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.Recipe
import io.github.daabdullah.meadowfarm.core.farm.formatTimeLeft
import java.util.Locale

/** What a finger does to a field plot. */
sealed interface Tool {
    data object Plow : Tool
    data class Seed(val crop: String) : Tool
    data object Water : Tool
    data object Harvest : Tool
}

/** The windows that can be open. Only one is open at a time. */
sealed interface Window {
    data class WorkshopWindow(val id: String) : Window
    data object Market : Window
    data class Timer(val timer: FarmTimer) : Window

    /** Asks before Gems are spent. */
    data class ConfirmGems(val timer: FarmTimer, val back: Window?) : Window
    data class LevelUp(val level: Int, val gems: Int, val from: Int) : Window
    data class Message(val text: String) : Window
    data object Menu : Window
}

/** The bar at the top, the tools at the bottom and all windows. */
class FarmUi(private val game: FarmGame, images: FarmImages, private val actions: Actions) {
    interface Actions {
        fun craft(recipe: Recipe)
        fun collect(workshopId: String)
        fun sell(itemId: String, amount: Int)
        fun finishNow(timer: FarmTimer)
        fun openSpeedTest()
    }

    private val viewport = ExtendViewport(1280f, 720f)
    private val bars = UiLayer(images)
    private val windowLayer = UiLayer(images)
    private val touch = Vector2()
    private var left = 0f
    val width get() = viewport.worldWidth
    val height get() = viewport.worldHeight
    private var right = 1280f
    private var top = 720f
    private var bottom = 0f
    private var shownSecond = -1L

    /** The first seed in the toolbar and the page of the market. */
    private var firstSeed = 0
    private var marketPage = 0

    var tool: Tool? = null
        private set

    /** True from pressing a tool until the finger is lifted. */
    var pressingTool = false
        private set
    private var toolWasSelected = false

    var window: Window? = null
        private set

    fun open(next: Window?) {
        if (next == Window.Market && window != Window.Market) marketPage = 0
        // The newest seeds come into view.
        if (next is Window.LevelUp) firstSeed = game.content.crops.size
        window = next
        refresh()
    }

    fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        // Keep buttons away from camera cut-outs and rounded corners.
        val unitsPerPixel = viewport.worldWidth / width
        left = Gdx.graphics.safeInsetLeft * unitsPerPixel + 14f
        right = viewport.worldWidth - Gdx.graphics.safeInsetRight * unitsPerPixel - 14f
        top = viewport.worldHeight - Gdx.graphics.safeInsetTop * unitsPerPixel - 10f
        bottom = Gdx.graphics.safeInsetBottom * unitsPerPixel + 10f
        refresh()
    }

    /** Rebuilds everything. Call after each action. */
    fun refresh() {
        buildBars()
        buildWindow()
    }

    /** Updates countdowns once a second and closes timer windows that have run out. */
    fun tick() {
        val current = window ?: return
        val timer = when (current) {
            is Window.Timer -> current.timer
            is Window.ConfirmGems -> current.timer
            is Window.WorkshopWindow -> FarmTimer.Workshop(current.id)
            else -> return
        }
        val second = (game.millisLeft(timer) + 999) / 1000
        if (second == shownSecond) return
        shownSecond = second
        if (second == 0L && current is Window.Timer) open(null)
        else if (second == 0L && current is Window.ConfirmGems) open(current.back)
        else buildWindow()
    }

    // Called every frame: do not create objects here. The batch must already have begun.
    fun draw(batch: Batch) {
        batch.setColor(1f, 1f, 1f, 1f)
        bars.draw(batch)
        if (window != null) windowLayer.draw(batch)
    }

    fun useCamera(batch: Batch) {
        batch.projectionMatrix = viewport.camera.combined
    }

    /** Returns true if the touch was used, so the farm must not react. */
    fun touchDown(screenX: Int, screenY: Int): Boolean {
        viewport.unproject(touch.set(screenX.toFloat(), screenY.toFloat()))
        if (window != null) {
            windowLayer.touch(touch.x, touch.y)
            return true
        }
        return bars.touch(touch.x, touch.y)
    }

    /** Tapping the chosen tool a second time puts it away. */
    fun touchUp(screenX: Int, screenY: Int) {
        if (!pressingTool) return
        pressingTool = false
        viewport.unproject(touch.set(screenX.toFloat(), screenY.toFloat()))
        if (toolWasSelected && touch.y < bottom + TOOLBAR_HEIGHT) {
            tool = null
            buildBars()
        }
    }

    private fun press(next: Tool) {
        toolWasSelected = tool == next
        tool = next
        pressingTool = true
        buildBars()
    }

    // Bars

    private fun buildBars() = with(bars) {
        clear()
        val state = game.state

        // Level and XP
        val barY = top - 62f
        box("ui_glass", left + 50f, barY, 312f, 54f)
        val atTop = state.level >= game.content.maxLevel
        val needed = if (atTop) 0 else game.content.xpForNextLevel(state.level)
        val share = if (atTop) 1f else (state.xp.toFloat() / needed).coerceIn(0f, 1f)
        box("ui_bar", left + 88f, barY + 10f, 262f, 34f)
        if (share > 0f) box("ui_fill", left + 90f, barY + 12f, maxOf(30f, 258f * share), 30f)
        val xpText = if (atTop) "MAX" else "XP ${number(state.xp)} / ${number(needed)}"
        text(xpText, left + 112f, barY + 27f, 0.6f, 232f, Align.center, outlined = true)
        icon("ui_badge", left + 52f, top - 40f, 116f)
        text(state.level.toString(), left + 8f, top - 40f, 1.05f, 88f, Align.center, outlined = true)

        // Coins and Gems
        val center = (left + 350f + right - 170f) / 2f
        amount("icon_coin", number(state.coins), center - 215f, 215f)
        amount("icon_gem", number(state.gems), center + 35f, 175f)

        // Storage and menu
        squareButton("icon_storage", 50f, right - 144f) { open(Window.Market) }
        squareButton("ui_gear", 46f, right - 68f) { open(Window.Menu) }

        // Tools. Arrows beside the seeds show the others when there are many.
        val seeds = game.openCrops()
        firstSeed = firstSeed.coerceIn(0, maxOf(0, seeds.size - SEEDS_SHOWN))
        val lastSeed = minOf(seeds.size, firstSeed + SEEDS_SHOWN)
        val arrows = seeds.size > SEEDS_SHOWN
        val tools = listOf(Tool.Plow to "icon_plow") +
            seeds.subList(firstSeed, lastSeed).map { Tool.Seed(it.id) to "icon_${it.id}" } +
            listOf(Tool.Water to "icon_water", Tool.Harvest to "icon_harvest")
        val width = tools.size * (SLOT + 8f) + 20f + if (arrows) 2 * ARROW else 0f
        val start = (viewport.worldWidth - width) / 2f
        box("ui_glass", start, bottom, width, TOOLBAR_HEIGHT)
        tools.forEachIndexed { index, (option, icon) ->
            var x = start + 14f + index * (SLOT + 8f)
            if (arrows && index > 0) x += ARROW
            if (arrows && index > SEEDS_SHOWN) x += ARROW
            box(if (option == tool) "ui_slot_on" else "ui_slot", x, bottom + 12f, SLOT, SLOT)
            icon(icon, x + SLOT / 2f, bottom + 12f + SLOT * 0.62f, 60f)
            val label = when (option) {
                Tool.Plow -> "Plow"
                is Tool.Seed -> game.content.crop(option.crop).seedCost.toString()
                Tool.Water -> "Water"
                Tool.Harvest -> "Harvest"
            }
            if (option is Tool.Seed) {
                icon("icon_coin", x + SLOT / 2f - 13f, bottom + 27f, 22f)
                text(label, x + SLOT / 2f + 2f, bottom + 27f, 0.52f)
            } else {
                text(label, x, bottom + 27f, 0.46f, SLOT, Align.center)
            }
            touchArea(x, bottom, SLOT + 8f, TOOLBAR_HEIGHT) { press(option) }
        }
        if (arrows) {
            seedArrow("<", start + 14f + SLOT + 8f, firstSeed > 0, -SEEDS_SHOWN)
            seedArrow(">", start + 14f + (SEEDS_SHOWN + 1) * (SLOT + 8f) + ARROW, lastSeed < seeds.size, SEEDS_SHOWN)
        }
    }

    private fun UiLayer.seedArrow(label: String, x: Float, enabled: Boolean, move: Int) {
        button(label, x, bottom + 12f, ARROW - 8f, SLOT, enabled) {
            firstSeed += move
            buildBars()
        }
        // A finger that misses the arrow must not plow the field behind it.
        if (!enabled) touchArea(x, bottom, ARROW, TOOLBAR_HEIGHT) {}
    }

    private fun UiLayer.amount(icon: String, value: String, x: Float, width: Float) {
        box("ui_glass", x + 6f, top - 62f, width - 6f, 54f)
        icon(icon, x + 36f, top - 35f, 58f)
        text(value, x + 66f, top - 35f, 0.85f, width - 82f, Align.center, outlined = true)
    }

    private fun UiLayer.squareButton(icon: String, size: Float, x: Float, action: () -> Unit) {
        box("ui_glass", x, top - 70f, 68f, 68f)
        icon(icon, x + 34f, top - 36f, size)
        touchArea(x - 4f, top - 74f, 76f, 80f, action)
    }

    // Windows

    private fun buildWindow() {
        windowLayer.clear()
        if (window != null) windowLayer.shade(viewport.worldWidth, viewport.worldHeight)
        when (val current = window) {
            null -> Unit
            is Window.WorkshopWindow -> buildWorkshop(current.id)
            Window.Market -> buildMarket()
            is Window.Timer -> buildTimer(current.timer)
            is Window.ConfirmGems -> buildConfirm(current)
            is Window.LevelUp -> buildLevelUp(current)
            is Window.Message -> buildMessage(current.text)
            Window.Menu -> buildMenu()
        }
    }

    /** Draws the frame and returns its left and bottom edge. */
    private fun UiLayer.frame(title: String, w: Float, h: Float, closable: Boolean = true): Pair<Float, Float> {
        val x = (viewport.worldWidth - w) / 2f
        val y = (viewport.worldHeight - h) / 2f
        if (closable) touchArea(0f, 0f, viewport.worldWidth, viewport.worldHeight) { open(null) }
        touchArea(x, y, w, h) {}
        box("ui_paper", x, y, w, h)
        box("ui_title", x + w / 2f - 170f, y + h - 38f, 340f, 64f)
        text(title, x, y + h - 5f, 0.95f, w, Align.center, outlined = true)
        if (closable) button("X", x + w - 46f, y + h - 44f, 58f, 58f, style = "ui_red") { open(null) }
        return x to y
    }

    private fun buildWorkshop(id: String) = with(windowLayer) {
        val workshop = game.content.workshop(id)
        val recipes = game.content.recipes.values.filter { it.workshop == id }
        val w = 800f
        val h = 250f + recipes.size * 104f
        val (x, y) = frame(workshop.name, w, h)

        recipes.forEachIndexed { index, recipe ->
            val rowY = y + h - 152f - index * 104f
            box("ui_card", x + 28f, rowY, w - 56f, 96f)
            icon("icon_${recipe.id}", x + 78f, rowY + 48f, 68f)
            val amount = if (recipe.amount > 1) " x${recipe.amount}" else ""
            text(game.content.item(recipe.id).name + amount, x + 124f, rowY + 66f, 0.68f)
            text(formatTimeLeft(recipe.seconds * 1000L), x + 124f, rowY + 30f, 0.52f, color = UiLayer.SOFT_INK)
            var partX = x + 370f
            for ((item, needed) in recipe.ingredients) {
                val owned = game.count(item)
                icon("icon_$item", partX, rowY + 60f, 48f)
                text("$owned/$needed", partX - 50f, rowY + 22f, 0.54f, 100f, Align.center, if (owned < needed) UiLayer.WARNING else UiLayer.INK)
                partX += 96f
            }
            button("MAKE", x + w - 188f, rowY + 18f, 142f, 60f, enabled = game.canCraft(recipe.id)) { actions.craft(recipe) }
        }

        // The queue, first job on the left
        val jobs = game.jobs(id)
        val active = jobs.indexOfFirst { !game.isDone(it) }
        val done = jobs.count { game.isDone(it) }
        for (slot in 0 until workshop.queueSlots) {
            val slotX = x + 34f + slot * 100f
            box(if (slot == active) "ui_slot_on" else "ui_slot", slotX, y + 28f, 92f, 92f)
            val job = jobs.getOrNull(slot)
            if (job != null) {
                icon("icon_${job.recipe}", slotX + 46f, y + 80f, 54f)
                val label = if (game.isDone(job)) "Ready" else if (slot == active) "" else "Waiting"
                text(label, slotX, y + 42f, 0.44f, 92f, Align.center)
            }
        }
        if (active >= 0) {
            val timer = FarmTimer.Workshop(id)
            text(formatTimeLeft(game.millisLeft(timer)), x + 34f + active * 100f, y + 42f, 0.44f, 92f, Align.center)
            gemButton(timer, x + w - 236f, y + 36f, Window.WorkshopWindow(id))
        }
        if (done > 0) button("COLLECT", x + w - 416f, y + 36f, 164f, 64f) { actions.collect(id) }
        else if (jobs.isEmpty()) text("Nothing is being made.", x + 350f, y + 72f, 0.58f, color = UiLayer.SOFT_INK)
    }

    /** Shows the cost and leads to the question, never straight to spending. */
    private fun UiLayer.gemButton(timer: FarmTimer, x: Float, y: Float, back: Window?) {
        button("", x, y, 190f, 64f) { open(Window.ConfirmGems(timer, back)) }
        text("Finish", x + 16f, y + 32f, 0.68f, outlined = true)
        icon("icon_gem", x + 118f, y + 32f, 38f)
        text(game.gemCost(timer).toString(), x + 142f, y + 32f, 0.75f, outlined = true)
    }

    private fun buildMarket() = with(windowLayer) {
        val all = game.marketItems()
        val pages = (all.size + MARKET_PAGE - 1) / MARKET_PAGE
        marketPage = marketPage.coerceIn(0, pages - 1)
        val items = all.drop(marketPage * MARKET_PAGE).take(MARKET_PAGE)
        val rows = 2
        val w = 1010f
        val h = 100f + rows * 206f
        val (x, y) = frame("Market stall", w, h)
        if (pages > 1) {
            button("<", x - 84f, y + h / 2f - 45f, 72f, 90f, marketPage > 0) { turnMarket(-1) }
            button(">", x + w + 12f, y + h / 2f - 45f, 72f, 90f, marketPage < pages - 1) { turnMarket(1) }
            text("${marketPage + 1} / $pages", x, y + 32f, 0.56f, w, Align.center, UiLayer.SOFT_INK)
        }
        items.forEachIndexed { index, item ->
            val cardX = x + 28f + index % 3 * 320f
            val cardY = y + h - 252f - index / 3 * 206f
            val owned = game.count(item.id)
            box("ui_card", cardX, cardY, 312f, 198f)
            icon("icon_${item.id}", cardX + 56f, cardY + 138f, 78f)
            text(item.name, cardX + 108f, cardY + 162f, 0.62f)
            text("You have $owned", cardX + 108f, cardY + 128f, 0.52f, color = UiLayer.SOFT_INK)
            icon("icon_coin", cardX + 120f, cardY + 96f, 28f)
            text("${item.sellPrice} each", cardX + 140f, cardY + 96f, 0.52f)
            button("SELL 1", cardX + 14f, cardY + 14f, 138f, 58f, owned > 0) { actions.sell(item.id, 1) }
            button("SELL ALL", cardX + 160f, cardY + 14f, 138f, 58f, owned > 0) { actions.sell(item.id, owned) }
        }
    }

    private fun turnMarket(by: Int) {
        marketPage += by
        buildWindow()
    }

    private fun buildTimer(timer: FarmTimer) = with(windowLayer) {
        val (x, y) = frame(nameOf(timer), 520f, 270f)
        icon(iconOf(timer), x + 96f, y + 158f, 96f)
        text("Ready in", x + 170f, y + 184f, 0.6f, color = UiLayer.SOFT_INK)
        text(formatTimeLeft(game.millisLeft(timer)), x + 170f, y + 140f, 0.95f)
        button("WAIT", x + 50f, y + 34f, 190f, 64f, style = "ui_red") { open(null) }
        gemButton(timer, x + 280f, y + 34f, null)
    }

    private fun buildConfirm(confirm: Window.ConfirmGems) = with(windowLayer) {
        val cost = game.gemCost(confirm.timer)
        val gems = game.state.gems
        val enough = gems >= cost
        val (x, y) = frame("Finish now?", 580f, 310f, closable = false)
        icon("icon_gem", x + 92f, y + 188f, 92f)
        text("Spend $cost ${plural(cost)} to finish", x + 160f, y + 222f, 0.68f)
        text("${nameOf(confirm.timer)} right now?", x + 160f, y + 186f, 0.68f)
        text(
            if (enough) "You have $gems ${plural(gems)}." else "You only have $gems ${plural(gems)}.",
            x + 160f, y + 146f, 0.56f, color = if (enough) UiLayer.SOFT_INK else UiLayer.WARNING,
        )
        button("NO", x + 50f, y + 36f, 220f, 68f, style = "ui_red") { open(confirm.back) }
        button("YES", x + 310f, y + 36f, 220f, 68f, enough) { actions.finishNow(confirm.timer) }
    }

    private fun buildLevelUp(levelUp: Window.LevelUp) = with(windowLayer) {
        // Picture and name of everything that opened
        val levels = levelUp.from + 1..levelUp.level
        val opened = game.content.workshops.values.filter { it.level in levels }.map { Triple(it.id, it.name, 122f) } +
            levels.flatMap { game.content.newCrops(it) }.map { Triple("icon_${it.id}", game.content.item(it.id).name, 100f) }
        val w = 700f
        val h = 380f
        val x = (viewport.worldWidth - w) / 2f
        val y = (viewport.worldHeight - h) / 2f - 50f
        val center = x + w / 2f

        icon("ui_rays", center, y + h + 60f, 640f)
        box("ui_paper", x, y, w, h)
        icon("ui_star", center, y + h + 98f, 250f)
        text(levelUp.level.toString(), center - 60f, y + h + 96f, 1.35f, 120f, Align.center, outlined = true)
        icon("ui_ribbon", center, y + h - 16f, 620f)
        text("LEVEL UP!", x, y + h - 6f, 1.55f, w, Align.center, outlined = true)
        for ((image, place) in PARTY) icon(image, center + place[0], y + h + place[1], place[2])
        text("You reached level ${levelUp.level}! Your rewards:", x, y + h - 108f, 0.68f, w, Align.center)

        // One card for the Gems and one for each new building or crop
        val step = CARD_WIDTH + 18f
        var cardX = center - (step * (opened.size + 1) - 18f) / 2f
        val cardY = y + 62f
        box("ui_card_violet", cardX, cardY, CARD_WIDTH, CARD_HEIGHT)
        icon("icon_gem", cardX + CARD_WIDTH / 2f, cardY + 108f, 92f)
        text("+${levelUp.gems} ${plural(levelUp.gems)}", cardX, cardY + 28f, 0.74f, CARD_WIDTH, Align.center)
        for ((image, name, size) in opened) {
            cardX += step
            box("ui_card_gold", cardX, cardY, CARD_WIDTH, CARD_HEIGHT)
            icon(image, cardX + CARD_WIDTH / 2f, cardY + 108f, size)
            text(name, cardX, cardY + 28f, 0.74f, CARD_WIDTH, Align.center)
            icon("ui_new", cardX + 30f, cardY + CARD_HEIGHT - 14f, 76f)
            text("NEW!", cardX - 8f, cardY + CARD_HEIGHT - 14f, 0.5f, 70f, Align.center, outlined = true)
        }
        button("CLAIM", center - 135f, y - 30f, 270f, 78f) { open(null) }
    }

    private fun buildMessage(message: String) = with(windowLayer) {
        val (x, y) = frame("Message", 640f, 300f, closable = false)
        text(message, x + 50f, y + 206f, 0.64f, 540f, Align.center, wrap = true)
        button("OK", x + 210f, y + 32f, 220f, 66f) { open(null) }
    }

    private fun buildMenu() = with(windowLayer) {
        val (x, y) = frame("Menu", 460f, 280f)
        button("SPEED TEST", x + 80f, y + 134f, 300f, 70f) { actions.openSpeedTest() }
        button("BACK TO FARM", x + 80f, y + 44f, 300f, 70f) { open(null) }
    }

    private fun nameOf(timer: FarmTimer): String = when (timer) {
        is FarmTimer.Plot -> game.state.plots[timer.index].crop?.let { game.content.item(it).name } ?: ""
        is FarmTimer.Animal -> game.content.item(game.content.animal(game.state.animals[timer.index].type).product).name
        is FarmTimer.Workshop -> activeRecipe(timer)?.let { game.content.item(it).name } ?: ""
    }

    private fun iconOf(timer: FarmTimer): String = when (timer) {
        is FarmTimer.Plot -> "icon_${game.state.plots[timer.index].crop}"
        is FarmTimer.Animal -> "icon_${game.content.animal(game.state.animals[timer.index].type).product}"
        is FarmTimer.Workshop -> "icon_${activeRecipe(timer)}"
    }

    private fun activeRecipe(timer: FarmTimer.Workshop) = game.jobs(timer.id).firstOrNull { !game.isDone(it) }?.recipe

    private fun plural(gems: Int) = if (gems == 1) "Gem" else "Gems"

    private fun number(value: Int) = String.format(Locale.US, "%,d", value)

    private companion object {
        const val SLOT = 88f
        const val TOOLBAR_HEIGHT = 112f
        const val SEEDS_SHOWN = 6
        const val ARROW = 52f
        const val MARKET_PAGE = 6
        const val CARD_WIDTH = 178f
        const val CARD_HEIGHT = 180f

        /** Confetti around the ribbon: distance from its middle, and size. */
        val PARTY = listOf(
            "sparkle" to floatArrayOf(-150f, 128f, 30f), "sparkle" to floatArrayOf(168f, 98f, 36f),
            "sparkle" to floatArrayOf(-262f, 22f, 26f), "sparkle" to floatArrayOf(248f, 30f, 24f),
            "confetti_a" to floatArrayOf(-236f, 92f, 32f), "confetti_b" to floatArrayOf(-318f, 60f, 34f),
            "confetti_c" to floatArrayOf(-190f, 150f, 28f), "confetti_d" to floatArrayOf(-370f, -30f, 30f),
            "confetti_d" to floatArrayOf(228f, 128f, 32f), "confetti_a" to floatArrayOf(312f, 78f, 30f),
            "confetti_b" to floatArrayOf(374f, 6f, 32f), "confetti_c" to floatArrayOf(286f, 142f, 28f),
        )
    }
}
