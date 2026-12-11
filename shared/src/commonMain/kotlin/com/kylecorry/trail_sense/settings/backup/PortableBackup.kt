package com.kylecorry.trail_sense.settings.backup

import io.github.vinceglb.filekit.PlatformFile

interface PortableBackup {
    suspend fun export()
    suspend fun restore(archive: PlatformFile)
}
