package io.github.daabdullah.meadowfarm.core.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos

/** The sides from which a figure can be seen. The straight ones are only passed while turning. */
enum class Side(val key: String, val angle: Float) {
    FRONT("front", -135f), FRONT_STRAIGHT("front_straight", -90f), BACK_STRAIGHT("back_straight", 90f), BACK("back", 135f)
}

/**
 * Where a figure looks, as an angle on the ground in radians: 0 is right on the screen, a quarter turn is away from the player.
 * It turns at a limited speed, and the head turns before the body.
 */
class Heading(var body: Float = DOWN_LEFT) {
    var head = body
        private set

    /** How fast it turns now, in radians a second. */
    var turning = 0f
        private set

    /** Turns towards [target]. [glance] is how far the head looks to the side of it. */
    fun update(target: Float, speed: Float, glance: Float, delta: Float) {
        val left = difference(target, body)
        // Slows down at the end of the turn.
        val step = (left * minOf(1f, delta * 9f)).coerceIn(-speed * delta, speed * delta)
        body = wrap(body + step)
        turning = if (delta > 0f) abs(step) / delta else 0f
        val wanted = (difference(target, body) * 1.6f + glance).coerceIn(-NECK, NECK)
        val now = difference(head, body).coerceIn(-NECK, NECK)
        head = wrap(body + now + (wanted - now) * minOf(1f, delta * 8f))
    }

    companion object {
        const val DOWN_LEFT = (-0.75 * PI).toFloat()
        private const val PI_F = PI.toFloat()

        /** How far the head can turn on the body. */
        const val NECK = 0.95f

        /** The way of a step on the screen (y goes up). The ground is seen from the side, so depth counts double. */
        fun of(dx: Float, dy: Float) = atan2(dy * 2f, dx)

        fun wrap(angle: Float): Float {
            var a = angle
            while (a > PI_F) a -= 2f * PI_F
            while (a < -PI_F) a += 2f * PI_F
            return a
        }

        fun difference(to: Float, from: Float) = wrap(to - from)

        /** The nearest of the four diagonal directions, in which figures look best when they stand. */
        fun diagonal(angle: Float): Float {
            val up = if (angle >= 0f) 1f else -1f
            return up * (if (cos(angle) < 0f) 0.75f else 0.25f) * PI_F
        }
    }
}

/** Picks the picture for an angle. It keeps the old one a little longer, so it never flickers between two. */
class SideView(private val hasFront: Boolean, private val hasBack: Boolean) {
    var side = Side.FRONT
        private set
    var mirrored = false
        private set

    fun pick(angle: Float) {
        val degrees = angle * 57.29578f
        val front = if (abs(degrees) < 6f || abs(degrees) > 174f) side.angle < 0f else degrees < 0f
        val straight = abs(abs(degrees) - 90f)
        val was = side == Side.FRONT_STRAIGHT || side == Side.BACK_STRAIGHT
        val isStraight = (if (front) hasFront else hasBack) && straight < if (was) 26f else 19f
        if (isStraight) {
            side = if (front) Side.FRONT_STRAIGHT else Side.BACK_STRAIGHT
            mirrored = false
            return
        }
        // Nearly straight and no picture for it: stay on the old side.
        if (straight > 6f || was) mirrored = cos(angle) > 0f
        side = if (front) Side.FRONT else Side.BACK
    }
}
