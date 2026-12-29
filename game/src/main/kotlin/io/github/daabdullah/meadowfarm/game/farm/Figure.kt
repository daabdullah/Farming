package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.MathUtils
import io.github.daabdullah.meadowfarm.core.figure.Action
import io.github.daabdullah.meadowfarm.core.figure.FigurePose
import io.github.daabdullah.meadowfarm.core.figure.FigureSpec
import io.github.daabdullah.meadowfarm.core.figure.Heading
import io.github.daabdullah.meadowfarm.core.figure.Motion
import io.github.daabdullah.meadowfarm.core.figure.Part
import io.github.daabdullah.meadowfarm.core.figure.Side
import io.github.daabdullah.meadowfarm.core.figure.SideView
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A person or bird made of moving parts, see figures.json. It turns while it walks, so its way is a curve.
 * Creates no objects after it is built.
 */
class Figure(images: FarmImages, name: String, private val spec: FigureSpec) {
    /** The pictures for one side. Some sides only have a head, for looking around. */
    private class Look(images: FarmImages, name: String, spec: FigureSpec, side: Side, view: FigureSpec.View) {
        private fun picture(images: FarmImages, name: String, side: Side, view: FigureSpec.View, part: String): FarmImage {
            val from = view.parts.getValue(part).from ?: "${side.key}/$part"
            return images["fig_${name}_${from.replace('/', '_')}"]
        }

        val pose = if ("body" in view.parts) FigurePose(spec, view, side) else null
        val order = IntArray(view.order.size) { Part.valueOf(view.order[it].uppercase()).ordinal }
        val pictures = Array(order.size) { picture(images, name, side, view, view.order[it]) }
        val head = if ("head" in view.parts) picture(images, name, side, view, "head") else null
    }

    private val looks = Array(Side.entries.size) { i -> Side.entries[i].let { side -> spec.views[side.key]?.let { Look(images, name, spec, side, it) } } }
    private val bodyView = SideView(looks[Side.FRONT_STRAIGHT.ordinal]?.pose != null, looks[Side.BACK_STRAIGHT.ordinal]?.pose != null)
    private val headView = SideView(looks[Side.FRONT_STRAIGHT.ordinal]?.head != null, looks[Side.BACK_STRAIGHT.ordinal]?.head != null)
    private val shadow = images["shadow"]
    private val basket = images["fig_basket"]
    private val can = images["fig_watering_can"]
    private val gripNear = if ("near" in spec.grips) images["fig_${name}_grip_near"] else null
    private val gripFar = if ("far" in spec.grips) images["fig_${name}_grip_far"] else null
    private val white = images["white"]
    private val puff = images["smoke"]

    private val heading = Heading(Side.entries.filter { it == Side.FRONT || it == Side.BACK }.random().let { it.angle * MathUtils.degreesToRadians })
    private val motion = Motion().apply {
        phase = MathUtils.random(1f)
        seconds = MathUtils.random(20f)
    }
    private var pace = 0f
    private var lookAt = heading.body
    private var glance = 0f
    private var glanceLeft = 1f

    // The picture that was shown before, while the new one appears
    private var shownSide = Side.FRONT
    private var shownMirrored = false
    private var oldSide = Side.FRONT
    private var oldMirrored = false
    private var fade = 1f

    /** The step of the last call of [walk], in world units. */
    var stepX = 0f
        private set
    var stepY = 0f
        private set

    /** Turns to something as soon as it stands. */
    fun lookTowards(dx: Float, dy: Float) {
        lookAt = Heading.of(dx, dy)
    }

    /** Walks towards a point that is [dx], [dy] away. [speed] is in units on the ground a second. With [stops] it slows down there. */
    fun walk(dx: Float, dy: Float, speed: Float, stops: Boolean, delta: Float) {
        val target = Heading.of(dx, dy)
        val away = hypot(dx, dy * 2f)
        val straight = maxOf(0f, cos(Heading.difference(target, heading.body)))
        val wanted = straight * if (stops) minOf(1f, 0.25f + away / 45f) else 1f
        pace += (wanted - pace).coerceIn(-delta * 4f, delta * 2.2f)
        heading.update(target, if (spec.bird) 6.5f else 3.6f, 0f, delta)
        val moved = speed * pace * delta
        stepX = cos(heading.body) * moved
        stepY = sin(heading.body) * 0.5f * moved
        // Short steps when slow, so the feet stay put on the ground.
        motion.pace = pace.coerceIn(0.25f, 1f)
        step(moved, delta)
        lookAt = Heading.diagonal(heading.body)
        act(if (spec.bird) Action.NONE else Action.CARRY, delta)
    }

