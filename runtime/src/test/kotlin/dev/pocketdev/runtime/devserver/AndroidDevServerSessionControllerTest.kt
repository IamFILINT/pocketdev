package dev.pocketdev.runtime.devserver

import dev.pocketdev.core.devserver.DevServerCommandSpec
import dev.pocketdev.core.devserver.DevServerProjectContext
import dev.pocketdev.core.devserver.DevServerSessionId
import dev.pocketdev.core.devserver.DevServerStartResult
import dev.pocketdev.core.devserver.DevServerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class AndroidDevServerSessionControllerTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun startPublishesListeningStateAndOutput() {
        val root = temp.newFolder("projects")
        val projectDir = File(root, "demo").apply { mkdirs() }
        val process = FakeProcess(lines = listOf("  Local:   http://127.0.0.1:5173/"), exitCode = 0)
        val controller = AndroidDevServerSessionController(
            launcher = { _, _, _, _ -> process },
            allowedRoot = root,
        )

        val result = controller.start(spec(projectDir))

        assertTrue(result is DevServerStartResult.Started)
        val id = (result as DevServerStartResult.Started).id
        awaitSession(controller, id) {
            it.state is DevServerState.Listening ||
                (it.state is DevServerState.Exited && it.detectedPort?.port == 5173)
        }
        val snapshot = controller.sessions.value.first { it.id == id }
        assertEquals(5173, snapshot.detectedPort?.port)
        assertEquals("http://127.0.0.1:5173", snapshot.previewUrl)
        assertTrue(snapshot.outputTail.contains("Local:"))
    }

    @Test
    fun stopRequestsGracefulTermination() {
        val root = temp.newFolder("projects")
        val projectDir = File(root, "demo").apply { mkdirs() }
        val process = BlockingProcess()
        val controller = AndroidDevServerSessionController(
            launcher = { _, _, _, _ -> process },
            allowedRoot = root,
        )
        val id = (controller.start(spec(projectDir)) as DevServerStartResult.Started).id
        awaitSession(controller, id) { it.state is DevServerState.Starting }

        controller.stop(id)

        assertTrue(process.destroyCalled.get())
        awaitSession(controller, id) { it.state is DevServerState.Stopped }
    }

    @Test
    fun rejectsProjectRootOutsideWorkspace() {
        val root = temp.newFolder("projects")
        val outside = temp.newFolder("outside")
        val controller = AndroidDevServerSessionController(
            launcher = { _, _, _, _ -> FakeProcess(emptyList(), 0) },
            allowedRoot = root,
        )

        val result = controller.start(spec(outside))

        assertTrue(result is DevServerStartResult.Rejected)
    }

    @Test
    fun nonLoopbackReadinessFailsClosed() {
        val root = temp.newFolder("projects")
        val projectDir = File(root, "demo").apply { mkdirs() }
        val process = FakeProcess(lines = listOf("  Local:   http://0.0.0.0:5173/"), exitCode = 0)
        val controller = AndroidDevServerSessionController(
            launcher = { _, _, _, _ -> process },
            allowedRoot = root,
        )

        val result = controller.start(spec(projectDir))

        val id = (result as DevServerStartResult.Started).id
        awaitSession(controller, id) { it.state is DevServerState.Failed }
        val failed = controller.sessions.value.first().state as DevServerState.Failed
        assertTrue(failed.message.contains("non-loopback"))
    }

    private fun spec(projectDir: File, programPath: String = "/data/usr/bin/node") = DevServerCommandSpec(
        project = DevServerProjectContext("p1", projectDir.name, projectDir.absolutePath),
        programPath = programPath,
        args = emptyList(),
    )

    private fun awaitSession(
        controller: AndroidDevServerSessionController,
        id: DevServerSessionId,
        predicate: (dev.pocketdev.core.devserver.DevServerSessionSnapshot) -> Boolean,
    ) {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            controller.sessions.value.firstOrNull { it.id == id }?.let { if (predicate(it)) return }
            Thread.sleep(20)
        }
        error("Timed out waiting for session $id: ${controller.sessions.value}")
    }

    private class FakeProcess(lines: List<String>, private val exitCode: Int) : Process() {
        private val output = ByteArrayInputStream(lines.joinToString("\n", postfix = "\n").toByteArray())
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = output
        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        override fun waitFor(): Int = exitCode
        override fun exitValue(): Int = exitCode
        override fun destroy() {}
    }

    private class BlockingProcess : Process() {
        val destroyCalled = AtomicBoolean(false)
        private val exited = CountDownLatch(1)
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = object : InputStream() {
            override fun read(): Int {
                exited.await(5, TimeUnit.SECONDS)
                return -1
            }
        }
        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        override fun waitFor(): Int {
            exited.await(5, TimeUnit.SECONDS)
            return 143
        }
        override fun exitValue(): Int = if (exited.count == 0L) 143 else throw IllegalThreadStateException()
        override fun destroy() {
            destroyCalled.set(true)
            exited.countDown()
        }
    }
}
