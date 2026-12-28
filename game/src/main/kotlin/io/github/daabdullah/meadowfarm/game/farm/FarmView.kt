package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.Align
import io.github.daabdullah.meadowfarm.core.Iso
import io.github.daabdullah.meadowfarm.core.farm.AnimalStatus
import io.github.daabdullah.meadowfarm.core.farm.FarmGame
import io.github.daabdullah.meadowfarm.core.farm.FarmMap
import io.github.daabdullah.meadowfarm.core.farm.PlotStatus
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Draws the farm from back to front and finds what was touched. */
class FarmView(private val game: FarmGame, private val map: FarmMap, private val images: FarmImages) {
    /** Something that stands on the ground. */
    private abstract inner class Thing(var gridX: Float, var gridY: Float) {
        val x get() = Iso.worldX(gridX, gridY)
        val y get() = Iso.worldY(gridX, gridY)
        abstract fun draw(batch: Batch)
        open fun drawSign(batch: Batch) = Unit
    }

    private inner class Decoration(place: FarmMap.Place) : Thing(place.x, place.y) {
        private val image = images[place.id]
        private val size = place.size
        override fun draw(batch: Batch) = image.draw(batch, x, y, size)
    }

    private inner class Fence(name: String, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        private val image = images[name]
        override fun draw(batch: Batch) = image.draw(batch, x, y)
    }

    private inner class CropPlot(private val index: Int, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        fun drawSoil(batch: Batch) {
            val image = when (game.plotStatus(index)) {
                PlotStatus.WILD -> wildSoil
                PlotStatus.PLOWED, PlotStatus.DRY -> plowedSoil
                PlotStatus.GROWING, PlotStatus.READY -> wetSoil
            }
            image.draw(batch, x, y)
        }

        override fun draw(batch: Batch) {
            val crop = game.state.plots[index].crop ?: return
            val growth = game.growth(index)
            val image = when {
                growth >= 1f -> ripeCrops.getValue(crop)
                growth >= 0.35f -> youngCrops.getValue(crop)
                else -> sprout
            }
            image.draw(batch, x, y)
        }

        override fun drawSign(batch: Batch) {
            if (game.plotStatus(index) == PlotStatus.DRY) drawBubble(batch, dropIcon, x, y + 16f)
        }
    }

    private inner class Building(val id: String, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        val image = images[id]
        private val workshop = game.content.workshops[id]
        private val levelText = BitmapFontCache(images.title)
        private val open get() = workshop == null || game.isOpen(id)

        init {
            if (workshop != null) {
                images.title.data.setScale(0.8f)
                levelText.setText("Level ${workshop.level}", x - 100f, y + 62f, 200f, Align.center, false)
                images.title.data.setScale(1f)
            }
        }

        override fun draw(batch: Batch) {
            if (!open) batch.setColor(0.62f, 0.62f, 0.62f, 1f)
            image.draw(batch, x, y)
            batch.setColor(1f, 1f, 1f, 1f)
            if (id == "bakery" && open && isWorking()) drawSmoke(batch)
        }

        override fun drawSign(batch: Batch) {
            if (workshop == null) return
            if (!open) {
                lockIcon.drawIcon(batch, x, y + 100f, 64f)
                levelText.draw(batch)
                return
            }
            val jobs = game.jobs(id)
            if (jobs.isNotEmpty() && game.isDone(jobs[0])) {
                drawBubble(batch, itemIcons.getValue(jobs[0].recipe), x, y + image.height * 0.55f, 1.4f)
            }
        }

        private fun isWorking(): Boolean {
            val jobs = game.jobs(id)
            return jobs.isNotEmpty() && !game.isDone(jobs[jobs.size - 1])
        }

        private fun drawSmoke(batch: Batch) {
            for (puff in 0 until 3) {
                val t = (seconds * 0.35f + puff / 3f) % 1f
                smoke.draw(batch, x + 65f + 26f * t, y + 274f + 70f * t, 0.5f + t)
            }
        }
    }

