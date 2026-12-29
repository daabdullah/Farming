package io.github.daabdullah.meadowfarm.core.figure

import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FigureTest {
    private val figures = FigureSpec.load { File("../android/src/main/assets/content/$it").readText() }

    private fun each(check: (String, FigureSpec, FigurePose, Motion) -> Unit) {
        for ((name, spec) in figures) for (side in Side.entries) for (mirrored in listOf(false, true)) {
            val view = spec.views[side.key] ?: continue
            if ("body" !in view.parts) continue // only a head, for looking around
            check("$name ${side.key} $mirrored", spec, FigurePose(spec, view, side), Motion().also {
                it.heading = (side.angle * PI / 180).toFloat()
                it.mirrored = mirrored
            })
        }
    }

    @Test
    fun everyFigureCanBeSeenFromTheFrontAndFromBehind() {
        for ((name, spec) in figures) assertTrue(spec.views.keys.containsAll(listOf("front", "back")), name)
    }

    @Test
    fun aFlatFootDoesNotSlide() = each { name, spec, pose, m ->
        for (pace in listOf(0.4f, 1f)) for (foot in listOf(Part.FOOT_REAR, Part.FOOT_FRONT)) for (shift in listOf(0f, 0.5f)) {
            val right = (foot == Part.FOOT_FRONT) == (name.contains(" back") != m.mirrored)
            if (right != (shift == 0f)) continue
            var firstX = 0f
            var firstY = 0f
            for (i in 0..20) {
                val part = spec.stance * (FigurePose.HEEL_DOWN + (FigurePose.PUSH_OFF - FigurePose.HEEL_DOWN) * i / 20f)
                m.phase = (part + shift) % 1f
                m.pace = pace
                pose.set(m)
                val walked = part * spec.stride * pace
                val x = pose.x[foot.ordinal] + cos(m.heading) * walked
                val y = pose.y[foot.ordinal] + sin(m.heading) * 0.5f * walked
                if (i == 0) {
                    firstX = x
                    firstY = y
                }
                assertTrue(hypot(x - firstX, y - firstY) < 0.3f, "$name $foot slid ${hypot(x - firstX, y - firstY)} at $i pace $pace")
            }
        }
    }

    @Test
    fun jointsStayTogetherAndLimbsKeepASensibleLength() = each { name, spec, pose, m ->
        for (action in Action.entries) for (i in 0 until 24) {
            m.phase = i / 24f
            m.pace = if (action == Action.NONE || action == Action.CARRY) 1f else 0f
            m.action = action
            m.amount = 1f
            m.seconds = i * 0.3f
            pose.set(m)
            val limbs = listOf(
                Part.THIGH_REAR to Part.SHIN_REAR, Part.SHIN_REAR to Part.FOOT_REAR,
                Part.THIGH_FRONT to Part.SHIN_FRONT, Part.SHIN_FRONT to Part.FOOT_FRONT,
            ) + if (spec.bird) emptyList() else listOf(Part.ARM_REAR to Part.HAND_REAR, Part.ARM_FRONT to Part.HAND_FRONT)
            for ((upper, lower) in limbs) {
                assertEquals(pose.endX(upper), pose.x[lower.ordinal], 0.02f, "$name $action $upper")
                assertEquals(pose.endY(upper), pose.y[lower.ordinal], 0.02f, "$name $action $upper")
                assertTrue(pose.stretch[upper.ordinal] in 0.3f..1.45f, "$name $action $upper ${pose.stretch[upper.ordinal]}")
            }
            assertTrue((pose.x + pose.y + pose.angle + pose.stretch).all { it.isFinite() }, name)
        }
    }

    @Test
    fun theClosedHandReachesTheThingItHolds() = each { name, spec, pose, m ->
        if (spec.bird) return@each
        assertEquals(setOf("near", "far"), spec.grips.keys, name)
        for (action in listOf(Action.CARRY, Action.WATER)) for (i in 0 until 24) {
            m.phase = i / 24f
            m.pace = if (action == Action.CARRY) 1f else 0f
            m.action = action
            m.amount = 1f
            pose.set(m)
            val fist = spec.grips.getValue(if (pose.gripNear) "near" else "far")
            val scale = spec.scale * fist.zoom
            val dx = (fist.end!![0] - fist.pivot[0]) * scale
            val dy = (fist.pivot[1] - fist.end[1]) * scale
            val long = hypot(dx, dy) * pose.gripStretch
            val angle = kotlin.math.atan2(dy, dx) + pose.gripAngle * (PI / 180).toFloat()
            val hand = if (pose.carryFront) Part.HAND_FRONT else Part.HAND_REAR
            assertEquals(pose.gripX, pose.x[hand.ordinal] + long * cos(angle), 0.02f, name)
            assertEquals(pose.gripY, pose.y[hand.ordinal] + long * sin(angle), 0.02f, name)
            assertTrue(pose.gripStretch in 0.3f..1.45f, "$name $action ${pose.gripStretch}")
        }
    }

    @Test
    fun theWalkHasNoJumps() = each { name, _, pose, m ->
        m.pace = 1f
        m.phase = 0.999f
        pose.set(m)
        val before = pose.x + pose.y
        m.phase = 0f
        pose.set(m)
        val after = pose.x + pose.y
        assertTrue(before.indices.all { abs(before[it] - after[it]) < 0.5f }, name)
    }

    @Test
    fun theHeadTurnsFirstAndTheBodyFollows() {
        val heading = Heading(Heading.DOWN_LEFT)
        val target = (-0.25 * PI).toFloat()
        heading.update(target, 5f, 0f, 0.05f)
        heading.update(target, 5f, 0f, 0.05f)
        assertTrue(Heading.difference(heading.head, heading.body) > 0.2f)
        repeat(60) { heading.update(target, 5f, 0f, 0.05f) }
        assertEquals(target, heading.body, 0.02f)
        assertEquals(target, heading.head, 0.05f)
    }

    @Test
    fun turnsTheShortWayAround() {
        val heading = Heading(3f)
        heading.update(-3f, 2f, 0f, 0.05f)
        assertTrue(heading.body > 3f || heading.body < -3f)
    }

    @Test
    fun turningPassesTheStraightViewAndDoesNotFlicker() {
        val view = SideView(hasFront = true, hasBack = true)
        val seen = mutableListOf<String>()
        for (degrees in -135..-45) {
            view.pick(((degrees + 2 * sin(degrees.toFloat())) * PI / 180).toFloat())
            val now = "${view.side}${view.mirrored}"
            if (seen.lastOrNull() != now) seen += now
        }
        assertEquals(listOf("FRONTfalse", "FRONT_STRAIGHTfalse", "FRONTtrue"), seen)
    }
}
