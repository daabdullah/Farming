package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import io.github.daabdullah.meadowfarm.core.GameInfo

class MeadowFarmGame : ApplicationAdapter() {
    private val viewport = FitViewport(WORLD_WIDTH, WORLD_HEIGHT)
    private lateinit var batch: SpriteBatch
    private lateinit var font: BitmapFont
    private lateinit var title: GlyphLayout
    private var titleX = 0f
    private var titleY = 0f

    override fun create() {
        batch = SpriteBatch()
        // libGDX's built-in font is a placeholder until the game has its own.
        font = BitmapFont()
        font.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        font.data.setScale(TITLE_SCALE)
        title = GlyphLayout(font, GameInfo.TITLE)
        titleX = (WORLD_WIDTH - title.width) / 2f
        titleY = (WORLD_HEIGHT + title.height) / 2f
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        batch.projectionMatrix = viewport.camera.combined
    }

    // Called every frame: do not create objects here.
    override fun render() {
        ScreenUtils.clear(0.30f, 0.62f, 0.27f, 1f)
        batch.begin()
        font.draw(batch, title, titleX, titleY)
        batch.end()
    }

    override fun dispose() {
        batch.dispose()
        font.dispose()
    }

    private companion object {
        const val WORLD_WIDTH = 1280f
        const val WORLD_HEIGHT = 720f
        const val TITLE_SCALE = 6f
    }
}
