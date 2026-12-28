package io.github.daabdullah.meadowfarm.core.farm

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SaveFilesTest {
    private val folder = Files.createTempDirectory("farm-save").toFile()
    private val files = SaveFiles(folder)
    private val newest = File(folder, "farm.save")
    private val unfinished = File(folder, "farm.save.new")
    private val backup1 = File(folder, "farm.save.backup1")
    private val backup2 = File(folder, "farm.save.backup2")

    @AfterTest
    fun cleanUp() {
        folder.deleteRecursively()
    }

    private fun load() = files.load { it }

    private fun saveThree() = listOf("one", "two", "three").forEach { files.save(it) }

    @Test
    fun firstStartHasNoSaveAndNoDamage() {
        assertNull(load().value)
        assertFalse(load().foundDamage)
    }

    @Test
    fun keepsTheNewestSaveAndTwoBackups() {
        saveThree()
        files.save("four")
        assertEquals("four", load().value)
        assertTrue(backup1.readText().endsWith("\nthree"))
        assertTrue(backup2.readText().endsWith("\ntwo"))
        assertFalse(unfinished.exists())
    }

    @Test
    fun cutOffSaveFallsBackToTheFirstBackup() {
        saveThree()
        newest.writeText(newest.readText().dropLast(2))
        val loaded = load()
        assertEquals("two", loaded.value)
        assertTrue(loaded.foundDamage)
        assertTrue(File(folder, "farm.save.damaged").exists())
    }

    @Test
    fun changedByteIsNoticed() {
        saveThree()
        newest.writeText(newest.readText().replace("three", "thref"))
        assertEquals("two", load().value)
    }

    @Test
    fun emptySaveAndBrokenBackupFallBackToTheSecondBackup() {
        saveThree()
        newest.writeText("")
        backup1.writeBytes(ByteArray(50))
        assertEquals("one", load().value)
    }

    @Test
    fun savingAfterDamageKeepsTheGoodBackups() {
        saveThree()
        newest.writeText("broken")
        assertEquals("two", load().value)
        files.save("two again")
        assertEquals("two again", load().value)
        assertTrue(backup1.readText().endsWith("\ntwo"))
        assertTrue(backup2.readText().endsWith("\none"))
    }

    @Test
    fun everythingDamagedIsReportedAndKept() {
        saveThree()
        listOf(newest, backup1, backup2).forEach { it.writeText("broken") }
        val loaded = load()
        assertNull(loaded.value)
        assertTrue(loaded.foundDamage)
        assertEquals(3, folder.listFiles()!!.count { it.name.endsWith(".damaged") })
    }

    @Test
    fun crashWhileWritingKeepsTheOldSave() {
        saveThree()
        unfinished.writeText("half a sa")
        val loaded = load()
        assertEquals("three", loaded.value)
        assertFalse(loaded.foundDamage)
    }

    @Test
    fun crashWhileMovingFilesStillFindsTheNewSave() {
        saveThree()
        newest.renameTo(unfinished)
        assertEquals("three", load().value)
    }

    @Test
    fun saveThatTheGameRejectsCountsAsDamaged() {
        val content = loadTestContent()
        val state = GameState.new(content, 0)
        state.coins = 123
        files.save(state.toJson())
        files.save(state.toJson().replace("\"coins\":123", "\"coins\":-5"))
        val loaded = files.load { GameState.fromJson(it, content) }
        assertEquals(123, loaded.value?.coins)
        assertTrue(loaded.foundDamage)
    }

    @Test
    fun autoSaverEndsWithTheNewestState() {
        val saver = AutoSaver(files)
        repeat(50) { saver.save("state $it") }
        saver.flush()
        assertEquals("state 49", load().value)
        assertFalse(saver.failed)
        saver.close()
    }

    @Test
    fun autoSaverReportsFailure() {
        val blocked = File(folder, "blocked").apply { writeText("a file, not a folder") }
        val saver = AutoSaver(SaveFiles(blocked))
        saver.save("state")
        saver.flush()
        assertTrue(saver.failed)
        saver.close()
    }
}
