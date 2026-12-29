package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.farm.Cost
import io.github.daabdullah.meadowfarm.core.farm.FarmGame
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.LevelUp
import io.github.daabdullah.meadowfarm.core.farm.Task
import io.github.daabdullah.meadowfarm.core.farm.Unlock
import io.github.daabdullah.meadowfarm.core.farm.UnlockKind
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

    /** The farm gate, or the shelves of the stall. */
    data class Market(val stall: Boolean) : Window

    /** Choosing goods for one shelf. */
    data class FillShelf(val shelf: Int, val item: String? = null, val amount: Int = 0) : Window
    data class Storage(val tab: StorageTab) : Window
    data object Orders : Window

    /** One main quest, by level, or an empty page if there is none. */
    data class Quests(val level: Int?) : Window
    data object Farmhands : Window
    data class Land(val area: String) : Window
    data object NewField : Window

    /** The animals of one type and where to buy more. */
    data class Animals(val type: String) : Window
    data class AnimalCard(val index: Int) : Window

    /** Two breeds of one type are chosen as parents. */
    data class Breeding(val type: String = "chicken", val first: String? = null, val second: String? = null) : Window
    data object Pasture : Window
    data class Collection(val type: String) : Window
    data class Timer(val timer: FarmTimer) : Window

    /** Asks before Gems are spent. */
    data class ConfirmGems(val timer: FarmTimer, val back: Window?, val sure: Boolean = false) : Window

    /** Asks before Gems replace what is missing for [cost]. */
    class PayWithGems(val cost: Cost, val back: Window?, val sure: Boolean = false, val pay: (gemsAgreed: Int) -> Boolean) : Window

    /** Card 0 shows the reward, the others show what is new. */
    data class LevelUp(val reward: io.github.daabdullah.meadowfarm.core.farm.LevelUp, val card: Int = 0) : Window
    data class Message(val text: String) : Window
    data object Menu : Window
}

enum class StorageTab { SILO, BARN, MAIL }

/** The bar at the top, the tools at the bottom and all windows. */
class FarmUi(internal val game: FarmGame, internal val images: FarmImages, internal val actions: Actions) {
    interface Actions {
        /** Runs a change of the game. If it worked, the farm is saved and everything is drawn again. */
        fun act(change: () -> Boolean): Boolean
        fun collect(workshopId: String)

        /** Closes the window and moves the view to where the task can be done. */
        fun showMe(task: Task)
        fun openSpeedTest()
    }

    private val viewport = ExtendViewport(1280f, 720f)
    private val bars = UiLayer(images)
    internal val windowLayer = UiLayer(images)
    private val toastLayer = UiLayer(images)

    /** The Coins have their own layer, because they count up. */
    private val coinLayer = UiLayer(images)
    private var shownCoins = -1
    private var coinsFrom = 0
    private var coinsTo = -1
    private var coinTime = 1f

    /** An item on its way to the storage button. */
    private class Flight {
        var image: FarmImage? = null
        var x = 0f
        var y = 0f
        var time = 1f
    }

    private val flights = Array(24) { Flight() }
    private var nextFlight = 0
    private var storageJump = 0f
    private val storageIcon = images["icon_storage"]
    private val toasts = ArrayDeque<String>()
    private var toastText = ""
    private var toastLeft = 0f
    private val levelUps = ArrayDeque<LevelUp>()
    private val touch = Vector2()
    private var left = 0f
    val width get() = viewport.worldWidth
    val height get() = viewport.worldHeight
    private var right = 1280f
    private var top = 720f
    private var bottom = 0f
    private var shownSecond = -1L
    private var coinX = 0f

    /** The first seed in the toolbar and the page of the open window. */
    private var firstSeed = 0
    internal var page = 0

    var tool: Tool? = null
        private set

    /** True from pressing a tool until the finger is lifted. */
    var pressingTool = false
        private set
    private var toolWasSelected = false

    var window: Window? = null
        private set

    /** Shows the reward now, or after the level-ups that are already on the screen. */
    fun levelUp(reward: LevelUp) {
        if (window is Window.LevelUp) levelUps += reward else open(Window.LevelUp(reward))
    }

