package dev.pocketdev.runtime.devserver

import dev.pocketdev.core.devserver.BoundedLogTail
import dev.pocketdev.core.devserver.DetectedPort
import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerCommandSpecValidator
import dev.pocketdev.core.devserver.DevServerOutputParser
import dev.pocketdev.core.devserver.DevServerProjectContext
import dev.pocketdev.core.devserver.DevServerSessionId
import dev.pocketdev.core.devserver.DevServerSessionSnapshot
import dev.pocketdev.core.devserver.DevServerStartResult
import dev.pocketdev.core.devserver.DevServerState
import dev.pocketdev.core.devserver.DevServerUrlValidator
import dev.pocketdev.core.devserver.DevServerValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class AndroidDevServerSessionController(
    private val launcher: DevServerProcessLauncher,
    private val allowedRoot: File,
    private val joinTimeoutMs: Long = JOIN_TIMEOUT_MS,
    private val gracefulShutdownMs: Long = GRACEFUL_SHUTDOWN_MS,
    private val forcedTerminationWaitMs: Long = FORCED_TERMINATION_WAIT_MS,
) : DevServerSessionController {

    private val lock = Any()
    private val sessionsById = LinkedHashMap<DevServerSessionId, ManagedSession>()
    private val _sessions = MutableStateFlow<List<DevServerSessionSnapshot>>(emptyList())
    override val sessions: StateFlow<List<DevServerSessionSnapshot>> = _sessions.asStateFlow()

    override fun start(spec: DevServerCommandSpec): DevServerStartResult {
        val validation = DevServerCommandSpecValidator.validate(spec)
        if (validation is DevServerValidationResult.Invalid) {
            return DevServerStartResult.Rejected(validation.reason.name)
        }
        val workingDir = try {
            validatedWorkingDir(spec.project.rootPath)
        } catch (e: IllegalArgumentException) {
            return DevServerStartResult.Rejected(e.message ?: "invalid project root")
        }

        val id = DevServerSessionId(UUID.randomUUID().toString())
        val parser = DevServerOutputParser()
        val logTail = BoundedLogTail()
        val managed = ManagedSession(id = id, spec = spec, parser = parser, logTail = logTail)

        synchronized(lock) {
            sessionsById[id] = managed
            publishLocked()
        }

        val process = try {
            launcher.launch(
                workingDir = workingDir,
                program = File(spec.programPath.trim()),
                args = spec.args.toList(),
                environment = spec.environment.toMap(),
            )
        } catch (e: Exception) {
            update(id) { current ->
                current.copy(state = DevServerState.Failed(e.message ?: e::class.java.simpleName))
            }
            appendLog(id, "launch failed: ${e.message ?: e::class.java.simpleName}")
            return DevServerStartResult.Rejected(e.message ?: "launch failed")
        }

        managed.process = process
        managed.readerThread = Thread({
            readOutput(managed)
        }, "devserver-reader-$id").apply {
            isDaemon = true
            start()
        }
        managed.waiterThread = Thread({
            awaitExit(managed)
        }, "devserver-waiter-$id").apply {
            isDaemon = true
            start()
        }
        return DevServerStartResult.Started(id)
    }

    override fun stop(id: DevServerSessionId) {
        val managed = synchronized(lock) { sessionsById[id] } ?: return
        managed.stopRequested.set(true)
        terminateProcess(managed.process)
        managed.readerThread?.join(joinTimeoutMs)
        managed.waiterThread?.join(joinTimeoutMs)
        update(id) { current -> current.copy(state = DevServerState.Stopped) }
    }

    override fun stopAll() {
        val ids = synchronized(lock) { sessionsById.keys.toList() }
        ids.forEach { stop(it) }
    }

    private fun readOutput(managed: ManagedSession) {
        try {
            BufferedReader(InputStreamReader(managed.process!!.inputStream, StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    appendLog(managed.id, line)
                    val detected = managed.parser.onLine(line)
                    if (managed.parser.error != null) {
                        update(managed.id) { current ->
                            current.copy(state = DevServerState.Failed(managed.parser.error!!))
                        }
                        terminateProcess(managed.process)
                        return
                    }
                    if (detected != null) {
                        val url = DevServerUrlValidator.loopbackUrl(detected.port)
                        update(managed.id) { current ->
                            if (current.state is DevServerState.Starting || current.state is DevServerState.Listening) {
                                current.copy(
                                    state = DevServerState.Listening(detected.port, url),
                                    detectedPort = DetectedPort(detected.port, url),
                                    previewUrl = url,
                                )
                            } else {
                                current
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun awaitExit(managed: ManagedSession) {
        val code = try {
            managed.process?.waitFor() ?: -1
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return
        }
        managed.readerThread?.join(joinTimeoutMs)
        update(managed.id) { current ->
            val stopRequested = managed.stopRequested.get()
            val nextState = when {
                stopRequested -> DevServerState.Stopped
                current.state is DevServerState.Starting || current.state is DevServerState.Listening ->
                    if (managed.parser.error != null) {
                        DevServerState.Failed(managed.parser.error!!)
                    } else if (current.detectedPort != null) {
                        DevServerState.Exited(code)
                    } else {
                        DevServerState.Failed("server exited before listening (exit $code)")
                    }
                else -> current.state
            }
            current.copy(state = nextState)
        }
    }

    private fun appendLog(id: DevServerSessionId, line: String) {
        update(id) { current ->
            current.logTail.append(line)
            current.copy(outputTail = current.logTail.text())
        }
    }

    private fun update(
        id: DevServerSessionId,
        transform: (ManagedSession) -> ManagedSession,
    ) {
        synchronized(lock) {
            val current = sessionsById[id] ?: return
            sessionsById[id] = transform(current)
            publishLocked()
        }
    }

    private fun publishLocked() {
        _sessions.value = sessionsById.values.map { it.snapshot() }
    }

    private fun validatedWorkingDir(path: String): File {
        val root = runCatching { allowedRoot.canonicalFile }.getOrElse {
            throw IllegalArgumentException("invalid workspace root")
        }
        val candidate = runCatching { File(path).canonicalFile }.getOrElse {
            throw IllegalArgumentException("invalid project root")
        }
        if (candidate != root && !candidate.path.startsWith(root.path + File.separator)) {
            throw IllegalArgumentException("project root is outside workspace")
        }
        if (!candidate.isDirectory) {
            throw IllegalArgumentException("project directory does not exist")
        }
        return candidate
    }

    private fun terminateProcess(process: Process?) {
        if (process == null || !process.isAlive) return
        process.destroy()
        val exited = try {
            process.waitFor(gracefulShutdownMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
        if (!exited) {
            process.destroyForcibly()
            try {
                process.waitFor(forcedTerminationWaitMs, java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
    }

    private data class ManagedSession(
        val id: DevServerSessionId,
        val spec: DevServerCommandSpec,
        val parser: DevServerOutputParser,
        val logTail: BoundedLogTail,
        val stopRequested: AtomicBoolean = AtomicBoolean(false),
        var process: Process? = null,
        var readerThread: Thread? = null,
        var waiterThread: Thread? = null,
        val state: DevServerState = DevServerState.Starting,
        val outputTail: String = "",
        val detectedPort: DetectedPort? = null,
        val previewUrl: String? = null,
    ) {
        fun snapshot(): DevServerSessionSnapshot = DevServerSessionSnapshot(
            id = id,
            project = spec.project,
            programPath = spec.programPath,
            state = state,
            outputTail = outputTail,
            detectedPort = detectedPort,
            previewUrl = previewUrl,
        )
    }

    private companion object {
        const val JOIN_TIMEOUT_MS = 2_000L
        const val GRACEFUL_SHUTDOWN_MS = 500L
        const val FORCED_TERMINATION_WAIT_MS = 5_000L
    }
}
