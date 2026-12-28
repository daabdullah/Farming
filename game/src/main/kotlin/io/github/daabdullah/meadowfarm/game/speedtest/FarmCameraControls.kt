package io.github.daabdullah.meadowfarm.game.speedtest

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Vector2
import io.github.daabdullah.meadowfarm.core.speedtest.IsoGrid

/** Drag to pan and pinch to zoom. The spot between the fingers stays under them. */
class FarmCameraControls(private val camera: OrthographicCamera) : GestureDetector.GestureAdapter() {
    private var pinching = false
    private var startZoom = 1f
    private var startX = 0f
    private var startY = 0f

    fun reset() {
        camera.zoom = 1f
        camera.position.set(IsoGrid.CENTER_X, IsoGrid.CENTER_Y, 0f)
    }

    override fun pan(x: Float, y: Float, deltaX: Float, deltaY: Float): Boolean {
        val unitsPerPixel = unitsPerPixel(camera.zoom)
        moveTo(camera.position.x - deltaX * unitsPerPixel, camera.position.y + deltaY * unitsPerPixel)
        return true
    }

    override fun pinch(start1: Vector2, start2: Vector2, now1: Vector2, now2: Vector2): Boolean {
        if (!pinching) {
            pinching = true
            startZoom = camera.zoom
            startX = camera.position.x
            startY = camera.position.y
        }
        val distance = now1.dst(now2).coerceAtLeast(1f)
        camera.zoom = MathUtils.clamp(startZoom * start1.dst(start2) / distance, MIN_ZOOM, MAX_ZOOM)

        val before = unitsPerPixel(startZoom)
        val after = unitsPerPixel(camera.zoom)
        val centerX = Gdx.graphics.width / 2f
        val centerY = Gdx.graphics.height / 2f
        moveTo(
            startX + ((start1.x + start2.x) / 2f - centerX) * before - ((now1.x + now2.x) / 2f - centerX) * after,
            startY - ((start1.y + start2.y) / 2f - centerY) * before + ((now1.y + now2.y) / 2f - centerY) * after,
        )
        return true
    }

    override fun pinchStop() {
        pinching = false
    }

    private fun unitsPerPixel(zoom: Float) = camera.viewportWidth * zoom / Gdx.graphics.width

    private fun moveTo(x: Float, y: Float) {
        camera.position.x = MathUtils.clamp(x, -IsoGrid.FARM_WIDTH / 2f, IsoGrid.FARM_WIDTH / 2f)
        camera.position.y = MathUtils.clamp(y, -IsoGrid.FARM_HEIGHT, 0f)
    }

    private companion object {
        const val MIN_ZOOM = 0.5f
        const val MAX_ZOOM = 2.4f
    }
}
