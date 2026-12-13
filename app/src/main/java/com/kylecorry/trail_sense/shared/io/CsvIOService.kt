package com.kylecorry.trail_sense.shared.io

import com.kylecorry.andromeda.core.tryOrDefault
import com.kylecorry.andromeda.csv.CSVConvert
import com.kylecorry.luna.concurrency.onIO
import com.kylecorry.luna.streams.readText
import com.kylecorry.luna.result.getOrNull

internal enum class CsvExportResult { Saved, Cancelled, Failed }

class CsvIOService(private val uriPicker: UriPicker, private val uriService: UriService) :
    IOService<List<List<String>>> {
    override suspend fun export(data: List<List<String>>, filename: String): Boolean =
        exportWithResult(data, filename) == CsvExportResult.Saved

    internal suspend fun exportWithResult(data: List<List<String>>, filename: String): CsvExportResult {
        val uri = uriPicker.create(filename, "text/csv") ?: return CsvExportResult.Cancelled
        val saved = uriService.write(uri, CSVConvert.toCSV(data))
        return if (saved) CsvExportResult.Saved else CsvExportResult.Failed
    }

    override suspend fun import(): List<List<String>>? = onIO {
        tryOrDefault(null) {
            val uri =
                uriPicker.open(
                    listOf(
                        "text/csv",
                        "application/csv",
                        "text/comma-separated-values",
                        "text/plain"
                    )
                ).getOrNull() ?: return@onIO null
            val stream = uriService.inputStream(uri) ?: return@onIO null
            CSVConvert.parse(stream.readText())
        }
    }
}
