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
import io.github.daabdullah.meadowfarm.core.farm.AnimalStatus
import io.github.daabdullah.meadowfarm.core.farm.FarmTimer
import io.github.daabdullah.meadowfarm.core.farm.PlotStatus
import io.github.daabdullah.meadowfarm.core.farm.Recipe
import io.github.daabdullah.meadowfarm.game.CameraControls
import kotlin.math.abs
import kotlin.math.hypot

/** The farm itself: turns touches into game actions and saves after each one. */
class FarmScreen(private val session: FarmSession, private var titleShown: Boolean, private val onSpeedTest: () -> Unit) :
    ScreenAdapter(), FarmUi.Actions {
    private val game = session.game
    private val content = game.content
    private val images = FarmImages()
    private val batch = SpriteBatch()
    private val camera = OrthographicCamera()
    private val viewport = ExtendViewport(1280f, 720f, camera)
    private val view = FarmView(game, session.map, images)
    private val ui = FarmUi(game, images, this)
    private val logo = images["logo"]
    private val hint = BitmapFontCache(images.title)
    private var seconds = 0f

    /** True while the view glides from the title to the whole farm. */
    private var zoomingOut = false
    private var farmZoom = START_ZOOM
    private val controls = object : CameraControls(camera, view.area, 0.55f, 1.6f, keepViewInside = true) {
        override fun tap(x: Float, y: Float, count: Int, button: Int): Boolean {
            tapFarm(x, y)
            return true
        }
    }
    private val point = Vector2()
    private var placed = false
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
        ui.tick()
        view.update(delta.coerceAtMost(0.1f))
        seconds += delta
        if (zoomingOut) {
            camera.zoom += (farmZoom - camera.zoom) * minOf(1f, delta * 3.5f)
            if (abs(farmZoom - camera.zoom) < 0.004f) zoomingOut = false
            controls.pan(0f, 0f, 0f, 0f)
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
        val before = Before()
        if (!game.harvest(plot)) return
        view.showTextAtPlot("+${content.crop(crop).harvest} ${content.item(crop).name}", plot)
        strokeWorked = true
        afterAction(before)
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
        if (plot >= 0) tapPlot(plot)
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
        when (game.animalStatus(index)) {
            AnimalStatus.HUNGRY -> if (game.feed(index)) {
                view.showTextAtAnimal("Yum!", index)
                afterAction()
            } else {
                view.showTextAtAnimal("No feed left", index)
            }
            AnimalStatus.BUSY -> ui.open(Window.Timer(FarmTimer.Animal(index)))
            AnimalStatus.READY -> collectEggs(listOf(index), "+1 Egg") { view.showTextAtAnimal(it, index) }
        }
    }

    /** The coop looks after all chickens at once: eggs first, then feed. */
    private fun tapCoop(id: String) {
        val animals = game.state.animals.indices
        val ready = animals.filter { game.animalStatus(it) == AnimalStatus.READY }
        val hungry = animals.filter { game.animalStatus(it) == AnimalStatus.HUNGRY }
        when {
            ready.isNotEmpty() -> collectEggs(ready, "+${ready.size} Egg${if (ready.size > 1) "s" else ""}") {
                view.showTextAtBuilding(it, id)
            }
            hungry.isNotEmpty() -> {
                val fed = hungry.count { game.feed(it) }
                view.showTextAtBuilding(if (fed > 0) "Fed $fed" else "No feed left", id)
                if (fed > 0) afterAction()
            }
            else -> animals.map { FarmTimer.Animal(it) }.minByOrNull { game.millisLeft(it) }?.let { ui.open(Window.Timer(it)) }
        }
    }

    private fun collectEggs(ready: List<Int>, text: String, show: (String) -> Unit) {
        val before = Before()
        ready.forEach { game.collect(it) }
        show(text)
        afterAction(before)
    }

    private fun tapBuilding(id: String) {
        when {
            id == "coop" || id == "hen_house" -> tapCoop(id)
            id == "market" || id == "barn" -> ui.open(Window.Market)
            !game.isOpen(id) -> view.showTextAtBuilding("Opens at level ${content.workshop(id).level}", id)
            game.jobs(id).any { game.isDone(it) } -> collect(id)
            else -> ui.open(Window.WorkshopWindow(id))
        }
    }

    // Buttons

    override fun craft(recipe: Recipe) {
        if (game.craft(recipe.id)) afterAction()
    }

    override fun collect(workshopId: String) {
        val before = Before()
        val done = game.collectWorkshop(workshopId)
        if (done.isEmpty()) return
        val text = done.groupBy { it.id }.entries.joinToString("  ") { (id, recipes) ->
            "+${recipes.sumOf { it.amount }} ${content.item(id).name}"
        }
        view.showTextAtBuilding(text, workshopId)
        afterAction(before)
    }

    override fun sell(itemId: String, amount: Int) {
        if (game.sell(itemId, amount)) afterAction()
    }

    override fun finishNow(timer: FarmTimer) {
        val back = (ui.window as? Window.ConfirmGems)?.back
        if (game.finishNow(timer)) afterAction()
        ui.open(back)
    }

    override fun openSpeedTest() {
        leaving = true
    }

    // After every action

    private inner class Before {
        val level = game.state.level
        val gems = game.state.gems
    }

    private fun afterAction(before: Before? = null) {
        session.save()
        val state = game.state
        if (before != null && state.level > before.level) {
            ui.open(Window.LevelUp(state.level, state.gems - before.gems, before.level))
        } else {
            ui.refresh()
        }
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
        const val START_ZOOM = 1.4f
        const val TITLE_ZOOM = 0.95f

        /** Leaves room for the tools at the bottom of the screen. */
        const val START_SHIFT = 0.07f
    }
}
