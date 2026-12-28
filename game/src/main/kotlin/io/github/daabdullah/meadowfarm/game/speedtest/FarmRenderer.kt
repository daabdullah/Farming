package io.github.daabdullah.meadowfarm.game.speedtest

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureAtlas
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.utils.Disposable
import io.github.daabdullah.meadowfarm.core.speedtest.FarmLayout
import io.github.daabdullah.meadowfarm.core.speedtest.FarmSprite
import io.github.daabdullah.meadowfarm.core.speedtest.IsoGrid
import io.github.daabdullah.meadowfarm.core.speedtest.Quality

/** The images for one quality level. Only one level is kept in memory at a time. */
class FarmArt(val quality: Quality) : Disposable {
    private val atlas = TextureAtlas(Gdx.files.internal("placeholder/farm_${quality.assetName}.atlas"))

    val grassA = region("ground_grass_a")
    val grassB = region("ground_grass_b")
    val soil = region("ground_soil")
    val cloud = region("cloud_shadow")

    /** Frames for each sprite, in the order of [FarmSprite.entries]. */
    val frames: Array<Array<TextureRegion>> = Array(FarmSprite.entries.size) { index ->
        val sprite = FarmSprite.entries[index]
        Array(sprite.frameCount) { frame ->
            region(if (sprite.frameCount == 1) sprite.regionName else "${sprite.regionName}_$frame")
        }
    }

    private fun region(name: String): TextureRegion =
        requireNotNull(atlas.findRegion(name)) { "Missing image: $name" }

    override fun dispose() = atlas.dispose()
}

/** Draws the farm from back to front and skips everything outside the camera. */
class FarmRenderer {
    var spritesDrawn = 0
        private set

    private var viewLeft = 0f
    private var viewRight = 0f
    private var viewBottom = 0f
    private var viewTop = 0f

    // Called every frame: do not create objects here.
    fun render(batch: SpriteBatch, camera: OrthographicCamera, layout: FarmLayout, art: FarmArt, seconds: Float) {
        val halfWidth = camera.viewportWidth * camera.zoom / 2f
        val halfHeight = camera.viewportHeight * camera.zoom / 2f
        viewLeft = camera.position.x - halfWidth
        viewRight = camera.position.x + halfWidth
        viewBottom = camera.position.y - halfHeight
        viewTop = camera.position.y + halfHeight

        batch.projectionMatrix = camera.combined
        batch.setColor(1f, 1f, 1f, 1f)
        // The atlas colours are already multiplied by their alpha.
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        drawGround(batch, layout, art)
        drawSprites(batch, layout, art, seconds)
        if (art.quality.cloudShadows) drawClouds(batch, art, seconds)
        batch.end()
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun drawGround(batch: SpriteBatch, layout: FarmLayout, art: FarmArt) {
        for (tileY in 0 until IsoGrid.SIZE) {
            for (tileX in 0 until IsoGrid.SIZE) {
                val x = IsoGrid.worldX(tileX + 0.5f, tileY + 0.5f) - GROUND_WIDTH / 2f
                val y = IsoGrid.worldY(tileX + 0.5f, tileY + 0.5f) - GROUND_HEIGHT / 2f
                if (!isVisible(x, y, GROUND_WIDTH, GROUND_HEIGHT)) continue
                val region = when {
                    layout.isSoil(tileX, tileY) -> art.soil
                    (tileX + tileY) % 2 == 0 -> art.grassA
                    else -> art.grassB
                }
                batch.draw(region, x, y, GROUND_WIDTH, GROUND_HEIGHT)
            }
        }
    }

    private fun drawSprites(batch: SpriteBatch, layout: FarmLayout, art: FarmArt, seconds: Float) {
        val step = (seconds * ANIMATION_FPS).toInt()
        val animated = art.quality.animatedSprites
        var drawn = 0
        for (index in 0 until layout.size) {
            val sprite = layout.sprites[index]
            val x = layout.worldX[index] - sprite.width / 2f
            val y = layout.worldY[index] - sprite.anchorY
            if (!isVisible(x, y, sprite.width, sprite.height)) continue
            val rank = layout.animationRank[index]
            val frame = if (rank in 0 until animated) (step + rank) % sprite.frameCount else 0
            batch.draw(art.frames[sprite.ordinal][frame], x, y, sprite.width, sprite.height)
            drawn++
        }
        spritesDrawn = drawn
    }

    private fun drawClouds(batch: SpriteBatch, art: FarmArt, seconds: Float) {
        for (index in 0 until CLOUD_COUNT) {
            val travelled = (index * CLOUD_SPACING + seconds * CLOUD_SPEED) % (IsoGrid.FARM_WIDTH + CLOUD_WIDTH)
            val x = travelled - IsoGrid.FARM_WIDTH / 2f - CLOUD_WIDTH
            val y = -IsoGrid.FARM_HEIGHT * (index * 2 % CLOUD_COUNT + 1) / (CLOUD_COUNT + 1) - CLOUD_HEIGHT / 2f
            if (isVisible(x, y, CLOUD_WIDTH, CLOUD_HEIGHT)) batch.draw(art.cloud, x, y, CLOUD_WIDTH, CLOUD_HEIGHT)
        }
    }

    private fun isVisible(x: Float, y: Float, width: Float, height: Float): Boolean =
        x < viewRight && x + width > viewLeft && y < viewTop && y + height > viewBottom

    private companion object {
        // Ground images reach slightly past the tile edge so no gaps show.
        const val GROUND_WIDTH = 132f
        const val GROUND_HEIGHT = 68f
        const val ANIMATION_FPS = 8f
        const val CLOUD_COUNT = 5
        const val CLOUD_WIDTH = 640f
        const val CLOUD_HEIGHT = 320f
        const val CLOUD_SPACING = 740f
        const val CLOUD_SPEED = 45f
    }
}
