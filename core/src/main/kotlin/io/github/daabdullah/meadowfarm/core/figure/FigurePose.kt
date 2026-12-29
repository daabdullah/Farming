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

/** What a figure is doing at one moment. */
class Motion {
    /** The place in the walk cycle, 0 to 1. The right foot touches the ground at 0. */
    var phase = 0f

    /** How long the steps are: 0 stands, 1 is a full step. */
    var pace = 0f

    /** How much the feet are lifted. Also when turning on the spot. */
    var stepping = 0f

    /** Where it looks on the ground, mirrored so that it goes left. */
    var heading = Heading.DOWN_LEFT
    var mirrored = false
    var action = Action.NONE

    /** How far it is into the [action], 0 to 1. */
    var amount = 0f
    var seconds = 0f
}

/**
 * Works out where each part of a figure goes. The limbs move in depth: forwards on the ground is a direction on the
 * screen that depends on the heading, so an arm that points at the player looks short.
 * The origin is the ground point below the body, x goes right and y up. Creates no objects after it is built.
 */
class FigurePose(private val spec: FigureSpec, view: FigureSpec.View, side: Side) {
    /** Where the pivot of each part is, how far it is turned (degrees, counter-clockwise) and how long it looks. */
    val x = FloatArray(COUNT)
    val y = FloatArray(COUNT)
    val angle = FloatArray(COUNT)
    val stretch = FloatArray(COUNT) { 1f }

    /** Where a carried thing hangs. */
    var gripX = 0f
        private set
    var gripY = 0f
        private set

    /** How the forearm with the closed hand lies, see [FigureSpec.grips]. */
    var gripAngle = 0f
        private set
    var gripStretch = 1f
        private set

    /** Whether the arm that carries is on the side of the player. */
    val gripNear get() = carryFront != back

    /** The arm that carries. It is always the left one of the person. */
    var carryFront = true
        private set

    private val back = side == Side.BACK || side == Side.BACK_STRAIGHT
    private val straightView = side == Side.FRONT_STRAIGHT || side == Side.BACK_STRAIGHT
    private val restAngle = FloatArray(COUNT)
    private val length = FloatArray(COUNT)
    private val ankle = FloatArray(2)

    // The closed hands: 0 far, 1 near
    private val fistAngle = FloatArray(2)
    private val fistLength = FloatArray(2)

    // Joints on the body, measured from its pivot
    private val neck = FloatArray(2)
    private val wing = FloatArray(2)
    private val shoulderX = FloatArray(2)
    private val shoulderY = FloatArray(2)
    private val hipX = FloatArray(2)
    private val hipY = FloatArray(2)
    private val standing: Float

    private var bodyX = 0f
    private var bodyY = 0f
    private var leanSin = 0f
    private var leanCos = 1f

    // One step forwards on the ground, as seen on the screen
    private var aheadX = 0f
    private var aheadY = 0f

    init {
        val picture = view.parts.getValue("body")
        val bodyScale = spec.scale * picture.zoom
        fun joint(name: String, xs: FloatArray, ys: FloatArray, at: Int) {
            val point = view.joints[name] ?: return
            xs[at] = (point[0] - picture.pivot[0]) * bodyScale
            ys[at] = (picture.pivot[1] - point[1]) * bodyScale
        }
        val pointX = FloatArray(1)
        val pointY = FloatArray(1)
        joint("neck", pointX, pointY, 0)
        neck[0] = pointX[0]
        neck[1] = pointY[0]
        joint("wing", pointX, pointY, 0)
        wing[0] = pointX[0]
        wing[1] = pointY[0]
        for ((at, name) in listOf("rear", "front").withIndex()) {
            joint("shoulder_$name", shoulderX, shoulderY, at)
            joint("hip_$name", hipX, hipY, at)
        }
        for ((name, part) in view.parts) {
            val index = Part.valueOf(name.uppercase()).ordinal
            val scale = spec.scale * part.zoom
            part.sole?.let { ankle[if (index == Part.FOOT_REAR.ordinal) 0 else 1] = (it - part.pivot[1]) * scale }
            val end = part.end ?: continue
            val dx = (end[0] - part.pivot[0]) * scale
            val dy = (part.pivot[1] - end[1]) * scale
            length[index] = hypot(dx, dy)
            restAngle[index] = atan2(dy, dx)
        }
        for ((at, name) in listOf("far", "near").withIndex()) {
            val fist = spec.grips[name] ?: continue
            val end = fist.end ?: continue
            val dx = (end[0] - fist.pivot[0]) * spec.scale * fist.zoom
            val dy = (fist.pivot[1] - end[1]) * spec.scale * fist.zoom
            fistLength[at] = hypot(dx, dy)
            fistAngle[at] = atan2(dy, dx)
        }
        standing = (length[Part.THIGH_FRONT.ordinal] + length[Part.SHIN_FRONT.ordinal]) * spec.reach + ankle[1] - hipY[1]
    }

