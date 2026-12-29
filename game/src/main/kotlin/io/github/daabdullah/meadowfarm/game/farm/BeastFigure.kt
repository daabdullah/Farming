package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.MathUtils
import io.github.daabdullah.meadowfarm.core.figure.BeastPart
import io.github.daabdullah.meadowfarm.core.figure.BeastPose
import io.github.daabdullah.meadowfarm.core.figure.BeastSpec
import io.github.daabdullah.meadowfarm.core.figure.Heading
import io.github.daabdullah.meadowfarm.core.figure.Side
import io.github.daabdullah.meadowfarm.core.figure.SideView
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * An animal on four legs that turns in every direction, see beasts.json. [size] is smaller for babies.
 * Creates no objects after it is built.
 */
class BeastFigure(images: FarmImages, name: String, private val spec: BeastSpec, private val size: Float) {
    private val scale = spec.scale * size
    private val shadow = images["shadow"]
    private val fore = images["beast_${name}_leg_fore"]
    private val hind = images["beast_${name}_leg_hind"]

    // 0 from the front, 1 from behind
    private val bodies = Array(2) { picture(images, name, it, "body") }
    private val heads = Array(2) { picture(images, name, it, "head") }
    private val tails = Array(2) { picture(images, name, it, "tail") }
    private val rump = if (spec.views.getValue("back").rump != null) images["beast_${name}_back_rump"] else null
    private val views = Array(2) { spec.views.getValue(VIEWS[it]) }

    private val foreBends = floatArrayOf(spec.fore.knee[1], 13f, spec.fore.ankle[1], 7f)
    private val hindBends = floatArrayOf(spec.hind.knee[1], 13f, spec.hind.ankle[1], 7f)
    private val tailBends = Array(2) { views[it].tail.bends.let { b -> floatArrayOf(b[0][1], 22f, b[1][1], 22f) } }
    private val necks = Array(2) { views[it].head.neck.toFloatArray() }

    private val chest = spec.chest.toFloatArray()

    private val pose = BeastPose(spec)
    private val heading = Heading(if (MathUtils.randomBoolean()) Side.FRONT.angle * MathUtils.degreesToRadians else MathUtils.random(-0.6f, 0.6f))
    private val view = SideView(hasFront = false, hasBack = false)
    private var lookAt = heading.body
    private var glance = 0f
    private var glanceLeft = 1f
    private var shown = -1
    private var old = 0
    private var fade = 1f

    var stepX = 0f
        private set
    var stepY = 0f
        private set

    /** Whether the head is high enough to walk. */
    val isUpright get() = pose.graze < 0.2f

    init {
        pose.seconds = MathUtils.random(100f)
        pose.phase = MathUtils.random(1f)
        settle(0f)
    }

    /** Walks towards a point that is [dx], [dy] away with [speed] units on the ground a second. It walks in a curve and slows down at the end. */
    fun walk(dx: Float, dy: Float, speed: Float, delta: Float) {
        val target = Heading.of(dx, dy)
        val straight = maxOf(0f, cos(Heading.difference(target, heading.body)))
        val wanted = if (isUpright) straight * minOf(1f, 0.3f + hypot(dx, dy * 2f) / 45f) else 0f
        pose.pace += (wanted - pose.pace).coerceIn(-delta * 3f, delta * 1.6f)
        heading.update(target, if (isUpright) TURNS else 0f, 0f, delta)
        lookAt = heading.body
        move(speed, delta)
        pose.graze = maxOf(0f, pose.graze - delta * 1.1f)
        settle(delta)
    }

    fun rest(grazes: Boolean, delta: Float) {
        // It stops with a last small step.
        pose.pace = maxOf(0f, pose.pace - delta * 3f)
        glanceLeft -= delta
        if (glanceLeft <= 0f) {
            glanceLeft = MathUtils.random(1.5f, 4f)
            glance = if (grazes || MathUtils.randomBoolean(0.4f)) 0f else MathUtils.random(-0.9f, 0.9f)
        }
        heading.update(lookAt, TURNS, if (grazes) 0f else glance, delta)
        move(0f, delta)
        pose.graze = (pose.graze + if (grazes) delta * 0.8f else -delta * 1.1f).coerceIn(0f, 1f)
        settle(delta)
    }

