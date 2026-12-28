package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.math.min

/**
 * Runs every quality level in turn. Each level has a short warm-up that is not
 * measured, so loading images does not count against the phone.
 */
class SpeedTestRunner {
    enum class Event { NONE, LEVEL_STARTED, FINISHED }

    private val stats = FrameStats()
    private val finished = ArrayList<SpeedResult>(Quality.entries.size)
    private var level = -1
    private var warmupLeft = 0f

    /** Seconds measured so far in this level. Also the position on the camera path. */
    var levelSeconds = 0f
        private set

    val isRunning: Boolean get() = level >= 0
    val quality: Quality get() = Quality.entries[level]
    val results: List<SpeedResult> get() = finished

    fun start() {
        finished.clear()
        beginLevel(0)
    }

    fun cancel() {
        level = -1
        finished.clear()
    }

    /** Call once per frame with the time and sprite count of the previous frame. */
    fun advance(frameSeconds: Float, spritesDrawn: Int): Event {
        if (!isRunning) return Event.NONE
        if (warmupLeft > 0f) {
            // The cap stops one long loading frame from using up the warm-up.
            warmupLeft -= min(frameSeconds, MAX_WARMUP_STEP)
            return Event.NONE
        }
        stats.record(frameSeconds, spritesDrawn)
        levelSeconds += frameSeconds
        if (levelSeconds < LEVEL_SECONDS) return Event.NONE

        finished += stats.result(quality)
        if (level < Quality.entries.lastIndex) {
            beginLevel(level + 1)
            return Event.LEVEL_STARTED
        }
        level = -1
        return Event.FINISHED
    }

    private fun beginLevel(index: Int) {
        level = index
        warmupLeft = WARMUP_SECONDS
        levelSeconds = 0f
        stats.reset()
    }

    companion object {
        const val LEVEL_SECONDS = 10f
        const val WARMUP_SECONDS = 1f
        private const val MAX_WARMUP_STEP = 0.1f
    }
}
