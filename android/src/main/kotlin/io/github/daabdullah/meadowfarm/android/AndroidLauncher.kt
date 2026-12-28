package io.github.daabdullah.meadowfarm.android

import android.os.Bundle
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import io.github.daabdullah.meadowfarm.game.MeadowFarmGame

class AndroidLauncher : AndroidApplication() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val config = AndroidApplicationConfiguration().apply {
            useAccelerometer = false
            useCompass = false
            useImmersiveMode = true
            // Keeps the screen on, so it cannot switch off during the 33-second speed test.
            useWakelock = true
        }
        initialize(MeadowFarmGame(), config)
    }
}
