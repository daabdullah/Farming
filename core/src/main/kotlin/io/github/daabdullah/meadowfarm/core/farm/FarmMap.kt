package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

/** Where everything stands, in farm grid positions. */
@Serializable
class FarmMap(
    val center: List<Float>,
    /** Width and height of the ground in world units. */
    val size: List<Float>,
    /** Centres of the field plots. */
    val plots: List<List<Float>>,
    /** Rectangles as x0, y0, x1, y1. Sides are whole tiles long. */
    val fences: List<List<Float>>,
    /** Where the animals of each type walk, as x0, y0, x1, y1. */
    val yards: Map<String, List<Float>>,
    /** The types of animals that have two legs. */
    val birds: List<String>,
    /** The types that hop instead of walking. */
    val hoppers: List<String>,
    /** On the farm these are drawn smaller than in the windows. */
    val animalSizes: Map<String, Float>,
    val buildings: List<Place>,
    /** The weeds, trees and rocks on each land area, in the order in which they are cleared. */
    val areas: Map<String, List<Place>>,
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

    /** Only seen once [farmhand] is home, if there is one. */
    @Serializable
    class Walker(val id: String, val path: List<List<Float>>, val farmhand: String? = null, val work: List<Work> = emptyList())

    /** What a walker does at stop number [at] of the path (water or pick), looking towards [x], [y]. */
    @Serializable
    class Work(val at: Int, val action: String, val x: Float, val y: Float)

    /** The field at a grid position, or -1. Also finds places that are not bought yet. */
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
