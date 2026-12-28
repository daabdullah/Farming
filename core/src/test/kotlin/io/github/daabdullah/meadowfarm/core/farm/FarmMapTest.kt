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
        val others = setOf("market", "barn", "coop", "hen_house", "order_board", "mailbox", "banyan_tree")
        assertEquals(content.workshops.keys + others, map.buildings.map { it.id }.toSet())
        assertEquals(content.areas.mapValues { it.value.obstacles.size }, map.areas.mapValues { it.value.size })
    }

    @Test
    fun wanderersStartInTheYardAndWalkersStayOffThePlots() {
        for (animal in map.wanderers) {
            assertTrue(animal.x in map.yard[0]..map.yard[2] && animal.y in map.yard[1]..map.yard[3], animal.id)
        }
        for (walker in map.walkers) {
            assertTrue(walker.path.size >= 2)
            for ((x, y) in walker.path) assertEquals(-1, map.plotAt(x, y))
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
