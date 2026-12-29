package io.github.daabdullah.meadowfarm.core.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

enum class Action { NONE, CARRY, WATER, PICK, WAVE, PECK, FLAP }

/**
 * Works out where each part of a figure goes. The origin is the ground point below the body, x goes right and y up.
 * The figure looks left; whoever draws it mirrors it. Creates no objects after it is built.
 */
class FigurePose(private val spec: FigureSpec, view: FigureSpec.View) {
    /** Where the pivot of each part is, by [Part.ordinal], and how far it is turned (degrees, counter-clockwise). */
    val x = FloatArray(Part.entries.size)
    val y = FloatArray(Part.entries.size)
    val angle = FloatArray(Part.entries.size)

    /** Where a carried thing hangs. */
    var gripX = 0f
        private set
    var gripY = 0f
        private set

    private val restAngle = FloatArray(Part.entries.size)
    private val length = FloatArray(Part.entries.size)
    private val sole = FloatArray(Part.entries.size)

    // Joints on the body, measured from its pivot
    private val neckX: Float
    private val neckY: Float
    private val wingX: Float
    private val wingY: Float
    private val shoulderX = FloatArray(2)
    private val shoulderY = FloatArray(2)
    private val hipX = FloatArray(2)
    private val hipY = FloatArray(2)
    private val standing: Float

    // The body after leaning
    private var bodyX = 0f
    private var bodyY = 0f
    private var leanSin = 0f
    private var leanCos = 1f

    init {
        val body = view.parts.getValue("body").pivot
        val bodyScale = spec.scale * view.parts.getValue("body").zoom
        fun jointX(name: String) = view.joints[name]?.let { (it[0] - body[0]) * bodyScale } ?: 0f
        fun jointY(name: String) = view.joints[name]?.let { (body[1] - it[1]) * bodyScale } ?: 0f
        neckX = jointX("neck")
        neckY = jointY("neck")
        wingX = jointX("wing")
        wingY = jointY("wing")
        for ((side, name) in SIDES.withIndex()) {
            shoulderX[side] = jointX("shoulder_$name")
            shoulderY[side] = jointY("shoulder_$name")
            hipX[side] = jointX("hip_$name")
            hipY[side] = jointY("hip_$name")
        }
        for ((name, picture) in view.parts) {
            val part = Part.valueOf(name.uppercase()).ordinal
            val end = picture.end ?: continue
            val scale = spec.scale * picture.zoom
            val dx = (end[0] - picture.pivot[0]) * scale
            val dy = (picture.pivot[1] - end[1]) * scale
            length[part] = hypot(dx, dy)
            restAngle[part] = atan2(dy, dx)
            sole[part] = ((picture.sole ?: end[1]) - end[1]) * scale
        }
        val leg = length[Part.THIGH_FRONT.ordinal] + length[Part.SHIN_FRONT.ordinal]
        standing = leg * spec.reach + sole[Part.SHIN_FRONT.ordinal] - hipY[1]
    }

    /**
     * [phase] is the place in the walk cycle (0 to 1) and [pace] how long the steps are: 0 stands, 1 is a full step.
     * [dirX] and [dirY] are the walking direction on the screen, already mirrored so that it goes left.
     * [amount] says how far the figure is into [action] (0 to 1) and [seconds] keeps running.
     */
    fun set(phase: Float, pace: Float, dirX: Float, dirY: Float, action: Action, amount: Float, seconds: Float) {
        val turn = phase * TAU
        val breath = sin(seconds * 2.1f) * (1f - pace)
        var lean = 0.045f * pace
        when (action) {
            Action.PICK -> lean += amount * (0.72f + 0.20f * sin(seconds * 3.4f))
            Action.WATER -> lean += amount * 0.10f
            Action.PECK -> lean += amount * (0.95f + 0.08f * sin(seconds * 11f))
            else -> Unit
        }
        bodyX = 0f
        // The hips go as low as the longer step needs, so both feet can reach the ground.
        val nominal = standing - spec.bounce * pace * (1f + cos(turn * 2f))
        bodyY = minOf(nominal, highest(0, phase, pace, dirX, dirY), highest(1, (phase + 0.5f) % 1f, pace, dirX, dirY))
        // Birds rock a little from side to side.
        if (spec.bird) lean += 0.09f * pace * sin(turn) else lean += 0.05f * pace * sin(turn)
        leanSin = sin(lean)
        leanCos = cos(lean)
        place(Part.BODY, bodyX, bodyY + 0.25f * breath * spec.size, lean)

        leg(0, phase, pace, dirX, dirY)
        leg(1, (phase + 0.5f) % 1f, pace, dirX, dirY)
        if (spec.bird) birdTop(phase, pace, dirX, action, amount, seconds, lean) else personTop(turn, pace, action, amount, seconds, lean, breath)
    }

