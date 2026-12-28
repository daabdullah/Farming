package io.github.daabdullah.meadowfarm.core

/**
 * Converts between farm grid positions and flat world positions.
 * Grid x runs down-right and grid y runs down-left. World y points up.
 */
object Iso {
    const val TILE_WIDTH = 128f
    const val TILE_HEIGHT = 64f

    fun worldX(gridX: Float, gridY: Float): Float = (gridX - gridY) * TILE_WIDTH / 2f

    fun worldY(gridX: Float, gridY: Float): Float = -(gridX + gridY) * TILE_HEIGHT / 2f

    fun gridX(worldX: Float, worldY: Float): Float = worldX / TILE_WIDTH - worldY / TILE_HEIGHT

    fun gridY(worldX: Float, worldY: Float): Float = -worldX / TILE_WIDTH - worldY / TILE_HEIGHT
}
