package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Disposable
import io.github.daabdullah.meadowfarm.core.farm.StandIn
import io.github.daabdullah.meadowfarm.core.figure.IdleLife
import io.github.daabdullah.meadowfarm.core.figure.IdleSpec
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** An image that knows its size in world units and which point stands on the ground. */
class FarmImage(
    private val region: TextureRegion,
    scale: Float,
    val anchorX: Float,
    val anchorY: Float,
) {
    val width = region.regionWidth / scale
    val height = region.regionHeight / scale

    /** Puts the ground point at [x], [y]. */
    fun draw(batch: Batch, x: Float, y: Float, scale: Float = 1f, flip: Boolean = false) {
        val w = width * scale
        val left = if (flip) x + anchorX * scale else x - anchorX * scale
        batch.draw(region, left, y - anchorY * scale, if (flip) -w else w, height * scale)
    }

    /** Like [draw], but the top leans sideways by [lean] units while the ground point stays. */
    fun drawLeaning(batch: Batch, x: Float, y: Float, lean: Float, scale: Float = 1f, flip: Boolean = false) {
        val left = x - (if (flip) width - anchorX else anchorX) * scale
        val right = left + width * scale
        val bottom = y - anchorY * scale
        val top = bottom + height * scale
        val below = -lean * anchorY / (height - anchorY)
        val u = if (flip) region.u2 else region.u
        val u2 = if (flip) region.u else region.u2
        corner(0, left + below, bottom, batch.packedColor, u, region.v2)
        corner(5, left + lean, top, batch.packedColor, u, region.v)
        corner(10, right + lean, top, batch.packedColor, u2, region.v)
        corner(15, right + below, bottom, batch.packedColor, u2, region.v2)
        batch.draw(region.texture, CORNERS, 0, CORNERS.size)
    }

    /**
     * Bends a plant in the wind like something soft: the foot stays, the top moves by [lean] units and
     * the leaves ripple by [ripple] units. The picture is drawn as a grid whose points all move a little differently.
     */
    fun drawBending(batch: Batch, x: Float, y: Float, lean: Float, ripple: Float, time: Float, scale: Float = 1f) {
        val color = batch.packedColor
        var at = 0
        for (row in 0 until ROWS) for (column in 0 until COLUMNS) {
            bent(at, column, row + 1, x, y, lean, ripple, time, scale, color)
            bent(at + 5, column, row, x, y, lean, ripple, time, scale, color)
            bent(at + 10, column + 1, row, x, y, lean, ripple, time, scale, color)
            bent(at + 15, column + 1, row + 1, x, y, lean, ripple, time, scale, color)
            at += 20
        }
        batch.draw(region.texture, GRID, 0, GRID.size)
    }

    private fun bent(at: Int, column: Int, row: Int, x: Float, y: Float, lean: Float, ripple: Float, time: Float, scale: Float, color: Float) {
        val across = column.toFloat() / COLUMNS
        val down = row.toFloat() / ROWS
        val high = maxOf(0f, ((1f - down) * height - anchorY) / (height - anchorY))
        val soft = high * high
        val wave = time + column * 1.9f + row * 1.3f
        GRID[at] = x + (across * width - anchorX) * scale + lean * soft + ripple * soft * MathUtils.sin(wave)
        GRID[at + 1] = y + ((1f - down) * height - anchorY) * scale - abs(lean) * 0.12f * soft + ripple * 0.6f * soft * MathUtils.cos(wave * 0.8f)
        GRID[at + 2] = color
        GRID[at + 3] = region.u + (region.u2 - region.u) * across
        GRID[at + 4] = region.v + (region.v2 - region.v) * down
    }

    /**
     * Draws a whole animal that stays in its place. The picture bends softly, like a puppet of cloth: the head turns on the
     * neck, the neck on the body and the body on the hips, while the feet stay on the ground.
     */
    fun drawIdle(batch: Batch, x: Float, y: Float, scale: Float, flip: Boolean, spec: IdleSpec, life: IdleLife) {
        val color = batch.packedColor
        // A bounce makes it longer and thinner, or shorter and wider.
        val tall = scale * (1f + 0.10f * life.jump)
        val wide = scale * (1f - 0.06f * life.jump) * if (flip) -1f else 1f
        val up = y + maxOf(0f, life.jump) * height * scale * 0.12f
        for (row in 0..IDLE_ROWS) for (column in 0..IDLE_COLUMNS) {
            bend(column.toFloat() / IDLE_COLUMNS, row.toFloat() / IDLE_ROWS, spec, life)
            val at = (row * (IDLE_COLUMNS + 1) + column) * 2
            IDLE_POINTS[at] = x + bentX * wide
            IDLE_POINTS[at + 1] = up + bentY * tall
        }
        var at = 0
        for (row in 0 until IDLE_ROWS) for (column in 0 until IDLE_COLUMNS) {
            idleCorner(at, column, row + 1, color)
            idleCorner(at + 5, column, row, color)
            idleCorner(at + 10, column + 1, row, color)
            idleCorner(at + 15, column + 1, row + 1, color)
            at += 20
        }
        batch.draw(region.texture, MESH, 0, at)
    }

    private fun idleCorner(at: Int, column: Int, row: Int, color: Float) {
        val point = (row * (IDLE_COLUMNS + 1) + column) * 2
        MESH[at] = IDLE_POINTS[point]
        MESH[at + 1] = IDLE_POINTS[point + 1]
        MESH[at + 2] = color
        MESH[at + 3] = region.u + (region.u2 - region.u) * column / IDLE_COLUMNS
        MESH[at + 4] = region.v + (region.v2 - region.v) * row / IDLE_ROWS
    }

    /** Where a point of the picture goes, measured from the ground point. The result is in [bentX] and [bentY]. */
    private fun bend(across: Float, down: Float, spec: IdleSpec, life: IdleLife) {
        bentX = across * width - anchorX
        bentY = (1f - down) * height - anchorY
        val neckX = spec.neck[0] * width - anchorX
        val neckY = (1f - spec.neck[1]) * height - anchorY
        val headX = spec.head[0] * width - anchorX
        val headY = (1f - spec.head[1]) * height - anchorY
        val alongX = headX - neckX
        val alongY = headY - neckY
        val long = alongX * alongX + alongY * alongY
        // 0 at the root of the neck, 1 at the head
        val along = ((bentX - neckX) * alongX + (bentY - neckY) * alongY) / long
        val high = 1f - smooth((down - spec.legs[0]) / (spec.legs[1] - spec.legs[0]))

        if (spec.tail.isNotEmpty()) {
            val behind = smooth((across - spec.tail[0]) / 0.08f) * if (down > 0.6f && !spec.bird) 1f else high
            turn(spec.tail[0] * width - anchorX, (1f - spec.tail[1]) * height - anchorY, life.tail * spec.tail[2] * behind)
        }
        // Breath and ruffled feathers make the body rounder.
        val puff = high * (0.008f * life.breath + 0.05f * life.ruffle)
        bentX += (across - 0.55f) * width * puff
        bentY += (0.7f - down) * height * puff * 0.7f + life.shift * high * height * 0.004f
        bentX += life.shift * high * width * 0.008f

        val shake = life.ruffle * 0.10f * sin(life.ruffle * 40f)
        val top = smooth(along - 0.45f)
        if (top > 0f) turn(headX, headY, top * (life.head * spec.nod + life.look * (if (spec.bird) 0.13f else 0.05f) + life.chew * 0.03f + shake))
        val low = smooth((along + 0.45f) / 1.1f) * high
        if (low > 0f) turn(neckX, neckY, low * (life.neck * spec.bend + life.look * (if (spec.bird) 0.05f else 0.02f)))
        turn(spec.hip[0] * width - anchorX, (1f - spec.hip[1]) * height - anchorY, high * life.neck * spec.body)
    }

    /** Turns the point around another one, counter-clockwise. */
    private fun turn(aroundX: Float, aroundY: Float, angle: Float) {
        val c = cos(angle)
        val s = sin(angle)
        val fromX = bentX - aroundX
        val fromY = bentY - aroundY
        bentX = aroundX + fromX * c - fromY * s
        bentY = aroundY + fromX * s + fromY * c
    }

    /**
     * Draws a part of an animal along its bones, see BeastPose. [pixel] is the size of a pixel of the cut-out in world units.
     * [bends] are two heights in the cut-out where the next bone begins, each with how soft the bend is. A negative [wayX] mirrors.
     */
    fun drawBones(batch: Batch, x: Float, y: Float, wayX: Float, wayY: Float, pixel: Float, bones: FloatArray, bends: FloatArray?) {
        val rows = if (bends == null) 1 else LIMB_ROWS
        val high = height / (pixel * FINE)
        for (row in 0..rows) {
            val down = high * row / rows
            var second = 0f
            var third = 0f
            if (bends != null) {
                second = smooth((down - bends[0]) / (2f * bends[1]) + 0.5f)
                third = smooth((down - bends[2]) / (2f * bends[3]) + 0.5f)
            }
            if (row < rows) {
                boned(row * 20 + 5, 0f, row.toFloat() / rows, second, third, x, y, wayX, wayY, pixel, bones, batch.packedColor)
                boned(row * 20 + 10, 1f, row.toFloat() / rows, second, third, x, y, wayX, wayY, pixel, bones, batch.packedColor)
            }
            if (row > 0) {
                boned(row * 20 - 20, 0f, row.toFloat() / rows, second, third, x, y, wayX, wayY, pixel, bones, batch.packedColor)
                boned(row * 20 - 5, 1f, row.toFloat() / rows, second, third, x, y, wayX, wayY, pixel, bones, batch.packedColor)
            }
        }
        batch.draw(region.texture, MESH, 0, 20 * rows)
    }

    /** Draws a head with its neck: near the centre of the circle [neck] it follows the first bone, further away the second. */
    fun drawNeck(batch: Batch, x: Float, y: Float, wayX: Float, wayY: Float, pixel: Float, bones: FloatArray, neck: FloatArray) {
        var at = 0
        for (row in 0 until NECK_CELLS) for (column in 0 until NECK_CELLS) {
            necked(at, column, row + 1, x, y, wayX, wayY, pixel, bones, neck, batch.packedColor)
            necked(at + 5, column, row, x, y, wayX, wayY, pixel, bones, neck, batch.packedColor)
            necked(at + 10, column + 1, row, x, y, wayX, wayY, pixel, bones, neck, batch.packedColor)
            necked(at + 15, column + 1, row + 1, x, y, wayX, wayY, pixel, bones, neck, batch.packedColor)
            at += 20
        }
        batch.draw(region.texture, MESH, 0, at)
    }

    private fun necked(at: Int, column: Int, row: Int, x: Float, y: Float, wayX: Float, wayY: Float, pixel: Float, bones: FloatArray, neck: FloatArray, color: Float) {
        val across = column.toFloat() / NECK_CELLS
        val down = row.toFloat() / NECK_CELLS
        val fromX = across * width / (pixel * FINE) - neck[0]
        val fromY = down * height / (pixel * FINE) - neck[1]
        val away = kotlin.math.sqrt(fromX * fromX + fromY * fromY)
        boned(at, across, down, smooth((away - neck[2]) / (neck[3] - neck[2])), 0f, x, y, wayX, wayY, pixel, bones, color)
    }

    /** One corner that follows up to three bones: [second] and [third] tell how far it has gone over to them. */
    private fun boned(at: Int, across: Float, down: Float, second: Float, third: Float, x: Float, y: Float, wayX: Float, wayY: Float, pixel: Float, bones: FloatArray, color: Float) {
        val px = across * width / (pixel * FINE)
        val py = down * height / (pixel * FINE)
        var placeX = 0f
        var placeY = 0f
        for (bone in 0 until 3) {
            val part = when (bone) {
                0 -> 1f - second
                1 -> second * (1f - third)
                else -> second * third
            }
            if (part <= 0f) continue
            val i = bone * 6
            placeX += part * (bones[i] * px + bones[i + 1] * py + bones[i + 2])
            placeY += part * (bones[i + 3] * px + bones[i + 4] * py + bones[i + 5])
        }
        MESH[at] = x + placeX * wayX
        MESH[at + 1] = y + placeY * wayY
        MESH[at + 2] = color
        MESH[at + 3] = region.u + (region.u2 - region.u) * across
        MESH[at + 4] = region.v + (region.v2 - region.v) * down
    }

    private fun smooth(value: Float): Float = value.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

    private fun corner(at: Int, x: Float, y: Float, color: Float, u: Float, v: Float) {
        CORNERS[at] = x
        CORNERS[at + 1] = y
        CORNERS[at + 2] = color
        CORNERS[at + 3] = u
        CORNERS[at + 4] = v
    }

    /** Stretches the image around its ground point. */
    fun drawStretched(batch: Batch, x: Float, y: Float, scaleX: Float, scaleY: Float) =
        batch.draw(region, x - anchorX * scaleX, y - anchorY * scaleY, width * scaleX, height * scaleY)

    /** Turns the image around its anchor. [angle] is counter-clockwise in degrees; a negative [scaleX] mirrors it first. */
    fun drawTurned(batch: Batch, x: Float, y: Float, scaleX: Float, scaleY: Float, angle: Float) =
        batch.draw(region, x - anchorX, y - anchorY, anchorX, anchorY, width, height, scaleX, scaleY, angle)

    /** Fits the image in a square around [centerX], [centerY]. */
    fun drawIcon(batch: Batch, centerX: Float, centerY: Float, size: Float) {
        val scale = size / maxOf(width, height)
        batch.draw(region, centerX - width * scale / 2f, centerY - height * scale / 2f, width * scale, height * scale)
    }

    companion object {
        private const val IDLE_COLUMNS = 14
        private const val IDLE_ROWS = 14
        private val IDLE_POINTS = FloatArray(2 * (IDLE_COLUMNS + 1) * (IDLE_ROWS + 1))
        private var bentX = 0f
        private var bentY = 0f

        /** Parts of figures and animals have twice the detail. */
        private const val FINE = 2f
        private const val LIMB_ROWS = 22
        private const val NECK_CELLS = 9
        private val MESH = FloatArray(20 * IDLE_COLUMNS * IDLE_ROWS)

        /** Shared by all images, so drawing creates no objects. Drawing happens on one thread. */
        private val CORNERS = FloatArray(20)
        private const val COLUMNS = 3
        private const val ROWS = 5
        private val GRID = FloatArray(20 * COLUMNS * ROWS)
    }
}

