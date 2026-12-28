package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class FarmLayoutTest {
    private val layouts = FarmLayout.SPRITE_COUNTS.map { FarmLayout.generate(it) }

    @Test
    fun hasTheRequestedNumberOfSpritesAndEveryKind() {
        assertEquals(listOf(300, 600, 1000), layouts.map { it.size })
        for (layout in layouts) {
            assertEquals(SpriteKind.entries.toSet(), layout.sprites.map { it.kind }.toSet())
        }
    }

    @Test
    fun drawsFromBackToFront() {
        for (layout in layouts) {
            for (i in 1 until layout.size) {
                assertTrue(layout.worldY[i] <= layout.worldY[i - 1], "Sprite $i is out of order")
            }
        }
    }

    @Test
    fun nothingIsDrawnBeforeSomethingItStandsInFrontOf() {
        for (layout in layouts) {
            for (first in 0 until layout.size) {
                for (second in first + 1 until layout.size) {
                    // "first" is drawn first, so it must not be fully in front of "second".
                    val gapX = (layout.gridX[first] - half(layout, first)) - (layout.gridX[second] + half(layout, second))
                    val gapY = (layout.gridY[first] - half(layout, first)) - (layout.gridY[second] + half(layout, second))
                    val sharesX = sharesRange(layout.gridX, layout, first, second)
                    val sharesY = sharesRange(layout.gridY, layout, first, second)
                    val inFront = (gapX >= 0f && (gapY >= 0f || sharesY)) || (gapY >= 0f && sharesX)
                    assertTrue(!inFront, "Sprites $first and $second are in the wrong order")
                }
            }
        }
    }

    @Test
    fun nothingOverlapsOrLeavesTheFarm() {
        for (layout in layouts) {
            val used = HashSet<Pair<Int, Int>>()
            for (i in 0 until layout.size) {
                val h = half(layout, i)
                for (qx in ((layout.gridX[i] - h) * 2).toInt() until ((layout.gridX[i] + h) * 2).toInt()) {
                    for (qy in ((layout.gridY[i] - h) * 2).toInt() until ((layout.gridY[i] + h) * 2).toInt()) {
                        assertTrue(qx in 0 until IsoGrid.SIZE * 2 && qy in 0 until IsoGrid.SIZE * 2)
                        assertTrue(used.add(qx to qy), "Quarter tile $qx,$qy is used twice")
                    }
                }
            }
        }
    }

    @Test
    fun everyQualityAnimatesItsFullNumberOfAnimals() {
        for (layout in layouts) {
            for (quality in Quality.entries) {
                val animated = layout.animationRank.count { it in 0 until quality.animatedSprites }
                assertEquals(quality.animatedSprites, animated)
            }
        }
    }

    @Test
    fun sameSeedGivesTheSameFarm() {
        val again = FarmLayout.generate(300)
        assertContentEquals(layouts[0].sprites, again.sprites)
        assertContentEquals(layouts[0].worldX, again.worldX)
    }

    @Test
    fun rejectsMoreSpritesThanFit() {
        assertFailsWith<IllegalArgumentException> { FarmLayout.generate(5000) }
    }

    private fun half(layout: FarmLayout, index: Int) =
        if (layout.sprites[index].kind == SpriteKind.BUILDING) 0.5f else 0.25f

    private fun sharesRange(axis: FloatArray, layout: FarmLayout, a: Int, b: Int) =
        kotlin.math.abs(axis[a] - axis[b]) < half(layout, a) + half(layout, b)
}
