package io.github.daabdullah.meadowfarm.game.farm

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.utils.TimeUtils
import io.github.daabdullah.meadowfarm.core.farm.AutoSaver
import io.github.daabdullah.meadowfarm.core.farm.FarmGame
import io.github.daabdullah.meadowfarm.core.farm.FarmMap
import io.github.daabdullah.meadowfarm.core.farm.GameContent
import io.github.daabdullah.meadowfarm.core.farm.GameState
import io.github.daabdullah.meadowfarm.core.farm.SaveFiles
import io.github.daabdullah.meadowfarm.core.figure.BeastSpec
import io.github.daabdullah.meadowfarm.core.figure.FigureSpec
import io.github.daabdullah.meadowfarm.core.figure.IdleSpec
import java.io.File

/** The loaded farm and its autosave. Lives as long as the app, whichever screen is open. */
class FarmSession(saveFolder: File) {
    private val content = GameContent.load(::readContent)
    private val saver: AutoSaver

    val map = FarmMap.load(::readContent)
    val figures = FigureSpec.load(::readContent)
    val beasts = BeastSpec.load(::readContent)
    val idle = IdleSpec.load(::readContent)
    val game: FarmGame

    /** Something the player should know about loading, shown once. */
    var notice: String? = null

    val saveFailed: Boolean get() = saver.failed

    init {
        val files = SaveFiles(saveFolder)
        val loaded = files.load { GameState.fromJson(it, content) }
        game = FarmGame(content, loaded.value ?: GameState.new(content, TimeUtils.millis()))
        saver = AutoSaver(files)
        if (loaded.foundDamage) {
            notice = if (loaded.value != null) {
                "The newest save was damaged, so your farm was restored from a backup."
            } else {
                "All save files were damaged, so a new farm was started. The old files were kept."
            }
        }
        if (tick() > CLOCK_NOTICE_MILLIS) {
            notice = "The phone clock was moved back. Timers paused and nothing was lost."
        }
    }

    /** Returns how many milliseconds the phone clock went backwards, or 0. */
    fun tick(): Long = game.tick(TimeUtils.millis())

    fun save() = saver.save(game.state.toJson())

    fun saveAndWait() {
        tick()
        save()
        saver.flush()
    }

    fun close() = saver.close()

    private fun readContent(name: String): String = Gdx.files.internal("content/$name").readString("UTF-8")

    companion object {
        /** Phones correct their clock by a few seconds all the time. That needs no message. */
        const val CLOCK_NOTICE_MILLIS = 60_000L
    }
}
