package io.github.daabdullah.meadowfarm.core.farm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FarmhandsTest {
    private val farm = TestFarm()
    private val game = farm.game
    private val state = farm.state
    private val farmhands = game.farmhands

    @Test
    fun kamalAndRinaComeHomeFirst() {
        assertEquals("Kamal", farmhands.next()?.name)
        assertFalse(farmhands.canHire()) // level 1
        farm.reach(2)
        state.coins = 50
        assertTrue(farmhands.hire())
        assertEquals(0, state.coins)
        assertTrue(farmhands.isHome("Kamal"))
        assertFalse(farmhands.isHome("Rina"))
        state.coins = 500
        assertFalse(farmhands.hire()) // Rina comes at level 3
        farm.reach(3)
        state.coins = 74
        assertFalse(farmhands.hire())
        state.coins = 75
        assertTrue(farmhands.hire())
        assertEquals(listOf("Kamal", "Rina"), farmhands.home().map { it.name })
    }

    @Test
    fun nobodyIsEverSkipped() {
        state.level = 60
        state.gems = 1_000_000
        state.coins = 0
        for (expected in farm.content.farmhands) {
            assertEquals(expected, farmhands.next())
            assertTrue(farmhands.hire(gemsAgreed = Int.MAX_VALUE))
            assertEquals(expected.number, state.farmhands)
        }
        assertEquals(40, state.farmhands)
        assertNull(farmhands.next())
        assertFalse(farmhands.hire(gemsAgreed = Int.MAX_VALUE))
        assertTrue(state.gems >= 0)
    }
}
