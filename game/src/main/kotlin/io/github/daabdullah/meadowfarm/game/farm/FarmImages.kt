package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable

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

    /** Fits the image in a square around [centerX], [centerY]. */
    fun drawIcon(batch: Batch, centerX: Float, centerY: Float, size: Float) {
        val scale = size / maxOf(width, height)
        batch.draw(region, centerX - width * scale / 2f, centerY - height * scale / 2f, width * scale, height * scale)
    }
}

/** All farm images and fonts. Colours are already multiplied by their alpha. */
class FarmImages : Disposable {
    // Small screens cannot show the extra detail, so they get the smaller images.
    private val scale = if (Gdx.graphics.height <= 800) 1f else 1.5f
    private val atlas = TextureAtlas(Gdx.files.internal(if (scale == 1f) "farm/farm_1x.atlas" else "farm/farm_1.5x.atlas"))
    private val images = HashMap<String, FarmImage>()
    private val patches = HashMap<String, NinePatch>()

    val ground = Texture(Gdx.files.internal("farm/ground.jpg"), true).apply {
        setFilter(Texture.TextureFilter.MipMapLinearNearest, Texture.TextureFilter.Linear)
    }

    /** Plain letters that can have any colour. */
    val text = font("text")

    /** White letters with a dark edge, for use on top of pictures. */
    val title = font("title")

    init {
        for (region in atlas.regions) {
            val anchor = requireNotNull(region.findValue("anchor")) { "No anchor for ${region.name}" }
            images[region.name] = FarmImage(region, scale, anchor[0].toFloat(), anchor[1].toFloat())
        }
    }

    operator fun get(name: String): FarmImage = requireNotNull(images[name]) { "Missing image: $name" }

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
