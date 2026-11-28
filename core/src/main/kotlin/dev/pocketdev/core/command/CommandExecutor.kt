package dev.pocketdev.core.command

import java.io.File

data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String = "",
) {
    val succeeded: Boolean get() = exitCode == 0

    val output: String get() = listOf(stdout, stderr)
        .filter { it.isNotBlank() }
        .joinToString("\n")
        .trim()

    fun tail(maxChars: Int = 800): String {
        val value = output
        return if (value.length <= maxChars) value else value.takeLast(maxChars)
    }
}

fun interface CommandExecutor {
    fun execute(
        workingDir: File?,
        program: File,
        args: List<String>,
        timeoutMs: Long,
    ): CommandResult
}
