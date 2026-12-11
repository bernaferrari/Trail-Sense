package com.kylecorry.trail_sense.shared.sharing

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.cacheDir
import io.github.vinceglb.filekit.copyTo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.vinceglb.filekit.dialogs.shareFile
import io.github.vinceglb.filekit.write

internal actual suspend fun shareArchive(archive: PlatformFile) {
    // The share target may open the file after the backup workspace has been removed.
    val file = PlatformFile(FileKit.cacheDir, "Trail Sense Backup.zip")
    archive.copyTo(file)
    withContext(Dispatchers.Main) { FileKit.shareFile(file) }
}

actual suspend fun shareFile(suggestedName: String, bytes: ByteArray): Boolean {
    val name = suggestedName.substringAfterLast('/').substringAfterLast('\\').takeUnless { it.isBlank() || it == "." || it == ".." } ?: "export.dat"
    val file = PlatformFile(FileKit.cacheDir, name)
    file.write(bytes)
    FileKit.shareFile(file)
    return true
}
