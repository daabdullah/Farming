package io.github.daabdullah.meadowfarm.core.speedtest

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpeedTestRunnerTest {
    @Test
    fun ratingsUseTheAgreedLimits() {
        assertEquals(SpeedRating.SMOOTH, SpeedRating.fromFps(60f))
        assertEquals(SpeedRating.SMOOTH, SpeedRating.fromFps(55f))
        assertEquals(SpeedRating.PLAYABLE, SpeedRating.fromFps(54.4f))
        assertEquals(SpeedRating.PLAYABLE, SpeedRating.fromFps(30f))
        assertEquals(SpeedRating.TOO_SLOW, SpeedRating.fromFps(29.4f))
    }

    @Test
    fun statsReportAverageSlowestOnePercentAndSprites() {
        val stats = FrameStats()
        repeat(198) { stats.record(0.01f, 100) }
        repeat(2) { stats.record(0.1f, 200) }
        val result = stats.result(Quality.LOW)
        assertEquals(200f / 2.18f, result.averageFps, 0.1f)
        assertEquals(10f, result.slowestOnePercentFps, 0.01f)
        assertEquals(101, result.averageSpritesDrawn)
    }

    @Test
    fun runsEachQualityForTenSecondsInOrder() {
        val runner = SpeedTestRunner()
        runner.start()
        var seconds = 0f
        val order = mutableListOf(runner.quality)
        while (true) {
            seconds += FRAME
            val event = runner.advance(FRAME, 120)
            if (event == SpeedTestRunner.Event.LEVEL_STARTED) order += runner.quality
            if (event == SpeedTestRunner.Event.FINISHED) break
        }
        assertEquals(Quality.entries.toList(), order)
        assertEquals(3 * (SpeedTestRunner.LEVEL_SECONDS + SpeedTestRunner.WARMUP_SECONDS), seconds, 0.3f)
        assertEquals(Quality.entries.toList(), runner.results.map { it.quality })
        for (result in runner.results) {
            assertEquals(60f, result.averageFps, 0.1f)
            assertEquals(120, result.averageSpritesDrawn)
            assertEquals(SpeedRating.SMOOTH, result.rating)
        }
        assertFalse(runner.isRunning)
    }

    @Test
    fun slowLoadingFrameIsNotMeasured() {
        val runner = SpeedTestRunner()
        runner.start()
        runner.advance(5f, 0)
        assertEquals(0f, runner.levelSeconds)
        while (runner.results.isEmpty()) runner.advance(FRAME, 1)
        assertEquals(60f, runner.results[0].slowestOnePercentFps, 0.1f)
    }

    @Test
    fun cancelStopsAndClearsResults() {
        val runner = SpeedTestRunner()
        runner.start()
        while (runner.results.isEmpty()) runner.advance(FRAME, 1)
        runner.cancel()
        assertFalse(runner.isRunning)
        assertTrue(runner.results.isEmpty())
        assertEquals(SpeedTestRunner.Event.NONE, runner.advance(FRAME, 1))
    }

    @Test
    fun cameraPathIsALoopThatStaysOverTheFarm() {
        assertEquals(CameraPath.zoom(0f), CameraPath.zoom(SpeedTestRunner.LEVEL_SECONDS), 0.001f)
        for (step in 0..100) {
            val seconds = step / 10f
            assertTrue(CameraPath.x(seconds) in -IsoGrid.FARM_WIDTH / 2f..IsoGrid.FARM_WIDTH / 2f)
            assertTrue(CameraPath.y(seconds) in -IsoGrid.FARM_HEIGHT..0f)
            assertTrue(CameraPath.zoom(seconds) in 0.99f..2.21f)
        }
    }

    private companion object {
        const val FRAME = 1f / 60f
    }
}
