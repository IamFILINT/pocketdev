package dev.pocketdev.runtime.command

import dev.pocketdev.core.command.CommandExecutor
import dev.pocketdev.core.command.CommandResult
import dev.pocketdev.runtime.ProcessLauncher
import java.io.File
import java.util.concurrent.TimeUnit

class RuntimeCommandExecutor(
    private val launcher: ProcessLauncher,
) : CommandExecutor {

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
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
        if (!finished) {
            process.destroyForcibly()
            process.waitFor(5, TimeUnit.SECONDS)
            return CommandResult(124, output, "Command timed out after ${timeoutMs}ms")
        }
        return CommandResult(process.exitValue(), output)
    }
}