    private inner class Chicken(val index: Int) : Thing(randomX(), randomY()) {
        private val frames = Array(4) { images["${pictureOf(game.state.animals[index].breed)}_$it"] }
        private var targetX = gridX
        private var targetY = gridY
        private var rest = MathUtils.random(0f, 3f)
        private var left = MathUtils.randomBoolean()

        fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                if (rest <= 0f) {
                    targetX = randomX()
                    targetY = randomY()
                    left = targetX - targetY < gridX - gridY
                }
                return
            }
            val dx = targetX - gridX
            val dy = targetY - gridY
            val distance = hypot(dx, dy)
            val step = WALK_SPEED * delta
            if (distance <= step) {
                rest = MathUtils.random(1.5f, 5f)
            } else {
                gridX += dx / distance * step
                gridY += dy / distance * step
            }
        }

        override fun draw(batch: Batch) {
            val frame = if (rest > 0f) {
                if ((rest * 1.6f).toInt() % 3 == 1) PECK_FRAME else 0
            } else {
                WALK_FRAMES[(seconds * 8f).toInt() % WALK_FRAMES.size]
            }
            frames[frame].draw(batch, x, y, 1f, left)
        }

        override fun drawSign(batch: Batch) {
            when (game.animalStatus(index)) {
                AnimalStatus.HUNGRY -> drawBubble(batch, feedIcon, x, y + 40f, 0.8f)
                AnimalStatus.READY -> drawBubble(batch, eggIcon, x, y + 40f, 0.95f)
                AnimalStatus.BUSY -> Unit
            }
        }
    }

    /** Short text that floats up, such as "+3 Wheat". */
    private inner class FloatingText {
        val text = BitmapFontCache(images.title)
        var left = 0f
    }

    val area = Rectangle(
        Iso.worldX(map.center[0], map.center[1]) - GROUND_WIDTH / 2f,
        Iso.worldY(map.center[0], map.center[1]) - GROUND_HEIGHT / 2f,
        GROUND_WIDTH,
        GROUND_HEIGHT,
    )

    private val wildSoil = images["soil_wild"]
    private val plowedSoil = images["soil_plowed"]
    private val wetSoil = images["soil_wet"]
    private val sprout = images["sprout"]
    private val youngCrops = game.content.crops.keys.associateWith { images["${it}_mid"] }
    private val ripeCrops = game.content.crops.keys.associateWith { images["${it}_ripe"] }
    private val itemIcons = game.content.items.keys.associateWith { images["icon_$it"] }
    private val bubble = images["bubble"]
    private val smoke = images["smoke"]
    private val dropIcon = images["icon_drop"]
    private val lockIcon = images["icon_lock"]
    private val feedIcon = images["icon_poultry_feed"]
    private val eggIcon = images["icon_egg"]

    private val plots = Array(map.plots.size) { CropPlot(it, map.plots[it][0], map.plots[it][1]) }
    private val buildings = Array(map.buildings.size) { map.buildings[it].let { b -> Building(b.id, b.x, b.y) } }
    private val chickens = Array(game.state.animals.size) { Chicken(it) }
    private val things: Array<Thing> =
        (plots.toList() + buildings + chickens + map.decorations.map { Decoration(it) } + fences())
            .sortedBy { it.gridX + it.gridY }.toTypedArray()
    private val floating = Array(12) { FloatingText() }
    private var nextFloating = 0
    private var seconds = 0f

    private fun fences(): List<Fence> = map.fences.flatMap { (x0, y0, x1, y1) ->
        val alongX = (0 until (x1 - x0).roundToInt()).flatMap { i ->
            listOf(Fence("fence_x", x0 + i + 0.5f, y0), Fence("fence_x", x0 + i + 0.5f, y1))
        }
        val alongY = (0 until (y1 - y0).roundToInt()).flatMap { i ->
            listOf(Fence("fence_y", x0, y0 + i + 0.5f), Fence("fence_y", x1, y0 + i + 0.5f))
        }
        alongX + alongY
    }

    // Called every frame: do not create objects here.
    fun update(delta: Float) {
        seconds += delta
        for (chicken in chickens) chicken.move(delta)
        // Only chickens move, so the list is almost sorted and this is very quick.
        for (i in 1 until things.size) {
            val thing = things[i]
            val depth = thing.gridX + thing.gridY
            var j = i - 1
            while (j >= 0 && things[j].gridX + things[j].gridY > depth) {
                things[j + 1] = things[j]
                j--
            }
            things[j + 1] = thing
        }
        for (item in floating) {
            if (item.left > 0f) {
                item.left -= delta
                item.text.translate(0f, 45f * delta)
            }
        }
    }

    // Called every frame: do not create objects here. The batch must already have begun.
    fun draw(batch: Batch, camera: OrthographicCamera) {
        val halfWidth = camera.viewportWidth * camera.zoom / 2f + LARGEST_IMAGE / 2f
        val top = camera.position.y + camera.viewportHeight * camera.zoom / 2f + 130f
        val bottom = camera.position.y - camera.viewportHeight * camera.zoom / 2f - LARGEST_IMAGE

        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(images.ground, area.x, area.y, area.width, area.height)
        for (plot in plots) plot.drawSoil(batch)
        for (thing in things) {
            if (abs(thing.x - camera.position.x) < halfWidth && thing.y < top && thing.y > bottom) thing.draw(batch)
        }
        for (thing in things) thing.drawSign(batch)
        for (item in floating) if (item.left > 0f) item.text.draw(batch)
    }

    fun showText(text: String, x: Float, y: Float) {
        val item = floating[nextFloating]
        nextFloating = (nextFloating + 1) % floating.size
        images.title.data.setScale(0.8f)
        item.text.setText(text, x - 200f, y + 40f, 400f, Align.center, false)
        images.title.data.setScale(1f)
        item.left = 1.6f
    }

    fun showTextAtPlot(text: String, index: Int) = showText(text, plots[index].x, plots[index].y)

    fun showTextAtAnimal(text: String, index: Int) = showText(text, chickens[index].x, chickens[index].y + 30f)

    fun showTextAtBuilding(text: String, id: String) {
        val building = buildings.first { it.id == id }
        showText(text, building.x, building.y + building.image.height * 0.5f)
    }

    fun plotAt(x: Float, y: Float): Int = map.plotAt(Iso.gridX(x, y), Iso.gridY(x, y))

    /** The nearest chicken within easy reach of a finger, or -1. */
    fun animalAt(x: Float, y: Float): Int {
        var best = -1
        var bestDistance = 30f
        for (chicken in chickens) {
            val distance = hypot(chicken.x - x, chicken.y + 22f - y)
            if (distance < bestDistance) {
                best = chicken.index
                bestDistance = distance
            }
        }
        return best
    }

    /** The front building whose picture covers this point, or null. */
    fun buildingAt(x: Float, y: Float): String? {
        var best: Building? = null
        for (building in buildings) {
            val left = building.x - building.image.anchorX * 0.8f
            val right = building.x + (building.image.width - building.image.anchorX) * 0.8f
            val bottom = building.y - building.image.anchorY * 0.7f
            val top = building.y + (building.image.height - building.image.anchorY) * 0.8f
            if (x in left..right && y in bottom..top && (best == null || building.y < best.y)) best = building
        }
        return best?.id
    }

    private fun drawBubble(batch: Batch, icon: FarmImage, x: Float, y: Float, scale: Float = 1f) {
        val lifted = y + 3f * MathUtils.sin(seconds * 3f + x)
        bubble.draw(batch, x, lifted, scale)
        icon.drawIcon(batch, x, lifted + 26f * scale, 30f * scale)
    }

    private fun randomX() = MathUtils.random(map.yard[0], map.yard[2])

    private fun randomY() = MathUtils.random(map.yard[1], map.yard[3])

    /** Breeds without their own picture yet look like a Leghorn. */
    private fun pictureOf(breed: String) = if (breed == "rhode_island_red") breed else "leghorn"

    companion object {
        const val GROUND_WIDTH = 2560f
        const val GROUND_HEIGHT = 1280f
        val GRASS = Color(0.576f, 0.643f, 0.255f, 1f)
        private const val LARGEST_IMAGE = 540f
        private const val WALK_SPEED = 0.55f
        private const val PECK_FRAME = 3
        private val WALK_FRAMES = intArrayOf(0, 1, 0, 2)
    }
}
