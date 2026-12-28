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
        private val sway = SWAY[place.id.substringBefore('_')] ?: 0f
        override fun draw(batch: Batch) {
            if (sway == 0f) image.draw(batch, x, y, size) else image.drawLeaning(batch, x, y, sway * wind(x, y), size)
        }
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
                else -> sprouts.getValue(crop)
            }
            // Plants grow a little all the time, not only when the picture changes.
            val size = when {
                growth >= 1f -> 1f
                growth >= 0.35f -> 0.86f + 0.14f * (growth - 0.35f) / 0.65f
                else -> 0.9f + 0.1f * growth / 0.35f
            }
            image.drawLeaning(batch, x, y, (if (growth < 0.35f) 0.8f else 3.2f) * wind(x, y), size)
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
                levelText.setText("Level ${workshop.level}", x - 100f, y + 68f + images.title.capHeight / 2f, 200f, Align.center, false)
                images.title.data.setScale(1f)
            }
        }

        override fun draw(batch: Batch) {
            image.draw(batch, x, y)
            if (id == "bakery" && open) drawSmoke(batch, if (isWorking()) 1f else 0.35f)
        }

        override fun drawSign(batch: Batch) {
            if (workshop == null) return
            if (!open) {
                signPatch.draw(batch, x - 66f, y + 46f, 132f, 44f)
                lockIcon.drawIcon(batch, x, y + 112f, 58f)
                levelText.draw(batch)
                return
            }
            val jobs = game.jobs(id)
            if (jobs.isNotEmpty() && game.isDone(jobs[0])) {
                drawBubble(batch, itemIcons.getValue(jobs[0].recipe), x, y + image.height * 0.55f, 1.4f, ready = true)
            }
        }

        private fun isWorking(): Boolean {
            val jobs = game.jobs(id)
            return jobs.isNotEmpty() && !game.isDone(jobs[jobs.size - 1])
        }

        private fun drawSmoke(batch: Batch, strength: Float) {
            for (puff in 0 until 6) {
                val t = (seconds * 0.16f + puff / 6f) % 1f
                val light = strength * (1f - t) * minOf(1f, t * 8f)
                batch.setColor(light, light, light, light)
                smoke.draw(batch, x - 15f + 60f * t * t + 5f * MathUtils.sin(seconds + puff * 2f) * t, y + 217f + 105f * t, 0.45f + 1.5f * t)
            }
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    /** The pictures of something that walks. Which one is shown depends on the distance walked, so feet do not slide. */
    private inner class Walk(picture: String, private val stride: Float, pecks: Boolean) {
        private val frames = Array(if (pecks) PECK + 2 else PECK) { images["${picture}_$it"] }
        private var walked = MathUtils.random(stride)

        /** Call with the step on the farm grid. */
        fun step(dx: Float, dy: Float) {
            walked = (walked + hypot((dx - dy) * 64f, (dx + dy) * 32f)) % stride
        }

        fun walking() = frames[1 + (walked / stride * WALK_FRAMES).toInt().coerceAtMost(WALK_FRAMES - 1)]

        fun standing() = frames[0]

        /** Now and then the head goes down to the ground two or three times. */
        fun pecking(time: Float): FarmImage {
            val t = time * 0.55f % 1f
            return if (t > 0.5f) frames[0] else frames[PECKS[(t * 2f * PECKS.size).toInt().coerceAtMost(PECKS.size - 1)]]
        }
    }

    /** Walks to a random place in the yard, pecks and walks on. */
    private open inner class Wanderer(x: Float, y: Float, picture: String, private val speed: Float, stride: Float) : Thing(x, y) {
        private val walk = Walk(picture, stride, pecks = true)
        private val phase = MathUtils.random(10f)
        private var targetX = gridX
        private var targetY = gridY
        private var rest = MathUtils.random(0f, 3f)
        private var pace = 0f
        private var left = MathUtils.randomBoolean()

        fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                if (rest <= 0f) {
                    targetX = randomX()
                    targetY = randomY()
                    left = targetX - targetY < gridX - gridY
                    pace = 0f
                }
                return
            }
            val dx = targetX - gridX
            val dy = targetY - gridY
            val distance = hypot(dx, dy)
            // Starts and stops gently.
            pace = minOf(pace + delta * 2.5f, 1f, 0.25f + distance * 2.5f)
            val step = speed * pace * delta
            if (distance <= step) {
                rest = MathUtils.random(2f, 7f)
            } else {
                gridX += dx / distance * step
                gridY += dy / distance * step
                walk.step(dx / distance * step, dy / distance * step)
            }
        }

        override fun draw(batch: Batch) =
            (if (rest > 0f) walk.pecking(seconds + phase) else walk.walking()).draw(batch, x, y, 1f, left)
    }

    private inner class Chicken(val index: Int) : Wanderer(randomX(), randomY(), pictureOf(game.state.animals[index].breed), 0.5f, 21f) {
        override fun drawSign(batch: Batch) {
            when (game.animalStatus(index)) {
                AnimalStatus.HUNGRY -> drawBubble(batch, feedIcon, x, y + 40f, 0.8f)
                AnimalStatus.READY -> drawBubble(batch, eggIcon, x, y + 40f, 0.95f, ready = true)
                AnimalStatus.BUSY -> Unit
            }
        }
    }

    /** A person who walks along a path and stops now and then. */
    private inner class Walker(place: FarmMap.Walker) : Thing(place.path[0][0], place.path[0][1]) {
        private val walk = Walk(place.id, 26f, pecks = false)
        private val pathX = FloatArray(place.path.size) { place.path[it][0] }
        private val pathY = FloatArray(place.path.size) { place.path[it][1] }
        private var next = 1
        private var rest = 1f
        private var right = false

        fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                return
            }
            val dx = pathX[next] - gridX
            val dy = pathY[next] - gridY
            right = dx - dy > 0f
            val distance = hypot(dx, dy)
            val step = 0.5f * delta
            if (distance <= step) {
                next = (next + 1) % pathX.size
                rest = MathUtils.random(0.5f, 4f)
            } else {
                gridX += dx / distance * step
                gridY += dy / distance * step
                walk.step(dx / distance * step, dy / distance * step)
            }
        }

        override fun draw(batch: Batch) =
            (if (rest > 0f) walk.standing() else walk.walking()).draw(batch, x, y, 1f, right)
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
    private val sprouts = game.content.crops.keys.associateWith { images[if ("${it}_young" in images) "${it}_young" else "crop_young"] }
    private val youngCrops = game.content.crops.keys.associateWith { images["${it}_mid"] }
    private val ripeCrops = game.content.crops.keys.associateWith { images["${it}_ripe"] }
    private val itemIcons = game.content.items.keys.associateWith { images["icon_$it"] }
    private val bubble = images["bubble"]
    private val smoke = images["smoke"]
    private val glow = images["glow"]
    private val cloudShadow = images["cloud_shadow"]
    private val fallingLeaf = images["falling_leaf"]
    private val butterflies = Array(6) { images[if (it % 2 == 0) "butterfly_a" else "butterfly_b"] }
    private val signPatch = images.patch("ui_title", 20)
    private val dropIcon = images["icon_drop"]
    private val lockIcon = images["icon_lock"]
    private val feedIcon = images["icon_poultry_feed"]
    private val eggIcon = images["icon_egg"]

    private val plots = Array(map.plots.size) { CropPlot(it, map.plots[it][0], map.plots[it][1]) }
    private val buildings = Array(map.buildings.size) { map.buildings[it].let { b -> Building(b.id, b.x, b.y) } }
    private val chickens = Array(game.state.animals.size) { Chicken(it) }
    private val visitors = Array(map.wanderers.size) {
        val place = map.wanderers[it]
        if (place.id == "chick") Wanderer(place.x, place.y, place.id, 0.6f, 12f) else Wanderer(place.x, place.y, place.id, 0.45f, 25f)
    }
    private val walkers = Array(map.walkers.size) { Walker(map.walkers[it]) }
    private val flowers = map.decorations.filter { it.id.startsWith("flowers") }
    private val flowerX = FloatArray(flowers.size) { Iso.worldX(flowers[it].x, flowers[it].y) }
    private val flowerY = FloatArray(flowers.size) { Iso.worldY(flowers[it].x, flowers[it].y) }
    private val trees = map.decorations.filter { it.id.startsWith("tree") }
    private val treeX = FloatArray(trees.size) { Iso.worldX(trees[it].x, trees[it].y) }
    private val treeY = FloatArray(trees.size) { Iso.worldY(trees[it].x, trees[it].y) }
    private val things: Array<Thing> =
        (plots.toList() + buildings + chickens + visitors + walkers + map.decorations.map { Decoration(it) } + fences())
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
        for (visitor in visitors) visitor.move(delta)
        for (walker in walkers) walker.move(delta)
        // Only a few things move, so the list is almost sorted and this is very quick.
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
    fun draw(batch: Batch, camera: OrthographicCamera, showSigns: Boolean) {
        val halfWidth = camera.viewportWidth * camera.zoom / 2f + LARGEST_IMAGE / 2f
        val top = camera.position.y + camera.viewportHeight * camera.zoom / 2f + 130f
        val bottom = camera.position.y - camera.viewportHeight * camera.zoom / 2f - LARGEST_IMAGE

        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(images.ground, area.x, area.y, area.width, area.height)
        for (plot in plots) plot.drawSoil(batch)
        for (thing in things) {
            if (abs(thing.x - camera.position.x) < halfWidth && thing.y < top && thing.y > bottom) thing.draw(batch)
        }
        drawFallingLeaves(batch)
        drawButterflies(batch)
        drawCloudShadows(batch)
        if (showSigns) for (thing in things) thing.drawSign(batch)
        for (item in floating) if (item.left > 0f) item.text.draw(batch)
    }

    /** The wind between -1 and 1. It rolls over the farm in waves. */
    private fun wind(x: Float, y: Float): Float =
        0.7f * MathUtils.sin(seconds * 1.5f - x * 0.006f + y * 0.004f) + 0.3f * MathUtils.sin(seconds * 3.7f + x * 0.03f)

    private fun drawButterflies(batch: Batch) {
        for (i in butterflies.indices) {
            val home = i * 3 % flowerX.size
            val t = seconds * 0.45f + i * 7f
            val x = flowerX[home] + 62f * MathUtils.sin(t) + 18f * MathUtils.sin(t * 2.7f)
            val y = flowerY[home] + 34f + 24f * MathUtils.sin(t * 1.6f + 1f) + 5f * MathUtils.sin(seconds * 7f + i)
            butterflies[i].drawStretched(batch, x, y, 0.25f + 0.65f * abs(MathUtils.sin(seconds * 11f + i)), 0.9f)
        }
    }

    private fun drawFallingLeaves(batch: Batch) {
        for (i in 0 until 9) {
            val time = seconds * 0.13f + i * 0.37f
            val t = time % 1f
            val tree = (time.toInt() * 5 + i * 11) % treeX.size
            val light = minOf(1f, (1f - t) * 6f, t * 8f)
            batch.setColor(light, light, light, light)
            val x = treeX[tree] + 20f * MathUtils.sin(i * 2f) + 70f * t + 14f * MathUtils.sin(seconds * 2.2f + i)
            fallingLeaf.drawStretched(batch, x, treeY[tree] + 95f * (1f - t), 0.9f * MathUtils.sin(seconds * 2.8f + i), 0.9f)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawCloudShadows(batch: Batch) {
        val span = area.width + 1000f
        for (i in 0 until 3) {
            val x = area.x - 500f + (seconds * 17f + i * span / 3f) % span
            cloudShadow.drawStretched(batch, x, area.y + area.height * (0.25f + 0.27f * i), 8.5f, 4.2f)
        }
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

    private fun drawBubble(batch: Batch, icon: FarmImage, x: Float, y: Float, scale: Float = 1f, ready: Boolean = false) {
        val lifted = y + 3f * MathUtils.sin(seconds * 3f + x)
        if (ready) glow.drawIcon(batch, x, lifted + 26f * scale, (84f + 10f * MathUtils.sin(seconds * 4f)) * scale)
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

        /** How far the top of a plant leans in the wind. */
        private val SWAY = mapOf("tree" to 4.5f, "bush" to 1.6f, "sunflowers" to 3.5f, "flowers" to 1.8f, "tuft" to 1.8f)

        /** Picture 0 stands, 1 to 8 walk, 9 and 10 bend down. */
        private const val WALK_FRAMES = 8
        private const val PECK = 9
        private val PECKS = intArrayOf(9, 10, 10, 9, 10, 10, 9, 0, 0, 9, 10, 10, 9)
    }
}