    fun rest(delta: Float, action: Action) {
        pace = 0f
        motion.pace = maxOf(0f, motion.pace - delta * 4f)
        val busy = action != Action.NONE && action != Action.CARRY
        glanceLeft -= delta
        if (glanceLeft <= 0f) {
            glanceLeft = MathUtils.random(0.7f, 2.2f)
            glance = if (MathUtils.randomBoolean(0.45f)) 0f else MathUtils.random(-1f, 1f)
        }
        heading.update(lookAt, if (spec.bird) 6.5f else 3.6f, if (busy) 0f else glance, delta)
        step(0f, delta)
        act(if (action == Action.NONE && !spec.bird) Action.CARRY else action, delta)
    }

    private fun step(moved: Float, delta: Float) {
        // Turning needs steps too.
        val onSpot = heading.turning * delta * (1f - pace) * 0.22f
        motion.phase = (motion.phase + moved / (spec.stride * maxOf(motion.pace, 0.25f)) + onSpot) % 1f
        motion.stepping = maxOf(motion.pace, minOf(0.8f, heading.turning * 0.35f))
    }

    /** One action ends before the next one starts. */
    private fun act(next: Action, delta: Float) {
        motion.seconds = (motion.seconds + delta) % 1000f
        if (motion.action != next) {
            motion.amount = maxOf(0f, motion.amount - delta * 2.6f)
            // The basket stays on the arm when somebody waves.
            if (motion.amount == 0f || (motion.action == Action.CARRY && next == Action.WAVE)) motion.action = next
        } else {
            motion.amount = minOf(1f, motion.amount + delta * 2.6f)
        }
        bodyView.pick(heading.body)
        headView.pick(heading.head)
        if (bodyView.side != shownSide || bodyView.mirrored != shownMirrored) {
            oldSide = shownSide
            oldMirrored = shownMirrored
            shownSide = bodyView.side
            shownMirrored = bodyView.mirrored
            fade = 0f
        }
        fade = minOf(1f, fade + delta / FADE_SECONDS)
    }

    fun draw(batch: Batch, x: Float, y: Float) {
        if (spec.bird) shadow.drawStretched(batch, x + 2f * spec.size, y, 1.25f * spec.size, 0.42f * spec.size) else shadow.drawStretched(batch, x + 3f, y, 1.6f, 0.55f)
        if (motion.pace > 0.3f && pace > 0f) drawDust(batch, x, y)
        if (motion.action == Action.WATER) drawWetGround(batch, x, y)
        if (fade < 1f) drawSide(batch, x, y, oldSide, oldMirrored, 1f)
        drawSide(batch, x, y, shownSide, shownMirrored, fade)
    }

