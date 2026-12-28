package io.github.daabdullah.meadowfarm.game.speedtest

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.ScreenAdapter
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.TimeUtils
import com.badlogic.gdx.utils.viewport.ExtendViewport
import io.github.daabdullah.meadowfarm.core.speedtest.CameraPath
import io.github.daabdullah.meadowfarm.core.speedtest.FarmLayout
import io.github.daabdullah.meadowfarm.core.speedtest.IsoGrid
import io.github.daabdullah.meadowfarm.core.speedtest.Quality
import io.github.daabdullah.meadowfarm.core.speedtest.SpeedTestRunner
import io.github.daabdullah.meadowfarm.game.CameraControls

/** Shows a full farm and measures how fast the phone can draw it. */
class SpeedTestScreen(private val onLeave: () -> Unit) : ScreenAdapter(), SpeedTestUi.Actions {
    private val camera = OrthographicCamera()
    private val viewport = ExtendViewport(1280f, 720f, camera)
    private val controls = CameraControls(
        camera,
        Rectangle(-IsoGrid.FARM_WIDTH / 2f, -IsoGrid.FARM_HEIGHT, IsoGrid.FARM_WIDTH, IsoGrid.FARM_HEIGHT),
        minZoom = 0.5f,
        maxZoom = 2.4f,
    )
    private val batch = SpriteBatch(BATCH_SIZE)
    private val renderer = FarmRenderer()
    private val runner = SpeedTestRunner()
    private val ui = SpeedTestUi(this)
    private val statusText = StringBuilder(64)

    private var quality = Quality.LOW
    private var layout = FarmLayout.generate(FarmLayout.SPRITE_COUNTS.first())
    private var art = FarmArt(quality)
    private var sceneSeconds = 0f
    private var statusAge = 0f
    private var lastFrame = TimeUtils.nanoTime()
    private var interrupted = false
    private var leaving = false

    override fun show() {
        controls.reset()
        ui.setSelection(quality, layout.size)
        val buttons = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int) =
                ui.touchDown(screenX, screenY)
        }
        Gdx.input.inputProcessor = InputMultiplexer(buttons, GestureDetector(controls))
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height)
        ui.resize(width, height)
        refreshStatus()
    }

    // Called every frame: do not create objects here, except when a test level starts or ends.
    override fun render(delta: Float) {
        if (leaving) {
            onLeave()
            return
        }
        val now = TimeUtils.nanoTime()
        val frameSeconds = (now - lastFrame) / 1_000_000_000f
        lastFrame = now

        if (interrupted) {
            interrupted = false
            if (runner.isRunning) stopTest()
        }
        when (runner.advance(frameSeconds, renderer.spritesDrawn)) {
            SpeedTestRunner.Event.NONE -> Unit
            SpeedTestRunner.Event.LEVEL_STARTED -> beginLevel()
            SpeedTestRunner.Event.FINISHED -> finishTest()
        }
        if (runner.isRunning) {
            camera.position.set(CameraPath.x(runner.levelSeconds), CameraPath.y(runner.levelSeconds), 0f)
            camera.zoom = CameraPath.zoom(runner.levelSeconds)
        }
        camera.update()
        sceneSeconds += frameSeconds.coerceAtMost(MAX_ANIMATION_STEP)

        ScreenUtils.clear(0.42f, 0.70f, 0.82f, 1f)
        renderer.render(batch, camera, layout, art, sceneSeconds)
        // After drawing the farm, so the sprite count belongs to this frame.
        statusAge += frameSeconds
        if (statusAge >= STATUS_SECONDS) refreshStatus()
        ui.draw(batch)
    }

    /** A phone call or app switch would spoil the numbers, so the test stops. */
    override fun pause() {
        interrupted = true
    }

    override fun selectQuality(quality: Quality) {
        this.quality = quality
        useArt(quality)
        ui.setSelection(quality, layout.size)
    }

    override fun selectSpriteCount(count: Int) {
        if (count != layout.size) layout = FarmLayout.generate(count)
        ui.setSelection(quality, count)
        statusAge = STATUS_SECONDS
    }

    override fun toggleTest() {
        if (runner.isRunning) {
            stopTest()
        } else {
            runner.start()
            ui.testing = true
            beginLevel()
        }
    }

    override fun leave() {
        leaving = true
    }

    private fun beginLevel() {
        val level = runner.quality
        useArt(level)
        ui.setStatus("Testing ${level.label} (${level.ordinal + 1} of ${Quality.entries.size}), ${layout.size} sprites")
    }

    private fun finishTest() {
        val title = "${layout.size} sprites on a ${Gdx.graphics.width} x ${Gdx.graphics.height} screen"
        ui.showResults(runner.results.toList(), title)
        leaveTest()
    }

    private fun stopTest() {
        runner.cancel()
        leaveTest()
    }

    private fun leaveTest() {
        ui.testing = false
        useArt(quality)
        controls.reset()
        statusAge = STATUS_SECONDS
    }

    private fun useArt(level: Quality) {
        if (art.quality == level) return
        // Free the old images first, so two sets are never in memory together.
        art.dispose()
        art = FarmArt(level)
    }

    private fun refreshStatus() {
        statusAge = 0f
        if (runner.isRunning) return
        statusText.setLength(0)
        statusText.append(Gdx.graphics.framesPerSecond).append(" fps, ")
            .append(renderer.spritesDrawn).append(" of ").append(layout.size).append(" sprites on screen")
        ui.setStatus(statusText)
    }

    /** Runs before the next screen starts listening, so it must not happen in dispose. */
    override fun hide() {
        Gdx.input.inputProcessor = null
    }

    override fun dispose() {
        art.dispose()
        ui.dispose()
        batch.dispose()
    }

    private companion object {
        // Enough for the ground and 1000 sprites in one draw call.
        const val BATCH_SIZE = 2000
        const val STATUS_SECONDS = 0.5f
        const val MAX_ANIMATION_STEP = 0.1f
    }
}
