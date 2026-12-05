package dev.pocketdev.diagnostics

import android.content.Context
import dev.pocketdev.core.diagnostics.InMemoryDiagnosticsLogger
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes the buffered diagnostics report to external storage when the app is
 * backgrounded. Files are written to `getExternalFilesDir("diagnostics")` so the
 * user can retrieve them with any file manager over USB (no permissions needed).
 */
class DiagnosticsWriter(
    private val context: Context,
    private val logger: InMemoryDiagnosticsLogger,
) {

    /** Directory where report files live; created lazily. */
    fun reportDirectory(): File = File(context.getExternalFilesDir(null), "diagnostics")

    /**
     * Writes a report file. Returns the file on success, or null when writing is
     * impossible (no external storage, IO error). Never throws.
     */
    fun writeReport(): File? {
        if (!logger.isEnabled()) return null
        val dir = reportDirectory() ?: return null
        if (!dir.exists() && !dir.mkdirs()) return null
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "pocketdev-diagnostics-$stamp.txt")
        return runCatching {
            file.writeText(logger.renderReport())
            logger.log("diagnostics", "report written file=${file.name}")
            // Re-render so the "report written" line is included in this flush.
            file.writeText(logger.renderReport())
            file
        }.getOrElse { error ->
            logger.log("diagnostics", "report write failed error=${error.message}")
            runCatching { file.delete() }
            null
        }
    }

    /** Deletes old report files, keeping the most recent [keep]. */
    fun pruneOldReports(keep: Int = 20) {
        runCatching {
            val files = reportDirectory()
                ?.listFiles { f -> f.isFile && f.name.startsWith("pocketdev-diagnostics-") }
                ?.sortedByDescending { it.lastModified() }
                ?: return
            files.drop(keep).forEach { it.delete() }
        }
    }

    companion object {
        /** Relative path (from external files root) shown in logs/UI. */
        const val RELATIVE_DIR = "diagnostics"
    }
}