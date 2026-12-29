package io.github.daabdullah.meadowfarm.core.figure

import io.github.daabdullah.meadowfarm.core.farm.loadTestContent
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BeastPoseTest {
    private val content = File("../android/src/main/assets/content")
    private val beasts = BeastSpec.load { File(content, it).readText() }

    /** Headings from nearly up to nearly down, all to the left. */
    private val headings = (-88..88 step 8).map { Heading.wrap((PI + it * PI / 180).toFloat()) }

    private fun each(check: (BeastSpec, BeastPose, Float) -> Unit) {
        for (spec in beasts.values) for (heading in headings) check(spec, BeastPose(spec), heading)
    }

    private fun BeastPose.place(part: BeastPart, bone: Int, point: List<Float>): Pair<Float, Float> {
        val b = bones[part.ordinal]
        val i = bone * 6
        return b[i] * point[0] + b[i + 1] * point[1] + b[i + 2] to b[i + 3] * point[0] + b[i + 4] * point[1] + b[i + 5]
    }

    private fun assertNear(a: Pair<Float, Float>, b: Pair<Float, Float>, limit: Float, message: String) =
        assertTrue(hypot(a.first - b.first, a.second - b.second) < limit, "$message: $a and $b")

    @Test
    fun everyJointedAnimalIsARealBreedWithAllPictures() {
        val game = loadTestContent()
        for ((name, spec) in beasts) {
            val type = name.substringBefore('_')
            assertEquals(name.substringAfter('_'), game.animal(type).breed(name.substringAfter('_')).id)
            assertEquals(setOf("front", "back"), spec.views.keys)
            val parts = listOf("leg_fore", "leg_hind", "front_head", "back_head") + if (spec.views.getValue("back").rump != null) listOf("back_rump") else emptyList()
            for (atlas in listOf("farm_1x.atlas", "farm_1.5x.atlas")) {
                val lines = File(content, "../farm/$atlas").readLines().toSet()
                for (part in parts) assertTrue("beast_${name}_$part" in lines, "$name $part in $atlas")
                for (part in listOf("body", "tail")) assertTrue("beast_${name}_$part" in lines || listOf("front", "back").all { "beast_${name}_${it}_$part" in lines }, "$name $part in $atlas")
            }
        }
    }

    @Test
    fun aFootOnTheGroundDoesNotSlide() = each { spec, pose, heading ->
        for (pace in listOf(0.4f, 1f)) for (leg in 0 until 4) {
            pose.pace = pace
            pose.stepping = pace
            var first: Pair<Float, Float>? = null
            var stood = 0
            for (i in 0 until 100) {
                pose.phase = i / 100f
                val at = (pose.phase + BeastPose.LEG_PHASE[leg]) % 1f
                if (at >= spec.stance) continue
                pose.set(heading, sin(heading) > 0f)
                val walked = at * spec.stride * pace
                val place = pose.ankleX[leg] + cos(heading) * walked to pose.ankleY[leg] + sin(heading) * 0.5f * walked
                assertNear(first ?: place.also { first = it }, place, 0.5f, "leg $leg at heading $heading")
                stood++
            }
            assertTrue(stood > 50)
        }
    }

    @Test
    fun theLegsStayWholeAndReachTheirFeet() = each { spec, pose, heading ->
        for (pace in listOf(0f, 0.5f, 1f)) for (i in 0 until 20) {
            pose.pace = pace
            pose.stepping = pace
            pose.phase = i / 20f
            pose.set(heading, sin(heading) > 0f)
            for (leg in 0 until 4) {
                val limb = if (leg % 2 == 0) spec.fore else spec.hind
                val part = BeastPart.entries[leg]
                assertNear(pose.place(part, 0, limb.knee), pose.place(part, 1, limb.knee), 0.1f, "knee of $part")
                assertNear(pose.place(part, 1, limb.ankle), pose.place(part, 2, limb.ankle), 0.1f, "ankle of $part")
                assertNear(pose.place(part, 2, limb.ankle), pose.ankleX[leg] to pose.ankleY[leg], 0.1f, "foot of $part")
                assertTrue(pose.bones[leg].all { it.isFinite() })
            }
        }
    }

    @Test
    fun threeFeetOrMoreCarryItMostOfTheTime() {
        for (spec in beasts.values) {
            val down = (0 until 100).map { i -> BeastPose.LEG_PHASE.count { (i / 100f + it) % 1f < spec.stance } }
            assertTrue(down.min() >= 2)
            assertTrue(down.count { it >= 3 } >= 50)
        }
    }

    @Test
    fun nothingJumpsWhileItTurnsOrLowersItsHead() {
        for (spec in beasts.values) for (back in listOf(false, true)) {
            val pose = BeastPose(spec)
            val head = spec.views.getValue(if (back) "back" else "front").head
            val nose = listOf(0f, head.pivot[1])
            var before: List<Pair<Float, Float>>? = null
            fun check(what: String) {
                pose.set(Heading.wrap(turn), back)
                val now = (0 until 4).map { pose.ankleX[it] to pose.ankleY[it] } + pose.place(BeastPart.HEAD, 1, nose) + pose.place(BeastPart.TAIL, 2, listOf(60f, 190f))
                before?.forEachIndexed { i, old -> assertNear(old, now[i], 9f, "$what, point $i, back $back, heading $turn") }
                before = now
            }
            for (i in 0..89) {
                turn = ((if (back) 90f + i else -90f - i) * PI / 180).toFloat()
                check("turning")
            }
            for (i in 0..60) {
                pose.graze = i / 60f
                check("grazing")
            }
        }
    }

    private var turn = 0f

    @Test
    fun theHeadGoesDownToGraze() = each { spec, pose, heading ->
        val back = sin(heading) > 0f
        val head = spec.views.getValue(if (back) "back" else "front").head
        val mouth = listOf(head.pivot[0] * 0.3f, head.pivot[1])
        pose.set(heading, back)
        val up = pose.place(BeastPart.HEAD, 1, mouth).second
        pose.graze = 1f
        pose.set(heading, back)
        val down = pose.place(BeastPart.HEAD, 1, mouth).second
        assertTrue(down < up * 0.62f && down > 0f, "from $up to $down")
        assertTrue(abs(pose.long) <= 1.08f)
    }
}
