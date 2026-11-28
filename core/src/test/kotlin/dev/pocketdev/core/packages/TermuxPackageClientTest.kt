package dev.pocketdev.core.packages

import dev.pocketdev.core.command.CommandExecutor
import dev.pocketdev.core.command.CommandResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TermuxPackageClientTest {

    private class RecordingExecutor(
        private vararg val results: CommandResult,
    ) : CommandExecutor {
        val calls = mutableListOf<List<String>>()
        private var index = 0

        override fun execute(
            workingDir: File?,
            program: File,
            args: List<String>,
            timeoutMs: Long,
        ): CommandResult {
            calls += args
            val result = results[index.coerceAtMost(results.lastIndex)]
            index++
            return result
        }
    }

    private val program = File("/prefix/bin/pkg")

    @Test
    fun searchParsesPkgOutput() {
        val executor = RecordingExecutor(
            CommandResult(0, "git/2.49.0 distributed version control\nnodejs-lts/22.0.0 JavaScript runtime\ninvalid line\n"),
        )
        val client = TermuxPackageClient(program, executor)

        val result = client.search("git")

        assertEquals(listOf("search", "git"), executor.calls.single())
        assertEquals(2, result.size)
        assertEquals("git", result[0].name)
        assertEquals("2.49.0", result[0].version)
        assertEquals("distributed version control", result[0].description)
        assertFalse(result[0].installed)
    }

    @Test
    fun installedMarksEveryPackageAsInstalled() {
        val executor = RecordingExecutor(CommandResult(0, "bash/5.2.15\ngit/2.49.0\n"))
        val client = TermuxPackageClient(program, executor)

        val result = client.installed()

        assertEquals(listOf("list-installed"), executor.calls.single())
        assertTrue(result.all { it.installed })
        assertEquals(listOf("bash", "git"), result.map { it.name })
    }

    @Test
    fun installUsesNonInteractiveArguments() {
        val executor = RecordingExecutor(CommandResult(0, "Installed git"))
        val client = TermuxPackageClient(program, executor)

        val result = client.install("git")

        assertTrue(result.success)
        assertEquals(listOf("install", "-y", "git"), executor.calls.single())
    }

    @Test
    fun failedRemoveReturnsCommandTail() {
        val executor = RecordingExecutor(CommandResult(1, "E: unable to locate package bad-name"))
        val client = TermuxPackageClient(program, executor)

        val result = client.remove("bad-name")

        assertFalse(result.success)
        assertTrue(result.message.contains("unable to locate"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPackageNameIsRejected() {
        TermuxPackageClient(program, RecordingExecutor(CommandResult(0, ""))).install("../evil")
    }
}
