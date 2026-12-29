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
import kotlin.math.abs

/** An image that knows its size in world units and which point stands on the ground. */
class FarmImage(private val region: TextureRegion, scale: Float, val anchorX: Float, val anchorY: Float) {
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

    private companion object {
        /** Shared by all images, so drawing creates no objects. Drawing happens on one thread. */
        val CORNERS = FloatArray(20)
        const val COLUMNS = 3
        const val ROWS = 5
        val GRID = FloatArray(20 * COLUMNS * ROWS)
    }
}

/** All farm images and fonts. Colours are already multiplied by their alpha. */
class FarmImages : Disposable {
    // Small screens cannot show the extra detail, so they get the smaller images.
    private val scale = if (Gdx.graphics.height <= 800) 1f else 1.5f
    private val atlas = TextureAtlas(Gdx.files.internal(if (scale == 1f) "farm/farm_1x.atlas" else "farm/farm_1.5x.atlas"))
    private val images = HashMap<String, FarmImage>()
    private val patches = HashMap<String, NinePatch>()

    // 16-bit colours halve the memory of this very large picture.
    val ground = Texture(
        Gdx.files.internal(if (scale == 1f) "farm/ground_1x.jpg" else "farm/ground_1.5x.jpg"), Pixmap.Format.RGB565, true,
    ).apply {
        setFilter(Texture.TextureFilter.MipMapLinearNearest, Texture.TextureFilter.Linear)
    }

    /** Plain letters that can have any colour. */
    val text = font("text")

    /** White letters with a dark edge, for use on top of pictures. */
    val title = font("title")

    init {
        for (region in atlas.regions) {
            // In hundredths of a unit, because the atlas only holds whole numbers.
            val anchor = requireNotNull(region.findValue("anchor")) { "No anchor for ${region.name}" }
            images[region.name] = FarmImage(region, scale, anchor[0] / 100f, anchor[1] / 100f)
        }
    }

    operator fun get(name: String): FarmImage = requireNotNull(images[name]) { "Missing image: $name" }

    operator fun contains(name: String) = name in images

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
        ground.dispose()
        text.dispose()
        title.dispose()
    }
}
