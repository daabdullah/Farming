package io.github.daabdullah.meadowfarm.core.figure

import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FigureTest {
    private val figures = FigureSpec.load { File("../android/src/main/assets/content/$it").readText() }
    private val dirX = -0.894f
    private val slopes = mapOf("front" to -0.447f, "back" to 0.447f)

    private fun each(check: (String, FigureSpec, FigurePose, Float) -> Unit) {
        for ((name, spec) in figures) for ((view, look) in spec.views) check("$name $view", spec, FigurePose(spec, look), slopes.getValue(view))
    }

    @Test
    fun aFootOnTheGroundDoesNotSlide() = each { name, spec, pose, dirY ->
        for (pace in listOf(0.4f, 1f)) {
            for ((foot, shift) in listOf(Part.SHIN_REAR to 0f, Part.SHIN_FRONT to 0.5f)) {
                var firstX = 0f
                var firstY = 0f
                for (i in 0..20) {
                    val part = spec.stance * 0.999f * i / 20f
                    pose.set((part + shift) % 1f, pace, dirX, dirY, Action.NONE, 0f, 0f)
                    val walked = part * spec.stride * pace
                    val x = pose.endX(foot) + dirX * walked
                    val y = pose.endY(foot) + dirY * walked
                    if (i == 0) {
                        firstX = x
                        firstY = y
                    }
                    assertTrue(hypot(x - firstX, y - firstY) < 0.35f, "$name $foot slid by ${hypot(x - firstX, y - firstY)} at $i, pace $pace")
                }
            }
        }
    }

    @Test
    fun kneesAndElbowsStayTogether() = each { name, spec, pose, dirY ->
        for (action in Action.entries) for (i in 0 until 24) {
            pose.set(i / 24f, if (action == Action.NONE || action == Action.CARRY) 1f else 0f, dirX, dirY, action, 1f, i * 0.3f)
            val limbs = listOf(Part.THIGH_REAR to Part.SHIN_REAR, Part.THIGH_FRONT to Part.SHIN_FRONT) +
                if (spec.bird) emptyList() else listOf(Part.ARM_REAR to Part.HAND_REAR, Part.ARM_FRONT to Part.HAND_FRONT)
            for ((upper, lower) in limbs) {
                assertEquals(pose.endX(upper), pose.x[lower.ordinal], 0.01f, "$name $upper")
                assertEquals(pose.endY(upper), pose.y[lower.ordinal], 0.01f, "$name $upper")
            }
            assertTrue((pose.x + pose.y + pose.angle).all { it.isFinite() }, name)
        }
    }

    @Test
    fun theWalkHasNoJumps() = each { name, _, pose, dirY ->
        pose.set(0.999f, 1f, dirX, dirY, Action.NONE, 0f, 0f)
        val before = pose.x + pose.y
        pose.set(0f, 1f, dirX, dirY, Action.NONE, 0f, 0f)
        val after = pose.x + pose.y
        assertTrue(before.indices.all { abs(before[it] - after[it]) < 0.4f }, name)
    }

    @Test
    fun turnsAroundOnceAndEndsAtFullWidth() {
        val facing = Facing(left = true, front = true)
        facing.towards(2f, 1f)
        var changes = 0
        var before = facing.left
        repeat(30) {
            facing.update(0.016f)
            if (facing.left != before) changes++
            before = facing.left
            assertTrue(facing.width in Facing.NARROW..1f)
        }
        assertEquals(1, changes)
        assertEquals(1f, facing.width)
        assertTrue(!facing.left && !facing.front)
    }

    @Test
    fun walkingStraightDownKeepsTheSide() {
        val facing = Facing(left = false, front = false)
        facing.towards(0.01f, -1f)
        facing.update(1f)
        facing.update(1f)
        assertTrue(!facing.left && facing.front)
        facing.towards(0f, 0f)
        assertTrue(!facing.left && facing.front)
    }
}
