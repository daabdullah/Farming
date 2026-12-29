package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.graphics.g2d.Batch
import io.github.daabdullah.meadowfarm.core.figure.BeastPart
import io.github.daabdullah.meadowfarm.core.figure.BeastPose
import io.github.daabdullah.meadowfarm.core.figure.BeastSpec
import io.github.daabdullah.meadowfarm.core.figure.IdleLife
import kotlin.math.abs

/**
 * An animal on four legs that is made of parts, see beasts.json, so that its head really reaches the grass.
 * It keeps the side from which it was drawn. [size] is smaller for babies. Creates no objects after it is built.
 */
class BeastFigure(images: FarmImages, name: String, private val spec: BeastSpec, private val size: Float) {
    private val scale = spec.scale * size
    private val shadow = images["shadow"]
    private val fore = images["beast_${name}_leg_fore"]
    private val hind = images["beast_${name}_leg_hind"]
    private val body = images["beast_${name}_body"]
    private val head = images["beast_${name}_front_head"]
    private val tail = images["beast_${name}_tail"]
    private val view = spec.views.getValue("front")

    private val foreBends = floatArrayOf(spec.fore.knee[1], 13f, spec.fore.ankle[1], 7f)
    private val hindBends = floatArrayOf(spec.hind.knee[1], 13f, spec.hind.ankle[1], 7f)
    private val tailBends = view.tail.bends.let { floatArrayOf(it[0][1], 22f, it[1][1], 22f) }
    private val neck = view.head.neck.toFloatArray()
    private val chest = spec.chest.toFloatArray()
    private val pose = BeastPose(spec)

    fun draw(batch: Batch, x: Float, y: Float, flip: Boolean, life: IdleLife, seconds: Float) {
        pose.graze = life.neck.coerceIn(0f, 1f)
        pose.glance = life.look * 0.8f
        pose.chew = life.chew
        pose.tail = life.tail
        pose.shift = life.shift
        pose.seconds = seconds
        pose.set(BeastPose.AS_DRAWN, false)
        val way = if (flip) -scale else scale
        val up = y + maxOf(0f, life.jump) * 10f * size
        shadow.drawStretched(batch, x + 2f * size, y, 1.65f * size, 0.7f * size)

        // The far legs are in the shade of the body.
        batch.setColor(SHADE, SHADE, SHADE, 1f)
        limb(batch, x, up, way, BeastPart.FORE_FAR, fore, foreBends)
        limb(batch, x, up, way, BeastPart.HIND_FAR, hind, hindBends)
        batch.setColor(1f, 1f, 1f, 1f)
        limb(batch, x, up, way, BeastPart.TAIL, tail, tailBends)
        body.drawNeck(batch, x, up, way, scale, spec.scale, pose.bones[BeastPart.BODY.ordinal], chest)
        limb(batch, x, up, way, BeastPart.HIND_NEAR, hind, hindBends)
        limb(batch, x, up, way, BeastPart.FORE_NEAR, fore, foreBends)
        head.drawNeck(batch, x, up, way, scale, spec.scale * view.head.zoom, pose.bones[BeastPart.HEAD.ordinal], neck)
    }

    private fun limb(batch: Batch, x: Float, y: Float, way: Float, part: BeastPart, image: FarmImage, bends: FloatArray) {
        val zoom = when (part) {
            BeastPart.FORE_FAR, BeastPart.FORE_NEAR -> spec.fore.zoom
            BeastPart.HIND_FAR, BeastPart.HIND_NEAR -> spec.hind.zoom
            else -> 1f
        }
        image.drawBones(batch, x, y, way, abs(way), spec.scale * zoom, pose.bones[part.ordinal], bends)
    }

    private companion object {
        const val SHADE = 0.74f
    }
}
