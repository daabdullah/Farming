package io.github.daabdullah.meadowfarm.core.speedtest

import io.github.daabdullah.meadowfarm.core.Iso

/**
 * Converts farm grid positions to flat world positions.
 * Grid x runs down-right and grid y runs down-left. World y points up.
 */
object IsoGrid {
    const val SIZE = 24
    const val TILE_WIDTH = Iso.TILE_WIDTH
    const val TILE_HEIGHT = Iso.TILE_HEIGHT

    const val FARM_WIDTH = SIZE * TILE_WIDTH
    const val FARM_HEIGHT = SIZE * TILE_HEIGHT
    const val CENTER_X = 0f
    const val CENTER_Y = -FARM_HEIGHT / 2f

    fun worldX(gridX: Float, gridY: Float): Float = Iso.worldX(gridX, gridY)

    fun worldY(gridX: Float, gridY: Float): Float = Iso.worldY(gridX, gridY)

    /** Things with a larger depth are nearer to the player and are drawn later. */
    fun depth(gridX: Float, gridY: Float): Float = gridX + gridY
}
