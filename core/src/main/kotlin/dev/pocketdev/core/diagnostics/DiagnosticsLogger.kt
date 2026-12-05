package dev.pocketdev.core.diagnostics

/**
 * Structured diagnostics recorder used to capture on-device behavior for
 * debugging. Implementations must be cheap enough to call from the main thread
 * and safe to call from any thread.
 */
interface DiagnosticsLogger {

    /** Whether recording is currently active. */
    fun isEnabled(): Boolean

    /** Appends a raw line. Callers pass a category and message; timestamping is implementation-defined. */
    fun log(category: String, message: String)

    /** Appends a structured event with optional key/value pairs. */
    fun logEvent(
        category: String,
        event: String,
        details: Map<String, String?> = emptyMap(),
    )

    /** Current session start time in epoch millis. */
    fun sessionStartedAt(): Long

    /** Convenience for a throwable with message. */
    fun logError(category: String, event: String, error: Throwable) {
        val detail = buildString {
            append(error.message ?: error::class.simpleName ?: "unknown")
            error.cause?.let { cause ->
                append(" | cause=")
                append(cause.message ?: cause::class.simpleName)
            }
        }
        logEvent(category, event, mapOf("error" to detail))
    }
}

/** No-op implementation used when diagnostics are disabled or not provided. */
object NoDiagnosticsLogger : DiagnosticsLogger {
    override fun isEnabled(): Boolean = false
    override fun log(category: String, message: String) = Unit
    override fun logEvent(
        category: String,
        event: String,
        details: Map<String, String?>,
    ) = Unit

    override fun sessionStartedAt(): Long = 0L
}