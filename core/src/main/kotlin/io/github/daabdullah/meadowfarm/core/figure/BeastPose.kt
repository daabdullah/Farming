package io.github.daabdullah.meadowfarm.core.figure

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Works out how the parts of an animal on four legs lie. Each part has up to three bones. A bone is six numbers that
 * bring a pixel of the picture to its place: x' = b0 * x + b1 * y + b2 and y' = b3 * x + b4 * y + b5.
 * Places are in pixels of the body picture, y goes up, and 0, 0 is the ground below the body. Creates no objects after it is built.
 */
class BeastPose(private val spec: BeastSpec) {
    val bones = Array(BeastPart.entries.size) { FloatArray(BONES * 6) }

    /** The ankles, by the first four [BeastPart]s. */
    val ankleX = FloatArray(4)
    val ankleY = FloatArray(4)

    /** How long the body looks: 1 from the side. */
    var long = 1f
        private set

    // What it does now
    var phase = 0f
    var pace = 0f

    /** How much the feet are lifted, also when it turns on the spot. */
    var stepping = 0f

    /** Lowers the head to the grass, 0 to 1. */
    var graze = 0f

    /** How far the head looks to the side of the body, in radians. */
    var glance = 0f
    var seconds = 0f

    /** Small bites, swing of the tail and weight on one side, all about -1 to 1. */
    var chew = 0f
    var tail = 0f
    var shift = 0f

    private var aheadX = -1f
    private var aheadY = 0f
    private var shear = 0f
    private var bodyUp = 0f
    private var bend = 0f

    /** [heading] as in [Heading], mirrored so that it goes left. */
    fun set(heading: Float, back: Boolean) {
        val view = spec.views.getValue(if (back) "back" else "front")
        aheadX = minOf(0f, cos(heading))
        aheadY = sin(heading) * 0.5f
        val side = -aheadX
        // The side of the body gets shorter and slants when it turns away, as the side of a box does.
        long = (side / DRAWN_SIDE).coerceIn(SHORTEST, 1.08f)
        val slope = (-aheadY / maxOf(side, 0.3f)).coerceIn(-STEEPEST, STEEPEST) * minOf(1f, side / 0.45f)
        shear = (slope - view.slope) * 0.75f

        bodyUp = 0f
        var lowest = 0f
        for (leg in 0 until 4) lowest = minOf(lowest, room(leg))
        bodyUp = lowest + 0.8f * shift
        val breath = 1f + 0.006f * sin(seconds * 1.7f)

        for (leg in 0 until 4) leg(leg)
        // The body rocks a little from the shoulders to the hips.
        val rock = 0.012f * pace * sin(phase * TAU * 2f)
        bone(BeastPart.BODY, 0, long, 0f, -spec.origin[0] * long, (shear + rock) * long, -breath, spec.origin[1] * breath + bodyUp - spec.origin[0] * (shear + rock) * long)
        // The front of the body bends down with the neck when it grazes.
        bend = 0.55f * graze * graze * (3f - 2f * graze)
        val b = bones[BeastPart.BODY.ordinal]
        val c = cos(bend)
        val s = sin(bend)
        val turnX = b[0] * spec.withers[0] + b[1] * spec.withers[1] + b[2]
        val turnY = b[3] * spec.withers[0] + b[4] * spec.withers[1] + b[5]
        bone(BeastPart.BODY, 1, c * b[0] - s * b[3], c * b[1] - s * b[4], c * (b[2] - turnX) - s * (b[5] - turnY) + turnX,
            s * b[0] + c * b[3], s * b[1] + c * b[4], s * (b[2] - turnX) + c * (b[5] - turnY) + turnY)
        view.rump?.let { onBody(BeastPart.RUMP, it, rock) }
        head(view.head, back)
        tail(view.tail, rock)
    }

    private fun bodyX(x: Float) = (x - spec.origin[0]) * long

    private fun bodyY(x: Float, y: Float) = spec.origin[1] - y + bodyX(x) * shear + bodyUp

    // Legs

    private fun limb(leg: Int) = if (leg == 0 || leg == 2) spec.fore else spec.hind

    /** A walking cow puts down a hind foot and then the front foot of the same side. */
    private fun phaseOf(leg: Int) = (phase + LEG_PHASE[leg]) % 1f

    private fun footAhead(at: Float): Float {
        val half = spec.stance / 2f
        if (at < spec.stance) return half - at
        val t = (at - spec.stance) / (1f - spec.stance)
        return -half + spec.stance * t * t * (3f - 2f * t)
    }