    fun set(m: Motion) {
        aheadX = cos(m.heading)
        aheadY = sin(m.heading) * 0.5f
        // The part named "front" is the left limb of the person or the right one, depending on the view.
        val frontIsRight = back != m.mirrored
        carryFront = !frontIsRight
        val frontPhase = if (frontIsRight) m.phase else (m.phase + 0.5f) % 1f
        val rearPhase = (frontPhase + 0.5f) % 1f
        val turn = m.phase * TAU
        val calm = 1f - maxOf(m.pace, m.stepping)
        val breath = sin(m.seconds * 2.1f) * calm

        var lean = (if (spec.bird) 0f else 0.07f) * m.pace
        var squat = 0f
        when (m.action) {
            Action.PICK -> {
                lean += m.amount * (0.50f + 0.10f * sin(m.seconds * PICK_SPEED))
                squat = m.amount * 0.30f
            }
            Action.WATER -> lean += m.amount * 0.08f
            Action.PECK -> {
                lean += m.amount * (0.95f + 0.08f * sin(m.seconds * 11f))
                squat = m.amount * 0.08f
            }
            else -> Unit
        }
        // Seen from the front, bending forwards turns the picture less.
        lean *= minOf(1f, abs(aheadX) * 1.4f)
        // The weight goes over the foot on the ground.
        val sway = sin(turn) * (if (spec.bird) 1.1f else 1.0f) * maxOf(m.pace, m.stepping * 0.6f) * spec.size
        bodyX = sway * (if (frontIsRight) 1f else -1f) + (if (spec.bird) 0f else 0.7f * sin(m.seconds * 0.8f) * calm)
        val legs = length[Part.THIGH_FRONT.ordinal] + length[Part.SHIN_FRONT.ordinal]
        val nominal = standing - legs * (squat + 0.02f * m.pace)
        bodyY = minOf(nominal, highest(0, rearPhase, m), highest(1, frontPhase, m))
        lean += sin(turn) * (if (spec.bird) 0.07f else 0.025f) * m.pace * (if (frontIsRight) -1f else 1f)
        leanSin = sin(lean)
        leanCos = cos(lean)
        put(Part.BODY, bodyX, bodyY + 0.2f * breath * spec.size, lean, 1f)
        leg(0, rearPhase, m)
        leg(1, frontPhase, m)
        if (spec.bird) birdTop(m, lean) else personTop(m, frontPhase, rearPhase, lean, breath)
    }

    // Legs

    /** How far the foot is in front of its resting place, in strides. On the ground it goes back exactly as fast as the body goes forward. */
    private fun footAhead(phase: Float): Float {
        val half = spec.stance / 2f
        if (phase < spec.stance) return half - phase
        val t = (phase - spec.stance) / (1f - spec.stance)
        return -half + spec.stance * t * t * (3f - 2f * t)
    }