    private fun leg(side: Int, phase: Float, pace: Float, dirX: Float, dirY: Float) {
        val thigh = if (side == 0) Part.THIGH_REAR else Part.THIGH_FRONT
        val shin = if (side == 0) Part.SHIN_REAR else Part.SHIN_FRONT
        // The hips stay level when the upper body leans.
        val fromX = bodyX + hipX[side]
        val fromY = bodyY + hipY[side]
        val step = footOffset(phase) * spec.stride * pace
        val toX = hipX[side] + dirX * step
        val toY = sole[shin.ordinal] + dirY * step + footLift(phase) * spec.lift * pace
        val a = length[thigh.ordinal]
        val b = length[shin.ordinal]
        val dx = toX - fromX
        val dy = toY - fromY
        val far = hypot(dx, dy).coerceIn(abs(a - b) + 0.01f, (a + b) * 0.9999f)
        val straight = atan2(dy, dx)
        val bend = acos(((a * a + far * far - b * b) / (2f * a * far)).coerceIn(-1f, 1f))
        // Looking left, a knee that bends forwards moves clockwise from the leg, which points down.
        val upper = straight - bend * spec.knee
        val kneeX = fromX + a * cos(upper)
        val kneeY = fromY + a * sin(upper)
        point(thigh, fromX, fromY, upper)
        point(shin, kneeX, kneeY, atan2(fromY + far * sin(straight) - kneeY, fromX + far * cos(straight) - kneeX))
    }

    /** The highest place for the body from which this leg still reaches its foot. */
    private fun highest(side: Int, phase: Float, pace: Float, dirX: Float, dirY: Float): Float {
        val thigh = if (side == 0) Part.THIGH_REAR else Part.THIGH_FRONT
        val shin = if (side == 0) Part.SHIN_REAR else Part.SHIN_FRONT
        val leg = (length[thigh.ordinal] + length[shin.ordinal]) * 0.995f
        val step = footOffset(phase) * spec.stride * pace
        val across = dirX * step
        return sole[shin.ordinal] + dirY * step + footLift(phase) * spec.lift * pace +
            sqrt(maxOf(0f, leg * leg - across * across)) - hipY[side]
    }

    /** How far the foot is in front of its resting place, in strides. On the ground it goes back exactly as fast as the body goes forward. */
    private fun footOffset(phase: Float): Float {
        val half = spec.stance / 2f
        if (phase < spec.stance) return half - phase
        val t = (phase - spec.stance) / (1f - spec.stance)
        return -half + spec.stance * t * t * (3f - 2f * t)
    }

    private fun footLift(phase: Float): Float =
        if (phase < spec.stance) 0f else sin((phase - spec.stance) / (1f - spec.stance) * PI.toFloat())

    private fun personTop(turn: Float, pace: Float, action: Action, amount: Float, seconds: Float, lean: Float, breath: Float) {
        val swing = 0.42f * pace * cos(turn)
        // The arms swing against the legs. Angles are measured from straight down, forwards is positive.
        var rearArm = 0.10f - swing + 0.02f * breath
        var rearHand = rearArm + 0.12f + 0.16f * pace
        var frontArm = -0.10f + swing + 0.02f * breath
        var frontHand = frontArm + 0.18f + 0.22f * pace
        when (action) {
            Action.CARRY -> {
                frontArm = mix(frontArm, 0.05f + swing * 0.2f, amount)
                frontHand = mix(frontHand, 0.55f + swing * 0.2f, amount)
            }
            Action.WATER -> {
                val move = 0.07f * sin(seconds * 2.6f)
                frontArm = mix(frontArm, 0.40f + move, amount)
                frontHand = mix(frontHand, 1.05f + move, amount)
                rearArm = mix(rearArm, 0.30f + move, amount)
                rearHand = mix(rearHand, 0.75f + move, amount)
            }
            Action.WAVE -> {
                rearArm = mix(rearArm, 2.05f, amount)
                rearHand = mix(rearHand, 2.75f + 0.45f * sin(seconds * 9f), amount)
                frontArm = mix(frontArm, 0.05f, amount)
                frontHand = mix(frontHand, 0.55f, amount)
            }
            Action.PICK -> {
                val reach = sin(seconds * 3.4f)
                frontArm = mix(frontArm, 0.40f + 0.35f * reach, amount)
                frontHand = mix(frontHand, 0.55f + 0.45f * reach, amount)
                rearArm = mix(rearArm, 0.40f - 0.35f * reach, amount)
                rearHand = mix(rearHand, 0.55f - 0.45f * reach, amount)
            }
            else -> Unit
        }
        arm(0, rearArm, rearHand)
        arm(1, frontArm, frontHand)
        // The head stays nearly level, and looks around when there is nothing to do.
        val look = 0.08f * sin(seconds * 1.3f) * (1f - pace) + 0.04f * pace * sin(turn * 2f)
        place(Part.HEAD, onBodyX(neckX, neckY), onBodyY(neckX, neckY) + 0.4f * breath, lean * 0.55f + look)
    }

