package dev.pocketdev.runtime.command

import dev.pocketdev.runtime.ProcessLauncher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

class RuntimeCommandExecutorTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class FakeProcess(
        output: String,
        private val exitCode: Int,
    ) : Process() {
        private val input = ByteArrayInputStream(output.toByteArray(Charsets.UTF_8))

        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()

        override fun getInputStream(): InputStream = input

        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))

        override fun waitFor(): Int = exitCode

        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean = true

        override fun exitValue(): Int = exitCode

        override fun destroy() = Unit

        override fun destroyForcibly(): Process = this

        override fun isAlive(): Boolean = false
    }

    @Test
    fun executesThroughInjectedLauncherAndReturnsOutput() {
        val program = temporaryFolder.newFile("pkg")
        val workingDir = temporaryFolder.newFolder("project")
        var captured: Triple<File?, File, List<String>>? = null
        val launcher = ProcessLauncher { dir, tool, args ->
            captured = Triple(dir, tool, args)
            FakeProcess("git/2.49.0\n", 0)
        }

        val result = RuntimeCommandExecutor(launcher)
            .execute(workingDir, program, listOf("list-installed"), 1_000)

        assertTrue(result.succeeded)
        assertEquals("git/2.49.0", result.output)
        assertEquals(Triple(workingDir, program, listOf("list-installed")), captured)
    }

    @Test
    fun missingProgramFailsClosedWithoutLaunching() {
        val missing = File(temporaryFolder.root, "missing")
        val launcher = ProcessLauncher { _, _, _ -> throw AssertionError("must not launch") }

        val result = RuntimeCommandExecutor(launcher)
            .execute(null, missing, emptyList(), 1_000)

        assertFalse(result.succeeded)
        assertEquals(127, result.exitCode)
        assertTrue(result.output.contains("Command not found"))
    }
}
