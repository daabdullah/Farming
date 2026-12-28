package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class SpeedRating(val label: String) {
    SMOOTH("SMOOTH"),
    PLAYABLE("PLAYABLE"),
    TOO_SLOW("TOO SLOW"),
    ;

    companion object {
        /** Rounds first, so the rating always matches the number on screen. */
        fun fromFps(fps: Float): SpeedRating {
            val rounded = fps.roundToInt()
            return when {
                rounded >= 55 -> SMOOTH
                rounded >= 30 -> PLAYABLE
                else -> TOO_SLOW
            }
        }
    }
}

data class SpeedResult(
    val quality: Quality,
    val averageFps: Float,
    val slowestOnePercentFps: Float,
    val averageSpritesDrawn: Int,
) {
    val rating: SpeedRating get() = SpeedRating.fromFps(averageFps)
}

/** Collects frame times. [record] creates no objects, so it is safe in the render loop. */
class FrameStats(capacity: Int = 8192) {
    private val frameSeconds = FloatArray(capacity)
    private var count = 0
    private var spritesTotal = 0L

    fun reset() {
        count = 0
        spritesTotal = 0L
    }

    fun record(seconds: Float, spritesDrawn: Int) {
        if (count == frameSeconds.size) return
        frameSeconds[count++] = seconds
        spritesTotal += spritesDrawn
    }

    fun result(quality: Quality): SpeedResult {
        check(count > 0) { "No frames recorded" }
        val sorted = frameSeconds.copyOf(count).apply { sort() }
        val slowCount = max(1, ceil(count / 100.0).toInt())
        var total = 0.0
        var slowTotal = 0.0
        for (index in sorted.indices) {
            total += sorted[index]
            if (index >= count - slowCount) slowTotal += sorted[index]
        }
        return SpeedResult(
            quality = quality,
            averageFps = (count / total).toFloat(),
            slowestOnePercentFps = (slowCount / slowTotal).toFloat(),
            averageSpritesDrawn = (spritesTotal.toDouble() / count).roundToInt(),
        )
    }
}
