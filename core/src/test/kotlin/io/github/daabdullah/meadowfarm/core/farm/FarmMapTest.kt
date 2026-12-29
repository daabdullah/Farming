package io.github.daabdullah.meadowfarm.core.farm

import io.github.daabdullah.meadowfarm.core.Iso
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FarmMapTest {
    private val map = FarmMap.load(::readTestFile)
    private val content = loadTestContent()

    @Test
    fun everyPlotAndWorkshopHasAPlace() {
        assertEquals(content.economy.fieldPlaces, map.plots.size)
        val others = setOf("market", "barn", "coop", "hen_house", "order_board", "mailbox", "banyan_tree", "breeding_barn")
        val homes = content.animals.values.flatMap { it.homes }
        assertEquals(content.workshops.keys + others + homes, map.buildings.map { it.id }.toSet())
        assertEquals(content.areas.mapValues { it.value.obstacles.size }, map.areas.mapValues { it.value.size })
    }

    @Test
    fun wanderersStartInTheYardAndWalkersStayOffThePlots() {
        for (animal in map.wanderers) {
            val (x0, y0, x1, y1) = map.yards.getValue("chicken")
            assertTrue(animal.x in x0..x1 && animal.y in y0..y1, animal.id)
        }
        for (walker in map.walkers) {
            assertTrue(walker.path.size >= 2)
            for ((x, y) in walker.path) assertEquals(-1, map.plotAt(x, y))
        }
    }

    @Test
    fun everyAnimalHasAFencedYardOnTheGround() {
        assertEquals(content.animals.keys, map.yards.keys)
        val center = map.center
        for ((type, yard) in map.yards) {
            val (x0, y0, x1, y1) = yard
            assertTrue(map.fences.any { (a, b, c, d) -> x0 > a && y0 > b && x1 < c && y1 < d }, type)
            for ((x, y) in listOf(x0 to y0, x1 to y0, x0 to y1, x1 to y1)) {
                assertTrue(abs(Iso.worldX(x - center[0], y - center[1])) < map.size[0] / 2, type)
                assertTrue(abs(Iso.worldY(x - center[0], y - center[1])) < map.size[1] / 2, type)
            }
        }
    }

    @Test
    fun plotsDoNotOverlapAndCanBeFound() {
        map.plots.forEachIndexed { index, plot ->
            assertEquals(index, map.plotAt(plot[0], plot[1]))
            assertEquals(index, map.plotAt(plot[0] + 0.95f, plot[1] - 0.95f))
            for (other in map.plots.drop(index + 1)) {
                assertTrue(abs(plot[0] - other[0]) >= FarmMap.PLOT_SIZE || abs(plot[1] - other[1]) >= FarmMap.PLOT_SIZE)
            }
        }
        assertEquals(-1, map.plotAt(9f, 9f))
    }

    @Test
    fun touchPositionsConvertBackToTheSameGridPosition() {
        for ((x, y) in listOf(0f to 0f, 3f to 11.5f, 16.25f to 2.75f)) {
            assertEquals(x, Iso.gridX(Iso.worldX(x, y), Iso.worldY(x, y)), 0.001f)
            assertEquals(y, Iso.gridY(Iso.worldX(x, y), Iso.worldY(x, y)), 0.001f)
        }
    }
}