    /** How far the toes point down: up when the heel touches the ground, down when the foot pushes off. */
    private fun footPitch(phase: Float): Float {
        val heel = spec.stance * HEEL_DOWN
        val push = spec.stance * PUSH_OFF
        return when {
            phase < heel -> -TOES_UP * (1f - phase / heel)
            phase < push -> 0f
            phase < spec.stance -> ((phase - push) / (spec.stance - push)).let { TOES_DOWN * it * it }
            else -> ((phase - spec.stance) / (1f - spec.stance)).let { TOES_DOWN + (-TOES_UP - TOES_DOWN) * it * it * (3f - 2f * it) }
        }
    }

    /** The ankle above its place when the foot is flat. */
    private fun ankleUp(phase: Float, m: Motion): Float {
        val onToes = maxOf(0f, sin(footPitch(phase))) * spec.foot * m.pace
        if (phase < spec.stance) return onToes
        val t = (phase - spec.stance) / (1f - spec.stance)
        return onToes + sin(t * PI.toFloat()) * spec.lift * maxOf(m.pace, m.stepping)
    }

    /** The highest place for the body from which this leg still reaches its foot. */
    private fun highest(side: Int, phase: Float, m: Motion): Float {
        val leg = (length[THIGHS[side]] + length[SHINS[side]]) * 0.995f
        val ahead = footAhead(phase) * spec.stride * m.pace
        return ankle[side] + ankleUp(phase, m) + sqrt(maxOf(0f, leg * leg - ahead * ahead)) - hipY[side]
    }

    private fun leg(side: Int, phase: Float, m: Motion) {
        // The far leg stands a little higher on the screen.
        val near = if (straightView) 0f else if ((side == 1) != back) -1f else 1f
        val depth = near * abs(hipX[1] - hipX[0]) * 0.22f
        val a = length[THIGHS[side]]
        val b = length[SHINS[side]]
        val hip = bodyY + hipY[side]
        val footAhead = footAhead(phase) * spec.stride * m.pace
        val down = ankle[side] + ankleUp(phase, m) - hip
        val far = hypot(footAhead, down).coerceIn(abs(a - b) + 0.01f, (a + b) * 0.9999f)
        val straight = atan2(down, footAhead)
        val bend = acos(((a * a + far * far - b * b) / (2f * a * far)).coerceIn(-1f, 1f))
        val upper = straight + bend * spec.knee
        val kneeAhead = a * cos(upper)
        val kneeUp = a * sin(upper)
        // The hips move with the body, the feet stay.
        val hipAtX = bodyX + hipX[side]
        val hipAtY = hip + depth
        val kneeX = hipAtX - bodyX * 0.5f + kneeAhead * aheadX
        val endX = hipX[side] + far * cos(straight) * aheadX
        val endY = hipAtY + far * sin(straight) + far * cos(straight) * aheadY
        // Seen from straight ahead a lifted shin points away and would shrink to nothing. It keeps some length.
        val drawnKneeY = hipAtY + kneeUp + kneeAhead * aheadY
        val kneeY = if (straightView) maxOf(drawnKneeY, endY + b * SHORTEST_SHIN) else drawnKneeY
        limb(THIGHS[side], hipAtX, hipAtY, kneeX, kneeY)
        limb(SHINS[side], kneeX, kneeY, endX, endY)
        val foot = if (side == 0) Part.FOOT_REAR else Part.FOOT_FRONT
        put(foot, endX, endY, footPitch(phase) * maxOf(m.pace, m.stepping * 0.5f) * minOf(1f, abs(aheadX) * 1.4f), 1f)
    }

    // People

    private fun personTop(m: Motion, frontPhase: Float, rearPhase: Float, lean: Float, breath: Float) {
        arm(0, rearPhase, !carryFront, m, breath)
        arm(1, frontPhase, carryFront, m, breath)
        val nod = 0.02f * m.pace * cos(m.phase * TAU * 2f)
        val look = if (m.action == Action.PICK || m.action == Action.WATER) 0.12f * m.amount else 0f
        // The neck comes forward when the back bends, and the head stays more upright than the back.
        val ahead = if (m.action == Action.PICK) -1.2f * m.amount else 0f
        put(Part.HEAD, onBodyX(neck[0], neck[1]), onBodyY(neck[0], neck[1]) + 0.35f * breath + ahead, lean * 0.45f + nod + look, 1f)
    }

