package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.Game
import com.badlogic.gdx.Screen
import io.github.daabdullah.meadowfarm.game.farm.FarmScreen
import io.github.daabdullah.meadowfarm.game.farm.FarmSession
import io.github.daabdullah.meadowfarm.game.speedtest.SpeedTestScreen
import java.io.File

class MeadowFarmGame(private val saveFolder: File) : Game() {
    private lateinit var session: FarmSession

    override fun create() {
        session = FarmSession(saveFolder)
        setScreen(FarmScreen(session, titleShown = true, onSpeedTest = ::openSpeedTest))
    }

    private fun openFarm() = replaceScreen(FarmScreen(session, titleShown = false, onSpeedTest = ::openSpeedTest))

    private fun openSpeedTest() = replaceScreen(SpeedTestScreen(onLeave = ::openFarm))

    private fun replaceScreen(next: Screen) {
        val previous = screen
        setScreen(next)
        previous?.dispose()
    }

    /** Android may stop the app at any time after this, so the save must be on disk. */
    override fun pause() {
        super.pause()
        session.saveAndWait()
    }

    override fun dispose() {
        super.dispose()
        screen?.dispose()
        session.close()
    }
}