/** All farm images and fonts. Colours are already multiplied by their alpha. */
class FarmImages(groundSize: List<Float>) : Disposable {
    // Small screens cannot show the extra detail, so they get the smaller images.
    private val scale = if (Gdx.graphics.height <= 800) 1f else 1.5f
    private val atlas = TextureAtlas(Gdx.files.internal(if (scale == 1f) "farm/farm_1x.atlas" else "farm/farm_1.5x.atlas"))
    private val images = HashMap<String, FarmImage>()
    private val patches = HashMap<String, NinePatch>()

    private val groundColumns = (groundSize[0] / GROUND_WIDTH).toInt()
    private val groundRows = (groundSize[1] / GROUND_HEIGHT).toInt()

    /** Row by row from the top left. 16-bit colours halve the memory of these very large pictures. */
    private val ground = Array(groundColumns * groundRows) {
        val name = "farm/ground_${if (scale == 1f) "1x" else "1.5x"}_${it % groundColumns}_${it / groundColumns}.jpg"
        Texture(Gdx.files.internal(name), Pixmap.Format.RGB565, true).apply {
            setFilter(Texture.TextureFilter.MipMapLinearNearest, Texture.TextureFilter.Linear)
        }
    }

    /** Pictures that are still missing, and what is shown instead. */
    private val standIns = HashMap<String, StandIn>()