    fun open(next: Window?) {
        if (next == null && levelUps.isNotEmpty()) return open(Window.LevelUp(levelUps.removeFirst()))
        if (next == null || window == null || next::class != window!!::class) page = 0
        // The newest seeds come into view.
        if (next is Window.LevelUp) firstSeed = game.content.crops.size
        window = next
        if (toastLeft > 0f) buildToast(toastText)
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

    /** A short line under the top bar, or below an open window. Several lines are shown one after another. */
    fun toast(text: String) {
        if (toasts.size < MOST_TOASTS && text !in toasts) toasts += text
    }

    /** Updates countdowns once a second and closes timer windows that have run out. */
    fun tick(delta: Float) {
        move(minOf(delta, 0.05f))
        if (toastLeft > 0f) {
            toastLeft -= delta
        } else if (toasts.isNotEmpty()) {
            toastText = toasts.removeFirst()
            buildToast(toastText)
            toastLeft = TOAST_SECONDS
        }
        val current = window ?: return
        val timer = when (current) {
            is Window.Timer -> current.timer
            is Window.ConfirmGems -> current.timer
            is Window.WorkshopWindow, is Window.Land, is Window.Market, Window.Orders,
            is Window.Animals, is Window.AnimalCard, is Window.Breeding -> null
            else -> return
        }
        val second = game.state.farmMillis / 1000
        if (second == shownSecond) return
        shownSecond = second
        val over = timer != null && game.millisLeft(timer) == 0L
        if (over && current is Window.Timer) open(null)
        else if (over && current is Window.ConfirmGems) open(current.back)
        else buildWindow()
    }

    private fun buildToast(text: String) = with(toastLayer) {
        clear()
        val w = widthOf(text, 0.62f, outlined = true) + 60f
        val x = (viewport.worldWidth - w) / 2f
        val y = if (window == null) top - 128f else bottom
        box("ui_glass", x, y, w, 48f)
        text(text, x, y + 24f, 0.62f, w, Align.center, outlined = true)
    }

    // Called every frame: do not create objects here. The batch must already have begun.
    fun draw(batch: Batch) {
        batch.setColor(1f, 1f, 1f, 1f)
        bars.draw(batch)
        coinLayer.draw(batch)
        drawFlights(batch)
        if (window != null) windowLayer.draw(batch)
        if (toastLeft > 0f) toastLayer.draw(batch)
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
        coinX = center - 215f
        if (coinsTo < 0) {
            shownCoins = state.coins
            coinsTo = state.coins
        } else if (coinsTo != state.coins) {
            coinsFrom = shownCoins
            coinsTo = state.coins
            coinTime = 0f
        }
        buildCoins()
        amount("icon_gem", number(state.gems), center + 35f, 175f)

        // Storage and menu
        squareButton("icon_storage", 50f, right - 144f) { open(Window.Storage(StorageTab.SILO)) }
        squareButton("ui_gear", 46f, right - 68f) { open(Window.Menu) }

        // Quests at the left, orders and farmhands within reach of the thumb
        val openQuests = game.quests.open()
        val finished = openQuests.firstOrNull { game.quests.isFinished(it) }
        sideButton("icon_trophy", top - 158f, finished != null) { open(Window.Quests(finished ?: openQuests.lastOrNull())) }
        if (state.mailbox.isNotEmpty()) sideButton("icon_letter", top - 238f, true) { open(Window.Storage(StorageTab.MAIL)) }
        val nextFarmhand = game.farmhands.next()
        val canPay = nextFarmhand != null && state.coins >= nextFarmhand.cost
        sideButton("icon_lantern", bottom + 80f, game.farmhands.canHire() && canPay) { open(Window.Farmhands) }
        if (state.orders.isNotEmpty()) {
            sideButton("icon_truck_order", bottom, state.orders.indices.any { game.orders.canFill(it) }) { open(Window.Orders) }
        }

        val baby = state.pairs.indices.any { game.breeding.millisLeft(it) == 0L && game.livestock.hasRoom(state.pairs[it].type) }
        sideButton("chicken_leghorn", top - 158f, baby, x = right - 72f) { open(if (baby) Window.Breeding() else Window.Animals("chicken")) }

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
                is Tool.Seed -> seedLabel(option.crop)
                Tool.Water -> "Water"
                Tool.Harvest -> "Harvest"
            }
            if (option is Tool.Seed && freeSeeds(option.crop) > 0) {
                text(label, x, bottom + 27f, 0.5f, SLOT, Align.center)
            } else if (option is Tool.Seed) {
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

    private fun buildCoins() = with(coinLayer) {
        clear()
        amount("icon_coin", number(shownCoins), coinX, 215f)
    }

    /** Shows an item that flies from a place on the screen to the storage button. */
    fun flyToStorage(icon: String, screenX: Float, screenY: Float) {
        viewport.unproject(touch.set(screenX, screenY))
        val flight = flights[nextFlight]
        nextFlight = (nextFlight + 1) % flights.size
        flight.image = images[icon]
        flight.x = touch.x
        flight.y = touch.y
        flight.time = 0f
    }

    private fun move(delta: Float) {
        storageJump = maxOf(0f, storageJump - delta * 5f)
        for (flight in flights) {
            if (flight.time >= 1f) continue
            flight.time += delta / FLIGHT_SECONDS
            if (flight.time >= 1f) storageJump = 1f
        }
        if (coinTime < 1f) {
            coinTime = minOf(1f, coinTime + delta / COUNT_SECONDS)
            shownCoins = coinsFrom + ((coinsTo - coinsFrom) * coinTime).toInt()
            if (coinTime >= 1f) shownCoins = coinsTo
            buildCoins()
        }
    }

    private fun drawFlights(batch: Batch) {
        val toX = right - 110f
        val toY = top - 36f
        if (storageJump > 0f) storageIcon.drawIcon(batch, toX, toY, 50f + 16f * storageJump)
        for (flight in flights) {
            if (flight.time >= 1f) continue
            // Starts slowly, gets faster and flies in a bow.
            val t = flight.time * flight.time * (1.6f - 0.6f * flight.time)
            val bow = 70f * t * (1f - t) * 4f
            flight.image?.drawIcon(batch, flight.x + (toX - flight.x) * t - bow, flight.y + (toY - flight.y) * t + bow * 0.4f, 58f - 18f * t)
        }
    }

    private fun freeSeeds(crop: String) = game.state.seeds[crop] ?: 0

    private fun seedLabel(crop: String): String {
        val free = freeSeeds(crop)
        return if (free > 0) "$free free" else game.content.crop(crop).seedCost.toString()
    }

    /** A button at the edge. The red mark says that something can be done there. */
    private fun UiLayer.sideButton(icon: String, y: Float, marked: Boolean, x: Float = left, action: () -> Unit) {
        box("ui_glass", x, y, 72f, 72f)
        icon(icon, x + 36f, y + 36f, 54f)
        if (marked) {
            box("ui_red", x + 46f, y + 42f, 40f, 40f)
            text("!", x + 46f, y + 63f, 0.7f, 40f, Align.center, outlined = true)
        }
        touchArea(x - 4f, y - 4f, 92f, 80f, action)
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
            is Window.Market -> if (current.stall) buildStall() else buildGate()
            is Window.FillShelf -> buildFillShelf(current)
            is Window.Storage -> buildStorage(current.tab)
            Window.Orders -> buildOrders()
            is Window.Quests -> buildQuest(current.level)
            Window.Farmhands -> buildFarmhands()
            is Window.Land -> buildLand(current.area)
            Window.NewField -> buildNewField()
            is Window.Animals -> buildAnimals(current.type)
            is Window.AnimalCard -> buildAnimalCard(current.index)
            is Window.Breeding -> buildBreeding(current)
            Window.Pasture -> buildPasture()
            is Window.Collection -> buildCollection(current.type)
            is Window.Timer -> buildTimer(current.timer)
            is Window.ConfirmGems -> buildConfirm(current)
            is Window.PayWithGems -> buildPayWithGems(current)
            is Window.LevelUp -> buildLevelUp(current)
            is Window.Message -> buildMessage(current.text)
            Window.Menu -> buildMenu()
        }
    }

    /** Pays with Coins and items, or asks first if Gems have to replace something. */
    internal fun payOrAsk(cost: Cost, back: Window? = window, pay: (gemsAgreed: Int) -> Boolean) {
        if (game.gemsFor(cost) == 0) actions.act { pay(0) } else open(Window.PayWithGems(cost, back, pay = pay))
    }

    /** Draws the frame and returns its left and bottom edge. */
    internal fun UiLayer.frame(title: String, w: Float, h: Float, closable: Boolean = true): Pair<Float, Float> {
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

    /** Arrows beside the window and the number of the page. [page] has to be in range already. */
    internal fun UiLayer.pager(x: Float, y: Float, w: Float, h: Float, pages: Int) {
        if (pages <= 1) return
        button("<", x - 84f, y + h / 2f - 45f, 72f, 90f, page > 0) { turnPage(-1) }
        button(">", x + w + 12f, y + h / 2f - 45f, 72f, 90f, page < pages - 1) { turnPage(1) }
        text("${page + 1} / $pages", x, y + 24f, 0.5f, w, Align.center, UiLayer.SOFT_INK)
    }

    private fun turnPage(by: Int) {
        page += by
        buildWindow()
    }

    /** Buttons under the title that switch between the parts of a window. */
    internal fun UiLayer.tabs(x: Float, y: Float, tabs: List<Triple<String, Boolean, Window>>) {
        tabs.forEachIndexed { index, (label, chosen, target) ->
            val tabX = x + index * 188f
            box(if (chosen) "ui_card_gold" else "ui_card", tabX, y, 180f, 54f)
            text(label, tabX, y + 27f, 0.62f, 180f, Align.center, if (chosen) UiLayer.INK else UiLayer.SOFT_INK)
            touchArea(tabX, y, 180f, 54f) {
                page = 0
                open(target)
            }
        }
    }

    /** Pictures with "have / need" below them. */
    internal fun UiLayer.needs(items: Map<String, Int>, x: Float, y: Float, step: Float = 96f, size: Float = 48f) {
        items.entries.forEachIndexed { index, (item, needed) ->
            val centerX = x + index * step
            val owned = game.count(item)
            icon("icon_$item", centerX, y, size)
            text("$owned/$needed", centerX - 50f, y - size * 0.8f, 0.54f, 100f, Align.center, if (owned < needed) UiLayer.WARNING else UiLayer.INK)
        }
    }

    /** A green button with a price. The price is red if the player has less. */
    internal fun UiLayer.coinButton(label: String, coins: Int, x: Float, y: Float, w: Float, h: Float, action: () -> Unit) {
        button("", x, y, w, h, action = action)
        val number = number(coins)
        val total = widthOf(label, 0.66f, true) + 44f + widthOf(number, 0.66f, true)
        val start = x + (w - total) / 2f
        text(label, start, y + h / 2f, 0.66f, outlined = true)
        icon("icon_coin", start + widthOf(label, 0.66f, true) + 22f, y + h / 2f, 34f)
        text(number, start + total - widthOf(number, 0.66f, true), y + h / 2f, 0.66f, outlined = true)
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
            needs(recipe.ingredients, x + 370f, rowY + 60f)
            button("MAKE", x + w - 188f, rowY + 18f, 142f, 60f, enabled = game.hasPlaceFor(recipe.id)) {
                payOrAsk(Cost(items = recipe.ingredients)) { game.craft(recipe.id, it) }
            }
        }

        // The queue, first job on the left
        val jobs = game.jobs(id)
        val active = jobs.indexOfFirst { !game.isDone(it) }
        val done = jobs.count { game.isDone(it) }
        for (slot in 0 until maxOf(game.queueSlots(id), jobs.size)) {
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
        else if (jobs.isEmpty()) text("Tap MAKE to start.", x + 450f, y + 72f, 0.58f, color = UiLayer.SOFT_INK)
    }

    /** Shows the cost and leads to the question, never straight to spending. */
    internal fun UiLayer.gemButton(timer: FarmTimer, x: Float, y: Float, back: Window?) {
        button("", x, y, 190f, 64f) { open(Window.ConfirmGems(timer, back)) }
        text("Finish", x + 16f, y + 32f, 0.68f, outlined = true)
        icon("icon_gem", x + 118f, y + 32f, 38f)
        text(game.gemCost(timer).toString(), x + 142f, y + 32f, 0.75f, outlined = true)
    }

    private fun buildTimer(timer: FarmTimer) = with(windowLayer) {
        val (x, y) = frame(nameOf(timer), 520f, 270f)
        icon(iconOf(timer), x + 96f, y + 158f, 96f)
        text("Ready in", x + 170f, y + 184f, 0.6f, color = UiLayer.SOFT_INK)
        text(formatTimeLeft(game.millisLeft(timer)), x + 170f, y + 140f, 0.95f)
        button("WAIT", x + 50f, y + 34f, 190f, 64f, style = "ui_red") { open(null) }
        gemButton(timer, x + 280f, y + 34f, null)
    }

    private fun buildConfirm(confirm: Window.ConfirmGems) {
        val cost = game.gemCost(confirm.timer)
        askForGems("Finish now?", "to finish\n${nameOf(confirm.timer)} right now?", cost, confirm.sure, confirm.back, { open(confirm.copy(sure = true)) }) {
            // The price can only have fallen since it was shown.
            if (actions.act { game.finishNow(confirm.timer) } && window == confirm) open(confirm.back)
        }
    }

    private fun buildPayWithGems(ask: Window.PayWithGems) {
        val cost = game.gemsFor(ask.cost)
        val what = if (ask.cost.coins > game.state.coins) "for the\nmissing Coins?" else "for the\nmissing items?"
        val again = { open(Window.PayWithGems(ask.cost, ask.back, sure = true, pay = ask.pay)) }
        askForGems("Use Gems?", what, cost, ask.sure, ask.back, again) {
            if (actions.act { ask.pay(cost) } && window === ask) open(ask.back)
        }
    }

    /** Always shows the price first. Large amounts need a second yes. */
    private fun askForGems(title: String, reason: String, cost: Int, sure: Boolean, back: Window?, again: () -> Unit, spend: () -> Unit) = with(windowLayer) {
        val gems = game.state.gems
        val enough = gems >= cost
        val second = sure && cost >= SECOND_YES_FROM
        val (x, y) = frame(if (second) "Really?" else title, 580f, 310f, closable = false)
        icon("icon_gem", x + 92f, y + 188f, 92f)
        val lines = "Spend $cost ${plural(cost)} $reason".split("\n")
        text(lines[0], x + 160f, y + 222f, 0.68f)
        text(lines[1], x + 160f, y + 186f, 0.68f)
        text(
            if (enough) "You have $gems ${plural(gems)}." else "You only have $gems ${plural(gems)}.",
            x + 160f, y + 146f, 0.56f, color = if (enough) UiLayer.SOFT_INK else UiLayer.WARNING,
        )
        // The second yes is on the other side, so a double tap cannot spend.
        val yesX = if (second) x + 50f else x + 310f
        button("NO", if (second) x + 310f else x + 50f, y + 36f, 220f, 68f, style = "ui_red") { open(back) }
        button("YES", yesX, y + 36f, 220f, 68f, enough) { if (cost >= SECOND_YES_FROM && !sure) again() else spend() }
    }

    private fun buildLevelUp(levelUp: Window.LevelUp) = with(windowLayer) {
        val reward = levelUp.reward
        val cards = game.content.unlocks(reward.level)
        val w = 700f
        val h = 380f
        val x = (viewport.worldWidth - w) / 2f
        val y = (viewport.worldHeight - h) / 2f - 50f
        val center = x + w / 2f

        icon("ui_rays", center, y + h + 60f, 640f)
        box("ui_paper", x, y, w, h)
        icon("ui_star", center, y + h + 98f, 250f)
        text(reward.level.toString(), center - 60f, y + h + 96f, 1.35f, 120f, Align.center, outlined = true)
        icon("ui_ribbon", center, y + h - 16f, 620f)
        text(if (levelUp.card == 0) "LEVEL UP!" else "NEW!", x, y + h - 6f, 1.55f, w, Align.center, outlined = true)
        for ((image, place) in PARTY) icon(image, center + place[0], y + h + place[1], place[2])

        val cardY = y + 74f
        if (levelUp.card == 0) {
            text("You reached level ${reward.level}! Your rewards:", x, y + h - 108f, 0.68f, w, Align.center)
            val gifts = listOf("icon_coin" to "+${reward.coins} Coins", "icon_gem" to "+${reward.gems} ${plural(reward.gems)}")
            gifts.forEachIndexed { index, (image, label) ->
                val cardX = center + (index * 2 - 1) * 105f - CARD_WIDTH / 2f
                box(if (index == 0) "ui_card_gold" else "ui_card_violet", cardX, cardY, CARD_WIDTH, CARD_HEIGHT)
                icon(image, cardX + CARD_WIDTH / 2f, cardY + 104f, 92f)
                text(label, cardX, cardY + 28f, 0.7f, CARD_WIDTH, Align.center)
            }
        } else {
            val card = cards[levelUp.card - 1]
            box("ui_card_gold", x + 60f, cardY, 200f, CARD_HEIGHT + 20f)
            icon(pictureOf(card), x + 160f, cardY + 100f, 160f)
            text(card.name, x + 290f, cardY + 160f, 0.95f)
            text(explain(card, reward.seeds), x + 290f, cardY + 116f, 0.6f, 350f, wrap = true, color = UiLayer.SOFT_INK)
        }

        text("${levelUp.card + 1} / ${cards.size + 1}", x, y + 56f, 0.5f, w, Align.center, UiLayer.SOFT_INK)
        if (levelUp.card < cards.size) {
            button("SKIP", center - 280f, y - 30f, 180f, 74f, style = "ui_red") { open(null) }
            button("NEXT", center - 80f, y - 30f, 270f, 74f) { open(levelUp.copy(card = levelUp.card + 1)) }
        } else {
            button("TO THE FARM", center - 160f, y - 30f, 320f, 74f) { open(null) }
        }
    }

    private fun pictureOf(card: Unlock): String = when (card.kind) {
        UnlockKind.CROP -> "icon_${card.id}"
        UnlockKind.AREA -> game.content.area(card.id).building
        UnlockKind.ANIMAL -> "${card.id}_${game.content.animal(card.id).breeds[0].id}"
        UnlockKind.BREED, UnlockKind.BREEDING -> card.id
        UnlockKind.ORDERS -> "icon_truck_order"
        UnlockKind.MARKET -> "market"
        UnlockKind.FARMHAND -> "icon_lantern"
        UnlockKind.FIELDS -> "soil_wild"
    }

    private fun explain(card: Unlock, seeds: Int): String = when (card.kind) {
        UnlockKind.CROP -> "A new crop. The first $seeds fields are free."
        UnlockKind.AREA -> "New land for ${number(game.content.area(card.id).cost)} Coins. Tap it on the farm to open it."
        UnlockKind.ANIMAL -> game.content.animal(card.id).let { "It eats ${game.content.item(it.feed).name.lowercase()} and gives ${game.content.item(it.product).name.lowercase()}. Repair its home first." }
        UnlockKind.BREED -> "A new breed for your farm. You can buy it now."
        UnlockKind.BREEDING -> "Build it for ${number(game.content.breeding.buildCost)} Coins. Two grown animals of one type can have a baby there, with luck of a rarer breed."
        UnlockKind.ORDERS -> "Fill orders at the board beside the truck for Coins and XP."
        UnlockKind.MARKET -> "Put goods on the shelves. They sell for more than at the farm gate, even while you are away."
        UnlockKind.FARMHAND -> game.content.farmhands.first { it.name == card.id }.let { "${it.job}. Welcome ${it.name} home for ${it.cost} Coins to light a lantern." }
        UnlockKind.FIELDS -> "Tap the + sign beside your fields to add one."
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
        is FarmTimer.Area -> game.content.area(timer.id).name
        is FarmTimer.Shelf -> game.state.shelves[timer.index].let { if (it.amount > 0) game.content.item(it.item).name else "" }
        is FarmTimer.Pair -> "Baby ${game.content.animal(game.state.pairs[timer.index].type).name.lowercase()}"
    }

    private fun iconOf(timer: FarmTimer): String = when (timer) {
        is FarmTimer.Plot -> "icon_${game.state.plots[timer.index].crop}"
        is FarmTimer.Animal -> "icon_${game.content.animal(game.state.animals[timer.index].type).product}"
        is FarmTimer.Workshop -> "icon_${activeRecipe(timer)}"
        is FarmTimer.Area -> game.content.area(timer.id).building
        is FarmTimer.Pair -> game.content.animal(game.state.pairs[timer.index].type).let { "${it.id}_${it.breeds[0].id}" }
        is FarmTimer.Shelf -> "icon_${game.state.shelves[timer.index].item}"
    }

    private fun activeRecipe(timer: FarmTimer.Workshop) = game.jobs(timer.id).firstOrNull { !game.isDone(it) }?.recipe

    internal fun plural(gems: Int) = if (gems == 1) "Gem" else "Gems"

    internal fun number(value: Int) = String.format(Locale.US, "%,d", value)

    private companion object {
        const val SLOT = 88f
        const val TOOLBAR_HEIGHT = 112f
        const val SEEDS_SHOWN = 6
        const val ARROW = 52f
        const val MOST_TOASTS = 4
        const val FLIGHT_SECONDS = 0.5f
        const val COUNT_SECONDS = 0.4f
        const val TOAST_SECONDS = 2.4f

        /** From this many Gems on, the player is asked twice. */
        const val SECOND_YES_FROM = 20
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
