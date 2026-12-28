package io.github.daabdullah.meadowfarm.game.speedtest

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.BitmapFontCache
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.speedtest.FarmLayout
import io.github.daabdullah.meadowfarm.core.speedtest.Quality
import io.github.daabdullah.meadowfarm.core.speedtest.SpeedRating
import io.github.daabdullah.meadowfarm.core.speedtest.SpeedResult
import kotlin.math.roundToInt

/** Buttons, the status line and the results table. Text is only rebuilt when it changes. */
class SpeedTestUi(private val actions: Actions) : Disposable {
    interface Actions {
        fun selectQuality(quality: Quality)
        fun selectSpriteCount(count: Int)
        fun toggleTest()
        fun leave()
    }

    private class Button(font: BitmapFont, val label: String, val width: Float, val onTap: () -> Unit) {
        val text = BitmapFontCache(font)
        var selected = false
        var x = 0f
        var y = 0f

        fun contains(px: Float, py: Float) = px >= x && px <= x + width && py >= y && py <= y + BUTTON_HEIGHT

        fun place(newX: Float, newY: Float) {
            x = newX
            y = newY
            text.setText(label, x, y + BUTTON_HEIGHT / 2f + text.font.capHeight / 2f, width, Align.center, false)
        }
    }

    private val viewport = ExtendViewport(MIN_WIDTH, HEIGHT)
    private val white = Texture(Gdx.files.internal("placeholder/white.png"))
    private val font = BitmapFont().apply {
        region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        data.setScale(2f)
    }
    private val qualityButtons = Array(Quality.entries.size) { index ->
        val quality = Quality.entries[index]
        Button(font, quality.label, 130f) { actions.selectQuality(quality) }
    }
    private val countButtons = Array(FarmLayout.SPRITE_COUNTS.size) { index ->
        val count = FarmLayout.SPRITE_COUNTS[index]
        Button(font, count.toString(), 104f) { actions.selectSpriteCount(count) }
    }
    private val runButton = Button(font, "RUN TEST", 190f) { actions.toggleTest() }
    private val stopButton = Button(font, "STOP", 190f) { actions.toggleTest() }
    private val closeButton = Button(font, "CLOSE", 190f) { showingResults = false }
    private val backButton = Button(font, "BACK", 120f) { actions.leave() }
    private val idleButtons = arrayOf(*qualityButtons, *countButtons, runButton, backButton)
    private val testButtons = arrayOf(stopButton)
    private val resultButtons = arrayOf(closeButton)

    private val status = BitmapFontCache(font)
    private val table = BitmapFontCache(font)
    private val touch = Vector2()
    private var left = 0f
    private var panelX = 0f
    private var panelY = 0f
    private var results: List<SpeedResult> = emptyList()
    private var resultsTitle = ""

    var testing = false
    var showingResults = false
        private set

    fun setSelection(quality: Quality, count: Int) {
        qualityButtons.forEachIndexed { index, button -> button.selected = Quality.entries[index] == quality }
        countButtons.forEachIndexed { index, button -> button.selected = FarmLayout.SPRITE_COUNTS[index] == count }
    }

    fun setStatus(text: CharSequence) {
        status.setText(text, left + MARGIN + 12f, MARGIN + STATUS_HEIGHT / 2f + font.capHeight / 2f)
    }

    fun showResults(newResults: List<SpeedResult>, title: String) {
        results = newResults
        resultsTitle = title
        showingResults = true
        buildTable()
    }

    fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
        // Keep buttons away from camera cut-outs.
        val unitsPerPixel = viewport.worldWidth / width
        left = Gdx.graphics.safeInsetLeft * unitsPerPixel
        val right = viewport.worldWidth - Gdx.graphics.safeInsetRight * unitsPerPixel
        val top = viewport.worldHeight - Gdx.graphics.safeInsetTop * unitsPerPixel - MARGIN - BUTTON_HEIGHT

        var x = left + MARGIN
        for (button in qualityButtons) {
            button.place(x, top)
            x += button.width + GAP
        }
        x += GAP * 2f
        for (button in countButtons) {
            button.place(x, top)
            x += button.width + GAP
        }
        runButton.place(right - MARGIN - runButton.width, top)
        backButton.place(runButton.x - GAP - backButton.width, top)
        stopButton.place(right - MARGIN - stopButton.width, top)

