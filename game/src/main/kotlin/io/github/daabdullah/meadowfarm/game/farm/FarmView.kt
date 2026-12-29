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
import io.github.daabdullah.meadowfarm.core.farm.AreaStep
import io.github.daabdullah.meadowfarm.core.farm.FarmGame
import io.github.daabdullah.meadowfarm.core.farm.FarmMap
import io.github.daabdullah.meadowfarm.core.farm.PlotStatus
import io.github.daabdullah.meadowfarm.core.figure.Action
import io.github.daabdullah.meadowfarm.core.figure.BeastSpec
import io.github.daabdullah.meadowfarm.core.figure.FigureSpec
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Draws the farm from back to front and finds what was touched. */
class FarmView(
    private val game: FarmGame,
    private val map: FarmMap,
    private val images: FarmImages,
    private val figures: Map<String, FigureSpec>,
    private val jointed: Map<String, BeastSpec>,
) {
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
            if (sway == 0f) image.draw(batch, x, y, size) else image.drawBending(batch, x, y, sway * gust(x, y), sway * 0.32f, seconds * 2.4f + x * 0.05f, size)
        }
    }

    private inner class Fence(name: String, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        private val image = images[name]
        override fun draw(batch: Batch) = image.draw(batch, x, y)
    }

    private inner class CropPlot(private val index: Int, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        fun drawSoil(batch: Batch) {
            if (index >= game.state.plots.size) return
            val image = when (game.plotStatus(index)) {
                PlotStatus.WILD -> wildSoil
                PlotStatus.PLOWED, PlotStatus.DRY -> plowedSoil
                PlotStatus.GROWING, PlotStatus.READY -> wetSoil
            }
            image.draw(batch, x, y)
        }

        override fun draw(batch: Batch) {
            if (index >= game.state.plots.size) return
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
            (if (growth < 0.35f) 1.6f else 7f).let { image.drawBending(batch, x, y, it * gust(x, y), it * 0.25f, seconds * 3f + x * 0.05f, size) }
        }

        override fun drawSign(batch: Batch) {
            if (index == fieldForSale) {
                plusPatch.draw(batch, x - 29f, y - 29f, 58f, 58f)
                plusText.setPosition(x, y)
                plusText.draw(batch)
            }
            if (index >= game.state.plots.size) return
            if (game.plotStatus(index) == PlotStatus.DRY) drawBubble(batch, dropIcon, x, y + 16f)
        }
    }

    /** Weeds, a tree or a rock on land that is not cleared yet. */
    private inner class Obstacle(place: FarmMap.Place, private val area: String, private val index: Int) : Thing(place.x, place.y) {
        private val image = images[place.id]
        private val size = place.size
        override fun draw(batch: Batch) {
            val cleared = game.land.cleared(area)
            if (index < cleared) return
            // Shakes while somebody works on it.
            val clearing = index == cleared && game.state.areas[area]?.step == AreaStep.CLEARING
            image.drawLeaning(batch, x, y, if (clearing) 5f * MathUtils.sin(seconds * 13f) else 0f, size)
            if (clearing) drawBubble(batch, hammerIcon, x, y + 34f)
        }
    }

    private inner class Building(val id: String, gridX: Float, gridY: Float) : Thing(gridX, gridY) {
        val image = images[id]
        private val workshop = game.content.workshops[id]
        private val area = game.content.areaOf(id)
        private val isBreedingBarn = id == game.content.breeding.building

        /** Says what it will be while another building's picture is shown. */
        private val nameText = if (images.isStandIn(id)) label(game.content.name(id)) else null
        private val levelText = BitmapFontCache(images.title)
        private val priceText = BitmapFontCache(images.title)

        /** Changes only together with [FarmGame.changes]. */
        private var step = AreaStep.COMPLETE

        init {
            val level = when {
                id == "order_board" -> game.content.orders.fromLevel
                isBreedingBarn -> game.content.breeding.fromLevel
                else -> area?.level ?: workshop?.level
            }
            val price = if (isBreedingBarn) game.content.breeding.buildCost else area?.cost
            images.title.data.setScale(0.8f)
            if (level != null) levelText.setText("Level $level", x - 100f, y + SIGN_TEXT + images.title.capHeight / 2f, 200f, Align.center, false)
            if (price != null) priceText.setText(price.toString(), x - 22f, y + SIGN_TEXT + images.title.capHeight / 2f, 80f, Align.center, false)
            images.title.data.setScale(1f)
        }

        fun refresh() {
            step = when {
                area != null -> game.land.step(area.id)
                id == "order_board" && game.state.orders.isEmpty() -> AreaStep.LOCKED
                isBreedingBarn && !game.state.breedingBarn -> if (game.breeding.canBuild()) AreaStep.FOR_SALE else AreaStep.LOCKED
                else -> AreaStep.COMPLETE
            }
        }

        override fun draw(batch: Batch) {
            // An old building waits in the shade until it is repaired.
            if ((area != null || isBreedingBarn) && step < AreaStep.REPAIRED) batch.setColor(0.66f, 0.66f, 0.62f, 1f)
            // Workshops shake a little while they make something.
            val shake = if (workshop != null && isWorking()) 0.006f * MathUtils.sin(seconds * 9f) else 0f
            image.drawStretched(batch, x, y, 1f + shake, 1f - shake)
            batch.setColor(1f, 1f, 1f, 1f)
            if (id == "bakery" && step >= AreaStep.REPAIRED) drawSmoke(batch, if (isWorking()) 1f else 0.35f)
            if (id == "banyan_tree") drawLanterns(batch)
        }

        override fun drawSign(batch: Batch) {
            when (step) {
                AreaStep.LOCKED -> {
                    signPatch.draw(batch, x - 66f, y + 46f, 132f, 44f)
                    lockIcon.drawIcon(batch, x, y + 112f, 58f)
                    levelText.draw(batch)
                }
                AreaStep.FOR_SALE -> {
                    signPatch.draw(batch, x - 66f, y + 46f, 132f, 44f)
                    coinIcon.drawIcon(batch, x - 38f, y + SIGN_TEXT, 36f)
                    priceText.draw(batch)
                }
                AreaStep.OVERGROWN, AreaStep.CLEARED -> drawBubble(batch, hammerIcon, x, y + 60f, 1.5f, ready = true)
                AreaStep.CLEARING -> Unit
                AreaStep.REPAIRED, AreaStep.COMPLETE -> drawReadySign(batch)
            }
            if (nameText != null) {
                nameText.setPosition(x, y - 26f)
                nameText.draw(batch)
            }
        }

        private fun drawReadySign(batch: Batch) {
            if (workshop != null) {
                val jobs = game.jobs(id)
                if (jobs.isNotEmpty() && game.isDone(jobs[0])) {
                    drawBubble(batch, itemIcons.getValue(jobs[0].recipe), x, y + image.height * 0.55f, 1.4f, ready = true)
                }
            }
            if (isBreedingBarn && babyReady) drawBubble(batch, babyIcon, x, y + image.height * 0.55f, 1.4f, ready = true)
            when (id) {
                "mailbox" -> if (game.state.mailbox.isNotEmpty()) drawBubble(batch, letterIcon, x, y + 70f, 1.1f, ready = true)
                "order_board" -> if (canFillOrder) drawBubble(batch, truckIcon, x, y + 90f, 1.2f, ready = true)
                "market" -> for (shelf in 0 until game.state.shelves.size) {
                    if (game.market.isSold(shelf)) {
                        drawBubble(batch, coinIcon, x, y + image.height * 0.6f, 1.3f, ready = true)
                        break
                    }
                }
            }
        }

        /** Forty lanterns hang in the tree. One lights up for everyone who comes home. */
        private fun drawLanterns(batch: Batch) {
            for (index in 0 until lanternX.size) {
                val lit = index < game.state.farmhands
                val lampX = x + lanternX[index] + 1.5f * MathUtils.sin(seconds * 1.3f + index)
                val lampY = y + lanternY[index]
                if (lit) glow.drawIcon(batch, lampX, lampY, 46f + 5f * MathUtils.sin(seconds * 2f + index))
                val light = if (lit) 1f else 0.42f
                batch.setColor(light, light, light, 1f)
                lanternIcon.drawIcon(batch, lampX, lampY, 19f)
                batch.setColor(1f, 1f, 1f, 1f)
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

    private fun figure(name: String) = Figure(images, name, figures.getValue(name))

    /** Walks to a random place in the yard, pecks, looks around and walks on. */
    private open inner class Wanderer(x: Float, y: Float, private val yard: List<Float>, picture: String, private val speed: Float) : Thing(x, y) {
        private val body = figure(picture)
        private var targetX = gridX
        private var targetY = gridY
        private var rest = MathUtils.random(0.1f, 3f)
        private var action = Action.NONE
        private var actionLeft = 0f

        /** Sometimes they run. */
        private var hurry = 1f

        open fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                actionLeft -= delta
                if (actionLeft <= 0f) {
                    val luck = MathUtils.random()
                    action = if (luck < 0.6f) Action.PECK else if (luck < 0.8f) Action.NONE else Action.FLAP
                    actionLeft = if (action == Action.FLAP) 0.9f else MathUtils.random(1f, 2.4f)
                }
                body.rest(delta, action)
                if (rest <= 0f) {
                    targetX = MathUtils.random(yard[0], yard[2])
                    targetY = MathUtils.random(yard[1], yard[3])
                    hurry = if (MathUtils.random() < 0.3f) 2f else 1.1f
                }
                return
            }
            val dx = targetX - gridX
            val dy = targetY - gridY
            val distance = hypot(dx, dy)
            if (distance < 0.13f) {
                rest = MathUtils.random(1.5f, 4.5f)
                actionLeft = MathUtils.random(0.5f, 1f)
                action = Action.NONE
            } else {
                body.walk(Iso.worldX(dx, dy), Iso.worldY(dx, dy), speed * hurry * GROUND, stops = true, delta)
                follow(body)
            }
        }

        override fun draw(batch: Batch) = body.draw(batch, x, y)
    }

    /** Goes where the feet of the figure went. */
    private fun Thing.follow(body: Figure) {
        gridX += Iso.gridX(body.stepX, body.stepY)
        gridY += Iso.gridY(body.stepX, body.stepY)
    }

    /** One of the player's animals. The picture changes when a baby grows up. */
    private interface Beast {
        val index: Int
        val isBaby: Boolean

        /** How high it is, for touching it and for its sign. */
        val tall: Float
        fun move(delta: Float)
    }

    /** What an animal needs, above its head, and its name while another breed's picture is shown. */
    private inner class BeastSign(private val index: Int) {
        private val animal = game.state.animals[index]
        private val type = game.content.animal(animal.type)
        private val feed = itemIcons.getValue(type.feed)
        private val product = itemIcons.getValue(type.product)
        private val name = if (images.isStandIn("${type.id}_${animal.breed}")) label(type.breed(animal.breed).name) else null

        fun draw(batch: Batch, x: Float, y: Float, tall: Float) {
            when (game.livestock.status(index)) {
                AnimalStatus.HUNGRY -> drawBubble(batch, feed, x, y + tall, 0.65f)
                AnimalStatus.READY -> drawBubble(batch, product, x, y + tall, 0.95f, ready = true)
                AnimalStatus.BUSY -> Unit
            }
            if (name != null) {
                name.setPosition(x, y - 13f)
                name.draw(batch)
            }
        }
    }

    private inner class Hen(override val index: Int, x: Float, y: Float) :
        Wanderer(x, y, map.yards.getValue(game.state.animals[index].type), henPicture(index), if (game.livestock.isBaby(index)) 0.3f else 0.5f), Beast {
        override val isBaby = game.livestock.isBaby(index)
        override val tall = if (isBaby) 28f else 50f
        private val sign = BeastSign(index)
        override fun drawSign(batch: Batch) = sign.draw(batch, x, y, tall)
    }

    /** An animal that is one picture. It walks to a free place, grazes there and looks up now and then. */
    private inner class Grazer(override val index: Int, x: Float, y: Float) : Thing(x, y), Beast {
        private val animal = game.state.animals[index]
        private val yard = map.yards.getValue(animal.type)
        private val image = images["${animal.type}_${animal.breed}"]
        override val isBaby = game.livestock.isBaby(index)
        private val size = (map.animalSizes[animal.type] ?: 1f) * if (isBaby) BABY_SIZE else 1f
        private val hops = animal.type in map.hoppers
        override val tall = (image.height - image.anchorY) * size
        private val sign = BeastSign(index)
        private val speed = (if (isBaby) 26f else 20f) + image.width * size * (if (hops) 0.3f else 0.08f)

        private var targetX = gridX
        private var targetY = gridY
        private var rest = MathUtils.random(0.5f, 5f)
        private var grazes = MathUtils.randomBoolean()
        private var headLeft = MathUtils.random(1f, 4f)
        private var gait = MathUtils.random(1f)
        private var pace = 0f
        private var graze = 0f

        /** 1 looks to the left and -1 to the right. In between the animal turns. */
        private var facing = if (MathUtils.randomBoolean()) 1f else -1f
        private var wanted = facing
        private val own = MathUtils.random(20f)

        override fun move(delta: Float) {
            val dx = targetX - gridX
            val dy = targetY - gridY
            val wayX = Iso.worldX(dx, dy)
            val wayY = Iso.worldY(dx, dy)
            val away = hypot(wayX, wayY * 2f)
            var walks = false
            if (rest > 0f) {
                rest -= delta
                headLeft -= delta
                if (headLeft <= 0f) {
                    grazes = !grazes
                    headLeft = if (grazes) MathUtils.random(3f, 6f) else MathUtils.random(1.2f, 3f)
                }
                if (rest <= 0f) findPlace()
            } else if (away < 3f) {
                rest = MathUtils.random(4f, 12f)
                headLeft = MathUtils.random(0.6f, 1.6f)
                grazes = false
            } else {
                wanted = if (wayX < 0f) 1f else -1f
                // First the head comes up and the animal turns, then it walks.
                walks = graze < 0.15f && facing == wanted
            }
            facing += (wanted - facing).coerceIn(-delta * 5f, delta * 5f)
            graze += ((if (rest > 0f && grazes) 1f else 0f) - graze).let { it.coerceIn(-delta * 1.1f, delta * 0.9f) }
            pace += ((if (walks) minOf(1f, 0.35f + away / 40f) else 0f) - pace).coerceIn(-delta * 3f, delta * 1.8f)
            if (hops) {
                // It only moves while it is in the air, and always lands before it rests.
                val flies = gait < IN_AIR
                if (walks || flies) gait = (gait + delta * HOPS) % 1f
                if (walks && flies) {
                    val moved = minOf(speed / IN_AIR * delta, away)
                    gridX += dx / away * moved
                    gridY += dy / away * moved
                }
            } else if (pace > 0f && away > 0.5f) {
                val moved = speed * pace * delta
                gridX += dx / away * minOf(moved, away)
                gridY += dy / away * minOf(moved, away)
                // One round of the legs is as long as the way of the feet, so they do not slide.
                gait = (gait + moved / (4f * FarmImage.STEP * image.width * size * maxOf(0.35f, pace))) % 1f
            }
        }

        /** The picture shows the animal from the side, so it never walks straight up or down. */
        private fun findPlace() {
            for (attempt in 0 until 14) {
                val toX = MathUtils.random(yard[0], yard[2])
                val toY = MathUtils.random(yard[1], yard[3])
                val wayX = abs(Iso.worldX(toX - gridX, toY - gridY))
                val wayY = Iso.worldY(toX - gridX, toY - gridY)
                if (wayX < 40f || wayY > wayX * 0.22f || wayY < -wayX * 0.6f || isTaken(toX, toY, index)) continue
                targetX = toX
                targetY = toY
                return
            }
            rest = MathUtils.random(1f, 4f)
        }

        override fun draw(batch: Batch) {
            shadow.drawStretched(batch, x, y + 5f * size, image.width * size * 0.021f, image.width * size * 0.0085f)
            val breath = MathUtils.sin(seconds * 1.7f + own)
            val swing = MathUtils.sin(seconds * 1.1f + own) * maxOf(0f, MathUtils.sin(seconds * 0.37f + own)) + 0.25f * MathUtils.sin(seconds * 2.3f + own)
            // While it turns, one side fades into the other.
            val chew = graze * (1f + 0.05f * MathUtils.sin(seconds * 5f + own))
            val new = (abs(facing - (-wanted)) / 2f).coerceIn(0f, 1f)
            if (new < 1f) show(batch, -wanted < 0f, chew, swing, breath)
            batch.setColor(new, new, new, new)
            show(batch, wanted < 0f, chew, swing, breath)
            batch.setColor(1f, 1f, 1f, 1f)
        }

        private fun show(batch: Batch, flip: Boolean, chew: Float, swing: Float, breath: Float) {
            if (!hops || gait >= IN_AIR) return image.drawWalking(batch, x, y, size, flip, gait, if (hops) 0f else pace, if (hops) chew * 0.6f else chew, swing, breath)
            val t = gait / IN_AIR
            val high = MathUtils.sin(t * MathUtils.PI)
            // Nose up when it jumps and down when it lands
            val tilt = 11f * MathUtils.cos(t * MathUtils.PI) * if (flip) 1f else -1f
            image.drawTurned(batch, x, y + 11f * size * 2f * high, (if (flip) -size else size) * (1f + 0.12f * high), size * (1f - 0.05f * high), tilt)
        }

        override fun drawSign(batch: Batch) = sign.draw(batch, x, y, tall)
    }

    /** An animal made of parts. It walks and turns in every direction, grazes and looks around. */
    private inner class Roamer(override val index: Int, x: Float, y: Float) : Thing(x, y), Beast {
        private val animal = game.state.animals[index]
        private val yard = map.yards.getValue(animal.type)
        override val isBaby = game.livestock.isBaby(index)
        private val size = (map.animalSizes[animal.type] ?: 1f) * if (isBaby) BABY_SIZE else 1f
        private val name = "${animal.type}_${animal.breed}"
        private val body = BeastFigure(images, name, jointed.getValue(name), size)
        override val tall = images[name].let { it.height - it.anchorY } * size
        private val sign = BeastSign(index)
        private val speed = if (isBaby) 30f else 27f
        private var targetX = gridX
        private var targetY = gridY
        private var rest = MathUtils.random(0.5f, 6f)
        private var grazes = MathUtils.randomBoolean()
        private var headLeft = MathUtils.random(1f, 4f)
        private var walked = 0f

        override fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                headLeft -= delta
                if (headLeft <= 0f) {
                    grazes = !grazes
                    headLeft = if (grazes) MathUtils.random(4f, 8f) else MathUtils.random(1.5f, 4f)
                }
                body.rest(grazes, delta)
                if (rest <= 0f) findPlace()
                return
            }
            val dx = targetX - gridX
            val dy = targetY - gridY
            walked += delta
            // The long time is only a safety, in case it goes around its target.
            if (hypot(dx, dy) < 0.2f || walked > 25f) {
                rest = MathUtils.random(5f, 14f)
                headLeft = MathUtils.random(0.8f, 1.8f)
                grazes = false
                return
            }
            body.walk(Iso.worldX(dx, dy), Iso.worldY(dx, dy), speed, delta)
            gridX = (gridX + Iso.gridX(body.stepX, body.stepY)).coerceIn(yard[0], yard[2])
            gridY = (gridY + Iso.gridY(body.stepX, body.stepY)).coerceIn(yard[1], yard[3])
        }

        /** It may go anywhere, but not straight up or down the screen, where no picture shows it well. */
        private fun findPlace() {
            for (attempt in 0 until 14) {
                val toX = MathUtils.random(yard[0], yard[2])
                val toY = MathUtils.random(yard[1], yard[3])
                val wayX = abs(Iso.worldX(toX - gridX, toY - gridY))
                val wayY = abs(Iso.worldY(toX - gridX, toY - gridY))
                if (wayX < 35f || wayY > wayX * 0.65f || isTaken(toX, toY, index)) continue
                targetX = toX
                targetY = toY
                walked = 0f
                return
            }
            rest = MathUtils.random(1f, 4f)
        }

        override fun draw(batch: Batch) = body.draw(batch, x, y)

        override fun drawSign(batch: Batch) = sign.draw(batch, x, y, tall)
    }

    /** A small name under something, placed with setPosition. */
    private fun label(text: String) = BitmapFontCache(images.title).apply {
        images.title.data.setScale(0.42f)
        setText(text, -100f, images.title.capHeight / 2f, 200f, Align.center, false)
        images.title.data.setScale(1f)
    }

    private fun henPicture(index: Int): String {
        if (game.livestock.isBaby(index)) return "chick"
        return images.shownFor("chicken_${game.state.animals[index].breed}").removePrefix("chicken_")
    }

    private fun isTaken(x: Float, y: Float, except: Int): Boolean {
        for (i in 0 until beasts.size) {
            val beast = beasts[i]
            if (beast != null && beast.index != except && hypot((beast as Thing).gridX - x, beast.gridY - y) < 0.85f) return true
        }
        return false
    }

    /** New animals, and babies that grew up, get their figure. Resting ones leave the farm. */
    private fun refreshBeasts() {
        val animals = game.state.animals
        var changed = false
        while (beasts.size < animals.size) beasts += null
        for (index in animals.indices) {
            val old = beasts[index]
            if (animals[index].resting) {
                if (old != null) changed = true
                beasts[index] = null
                continue
            }
            if (old != null && old.isBaby == game.livestock.isBaby(index)) continue
            changed = true
            val yard = map.yards.getValue(animals[index].type)
            var x = (old as Thing?)?.gridX ?: MathUtils.random(yard[0], yard[2])
            var y = old?.gridY ?: MathUtils.random(yard[1], yard[3])
            var attempt = 0
            while (old == null && attempt < 20 && isTaken(x, y, index)) {
                x = MathUtils.random(yard[0], yard[2])
                y = MathUtils.random(yard[1], yard[3])
                attempt++
            }
            beasts[index] = when {
                animals[index].type in map.birds && henPicture(index) in figures -> Hen(index, x, y)
                "${animals[index].type}_${animals[index].breed}" in jointed -> Roamer(index, x, y)
                else -> Grazer(index, x, y)
            }
        }
        if (changed) things = (fixedThings + beasts.filterNotNull().map { it as Thing }).sortedBy { it.gridX + it.gridY }.toTypedArray()
    }

    /** A person who walks along a path, stops now and then and works at some of the stops. */
    private inner class Walker(private val place: FarmMap.Walker) : Thing(place.path[0][0], place.path[0][1]) {
        private val body = figure(place.id)
        private val pathX = FloatArray(place.path.size) { place.path[it][0] }
        private val pathY = FloatArray(place.path.size) { place.path[it][1] }
        private val work = Array(place.path.size) { stop -> place.work.firstOrNull { it.at == stop } }
        private val actions = Array(place.path.size) { work[it]?.let { w -> Action.valueOf(w.action.uppercase()) } ?: Action.NONE }
        private var next = 1 % pathX.size
        private var stop = 0
        private var rest = 1f
        private var here = true
        private var waves = false

        fun refresh() {
            here = place.farmhand.let { it == null || game.farmhands.isHome(it) }
        }

        fun move(delta: Float) {
            if (rest > 0f) {
                rest -= delta
                // Puts the tool away before walking on.
                body.rest(delta, if (rest > 0.7f) (if (work[stop] == null && waves) Action.WAVE else actions[stop]) else Action.NONE)
                return
            }
            val dx = pathX[next] - gridX
            val dy = pathY[next] - gridY
            val distance = hypot(dx, dy)
            val job = work[next]
            if (distance < if (job != null) 0.08f else 0.22f) {
                stop = next
                next = (next + 1) % pathX.size
                if (job == null) {
                    // Only stops to greet the player now and then.
                    waves = MathUtils.random() < 0.3f
                    rest = if (waves) 3.4f else 0f
                    if (waves) body.lookTowards(-2f, -1f)
                } else {
                    rest = MathUtils.random(6f, 9f)
                    body.lookTowards(Iso.worldX(job.x - gridX, job.y - gridY), Iso.worldY(job.x - gridX, job.y - gridY))
                }
            } else {
                body.walk(Iso.worldX(dx, dy), Iso.worldY(dx, dy), 0.5f * GROUND, stops = job != null, delta)
                follow(body)
            }
        }

        override fun draw(batch: Batch) {
            if (here) body.draw(batch, x, y)
        }
    }

    /** A harvested crop that jumps up and is gone, with a few leaves. */
    private class Pop {
        var image: FarmImage? = null
        var x = 0f
        var y = 0f
        var time = 1f
    }

    /** Short text that floats up, such as "+3 Wheat". */
    private inner class FloatingText {
        val text = BitmapFontCache(images.title)
        var left = 0f
    }

    val area = Rectangle(
        Iso.worldX(map.center[0], map.center[1]) - map.size[0] / 2f,
        Iso.worldY(map.center[0], map.center[1]) - map.size[1] / 2f,
        map.size[0],
        map.size[1],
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
    private val babyIcon = images["chicken_leghorn"]
    private val shadow = images["shadow"]
    private val hammerIcon = images["icon_hammer"]
    private val coinIcon = images["icon_coin"]
    private val letterIcon = images["icon_letter"]
    private val truckIcon = images["icon_truck_order"]
    private val lanternIcon = images["icon_lantern"]
    private val plusPatch = images.patch("ui_green", 20)
    private val plusText = BitmapFontCache(images.title).apply {
        images.title.data.setScale(1.1f)
        setText("+", -50f, images.title.capHeight / 2f, 100f, Align.center, false)
        images.title.data.setScale(1f)
    }

    /** Spread evenly over the crown of the banyan. */
    private val lanternX = FloatArray(game.content.farmhands.size)
    private val lanternY = FloatArray(game.content.farmhands.size)

    // What only changes together with FarmGame.changes
    private var seenChanges = -1
    private var fieldForSale = -1
    private var canFillOrder = false

    /** When the next baby in the Breeding Barn is ready, in farm time. */
    private var nextBabyAt = Long.MAX_VALUE
    private val babyReady get() = game.state.farmMillis >= nextBabyAt

    private val plots = Array(map.plots.size) { CropPlot(it, map.plots[it][0], map.plots[it][1]) }
    private val buildings = Array(map.buildings.size) { map.buildings[it].let { b -> Building(b.id, b.x, b.y) } }

    /** By the index of the animal, null while it rests in the storage pasture. */
    private val beasts = ArrayList<Beast?>()
    private val visitors = Array(map.wanderers.size) {
        val place = map.wanderers[it]
        if (place.id == "chick") Wanderer(place.x, place.y, map.yards.getValue("chicken"), place.id, 0.3f) else Wanderer(place.x, place.y, map.yards.getValue("chicken"), place.id, 0.45f)
    }
    private val obstacles = map.areas.flatMap { (area, places) -> places.mapIndexed { index, place -> Obstacle(place, area, index) } }
    private val walkers = Array(map.walkers.size) { Walker(map.walkers[it]) }
    private val flowers = map.decorations.filter { it.id.startsWith("flowers") }
    private val flowerX = FloatArray(flowers.size) { Iso.worldX(flowers[it].x, flowers[it].y) }
    private val flowerY = FloatArray(flowers.size) { Iso.worldY(flowers[it].x, flowers[it].y) }
    private val trees = map.decorations.filter { it.id.startsWith("tree") }
    private val treeX = FloatArray(trees.size) { Iso.worldX(trees[it].x, trees[it].y) }
    private val treeY = FloatArray(trees.size) { Iso.worldY(trees[it].x, trees[it].y) }
    private val fixedThings: List<Thing> =
        plots.toList() + buildings + obstacles + visitors + walkers + map.decorations.map { Decoration(it) } + fences()

    /** Everything from back to front. */
    private var things: Array<Thing> = emptyArray()
    private val floating = Array(12) { FloatingText() }
    private var nextFloating = 0
    private val pops = Array(24) { Pop() }
    private var nextPop = 0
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

    init {
        val crown = images["banyan_tree"].let { it.height - it.anchorY }
        val golden = 2.399963f // the angle between the seeds of a sunflower
        for (i in lanternX.indices) {
            val far = sqrt((i + 0.5f) / lanternX.size)
            lanternX[i] = far * crown * 0.42f * MathUtils.cos(i * golden)
            lanternY[i] = crown * 0.6f + far * crown * 0.26f * MathUtils.sin(i * golden)
        }
    }

    private fun refresh() {
        seenChanges = game.changes
        val fields = game.state.plots.size
        fieldForSale = if (fields < minOf(game.fieldLimit(), plots.size)) fields else -1
        canFillOrder = game.state.orders.indices.any { game.orders.canFill(it) }
        for (building in buildings) building.refresh()
        for (walker in walkers) walker.refresh()
        refreshBeasts()
        nextBabyAt = game.state.pairs.indices.minOfOrNull { game.state.farmMillis + game.breeding.millisLeft(it) } ?: Long.MAX_VALUE
    }

    // Called every frame: do not create objects here.
    fun update(delta: Float) {
        if (game.changes != seenChanges) refresh()
        seconds += delta
        for (index in 0 until beasts.size) beasts[index]?.move(delta)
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
        for (pop in pops) pop.time += delta / POP_SECONDS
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
        val seenWidth = camera.viewportWidth * camera.zoom
        val seenHeight = camera.viewportHeight * camera.zoom
        images.drawGround(batch, area.x, area.y + area.height, camera.position.x - seenWidth / 2f, camera.position.y - seenHeight / 2f, seenWidth, seenHeight)
        for (plot in plots) plot.drawSoil(batch)
        for (thing in things) {
            if (abs(thing.x - camera.position.x) < halfWidth && thing.y < top && thing.y > bottom) thing.draw(batch)
        }
        drawPops(batch)
        drawFallingLeaves(batch)
        drawButterflies(batch)
        drawCloudShadows(batch)
        if (showSigns) for (thing in things) {
            if (abs(thing.x - camera.position.x) < halfWidth && thing.y < top && thing.y > bottom) thing.drawSign(batch)
        }
        for (item in floating) if (item.left > 0f) item.text.draw(batch)
    }

    private fun drawPops(batch: Batch) {
        for (pop in pops) {
            if (pop.time >= 1f) continue
            val t = pop.time
            val size = if (t < 0.4f) 1f + 0.5f * t else 1.2f * (1f - (t - 0.4f) / 0.6f)
            pop.image?.drawStretched(batch, pop.x, pop.y + 26f * MathUtils.sin(t * MathUtils.PI), size, size)
            val light = 1f - t
            batch.setColor(light, light, light, light)
            for (i in 0 until 7) {
                val far = (30f + 9f * (i % 3)) * t * 1.6f
                val turn = i * 0.9f + 0.4f
                fallingLeaf.drawTurned(batch, pop.x + far * MathUtils.cos(turn), pop.y + 14f + far * 0.6f * MathUtils.sin(turn) + 34f * t * (1f - t), 1.2f, 1.2f, i * 50f + t * 300f)
            }
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    /** Call when a crop was harvested. */
    fun popCrop(crop: String, plot: Int) {
        val pop = pops[nextPop]
        nextPop = (nextPop + 1) % pops.size
        pop.image = ripeCrops.getValue(crop)
        pop.x = plots[plot].x
        pop.y = plots[plot].y
        pop.time = 0f
    }

    /** Mostly to the right, with a stronger push now and then. */
    private fun gust(x: Float, y: Float): Float {
        val push = maxOf(0f, MathUtils.sin(seconds * 0.55f - x * 0.002f))
        return wind(x, y) * (0.7f + 0.6f * push) + 0.7f * push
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

    fun showTextAtAnimal(text: String, index: Int) = showText(text, animalX(index), animalY(index) + 10f)

    fun showTextAtBuilding(text: String, id: String) {
        val building = buildings.first { it.id == id }
        showText(text, building.x, building.y + building.image.height * 0.5f)
    }

    /** The player's field at this point, or -1. */
    fun plotAt(x: Float, y: Float): Int = map.plotAt(Iso.gridX(x, y), Iso.gridY(x, y)).let { if (it < game.state.plots.size) it else -1 }

    /** True at the place with the + sign. */
    fun isFieldForSaleAt(x: Float, y: Float): Boolean =
        fieldForSale >= 0 && map.plotAt(Iso.gridX(x, y), Iso.gridY(x, y)) == fieldForSale

    fun animalX(index: Int) = (beasts[index] as Thing).x

    fun animalY(index: Int) = beasts[index]!!.let { (it as Thing).y + it.tall * 0.4f }

    /** The nearest animal within easy reach of a finger, or -1. */
    fun animalAt(x: Float, y: Float): Int {
        var best = -1
        var bestDistance = 1f
        for (beast in beasts) {
            if (beast == null) continue
            val distance = hypot(animalX(beast.index) - x, (beast as Thing).y + beast.tall * 0.45f - y) / maxOf(30f, beast.tall * 0.5f)
            if (distance < bestDistance) {
                best = beast.index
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

    companion object {
        val GRASS = Color(0.42f, 0.60f, 0.20f, 1f)
        private const val LARGEST_IMAGE = 540f

        /** Height of the text on a building's sign. */
        private const val SIGN_TEXT = 68f

        /** How far the top of a plant leans in the wind. */
        private val SWAY = mapOf("tree" to 9f, "bush" to 3.5f, "sunflowers" to 8f, "flowers" to 4f, "tuft" to 5f)

        /** The length of one tile on the ground, in units. */
        private const val GROUND = 90.5f
        private const val POP_SECONDS = 0.45f
        private const val BABY_SIZE = 0.58f

        /** Hops of a rabbit in a second, and the share of a hop that it is in the air. */
        private const val HOPS = 1.7f
        private const val IN_AIR = 0.6f
    }
}
