package io.github.daabdullah.meadowfarm.core.farm

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Checks that the game takes its numbers from docs/content.json and nowhere else. */
class DesignContentTest {
    private val design = Json.parseToJsonElement(GameContent.designText()).jsonObject
    private val content = loadTestContent()

    private fun section(name: String, id: String) = design.getValue(name).jsonObject.getValue(id).jsonObject
    private fun JsonObject.number(key: String) = getValue(key).jsonPrimitive.int
    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    /** Loads the game with one value of the design changed. */
    private fun loadWith(vararg path: Any, value: Int): GameContent =
        loadTestContent(change(design, path.toList(), JsonPrimitive(value)).toString())

    private fun change(element: JsonElement, path: List<Any>, value: JsonElement): JsonElement {
        val key = path.firstOrNull() ?: return value
        val rest = path.drop(1)
        return when (element) {
            is JsonArray -> JsonArray(element.mapIndexed { i, old -> if (i == key) change(old, rest, value) else old })
            else -> JsonObject(element.jsonObject + (key as String to change(element.jsonObject.getValue(key), rest, value)))
        }
    }

    @Test
    fun cropsFollowTheDesign() {
        for (crop in content.crops.values) {
            val expected = section("crops", crop.id)
            assertEquals(expected.number("level"), crop.level)
            assertEquals(expected.number("minutes") * 60, crop.growSeconds)
            assertEquals(expected.number("seed_cost"), crop.seedCost)
            assertEquals(expected.number("price"), content.item(crop.id).sellPrice)
        }
        assertEquals(77, loadWith("crops", "wheat", "seed_cost", value = 77).crop("wheat").seedCost)
        assertEquals(77, loadWith("crops", "corn", "price", value = 77).item("corn").sellPrice)
    }

    @Test
    fun animalsFollowTheDesign() {
        for (animal in content.animals.values) {
            val expected = section("animals", animal.id)
            assertEquals(expected.number("level"), animal.level)
            assertEquals(expected.number("minutes") * 60, animal.productSeconds)
            assertEquals(expected.text("feed"), animal.feed)
            assertEquals(expected.text("product"), animal.product)
            assertEquals(expected.number("price"), content.item(animal.product).sellPrice)
            assertEquals(expected.getValue("breeds").jsonArray.map { it.jsonPrimitive.content }, animal.breeds.map { it.name })
        }
        assertEquals(77, loadWith("animals", "chicken", "price", value = 77).item("egg").sellPrice)
    }

    @Test
    fun workshopsAndRecipesFollowTheDesign() {
        for (workshop in content.workshops.values) {
            assertEquals(section("workshops", workshop.id).number("level"), workshop.level)
        }
        for (recipe in content.recipes.values) {
            val expected = section("recipes", recipe.id)
            assertEquals(expected.text("workshop"), recipe.workshop)
            assertEquals(expected.getValue("ingredients").jsonObject.mapValues { it.value.jsonPrimitive.int }, recipe.ingredients)
            assertEquals(expected.number("yield"), recipe.amount)
            assertEquals(expected.number("minutes") * 60, recipe.seconds)
            assertEquals(expected.number("level"), recipe.level)
            assertEquals(expected.number("price"), content.item(recipe.id).sellPrice)
        }
        assertEquals(77, loadWith("recipes", "bread", "price", value = 77).item("bread").sellPrice)
        assertEquals(7, loadWith("workshops", "bakery", "level", value = 7).workshop("bakery").level)
    }

    @Test
    fun levelsAndGemPricesFollowTheDesign() {
        val levels = design.getValue("levels").jsonArray.map { it.jsonObject }
        assertEquals(levels.size, content.maxLevel)
        for (level in levels.dropLast(1)) assertEquals(level.number("xp_to_next"), content.xpForNextLevel(level.number("level")))
        assertEquals(77, loadWith("levels", 0, "xp_to_next", value = 77).xpForNextLevel(1))
        assertEquals(section("gem_prices", "breed").size, Rarity.entries.size)
        assertEquals(7, loadWith("gem_prices", "skip_timer_minutes_per_gem", value = 7).minutesPerGem)
    }

    @Test
    fun landFieldsFarmhandsAndGemPricesFollowTheDesign() {
        for (level in design.getValue("levels").jsonArray.map { it.jsonObject }) {
            val number = level.number("level")
            assertEquals(minOf(level.number("fields"), content.economy.fieldPlaces), content.fieldLimit(number))
            val area = content.areas.values.firstOrNull { it.level == number } ?: continue
            assertEquals(level.text("area"), area.name)
            assertEquals(level.number("area_cost"), area.cost)
        }
        val farmhands = design.getValue("farmhands").jsonArray.map { it.jsonObject }
        assertEquals(40, content.farmhands.size)
        farmhands.zip(content.farmhands).forEach { (expected, farmhand) ->
            assertEquals(expected.number("number"), farmhand.number)
            assertEquals(expected.text("name"), farmhand.name)
            assertEquals(expected.number("level"), farmhand.level)
            assertEquals(expected.number("cost"), farmhand.cost)
        }
        assertEquals("25 x player level", design.getValue("gem_prices").jsonObject.text("coins_per_gem"))
        assertEquals(25, content.economy.coinsPerGemAndLevel)
    }

    @Test
    fun breedIdsStayTheSameSoOldSavesKeepTheirAnimals() {
        assertEquals(
            listOf("leghorn", "rhode_island_red", "plymouth_rock", "sussex", "silkie", "ayam_cemani"),
            content.animal("chicken").breeds.map { it.id },
        )
    }

    @Test
    fun contentMissingFromTheDesignStopsTheGameFromStarting() {
        val withoutWheat = JsonObject(design + ("crops" to JsonObject(design.getValue("crops").jsonObject - "wheat")))
        assertFailsWith<IllegalArgumentException> { loadTestContent(withoutWheat.toString()) }
    }
}