    private fun arm(side: Int, upper: Float, lower: Float) {
        val arm = if (side == 0) Part.ARM_REAR else Part.ARM_FRONT
        val hand = if (side == 0) Part.HAND_REAR else Part.HAND_FRONT
        val fromX = onBodyX(shoulderX[side], shoulderY[side])
        val fromY = onBodyY(shoulderX[side], shoulderY[side])
        val elbowX = fromX - length[arm.ordinal] * sin(upper)
        val elbowY = fromY - length[arm.ordinal] * cos(upper)
        point(arm, fromX, fromY, DOWN - upper)
        point(hand, elbowX, elbowY, DOWN - lower)
        if (side == 1) {
            gripX = elbowX - length[hand.ordinal] * sin(lower)
            gripY = elbowY - length[hand.ordinal] * cos(lower)
        }
    }

    private fun birdTop(phase: Float, pace: Float, dirX: Float, action: Action, amount: Float, seconds: Float, lean: Float) {
        // The head stays where it is while the body moves on, then darts forward. That happens at every step.
        val t = phase * 2f % 1f
        val hold = 0.7f
        val bob = if (t < hold) 0.5f - t / hold else ((t - hold) / (1f - hold)).let { -0.5f + it * it * (3f - 2f * it) }
        var headX = onBodyX(neckX, neckY) + dirX * bob * spec.stride * HEAD_BOB * pace
        var headY = onBodyY(neckX, neckY)
        var turned = 0f
        if (action == Action.PECK) {
            val dip = amount * (0.72f + 0.28f * sin(seconds * 11f))
            turned = 1.25f * dip
            headX -= 0.8f * dip * spec.size
            headY -= 2f * dip * spec.size
        } else {
            // Short quick looks, as hens do.
            turned = 0.10f * (1f - pace) * quick(sin(seconds * 1.7f))
        }
        place(Part.HEAD, headX, headY, turned)
        val flap = if (action == Action.FLAP) amount * (0.55f + 0.45f * sin(seconds * 26f)) else 0.03f * pace * sin(phase * TAU * 2f)
        place(Part.WING, onBodyX(wingX, wingY), onBodyY(wingX, wingY), lean + 0.9f * flap)
    }

    private fun quick(value: Float) = (value * 4f).coerceIn(-1f, 1f)

    private fun onBodyX(jx: Float, jy: Float) = bodyX + jx * leanCos - jy * leanSin

    private fun onBodyY(jx: Float, jy: Float) = bodyY + jx * leanSin + jy * leanCos

    private fun place(part: Part, px: Float, py: Float, turned: Float) {
        x[part.ordinal] = px
        y[part.ordinal] = py
        angle[part.ordinal] = turned * DEGREES
    }

    /** Turns a limb so that its other end lies in this direction. */
    private fun point(part: Part, px: Float, py: Float, direction: Float) = place(part, px, py, direction - restAngle[part.ordinal])

    /** Where the far end of a limb is now. */
    fun endX(part: Part) = x[part.ordinal] + length[part.ordinal] * cos(angle[part.ordinal] / DEGREES + restAngle[part.ordinal])

    fun endY(part: Part) = y[part.ordinal] + length[part.ordinal] * sin(angle[part.ordinal] / DEGREES + restAngle[part.ordinal])

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    private companion object {
        val SIDES = listOf("rear", "front")
        const val TAU = (2.0 * PI).toFloat()
        const val DOWN = (-PI / 2.0).toFloat()
        const val DEGREES = (180.0 / PI).toFloat()
        const val HEAD_BOB = 0.3f
    }
}
