package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/** Where everything stands, in farm grid positions. */
@Serializable
class FarmMap(
    val center: List<Float>,
    /** Centres of the field plots. */
    val plots: List<List<Float>>,
    /** Rectangles as x0, y0, x1, y1. Sides are whole tiles long. */
    val fences: List<List<Float>>,
    /** Where chickens walk, as x0, y0, x1, y1. */
    val yard: List<Float>,
    val buildings: List<Place>,
    val decorations: List<Place>,
    /** Animals that walk around the yard just for fun. */
    val wanderers: List<Place>,
    /** People who walk along a path, over and over. */
    val walkers: List<Walker>,
    /** Only used by the script that draws the ground, like [bare]. */
    val roads: List<List<List<Float>>>,
    /** Spots without grass, as x, y and radius. */
    val bare: List<List<Float>>,
) {
    @Serializable
    class Place(val id: String, val x: Float, val y: Float, val size: Float = 1f)

    @Serializable
    class Walker(val id: String, val path: List<List<Float>>)

    /** The plot at a grid position, or -1. */
    fun plotAt(gridX: Float, gridY: Float): Int {
        for (index in plots.indices) {
            val plot = plots[index]
            if (abs(gridX - plot[0]) < PLOT_SIZE / 2f && abs(gridY - plot[1]) < PLOT_SIZE / 2f) return index
        }
        return -1
    }

    companion object {
        const val PLOT_SIZE = 2f

        fun load(read: (String) -> String): FarmMap = Json.decodeFromString(read("map.json"))
    }
}