    /** Plain letters that can have any colour. */
    val text = font("text")

    /** White letters with a dark edge, for use on top of pictures. */
    val title = font("title")

    init {
        for (region in atlas.regions) {
            // In hundredths of a unit, because the atlas only holds whole numbers.
            val anchor = requireNotNull(region.findValue("anchor")) { "No anchor for ${region.name}" }
            images[region.name] = imageOf(region, scale, anchor[0] / 100f, anchor[1] / 100f)
        }
        for ((name, other) in StandIn.load { Gdx.files.internal("content/$it").readString("UTF-8") }) {
            if (name in images) continue
            val region = requireNotNull(atlas.findRegion(other.picture)) { "Missing image: ${other.picture}" }
            val picture = this[other.picture]
            images[name] = imageOf(region, scale / other.size, picture.anchorX * other.size, picture.anchorY * other.size)
            standIns[name] = other
        }
    }

    operator fun get(name: String): FarmImage = requireNotNull(images[name]) { "Missing image: $name" }

    operator fun contains(name: String) = name in images

    private fun imageOf(region: TextureAtlas.AtlasRegion, scale: Float, anchorX: Float, anchorY: Float): FarmImage {
        return FarmImage(region, scale, anchorX, anchorY)
    }

    fun isStandIn(name: String) = name in standIns

