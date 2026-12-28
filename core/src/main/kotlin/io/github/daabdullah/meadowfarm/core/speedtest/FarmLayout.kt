package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.random.Random

/**
 * A made-up farm, already sorted from back to front.
 *
 * A building fills one tile. Everything else fills a quarter of a tile, so
 * nothing overlaps on the ground and sorting by the centre point is correct.
 */
class FarmLayout private constructor(
    val sprites: Array<FarmSprite>,
    val gridX: FloatArray,
    val gridY: FloatArray,
    /** Order in which animals get animated, or -1 for things that never move. */
    val animationRank: IntArray,
    private val soil: BooleanArray,
) {
    val size: Int get() = sprites.size
    val worldX = FloatArray(size) { IsoGrid.worldX(gridX[it], gridY[it]) }
    val worldY = FloatArray(size) { IsoGrid.worldY(gridX[it], gridY[it]) }

    fun isSoil(tileX: Int, tileY: Int): Boolean = soil[tileY * IsoGrid.SIZE + tileX]

    private class Placed(val sprite: FarmSprite, val x: Float, val y: Float)

    companion object {
        val SPRITE_COUNTS = listOf(300, 600, 1000)

        private const val BUILDING_SHARE = 0.05f
        private const val TREE_SHARE = 0.20f
        private const val ANIMAL_SHARE = 0.28f

        fun generate(count: Int, seed: Int = 1): FarmLayout {
            val random = Random(seed)
            val tiles = (0 until IsoGrid.SIZE * IsoGrid.SIZE).shuffled(random)
            val buildings = (count * BUILDING_SHARE).toInt()
            val trees = (count * TREE_SHARE).toInt()
            val animals = (count * ANIMAL_SHARE).toInt()
            val crops = count - buildings - trees - animals
            val quarters = tiles.drop(buildings).flatMap { tile -> (0..3).map { tile * 4 + it } }.shuffled(random)
            require(count >= 0 && count - buildings <= quarters.size) { "Too many sprites for the farm: $count" }

            val soil = BooleanArray(tiles.size)
            val placed = ArrayList<Placed>(count)
            for (tile in tiles.take(buildings)) {
                placed += Placed(
                    pick(SpriteKind.BUILDING, random),
                    tile % IsoGrid.SIZE + 0.5f,
                    tile / IsoGrid.SIZE + 0.5f,
                )
            }
            for (index in 0 until count - buildings) {
                val tile = quarters[index] / 4
                val quarter = quarters[index] % 4
                val kind = when {
                    index < crops -> SpriteKind.CROP
                    index < crops + trees -> SpriteKind.TREE
                    else -> SpriteKind.ANIMAL
                }
                if (kind == SpriteKind.CROP) soil[tile] = true
                placed += Placed(
                    pick(kind, random),
                    tile % IsoGrid.SIZE + 0.25f + 0.5f * (quarter % 2),
                    tile / IsoGrid.SIZE + 0.25f + 0.5f * (quarter / 2),
                )
            }
            placed.sortWith(compareBy({ IsoGrid.depth(it.x, it.y) }, { it.x }))

            val ranks = (0 until animals).shuffled(random).iterator()
            return FarmLayout(
                sprites = Array(count) { placed[it].sprite },
                gridX = FloatArray(count) { placed[it].x },
                gridY = FloatArray(count) { placed[it].y },
                animationRank = IntArray(count) {
                    if (placed[it].sprite.kind == SpriteKind.ANIMAL) ranks.next() else -1
                },
                soil = soil,
            )
        }

        private fun pick(kind: SpriteKind, random: Random): FarmSprite =
            FarmSprite.entries.filter { it.kind == kind }.random(random)
    }
}