        panelX = (viewport.worldWidth - PANEL_WIDTH) / 2f
        panelY = (viewport.worldHeight - PANEL_HEIGHT) / 2f
        closeButton.place(panelX + (PANEL_WIDTH - closeButton.width) / 2f, panelY + 24f)
        if (showingResults) buildTable()
    }

    /** Returns true if the touch was used, so the farm must not move. */
    fun touchDown(screenX: Int, screenY: Int): Boolean {
        viewport.unproject(touch.set(screenX.toFloat(), screenY.toFloat()))
        for (button in activeButtons()) {
            if (button.contains(touch.x, touch.y)) {
                button.onTap()
                return true
            }
        }
        return testing || showingResults
    }

    // Called every frame: do not create objects here.
    fun draw(batch: SpriteBatch) {
        val buttons = activeButtons()
        batch.projectionMatrix = viewport.camera.combined
        batch.begin()
        batch.color = PANEL
        batch.draw(white, left + MARGIN, MARGIN, STATUS_WIDTH, STATUS_HEIGHT)
        if (showingResults) batch.draw(white, panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT)
        for (button in buttons) {
            batch.color = if (button.selected) SELECTED else BUTTON
            batch.draw(white, button.x, button.y, button.width, BUTTON_HEIGHT)
        }
        batch.color = Color.WHITE
        status.draw(batch)
        if (showingResults) table.draw(batch)
        for (button in buttons) button.text.draw(batch)
        batch.end()
    }

    private fun activeButtons(): Array<Button> = when {
        testing -> testButtons
        showingResults -> resultButtons
        else -> idleButtons
    }

    private fun buildTable() {
        table.clear()
        table.color = Color.WHITE
        val top = panelY + PANEL_HEIGHT - 32f
        table.addText(resultsTitle, panelX, top, PANEL_WIDTH, Align.center, false)
        table.color = Color.LIGHT_GRAY
        addRow(top - 68f, "Quality", "Average fps", "Slowest 1%", "Sprites drawn", "Result", Color.LIGHT_GRAY)
        results.forEachIndexed { index, result ->
            table.color = Color.WHITE
            addRow(
                top - 128f - index * 56f,
                result.quality.label,
                result.averageFps.roundToInt().toString(),
                result.slowestOnePercentFps.roundToInt().toString(),
                result.averageSpritesDrawn.toString(),
                result.rating.label,
                when (result.rating) {
                    SpeedRating.SMOOTH -> SMOOTH
                    SpeedRating.PLAYABLE -> PLAYABLE
                    SpeedRating.TOO_SLOW -> TOO_SLOW
                },
            )
        }
    }

    private fun addRow(y: Float, quality: String, average: String, slowest: String, drawn: String, rating: String, ratingColor: Color) {
        table.addText(quality, panelX + 36f, y)
        table.addText(average, panelX + 190f, y)
        table.addText(slowest, panelX + 400f, y)
        table.addText(drawn, panelX + 600f, y)
        table.color = ratingColor
        table.addText(rating, panelX + 840f, y)
    }

    override fun dispose() {
        white.dispose()
        font.dispose()
    }

    private companion object {
        const val MIN_WIDTH = 1280f
        const val HEIGHT = 720f
        const val MARGIN = 16f
        const val GAP = 8f
        const val BUTTON_HEIGHT = 72f
        const val STATUS_WIDTH = 720f
        const val STATUS_HEIGHT = 48f
        const val PANEL_WIDTH = 1060f
        const val PANEL_HEIGHT = 430f

        val PANEL = Color(0.10f, 0.14f, 0.10f, 0.88f)
        val BUTTON = Color(0.20f, 0.28f, 0.20f, 0.92f)
        val SELECTED = Color(0.85f, 0.52f, 0.13f, 1f)
        val SMOOTH = Color(0.50f, 0.90f, 0.45f, 1f)
        val PLAYABLE = Color(1f, 0.82f, 0.30f, 1f)
        val TOO_SLOW = Color(1f, 0.48f, 0.42f, 1f)
    }
}
