package com.kylecorry.trail_sense.settings.backup

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.CRC32
import java.util.zip.CheckedInputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/** Private, same-filesystem workspace. Only the three backed-up directories can enter the install plan. */
internal class AndroidBackupArchive(private val root: File, private val workspace: File) {
    val archive = File(workspace, "backup.zip")
    private val staged = File(workspace, "staged")
    private val previous = File(workspace, "previous")
    private val journal = File(workspace, "pending")

    fun prepare() {
        recover()
        if (workspace.exists()) throw IOException("Unable to clear previous restore workspace")
        ensureDirectory(staged)
    }

    fun extract(version: Long, packageName: String, onProgress: ((Float) -> Unit)?) {
        ZipFile(archive).use { zip ->
            validateVersion(zip, version)
            for ((index, entry) in zip.entries().asSequence().withIndex()) {
                extractEntry(zip, entry)
                onProgress?.invoke((index + 1f) / zip.size())
            }
        }
        preparePreferences(packageName)
        if (!archive.delete()) throw IOException("Unable to release staged backup ZIP")
    }

    private fun validateVersion(zip: ZipFile, supportedVersion: Long) {
        val archiveVersion = zip.entries().asSequence()
            .mapNotNull { VERSION_MARKER.matchEntire(it.name)?.groupValues?.get(1)?.toLongOrNull() }
            .maxOrNull() ?: throw InvalidBackupException()
        if (archiveVersion > supportedVersion) throw NewerBackupException()
    }

    private fun extractEntry(zip: ZipFile, entry: ZipEntry) {
        val path = entry.name.removeSuffix("/")
        val parts = path.split('/')
        if (VERSION_MARKER.matches(path)) return
        // Earlier backups also included an extra copy of the root version marker under files/.
        if (parts.size == 2 && parts.first() == "files" && VERSION_MARKER.matches(parts.last())) return
        if (parts.first() !in ROOTS || parts.any { it in INVALID_SEGMENTS }) {
            throw InvalidBackupException()
        }
        val file = File(staged, path)
        if (entry.isDirectory) {
            ensureDirectory(file)
        } else {
            if (parts.size < 2) throw InvalidBackupException()
            extractFile(zip, entry, file)
        }
    }

    private fun extractFile(zip: ZipFile, entry: ZipEntry, file: File) {
        if (!ensureNewFile(file)) throw InvalidBackupException()
        CheckedInputStream(zip.getInputStream(entry), CRC32()).use { input ->
            val size = file.outputStream().use { output -> input.copyTo(output) }
            if (input.checksum.value != entry.crc || size != entry.size) throw InvalidBackupException()
        }
    }

    private fun preparePreferences(packageName: String) {
        val prefs = File(staged, "shared_prefs")
        val settings = prefs.listFiles()?.firstOrNull {
            it.isFile && PREFS.matches(it.name) && !it.name.endsWith("_widget_preferences.xml")
        }
        if (settings == null && !File(staged, "databases/trail_sense").isFile) throw InvalidBackupException()
        if (settings != null) {
            val target = File(prefs, "${packageName}_preferences.xml")
            if (settings != target) move(settings, target)
        }
    }

    fun install() {
        ensureDirectory(previous)
        val moves = planInstallation()
        // Publish the whole undo log atomically before the first live rename.
        val temporary = File(workspace, "journal.tmp")
        temporary.outputStream().use { stream ->
            val out = DataOutputStream(stream.buffered())
            out.writeInt(moves.size)
            for ((from, to) in moves) {
                out.writeUTF(from.relativeTo(root).path)
                out.writeUTF(to.relativeTo(root).path)
            }
            out.flush()
            stream.fd.sync()
        }
        move(temporary, journal)
        try {
            for ((from, to) in moves) move(from, to)
            if (!journal.delete()) throw IOException("Unable to commit restore")
        } finally {
            if (journal.exists()) rollback()
        }
    }

    private fun planInstallation(): List<Pair<File, File>> {
        val moves = mutableListOf<Pair<File, File>>()

        fun replace(incoming: File?, live: File) {
            if (live.exists()) moves.add(live to File(previous, moves.size.toString()))
            if (incoming != null) moves.add(incoming to live)
        }

        fun merge(incoming: File, live: File) {
            // Replacing new directories as a unit avoids moving every photo individually.
            val pending = ArrayDeque<File>()
            pending.add(incoming)
            while (pending.isNotEmpty()) {
                val file = pending.removeLast()
                val destination = File(live, file.relativeTo(incoming).path)
                if (file.isDirectory && destination.isDirectory) {
                    pending.addAll(children(file))
                } else {
                    replace(file, destination)
                }
            }
        }

        val files = File(staged, "files")
        if (files.exists()) merge(files, File(root, "files"))
        val databases = File(staged, "databases")
        if (databases.exists()) {
            for (sidecar in missingDatabaseSidecars(databases)) replace(null, sidecar)
            merge(databases, File(root, "databases"))
        }
        val prefs = File(staged, "shared_prefs")
        if (prefs.exists()) merge(prefs, File(root, "shared_prefs"))
        return moves
    }

    // A sidecar from the previous database cannot accompany its replacement.
    private fun missingDatabaseSidecars(databases: File): List<File> = buildList {
        for (db in children(databases).filter { it.isFile && !SIDECAR.containsMatchIn(it.name) }) {
            for (suffix in listOf("-wal", "-shm", "-journal")) {
                val name = db.name + suffix
                if (!File(databases, name).exists()) add(File(root, "databases/$name"))
            }
        }
    }

    /** Called before Android opens the app databases, including after process death mid-install. */
    fun recover() {
        if (journal.exists()) rollback()
        workspace.deleteRecursively()
    }

    private fun rollback() {
        val moves = DataInputStream(journal.inputStream().buffered()).use { input ->
            List(input.readInt()) { File(root, input.readUTF()) to File(root, input.readUTF()) }
        }
        for ((from, to) in moves.asReversed()) {
            if (!from.exists() && to.exists()) move(to, from)
        }
        if (!journal.delete()) throw IOException("Unable to finish restore rollback")
    }

    private fun move(from: File, to: File) {
        if (to.exists() || !from.renameTo(to)) throw IOException("Unable to move backup data")
    }

    private fun ensureDirectory(directory: File) {
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Unable to create restore directory")
    }

    private fun ensureNewFile(file: File): Boolean {
        ensureDirectory(file.parentFile!!)
        return file.createNewFile()
    }

    private fun children(directory: File): Array<File> =
        directory.listFiles() ?: throw IOException("Unable to list restore directory")

    class InvalidBackupException : IOException()
    class NewerBackupException : IOException()

    companion object {
        private val INVALID_SEGMENTS = setOf("", ".", "..")
        private val ROOTS = setOf("files", "databases", "shared_prefs")
        private val VERSION_MARKER = Regex("""app-version-(\d+)\.txt""")
        private val PREFS = Regex("""com\.kylecorry\.trail_sense.*_preferences\.xml""")
        private val SIDECAR = Regex("""-(wal|shm|journal)$""")
    }
}
