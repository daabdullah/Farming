package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.Iso
import io.github.daabdullah.meadowfarm.core.farm.AnimalStatus
import io.github.daabdullah.meadowfarm.core.farm.AnimalType
import io.github.daabdullah.meadowfarm.core.farm.Area
import io.github.daabdullah.meadowfarm.core.farm.AreaStep
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.News
import io.github.daabdullah.meadowfarm.core.farm.PlotStatus
import io.github.daabdullah.meadowfarm.core.farm.Task
import io.github.daabdullah.meadowfarm.game.CameraControls
import kotlin.math.abs
import kotlin.math.hypot

/** The farm itself: turns touches into game actions and saves after each one. */
class FarmScreen(private val session: FarmSession, private var titleShown: Boolean, private val onSpeedTest: () -> Unit) :
    ScreenAdapter(), FarmUi.Actions {
    private val game = session.game
    private val content = game.content
    private val images = FarmImages(session.map.size)
    private val batch = SpriteBatch()
    private val camera = OrthographicCamera()
    private val viewport = ExtendViewport(1280f, 720f, camera)
    private val view = FarmView(game, session.map, images, session.figures, session.beasts, session.idle)
    private val ui = FarmUi(game, images, this)
    private val logo = images["logo"]
    private val hint = BitmapFontCache(images.title)
    private var seconds = 0f

    /** True while the view glides from the title to the whole farm. */
    private var zoomingOut = false
    private var farmZoom = START_ZOOM
    private val controls = object : CameraControls(camera, view.area, 0.55f, 2f, keepViewInside = true) {
        override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
            tapFarm(x, y)
            return true
        }
    }
    private val point = Vector2()
    private var placed = false

    /** Where the view glides to, in world units. */
    private val glideTo = Vector2()
    private var gliding = false
    private var seenChanges = -1
    private var leaving = false
    private var saveWarningShown = false

    // One stroke of the finger with a tool
    private var stroking = false
    private var lastX = 0f
    private var lastY = 0f
    private var firstPlot = -1
    private var strokeMoved = false
    private var strokeWorked = false
    private var strokeWarned = false

    override fun show() {
        val touches = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (titleShown) {
                    startPlaying()
                    return true
                }
                zoomingOut = false
                gliding = false
                if (stroking) return true
                if (pointer == 0 && ui.touchDown(screenX, screenY)) {
                    if (ui.pressingTool) beginStroke(screenX, screenY)
                    return true
                }
                if (ui.window != null) return true
                if (pointer == 0 && ui.tool != null && plotAt(screenX.toFloat(), screenY.toFloat()) >= 0) {
                    beginStroke(screenX, screenY)
                    useTool(screenX.toFloat(), screenY.toFloat())
                    return true
                }
                return false
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if (!stroking) return false
                if (pointer == 0) dragTool(screenX.toFloat(), screenY.toFloat())
                return true
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (!stroking) return false
                if (pointer == 0) endStroke(screenX, screenY)
                return true
            }

            override fun touchCancelled(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean =
                touchUp(screenX, screenY, pointer, button)
        }
        Gdx.input.inputProcessor = InputMultiplexer(touches, GestureDetector(controls))
        if (!titleShown) showNotice()
    }

    private fun showNotice() {
        session.notice?.let { ui.open(Window.Message(it)) }
        session.notice = null
    }

    private fun startPlaying() {
        titleShown = false
        zoomingOut = true
        showNotice()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height)
        ui.resize(width, height)
        if (placed) {
            // Moves back inside the farm if the new screen shape shows more.
            controls.pan(0f, 0f, 0f, 0f)
        } else {
            controls.reset(START_ZOOM)
            controls.pan(0f, 0f, 0f, -height * START_SHIFT)
            farmZoom = camera.zoom
            if (titleShown) camera.zoom = TITLE_ZOOM
            placed = true
        }
        images.title.data.setScale(1.1f)
        hint.setText("Tap to play", 0f, 92f, ui.width, Align.center, false)
        images.title.data.setScale(1f)
    }

    // Called every frame: do not create objects here.
    override fun render(delta: Float) {
        if (leaving) {
            onSpeedTest()
            return
        }
        if (session.tick() > FarmSession.CLOCK_NOTICE_MILLIS) {
            ui.open(Window.Message("The phone clock was moved back. Timers paused and nothing was lost."))
        }
        if (session.saveFailed && !saveWarningShown) {
            saveWarningShown = true
            ui.open(Window.Message("The farm could not be saved. Please free some storage on your phone."))
        }
        ui.tick(delta)
        // Something happened by itself: land is cleared or a new order came.
        if (game.changes != seenChanges) afterAction()
        view.update(delta.coerceAtMost(0.1f))
        seconds += delta
        if (zoomingOut) {
            camera.zoom += (farmZoom - camera.zoom) * minOf(1f, delta * 3.5f)
            if (abs(farmZoom - camera.zoom) < 0.004f) zoomingOut = false
            controls.pan(0f, 0f, 0f, 0f)
        }
        if (gliding) {
            val part = minOf(1f, delta * 4f)
            camera.position.x += (glideTo.x - camera.position.x) * part
            camera.position.y += (glideTo.y - camera.position.y) * part
            controls.pan(0f, 0f, 0f, 0f)
            if (hypot(glideTo.x - camera.position.x, glideTo.y - camera.position.y) < 3f) gliding = false
        }
        camera.update()

        ScreenUtils.clear(FarmView.GRASS)
        // Colours in the images are already multiplied by their alpha.
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.projectionMatrix = camera.combined
        batch.begin()
        view.draw(batch, camera, showSigns = !titleShown)
        ui.useCamera(batch)
        if (titleShown) drawTitle() else ui.draw(batch)
        batch.end()
    }

    private fun drawTitle() {
        batch.setColor(1f, 1f, 1f, 1f)
        logo.draw(batch, ui.width / 2f, ui.height - 150f + 5f * MathUtils.sin(seconds * 1.6f), 1f + 0.012f * MathUtils.sin(seconds * 2.3f))
        hint.setPosition(0f, 4f * MathUtils.sin(seconds * 3.2f))
        hint.draw(batch)
    }

    // Field tools

    private fun beginStroke(screenX: Int, screenY: Int) {
        stroking = true
        lastX = screenX.toFloat()
        lastY = screenY.toFloat()
        firstPlot = -1
        strokeMoved = false
        strokeWorked = false
        strokeWarned = false
    }

    /** Checks points along the way, so a fast finger does not skip plots. */
    private fun dragTool(x: Float, y: Float) {
        val distance = hypot(x - lastX, y - lastY)
        val steps = (distance / (Gdx.graphics.height * 0.03f)).toInt() + 1
        for (step in 1..steps) {
            useTool(lastX + (x - lastX) * step / steps, lastY + (y - lastY) * step / steps)
        }
        lastX = x
        lastY = y
    }

    private fun endStroke(screenX: Int, screenY: Int) {
        val fromToolbar = ui.pressingTool
        stroking = false
        ui.touchUp(screenX, screenY)
        // A tap where the tool cannot do anything works like a tap without a tool.
        if (!fromToolbar && !strokeMoved && !strokeWorked && !strokeWarned && firstPlot >= 0) tapPlot(firstPlot)
    }

    private fun useTool(x: Float, y: Float) {
        val tool = ui.tool ?: return
        val plot = plotAt(x, y)
        if (plot < 0) return
        if (firstPlot < 0) firstPlot = plot else if (plot != firstPlot) strokeMoved = true
        when (tool) {
            Tool.Plow -> if (game.plow(plot)) worked()
            is Tool.Seed -> plant(plot, tool.crop)
            Tool.Water -> if (game.water(plot)) worked()
            Tool.Harvest -> harvest(plot)
        }
    }

    private fun worked() {
        strokeWorked = true
        afterAction()
    }

    private fun plant(plot: Int, crop: String) {
        if (game.plant(plot, crop)) {
            worked()
        } else if (!strokeWarned) {
            val status = game.plotStatus(plot)
            if (status == PlotStatus.PLOWED) warn("Not enough Coins", plot)
            else if (status == PlotStatus.WILD) warn("Plow first", plot)
        }
    }

    private fun warn(text: String, plot: Int) {
        strokeWarned = true
        view.showTextAtPlot(text, plot)
    }

    private fun harvest(plot: Int) {
        val crop = game.state.plots[plot].crop ?: return
        if (!game.harvest(plot)) {
            if (game.plotStatus(plot) == PlotStatus.READY && !strokeWarned) warn("The Silo is full", plot)
            return
        }
        view.showTextAtPlot("+${content.crop(crop).harvest} ${content.item(crop).name}", plot)
        view.popCrop(crop, plot)
        session.map.plots[plot].let { flyToStorage("icon_$crop", Iso.worldX(it[0], it[1]), Iso.worldY(it[0], it[1])) }
        worked()
    }

    // Taps

    private fun tapFarm(screenX: Float, screenY: Float) {
        toWorld(screenX, screenY)
        val x = point.x
        val y = point.y
        val animal = view.animalAt(x, y)
        if (animal >= 0) return tapAnimal(animal)
        val building = view.buildingAt(x, y)
        if (building != null) return tapBuilding(building)
        val plot = view.plotAt(x, y)
        if (plot >= 0) {
            strokeWarned = false
            tapPlot(plot)
        } else if (view.isFieldForSaleAt(x, y)) {
            ui.open(Window.NewField)
        }
    }

    /** Without a tool, a tap does the next sensible thing. */
    private fun tapPlot(plot: Int) {
        when (game.plotStatus(plot)) {
            PlotStatus.WILD -> if (game.plow(plot)) afterAction()
            PlotStatus.PLOWED -> view.showTextAtPlot("Drag seeds here", plot)
            PlotStatus.DRY -> if (game.water(plot)) afterAction()
            PlotStatus.GROWING -> ui.open(Window.Timer(FarmTimer.Plot(plot)))
            PlotStatus.READY -> harvest(plot)
        }
    }

    private fun tapAnimal(index: Int) {
        when (game.livestock.status(index)) {
            AnimalStatus.HUNGRY -> if (game.livestock.feed(index)) {
                view.showTextAtAnimal("Yum!", index)
                view.feedAnimal(index)
                afterAction()
            } else {
                view.showTextAtAnimal("No feed left", index)
            }
            AnimalStatus.BUSY -> ui.open(Window.AnimalCard(index))
            AnimalStatus.READY -> collectProducts(listOf(index)) { view.showTextAtAnimal(it, index) }
        }
    }

    /** A home looks after all its animals at once: first the products, then feed, then its window. */
    private fun tapHome(type: AnimalType, id: String) {
        val animals = game.state.animals.indices.filter { game.state.animals[it].let { animal -> animal.type == type.id && !animal.resting } }
        val ready = animals.filter { game.livestock.status(it) == AnimalStatus.READY }
        if (ready.isNotEmpty()) return collectProducts(ready) { view.showTextAtBuilding(it, id) }
        val fed = animals.count { index -> game.livestock.feed(index).also { if (it) view.feedAnimal(index) } }
        if (fed == 0) return ui.open(Window.Animals(type.id))
        view.showTextAtBuilding("Fed $fed", id)
        afterAction()
    }

    /** All of these animals are of one type. */
    private fun collectProducts(ready: List<Int>, show: (String) -> Unit) {
        val product = content.animal(game.state.animals[ready[0]].type).product
        var taken = 0
        for (index in ready) {
            val amount = game.livestock.collect(index)
            taken += amount
            if (amount > 0) view.cheerAnimal(index)
            repeat(amount) { flyToStorage("icon_$product", view.animalX(index) + it * 14f, view.animalY(index)) }
        }
        show(if (taken == 0) "The Barn is full" else "+$taken ${content.item(product).name}")
        if (taken > 0) afterAction()
    }

    private fun tapBuilding(id: String) {
        val area = content.areaOf(id)
        val animals = content.animalIn(id)
        when {
            area != null && game.land.step(area.id) < AreaStep.REPAIRED -> tapLand(area, id)
            animals != null -> tapHome(animals, id)
            id == content.breeding.building ->
                if (game.state.breedingBarn || game.breeding.canBuild()) ui.open(Window.Breeding()) else view.showTextAtBuilding("Opens at level ${content.breeding.fromLevel}", id)
            id == "market" -> ui.open(Window.Market(stall = game.market.shelfCount() > 0))
            id == "barn" -> ui.open(Window.Storage(StorageTab.SILO))
            id == "mailbox" -> ui.open(Window.Storage(StorageTab.MAIL))
            id == "banyan_tree" -> ui.open(Window.Farmhands)
            id == "order_board" ->
                if (game.state.orders.isEmpty()) view.showTextAtBuilding("Opens at level ${content.orders.fromLevel}", id) else ui.open(Window.Orders)
            game.jobs(id).any { game.isDone(it) } -> collect(id)
            else -> ui.open(Window.WorkshopWindow(id))
        }
    }

    private fun tapLand(area: Area, building: String) {
        if (game.land.step(area.id) != AreaStep.LOCKED) return ui.open(Window.Land(area.id))
        val earlier = content.areas.values.takeWhile { it.id != area.id }.firstOrNull { it.id !in game.state.areas }
        val levelReached = game.state.level >= area.level
        view.showTextAtBuilding(if (levelReached && earlier != null) "Open ${earlier.name} first" else "Opens at level ${area.level}", building)
    }

    // Buttons

    override fun act(change: () -> Boolean): Boolean {
        val worked = change()
        if (worked) afterAction()
        return worked
    }

    override fun collect(workshopId: String) {
        val done = game.collectWorkshop(workshopId)
        if (done.isEmpty()) {
            view.showTextAtBuilding("The Barn is full", workshopId)
            ui.toast("The Barn is full. Finished goods wait here.")
            return
        }
        val text = done.groupBy { it.id }.entries.joinToString("  ") { (id, recipes) ->
            "+${recipes.sumOf { it.amount }} ${content.item(id).name}"
        }
        view.showTextAtBuilding(text, workshopId)
        afterAction()
    }

    override fun showMe(task: Task) {
        ui.open(null)
        val building = buildingFor(task, content)
        val place = session.map.buildings.firstOrNull { it.id == building }
        if (place != null) glideTo(place.x, place.y) else session.map.plots[0].let { glideTo(it[0], it[1]) }
    }

    private fun glideTo(gridX: Float, gridY: Float) {
        glideTo.set(Iso.worldX(gridX, gridY), Iso.worldY(gridX, gridY) + 60f)
        gliding = true
        zoomingOut = false
    }

    override fun openSpeedTest() {
        leaving = true
    }

    // After every action

    private fun afterAction() {
        seenChanges = game.changes
        session.save()
        ui.refresh()
        showNews()
    }

    /** Level-ups wait for each other. The rest is told in short lines. */
    private fun showNews() {
        while (game.news.isNotEmpty()) {
            when (val news = game.news.removeFirst()) {
                is News.LevelUp -> ui.levelUp(news.reward)
                is News.Cleared -> ui.toast("${content.area(news.area).name} is clear. Now repair the ${content.area(news.area).repairs}.")
                is News.Completed -> ui.toast("${content.area(news.area).name} is complete!")
                is News.FoundTool -> ui.toast("You found a ${content.item(news.item).name.lowercase()}!")
                is News.NewBreed -> {
                    ui.toast("New in the collection: ${news.breed.name}! +${news.xp} XP")
                    if (news.gems > 0) ui.toast("${game.livestock.foundCount(news.type)} ${content.animal(news.type).name.lowercase()} breeds found! +${news.gems} Gems")
                }
                is News.Grown -> ui.toast("Your ${news.breed.name} is grown up!")
                News.Mail -> ui.toast("Storage is full. Your reward waits in the mailbox.")
                News.FreeSeeds -> ui.toast("${content.economy.guide} found some wheat seeds for you.")
            }
        }
    }

    private fun flyToStorage(icon: String, worldX: Float, worldY: Float) {
        viewport.project(point.set(worldX, worldY))
        ui.flyToStorage(icon, point.x, Gdx.graphics.height - point.y)
    }

    private fun toWorld(screenX: Float, screenY: Float) {
        viewport.unproject(point.set(screenX, screenY))
    }

    private fun plotAt(screenX: Float, screenY: Float): Int {
        toWorld(screenX, screenY)
        return view.plotAt(point.x, point.y)
    }

    /** Runs before the next screen starts listening, so it must not happen in dispose. */
    override fun hide() {
        Gdx.input.inputProcessor = null
    }

    override fun dispose() {
        batch.dispose()
        images.dispose()
    }

    private companion object {
        const val START_ZOOM = 1.22f
        const val TITLE_ZOOM = 0.95f

        /** Leaves room for the tools at the bottom of the screen. */
        const val START_SHIFT = 0.07f
    }
}