    private fun move(speed: Float, delta: Float) {
        val moved = speed * pose.pace * delta
        stepX = cos(heading.body) * moved
        stepY = sin(heading.body) * 0.5f * moved
        pose.stepping = maxOf(pose.pace, minOf(0.7f, heading.turning * 0.6f))
        // Turning on the spot needs steps too.
        val onSpot = heading.turning * delta * (1f - pose.pace) * 0.3f
        pose.phase = (pose.phase + moved / (spec.stride * scale * maxOf(pose.pace, 0.2f)) + onSpot) % 1f
    }

    private fun settle(delta: Float) {
        pose.seconds = (pose.seconds + delta) % 1000f
        view.pick(heading.body)
        val now = (if (view.side == Side.BACK) 1 else 0) + if (view.mirrored) 2 else 0
        if (now != shown) {
            old = if (shown < 0) now else shown
            shown = now
            fade = 0f
        }
        fade = minOf(1f, fade + delta / FADE_SECONDS)
    }

    fun draw(batch: Batch, x: Float, y: Float) {
        if (fade < 1f) show(batch, x, y, old, 1f)
        show(batch, x, y, shown, fade)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun show(batch: Batch, x: Float, y: Float, side: Int, light: Float) {
        val back = side and 1
        val mirrored = side >= 2
        val way = if (mirrored) -scale else scale
        val angle = if (mirrored) Heading.wrap(MathUtils.PI - heading.body) else heading.body
        val look = Heading.difference(heading.head, heading.body)
        pose.glance = if (mirrored) -look else look
        pose.set(angle, back == 1)
        batch.setColor(light, light, light, light)
        shadow.drawStretched(batch, x + 2f * size, y, (1.05f + 0.6f * pose.long) * size, (0.95f - 0.25f * pose.long) * size)

        // The far legs are in the shade of the body.
        val shade = 0.74f * light
        batch.setColor(shade, shade, shade, light)
        limb(batch, x, y, way, BeastPart.FORE_FAR, fore, foreBends)
        limb(batch, x, y, way, BeastPart.HIND_FAR, hind, hindBends)
        batch.setColor(light, light, light, light)
        if (back == 0) limb(batch, x, y, way, BeastPart.TAIL, tails[0], tailBends[0])
        bodies[back].drawNeck(batch, x, y, way, scale, spec.scale, pose.bones[BeastPart.BODY.ordinal], chest)
        limb(batch, x, y, way, BeastPart.HIND_NEAR, hind, hindBends)
        if (back == 1 && rump != null) limb(batch, x, y, way, BeastPart.RUMP, rump, null)
        limb(batch, x, y, way, BeastPart.FORE_NEAR, fore, foreBends)
        val head = views[back].head
        heads[back].drawNeck(batch, x, y, way, scale, spec.scale * head.zoom, pose.bones[BeastPart.HEAD.ordinal], necks[back])
        if (back == 1) limb(batch, x, y, way, BeastPart.TAIL, tails[1], tailBends[1])
    }

    private fun limb(batch: Batch, x: Float, y: Float, way: Float, part: BeastPart, image: FarmImage, bends: FloatArray?) {
        val zoom = when (part) {
            BeastPart.FORE_FAR, BeastPart.FORE_NEAR -> spec.fore.zoom
            BeastPart.HIND_FAR, BeastPart.HIND_NEAR -> spec.hind.zoom
            else -> 1f
        }
        image.drawBones(batch, x, y, way, abs(way), spec.scale * zoom, pose.bones[part.ordinal], bends)
    }

    /** Some pictures are the same from the front and from behind. */
    private fun picture(images: FarmImages, name: String, view: Int, part: String): FarmImage {
        val shared = "beast_${name}_$part"
        return images[if (shared in images) shared else "beast_${name}_${VIEWS[view]}_$part"]
    }

    private companion object {
        val VIEWS = arrayOf("front", "back")
        const val TURNS = 1.5f
        const val FADE_SECONDS = 0.14f
    }
}
