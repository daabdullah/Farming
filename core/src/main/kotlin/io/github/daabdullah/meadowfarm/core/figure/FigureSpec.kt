package io.github.daabdullah.meadowfarm.core.figure

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The parts a figure can have. The names are the ones in figures.json, in lower case. */
enum class Part { BODY, HEAD, WING, ARM_REAR, HAND_REAR, ARM_FRONT, HAND_FRONT, THIGH_REAR, SHIN_REAR, THIGH_FRONT, SHIN_FRONT }

/** A person or bird made of picture parts. All pictures look to the left. */
@Serializable
class FigureSpec(
    /** World units for one pixel of the sheet. */
    val scale: Float,
    /** How far one whole walk cycle (two steps) reaches, in world units. */
    val stride: Float,
    /** The part of the cycle in which a foot stays on the ground. */
    val stance: Float,
    /** How high a foot is lifted. */
    val lift: Float,
    /** How far the body goes up and down. */
    val bounce: Float,
    /** How straight the legs are when standing. 1 is fully straight. */
    val reach: Float,
    /** 1 if the knee bends forwards, -1 if it bends backwards as in birds. */
    val knee: Int,
    val bird: Boolean,
    /** "front" and, if there are pictures from behind, "back". */
    val views: Map<String, View>,
    /** How big it is compared with a hen or a grown person. */
    val size: Float = 1f,
) {
    @Serializable
    class View(val sheet: String, val order: List<String>, val parts: Map<String, Picture>, val joints: Map<String, List<Float>>)

    /** Points are pixels on the sheet. [zoom] is for parts from a [sheet] that is drawn smaller; the joints use the zoom of the body. The picture turns around [pivot]; the next part starts at [end]. */
    @Serializable
    class Picture(val pivot: List<Float>, val end: List<Float>? = null, val sole: Float? = null, val picture: String? = null, val sheet: String? = null, val zoom: Float = 1f)

    companion object {
        fun load(read: (String) -> String): Map<String, FigureSpec> = Json.decodeFromString(read("figures.json"))
    }
}