    private fun lifted(at: Float, limb: BeastSpec.Limb): Float {
        if (at < spec.stance) return 0f
        return sin((at - spec.stance) / (1f - spec.stance) * PI.toFloat()) * limb.lift * maxOf(pace, stepping)
    }

    private fun upper(limb: BeastSpec.Limb) = hypot(limb.knee[0] - limb.hip[0], limb.knee[1] - limb.hip[1]) * limb.zoom

    private fun lower(limb: BeastSpec.Limb) = hypot(limb.ankle[0] - limb.knee[0], limb.ankle[1] - limb.knee[1]) * limb.zoom

    private fun standing(limb: BeastSpec.Limb) = (limb.ankle[1] - limb.hip[1]) * limb.zoom

    /** How far the body has to sink so that this leg still reaches its foot. */
    private fun room(leg: Int): Float {
        val limb = limb(leg)
        val at = phaseOf(leg)
        val ahead = footAhead(at) * spec.stride * pace
        val reach = (upper(limb) + lower(limb)) * 0.998f
        return sqrt(maxOf(0f, reach * reach - ahead * ahead)) + lifted(at, limb) - standing(limb)
    }

    private fun leg(leg: Int) {
        val limb = limb(leg)
        val at = phaseOf(leg)
        // From the near legs to the far legs. In the pictures the body is turned a little to the player.
        // From behind no picture shows the wide rump, so there the far legs stay closer to the near ones.
        val sideX = spec.wide * aheadY * if (aheadY > 0f) 0.6f else 2f
        val sideY = spec.wide * -aheadX * 0.5f
        val drawnX = spec.wide * -DRAWN_FRONT
        val far = leg < 2
        val hipX = bodyX(limb.at[0]) + (drawnX * (if (aheadY > 0f) -0.3f else 1f) - sideX) / 2f + if (far) sideX else 0f
        val hipY = bodyY(limb.at[0], limb.at[1]) + if (far) sideY else 0f
        val ahead = footAhead(at) * spec.stride * pace
        val up = lifted(at, limb)
        // The foot under the hip when it stands
        val restX = hipX + (limb.ankle[0] - limb.hip[0]) * limb.zoom * RESTS
        val restY = hipY - bodyUp - standing(limb)
        val a = upper(limb)
        val b = lower(limb)
        val down = restY + up - hipY
        val reach = hypot(ahead, down).coerceIn(abs(a - b) + 0.01f, (a + b) * 0.9999f)
        val straight = atan2(down, ahead)
        val bend = acos(((a * a + reach * reach - b * b) / (2f * a * reach)).coerceIn(-1f, 1f))
        val turned = straight + if (limb.forwards) bend else -bend
        val kneeAhead = a * cos(turned)
        val kneeX = hipX + (restX - hipX) * 0.5f + kneeAhead * aheadX
        val kneeY = hipY + a * sin(turned) + kneeAhead * aheadY
        val endX = restX + ahead * aheadX
        val endY = restY + up + ahead * aheadY
        ankleX[leg] = endX
        ankleY[leg] = endY
        val part = BeastPart.entries[leg]
        between(part, 0, limb.hip, limb.knee, limb.zoom, hipX, hipY, kneeX, kneeY)
        between(part, 1, limb.knee, limb.ankle, limb.zoom, kneeX, kneeY, endX, endY)
        // The hoof stays flat, and hangs down when the leg is in the air.
        val t = if (at < spec.stance) 0f else (at - spec.stance) / (1f - spec.stance)
        val push = if (at < spec.stance) maxOf(0f, (at / spec.stance - 0.8f) / 0.2f) * 0.35f else 0.35f + 0.5f * sin(t * PI.toFloat()) - 0.35f * t
        turned(part, 2, limb.ankle, limb.zoom, endX, endY, push * maxOf(pace, stepping * 0.7f) * side())
    }

    private fun side() = minOf(1f, -aheadX * 1.4f)

    // Head and tail

    private fun onBody(part: BeastPart, piece: BeastSpec.Piece, rock: Float) {
        val x = bodyX(piece.at[0])
        val y = bodyY(piece.at[0], piece.at[1]) + x * rock
        bone(part, 0, piece.zoom * long, 0f, x - piece.pivot[0] * piece.zoom * long, shear * piece.zoom * long, -piece.zoom, y + (piece.pivot[1] - piece.pivot[0] * shear * long) * piece.zoom)
    }

