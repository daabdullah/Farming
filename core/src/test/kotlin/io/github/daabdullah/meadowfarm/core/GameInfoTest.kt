package io.github.daabdullah.meadowfarm.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameInfoTest {
    @Test
    fun titleIsNotBlank() {
        assertTrue(GameInfo.TITLE.isNotBlank())
    }

    @Test
    fun titleDoesNotUseFarmVilleName() {
        val letters = GameInfo.TITLE.filter { it.isLetter() }
        assertFalse(letters.contains("farmville", ignoreCase = true))
    }
}