    private fun drawSide(batch: Batch, x: Float, ground: Float, side: Side, mirrored: Boolean, light: Float) {
        val look = looks[side.ordinal] ?: return
        val pose = look.pose ?: return
        val action = motion.action
        val amount = motion.amount
        val smooth = amount * amount * (3f - 2f * amount)
        motion.mirrored = mirrored
        motion.heading = if (mirrored) Heading.wrap(MathUtils.PI - heading.body) else heading.body
        motion.amount = smooth
        pose.set(motion)
        motion.amount = amount
        // A flapping bird hops.
        val y = if (action == Action.FLAP) ground + smooth * 9f * spec.size * kotlin.math.abs(MathUtils.sin(motion.seconds * 9f)) else ground
        val way = if (mirrored) -1f else 1f
        val hand = if (pose.carryFront) Part.HAND_FRONT.ordinal else Part.HAND_REAR.ordinal
        batch.setColor(light, light, light, light)
        if (action == Action.PICK && !spec.bird) {
            basket.drawTurned(batch, x + cos(heading.body) * 26f + sin(heading.body) * 11f, y + sin(heading.body) * 13f - cos(heading.body) * 5f + 20f, way / FINE, 1f / FINE, 0f)
        }
        for (i in look.order.indices) {
            val part = look.order[i]
            val holds = part == hand && !spec.bird && action != Action.PICK && amount > 0.05f
            // The closed hand goes over the handle.
            if (holds) drawHeld(batch, pose, x, y, way)
            val fist = if (!holds) null else if (pose.gripNear) gripNear else gripFar
            if (fist != null) {
                fist.drawTurned(batch, x + pose.x[part] * way, y + pose.y[part], way / FINE, pose.gripStretch / FINE, pose.gripAngle * way)
            } else if (part == Part.HEAD.ordinal) {
                drawHead(batch, x, y, look, pose, way)
            } else {
                look.pictures[i].drawTurned(batch, x + pose.x[part] * way, y + pose.y[part], way / FINE, pose.stretch[part] / FINE, pose.angle[part] * way)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /** The head may already look to another side than the body. */
    private fun drawHead(batch: Batch, x: Float, y: Float, body: Look, pose: FigurePose, bodyWay: Float) {
        val other = looks[headView.side.ordinal]?.head
        val picture = other ?: body.head ?: return
        val way = if (other == null) bodyWay else if (headView.mirrored) -1f else 1f
        val head = Part.HEAD.ordinal
        picture.drawTurned(batch, x + pose.x[head] * bodyWay, y + pose.y[head], way / FINE, 1f / FINE, pose.angle[head] * bodyWay)
    }

    private fun drawHeld(batch: Batch, pose: FigurePose, x: Float, y: Float, way: Float) {
        val gripX = x + pose.gripX * way
        val gripY = y + pose.gripY
        if (motion.action != Action.WATER) {
            // Swings a little later than the arm.
            val swing = 7f * motion.pace * MathUtils.sin(motion.phase * MathUtils.PI2 - 0.9f)
            basket.drawTurned(batch, gripX, gripY + 2.5f, way / FINE, 1f / FINE, swing)
            return
        }
        val tilt = pourTilt()
        can.drawTurned(batch, gripX, gripY + 1.5f, way / FINE, 1f / FINE, tilt * way)
        if (motion.amount < 0.95f) return
        val a = tilt * MathUtils.degreesToRadians
        val roseX = gripX + (ROSE_X * cos(a) - ROSE_Y * sin(a)) * way
        val roseY = gripY + 1.5f + ROSE_X * sin(a) + ROSE_Y * cos(a)
        drawWater(batch, roseX, roseY, maxOf(6f, roseY - y - sin(heading.body) * 12f))
    }

    private fun pourTilt() = motion.amount * (27f + 4f * MathUtils.sin(motion.seconds * 1.7f))

    /** Many thin drops that fall in a bow. Each one is a short line along its way. */
    private fun drawWater(batch: Batch, roseX: Float, roseY: Float, high: Float) {
        val aheadX = cos(heading.body)
        val aheadY = sin(heading.body) * 0.5f
        for (i in 0 until DROPS) {
            val t = (motion.seconds * 1.9f + i * 0.7549f) % 1f
            val jet = i * 0.5698f % 1f * 6f - 3f
            val reach = 11f + (i * 5 % 7) * 1.1f
            val wide = jet * (0.9f + 2.9f * t)
            val fall = high * (0.10f * t + 0.90f * t * t)
            val dropX = roseX + aheadX * reach * t - aheadY * wide
            val dropY = roseY + aheadY * reach * t + aheadX * wide * 0.5f - fall
            val downX = aheadX * reach
            val downY = aheadY * reach - high * (0.10f + 1.80f * t)
            val turn = MathUtils.atan2(downY, downX) * MathUtils.radiansToDegrees - 90f
            val light = 0.62f
            batch.setColor(0.70f * light, 0.88f * light, light, light)
            white.drawTurned(batch, dropX, dropY, 0.6f / white.width, (2f + 3f * t) / white.height, turn)
            if (i % 3 == 0) {
                // The splash of an earlier drop
                val s = t
                val fading = 0.8f * (1f - s)
                batch.setColor(0.75f * fading, 0.90f * fading, fading, fading)
                puff.drawStretched(batch, roseX + aheadX * reach - aheadY * jet * 3.8f, roseY + aheadY * reach + aheadX * jet * 1.9f - high + 1.5f * s, 0.05f + 0.09f * s, 0.03f + 0.04f * s)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawWetGround(batch: Batch, x: Float, y: Float) {
        val light = 0.7f * motion.amount
        batch.setColor(light, light, light, light)
        shadow.drawStretched(batch, x + cos(heading.body) * 42f, y + sin(heading.body) * 21f, 1.1f, 0.5f)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    /** Every step raises a little dust behind the foot. */
    private fun drawDust(batch: Batch, x: Float, y: Float) {
        val t = motion.phase * 2f % 1f
        val light = 0.30f * (1f - t) * motion.pace
        batch.setColor(light, light * 0.86f, light * 0.62f, light)
        val size = ((if (spec.bird) 0.10f else 0.17f) + 0.22f * t) * spec.size
        val back = (8f + 10f * t) * spec.size
        puff.drawStretched(batch, x - cos(heading.body) * back, y - sin(heading.body) * 0.5f * back + 4f * t, size, size * 0.7f)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private companion object {
        /** The pictures of the parts have twice the detail. */
        const val FINE = 2f
        const val DROPS = 70
        const val FADE_SECONDS = 0.09f

        /** From the handle of the watering can to the holes where the water comes out. */
        const val ROSE_X = -14.9f
        const val ROSE_Y = -8.3f
    }
}