    /** Angles are measured from hanging straight down; forwards is positive. */
    private fun arm(side: Int, legPhase: Float, carries: Boolean, m: Motion, breath: Float) {
        // Each arm swings against the leg on its side, and the elbow bends when it comes forward.
        val swing = -cos(legPhase * TAU) * m.pace
        var upper = 0.36f * swing + 0.02f * breath
        var elbow = 0.20f + 0.18f * m.pace + 0.16f * swing
        var out = 0.10f
        when (m.action) {
            Action.CARRY, Action.WAVE -> if (carries) {
                // The basket hangs from the hand, so the arm moves little.
                upper = mix(upper, 0.06f + 0.12f * swing, m.amount)
                elbow = mix(elbow, 0.80f + 0.06f * swing, m.amount)
            } else if (m.action == Action.WAVE) {
                val wave = sin(m.seconds * 8.5f)
                upper = mix(upper, 2.30f + 0.06f * wave, m.amount)
                elbow = mix(elbow, 0.55f + 0.38f * wave, m.amount)
                out = mix(out, 0.45f, m.amount)
            }
            Action.WATER -> if (carries) {
                val move = sin(m.seconds * 1.7f)
                upper = mix(upper, 0.52f + 0.07f * move, m.amount)
                elbow = mix(elbow, 0.62f - 0.05f * move, m.amount)
            } else {
                upper = mix(upper, -0.10f, m.amount)
                elbow = mix(elbow, 0.45f, m.amount)
            }
            Action.PICK -> {
                // One hand after the other goes down to the plant and up to the basket.
                val reach = sin(m.seconds * PICK_SPEED + if (carries) PI.toFloat() else 0f)
                upper = mix(upper, 0.30f + 0.22f * reach, m.amount)
                elbow = mix(elbow, 0.62f - 0.48f * reach, m.amount)
            }
            else -> Unit
        }
        val outside = (if (shoulderX[side] < 0f) -1f else 1f) * out * (1f - 0.6f * abs(aheadX))
        // The shoulders turn against the hips.
        val twist = 1.4f * swing
        val fromX = onBodyX(shoulderX[side], shoulderY[side]) + twist * aheadX
        val fromY = onBodyY(shoulderX[side], shoulderY[side]) + twist * aheadY
        val a = length[ARMS[side]]
        val b = length[HANDS[side]]
        val elbowX = fromX + a * (sin(upper) * aheadX + outside)
        val elbowY = fromY + a * (-cos(upper) + sin(upper) * aheadY)
        val lower = upper + elbow
        val handX = elbowX + b * (sin(lower) * aheadX + outside * 0.4f)
        // From straight behind, a forearm that points away would shrink to nothing. Only a waving hand goes up.
        val hangs = straightView && (carries || m.action != Action.WAVE)
        val handUp = -cos(lower) + sin(lower) * aheadY
        val handY = elbowY + b * if (hangs) minOf(handUp, -SHORTEST_FOREARM) else handUp
        limb(ARMS[side], fromX, fromY, elbowX, elbowY)
        limb(HANDS[side], elbowX, elbowY, handX, handY)
        if (carries) {
            gripX = handX
            gripY = handY
            val fist = if (gripNear) 1 else 0
            if (fistLength[fist] > 0f) {
                gripAngle = Heading.wrap(atan2(handY - elbowY, handX - elbowX) - fistAngle[fist]) * DEGREES
                gripStretch = hypot(handX - elbowX, handY - elbowY) / fistLength[fist]
            }
        }
    }

    // Birds

