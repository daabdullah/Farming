package io.github.daabdullah.meadowfarm.core.farm

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Keeps the newest save and two older copies. Each file starts with a checksum,
 * so a damaged file is noticed and the next copy is used instead.
 */
class SaveFiles(private val folder: File) {
    class Loaded<T>(val value: T?, val foundDamage: Boolean)

    private val newest = File(folder, "farm.save")
    private val unfinished = File(folder, "farm.save.new")
    private val backup1 = File(folder, "farm.save.backup1")
    private val backup2 = File(folder, "farm.save.backup2")

    @Throws(IOException::class)
    fun save(text: String) {
        folder.mkdirs()
        FileOutputStream(unfinished).use { stream ->
            stream.write("${checksum(text)}\n$text".toByteArray())
            stream.fd.sync()
        }
        // The old files only move once the new one is safely on disk.
        if (newest.exists()) {
            if (backup1.exists()) move(backup1, backup2)
            move(newest, backup1)
        }
        move(unfinished, newest)
    }

    /** Returns the newest copy that [parse] accepts. Damaged files are kept under another name. */
    fun <T : Any> load(parse: (String) -> T): Loaded<T> {
        var foundDamage = false
        for (file in listOf(newest, unfinished, backup1, backup2)) {
            if (!file.exists()) continue
            val value = runCatching { parse(read(file)) }.getOrNull()
            if (value != null) return Loaded(value, foundDamage)
            // A half-written new file is normal after a crash and holds nothing worth keeping.
            if (file != unfinished) {
                foundDamage = true
                runCatching { move(file, File(folder, "${file.name}.damaged")) }
            }
        }
        return Loaded(null, foundDamage)
    }

    private fun read(file: File): String {
        val whole = file.readText()
        val text = whole.substringAfter('\n')
        if (whole.substringBefore('\n') != checksum(text)) throw IOException("Damaged save: ${file.name}")
        return text
    }

    private fun move(from: File, to: File) {
        if (from.renameTo(to)) return
        to.delete()
        if (!from.renameTo(to)) throw IOException("Could not move ${from.name} to ${to.name}")
    }

    private fun checksum(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

/** Writes saves on another thread, so slow storage never makes the game stutter. */
class AutoSaver(private val files: SaveFiles) {
    private val waiting = AtomicReference<String?>()
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "autosave").apply { isDaemon = true } }

    /** True if the last save could not be written, for example because storage is full. */
    @Volatile
    var failed = false
        private set

    /** During fast actions only the newest state is written, because it includes the earlier ones. */
    fun save(text: String) {
        if (waiting.getAndSet(text) != null) return
        worker.execute {
            val newest = waiting.getAndSet(null) ?: return@execute
            failed = runCatching { files.save(newest) }.isFailure
        }
    }

    /** Waits until everything is on disk. Call when the app goes to the background. */
    fun flush() {
        worker.submit {}.get()
    }

    fun close() {
        flush()
        worker.shutdown()
    }
}
