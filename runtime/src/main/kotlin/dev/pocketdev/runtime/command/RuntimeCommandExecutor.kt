package dev.pocketdev.runtime.command

import dev.pocketdev.core.command.CommandExecutor
import dev.pocketdev.core.command.CommandResult
import dev.pocketdev.runtime.ProcessLauncher
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.concurrent.TimeUnit

/**
 * One-shot command execution with deadline-bounded termination.
 *
 * Contract (Milestone 8.5):
 * - Timeout accounting starts immediately after the process is launched and never
 *   waits for stdout/stderr EOF; a process that keeps its streams open is still
 *   terminated at the deadline and returns exit code [TIMEOUT_EXIT_CODE].
 * - stdout and stderr are drained concurrently on daemon reader threads, so a full
 *   pipe buffer cannot deadlock the timeout-control path.
 * - Each stream's captured output is bounded by [maxOutputChars]; a truncated stream
 *   ends with the deterministic marker from [truncationMarker]. The limit is
 *   centralized in [DEFAULT_MAX_OUTPUT_CHARS] and configurable per instance.
 * - On timeout, stderr holds the captured stderr (if any) followed by the timeout
 *   message. All process streams are closed and reader threads are joined within a
 *   bounded interval before the result is returned.
 */
class RuntimeCommandExecutor(
    private val launcher: ProcessLauncher,
    private val maxOutputChars: Int = DEFAULT_MAX_OUTPUT_CHARS,
) : CommandExecutor {

    init {
        require(maxOutputChars > 0) { "maxOutputChars must be positive" }
    }

    override fun execute(
        workingDir: File?,
        program: File,
        args: List<String>,
        timeoutMs: Long,
    ): CommandResult {
        if (!program.isFile) {
            return CommandResult(127, "", "Command not found: ${program.absolutePath}")
        }
        val process = launcher.launch(workingDir, program, args)
        val deadlineMs = System.currentTimeMillis() + timeoutMs
        val stdout = BoundedOutput(maxOutputChars)
        val stderr = BoundedOutput(maxOutputChars)
        val outReader = startReader("stdout", process.inputStream, stdout)
        val errReader = startReader("stderr", process.errorStream, stderr)
        try {
            val remainingMs = deadlineMs - System.currentTimeMillis()
            val finished = remainingMs > 0 && process.waitFor(remainingMs, TimeUnit.MILLISECONDS)
            if (finished) {
                awaitReaders(outReader, errReader)
                return CommandResult(process.exitValue(), stdout.render(), stderr.render())
            }
            terminate(process)
            val message = "Command timed out after ${timeoutMs}ms"
            val captured = stderr.render()
            val stderrText = if (captured.isEmpty()) message else captured + "\n" + message
            return CommandResult(TIMEOUT_EXIT_CODE, stdout.render(), stderrText)
        } finally {
            closeQuietly(process.inputStream)
            closeQuietly(process.errorStream)
            awaitReaders(outReader, errReader)
        }
    }

    private fun startReader(name: String, stream: InputStream, sink: BoundedOutput): Thread =
        Thread(
            {
                try {
                    stream.reader(Charsets.UTF_8).use { reader ->
                        val buffer = CharArray(READ_BUFFER_CHARS)
                        while (true) {
                            val count = reader.read(buffer)
                            if (count < 0) break
                            sink.append(buffer, count)
                        }
                    }
                } catch (_: IOException) {
                    // Stream failed or was closed during termination; keep captured output.
                } finally {
                    closeQuietly(stream)
                }
            },
            "pocketdev-command-$name",
        ).apply {
            isDaemon = true
            start()
        }

    private fun terminate(process: Process) {
        process.destroy()
        if (!process.waitFor(GRACEFUL_SHUTDOWN_MS, TimeUnit.MILLISECONDS)) {
            process.destroyForcibly()
            process.waitFor(FORCED_TERMINATION_WAIT_MS, TimeUnit.MILLISECONDS)
        }
    }

    private fun awaitReaders(vararg readers: Thread) {
        readers.forEach { reader ->
            try {
                reader.join(STREAM_DRAIN_WAIT_MS)
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private fun closeQuietly(stream: InputStream) {
        try {
            stream.close()
        } catch (_: IOException) {
            // Closing an already-closed or broken stream is expected during teardown.
        }
    }

    private class BoundedOutput(private val limit: Int) {
        private val value = StringBuilder()
        private var truncated = false

        @Synchronized
        fun append(chars: CharArray, count: Int) {
            if (count <= 0) return
            if (value.length >= limit) {
                truncated = true
                return
            }
            val room = limit - value.length
            if (count > room) {
                value.append(chars, 0, room)
                truncated = true
            } else {
                value.append(chars, 0, count)
            }
        }

        @Synchronized
        fun render(): String =
            if (truncated) {
                value.toString() + RuntimeCommandExecutor.truncationMarker(limit)
            } else {
                value.toString()
            }
    }

    companion object {
        const val TIMEOUT_EXIT_CODE = 124
        const val DEFAULT_MAX_OUTPUT_CHARS: Int = 256 * 1024
        const val GRACEFUL_SHUTDOWN_MS: Long = 500
        const val FORCED_TERMINATION_WAIT_MS: Long = 5_000
        const val STREAM_DRAIN_WAIT_MS: Long = 1_000
        private const val READ_BUFFER_CHARS = 8_192

        fun truncationMarker(limit: Int): String = "\n[output truncated after $limit chars]"
    }
}
