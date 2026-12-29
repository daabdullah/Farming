package io.github.daabdullah.meadowfarm.core.figure

import io.github.daabdullah.meadowfarm.core.farm.loadTestContent
import java.io.File
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IdleLifeTest {
    private fun each(check: (Boolean, IdleLife) -> Unit) {
        for (bird in listOf(true, false)) for (seed in 0 until 20) check(bird, IdleLife(bird, Random(seed)))
    }

    @Test
    fun everyTypeOfAnimalKnowsWhereItBends() {
        val specs = IdleSpec.load { File("../android/src/main/assets/content/$it").readText() }
        assertEquals(loadTestContent().animals.keys, specs.keys)
        for ((type, spec) in specs) {
            for (point in listOf(spec.neck, spec.head, spec.hip)) assertTrue(point.size == 2 && point.all { it in 0f..1f }, type)
            assertTrue(spec.legs[0] < spec.legs[1], type)
            assertTrue(spec.head[0] < spec.neck[0], "$type looks to the left")
        }
    }

    @Test
    fun movementsStaySmallAndSmooth() = each { bird, life ->
        for (step in 0 until 60 * 120) {
            val before = listOf(life.neck, life.head, life.look, life.shift, life.tail, life.jump)
            if (step % 1000 == 500) life.cheer()
            if (step % 2000 == 0) life.mood = Mood.entries[step / 2000 % 3]
            life.update(1 / 60f)
            val now = listOf(life.neck, life.head, life.look, life.shift, life.tail, life.jump)
            assertTrue(now.all { it.isFinite() && abs(it) < 1.6f }, "bird $bird: $now")
            for (i in now.indices) assertTrue(abs(now[i] - before[i]) < 0.26f, "bird $bird: value $i jumps from ${before[i]} to ${now[i]}")
            assertTrue(life.ruffle in 0f..1f)
        }
    }

    @Test
    fun itEatsForAWhileAndLooksAroundForAWhile() = each { bird, life ->
        var down = 0
        var up = 0
        repeat(60 * 180) {
            life.update(1 / 60f)
            if (life.neck > 0.5f) down++
            if (life.neck < 0.15f) up++
        }
        assertTrue(down > 60 * 25, "bird $bird: down for ${down / 60} s")
        assertTrue(up > 60 * 40, "bird $bird: up for ${up / 60} s")
    }

    @Test
    fun aFedAnimalEatsAtOnce() = each { bird, life ->
        repeat(200) { life.update(1 / 60f) }
        life.feed()
        repeat(if (bird) 60 else 150) { life.update(1 / 60f) }
        assertTrue(life.eating && life.neck > 0.5f, "bird $bird: ${life.neck}")
    }

    @Test
    fun aSlowPhoneShowsTheSameSteadyMovement() = each { _, life ->
        repeat(600) {
            life.update(0.25f)
            assertTrue(abs(life.neck) < 1.6f && abs(life.tail) < 1.6f)
        }
    }

    @Test
    fun onlyContentAnimalsEatAndTheOthersAsk() = each { bird, life ->
        for (mood in listOf(Mood.HUNGRY, Mood.PROUD)) {
            life.mood = mood
            repeat(120) { life.update(1 / 60f) }
            var moved = 0f
            repeat(60 * 30) {
                life.update(1 / 60f)
                assertTrue(!life.eating && life.neck < 0.6f)
                moved = maxOf(moved, if (mood == Mood.HUNGRY) life.neck else abs(life.jump))
            }
            assertTrue(moved > 0.06f, "bird $bird $mood: $moved")
        }
        life.feed()
        assertTrue(life.eating && life.mood == Mood.CONTENT)
    }
}
