package io.github.daabdullah.meadowfarm.core.speedtest

/**
 * Converts farm grid positions to flat world positions.
 * Grid x runs down-right and grid y runs down-left. World y points up.
 */
object IsoGrid {
    const val SIZE = 24
    const val TILE_WIDTH = 128f
    const val TILE_HEIGHT = 64f

    const val FARM_WIDTH = SIZE * TILE_WIDTH
    const val FARM_HEIGHT = SIZE * TILE_HEIGHT
    const val CENTER_X = 0f
    const val CENTER_Y = -FARM_HEIGHT / 2f

    fun worldX(gridX: Float, gridY: Float): Float = (gridX - gridY) * TILE_WIDTH / 2f

    fun worldY(gridX: Float, gridY: Float): Float = -(gridX + gridY) * TILE_HEIGHT / 2f

    /** Things with a larger depth are nearer to the player and are drawn later. */
    fun depth(gridX: Float, gridY: Float): Float = gridX + gridY
}
