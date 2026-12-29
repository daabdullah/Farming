package io.github.daabdullah.meadowfarm.core.figure

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The parts a figure can have. The names are the ones in figures.json, in lower case. */
enum class Part { BODY, HEAD, WING, ARM_REAR, HAND_REAR, ARM_FRONT, HAND_FRONT, THIGH_REAR, SHIN_REAR, FOOT_REAR, THIGH_FRONT, SHIN_FRONT, FOOT_FRONT }

/** A person or bird made of picture parts. All pictures look to the left. */
@Serializable
class FigureSpec(
    /** World units for one pixel of the sheet. */
    val scale: Float,
    /** How far one whole walk cycle (two steps) reaches on the ground. */
    val stride: Float,
    /** The part of the cycle in which a foot stays on the ground. */
    val stance: Float,
    /** How high a foot is lifted. */
    val lift: Float,
    /** How straight the legs are when standing. 1 is fully straight. */
    val reach: Float,
    /** From the ankle to the toes. */
    val foot: Float,
    /** 1 if the knee bends forwards, -1 if it bends backwards as in birds. */
    val knee: Int,
    val bird: Boolean,
    /** By [Side.key]. The straight views are optional. */
    val views: Map<String, View>,
    /** How big it is compared with a hen or a grown person. */
    val size: Float = 1f,
    /** The forearm with a closed hand, for holding things: "near" seen from outside, "far" from inside. */
    val grips: Map<String, Picture> = emptyMap(),
) {
    @Serializable
    class View(val order: List<String>, val parts: Map<String, Picture>, val joints: Map<String, List<Float>>)

    /**
     * Points are pixels on the [sheet]. The picture turns around [pivot]; the next part starts at [end].
     * [zoom] is for sheets that are drawn smaller; the joints use the zoom of the body.
     * [from] names the picture of another view, such as "front/head", that is used here too.
     */
    @Serializable
    class Picture(
        val pivot: List<Float>,
        val end: List<Float>? = null,
        val sole: Float? = null,
        val sheet: String? = null,
        val zoom: Float = 1f,
        val from: String? = null,
    )

    companion object {
        fun load(read: (String) -> String): Map<String, FigureSpec> = Json.decodeFromString(read("figures.json"))
    }
}
