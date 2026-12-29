package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.MathUtils
import io.github.daabdullah.meadowfarm.core.figure.Action
import io.github.daabdullah.meadowfarm.core.figure.Facing
import io.github.daabdullah.meadowfarm.core.figure.FigurePose
import io.github.daabdullah.meadowfarm.core.figure.FigureSpec
import io.github.daabdullah.meadowfarm.core.figure.Part
import kotlin.math.abs
import kotlin.math.hypot

/** How somebody on the farm looks and moves. Steps are in world units, y goes up. */
abstract class Body {
    protected val facing = Facing(left = MathUtils.randomBoolean())

    /** Turns towards something without walking. */
    fun lookTowards(dx: Float, dy: Float) = facing.towards(dx, dy)

    /** [pace] is 1 at full speed and less when starting or stopping. */
    abstract fun walk(dx: Float, dy: Float, pace: Float, delta: Float)

    abstract fun rest(delta: Float, action: Action)

    abstract fun draw(batch: Batch, x: Float, y: Float)
}

/** Made of turning parts, see figures.json. Creates no objects after it is built. */
class Figure(images: FarmImages, name: String, private val spec: FigureSpec) : Body() {
    private class Look(images: FarmImages, name: String, spec: FigureSpec, view: String) {
        private val parts = spec.views.getValue(view)
        val pose = FigurePose(spec, parts)
        val order = IntArray(parts.order.size) { Part.valueOf(parts.order[it].uppercase()).ordinal }
        val pictures = Array(order.size) { images["fig_${name}_${view}_${parts.parts.getValue(parts.order[it]).picture ?: parts.order[it]}"] }
    }

    private val front = Look(images, name, spec, "front")
    private val back = Look(images, name, spec, "back")
    private val shadow = images["shadow"]
    private val basket = images["fig_basket"]
    private val can = images["fig_watering_can"]
    private val drop = images["icon_drop"]
    private var phase = MathUtils.random(1f)
    private var pace = 0f
    private var dirX = -0.894f
    private var dirY = -0.447f
    private var action = Action.NONE
    private var amount = 0f
    private var seconds = MathUtils.random(20f)

    override fun walk(dx: Float, dy: Float, pace: Float, delta: Float) {
        val distance = hypot(dx, dy)
        if (distance > 0f) {
            dirX = dx / distance
            dirY = dy / distance
            facing.towards(dx, dy)
        }
        // Short steps when slow, so the feet stay put on the ground.
        this.pace = pace.coerceIn(0.3f, 1f)
        phase = (phase + distance / (spec.stride * this.pace)) % 1f
        act(if (spec.bird) Action.NONE else Action.CARRY, delta)
    }

    override fun rest(delta: Float, action: Action) {
        pace = maxOf(0f, pace - delta * 5f)
        act(if (action == Action.NONE && !spec.bird) Action.CARRY else action, delta)
    }

    /** One action ends before the next one starts. */
    private fun act(next: Action, delta: Float) {
        seconds = (seconds + delta) % 1000f
        facing.update(delta)
        if (action != next) {
            amount -= delta * 4f
            if (amount <= 0f) {
                amount = 0f
                action = next
            }
        } else {
            amount = minOf(1f, amount + delta * 4f)
        }
    }

    override fun draw(batch: Batch, x: Float, y: Float) {
        val look = if (facing.front) front else back
        val pose = look.pose
        val side = if (facing.left) 1f else -1f
        val wide = side * facing.width
        val smooth = amount * amount * (3f - 2f * amount)
        pose.set(phase, pace, dirX * side, dirY, action, smooth, seconds)
        if (spec.bird) shadow.drawStretched(batch, x + 2f, y, 1.05f, 0.36f) else shadow.drawStretched(batch, x + 3f, y, 1.35f, 0.46f)
        // From behind, the body hides what is carried in front.
        val held = !spec.bird && action != Action.PICK && amount > 0.05f
        if (held && !facing.front) drawHeld(batch, pose, x, y, wide)
        for (i in look.order.indices) {
            val part = look.order[i]
            if (held && facing.front && part == Part.HAND_FRONT.ordinal) drawHeld(batch, pose, x, y, wide)
            look.pictures[i].drawTurned(batch, x + pose.x[part] * wide, y + pose.y[part], wide / FINE, 1f / FINE, pose.angle[part] * side)
        }
        if (action == Action.PICK) {
            val away = if (facing.front) -5f else 6f
            basket.drawTurned(batch, x - 21f * wide, y + away + 20f, wide / FINE, 1f / FINE, 0f)
        }
    }

    private fun drawHeld(batch: Batch, pose: FigurePose, x: Float, y: Float, wide: Float) {
        val side = if (wide < 0f) -1f else 1f
        val gripX = x + pose.gripX * wide
        val gripY = y + pose.gripY
        if (action != Action.WATER) {
            basket.drawTurned(batch, gripX, gripY + 1f, wide / FINE, 1f / FINE, 4f * pace * MathUtils.sin(phase * MathUtils.PI2) * side)
            return
        }
        can.drawTurned(batch, gripX, gripY + 1f, wide / FINE, 1f / FINE, amount * (24f + 3f * MathUtils.sin(seconds * 2.6f)) * side)
        if (amount < 0.9f) return
        for (i in 0 until DROPS) {
            val t = (seconds * 1.9f + i.toFloat() / DROPS) % 1f
            val spread = abs(i % 3 - 1) * 2.5f + i % 2 * 2f
            drop.drawIcon(batch, gripX - (14f + spread + 9f * t) * wide, gripY - 15f - 6f * t - 24f * t * t, 5.5f)
        }
    }

    private companion object {
        /** The pictures of the parts have twice the detail. */
        const val FINE = 2f
        const val DROPS = 8
    }
}

/** The older kind: one picture for each moment. They have only one side, so they are mirrored. */
class PictureBody(images: FarmImages, name: String, private val stride: Float, private val pecks: Boolean, private val looksLeft: Boolean) : Body() {
    private val frames = Array(if (pecks) PECK + 2 else PECK) { images["${name}_$it"] }
    private var walked = MathUtils.random(stride)
    private var walking = false
    private var action = Action.NONE
    private var seconds = 0f

    override fun walk(dx: Float, dy: Float, pace: Float, delta: Float) {
        facing.towards(dx, dy)
        facing.update(delta)
        walked = (walked + hypot(dx, dy)) % stride
        walking = true
    }

    override fun rest(delta: Float, action: Action) {
        facing.update(delta)
        walking = false
        this.action = action
        seconds = (seconds + delta) % 1000f
    }

    override fun draw(batch: Batch, x: Float, y: Float) {
        val picture = when {
            walking -> frames[1 + (walked / stride * WALK_FRAMES).toInt().coerceAtMost(WALK_FRAMES - 1)]
            pecks && action == Action.PECK -> frames[PECK + (seconds * 4f).toInt() % 2]
            else -> frames[0]
        }
        picture.drawStretched(batch, x, y, if (facing.left == looksLeft) facing.width else -facing.width, 1f)
    }

    private companion object {
        /** Picture 0 stands, 1 to 8 walk, 9 and 10 bend down. */
        const val WALK_FRAMES = 8
        const val PECK = 9
    }
}
