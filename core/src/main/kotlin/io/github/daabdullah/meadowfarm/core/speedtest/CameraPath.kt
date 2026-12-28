package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The same loop for every quality level: a figure of eight over the farm that
 * zooms out until the whole farm is visible, then back in.
 */
object CameraPath {
    private const val REACH = 0.3f

    fun x(seconds: Float): Float = IsoGrid.CENTER_X + IsoGrid.FARM_WIDTH * REACH * sin(angle(seconds))

    fun y(seconds: Float): Float = IsoGrid.CENTER_Y + IsoGrid.FARM_HEIGHT * REACH * sin(2f * angle(seconds))

    fun zoom(seconds: Float): Float = 1.6f - 0.6f * cos(angle(seconds))

    private fun angle(seconds: Float): Float = 2f * PI.toFloat() * seconds / SpeedTestRunner.LEVEL_SECONDS
}
