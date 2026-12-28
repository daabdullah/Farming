package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.GameInfo
import io.github.daabdullah.meadowfarm.game.farm.FarmImages
import io.github.daabdullah.meadowfarm.game.farm.FarmView

/** The game's name above a small piece of the farm. */
class TitleScreen(private val onTap: () -> Unit) : ScreenAdapter() {
    private val viewport = ExtendViewport(WIDTH, HEIGHT)
    private val batch = SpriteBatch()
    private val images = FarmImages()
    private val name = BitmapFontCache(images.title)
    private val hint = BitmapFontCache(images.title)

    // Back to front. Positions are measured from the middle of the screen.
    private val pictures = arrayOf("tree", "tree", "barn", "bakery", "sunflowers", "bush", "farmer_man", "farmer_woman", "rooster", "leghorn_0")
        .map { images[it] }.toTypedArray()
    private val places = floatArrayOf(
        -560f, -80f, 590f, -70f, -330f, -190f, 330f, -190f, -560f, -230f, 590f, -250f, -30f, -230f, 26f, -238f, 110f, -250f, -120f, -255f,
    )

    init {
        images.title.data.setScale(2.8f)
        name.setText(GameInfo.TITLE, -WIDTH / 2f, HEIGHT / 2f - 50f, WIDTH, Align.center, false)
        images.title.data.setScale(1.1f)
        hint.setText("Tap to play", -WIDTH / 2f, -HEIGHT / 2f + 70f, WIDTH, Align.center, false)
        images.title.data.setScale(1f)
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height)
        batch.projectionMatrix = viewport.camera.combined
    }

    // Called every frame: do not create objects here.
    override fun render(delta: Float) {
        if (Gdx.input.justTouched()) {
            onTap()
            return
        }
        ScreenUtils.clear(FarmView.GRASS)
        // Colours in the images are already multiplied by their alpha.
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA)
        batch.begin()
        batch.draw(
            images.ground, -FarmView.GROUND_WIDTH / 2f, -FarmView.GROUND_HEIGHT / 2f - GROUND_SHIFT,
            FarmView.GROUND_WIDTH, FarmView.GROUND_HEIGHT,
        )
        for (i in pictures.indices) pictures[i].draw(batch, places[i * 2], places[i * 2 + 1], PICTURE_SIZE)
        name.draw(batch)
        hint.draw(batch)
        batch.end()
    }

    override fun dispose() {
        batch.dispose()
        images.dispose()
    }

    private companion object {
        const val WIDTH = 1280f
        const val HEIGHT = 720f
        const val PICTURE_SIZE = 1.25f

        /** Puts the crossroads in front of the buildings. */
        const val GROUND_SHIFT = 200f
    }
}
