package io.github.daabdullah.meadowfarm.game

import com.badlogic.gdx.Game
import com.badlogic.gdx.Screen
import io.github.daabdullah.meadowfarm.game.speedtest.SpeedTestScreen

class MeadowFarmGame : Game() {
    override fun create() {
        setScreen(TitleScreen(onTap = { replaceScreen(SpeedTestScreen()) }))
    }

    private fun replaceScreen(next: Screen) {
        val previous = screen
        setScreen(next)
        previous?.dispose()
    }

    override fun dispose() {
        super.dispose()
        screen?.dispose()
    }
}
