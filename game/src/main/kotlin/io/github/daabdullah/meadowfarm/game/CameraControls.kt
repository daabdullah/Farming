package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.input.GestureDetector
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2

/**
 * Drag to pan and pinch to zoom. The spot between the fingers stays under them.
 * With [keepViewInside] the camera never shows anything outside [area].
 */
open class CameraControls(
    private val camera: OrthographicCamera,
    private val area: Rectangle,
    private val minZoom: Float,
    private val maxZoom: Float,
    private val keepViewInside: Boolean = false,
) : GestureDetector.GestureAdapter() {
    private var pinching = false
    private var startZoom = 1f
    private var startX = 0f
    private var startY = 0f

    fun reset(zoom: Float = 1f) {
        setZoom(zoom)
        moveTo(area.x + area.width / 2f, area.y + area.height / 2f)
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
        setZoom(startZoom * start1.dst(start2) / distance)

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

    private fun setZoom(zoom: Float) {
        var limit = maxZoom
        if (keepViewInside) {
            limit = minOf(limit, area.width / camera.viewportWidth, area.height / camera.viewportHeight)
        }
        camera.zoom = MathUtils.clamp(zoom, minZoom, limit)
    }

    private fun moveTo(x: Float, y: Float) {
        val edgeX = if (keepViewInside) camera.viewportWidth * camera.zoom / 2f else 0f
        val edgeY = if (keepViewInside) camera.viewportHeight * camera.zoom / 2f else 0f
        camera.position.x = MathUtils.clamp(x, area.x + edgeX, area.x + area.width - edgeX)
        camera.position.y = MathUtils.clamp(y, area.y + edgeY, area.y + area.height - edgeY)
    }
}