    /** The name of the picture that is really shown for [name]. */
    fun shownFor(name: String): String = standIns[name]?.picture ?: name

    /** Draws the part of the ground that can be seen. [left] and [top] are the corner of the whole ground. */
    fun drawGround(batch: Batch, left: Float, top: Float, seenX: Float, seenY: Float, seenWidth: Float, seenHeight: Float) {
        for (index in ground.indices) {
            val x = left + index % groundColumns * GROUND_WIDTH
            val y = top - (index / groundColumns + 1) * GROUND_HEIGHT
            if (x < seenX + seenWidth && x + GROUND_WIDTH > seenX && y < seenY + seenHeight && y + GROUND_HEIGHT > seenY) {
                batch.draw(ground[index], x, y, GROUND_WIDTH, GROUND_HEIGHT)
            }
        }
    }

    /** A stretchable box. [corner] is the size of the corners that keep their shape. */
    fun patch(name: String, corner: Int): NinePatch = patches.getOrPut(name) {
        val region = requireNotNull(atlas.findRegion(name)) { "Missing image: $name" }
        val pixels = (corner * scale).toInt()
        NinePatch(region, pixels, pixels, pixels, pixels).apply { scale(1f / scale, 1f / scale) }
    }

    private fun font(name: String): BitmapFont {
        val texture = Texture(Gdx.files.internal("farm/$name.png"), true)
        texture.setFilter(Texture.TextureFilter.MipMapLinearNearest, Texture.TextureFilter.Linear)
        return BitmapFont(Gdx.files.internal("farm/$name.fnt"), TextureRegion(texture)).apply {
            setOwnsTexture(true)
            setUseIntegerPositions(false)
        }
    }

    override fun dispose() {
        atlas.dispose()
        for (part in ground) part.dispose()
        text.dispose()
        title.dispose()
    }

    private companion object {
        /** The size of one part of the ground in world units. */
        const val GROUND_WIDTH = 1280f
        const val GROUND_HEIGHT = 640f
    }
}
