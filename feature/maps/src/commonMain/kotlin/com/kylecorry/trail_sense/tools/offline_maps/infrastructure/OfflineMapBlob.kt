package com.kylecorry.trail_sense.tools.offline_maps.infrastructure

interface OfflineMapBlob {
    val size: Long
    suspend fun read(offset: Long, length: Int): ByteArray

    suspend fun readAll(limit: Int): ByteArray {
        require(size in 1L..limit.toLong()) { "Map file exceeds the supported size" }
        return read(0, size.toInt())
    }
}
