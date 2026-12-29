package io.github.daabdullah.meadowfarm.core.figure

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The parts of an animal on four legs. "Near" is the side of the player. */
enum class BeastPart { FORE_FAR, HIND_FAR, FORE_NEAR, HIND_NEAR, TAIL, BODY, RUMP, HEAD }

/**
 * An animal on four legs, made of picture parts, see beasts.json. All pictures look to the left.
 * Points are pixels of the picture of the part. The body is the measure: other parts have a [Limb.zoom] or [Piece.zoom].
 */
@Serializable
class BeastSpec(
    /** World units for one pixel of the body. */
    val scale: Float,
    /** The point of the body picture that is above the middle of the feet, and how high the ground is in that picture. */
    val origin: List<Float>,
    /** Where the front of the body bends down when it grazes, and the part that bends, as in [Piece.neck]. */
    val withers: List<Float>,
    val chest: List<Float>,
    /** How far one round of all four legs reaches on the ground, in pixels of the body. */
    val stride: Float,
    /** The part of the round in which a foot stays on the ground. */
    val stance: Float,
    /** The space between the left and the right legs. */
    val wide: Float,
    val fore: Limb,
    val hind: Limb,
    /** "front" is seen from the front left and "back" from the back left. */
    val views: Map<String, View>,
) {
    /** A leg. It turns at [hip] and bends at [knee] and [ankle]. [at] is where the hip is on the body. */
    @Serializable
    class Limb(val hip: List<Float>, val knee: List<Float>, val ankle: List<Float>, val sole: Float, val at: List<Float>, val zoom: Float, val lift: Float, val forwards: Boolean)

    /**
     * [pivot] of this picture lies on [at] of the body. [bends] are the points where it bends.
     * [neck] is a circle x, y, inner and outer radius: inside it the picture stays on the body, outside it moves with the head.
     */
    @Serializable
    class Piece(val pivot: List<Float>, val at: List<Float>, val zoom: Float = 1f, val bends: List<List<Float>> = emptyList(), val neck: List<Float> = emptyList())

    /** [slope] is how much the body in the picture rises towards its tail. */
    @Serializable
    class View(val slope: Float, val head: Piece, val tail: Piece, val rump: Piece? = null)

    companion object {
        fun load(read: (String) -> String): Map<String, BeastSpec> = Json.decodeFromString(read("beasts.json"))
    }
}
