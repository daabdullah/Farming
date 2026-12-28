package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import io.github.daabdullah.meadowfarm.core.GameInfo

class TitleScreen(private val onTap: () -> Unit) : ScreenAdapter() {
    private val viewport = FitViewport(WORLD_WIDTH, WORLD_HEIGHT)
    private val batch = SpriteBatch()

    // libGDX's built-in font is a placeholder until the game has its own.
    private val font = BitmapFont()
    private val text = BitmapFontCache(font)

    init {
        font.region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        font.data.setScale(6f)
        text.addText(GameInfo.TITLE, 0f, 430f, WORLD_WIDTH, Align.center, false)
        font.data.setScale(2f)
        text.addText("Tap for the speed test", 0f, 270f, WORLD_WIDTH, Align.center, false)
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        batch.projectionMatrix = viewport.camera.combined
    }

    // Called every frame: do not create objects here.
    override fun render(delta: Float) {
        if (Gdx.input.justTouched()) {
            onTap()
            return
        }
        ScreenUtils.clear(0.30f, 0.62f, 0.27f, 1f)
        batch.begin()
        text.draw(batch)
        batch.end()
    }

    override fun dispose() {
        batch.dispose()
        font.dispose()
    }

    private companion object {
        const val WORLD_WIDTH = 1280f
        const val WORLD_HEIGHT = 720f
    }
}
