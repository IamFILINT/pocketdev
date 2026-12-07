package dev.pocketdev.core.diagnostics

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

/**
 * In-memory diagnostics recorder. Events are buffered and can be rendered as a
 * plain-text block at any time; the app-side integration is responsible for
 * flushing to a file when the process goes away.
 *
 * Thread-safe: events are stored in a [CopyOnWriteArrayList] and reads snapshot
 * the list. Sensitive payloads (prompts, file contents) are truncated or omitted
 * by callers, not here.
 */
class InMemoryDiagnosticsLogger(
    private val clock: () -> Long = System::currentTimeMillis,
) : DiagnosticsLogger {

    private val startedAt = clock()
    private val lines = CopyOnWriteArrayList<String>()

    /** Set by AppContainer from SharedPreferences. When false, recording is disabled. */
    @Volatile
    var enabled: Boolean = false

    override fun isEnabled(): Boolean = enabled

    override fun log(category: String, message: String) {
        if (!enabled) return
        write("[$category] $message")
    }

    override fun logEvent(
        category: String,
        event: String,
        details: Map<String, String?>,
    ) {
        if (!enabled) return
        if (details.isEmpty()) {
            write("[$category] $event")
            return
        }
        val rendered = details.entries
            .filter { !it.value.isNullOrBlank() }
            .joinToString(separator = " ") { (key, value) -> "$key=$value" }
        if (rendered.isBlank()) {
            write("[$category] $event")
        } else {
            write("[$category] $event $rendered")
        }
    }

    override fun sessionStartedAt(): Long = startedAt

    /** Renders the buffered events as a plain-text report with a header. */
    fun renderReport(now: () -> Long = System::currentTimeMillis): String {
        val snapshot = lines.toList()
        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        val header = buildString {
            appendLine("PocketDev diagnostics report")
            appendLine("session started: ${formatter.format(Date(startedAt))}")
            appendLine("report written:  ${formatter.format(Date(now()))}")
            appendLine("events: ${snapshot.size}")
            appendLine("----")
        }
        return header + snapshot.joinToString(separator = "\n", postfix = "\n")
    }

    private fun write(line: String) {
        val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(clock()))
        lines.add("$stamp $line")
    }
}