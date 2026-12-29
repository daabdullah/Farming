package io.github.daabdullah.meadowfarm.core.farm

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Checks the picture lists made by tools/generate_farm_art.py. */
class FarmPicturesTest {
    private val standIns = StandIn.load(::readTestFile)

    private val folder = File("../android/src/main/assets/farm")
    private val lists = listOf("farm_1x.atlas", "farm_1.5x.atlas").map { File(folder, it).readLines() }

    /** The ground point of each picture. */
    private fun anchors(lines: List<String>): Map<String, List<String>> =
        lines.indices.filter { lines[it].startsWith("anchor:") }
            .associate { lines[it - 2] to lines[it].substringAfter(':').split(',') }

    /** libGDX quietly reads "214.0" as 0. Then things stand beside their place and cannot be tapped. */
    @Test
    fun allNumbersAreWhole() {
        for (lines in lists) {
            val broken = lines.filter { it.startsWith("bounds:") || it.startsWith("anchor:") }
                .filter { line -> line.substringAfter(':').split(',').any { it.toIntOrNull() == null } }
            assertEquals(emptyList(), broken)
        }
    }

    @Test
    fun everythingOnTheMapAndEveryCropHasAPicture() {
        val map = FarmMap.load(::readTestFile)
        val content = loadTestContent()
        for (lines in lists) {
            val anchors = anchors(lines)
            for (id in map.buildings.map { it.id } + map.decorations.map { it.id } + map.areas.values.flatten().map { it.id }) {
                assertTrue(anchors.getValue(if (id in anchors) id else standIns.getValue(id).picture).all { it.toFloat() > 0f }, id)
            }
            for (crop in content.crops.keys) {
                assertTrue(anchors.keys.containsAll(listOf("${crop}_mid", "${crop}_ripe", "icon_$crop")), crop)
            }
            for (item in content.items.keys) assertTrue("icon_$item" in anchors || standIns["icon_$item"]?.picture in anchors, item)
            for (animal in content.animals.values) for (breed in animal.breeds) {
                val name = "${animal.id}_${breed.id}"
                assertTrue(name in anchors || standIns[name]?.picture in anchors, name)
            }
        }
    }
}
