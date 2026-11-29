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
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RuntimeCommandExecutorTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private class FakeProcess(
        private val stdoutStream: InputStream,
        private val stderrStream: InputStream = ByteArrayInputStream(ByteArray(0)),
        private val exitCode: Int = 0,
        initiallyTerminated: Boolean = true,
        private val diesOnDestroy: Boolean = true,
        private val events: MutableList<String> = Collections.synchronizedList(mutableListOf()),
    ) : Process() {
        private val termination = CountDownLatch(if (initiallyTerminated) 0 else 1)

        val recordedEvents: List<String> get() = synchronized(events) { events.toList() }

        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()

        override fun getInputStream(): InputStream = stdoutStream

        override fun getErrorStream(): InputStream = stderrStream

        override fun waitFor(): Int {
            record("waitFor")
            termination.await()
            return exitCode
        }

        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
            record("waitForTimeout")
            return termination.await(timeout, unit)
        }

        override fun exitValue(): Int {
            if (termination.count != 0L) throw IllegalThreadStateException()
            return exitCode
        }

        override fun destroy() {
            record("destroy")
            if (diesOnDestroy) termination.countDown()
        }

        override fun destroyForcibly(): Process {
            record("destroyForcibly")
            termination.countDown()
            return this
        }

        override fun isAlive(): Boolean = termination.count != 0L

        private fun record(event: String) {
            synchronized(events) { events += event }
        }
    }

    /** Never reaches EOF until the stream is closed. Models a hung process holding stdout open. */
    private class BlockingInputStream : InputStream() {
        private val closed = CountDownLatch(1)

        override fun read(): Int {
            closed.await()
            return -1
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            closed.await()
            return -1
        }

        override fun close() {
            closed.countDown()
        }

        fun awaitClosed(): Boolean = closed.await(10, TimeUnit.SECONDS)
    }

    /** Keeps producing data until the executor closes the stream. */
    private class EndlessInputStream : InputStream() {
        private val closed = CountDownLatch(1)

        override fun read(): Int = if (closed.count == 0L) -1 else 'x'.code

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (closed.count != 0L) {
                java.util.Arrays.fill(b, off, off + len, 'x'.code.toByte())
                return len
            }
            return -1
        }

        override fun close() {
            closed.countDown()
        }
    }

    /** Produces [head] then fails like a broken pipe. */
    private class FailingInputStream(private val head: String) : InputStream() {
        private var offset = 0

        override fun read(): Int {
            if (offset >= head.length) throw IOException("stream broken during termination")
            return head[offset++].code
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (offset >= head.length) throw IOException("stream broken during termination")
            val count = minOf(len, head.length - offset)
            head.substring(offset, offset + count).toByteArray().copyInto(b, off)
            offset += count
            return count
        }

        override fun close() = Unit
    }

    private class TrackingInputStream(source: InputStream) : InputStream() {
        private val delegate = source
        var closed = false
            private set

        override fun read(): Int = delegate.read()

        override fun read(b: ByteArray, off: Int, len: Int): Int = delegate.read(b, off, len)

        override fun close() {
            closed = true
            delegate.close()
        }
    }

    private fun program(): File = temporaryFolder.newFile("tool")

    private fun executor(process: Process): RuntimeCommandExecutor =
        RuntimeCommandExecutor(ProcessLauncher { _, _, _ -> process })

    @Test
    fun executesThroughInjectedLauncherAndReturnsOutput() {
        val program = program()
        val workingDir = temporaryFolder.newFolder("project")
        var captured: Triple<File?, File, List<String>>? = null
        val launcher = ProcessLauncher { dir, tool, args ->
            captured = Triple(dir, tool, args)
            FakeProcess(ByteArrayInputStream("git/2.49.0\n".toByteArray()))
        }

        val result = RuntimeCommandExecutor(launcher)
            .execute(workingDir, program, listOf("list-installed"), 1_000)

        assertTrue(result.succeeded)
        assertEquals("git/2.49.0", result.output)
        assertEquals("", result.stderr)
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

    @Test
    fun normalCompletionDrainsStdoutAndStderrAndClosesStreams() {
        val stdout = TrackingInputStream(ByteArrayInputStream("out\n".toByteArray()))
        val stderr = TrackingInputStream(ByteArrayInputStream("err\n".toByteArray()))
        val process = FakeProcess(stdout, stderr, exitCode = 3)

        val result = executor(process).execute(null, program(), listOf("run"), 1_000)

        assertEquals(3, result.exitCode)
        assertEquals("out", result.stdout.trim())
        assertEquals("err", result.stderr.trim())
        assertTrue("stdout stream must be closed", stdout.closed)
        assertTrue("stderr stream must be closed", stderr.closed)
        assertTrue(process.recordedEvents.none { it == "destroy" || it == "destroyForcibly" })
    }

    @Test
    fun timeoutIsEnforcedWhileStdoutNeverReachesEof() {
        val stdout = BlockingInputStream()
        val events = mutableListOf<String>()
        val process = FakeProcess(
            stdoutStream = stdout,
            initiallyTerminated = false,
            diesOnDestroy = true,
            events = events,
        )
        val startedAt = System.nanoTime()

        val result = executor(process).execute(null, program(), listOf("hang"), 200)

        val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
        assertEquals(RuntimeCommandExecutor.TIMEOUT_EXIT_CODE, result.exitCode)
        assertTrue(result.stderr.contains("Command timed out after 200ms"))
        assertTrue(
            "timeout must be enforced without EOF (took ${elapsedMs}ms)",
            elapsedMs < 10_000,
        )
        assertTrue("graceful destroy must be attempted", process.recordedEvents.contains("destroy"))
        assertFalse(
            "gracefully destroyed process must not be force-killed",
            process.recordedEvents.contains("destroyForcibly"),
        )
        assertTrue("stdout must be released", stdout.awaitClosed())
    }

    @Test
    fun stubbornProcessIsForceKilledAfterGracefulPeriod() {
        val stdout = BlockingInputStream()
        val events = mutableListOf<String>()
        val process = FakeProcess(
            stdoutStream = stdout,
            initiallyTerminated = false,
            diesOnDestroy = false,
            events = events,
        )

        val result = executor(process).execute(null, program(), listOf("stubborn"), 200)

        assertEquals(RuntimeCommandExecutor.TIMEOUT_EXIT_CODE, result.exitCode)
        assertTrue(process.recordedEvents.contains("destroy"))
        assertTrue(process.recordedEvents.contains("destroyForcibly"))
        assertTrue("stdout must be released", stdout.awaitClosed())
    }

    @Test
    fun timeoutIncludesCapturedStderrBeforeTheTimeoutMessage() {
        val process = FakeProcess(
            stdoutStream = BlockingInputStream(),
            stderrStream = ByteArrayInputStream("fatal: repository gone\n".toByteArray()),
            initiallyTerminated = false,
        )

        val result = executor(process).execute(null, program(), listOf("status"), 100)

        assertEquals(RuntimeCommandExecutor.TIMEOUT_EXIT_CODE, result.exitCode)
        assertTrue(result.stderr.startsWith("fatal: repository gone"))
        assertTrue(result.stderr.contains("Command timed out after 100ms"))
    }

    @Test
    fun substantialOutputIsBoundedAtTheDefaultLimitWithTruncationMarker() {
        val limit = RuntimeCommandExecutor.DEFAULT_MAX_OUTPUT_CHARS
        val huge = "a".repeat(limit + 5_000)
        val process = FakeProcess(ByteArrayInputStream(huge.toByteArray()))

        val result = executor(process).execute(null, program(), listOf("big"), 5_000)

        val marker = RuntimeCommandExecutor.truncationMarker(limit)
        assertTrue(result.stdout.startsWith("aaaa"))
        assertTrue(result.stdout.endsWith(marker))
        assertEquals(limit + marker.length, result.stdout.length)
    }

    @Test
    fun outputLimitIsConfigurablePerExecutor() {
        val stdout = "0123456789abcdefghij"
        val process = FakeProcess(ByteArrayInputStream(stdout.toByteArray()))
        val custom = RuntimeCommandExecutor(
            ProcessLauncher { _, _, _ -> process },
            maxOutputChars = 8,
        )

        val result = custom.execute(null, program(), listOf("small"), 1_000)

        val marker = RuntimeCommandExecutor.truncationMarker(8)
        assertEquals("01234567" + marker, result.stdout)
    }

    @Test
    fun continuousOutputUntilTimeoutIsBounded() {
        val process = FakeProcess(
            stdoutStream = EndlessInputStream(),
            initiallyTerminated = false,
        )

        val result = executor(process).execute(null, program(), listOf("flood"), 200)

        assertEquals(RuntimeCommandExecutor.TIMEOUT_EXIT_CODE, result.exitCode)
        assertTrue(result.stdout.startsWith("x"))
        assertTrue(
            "captured output must stay within the bound (${result.stdout.length})",
            result.stdout.length <= RuntimeCommandExecutor.DEFAULT_MAX_OUTPUT_CHARS + 64,
        )
    }

    @Test
    fun stdoutIsDrainedConcurrentlyWithStderr() {
        val stderrRead = CountDownLatch(1)
        val stdout = object : InputStream() {
            private val data = "hello stdout".toByteArray()
            private var offset = 0

            override fun read(): Int {
                if (!stderrRead.await(10, TimeUnit.SECONDS)) {
                    throw IOException("stderr was never drained concurrently")
                }
                if (offset >= data.size) return -1
                return data[offset++].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                if (!stderrRead.await(10, TimeUnit.SECONDS)) {
                    throw IOException("stderr was never drained concurrently")
                }
                if (offset >= data.size) return -1
                val count = minOf(len, data.size - offset)
                data.copyInto(b, off, offset, offset + count)
                offset += count
                return count
            }

            override fun close() = Unit
        }
        val stderr = object : InputStream() {
            private val data = "warn line\n".toByteArray()
            private var offset = 0

            override fun read(): Int {
                signal()
                if (offset >= data.size) return -1
                return data[offset++].toInt() and 0xFF
            }

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (len == 0) return 0
                signal()
                if (offset >= data.size) return -1
                val count = minOf(len, data.size - offset)
                data.copyInto(b, off, offset, offset + count)
                offset += count
                return count
            }

            override fun close() = Unit

            private fun signal() {
                stderrRead.countDown()
            }
        }
        val process = FakeProcess(stdout, stderr)

        val result = executor(process).execute(null, program(), listOf("both"), 5_000)

        assertEquals(0, result.exitCode)
        assertEquals("hello stdout", result.stdout)
        assertEquals("warn line", result.stderr.trim())
    }

    @Test
    fun readerFailureStillReturnsCapturedOutput() {
        val stdout = FailingInputStream("partial ")
        val process = FakeProcess(stdout)

        val result = executor(process).execute(null, program(), listOf("broken"), 1_000)

        assertEquals(0, result.exitCode)
        assertEquals("partial ", result.stdout)
    }
}