    private fun birdTop(m: Motion, lean: Float) {
        // The head stays where it is while the body moves on, then darts forward. That happens at every step.
        val t = m.phase * 2f % 1f
        val hold = 0.7f
        val bob = if (t < hold) 0.5f - t / hold else ((t - hold) / (1f - hold)).let { -0.5f + it * it * (3f - 2f * it) }
        val ahead = bob * spec.stride * HEAD_BOB * m.pace
        val dip = if (m.action == Action.PECK) m.amount * (0.80f + 0.20f * sin(m.seconds * 11f)) else 0f
        val headX = onBodyX(neck[0], neck[1]) + ahead * aheadX - 0.8f * dip * spec.size
        val headY = onBodyY(neck[0], neck[1]) + ahead * aheadY - 2f * dip * spec.size
        val tilt = 0.10f * (1f - m.pace) * (sin(m.seconds * 1.7f) * 4f).coerceIn(-1f, 1f) * (1f - m.amount * if (m.action == Action.PECK) 1f else 0f)
        put(Part.HEAD, headX, headY, mix(lean * 0.3f, maxOf(lean, 1.2f * dip), dip) + tilt, 1f)
        val flap = if (m.action == Action.FLAP) m.amount * (0.55f + 0.45f * sin(m.seconds * 26f)) else 0.04f * m.pace * sin(m.phase * TAU * 2f)
        put(Part.WING, onBodyX(wing[0], wing[1]), onBodyY(wing[0], wing[1]), lean + 0.9f * flap, 1f)
    }

    private fun onBodyX(jx: Float, jy: Float) = bodyX + jx * leanCos - jy * leanSin

    private fun onBodyY(jx: Float, jy: Float) = bodyY + jx * leanSin + jy * leanCos

    private fun put(part: Part, px: Float, py: Float, turned: Float, long: Float) = put(part.ordinal, px, py, turned, long)

    private fun put(part: Int, px: Float, py: Float, turned: Float, long: Float) {
        x[part] = px
        y[part] = py
        angle[part] = turned * DEGREES
        stretch[part] = long
    }

    /** Lays a limb between two points on the screen. */
    private fun limb(part: Int, fromX: Float, fromY: Float, toX: Float, toY: Float) =
        put(part, fromX, fromY, Heading.wrap(atan2(toY - fromY, toX - fromX) - restAngle[part]), hypot(toX - fromX, toY - fromY) / length[part])

    /** Where the far end of a limb is now. */
    fun endX(part: Part) = x[part.ordinal] + length[part.ordinal] * stretch[part.ordinal] * cos(angle[part.ordinal] / DEGREES + restAngle[part.ordinal])

    fun endY(part: Part) = y[part.ordinal] + length[part.ordinal] * stretch[part.ordinal] * sin(angle[part.ordinal] / DEGREES + restAngle[part.ordinal])

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    companion object {
        /** The foot is flat on the ground between these parts of the time it stands. */
        const val HEEL_DOWN = 0.18f
        const val PUSH_OFF = 0.62f
        private const val TOES_UP = 0.30f
        private const val TOES_DOWN = 0.75f
        private const val SHORTEST_FOREARM = 0.5f
        private const val SHORTEST_SHIN = 0.5f
        private const val PICK_SPEED = 3.2f
        private const val HEAD_BOB = 0.26f
        private const val TAU = (2.0 * PI).toFloat()
        private const val DEGREES = (180.0 / PI).toFloat()
        private val COUNT = Part.entries.size
        private val THIGHS = intArrayOf(Part.THIGH_REAR.ordinal, Part.THIGH_FRONT.ordinal)
        private val SHINS = intArrayOf(Part.SHIN_REAR.ordinal, Part.SHIN_FRONT.ordinal)
        private val ARMS = intArrayOf(Part.ARM_REAR.ordinal, Part.ARM_FRONT.ordinal)
        private val HANDS = intArrayOf(Part.HAND_REAR.ordinal, Part.HAND_FRONT.ordinal)
    }
}
