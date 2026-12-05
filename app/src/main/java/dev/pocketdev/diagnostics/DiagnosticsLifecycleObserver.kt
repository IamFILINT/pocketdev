package dev.pocketdev.diagnostics

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import dev.pocketdev.core.diagnostics.InMemoryDiagnosticsLogger

/**
 * Observes the process lifecycle and flushes the diagnostics buffer when the app
 * goes to background (ON_STOP). The write is synchronous so it completes before
 * the OS may kill the process.
 */
class DiagnosticsLifecycleObserver(
    private val writer: DiagnosticsWriter,
    private val logger: InMemoryDiagnosticsLogger,
) : DefaultLifecycleObserver {

    fun register(app: Application) {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
    }

    override fun onStop(owner: LifecycleOwner) {
        logger.log("lifecycle", "process ON_STOP")
        val file = writer.writeReport()
        if (file == null) {
            logger.log("lifecycle", "report flush skipped or failed")
        }
        writer.pruneOldReports()
    }

    companion object {
        fun install(
            app: Application,
            writer: DiagnosticsWriter,
            logger: InMemoryDiagnosticsLogger,
        ) {
            DiagnosticsLifecycleObserver(writer, logger).register(app)
        }
    }
}