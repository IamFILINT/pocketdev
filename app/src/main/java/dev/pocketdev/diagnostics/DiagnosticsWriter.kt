package dev.pocketdev.diagnostics

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.net.Uri
import dev.pocketdev.core.diagnostics.InMemoryDiagnosticsLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes the buffered diagnostics report to shared storage when the app is
 * backgrounded. Files are written to `Documents/PocketDev/` via [MediaStore],
 * which needs no storage permission and is visible to any file manager over
 * USB (Android 11+ blocks direct access to `Android/data`).
 */
class DiagnosticsWriter(
    private val context: Context,
    private val logger: InMemoryDiagnosticsLogger,
) {

    private val resolver get() = context.contentResolver

    /** Relative path inside shared storage where report files live. */
    private val relativePath: String = "${Environment.DIRECTORY_DOCUMENTS}/$RELATIVE_DIR"

    /**
     * Writes a report file. Returns the file name on success, or null when
     * writing is impossible (resolver error, IO error). Never throws.
     */
    fun writeReport(displayName: String? = null): String? {
        if (!logger.isEnabled()) return null
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = displayName ?: "pocketdev-diagnostics-$stamp.txt"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri: Uri = resolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), values)
            ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                out.write(logger.renderReport().toByteArray())
                logger.log("diagnostics", "report written file=$name")
                // Re-render so the "report written" line is included in this flush.
                out.write(logger.renderReport().toByteArray())
            } ?: throw IllegalStateException("openOutputStream returned null")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            name
        }.getOrElse { error ->
            logger.log("diagnostics", "report write failed error=${error.message}")
            runCatching {
                resolver.delete(uri, null, null)
            }
            null
        }
    }

    /** Deletes old report files, keeping the most recent [keep]. by DATE_ADDED. */
    fun pruneOldReports(keep: Int = 20) {
        runCatching {
            val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED)
            val selection =
                "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
            val args = arrayOf("$relativePath/", "pocketdev-diagnostics-%")
            resolver.query(uri, projection, selection, args, null)?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val rows = buildList {
                    while (cursor.moveToNext()) {
                        add(cursor.getLong(idColumn) to cursor.getLong(dateColumn))
                    }
                }
                rows.sortedByDescending { it.second }
                    .drop(keep)
                    .forEach { (id, _) ->
                        resolver.delete(
                            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
                            "${MediaStore.MediaColumns._ID}=?",
                            arrayOf(id.toString()),
                        )
                    }
            }
        }
    }

    companion object {
        /** Folder name inside Documents. */
        const val RELATIVE_DIR = "PocketDev"

        /** Path shown in logs/UI: `Documents/PocketDev/`. */
        const val DISPLAY_PATH = "Documents/$RELATIVE_DIR/"
    }
}