    /** The neck stays on the body, the head turns and goes down. In between the picture stretches. */
    private fun head(piece: BeastSpec.Piece, back: Boolean) {
        val b = bones[BeastPart.BODY.ordinal]
        val x = b[6] * piece.at[0] + b[7] * piece.at[1] + b[8]
        val y = b[9] * piece.at[0] + b[10] * piece.at[1] + b[11]
        val nod = 0.035f * pace * sin(phase * TAU * 2f + 0.8f) + 0.015f * sin(seconds * 0.9f) * (1f - graze)
        val bite = 0.035f * chew
        val low = graze * graze * (3f - 2f * graze)
        turned(BeastPart.HEAD, 0, piece.pivot, piece.zoom, x, y, bend * (if (back) 0.4f else 1f) + nod * 0.4f)
        turned(BeastPart.HEAD, 1, piece.pivot, piece.zoom, x - 8f * low + 9f * sin(glance), y - 52f * low, 0.72f * low + nod + bite)
    }

    /** Each piece of the tail follows the one above it a little later. */
    private fun tail(piece: BeastSpec.Piece, rock: Float) {
        var x = bodyX(piece.at[0])
        var y = bodyY(piece.at[0], piece.at[1]) + x * rock
        var from = piece.pivot
        var angle = 0f
        for (i in 0..piece.bends.size) {
            angle += TAIL_SWING[i] * (tail * 1.5f + 0.15f * sin(seconds * 1.3f - i * 0.75f)) + 0.03f * pace * sin(phase * TAU - i)
            turned(BeastPart.TAIL, i, from, piece.zoom, x, y, angle)
            if (i == piece.bends.size) break
            val to = piece.bends[i]
            val b = bones[BeastPart.TAIL.ordinal]
            x = b[i * 6] * to[0] + b[i * 6 + 1] * to[1] + b[i * 6 + 2]
            y = b[i * 6 + 3] * to[0] + b[i * 6 + 4] * to[1] + b[i * 6 + 5]
            from = to
        }
    }

    // Bones

    private fun bone(part: BeastPart, at: Int, b0: Float, b1: Float, b2: Float, b3: Float, b4: Float, b5: Float) {
        val b = bones[part.ordinal]
        val i = at * 6
        b[i] = b0
        b[i + 1] = b1
        b[i + 2] = b2
        b[i + 3] = b3
        b[i + 4] = b4
        b[i + 5] = b5
    }

    /** Puts [from] at [x], [y] and turns the picture around it, counter-clockwise. */
    private fun turned(part: BeastPart, at: Int, from: List<Float>, zoom: Float, x: Float, y: Float, angle: Float) {
        val c = cos(angle) * zoom
        val s = sin(angle) * zoom
        bone(part, at, c, s, x - c * from[0] - s * from[1], s, -c, y - s * from[0] + c * from[1])
    }

    /** Lays the picture so that [from] and [to] are at the two given places. */
    private fun between(part: BeastPart, at: Int, from: List<Float>, to: List<Float>, zoom: Float, x: Float, y: Float, endX: Float, endY: Float) {
        val length = hypot(to[0] - from[0], to[1] - from[1])
        val ux = (to[0] - from[0]) / length
        val uy = (to[1] - from[1]) / length
        val alongX = (endX - x) / length
        val alongY = (endY - y) / length
        val seen = maxOf(0.001f, hypot(alongX, alongY))
        val acrossX = zoom * alongY / seen
        val acrossY = -zoom * alongX / seen
        val b0 = ux * alongX - uy * acrossX
        val b1 = uy * alongX + ux * acrossX
        val b3 = ux * alongY - uy * acrossY
        val b4 = uy * alongY + ux * acrossY
        bone(part, at, b0, b1, x - b0 * from[0] - b1 * from[1], b3, b4, y - b3 * from[0] - b4 * from[1])
    }

    companion object {
        const val BONES = 3

        /** The heading from which the pictures are drawn. There no picture is pressed or slanted. */
        val AS_DRAWN = atan2(-0.516f, -0.857f)

        /** In the pictures the animal looks to the left and a little to the player. */
        private const val DRAWN_SIDE = 0.86f
        private const val DRAWN_FRONT = 0.51f
        private const val SHORTEST = 0.56f
        private const val STEEPEST = 0.42f

        /** How much of the crooked shape of a leg stays when it stands. */
        private const val RESTS = 1f
        private const val TAU = (2.0 * PI).toFloat()
        val LEG_PHASE = floatArrayOf(0.25f, 0.5f, 0.75f, 0f)
        private val TAIL_SWING = floatArrayOf(0.10f, 0.16f, 0.22f)
    }
}
